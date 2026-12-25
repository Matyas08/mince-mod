package cz.mince;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.ArrayDeque;
import java.util.Arrays;

/**
 * Najde místo pro náměstí a plynule napojí okolní krajinu na spawn, cestu i náměstí,
 * aby nikde nezůstal useknutý kopec, čtvercová plošina ani půlka stromu.
 */
final class Terrain {
    /** Šířka přechodu do původní krajiny. */
    static final int BLEND = 15;
    /** Rezerva zálohy za přechodem, kvůli korunám stromů. */
    private static final int SPARE = 7;
    static final int GAP = 34;

    final ServerLevel level;
    final BlockPos spawn;
    final Direction dir;
    /** Střed náměstí ve výšce dlažby. */
    final BlockPos market;
    BlockPos corner;
    Vec3i size;
    private int[] ground, water;

    Terrain(ServerLevel level, BlockPos spawn) {
        this.level = level;
        this.spawn = spawn;
        Direction best = Direction.SOUTH;
        double bestScore = Double.MAX_VALUE;
        int bestY = spawn.getY();
        for (Direction d : new Direction[]{Direction.SOUTH, Direction.EAST, Direction.WEST}) {
            BlockPos c = spawn.relative(d, distance());
            int[] heights = new int[49];
            double wet = 0;
            for (int i = 0; i < 49; i++) {
                int x = c.getX() + (i % 7 - 3) * 8, z = c.getZ() + (i / 7 - 3) * 8;
                int solid = solid(x, z), sea = fluid(x, z, solid);
                heights[i] = Math.max(solid, sea);
                if (sea > solid) wet++;
            }
            Arrays.sort(heights);
            int median = heights[24];
            double rough = 0;
            for (int h : heights) rough += Math.abs(h - median);
            double score = rough / 49 + Math.abs(median - spawn.getY()) + wet / 49 * 25;
            if (score < bestScore - 0.5) {
                bestScore = score;
                best = d;
                // Cesta nesmí být strmější než půl bloku na krok
                bestY = Math.clamp(median + (wet > 24 ? 1 : 0), spawn.getY() - GAP / 3, spawn.getY() + GAP / 3);
            }
        }
        dir = best;
        market = spawn.relative(best, distance()).atY(bestY);
    }

    static int distance() {
        return SpawnBuilder.RADIUS + GAP + MarketBuilder.RADIUS + 1;
    }

    /** Výška pevné země bez stromů a rostlin. */
    private int solid(int x, int z) {
        return solid(level, x, z);
    }

