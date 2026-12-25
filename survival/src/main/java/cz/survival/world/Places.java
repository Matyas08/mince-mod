package cz.survival.world;

import cz.survival.Content;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Tajná místa leží v mřížce spočítané ze semínka, takže je stará mapa najde bez prohledávání světa. */
public final class Places {
    public static final int CRYSTAL = 0, CABIN = 1, CAMP = 2;
    /** Strana políčka mřížky v chuncích. */
    private static final int[] CELL = {22, 20, 16};

    private Places() {}

    public static ChunkPos spot(long seed, int kind, int cellX, int cellZ) {
        RandomSource r = RandomSource.create(seed * 31 + cellX * 341873128712L + cellZ * 132897987541L + kind * 7919L);
        r.nextInt();
        int size = CELL[kind];
        return new ChunkPos(cellX * size + r.nextInt(size - 5), cellZ * size + r.nextInt(size - 5));
    }

    public static boolean here(long seed, int kind, int chunkX, int chunkZ) {
        ChunkPos p = spot(seed, kind, Math.floorDiv(chunkX, CELL[kind]), Math.floorDiv(chunkZ, CELL[kind]));
        return p.x == chunkX && p.z == chunkZ;
    }

    /** Hloubka krystalové jeskyně v daném chunku. */
    public static int crystalDepth(long seed, int chunkX, int chunkZ) {
        return -40 + (int) Math.floorMod(seed + chunkX * 31L + chunkZ * 17L, 18L);
    }

    /** Kde by místo mohlo být, od nejbližšího. Jestli tam opravdu stojí, ukáže až hotová krajina. */
    public static List<ChunkPos> candidates(ServerLevel level, BlockPos from, int kind) {
        long seed = level.getSeed();
        int size = CELL[kind], cx = Math.floorDiv(from.getX() >> 4, size), cz = Math.floorDiv(from.getZ() >> 4, size);
        List<ChunkPos> spots = new ArrayList<>();
        for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) spots.add(spot(seed, kind, cx + x, cz + z));
        spots.removeIf(p -> {
            BlockPos middle = p.getMiddleBlockPosition(0);
            // Chatu v moři nebo v poušti nemá smysl ani zkoušet
            return !level.getWorldBorder().isWithinBounds(middle) || kind != CRYSTAL && !Land.wooded(level.getUncachedNoiseBiome(middle.getX() >> 2, 18, middle.getZ() >> 2));
        });
        spots.sort(Comparator.comparingDouble(p -> p.getMiddleBlockPosition(0).distSqr(from.atY(0))));
        return spots.subList(0, Math.min(6, spots.size()));
    }

    /** Hledání rozložené do mnoha tiků: krajina se tvoří na pozadí a server se nezasekne. */
    public static final class Search {
        private final ServerLevel level;
        private final List<int[]> spots = new ArrayList<>();
        private int wait;
        public int kind = -1;
        @Nullable public BlockPos found;

        public Search(ServerLevel level, BlockPos from, int... kinds) {
            this.level = level;
            for (int k : kinds) for (ChunkPos p : candidates(level, from, k)) spots.add(new int[]{k, p.x, p.z});
        }

        /** Vrátí true, až je rozhodnuto. */
        public boolean tick() {
            if (found != null || spots.isEmpty()) return true;
            int[] s = spots.getFirst();
            ChunkPos p = new ChunkPos(s[1], s[2]);
            if (wait++ % 200 == 0) level.getChunkSource().addRegionTicket(net.minecraft.server.level.TicketType.PORTAL, p, 1, p.getMiddleBlockPosition(0));
            if (level.getChunkSource().getChunkNow(p.x, p.z) == null) return false;
            wait = 0;
            spots.removeFirst();
            found = marker(level, p, s[0]);
            kind = s[0];
            return found != null || spots.isEmpty();
        }
    }

    @Nullable
    public static BlockPos marker(ServerLevel level, ChunkPos p, int kind) {
        BlockPos middle = p.getMiddleBlockPosition(0);
        if (kind == CRYSTAL) {
            BlockPos c = middle.atY(crystalDepth(level.getSeed(), p.x, p.z));
            for (int y = 0; y >= -14; y--) {
                BlockState s = level.getBlockState(c.above(y));
                for (String g : new String[]{"ruby", "sapphire", "topaz"}) if (s.is(Content.get(g + "_crystal"))) return c.above(y + 1);
            }
            return null;
        }
        for (int y = 150; y > 50; y--) if (level.getBlockState(middle.atY(y)).is(Content.FIRE_PIT.get()) || level.getBlockState(middle.atY(y)).is(net.minecraft.world.level.block.Blocks.LECTERN)) return middle.atY(y);
        return null;
    }
}
