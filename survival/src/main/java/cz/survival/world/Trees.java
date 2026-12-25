package cz.survival.world;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.*;

/** Stromy stavěné kódem: každý kus je jiný. */
public final class Trees {
    private final WorldGenLevel level;
    private final RandomSource random;
    private final Map<BlockPos, BlockState> logs = new LinkedHashMap<>();
    private final Set<BlockPos> leaves = new LinkedHashSet<>();
    private final Block log, leaf;

    private Trees(WorldGenLevel level, RandomSource random, Block log, Block leaf) {
        this.level = level;
        this.random = random;
        this.log = log;
        this.leaf = leaf;
    }

    /** @param size 0 malý, 1 běžný, 2 velký, 3 obří ze starého lesa */
    public static boolean grow(WorldGenLevel level, RandomSource random, BlockPos at, String kind, int size) {
        Block log = switch (kind) {
            case "oak" -> Blocks.OAK_LOG;
            case "spruce" -> Blocks.SPRUCE_LOG;
            case "birch" -> Blocks.BIRCH_LOG;
            default -> cz.survival.Content.get(kind + "_log");
        };
        Block leaf = switch (kind) {
            case "oak" -> Blocks.OAK_LEAVES;
            case "spruce" -> Blocks.SPRUCE_LEAVES;
            case "birch" -> Blocks.BIRCH_LEAVES;
            default -> cz.survival.Content.get(kind + "_leaves");
        };
        BlockState ground = level.getBlockState(at.below());
        if (!ground.is(BlockTags.DIRT) && !ground.is(Blocks.FARMLAND) && !ground.is(Blocks.MUD)) return false;
        Trees t = new Trees(level, random, log, leaf);
        switch (kind) {
            case "willow" -> t.willow(at, size);
            case "pine", "spruce" -> t.conifer(at, size, kind.equals("pine"));
            default -> t.round(at, size, kind.equals("beech") || kind.equals("birch"));
        }
        return t.place(at, kind, size);
    }

    private int height(int size, int small, int step) {
        return small + size * step + random.nextInt(2 + size);
    }

    private void trunk(BlockPos at, int height, boolean thick) {
        for (int x = 0; x <= (thick ? 1 : 0); x++) for (int z = 0; z <= (thick ? 1 : 0); z++) {
            int h = height - (x + z > 0 ? random.nextInt(3) : 0);
            for (int y = 0; y < h; y++) logs.put(at.offset(x, y, z), log.defaultBlockState());
        }
        if (!thick) return;
        // Kořenové náběhy
        for (int i = 0; i < 7; i++) {
            Direction d = Direction.Plane.HORIZONTAL.getRandomDirection(random);
            BlockPos p = at.offset(d.getStepX() == 1 ? 2 : d.getStepX() == -1 ? -1 : random.nextInt(2), 0, d.getStepZ() == 1 ? 2 : d.getStepZ() == -1 ? -1 : random.nextInt(2));
            for (int y = -1; y < 1 + random.nextInt(3); y++) logs.put(p.above(y), log.defaultBlockState());
        }
    }

    private void branch(Vec3 from, double yaw, double up, int length, double tuft) {
        Vec3 way = new Vec3(Math.cos(yaw), up, Math.sin(yaw));
        Direction.Axis axis = Math.abs(up) > 0.9 ? Direction.Axis.Y : Math.abs(way.x) > Math.abs(way.z) ? Direction.Axis.X : Direction.Axis.Z;
        Vec3 p = from;
        for (int i = 0; i < length; i++) {
            p = p.add(way);
            logs.putIfAbsent(BlockPos.containing(p), log.defaultBlockState().trySetValue(RotatedPillarBlock.AXIS, axis));
        }
        if (tuft > 0) blob(p, tuft, tuft * 0.75);
    }

    private void blob(Vec3 c, double r, double ry) {
        int n = (int) Math.ceil(r), m = (int) Math.ceil(ry);
        for (int x = -n; x <= n; x++) for (int y = -m; y <= m; y++) for (int z = -n; z <= n; z++) {
            double d = (x * x + z * z) / (r * r) + y * y / (ry * ry);
            if (d <= 0.8 || d <= 1.12 && random.nextInt(3) > 0) leaves.add(BlockPos.containing(c.x + x, c.y + y, c.z + z));
        }
    }

    private void round(BlockPos at, int size, boolean tall) {
        boolean giant = size == 3;
        int h = giant ? 17 + random.nextInt(7) : height(size, tall ? 6 : 5, tall ? 3 : 2);
        trunk(at, h, giant);
        Vec3 top = Vec3.atCenterOf(at.above(h)).add(giant ? 0.5 : 0, 0, giant ? 0.5 : 0);
        double r = giant ? 4.6 : 2.2 + size * 0.7;
        blob(top.subtract(0, 0.6, 0), r, r * (tall ? 0.95 : 0.75));
        if (tall && size < 3) blob(top.subtract(0, 2.6, 0), r * 0.95, 2);
        int arms = giant ? 9 : size * 2;
        double yaw = random.nextDouble() * 6.28;
        for (int i = 0; i < arms; i++) {
            yaw += 2.4;
            double y = h * (giant ? 0.45 + 0.5 * i / arms : 0.6 + 0.3 * i / Math.max(1, arms));
            branch(new Vec3(top.x, at.getY() + y, top.z), yaw, 0.35 + random.nextDouble() * 0.3, giant ? 4 + random.nextInt(4) : 2 + random.nextInt(size + 1), giant ? 3 + random.nextDouble() : 1.8 + random.nextDouble());
        }
    }

