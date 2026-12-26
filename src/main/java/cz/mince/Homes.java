package cz.mince;

import com.mojang.brigadier.CommandDispatcher;
import cz.mince.town.HomeGuards;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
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
import net.minecraft.world.item.Items;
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
import java.util.function.Predicate;

/**
 * Domov: nastavení i teleport jsou zdarma, mezi teleporty se ale musí počkat.
 * Každý má jeden domov a na pozemku kolem něj smí něco dělat jen on a jeho kamarádi.
 * Vylepšení: 2. úroveň zkrátí čekání a po příchodu léčí, 3. úroveň zvětší pozemek o polovinu.
 */
public final class Homes {
    public static final int[] UPGRADE_GOLD = {0, 3, 6}; // cena za 2. a 3. úroveň
    private static final Map<UUID, Trip> TRIPS = new HashMap<>();

    private record Trip(Vec3 from, float health, int start, int end) {}

    private Homes() {}

    @SubscribeEvent
    public static void onCommands(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> d = event.getDispatcher();
        d.register(node("sethome", Homes::set));
        d.register(node("delhome", Homes::remove));
        d.register(Commands.literal("nastavit").then(node("domov", Homes::set)));
        d.register(Commands.literal("zrusit").then(node("domov", Homes::remove)));
        for (String name : List.of("home", "domov")) {
            d.register(node(name, Homes::go).then(node("info", Homes::info)).then(node("upgrade", Homes::upgrade))
                    .then(node("vylepsit", Homes::upgrade)).then(node("zrusit", Homes::remove))
                    .then(node("strazce", p -> hire(p, HomeGuards.count(p) % 2 == 1)).then(node("sermir", p -> hire(p, false))).then(node("lucistnik", p -> hire(p, true)))
                            .then(node("sem", p -> HomeGuards.call(p) ? say(p, true, "guard_here") : say(p, false, "guard_none")))
                            .then(node("propustit", p -> HomeGuards.dismiss(p) ? say(p, true, "guard_gone") : say(p, false, "guard_none")))));
        }
        for (String name : List.of("kamarad", "friend")) {
            d.register(node(name, Homes::listFriends)
                    .then(Commands.literal("odebrat").then(Commands.argument("jmeno", StringArgumentType.word())
                            .suggests((c, b) -> SharedSuggestionProvider.suggest(HomeData.get(c.getSource().getServer()).friends(c.getSource().getPlayerOrException().getUUID()).values(), b))
                            .executes(c -> friend(c.getSource().getPlayerOrException(), StringArgumentType.getString(c, "jmeno"), false) ? 1 : 0)))
                    .then(Commands.argument("jmeno", StringArgumentType.word())
                            .suggests((c, b) -> SharedSuggestionProvider.suggest(c.getSource().getOnlinePlayerNames(), b))
                            .executes(c -> friend(c.getSource().getPlayerOrException(), StringArgumentType.getString(c, "jmeno"), true) ? 1 : 0)));
        }
    }

    private static LiteralArgumentBuilder<CommandSourceStack> node(String name, Predicate<ServerPlayer> action) {
        return Commands.literal(name).executes(c -> action.test(c.getSource().getPlayerOrException()) ? 1 : 0);
    }

    /** Najme strážce na místo, kde majitel na svém pozemku stojí. */
    private static boolean hire(ServerPlayer player, boolean archer) {
        HomeData.Claim claim = HomeData.get(player.server).of(player.getUUID());
        if (claim == null) return say(player, false, "none");
        if (!claim.contains(player.level().dimension().location().toString(), player.blockPosition(), 0)) return say(player, false, "guard_away");
        if (HomeGuards.count(player) >= HomeGuards.limit()) return say(player, false, "guard_max", HomeGuards.limit());
        int price = player.hasInfiniteMaterials() ? 0 : Config.HOME_GUARD_IRON.get();
        var bag = player.getInventory();
        if (bag.countItem(Items.RAW_IRON) + bag.countItem(Items.IRON_INGOT) < price) return say(player, false, "guard_poor", price);
        if (!HomeGuards.hire(player, archer)) return say(player, false, "guard_blocked");
        // Nejdřív surové železo, ingoty až když nestačí
        for (int i = 0; i < 2; i++) {
            var iron = i == 0 ? Items.RAW_IRON : Items.IRON_INGOT;
            // Nula by u této metody znamenala jen spočítat, ne vzít
            if (price > 0) price -= bag.clearOrCountMatchingItems(s -> s.is(iron), price, player.inventoryMenu.getCraftSlots());
        }
        player.containerMenu.broadcastChanges();
        player.playNotifySound(SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.8f, 1);
        return say(player, true, "guard_hired", HomeGuards.count(player), HomeGuards.limit());
    }

