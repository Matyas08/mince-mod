package cz.mince;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;

import javax.annotation.Nullable;

/** Stav výpravy; ukládá se se světem, aby po restartu nezůstala v krajině zapomenutá stavba. */
public final class ExpeditionData extends SavedData {
    private static final Factory<ExpeditionData> FACTORY = new Factory<>(ExpeditionData::new, ExpeditionData::load, DataFixTypes.LEVEL);

    /** Střed místa ve výšce země, null = teď žádná výprava není. */
    @Nullable BlockPos center;
    /** 0 tábor, 1 zřícenina, 2 jeskyně. */
    int kind;
    boolean defeated;
    /** Kolik ticků zbývá do konce výpravy, nebo do další. */
    int left = 20 * 60 * 10;
    int last = -1;

    public static ExpeditionData get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(FACTORY, "mince_vyprava");
    }

    @Nullable
    public BlockPos center() {
        return center;
    }

    public int kind() {
        return kind;
    }

    public boolean defeated() {
        return defeated;
    }

    private static ExpeditionData load(CompoundTag tag, HolderLookup.Provider registries) {
        ExpeditionData data = new ExpeditionData();
        if (tag.contains("stred")) data.center = BlockPos.of(tag.getLong("stred"));
        data.kind = Math.clamp(tag.getInt("druh"), 0, 2);
        data.defeated = tag.getBoolean("porazen");
        data.left = tag.getInt("zbyva");
        data.last = tag.getInt("posledni");
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        if (center != null) tag.putLong("stred", center.asLong());
        tag.putInt("druh", kind);
        tag.putBoolean("porazen", defeated);
        tag.putInt("zbyva", left);
        tag.putInt("posledni", last);
        return tag;
    }
}
