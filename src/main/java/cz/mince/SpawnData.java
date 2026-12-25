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
    BlockPos oldSpawn = BlockPos.ZERO;
    float oldAngle;
    int oldRadius;

    public static SpawnData get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(FACTORY, "mince_spawn");
    }

    /** Je místo uvnitř spawnu? Chráněný je celý sloupec od podloží po oblohu. */
    public static boolean isProtected(ServerLevel level, BlockPos pos, int margin) {
        if (level != level.getServer().overworld()) return false;
        SpawnData data = get(level);
        BlockPos c = data.center;
        int r = data.radius + margin;
        return c != null && Math.abs(pos.getX() - c.getX()) <= r && Math.abs(pos.getZ() - c.getZ()) <= r;
    }

    private static SpawnData load(CompoundTag tag, HolderLookup.Provider registries) {
        SpawnData data = new SpawnData();
        if (tag.contains("stred")) data.center = BlockPos.of(tag.getLong("stred"));
        if (tag.contains("polomer")) data.radius = tag.getInt("polomer");
        data.oldSpawn = BlockPos.of(tag.getLong("puvodniSpawn"));
        data.oldAngle = tag.getFloat("puvodniUhel");
        data.oldRadius = tag.getInt("puvodniRozptyl");
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        if (center != null) tag.putLong("stred", center.asLong());
        tag.putInt("polomer", radius);
        tag.putLong("puvodniSpawn", oldSpawn.asLong());
        tag.putFloat("puvodniUhel", oldAngle);
        tag.putInt("puvodniRozptyl", oldRadius);
        return tag;
    }
}