    private void willow(BlockPos at, int size) {
        int h = height(size, 5, 2);
        trunk(at, h, size >= 2);
        Vec3 top = Vec3.atCenterOf(at.above(h));
        blob(top, 2.8 + size * 0.5, 1.8);
        double yaw = random.nextDouble() * 6.28;
        for (int i = 0; i < 4 + size; i++) {
            yaw += 6.28 / (4 + size) + random.nextDouble() * 0.4;
            branch(top.subtract(0, 1.5, 0), yaw, 0.25, 2 + size, 2.2);
        }
    }

    private void conifer(BlockPos at, int size, boolean pine) {
        boolean giant = size == 3;
        int h = giant ? 22 + random.nextInt(9) : height(size, 8, 4);
        trunk(at, h, giant);
        double cx = at.getX() + (giant ? 1 : 0.5), cz = at.getZ() + (giant ? 1 : 0.5);
        if (pine) {
            // Borovice: holý kmen a patra jehličí nahoře
            for (int i = 0; i < 4 + size; i++) blob(new Vec3(cx + random.nextInt(3) - 1, at.getY() + h - i * 1.9, cz + random.nextInt(3) - 1), 1.6 + Math.min(i, 3) * 0.55 + (giant ? 1.4 : 0), 1);
            for (int i = 0; i < 2 + size * 2; i++) branch(new Vec3(cx, at.getY() + h * (0.45 + random.nextDouble() * 0.35), cz), random.nextDouble() * 6.28, 0.15, 2 + random.nextInt(2), random.nextInt(3) == 0 ? 0 : 1.6);
            return;
        }
        double wide = giant ? 4.6 : 2.6 + size * 0.4;
        int bare = h / 5 + 1;
        for (int y = h + 1; y >= bare; y--) {
            double t = (double) (h + 1 - y) / (h - bare), r = Math.max(0.6, wide * t * ((h - y) % 3 == 2 ? 1 : (h - y) % 3 == 1 ? 0.78 : 0.5));
            blob(new Vec3(cx, at.getY() + y, cz), r, 0.9);
        }
        blob(new Vec3(cx, at.getY() + h + 1.5, cz), 0.8, 1.6);
    }

    private boolean soft(BlockPos p) {
        BlockState s = level.getBlockState(p);
        return s.isAir() || s.is(BlockTags.LEAVES) || s.is(BlockTags.SAPLINGS) || s.canBeReplaced();
    }

    private boolean place(BlockPos at, String kind, int size) {
        // Kmen musí mít kam růst; voda u kořenů vrbě nevadí
        for (BlockPos p : logs.keySet()) {
            boolean stem = Math.max(Math.abs(p.getX() - at.getX()), Math.abs(p.getZ() - at.getZ())) <= 1;
            if (stem && p.getY() > at.getY() && !soft(p)) return false;
        }
        Map<BlockPos, Integer> far = new HashMap<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        for (var e : logs.entrySet()) {
            BlockPos p = e.getKey();
            boolean root = p.getY() < at.getY() && level.getBlockState(p).is(BlockTags.DIRT);
            if ((soft(p) || root) && level.ensureCanWrite(p)) level.setBlock(p, e.getValue(), 2 | 16);
            far.put(p, 0);
            queue.add(p);
        }
        // Listí si pamatuje vzdálenost od kmene, jinak by opadalo
        while (!queue.isEmpty()) {
            BlockPos p = queue.poll();
            int d = far.get(p);
            if (d >= 6) continue;
            for (Direction dir : Direction.values()) {
                BlockPos q = p.relative(dir);
                if (leaves.contains(q) && !far.containsKey(q)) {
                    far.put(q, d + 1);
                    queue.add(q);
                }
            }
        }
        for (BlockPos p : leaves) {
            Integer d = far.get(p);
            if (d == null || d == 0 || !level.ensureCanWrite(p)) continue;
            BlockState now = level.getBlockState(p);
            if (now.isAir() || now.canBeReplaced() && now.getFluidState().isEmpty()) level.setBlock(p, leaf.defaultBlockState().setValue(LeavesBlock.DISTANCE, d), 2 | 16);
        }
        if (kind.equals("willow")) droop();
        return true;
    }

    private void droop() {
        BlockState rope = Land.s("willow_branches");
        for (BlockPos p : leaves) {
            if (random.nextInt(3) > 0) continue;
            int n = 1 + random.nextInt(4);
            for (int i = 1; i <= n; i++) {
                BlockPos q = p.below(i);
                if (!level.ensureCanWrite(q) || !level.getBlockState(q).isAir() || !rope.canSurvive(level, q)) break;
                level.setBlock(q, rope, 2);
            }
        }
    }
}
