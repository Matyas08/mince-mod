package cz.mince;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.logging.LogUtils;
import cz.mince.boss.Bosses;
import cz.mince.boss.Raider;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityMobGriefingEvent;
import net.minecraftforge.event.entity.player.FillBucketEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.level.ExplosionEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import javax.annotation.Nullable;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Výpravy: jednou za čas se daleko od spawnu objeví místo s bossem a pokladem.
 * Po poražení bosse nebo po vypršení času zmizí a krajina se vrátí do původního stavu.
 */
public final class Expeditions {
    private static final TicketType<ChunkPos> TICKET = TicketType.create("mince_vyprava", Comparator.comparingLong(ChunkPos::toLong), 600);
    private static final int SEARCH_CHUNKS = 3, NEAR = 56, AFTER = 20 * 60 * 5;
    private static final Set<UUID> GUIDED = new HashSet<>();

    @Nullable private static ChunkPos candidate;
    private static int searching, wanted = -1, waited;
    @Nullable private static Raider boss;

    private Expeditions() {}

    // --- průběh ---

    @SubscribeEvent
    public static void onTick(TickEvent.ServerTickEvent.Post event) {
        int now = event.getServer().getTickCount();
        ServerLevel level = event.getServer().overworld();
        if (now % 10 == 0) guide(level);
        if (searching > 0) search(level);
        if (now % 20 != 0) return;
        ExpeditionData data = ExpeditionData.get(level);
        // Čas běží, jen když někdo hraje
        if (!level.getServer().getPlayerList().getPlayers().isEmpty()) {
            data.left -= 20;
            data.setDirty();
        }
        if (data.center == null) {
            if (Config.TRIP_HOURS.get() > 0 && data.left <= 0 && searching == 0) begin(-1);
            return;
        }
        boolean near = level.players().stream().anyMatch(p -> !p.isSpectator() && p.blockPosition().atY(0).closerThan(data.center.atY(0), NEAR));
        if (!data.defeated) {
            if (boss != null && boss.isRemoved()) boss = null;
            if (near && boss == null) spawnBoss(level, data);
            else if (!near && boss != null) leaveBoss(level, data.center);
        }
        // Nikomu se místo neztratí před očima
        if (data.left <= 0 && !near) {
            if (!data.defeated) tell(level, Component.translatable("mince.trip.gone", place(data.kind)).withStyle(ChatFormatting.GRAY));
            finish(level);
        }
    }

    @SubscribeEvent
    public static void onStop(ServerStoppedEvent event) {
        candidate = null;
        boss = null;
        searching = 0;
        GUIDED.clear();
    }

    private static void begin(int kind) {
        wanted = kind;
        searching = 60;
        candidate = null;
    }

    /** Kandidáty načítá na pozadí po jednom, takže se server při hledání nezasekne. */
    private static void search(ServerLevel level) {
        if (candidate == null) {
            if (searching-- <= 1) {
                searching = 0;
                ExpeditionData.get(level).left = 20 * 60 * 5; // zkusí to za chvíli znovu
                return;
            }
            BlockPos spawn = level.getSharedSpawnPos();
            int min = Config.TRIP_MIN.get(), max = Math.max(min + 1, Config.TRIP_MAX.get());
            double angle = level.random.nextDouble() * Math.PI * 2, distance = min + level.random.nextDouble() * (max - min);
            BlockPos p = spawn.offset((int) (Math.cos(angle) * distance), 0, (int) (Math.sin(angle) * distance));
            Holder<Biome> biome = level.getUncachedNoiseBiome(p.getX() >> 2, level.getSeaLevel() >> 2, p.getZ() >> 2);
            if (biome.is(BiomeTags.IS_OCEAN) || biome.is(BiomeTags.IS_RIVER) || !level.getWorldBorder().isWithinBounds(p.getX() - 40, p.getZ() - 40)
                    || !level.getWorldBorder().isWithinBounds(p.getX() + 40, p.getZ() + 40)) return;
            candidate = new ChunkPos(p);
            waited = 0;
            level.getChunkSource().addRegionTicket(TICKET, candidate, SEARCH_CHUNKS + 1, candidate);
            return;
        }
        boolean ready = true;
        for (int x = -SEARCH_CHUNKS; x <= SEARCH_CHUNKS && ready; x++) for (int z = -SEARCH_CHUNKS; z <= SEARCH_CHUNKS && ready; z++) ready = level.hasChunk(candidate.x + x, candidate.z + z);
        if (!ready && ++waited < 400) return;
        ChunkPos at = candidate;
        candidate = null;
        if (ready) {
            BlockPos center = ExpeditionSite.suitable(level, at.getMiddleBlockPosition(0));
            if (center != null) {
                ExpeditionData data = ExpeditionData.get(level);
                int kind = wanted >= 0 ? wanted : (data.last + 1 + (data.last < 0 ? level.random.nextInt(3) : level.random.nextInt(2))) % 3;
                searching = 0;
                if (open(level, center, kind)) announce(level, data);
                else data.left = 20 * 60 * 5;
            }
        }
        level.getChunkSource().removeRegionTicket(TICKET, at, SEARCH_CHUNKS + 1, at);
    }