    /** Povolí nebo zakáže jinému hráči dělat na pozemku všechno jako majitel. */
    public static boolean friend(ServerPlayer player, String name, boolean add) {
        HomeData homes = HomeData.get(player.server);
        UUID who = null;
        for (Map.Entry<UUID, String> e : homes.friends(player.getUUID()).entrySet()) if (e.getValue().equalsIgnoreCase(name)) who = e.getKey();
        if (!add) {
            if (who == null) return say(player, false, "friend_none", name);
            homes.unfriend(player.getUUID(), who);
            return say(player, true, "friend_removed", name);
        }
        Map.Entry<UUID, String> found = PostOffice.get(player.server).find(name);
        if (found == null) return say(player, false, "friend_unknown", name);
        if (found.getKey().equals(player.getUUID())) return say(player, false, "friend_self");
        homes.befriend(player.getUUID(), found.getKey(), found.getValue());
        ServerPlayer pal = player.server.getPlayerList().getPlayer(found.getKey());
        if (pal != null) say(pal, true, "friend_you", player.getGameProfile().getName());
        return say(player, true, "friend_added", found.getValue());
    }

    private static boolean listFriends(ServerPlayer player) {
        var names = HomeData.get(player.server).friends(player.getUUID()).values();
        return names.isEmpty() ? say(player, false, "friends_empty") : say(player, true, "friends", String.join(", ", names));
    }

    private static int radius(int level) {
        return Config.HOME_RADIUS.get() * (level >= 3 ? 3 : 2) / 2;
    }

    /** Vyhradí pozemek kolem uloženého domova; vrátí klíč důvodu, proč to nejde, nebo null. */
    private static String claim(ServerPlayer player, String dim, BlockPos center, int level) {
        HomeData homes = HomeData.get(player.server);
        var claim = new HomeData.Claim(player.getGameProfile().getName(), dim, center, radius(level));
        if (homes.collides(player.getUUID(), claim)) return "too_close";
        if (dim.equals(net.minecraft.world.level.Level.OVERWORLD.location().toString())
                && SpawnData.isProtected(player.server.overworld(), center, claim.radius() + Config.PROTECTION.get())) return "spawn_close";
        homes.put(player.getUUID(), claim);
        return null;
    }

