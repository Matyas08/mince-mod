package cz.mince;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Domov: nastavení je zdarma, teleport stojí zlatou minci a je omezený na den.
 * Vylepšení: 2. úroveň zkrátí čekání a po příchodu léčí, 3. úroveň přidá druhý domov.
 */
public final class Homes {
    public static final int[] UPGRADE_GOLD = {0, 3, 6}; // cena za 2. a 3. úroveň
    private static final Map<UUID, Trip> TRIPS = new HashMap<>();

    private record Trip(int slot, Vec3 from, float health, int start, int end) {}

    private Homes() {}

    @SubscribeEvent
    public static void onCommands(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> d = event.getDispatcher();
        d.register(slots(Commands.literal("sethome"), true));
        d.register(Commands.literal("nastavit").then(slots(Commands.literal("domov"), true)));
        for (String name : List.of("home", "domov")) {
            d.register(slots(Commands.literal(name), false)
                    .then(Commands.literal("info").executes(c -> info(c.getSource().getPlayerOrException())))
                    .then(Commands.literal("upgrade").executes(c -> upgrade(c.getSource().getPlayerOrException())))
                    .then(Commands.literal("vylepsit").executes(c -> upgrade(c.getSource().getPlayerOrException()))));
        }
    }

    private static LiteralArgumentBuilder<CommandSourceStack> slots(LiteralArgumentBuilder<CommandSourceStack> node, boolean set) {
        return node.executes(c -> run(c.getSource().getPlayerOrException(), 1, set))
                .then(Commands.argument("number", IntegerArgumentType.integer(1, 2))
                        .executes(c -> run(c.getSource().getPlayerOrException(), IntegerArgumentType.getInteger(c, "number"), set)));
    }

    private static int run(ServerPlayer player, int slot, boolean set) {
        return (set ? set(player, slot) : go(player, slot)) ? 1 : 0;
    }

    private static CompoundTag data(ServerPlayer player) {
        CompoundTag all = PlayerStore.forever(player);
        CompoundTag home = all.getCompound("home");
        all.put("home", home);
        return home;
    }

    public static int level(ServerPlayer player) {
        return Math.max(1, data(player).getInt("level"));
    }

    private static boolean say(ServerPlayer player, boolean ok, String key, Object... args) {
        MutableComponent text = Component.translatable("mince.home." + key, args);
        player.sendSystemMessage(text.withStyle(ok ? ChatFormatting.GREEN : ChatFormatting.RED));
        return ok;
    }

    public static boolean set(ServerPlayer player, int slot) {
        if (slot == 2 && level(player) < 3) return say(player, false, "second_locked");
        CompoundTag t = new CompoundTag();
        t.putString("dim", player.level().dimension().location().toString());
        t.putDouble("x", player.getX());
        t.putDouble("y", player.getY());
        t.putDouble("z", player.getZ());
        t.putFloat("yaw", player.getYRot());
        data(player).put("home" + slot, t);
        return say(player, true, "set", slot, left(player));
    }

    public static int left(ServerPlayer player) {
        return Math.max(0, Config.HOME_DAILY.get() - PlayerStore.get(player, "home"));
    }

    /** Ověří podmínky a spustí odpočet; platí se až při samotném přenesení. */
    public static boolean go(ServerPlayer player, int slot) {
        if (TRIPS.containsKey(player.getUUID())) return say(player, false, "already");
        if (!check(player, slot)) return false;
        int now = player.server.getTickCount();
        int wait = level(player) >= 2 ? 40 : 100;
        TRIPS.put(player.getUUID(), new Trip(slot, player.position(), player.getHealth(), now, now + wait));
        return say(player, true, "wait", wait / 20);
    }

    private static boolean check(ServerPlayer player, int slot) {
        if (!data(player).contains("home" + slot)) return say(player, false, "none", slot);
        if (left(player) <= 0) return say(player, false, "limit", Config.HOME_DAILY.get());
        if (Wallet.balance(player) < Config.HOME_PRICE.get()) return say(player, false, "poor");
        return true;
    }

