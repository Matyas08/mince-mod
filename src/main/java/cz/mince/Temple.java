package cz.mince;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Vstup do chrámu voidu se platí. Kdo nemá zaplaceno nebo mu vypršel čas, ocitne se před dveřmi. */
public final class Temple {
    private static final String PAID = "chram";
    private static final Map<UUID, ServerBossEvent> BARS = new HashMap<>();

    private Temple() {}

    @SubscribeEvent
    public static void onTick(TickEvent.ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % 5 != 0) return;
        ServerLevel level = event.getServer().overworld();
        SpawnData data = SpawnData.get(level);
        if (event.getServer().getTickCount() % 40 == 0 && data.center != null && data.radius == SpawnBuilder.RADIUS) fillGate(level, data.center);
        boolean open = data.center == null || data.radius != SpawnBuilder.RADIUS || Config.TEMPLE_PRICE.get() <= 0;
        for (ServerPlayer player : event.getServer().getPlayerList().getPlayers()) {
            if (open || player.level() != level || !player.isAlive() || player.isCreative() || player.isSpectator() || !inside(data.center, player)) {
                hide(player.getUUID());
                continue;
            }
            long left = PlayerStore.forever(player).getLong(PAID) - System.currentTimeMillis();
            if (left > 0) show(player, left);
            else leave(level, data.center, player);
        }
    }

    /** Vchod se zavře i v hotovém městě; když je vstup zdarma, brána zmizí. */
    private static void fillGate(ServerLevel level, BlockPos center) {
        BlockPos middle = center.offset(0, 1, SpawnBuilder.TEMPLE_Z + 8);
        if (!level.isPositionEntityTicking(middle) || !level.hasChunksAt(middle.offset(-1, 0, 0), middle.offset(1, 0, 0))
                || !level.getBlockState(middle.offset(0, 4, 1)).is(Blocks.CRYING_OBSIDIAN)) return;
        BlockState gate = MinceMod.VOID_GATE.get().defaultBlockState();
        boolean closed = Config.TEMPLE_PRICE.get() > 0;
        for (BlockPos p : BlockPos.betweenClosed(middle.offset(-1, 0, 0), middle.offset(1, 3, 0))) {
            BlockState now = level.getBlockState(p);
            if (closed && now.isAir()) level.setBlock(p, gate, Block.UPDATE_CLIENTS);
            else if (!closed && now.is(gate.getBlock())) level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    /** Kliknutí na bránu: ven smí každý, dovnitř ten, kdo zaplatil nebo je v kreativu. */
    static void gate(ServerPlayer player, BlockPos pos) {
        SpawnData data = SpawnData.get(player.serverLevel());
        if (data.center == null || player.level() != player.server.overworld() || pos.getZ() != data.center.getZ() + SpawnBuilder.TEMPLE_Z + 8) return;
        if (player.getZ() < pos.getZ() + 0.5) move(player, data.center, 11, 0);
        else if (player.isCreative()) {
            player.displayClientMessage(Component.translatable("mince.temple.creative").withStyle(ChatFormatting.LIGHT_PURPLE), true);
            move(player, data.center, 6, 180);
        } else if (PlayerStore.forever(player).getLong(PAID) > System.currentTimeMillis()) move(player, data.center, 6, 180);
        else ask(player);
    }

    private static void move(ServerPlayer player, BlockPos center, int z, float yaw) {
        player.teleportTo(player.serverLevel(), center.getX() + 0.5, center.getY() + 1, center.getZ() + SpawnBuilder.TEMPLE_Z + z + 0.5, yaw, 0);
        player.resetFallDistance();
        player.playNotifySound(SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.5f, 1.2f);
    }

    private static boolean inside(BlockPos center, ServerPlayer player) {
        double x = player.getX() - center.getX() - 0.5, y = player.getY() - center.getY(), z = player.getZ() - center.getZ() - 0.5 - SpawnBuilder.TEMPLE_Z;
        return x * x + z * z < 8.2 * 8.2 && y > -8 && y < 17;
    }

    private static void show(ServerPlayer player, long left) {
        ServerBossEvent bar = BARS.computeIfAbsent(player.getUUID(), k -> new ServerBossEvent(Component.empty(), BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.PROGRESS));
        // Po oživení nebo novém připojení je to jiný objekt hráče
        if (!bar.getPlayers().contains(player)) {
            bar.removeAllPlayers();
            bar.addPlayer(player);
        }
        long seconds = (left + 999) / 1000;
        bar.setName(Component.translatable("mince.temple.left", "%d:%02d".formatted(seconds / 60, seconds % 60)));
        bar.setProgress(Math.clamp(left / (Config.TEMPLE_MINUTES.get() * 60_000f), 0, 1));
    }

    private static void hide(UUID player) {
        ServerBossEvent bar = BARS.remove(player);
        if (bar != null) bar.removeAllPlayers();
    }

    private static void leave(ServerLevel level, BlockPos center, ServerPlayer player) {
        boolean expired = BARS.containsKey(player.getUUID());
        hide(player.getUUID());
        player.closeContainer();
        player.teleportTo(level, center.getX() + 0.5, center.getY() + 1, center.getZ() + SpawnBuilder.TEMPLE_Z + 12.5, 180, 0);
        player.resetFallDistance();
        player.playNotifySound(SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.7f, 0.7f);
        if (expired) player.sendSystemMessage(Component.translatable("mince.temple.expired").withStyle(ChatFormatting.LIGHT_PURPLE));
        Gui.later(player, () -> ask(player));
    }

    private static void ask(ServerPlayer player) {
        Component price = Wizard.coins(Config.TEMPLE_PRICE.get());
        Gui.open(player, Component.translatable("mince.temple.title"), 1, gui -> {
            gui.button(3, Gui.icon(new ItemStack(MinceMod.SILVER_COIN.get()), Component.translatable("mince.temple.pay", price).withStyle(ChatFormatting.GREEN),
                    Component.translatable("mince.temple.lore", Config.TEMPLE_MINUTES.get())), Temple::pay);
            gui.button(5, Gui.icon(new ItemStack(Items.BARRIER), Component.translatable("mince.temple.no").withStyle(ChatFormatting.RED)), ServerPlayer::closeContainer);
        });
    }

    static void pay(ServerPlayer player) {
        player.closeContainer();
        if (PlayerStore.forever(player).getLong(PAID) > System.currentTimeMillis() || !Wizard.charge(player, Config.TEMPLE_PRICE.get())) return;
        PlayerStore.forever(player).putLong(PAID, System.currentTimeMillis() + Config.TEMPLE_MINUTES.get() * 60_000L);
        player.sendSystemMessage(Component.translatable("mince.temple.opened", Config.TEMPLE_MINUTES.get()).withStyle(ChatFormatting.LIGHT_PURPLE));
        player.playNotifySound(SoundEvents.RESPAWN_ANCHOR_CHARGE, SoundSource.BLOCKS, 1, 0.8f);
        SpawnData data = SpawnData.get(player.serverLevel());
        if (data.center != null && player.level() == player.server.overworld() && player.blockPosition().closerThan(data.center.offset(0, 1, SpawnBuilder.TEMPLE_Z + 9), 12)) move(player, data.center, 6, 180);
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        hide(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onStop(ServerStoppedEvent event) {
        BARS.clear();
    }
}
