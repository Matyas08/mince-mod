package cz.spawn;

import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * /spawn přenese hráče na spawn světa, /back zpátky na místo, odkud odešel.
 * Texty jsou přímo tady (ne v překladech), aby mod stačil jen na serveru.
 */
@Mod(SpawnMod.ID)
public final class SpawnMod {
    public static final String ID = "spawn";
    private static final String PERSISTED = "PlayerPersisted"; // tuto část dat Forge kopíruje při oživení
    private static final int WAIT = 60; // 3 sekundy bez pohybu
    /** Tak blízko spawnu se místo pro /back nepřepisuje, aby druhé /spawn ve městě nesmazalo cestu zpátky. */
    private static final double NEAR = 64;
    private static final Map<UUID, Trip> TRIPS = new HashMap<>();

    private record Trip(boolean back, Vec3 from, float health, int end) {}

    public SpawnMod() {
        MinecraftForge.EVENT_BUS.register(SpawnMod.class);
    }

    @SubscribeEvent
    public static void onCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("spawn").executes(c -> start(c.getSource().getPlayerOrException(), false)));
        event.getDispatcher().register(Commands.literal("back").executes(c -> start(c.getSource().getPlayerOrException(), true)));
    }

    /** Data uložená s hráčem; tuhle část Forge kopíruje i po smrti. */
    private static CompoundTag data(ServerPlayer player) {
        CompoundTag root = player.getPersistentData(), kept = root.getCompound(PERSISTED), data = kept.getCompound(ID);
        root.put(PERSISTED, kept);
        kept.put(ID, data);
        return data;
    }

    private static int say(ServerPlayer player, boolean ok, String text) {
        player.sendSystemMessage(Component.literal(text).withStyle(ok ? ChatFormatting.GREEN : ChatFormatting.RED));
        return ok ? 1 : 0;
    }

    private static int start(ServerPlayer player, boolean back) {
        if (TRIPS.containsKey(player.getUUID())) return say(player, false, "Už jsi na cestě");
        if (back && !data(player).contains("zpet")) return say(player, false, "Není kam se vrátit. Nejdřív použij /spawn");
        TRIPS.put(player.getUUID(), new Trip(back, player.position(), player.getHealth(), player.server.getTickCount() + WAIT));
        return say(player, true, "Nehýbej se, za " + WAIT / 20 + " sekundy tě to přenese " + (back ? "zpátky" : "na spawn") + "...");
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ServerTickEvent.Post event) {
        for (Iterator<Map.Entry<UUID, Trip>> it = TRIPS.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<UUID, Trip> e = it.next();
            ServerPlayer player = event.getServer().getPlayerList().getPlayer(e.getKey());
            Trip trip = e.getValue();
            if (player == null || !player.isAlive()) {
                it.remove();
            } else if (player.position().distanceToSqr(trip.from) > 0.25 || player.getHealth() < trip.health) {
                it.remove();
                say(player, false, "Přenos se zrušil kvůli pohybu nebo zranění. Zkus to znovu");
            } else if (event.getServer().getTickCount() >= trip.end) {
                it.remove();
                if (trip.back) back(player);
                else spawn(player);
            }
        }
    }

    private static void spawn(ServerPlayer player) {
        ServerLevel level = player.server.overworld();
        Vec3 to = Vec3.atBottomCenterOf(level.getSharedSpawnPos());
        // Když bod spawnu něco zakrývá, najde se nejbližší volné místo nad ním
        while (to.y < level.getMaxBuildHeight() && !free(player, level, to)) to = to.add(0, 1, 0);
        CompoundTag data = data(player);
        boolean near = player.level() == level && player.position().distanceTo(to) < NEAR;
        if (!near || !data.contains("zpet")) {
            CompoundTag t = new CompoundTag();
            t.putString("dim", player.level().dimension().location().toString());
            t.putDouble("x", player.getX());
            t.putDouble("y", player.getY());
            t.putDouble("z", player.getZ());
            t.putFloat("yaw", player.getYRot());
            t.putFloat("pitch", player.getXRot());
            data.put("zpet", t);
        }
        move(player, level, to, level.getSharedSpawnAngle(), 0);
        say(player, true, "Jsi na spawnu. Zpátky se dostaneš přes /back");
    }

    private static void back(ServerPlayer player) {
        CompoundTag t = data(player).getCompound("zpet");
        ResourceLocation id = ResourceLocation.tryParse(t.getString("dim"));
        ServerLevel level = id == null ? null : player.server.getLevel(ResourceKey.create(Registries.DIMENSION, id));
        Vec3 to = new Vec3(t.getDouble("x"), t.getDouble("y"), t.getDouble("z"));
        if (level == null || !free(player, level, to)) {
            say(player, false, "Místo, odkud jsi odešel, je teď zastavěné nebo zalité lávou");
            return;
        }
        data(player).remove("zpet");
        move(player, level, to, t.getFloat("yaw"), t.getFloat("pitch"));
        say(player, true, "Jsi zpátky");
    }

    private static boolean free(ServerPlayer player, ServerLevel level, Vec3 to) {
        return level.noCollision(player, player.getDimensions(player.getPose()).makeBoundingBox(to).deflate(0.05))
                && !level.getFluidState(BlockPos.containing(to)).is(FluidTags.LAVA);
    }

    /** Přenese hráče i ochočené mazlíčky, kteří ho zrovna následují. */
    private static void move(ServerPlayer player, ServerLevel level, Vec3 to, float yaw, float pitch) {
        List<TamableAnimal> pets = player.level().getEntitiesOfClass(TamableAnimal.class, player.getBoundingBox().inflate(10),
                p -> p.isOwnedBy(player) && !p.isOrderedToSit() && !p.isPassenger() && !p.isLeashed());
        player.stopRiding();
        player.teleportTo(level, to.x, to.y, to.z, yaw, pitch);
        player.resetFallDistance();
        for (TamableAnimal pet : pets) pet.teleportTo(level, to.x, to.y, to.z, Set.of(), pet.getYRot(), 0);
        level.playSound(null, player.blockPosition(), SoundEvents.PLAYER_TELEPORT, SoundSource.PLAYERS, 0.8f, 1);
        level.sendParticles(ParticleTypes.PORTAL, to.x, to.y + 1, to.z, 60, 0.4, 0.8, 0.4, 0.2);
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        TRIPS.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onStop(ServerStoppedEvent event) {
        TRIPS.clear();
    }
}