    public static int upgrade(ServerPlayer player) {
        int level = level(player);
        if (level >= 3) {
            say(player, false, "max");
            return 0;
        }
        int price = UPGRADE_GOLD[level];
        if (!Wallet.pay(player, price * Wallet.GOLD)) {
            say(player, false, "upgrade_poor", price);
            return 0;
        }
        data(player).putInt("level", level + 1);
        player.playNotifySound(SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.8f, 1);
        say(player, true, "upgraded." + (level + 1));
        return 1;
    }

    private static int info(ServerPlayer player) {
        int level = level(player);
        say(player, true, "info", level, left(player), Config.HOME_DAILY.get());
        if (level < 3) player.sendSystemMessage(Component.translatable("mince.home.next." + (level + 1), UPGRADE_GOLD[level]).withStyle(ChatFormatting.GRAY));
        return 1;
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ServerTickEvent.Post event) {
        for (Iterator<Map.Entry<UUID, Trip>> it = TRIPS.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<UUID, Trip> e = it.next();
            ServerPlayer player = event.getServer().getPlayerList().getPlayer(e.getKey());
            Trip trip = e.getValue();
            if (player == null || !player.isAlive()) {
                it.remove();
                continue;
            }
            if (player.position().distanceToSqr(trip.from) > 0.25 || player.getHealth() < trip.health) {
                it.remove();
                say(player, false, "moved");
                continue;
            }
            int now = event.getServer().getTickCount();
            double angle = (now - trip.start) * 0.35, y = 2.0 * (now - trip.start) / (trip.end - trip.start);
            for (int i = 0; i < 2; i++) {
                player.serverLevel().sendParticles(ParticleTypes.WITCH, player.getX() + Math.cos(angle + i * Math.PI) * 0.8, player.getY() + y,
                        player.getZ() + Math.sin(angle + i * Math.PI) * 0.8, 1, 0, 0, 0, 0);
            }
            if (now >= trip.end) {
                it.remove();
                teleport(player, trip.slot);
            }
        }
    }

    private static void teleport(ServerPlayer player, int slot) {
        if (!check(player, slot)) return;
        CompoundTag t = data(player).getCompound("home" + slot);
        ServerLevel level = player.server.getLevel(ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse(t.getString("dim"))));
        Vec3 to = new Vec3(t.getDouble("x"), t.getDouble("y"), t.getDouble("z"));
        // Kdyby domov někdo mezitím zazdil, hráč o minci nepřijde
        if (level == null || !level.noCollision(player, player.getDimensions(player.getPose()).makeBoundingBox(to).deflate(0.05))
                || level.getFluidState(BlockPos.containing(to)).is(net.minecraft.tags.FluidTags.LAVA)) {
            say(player, false, "blocked");
            return;
        }
        Wallet.pay(player, Config.HOME_PRICE.get());
        PlayerStore.add(player, "home", 1);
        // Mazlíčci, kteří hráče následují, jdou s ním
        List<TamableAnimal> pets = player.level().getEntitiesOfClass(TamableAnimal.class, player.getBoundingBox().inflate(10),
                p -> p.isOwnedBy(player) && !p.isOrderedToSit() && !p.isPassenger() && !p.isLeashed());
        player.stopRiding();
        player.teleportTo(level, to.x, to.y, to.z, t.getFloat("yaw"), 0);
        for (TamableAnimal pet : pets) pet.teleportTo(level, to.x, to.y, to.z, Set.of(), pet.getYRot(), 0);
        level.playSound(null, player.blockPosition(), SoundEvents.PLAYER_TELEPORT, SoundSource.PLAYERS, 0.8f, 1);
        level.sendParticles(ParticleTypes.PORTAL, to.x, to.y + 1, to.z, 60, 0.4, 0.8, 0.4, 0.2);
        if (level(player) >= 2) player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 200, 1));
        say(player, true, "arrived", left(player));
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        TRIPS.remove(event.getEntity().getUUID());
    }
}
