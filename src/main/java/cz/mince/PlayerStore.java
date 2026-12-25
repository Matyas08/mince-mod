package cz.mince;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;

import java.time.LocalDate;

/** Denní počítadla hráče. Ukládají se s hráčem a přežijí i smrt. */
public final class PlayerStore {
    private static final String PERSISTED = "PlayerPersisted"; // tuto část Forge kopíruje při oživení

    private PlayerStore() {}

    private static CompoundTag today(Player player) {
        CompoundTag root = child(player.getPersistentData(), PERSISTED);
        CompoundTag data = child(root, MinceMod.MODID);
        long day = LocalDate.now().toEpochDay();
        if (data.getLong("den") != day) {
            data = new CompoundTag();
            data.putLong("den", day);
            root.put(MinceMod.MODID, data);
        }
        return data;
    }

    private static CompoundTag child(CompoundTag parent, String key) {
        CompoundTag tag = parent.getCompound(key);
        parent.put(key, tag);
        return tag;
    }

    /** Kdy smí hráč znovu točit kolem (skutečný čas v ms). Neresetuje se s dnem. */
    static long wheelReadyAt(Player player) {
        return child(player.getPersistentData(), PERSISTED).getLong("mince_kolo");
    }

    static void setWheelReadyAt(Player player, long time) {
        child(player.getPersistentData(), PERSISTED).putLong("mince_kolo", time);
    }

    /** Trvalá data hráče (domov, výbava, odměny), neresetují se. */
    static CompoundTag forever(Player player) {
        return child(child(player.getPersistentData(), PERSISTED), "mince_data");
    }

    static int get(Player player, String key) {
        return today(player).getInt(key);
    }

    static void add(Player player, String key, int amount) {
        CompoundTag data = today(player);
        data.putInt(key, data.getInt(key) + amount);
    }
}