    /** Zazálohuje krajinu a postaví místo výpravy. */
    public static boolean open(ServerLevel level, BlockPos center, int kind) {
        ExpeditionData data = ExpeditionData.get(level);
        if (data.center != null) return false;
        ExpeditionSite site = new ExpeditionSite(level, center, kind);
        try {
            NbtIo.writeCompressed(site.backup().save(), file(level));
        } catch (IOException e) {
            // Bez zálohy se nestaví
            LogUtils.getLogger().error("Zalohu mista vypravy se nepodarilo ulozit", e);
            return false;
        }
        data.center = center.immutable();
        data.kind = data.last = kind;
        data.defeated = false;
        data.left = Config.TRIP_MINUTES.get() * 60 * 20;
        data.setDirty();
        // Zapsat hned, aby se místo dalo uklidit i po pádu serveru
        level.getDataStorage().save();
        site.build();
        return true;
    }

    /** Uklidí místo a vrátí původní krajinu. */
    public static boolean finish(ServerLevel level) {
        ExpeditionData data = ExpeditionData.get(level);
        if (data.center == null) return false;
        leaveBoss(level, data.center);
        try {
            Snapshot original = Snapshot.load(level, NbtIo.readCompressed(file(level), NbtAccounter.unlimitedHeap()));
            BlockPos chest = data.center.offset(ExpeditionSite.CHEST);
            net.minecraft.world.Clearable.tryClear(level.getBlockEntity(chest));
            original.restore(level);
        } catch (IOException e) {
            LogUtils.getLogger().error("Krajinu po vyprave se nepodarilo vratit", e);
        }
        data.center = null;
        data.defeated = false;
        data.left = (int) Math.max(20 * 60, Config.TRIP_HOURS.get() * 72000);
        data.setDirty();
        GUIDED.clear();
        return true;
    }

    private static Path file(ServerLevel level) throws IOException {
        Path dir = level.getServer().getWorldPath(LevelResource.ROOT).resolve("data");
        Files.createDirectories(dir);
        return dir.resolve("mince_vyprava_zaloha.nbt");
    }

    // --- boss ---