    /** Domovy z verzí před 1.6 pozemek ještě nemají. */
    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !data(player).contains("home1")) return;
        CompoundTag t = data(player).getCompound("home1");
        if (claim(player, t.getString("dim"), BlockPos.containing(t.getDouble("x"), t.getDouble("y"), t.getDouble("z")), level(player)) != null
                && HomeData.get(player.server).of(player.getUUID()) == null) say(player, false, "unprotected");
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

    public static boolean set(ServerPlayer player) {
        String dim = player.level().dimension().location().toString();
        String problem = claim(player, dim, player.blockPosition(), level(player));
        if (problem != null) return say(player, false, problem);
        CompoundTag t = new CompoundTag();
        t.putString("dim", dim);
        t.putDouble("x", player.getX());
        t.putDouble("y", player.getY());
        t.putDouble("z", player.getZ());
        t.putFloat("yaw", player.getYRot());
        data(player).put("home1", t);
        HomeGuards.moved(player);
        TRIPS.remove(player.getUUID());
        return say(player, true, "set", radius(level(player)));
    }

    /** Zruší místo i ochranu pozemku; koupená vylepšení, kamarádi a čekání na další teleport zůstávají. */
    public static boolean remove(ServerPlayer player) {
        if (!data(player).contains("home1")) return say(player, false, "none");
        data(player).remove("home1");
        HomeData.get(player.server).remove(player.getUUID());
        HomeGuards.moved(player);
        TRIPS.remove(player.getUUID());
        return say(player, true, "removed");
    }

    /** Za kolik sekund se může hráč teleportovat znovu; 0 = hned. Čas běží, i když je odpojený. */
    public static int left(ServerPlayer player) {
        long wait = Config.HOME_MINUTES.get() * 60_000L, since = System.currentTimeMillis() - data(player).getLong("naposled");
        return since < 0 || since >= wait ? 0 : (int) ((wait - since + 999) / 1000);
    }

    private static String time(int seconds) {
        return "%d:%02d".formatted(seconds / 60, seconds % 60);
    }

    /** Ověří podmínky a spustí odpočet; čekání na další teleport začne až po přenesení. */
    public static boolean go(ServerPlayer player) {
        if (TRIPS.containsKey(player.getUUID())) return say(player, false, "already");
        if (!check(player)) return false;
        int now = player.server.getTickCount();
        int wait = level(player) >= 2 ? 40 : 100;
        TRIPS.put(player.getUUID(), new Trip(player.position(), player.getHealth(), now, now + wait));
        return say(player, true, "wait", wait / 20);
    }

    private static boolean check(ServerPlayer player) {
        if (!data(player).contains("home1")) return say(player, false, "none");
        int left = left(player);
        if (left > 0) return say(player, false, "limit", time(left));
        return true;
    }

    public static boolean upgrade(ServerPlayer player) {
        int level = level(player);
        if (level >= 3) return say(player, false, "max");
        int price = UPGRADE_GOLD[level];
        if (Wallet.balance(player) < price * Wallet.GOLD) return say(player, false, "upgrade_poor", price);
        HomeData.Claim now = HomeData.get(player.server).of(player.getUUID());
        // Větší pozemek se musí vejít, jinak se nic neplatí
        if (now != null && claim(player, now.dim(), now.center(), level + 1) != null) return say(player, false, "no_room");
        Wallet.pay(player, price * Wallet.GOLD);
        data(player).putInt("level", level + 1);
        player.playNotifySound(SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.8f, 1);
        return say(player, true, "upgraded." + (level + 1));
    }

    private static boolean info(ServerPlayer player) {
        HomeData.Claim claim = HomeData.get(player.server).of(player.getUUID());
        int level = level(player);
        int left = left(player);
        say(player, true, "info", level, left > 0 ? Component.translatable("mince.home.ready_in", time(left)) : Component.translatable("mince.home.ready"),
                claim == null ? 0 : claim.radius());
        if (HomeGuards.limit() > 0) player.sendSystemMessage(Component.translatable("mince.home.guards", HomeGuards.count(player), HomeGuards.limit()).withStyle(ChatFormatting.GRAY));
        if (level < 3) player.sendSystemMessage(Component.translatable("mince.home.next." + (level + 1), UPGRADE_GOLD[level]).withStyle(ChatFormatting.GRAY));
        return true;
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
                teleport(player);
            }
        }
    }

    private static void teleport(ServerPlayer player) {
        if (!check(player)) return;
        CompoundTag t = data(player).getCompound("home1");
        ServerLevel level = player.server.getLevel(ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse(t.getString("dim"))));
        Vec3 to = new Vec3(t.getDouble("x"), t.getDouble("y"), t.getDouble("z"));
        // Kdyby domov někdo mezitím zazdil, hráč nemusí znovu čekat
        if (level == null || !level.noCollision(player, player.getDimensions(player.getPose()).makeBoundingBox(to).deflate(0.05))
                || level.getFluidState(BlockPos.containing(to)).is(net.minecraft.tags.FluidTags.LAVA)) {
            say(player, false, "blocked");
            return;
        }
        data(player).putLong("naposled", System.currentTimeMillis());
        // Mazlíčci, kteří hráče následují, jdou s ním
        List<TamableAnimal> pets = player.level().getEntitiesOfClass(TamableAnimal.class, player.getBoundingBox().inflate(10),
                p -> p.isOwnedBy(player) && !p.isOrderedToSit() && !p.isPassenger() && !p.isLeashed());
        player.stopRiding();
        player.teleportTo(level, to.x, to.y, to.z, t.getFloat("yaw"), 0);
        for (TamableAnimal pet : pets) pet.teleportTo(level, to.x, to.y, to.z, Set.of(), pet.getYRot(), 0);
        level.playSound(null, player.blockPosition(), SoundEvents.PLAYER_TELEPORT, SoundSource.PLAYERS, 0.8f, 1);
        level.sendParticles(ParticleTypes.PORTAL, to.x, to.y + 1, to.z, 60, 0.4, 0.8, 0.4, 0.2);
        if (level(player) >= 2) player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 200, 1));
        say(player, true, "arrived", time(left(player)));
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        TRIPS.remove(event.getEntity().getUUID());
    }
}
