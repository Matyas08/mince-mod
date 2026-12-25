package cz.mince;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** Pozemky kolem domovů. Ukládají se se světem, aby platily i pro nepřítomné hráče. */
public final class HomeData extends SavedData {
    private static final Factory<HomeData> FACTORY = new Factory<>(HomeData::new, HomeData::load, DataFixTypes.LEVEL);

    /** Pozemek je čtverec od podloží po oblohu. */
    public record Claim(String owner, String dim, BlockPos center, int radius) {
        boolean contains(String where, BlockPos p, int margin) {
            return dim.equals(where) && Math.abs(p.getX() - center.getX()) <= radius + margin && Math.abs(p.getZ() - center.getZ()) <= radius + margin;
        }
    }

    private final Map<UUID, Claim> claims = new HashMap<>();
    private final Map<UUID, Map<UUID, String>> friends = new HashMap<>();

    public static HomeData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, "mince_domovy");
    }

    @Nullable
    public Claim of(UUID owner) {
        return claims.get(owner);
    }

    /** Komu patří pozemek na tomto místě; pozemky se nikdy nepřekrývají. */
    @Nullable
    public UUID ownerAt(Level level, BlockPos pos, int margin) {
        if (claims.isEmpty()) return null;
        String dim = level.dimension().location().toString();
        for (Map.Entry<UUID, Claim> e : claims.entrySet()) if (e.getValue().contains(dim, pos, margin)) return e.getKey();
        return null;
    }

    /** Majitel nebo jeho kamarád. */
    public boolean allows(UUID owner, UUID who) {
        return owner.equals(who) || friends(owner).containsKey(who);
    }

    /** Zasahoval by takový pozemek do cizího? */
    boolean collides(UUID owner, Claim wanted) {
        return claims.entrySet().stream().anyMatch(e -> !e.getKey().equals(owner) && e.getValue().contains(wanted.dim, wanted.center, wanted.radius));
    }

    void put(UUID owner, Claim claim) {
        claims.put(owner, claim);
        setDirty();
    }

    void remove(UUID owner) {
        claims.remove(owner);
        setDirty();
    }

    public Map<UUID, String> friends(UUID owner) {
        return friends.getOrDefault(owner, Map.of());
    }

    void befriend(UUID owner, UUID friend, String name) {
        friends.computeIfAbsent(owner, k -> new LinkedHashMap<>()).put(friend, name);
        setDirty();
    }

    boolean unfriend(UUID owner, UUID friend) {
        Map<UUID, String> map = friends.get(owner);
        setDirty();
        return map != null && map.remove(friend) != null;
    }

    private static HomeData load(CompoundTag tag, HolderLookup.Provider registries) {
        HomeData data = new HomeData();
        CompoundTag all = tag.getCompound("claims"), pals = tag.getCompound("friends");
        for (String id : all.getAllKeys()) {
            CompoundTag t = all.getCompound(id);
            data.claims.put(UUID.fromString(id), new Claim(t.getString("owner"), t.getString("dim"), BlockPos.of(t.getLong("center")), t.getInt("radius")));
        }
        for (String id : pals.getAllKeys()) {
            Map<UUID, String> map = new LinkedHashMap<>();
            CompoundTag t = pals.getCompound(id);
            for (String friend : t.getAllKeys()) map.put(UUID.fromString(friend), t.getString(friend));
            data.friends.put(UUID.fromString(id), map);
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        CompoundTag all = new CompoundTag(), pals = new CompoundTag();
        claims.forEach((id, c) -> {
            CompoundTag t = new CompoundTag();
            t.putString("owner", c.owner);
            t.putString("dim", c.dim);
            t.putLong("center", c.center.asLong());
            t.putInt("radius", c.radius);
            all.put(id.toString(), t);
        });
        friends.forEach((id, map) -> {
            CompoundTag t = new CompoundTag();
            map.forEach((friend, name) -> t.putString(friend.toString(), name));
            pals.put(id.toString(), t);
        });
        tag.put("claims", all);
        tag.put("friends", pals);
        return tag;
    }
}