    @Nullable
    public static Raider spawnBoss(ServerLevel level, ExpeditionData data) {
        Raider r = Bosses.RAIDER.get().create(level);
        if (r == null || data.center == null) return null;
        BlockPos at = data.center.offset(ExpeditionSite.BOSS);
        int players = (int) level.players().stream().filter(p -> !p.isSpectator() && p.blockPosition().closerThan(data.center, NEAR + 20)).count();
        r.setKind(Raider.Kind.values()[data.kind]);
        r.prepare(at, players, Expeditions::defeated);
        r.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0, 0);
        level.addFreshEntity(r);
        boss = r;
        return r;
    }

    private static void leaveBoss(ServerLevel level, BlockPos center) {
        level.getEntitiesOfClass(Raider.class, new AABB(center).inflate(90)).forEach(Raider::discard);
        boss = null;
    }

    private static void defeated(Raider r) {
        ServerLevel level = (ServerLevel) r.level();
        ExpeditionData data = ExpeditionData.get(level);
        data.defeated = true;
        data.left = AFTER;
        data.setDirty();
        boss = null;
        int kind = r.kind().ordinal();
        MutableComponent names = Component.empty();
        var order = r.fighters().entrySet().stream().sorted(Map.Entry.<UUID, Float>comparingByValue().reversed()).toList();
        int shown = 0;
        for (var fighter : order) {
            ServerPlayer p = level.getServer().getPlayerList().getPlayer(fighter.getKey());
            if (p == null) continue;
            if (shown++ > 0) names.append(", ");
            names.append(p.getDisplayName());
            CompoundTag store = PlayerStore.forever(p);
            store.putInt("vyprava" + kind, store.getInt("vyprava" + kind) + 1);
            reward(p);
        }
        tell(level, Component.translatable("mince.trip.won", r.kind().title, shown > 0 ? names : Component.literal("?")).withStyle(ChatFormatting.GOLD));
        BlockPos chest = data.center == null ? r.blockPosition() : data.center.offset(ExpeditionSite.CHEST);
        for (ServerPlayer p : level.players()) if (p.blockPosition().closerThan(chest, NEAR)) p.sendSystemMessage(Component.translatable("mince.trip.chest").withStyle(ChatFormatting.YELLOW));
        level.playSound(null, chest, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 2, 1);
    }

    /** Vydá čekající odměny; mrtvému hráči až po oživení. */
    public static void reward(ServerPlayer player) {
        if (!player.isAlive()) return;
        CompoundTag store = PlayerStore.forever(player);
        for (int kind = 0; kind < 3; kind++) {
            for (int n = store.getInt("vyprava" + kind); n > 0; n--) {
                Wallet.give(player, 2 * Wallet.GOLD + 5 * Wallet.SILVER);
                // Zbraň padne nejpozději napotřetí
                int misses = store.getInt("smula" + kind);
                boolean weapon = misses >= 2 || player.getRandom().nextFloat() < 0.35f;
                store.putInt("smula" + kind, weapon ? 0 : misses + 1);
                MutableComponent text = Component.translatable("mince.trip.reward");
                if (weapon) {
                    ItemStack prize = new ItemStack(Bosses.weapons().get(kind).get());
                    text.append(Component.translatable("mince.trip.weapon", prize.getDisplayName()));
                    if (!player.getInventory().add(prize)) player.drop(prize, false);
                }
                player.sendSystemMessage(text.withStyle(ChatFormatting.GREEN));
            }
            store.remove("vyprava" + kind);
        }
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) reward(p);
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        reward(p);
        ExpeditionData data = ExpeditionData.get(p.serverLevel());
        if (data.center != null && !data.defeated) p.sendSystemMessage(news(data));
    }

    // --- zprávy a příkazy ---

    private static Component place(int kind) {
        return Component.translatable("mince.trip.place." + kind);
    }

    private static Component news(ExpeditionData data) {
        return Component.translatable("mince.trip.news." + data.kind, data.center.getX(), data.center.getZ()).withStyle(ChatFormatting.GOLD)
                .append(Component.translatable("mince.trip.click").withStyle(s -> s.withColor(ChatFormatting.YELLOW).withUnderlined(true)
                        .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/vyprava"))));
    }

    private static void tell(ServerLevel level, Component text) {
        level.getServer().getPlayerList().broadcastSystemMessage(text, false);
    }

    private static void announce(ServerLevel level, ExpeditionData data) {
        tell(level, news(data));
        for (ServerPlayer p : level.getServer().getPlayerList().getPlayers()) p.playNotifySound(SoundEvents.RAID_HORN.value(), SoundSource.MASTER, 0.6f, 1);
    }

    @SubscribeEvent
    public static void onCommands(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> d = event.getDispatcher();
        var start = Commands.literal("start").requires(s -> s.hasPermission(2)).executes(c -> start(c.getSource(), -1));
        String[] names = {"tabor", "zricenina", "jeskyne"};
        for (int i = 0; i < 3; i++) {
            int kind = i;
            start.then(Commands.literal(names[i]).executes(c -> start(c.getSource(), kind)));
        }
        d.register(Commands.literal("vyprava").executes(c -> show(c.getSource().getPlayerOrException())).then(start)
                .then(Commands.literal("zrusit").requires(s -> s.hasPermission(2)).executes(c -> {
                    searching = 0;
                    boolean ok = finish(c.getSource().getServer().overworld());
                    c.getSource().sendSuccess(() -> Component.translatable(ok ? "mince.trip.cancelled" : "mince.trip.none"), true);
                    return 1;
                })));
    }

    private static int start(CommandSourceStack source, int kind) {
        if (ExpeditionData.get(source.getLevel()).center != null) {
            source.sendFailure(Component.translatable("mince.trip.running"));
            return 0;
        }
        begin(kind);
        source.sendSuccess(() -> Component.translatable("mince.trip.searching"), true);
        return 1;
    }

    /** Řekne, kde výprava je, a zapne nebo vypne šipku. */
    private static int show(ServerPlayer player) {
        ExpeditionData data = ExpeditionData.get(player.serverLevel());
        if (data.center == null) {
            player.sendSystemMessage(Component.translatable(Config.TRIP_HOURS.get() > 0 ? "mince.trip.next" : "mince.trip.none", Math.max(1, data.left / 1200)).withStyle(ChatFormatting.YELLOW));
            return 1;
        }
        if (GUIDED.remove(player.getUUID())) {
            player.sendSystemMessage(Component.translatable("mince.trip.guide_off").withStyle(ChatFormatting.GRAY));
            return 1;
        }
        GUIDED.add(player.getUUID());
        player.sendSystemMessage(Component.translatable("mince.trip.info", place(data.kind), data.center.getX(), data.center.getZ(), Math.max(1, data.left / 1200)).withStyle(ChatFormatting.GOLD));
        return 1;
    }

    private static void guide(ServerLevel level) {
        BlockPos c = GUIDED.isEmpty() ? null : ExpeditionData.get(level).center;
        if (c == null) return;
        for (ServerPlayer p : level.players()) {
            if (!GUIDED.contains(p.getUUID())) continue;
            Vec3 way = Vec3.atCenterOf(c).subtract(p.position());
            int distance = (int) way.horizontalDistance();
            if (distance < 25) {
                GUIDED.remove(p.getUUID());
                continue;
            }
            p.displayClientMessage(Component.translatable("mince.trip.arrow", arrow(way, p.getYRot()), distance).withStyle(ChatFormatting.GOLD), true);
        }
    }

    /** Šipka podle toho, kam se hráč dívá. */
    public static String arrow(Vec3 way, float yaw) {
        double turn = Math.toDegrees(Math.atan2(-way.x, way.z)) - yaw;
        return String.valueOf("⬆⬈➡⬊⬇⬋⬅⬉".charAt(Math.floorMod(Math.round(turn / 45), 8)));
    }

    // --- ochrana místa: všechno se po výpravě vrátí, proto se tu nestaví ani nebourá ---

    private static boolean inside(LevelAccessor any, BlockPos pos) {
        if (!(any instanceof ServerLevel level) || level != level.getServer().overworld()) return false;
        BlockPos c = ExpeditionData.get(level).center;
        return c != null && Math.max(Math.abs(pos.getX() - c.getX()), Math.abs(pos.getZ() - c.getZ())) <= ExpeditionSite.OUTER;
    }

    private static boolean deny(@Nullable Player player, LevelAccessor level, BlockPos pos) {
        if (!inside(level, pos)) return false;
        if (player != null) player.displayClientMessage(Component.translatable("mince.trip.protected").withStyle(ChatFormatting.RED), true);
        return true;
    }

    @SubscribeEvent
    public static void onBreak(BlockEvent.BreakEvent event) {
        if (deny(event.getPlayer(), event.getLevel(), event.getPos())) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (deny(event.getEntity() instanceof Player p ? p : null, event.getLevel(), event.getPos())) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onUseOnBlock(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !inside(level, event.getPos())) return;
        if (!(event.getLevel().getBlockState(event.getPos()).getBlock() instanceof ChestBlock)) {
            // Zakázané je jen použití na blok (položit, zapálit); jíst a střílet jde dál
            if (!event.getItemStack().isEmpty()) event.setUseItem(Event.Result.DENY);
            event.setUseBlock(Event.Result.DENY);
        } else if (!ExpeditionData.get(level).defeated) {
            event.getEntity().displayClientMessage(Component.translatable("mince.trip.locked").withStyle(ChatFormatting.RED), true);
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.FAIL);
        }
    }

    @SubscribeEvent
    public static void onBucket(FillBucketEvent event) {
        if (event.getTarget() instanceof BlockHitResult hit && deny(event.getEntity(), event.getLevel(), hit.getBlockPos())) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onUseItem(PlayerInteractEvent.RightClickItem event) {
        if (event.getItemStack().getItem() instanceof BucketItem && deny(event.getEntity(), event.getLevel(), event.getPos())) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onExplosion(ExplosionEvent.Detonate event) {
        event.getAffectedBlocks().removeIf(p -> inside(event.getLevel(), p));
    }

    @SubscribeEvent
    public static void onGriefing(EntityMobGriefingEvent event) {
        if (event.getEntity() != null && !(event.getEntity() instanceof Player) && inside(event.getEntity().level(), event.getEntity().blockPosition())) event.setResult(Event.Result.DENY);
    }
}
