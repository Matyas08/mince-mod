package cz.mince.town;

import cz.mince.Config;
import cz.mince.HomeData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.MobSpawnType;

import javax.annotation.Nullable;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Strážci najatí k domovu. Kdo je najatý, je zapsané v {@link HomeData}; strážce, který tam svůj zápis nemá, ze světa zmizí.
 * Díky tomu nikdy není navíc ani po přestěhování domova, když byl jeho starý kus světa zrovna nenačtený.
 */
public final class HomeGuards {
    /** Za padlého přijde nový zdarma za 10 minut, stejně jako ve vesnici. */
    private static final int REPLACE = 12000;

    private HomeGuards() {}

    public static int count(ServerPlayer player) {
        return HomeData.get(player.server).guards(player.getUUID()).size();
    }

    /** Postaví nového strážce tam, kde hráč stojí. */
    public static boolean hire(ServerPlayer player, boolean archer) {
        HomeData homes = HomeData.get(player.server);
        HomeData.Hired hired = new HomeData.Hired(player.blockPosition(), archer);
        if (!place(player.serverLevel(), player.getUUID(), hired)) return false;
        homes.hire(player.getUUID(), hired);
        return true;
    }

    /** Nejbližší vlastní strážce v dohledu. */
    @Nullable
    private static Guard nearest(ServerPlayer player) {
        Guard best = null;
        for (Guard g : player.level().getEntitiesOfClass(Guard.class, player.getBoundingBox().inflate(48), g -> g.isAlive() && player.getUUID().equals(g.owner()))) {
            if (best == null || g.distanceToSqr(player) < best.distanceToSqr(player)) best = g;
        }
        return best;
    }

    /** Přesune hlídku nejbližšího strážce na místo, kde hráč stojí. */
    public static boolean call(ServerPlayer player) {
        Guard guard = nearest(player);
        HomeData homes = HomeData.get(player.server);
        HomeData.Hired hired = guard == null ? null : homes.hired(player.getUUID(), guard.getUUID());
        if (hired == null) return false;
        hired.post = player.blockPosition();
        homes.setDirty();
        guard.station(hired.post);
        guard.getNavigation().moveTo(player, 1);
        return true;
    }

    public static boolean dismiss(ServerPlayer player) {
        Guard guard = nearest(player);
        if (guard == null) return false;
        HomeData.get(player.server).dismiss(player.getUUID(), guard.getUUID());
        guard.discard();
        return true;
    }

    /** Domov se přesunul: kdo by hlídal mimo nový pozemek, přijde k novému domovu. */
    public static void moved(ServerPlayer player) {
        HomeData homes = HomeData.get(player.server);
        HomeData.Claim claim = homes.of(player.getUUID());
        for (HomeData.Hired h : homes.guards(player.getUUID())) {
            if (claim != null && claim.dim().equals(h.dim) && claim.covers(h.post)) continue;
            if (h.id != null && find(player.server, h.id) instanceof Guard g) g.discard();
            if (h.id != null) h.back = player.server.overworld().getGameTime();
            h.id = null;
            if (claim != null) {
                h.post = claim.center();
                h.dim = claim.dim();
            }
        }
        homes.setDirty();
    }

    @Nullable
    private static net.minecraft.world.entity.Entity find(MinecraftServer server, UUID id) {
        for (ServerLevel level : server.getAllLevels()) {
            var e = level.getEntity(id);
            if (e != null) return e;
        }
        return null;
    }

    static void died(ServerLevel level, UUID owner, UUID guard) {
        HomeData homes = HomeData.get(level.getServer());
        HomeData.Hired hired = homes.hired(owner, guard);
        if (hired == null) return;
        hired.id = null;
        hired.back = level.getServer().overworld().getGameTime() + REPLACE;
        homes.setDirty();
    }

    static boolean known(ServerLevel level, UUID owner, UUID guard) {
        return HomeData.get(level.getServer()).hired(owner, guard) != null;
    }

    /** Pošle náhradníky tam, kde je kus světa s domovem zrovna načtený. */
    static void tick(MinecraftServer server) {
        HomeData homes = HomeData.get(server);
        long now = server.overworld().getGameTime();
        for (Map.Entry<UUID, List<HomeData.Hired>> e : homes.allGuards().entrySet()) {
            if (homes.of(e.getKey()) == null) continue;
            for (HomeData.Hired h : e.getValue()) {
                if (h.id != null || now < h.back) continue;
                ResourceLocation dim = ResourceLocation.tryParse(h.dim);
                ServerLevel level = dim == null ? null : server.getLevel(ResourceKey.create(Registries.DIMENSION, dim));
                if (level != null && level.isPositionEntityTicking(h.post) && place(level, e.getKey(), h)) homes.setDirty();
            }
        }
    }

    private static boolean place(ServerLevel level, UUID owner, HomeData.Hired hired) {
        BlockPos at = hired.post;
        Guard guard = Guards.spawn(level, at, MobSpawnType.EVENT);
        if (guard == null) return false;
        // Když místo mezitím někdo zastavěl, postaví se o kousek výš, nebo ven před dům
        for (int i = 0; i < 3 && !level.noCollision(guard); i++) guard.setPos(at.getX() + 0.5, at.getY() + i + 1, at.getZ() + 0.5);
        if (!level.noCollision(guard)) {
            BlockPos out = Guards.ground(level, at);
            if (out == null) return false;
            guard.setPos(out.getX() + 0.5, out.getY(), out.getZ() + 0.5);
        }
        guard.arm((hired.archer ? 2 : 0) + level.random.nextInt(2));
        guard.serve(owner);
        guard.station(at);
        hired.id = guard.getUUID();
        hired.dim = level.dimension().location().toString();
        if (level.addFreshEntity(guard)) return true;
        hired.id = null;
        return false;
    }

    public static int limit() {
        return Config.HOME_GUARDS.get();
    }
}
