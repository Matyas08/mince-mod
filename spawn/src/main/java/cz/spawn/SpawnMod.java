package cz.spawn;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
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

import java.util.Collection;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;

/**
 * /spawn přenese hráče na spawn světa, /tpa k jinému hráči, když to přijme, a /back zpátky na místo, odkud odešel.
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

    private static final int ASK = 1200; // žádost o /tpa platí minutu
    /** Komu přišla žádost -> od koho a do kterého ticku platí. */
    private static final Map<UUID, Map<UUID, Integer>> ASKED = new HashMap<>();

    private enum Kind { SPAWN, BACK, FRIEND }

    private record Trip(Kind kind, UUID friend, Vec3 from, float health, int end) {}

    public SpawnMod() {
        MinecraftForge.EVENT_BUS.register(SpawnMod.class);
    }

    @SubscribeEvent
    public static void onCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("spawn").executes(c -> start(c.getSource().getPlayerOrException(), Kind.SPAWN)));
        event.getDispatcher().register(Commands.literal("back").executes(c -> start(c.getSource().getPlayerOrException(), Kind.BACK)));
        event.getDispatcher().register(Commands.literal("tpa").then(name(CommandSourceStack::getOnlinePlayerNames).executes(c -> ask(c.getSource().getPlayerOrException(), StringArgumentType.getString(c, "jmeno")))));
        for (String word : List.of("tpaccept", "prijmout")) event.getDispatcher().register(answer(word, true));
        for (String word : List.of("tpdeny", "odmitnout")) event.getDispatcher().register(answer(word, false));
    }

    private static RequiredArgumentBuilder<CommandSourceStack, String> name(Function<CommandSourceStack, Collection<String>> names) {
        return Commands.argument("jmeno", StringArgumentType.word()).suggests((c, b) -> SharedSuggestionProvider.suggest(names.apply(c.getSource()), b));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> answer(String word, boolean yes) {
        return Commands.literal(word).executes(c -> answer(c.getSource().getPlayerOrException(), null, yes))
                .then(name(CommandSourceStack::getOnlinePlayerNames).executes(c -> answer(c.getSource().getPlayerOrException(), StringArgumentType.getString(c, "jmeno"), yes)));
    }

    private static int ask(ServerPlayer player, String name) {
        ServerPlayer friend = player.server.getPlayerList().getPlayerByName(name);
        if (friend == null) return say(player, false, "Hráč " + name + " teď není ve hře");
        if (friend == player) return say(player, false, "K sobě se přenést nemůžeš");
        int now = player.server.getTickCount();
        Map<UUID, Integer> waiting = ASKED.computeIfAbsent(friend.getUUID(), k -> new LinkedHashMap<>());
        if (waiting.getOrDefault(player.getUUID(), 0) > now) return say(player, false, "Žádost už jsi poslal, počkej na odpověď");
        waiting.remove(player.getUUID()); // nová žádost patří na konec
        waiting.put(player.getUUID(), now + ASK);
        String me = player.getGameProfile().getName();
        friend.sendSystemMessage(Component.literal(me + " se chce přenést k tobě.  ").withStyle(ChatFormatting.YELLOW)
                .append(button("[Přijmout]", ChatFormatting.GREEN, "/tpaccept " + me)).append("  ").append(button("[Odmítnout]", ChatFormatting.RED, "/tpdeny " + me)));
        friend.playNotifySound(SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.8f, 1);
        return say(player, true, "Žádost odeslána, čeká se na odpověď. Platí minutu, " + friend.getGameProfile().getName() + " ji musí přijmout");
    }

    private static Component button(String text, ChatFormatting color, String command) {
        return Component.literal(text).withStyle(s -> s.withColor(color).withBold(true).withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, command))
                .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.literal(command))));
    }

    /** Bez jména se odpovídá na poslední žádost. */
    private static int answer(ServerPlayer player, String name, boolean yes) {
        Map<UUID, Integer> waiting = ASKED.getOrDefault(player.getUUID(), Map.of());
        int now = player.server.getTickCount();
        ServerPlayer from = null;
        for (Map.Entry<UUID, Integer> e : waiting.entrySet()) {
            ServerPlayer p = e.getValue() > now ? player.server.getPlayerList().getPlayer(e.getKey()) : null;
            if (p != null && (name == null || p.getGameProfile().getName().equalsIgnoreCase(name))) from = p;
        }
        if (from == null) return say(player, false, "Žádná taková žádost nečeká");
        String who = from.getGameProfile().getName(), me = player.getGameProfile().getName();
        if (yes && TRIPS.containsKey(from.getUUID())) return say(player, false, who + " se zrovna přenáší jinam, zkus to za chvilku");
        waiting.remove(from.getUUID());
        if (!yes) {
            say(from, false, me + " tvoji žádost nepřijímá");
            return say(player, true, "Žádost je odmítnutá");
        }
        go(from, Kind.FRIEND, player.getUUID(), "k hráči " + me);
        return say(player, true, "Žádost je přijatá, " + who + " za chvilku dorazí. Zůstaň stát na zemi");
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

    private static int start(ServerPlayer player, Kind kind) {
        if (TRIPS.containsKey(player.getUUID())) return say(player, false, "Už jsi na cestě");
        if (kind == Kind.BACK && !data(player).contains("zpet")) return say(player, false, "Není kam se vrátit. Nejdřív použij /spawn nebo /tpa");
        return go(player, kind, null, kind == Kind.BACK ? "zpátky" : "na spawn");
    }

    private static int go(ServerPlayer player, Kind kind, UUID friend, String where) {
        TRIPS.put(player.getUUID(), new Trip(kind, friend, player.position(), player.getHealth(), player.server.getTickCount() + WAIT));
        return say(player, true, "Nehýbej se, za " + WAIT / 20 + " sekundy tě to přenese " + where + "...");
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
                switch (trip.kind) {
                    case SPAWN -> spawn(player);
                    case BACK -> back(player);
                    case FRIEND -> friend(player, event.getServer().getPlayerList().getPlayer(trip.friend));
                }
            }
        }
    }

    private static void spawn(ServerPlayer player) {
        ServerLevel level = player.server.overworld();
        Vec3 to = Vec3.atBottomCenterOf(level.getSharedSpawnPos());
        // Když bod spawnu něco zakrývá, najde se nejbližší volné místo nad ním
        while (to.y < level.getMaxBuildHeight() && !free(player, level, to)) to = to.add(0, 1, 0);
        boolean near = player.level() == level && player.position().distanceTo(to) < NEAR;
        if (!near || !data(player).contains("zpet")) remember(player);
        move(player, level, to, level.getSharedSpawnAngle(), 0);
        say(player, true, "Jsi na spawnu. Zpátky se dostaneš přes /back");
    }

    /** Uloží místo pro /back. */
    private static void remember(ServerPlayer player) {
        CompoundTag t = new CompoundTag();
        t.putString("dim", player.level().dimension().location().toString());
        t.putDouble("x", player.getX());
        t.putDouble("y", player.getY());
        t.putDouble("z", player.getZ());
        t.putFloat("yaw", player.getYRot());
        t.putFloat("pitch", player.getXRot());
        data(player).put("zpet", t);
    }

    private static void friend(ServerPlayer player, ServerPlayer friend) {
        if (friend == null || !friend.isAlive()) {
            say(player, false, "Není ke komu se přenést, hráč už není ve hře");
            return;
        }
        // Ke komukoli ve vzduchu nebo v lávě by to byl přenos na smrt
        if (!(friend.onGround() || friend.isInWater() || friend.onClimbable()) || !free(player, friend.serverLevel(), friend.position())) {
            say(player, false, friend.getGameProfile().getName() + " není na bezpečném místě. Zkuste to znovu na pevné zemi");
            return;
        }
        remember(player);
        move(player, friend.serverLevel(), friend.position(), friend.getYRot(), 0);
        say(player, true, "Jsi u hráče " + friend.getGameProfile().getName() + ". Zpátky se dostaneš přes /back");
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
        ASKED.remove(event.getEntity().getUUID());
        ASKED.values().forEach(m -> m.remove(event.getEntity().getUUID()));
    }

    @SubscribeEvent
    public static void onStop(ServerStoppedEvent event) {
        TRIPS.clear();
        ASKED.clear();
    }
}