    static int solid(ServerLevel level, int x, int z) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(x, level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1, z);
        while (p.getY() > level.getMinBuildHeight()) {
            BlockState s = level.getBlockState(p);
            if (s.isSolidRender(level, p) && !s.is(BlockTags.LOGS) && !s.is(BlockTags.LEAVES) && !s.is(Blocks.MUSHROOM_STEM)
                    && !s.is(Blocks.RED_MUSHROOM_BLOCK) && !s.is(Blocks.BROWN_MUSHROOM_BLOCK) && !s.is(Blocks.PUMPKIN) && !s.is(Blocks.MELON)
                    && !s.is(Blocks.BEE_NEST)) break;
            p.move(0, -1, 0);
        }
        return p.getY();
    }

    private int fluid(int x, int z, int solid) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(x, solid + 1, z);
        while (level.getBlockState(p).getFluidState().isSource()) p.move(0, 1, 0);
        return p.getY() - 1;
    }

    /** Vymezí oblast, kterou stavba může změnit; volá se před zálohou. */
    boolean measure() {
        int m = BLEND + SPARE;
        int minX = Math.min(spawn.getX() - SpawnBuilder.RADIUS, market.getX() - MarketBuilder.RADIUS) - m;
        int maxX = Math.max(spawn.getX() + SpawnBuilder.RADIUS, market.getX() + MarketBuilder.RADIUS) + m;
        int minZ = Math.min(spawn.getZ() - SpawnBuilder.RADIUS, market.getZ() - MarketBuilder.RADIUS) - m;
        int maxZ = Math.max(spawn.getZ() + SpawnBuilder.RADIUS, market.getZ() + MarketBuilder.RADIUS) + m;
        int w = maxX - minX + 1, d = maxZ - minZ + 1;
        ground = new int[w * d];
        water = new int[w * d];
        int low = Math.min(spawn.getY(), market.getY()) - SpawnBuilder.BELOW, high = Math.max(spawn.getY(), market.getY()) + SpawnBuilder.ABOVE;
        for (int z = 0; z < d; z++) {
            for (int x = 0; x < w; x++) {
                int g = solid(minX + x, minZ + z);
                ground[z * w + x] = g;
                water[z * w + x] = fluid(minX + x, minZ + z, g);
                low = Math.min(low, g - 4);
                high = Math.max(high, level.getHeight(Heightmap.Types.WORLD_SURFACE, minX + x, minZ + z) + 1);
            }
        }
        low = Math.max(low, level.getMinBuildHeight());
        high = Math.min(high, level.getMaxBuildHeight() - 1);
        corner = new BlockPos(minX, low, minZ);
        size = new Vec3i(w, high - low + 1, d);
        return Math.min(spawn.getY(), market.getY()) - SpawnBuilder.BELOW > level.getMinBuildHeight()
                && Math.max(spawn.getY(), market.getY()) + SpawnBuilder.ABOVE < level.getMaxBuildHeight();
    }

    int top() {
        return corner.getY() + size.getY() - 1;
    }

    private static int square(int dx, int dz, int radius) {
        int x = Math.max(0, Math.abs(dx) - radius), z = Math.max(0, Math.abs(dz) - radius);
        return (int) Math.round(Math.sqrt(x * x + z * z));
    }

    /** Výška cesty v půlblocích ve vzdálenosti t od středu spawnu. */
    int pathHalves(int t) {
        double k = Math.clamp((t - SpawnBuilder.RADIUS - 1.0) / (GAP - 1.0), 0, 1);
        return (int) Math.round(2 * (spawn.getY() + k * (market.getY() - spawn.getY())));
    }

    private static double smooth(double d) {
        double k = Math.clamp(1 - d / BLEND, 0, 1);
        return k * k * (3 - 2 * k);
    }

    void blend() {
        int w = size.getX(), d = size.getZ();
        int[] target = new int[w * d];
        ArrayDeque<BlockPos> logs = new ArrayDeque<>();
        Direction side = dir.getClockWise();
        for (int i = 0; i < target.length; i++) {
            int x = corner.getX() + i % w, z = corner.getZ() + i / w;
            int dx = x - spawn.getX(), dz = z - spawn.getZ();
            int along = dx * dir.getStepX() + dz * dir.getStepZ(), across = Math.abs(dx * side.getStepX() + dz * side.getStepZ());
            int ds = square(dx, dz, SpawnBuilder.RADIUS), dm = square(x - market.getX(), z - market.getZ(), MarketBuilder.RADIUS);
            int from = SpawnBuilder.RADIUS + 1, to = SpawnBuilder.RADIUS + GAP;
            int over = Math.max(0, Math.max(from - along, along - to)), beside = Math.max(0, across - 4);
            double dp = Math.sqrt(over * over + beside * beside);
            double hs = spawn.getY(), hm = market.getY(), hp = pathHalves(Math.clamp(along, from, to)) / 2;
            double ws = smooth(ds), wm = smooth(dm), wp = smooth(dp);
            double sum = ws + wm + wp, most = Math.max(ws, Math.max(wm, wp));
            int natural = Math.max(ground[i], corner.getY());
            int h = natural;
            if (ds == 0) h = spawn.getY();
            else if (dm == 0) h = market.getY();
            else if (dp == 0) h = (int) hp;
            else if (most > 0) h = (int) Math.round(natural + (((ws * hs + wm * hm + wp * hp) / sum) - natural) * most);
            target[i] = h;
            if (h != natural || Math.min(ds, Math.min(dm, dp)) < 1) {
                for (int y = natural + 1, end = Math.min(top(), level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z)); y <= end; y++) {
                    BlockPos p = new BlockPos(x, y, z);
                    if (level.getBlockState(p).is(BlockTags.LOGS)) logs.add(p);
                }
            }
        }
        fell(level, logs, this::inside);
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int i = 0; i < target.length; i++) {
            int x = corner.getX() + i % w, z = corner.getZ() + i / w, h = target[i];
            // Spawn a náměstí si svůj čtverec srovnají samy
            if (h == ground[i] || square(x - spawn.getX(), z - spawn.getZ(), SpawnBuilder.RADIUS) == 0
                    || square(x - market.getX(), z - market.getZ(), MarketBuilder.RADIUS) == 0) continue;
            BlockState skin = level.getBlockState(p.set(x, ground[i], z));
            boolean wasWet = water[i] > ground[i];
            if (wasWet && h >= water[i]) skin = (h <= water[i] + 1 ? Blocks.SAND : Blocks.GRASS_BLOCK).defaultBlockState();
            else if (!wasWet && h < ground[i] && ground[i] - h > 3 && !skin.is(BlockTags.SAND) && !skin.is(BlockTags.BASE_STONE_OVERWORLD)) skin = Blocks.GRASS_BLOCK.defaultBlockState();
            Block under = skin.is(BlockTags.SAND) ? Blocks.SANDSTONE : skin.is(BlockTags.BASE_STONE_OVERWORLD) ? Blocks.STONE : Blocks.DIRT;
            for (int y = Math.min(top(), level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z)); y > h; y--) {
                p.set(x, y, z);
                BlockState now = level.getBlockState(p);
                if (!now.isAir() && !(wasWet && y <= water[i])) level.setBlock(p, Blocks.AIR.defaultBlockState(), Canvas.FLAGS);
            }
            for (int y = Math.max(corner.getY(), Math.min(ground[i], h - 3)); y < h; y++) {
                level.setBlock(p.set(x, y, z), (h - y > 3 ? Blocks.STONE : under).defaultBlockState(), Canvas.FLAGS);
            }
            level.setBlock(p.set(x, h, z), skin, Canvas.FLAGS);
        }
    }

    private boolean inside(BlockPos p) {
        return p.getX() >= corner.getX() && p.getX() < corner.getX() + size.getX() && p.getZ() >= corner.getZ() && p.getZ() < corner.getZ() + size.getZ()
                && p.getY() >= corner.getY() && p.getY() <= top();
    }

    /** Odstraní celé stromy, kterým by úprava země vzala kmen, včetně jejich listí. */
    static void fell(ServerLevel level, ArrayDeque<BlockPos> logs, java.util.function.Predicate<BlockPos> inside) {
        ArrayDeque<BlockPos> leaves = new ArrayDeque<>();
        while (!logs.isEmpty()) {
            BlockPos p = logs.poll();
            if (!level.getBlockState(p).is(BlockTags.LOGS)) continue;
            level.setBlock(p, Blocks.AIR.defaultBlockState(), Canvas.FLAGS);
            for (BlockPos n : BlockPos.betweenClosed(p.offset(-1, -1, -1), p.offset(1, 1, 1))) {
                if (inside.test(n) && level.getBlockState(n).is(BlockTags.LOGS)) logs.add(n.immutable());
            }
            for (Direction dir : Direction.values()) leaf(level, inside, p.relative(dir), 0, leaves);
        }
        while (!leaves.isEmpty()) {
            BlockPos p = leaves.poll();
            BlockState s = level.getBlockState(p);
            if (!s.hasProperty(LeavesBlock.DISTANCE)) continue;
            int distance = s.getValue(LeavesBlock.DISTANCE);
            level.setBlock(p, Blocks.AIR.defaultBlockState(), Canvas.FLAGS);
            for (Direction dir : Direction.values()) leaf(level, inside, p.relative(dir), distance, leaves);
        }
    }

    /** Listí patří ke kmeni, od kterého jeho vzdálenost postupně roste. */
    private static void leaf(ServerLevel level, java.util.function.Predicate<BlockPos> inside, BlockPos p, int from, ArrayDeque<BlockPos> queue) {
        BlockState s = level.getBlockState(p);
        if (inside.test(p) && s.hasProperty(LeavesBlock.DISTANCE) && !s.getValue(LeavesBlock.PERSISTENT) && s.getValue(LeavesBlock.DISTANCE) == from + 1) queue.add(p);
    }

    /** Cesta s půlbloky, obrubníky, lampami a trochou zeleně kolem. */
    void path() {
        Canvas c = new Canvas(level, spawn, GAP + SpawnBuilder.RADIUS + 1, Canvas.towards(dir)) {};
        for (int t = SpawnBuilder.RADIUS + 1; t <= SpawnBuilder.RADIUS + GAP; t++) {
            int halves = pathHalves(t), y = Math.floorDiv(halves, 2) - spawn.getY();
            boolean slab = Math.floorMod(halves, 2) == 1;
            // Souřadnice: cesta vede ke kladnému z, natočení řeší plátno
            for (int x = -3; x <= 3; x++) {
                for (int up = 1; up <= 6; up++) c.set(x, y + up, t, Blocks.AIR);
                Block b = Math.abs(x) == 3 ? Blocks.POLISHED_ANDESITE : c.pick(Blocks.COBBLESTONE, Blocks.STONE_BRICKS, Blocks.ANDESITE, Blocks.STONE_BRICKS, Blocks.GRAVEL);
                c.set(x, y - 1, t, Blocks.STONE);
                c.set(x, y, t, b);
                if (slab) c.set(x, y + 1, t, Math.abs(x) == 3 ? Blocks.POLISHED_ANDESITE_SLAB : Blocks.STONE_BRICK_SLAB);
            }
            if (t % 9 == 0) {
                for (int s : new int[]{-1, 1}) {
                    int ly = c.surface(s * 5, t, y);
                    c.set(s * 5, ly + 1, t, Blocks.STONE_BRICK_WALL);
                    c.set(s * 5, ly + 2, t, Blocks.DARK_OAK_FENCE);
                    c.set(s * 5, ly + 3, t, Blocks.DARK_OAK_FENCE);
                    c.set(s * 5, ly + 4, t, Blocks.LANTERN);
                }
            } else if (t % 9 == 4) {
                for (int s : new int[]{-1, 1}) {
                    int ly = c.surface(s * 5, t, y);
                    if (c.get(s * 5, ly, t).is(Blocks.GRASS_BLOCK)) c.set(s * 5, ly + 1, t, c.pick(Blocks.FLOWERING_AZALEA, Blocks.AZALEA, Blocks.FERN));
                }
            }
        }
        c.connect(-6, 6, SpawnBuilder.RADIUS + 1, SpawnBuilder.RADIUS + GAP, -GAP, GAP);
    }
}
