package cz.mince;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Pozemky kolem domovů. Ukládají se se světem, aby platily i pro nepřítomné hráče. */
public final class HomeData extends SavedData {
    private static final Factory<HomeData> FACTORY = new Factory<>(HomeData::new, HomeData::load, DataFixTypes.LEVEL);

    /** Pozemek je čtverec od podloží po oblohu. */
    public record Claim(String owner, String dim, BlockPos center, int radius) {
        public boolean covers(BlockPos p) {
            return contains(dim, p, 0);
        }

        boolean contains(String where, BlockPos p, int margin) {
            return dim.equals(where) && Math.abs(p.getX() - center.getX()) <= radius + margin && Math.abs(p.getZ() - center.getZ()) <= radius + margin;
        }
    }

    /** Najatý strážce; {@code id} je null, dokud na něj domov čeká (padl nebo se domov stěhuje). */
    public static final class Hired {
        @Nullable public UUID id;
        public BlockPos post;
        public String dim = "";
        public final boolean archer;
        /** Od kterého herního času může přijít náhradník. */
        public long back;

        public Hired(BlockPos post, boolean archer) {
            this.post = post;
            this.archer = archer;
        }
    }

    private final Map<UUID, List<Hired>> guards = new HashMap<>();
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

    public Map<UUID, List<Hired>> allGuards() {
        return guards;
    }

    public List<Hired> guards(UUID owner) {
        return guards.getOrDefault(owner, List.of());
    }

    @Nullable
    public Hired hired(UUID owner, UUID guard) {
        for (Hired h : guards(owner)) if (guard.equals(h.id)) return h;
        return null;
    }

    public void hire(UUID owner, Hired hired) {
        guards.computeIfAbsent(owner, k -> new ArrayList<>()).add(hired);
        setDirty();
    }

    public void dismiss(UUID owner, UUID guard) {
        List<Hired> list = guards.get(owner);
        if (list != null && list.removeIf(h -> guard.equals(h.id))) setDirty();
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
        CompoundTag hired = tag.getCompound("guards");
        for (String id : hired.getAllKeys()) {
            List<Hired> list = new ArrayList<>();
            for (Tag one : hired.getList(id, Tag.TAG_COMPOUND)) {
                CompoundTag t = (CompoundTag) one;
                Hired h = new Hired(BlockPos.of(t.getLong("post")), t.getBoolean("archer"));
                if (t.hasUUID("id")) h.id = t.getUUID("id");
                h.dim = t.getString("dim");
                h.back = t.getLong("back");
                list.add(h);
            }
            data.guards.put(UUID.fromString(id), list);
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
        CompoundTag hired = new CompoundTag();
        guards.forEach((id, list) -> {
            ListTag l = new ListTag();
            for (Hired h : list) {
                CompoundTag t = new CompoundTag();
                if (h.id != null) t.putUUID("id", h.id);
                t.putLong("post", h.post.asLong());
                t.putString("dim", h.dim);
                t.putBoolean("archer", h.archer);
                t.putLong("back", h.back);
                l.add(t);
            }
            hired.put(id.toString(), l);
        });
        tag.put("guards", hired);
        tag.put("claims", all);
        tag.put("friends", pals);
        return tag;
    }
}
