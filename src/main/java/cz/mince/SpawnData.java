package cz.mince;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;

import javax.annotation.Nullable;

/** Kde spawn stojí a jaké nastavení světa bylo předtím. Ukládá se s Overworldem. */
public final class SpawnData extends SavedData {
    private static final Factory<SpawnData> FACTORY = new Factory<>(SpawnData::new, SpawnData::load, DataFixTypes.LEVEL);

    @Nullable BlockPos center;
    /** Spawny z verzí před 1.4 mají poloměr 25 a tento údaj uložený nemají. */
    int radius = 25;
    /** Střed náměstí; spawny z verzí před 1.5 ho nemají. */
    @Nullable BlockPos market;
    /** Kde stojí Zlatomil Nugetka, když je zdravý. */
    @Nullable BlockPos shop;
    float shopYaw;
    /** Velikost kola štěstí: 2 = menší z verze 2.0, jinak původní. */
    int wheel;
    BlockPos oldSpawn = BlockPos.ZERO;
    float oldAngle;
    int oldRadius;
    /** Úplně nový svět, ve kterém se má město postavit samo. */
    boolean fresh;
    /** O městě už je rozhodnuto: stojí, zrušilo se, nebo se nenašlo místo. Samo se znovu nestaví. */
    boolean settled;

    public static SpawnData get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(FACTORY, "mince_spawn");
    }

    /** Je místo na spawnu, na cestě nebo na náměstí? Chráněný je celý sloupec od podloží po oblohu. */
    public static boolean isProtected(ServerLevel level, BlockPos pos, int margin) {
        if (level != level.getServer().overworld()) return false;
        SpawnData data = get(level);
        BlockPos c = data.center, m = data.market;
        if (c == null) return false;
        if (near(pos, c, c, data.radius + margin)) return true;
        return m != null && (near(pos, m, m, MarketBuilder.RADIUS + margin) || near(pos, c, m, 5 + margin));
    }

    private static boolean near(BlockPos p, BlockPos a, BlockPos b, int r) {
        return p.getX() >= Math.min(a.getX(), b.getX()) - r && p.getX() <= Math.max(a.getX(), b.getX()) + r
                && p.getZ() >= Math.min(a.getZ(), b.getZ()) - r && p.getZ() <= Math.max(a.getZ(), b.getZ()) + r;
    }

    @Nullable
    public BlockPos center() {
        return center;
    }

    public int radius() {
        return radius;
    }

    @Nullable
    public BlockPos market() {
        return market;
    }

    private static SpawnData load(CompoundTag tag, HolderLookup.Provider registries) {
        SpawnData data = new SpawnData();
        if (tag.contains("stred")) data.center = BlockPos.of(tag.getLong("stred"));
        if (tag.contains("polomer")) data.radius = tag.getInt("polomer");
        if (tag.contains("namesti")) data.market = BlockPos.of(tag.getLong("namesti"));
        if (tag.contains("nugetka")) data.shop = BlockPos.of(tag.getLong("nugetka"));
        data.shopYaw = tag.getFloat("nugetkaUhel");
        data.wheel = tag.getInt("kolo");
        data.oldSpawn = BlockPos.of(tag.getLong("puvodniSpawn"));
        data.oldAngle = tag.getFloat("puvodniUhel");
        data.oldRadius = tag.getInt("puvodniRozptyl");
        data.fresh = tag.getBoolean("novySvet");
        data.settled = tag.getBoolean("rozhodnuto");
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        if (center != null) tag.putLong("stred", center.asLong());
        tag.putInt("polomer", radius);
        if (market != null) tag.putLong("namesti", market.asLong());
        if (shop != null) tag.putLong("nugetka", shop.asLong());
        tag.putFloat("nugetkaUhel", shopYaw);
        tag.putInt("kolo", wheel);
        tag.putLong("puvodniSpawn", oldSpawn.asLong());
        tag.putFloat("puvodniUhel", oldAngle);
        tag.putInt("puvodniRozptyl", oldRadius);
        if (settled) tag.putBoolean("rozhodnuto", true);
        if (fresh) tag.putBoolean("novySvet", true);
        return tag;
    }
}
