package cz.survival.world;

import cz.survival.Content;
import cz.survival.animal.Animals;
import cz.survival.plant.WaterReedBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.material.Fluids;

/** Potoky, mokřady, jezírka, vodopády, horké prameny, ostrůvky, bobří hráze a oblázkové břehy. */
public final class WaterFeature extends Feature<NoneFeatureConfiguration> {
    private static final int M = 3, W = 16 + 2 * M;

    public WaterFeature() {
        super(NoneFeatureConfiguration.CODEC);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> c) {
        Land l = new Land(c);
        int[] h = new int[W * W];
        for (int i = 0; i < h.length; i++) h[i] = l.raw(l.x0 + i % W - M, l.z0 + i / W - M);
        int sea = l.level.getSeaLevel();
        Holder<Biome> middle = l.biome(l.mx, h[(M + 8) * W + M + 8], l.mz);
        if (middle.is(BiomeTags.IS_OCEAN)) return false;
        if (middle.is(BiomeTags.IS_RIVER)) river(l, sea);
        shore(l, h, sea);
        if (!Land.watery(middle)) return true;
        channels(l, h, sea);
        boolean mountain = middle.is(BiomeTags.IS_MOUNTAIN) || middle.is(BiomeTags.IS_HILL);
        if (l.chance(mountain ? 5 : 14)) waterfall(l);
        if (l.chance(mountain ? 14 : 40)) pool(l, l.mx + l.random.nextInt(8) - 4, l.mz + l.random.nextInt(8) - 4, 4 + l.random.nextInt(4), false, 3);
        if (l.chance(mountain ? 45 : 90)) pool(l, l.mx, l.mz, 3 + l.random.nextInt(2), true, 3);
        return true;
    }

    private static int at(int[] h, int x, int z) {
        return h[(z + M) * W + x + M];
    }

    private static int lowest(int[] h, int x, int z, int r) {
        int low = 999;
        for (int a = -r; a <= r; a++) for (int b = -r; b <= r; b++) low = Math.min(low, at(h, x + a, z + b));
        return low;
    }

    /** Hladina každého kousku leží nejvýš tak vysoko jako nejnižší okolní zem, voda proto nikde nevyteče mimo koryto. */
    private static void channels(Land l, int[] h, int sea) {
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                int wx = l.x0 + x, wz = l.z0 + z, top = at(h, x, z);
                if (top < sea || top > 180) continue;
                double in = l.zones.stream(wx, wz);
                boolean stream = in > 0 && l.zones.detail(wx, wz, 700) > -0.35;
                boolean bog = !stream && top < sea + 12 && l.zones.wet(wx, wz) && l.zones.detail(wx, wz, 11) > 0.12;
                if (!stream && !bog || l.level.getFluidState(new BlockPos(wx, top, wz)).is(Fluids.WATER) || !Land.watery(l.biome(wx, top, wz))) continue;
                int level = lowest(h, x, z, stream ? 2 : 1);
                if (bog && top - level > 1 || level < sea - 1 || top - level > 14) continue;
                int depth = stream && in > 1.6 ? 2 : 1;
                for (int y = level + 1; y <= top; y++) l.put(wx, y, wz, Land.AIR);
                // Kus skály i nad jeskyní, aby voda nepropadla
                for (int y = 1; y <= depth + 2; y++) {
                    if (y > depth && !l.get(wx, level - y, wz).isAir()) continue;
                    l.put(wx, level - y, wz, y < depth ? Land.WATER : y == depth ? bed(l, wx, wz, bog) : Blocks.STONE.defaultBlockState());
                }
                BlockPos p = new BlockPos(wx, level, wz);
                l.put(p, Land.WATER);
                for (Direction d : Direction.Plane.HORIZONTAL) {
                    int nx = x + d.getStepX(), nz = z + d.getStepZ();
                    BlockPos q = p.relative(d);
                    if (l.zones.stream(q.getX(), q.getZ()) > 0 && stream) {
                        if (lowest(h, Math.clamp(nx, -1, 16), Math.clamp(nz, -1, 16), 2) < level) l.level.scheduleTick(p, Fluids.WATER, 1);
                    } else {
                        BlockState bank = l.level.getBlockState(q);
                        if (bank.isAir() || bank.canBeReplaced() && bank.getFluidState().isEmpty()) l.put(q, Blocks.GRASS_BLOCK.defaultBlockState());
                    }
                }
            }
        }
    }

    private static BlockState bed(Land l, int x, int z, boolean bog) {
        if (bog) return l.random.nextInt(3) == 0 ? Blocks.CLAY.defaultBlockState() : Blocks.MUD.defaultBlockState();
        double n = l.zones.detail(x, z, 17);
        return n > 0.25 ? Blocks.SAND.defaultBlockState() : n > -0.45 ? Land.s("pebble_gravel") : l.chance(3) ? Blocks.CLAY.defaultBlockState() : Blocks.GRAVEL.defaultBlockState();
    }

    /** Kulaté jezírko zapuštěné do země; horké má dno z termálního kamene. */
    private static boolean pool(Land l, int cx, int cz, int r, boolean hot, int steep) {
        int low = 999, high = -99, R = r + 2;
        for (int x = -R; x <= R; x++) for (int z = -R; z <= R; z++) {
            if (x * x + z * z > R * R) continue;
            int y = l.raw(cx + x, cz + z);
            if (!l.level.getFluidState(new BlockPos(cx + x, y, cz + z)).isEmpty()) return false;
            low = Math.min(low, y);
            high = Math.max(high, y);
        }
        if (high - low > steep || low < l.level.getSeaLevel()) return false;
        for (int x = -R; x <= R; x++) for (int z = -R; z <= R; z++) {
            double d = Math.sqrt(x * x + z * z) + l.zones.detail(cx + x, cz + z, 5) * 0.8;
            int wx = cx + x, wz = cz + z;
            if (d <= r) {
                int deep = 1 + (int) ((r - d) * (hot ? 0.5 : 0.7));
                for (int y = low + 1; y <= high + 1; y++) l.put(wx, y, wz, Land.AIR);
                for (int y = 0; y < deep; y++) l.put(wx, low - y, wz, Land.WATER);
                l.put(wx, low - deep, wz, hot ? Land.s("thermal_stone") : bed(l, wx, wz, false));
                l.put(wx, low - deep - 1, wz, Blocks.STONE);
            } else if (d <= r + 1.6) {
                BlockState rim = hot ? l.pick(Land.s("thermal_stone"), Blocks.CALCITE.defaultBlockState(), Blocks.TUFF.defaultBlockState()) : l.pick(Land.s("pebble_gravel"), Blocks.GRAVEL.defaultBlockState(), Blocks.GRASS_BLOCK.defaultBlockState(), Blocks.GRASS_BLOCK.defaultBlockState());
                int y = l.raw(wx, wz);
                if (y >= low) l.put(wx, y, wz, rim);
                for (int k = Math.min(y, low); k <= low; k++) l.put(wx, k, wz, rim);
                if (hot && l.chance(4)) l.put(wx, y + 1, wz, l.pick(Blocks.CALCITE, Blocks.TUFF));
            }
        }
        return true;
    }

    /** Pramen vyvěrající z hrany skály a tůň pod ním. */
    private static void waterfall(Land l) {
        for (int i = 0; i < 24; i++) {
            int x = l.mx + l.random.nextInt(16) - 8, z = l.mz + l.random.nextInt(16) - 8, top = l.raw(x, z);
            if (!l.level.getFluidState(new BlockPos(x, top, z)).isEmpty()) continue;
            Direction d = Direction.Plane.HORIZONTAL.getRandomDirection(l.random);
            int fx = x + d.getStepX(), fz = z + d.getStepZ(), edge = l.raw(fx, fz), foot = l.raw(x + d.getStepX() * 4, z + d.getStepZ() * 4);
            if (top - edge < 4 || top - foot < 7 || foot < l.level.getSeaLevel() - 1) continue;
            Direction side = d.getClockWise();
            int half = l.random.nextInt(Math.min(3, (top - foot) / 7 + 1) + 1);
            for (int k = -half; k <= half; k++) {
                BlockPos p = new BlockPos(x, top, z).relative(side, k);
                if (l.raw(p.getX(), p.getZ()) < top - 1 || l.raw(p.getX() + d.getStepX(), p.getZ() + d.getStepZ()) > top - 3) continue;
                l.put(p, Land.WATER);
                l.put(p.below(), Blocks.STONE.defaultBlockState());
                l.put(p.above(), Land.AIR);
                l.put(p.relative(d), Land.AIR);
                for (int up = 1; up < 3; up++) l.put(p.relative(d).above(up), Land.AIR);
                BlockPos back = p.relative(d.getOpposite());
                if (l.raw(back.getX(), back.getZ()) < top) l.put(back, Blocks.STONE.defaultBlockState());
                l.level.scheduleTick(p, Fluids.WATER, 1);
                // Mokrá skála kolem vody
                for (int y = top - 1; y > foot; y--) if (l.chance(3) && l.get(p.getX(), y, p.getZ()).is(BlockTags.BASE_STONE_OVERWORLD)) l.put(p.getX(), y, p.getZ(), Blocks.MOSSY_COBBLESTONE);
            }
            for (int k : new int[]{-half - 1, half + 1}) {
                BlockPos p = new BlockPos(x, top, z).relative(side, k);
                l.put(p, l.pick(Blocks.STONE, Blocks.MOSSY_COBBLESTONE, Blocks.COBBLESTONE).defaultBlockState());
                if (l.chance(2)) l.put(p.above(), Blocks.MOSS_CARPET.defaultBlockState());
            }
            pool(l, x + d.getStepX() * 5, z + d.getStepZ() * 5, 3 + half, false, 4);
            return;
        }
    }

    private static void shore(Land l, int[] h, int sea) {
        for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) {
            int y = at(h, x, z), wx = l.x0 + x, wz = l.z0 + z;
            if (y < sea - 1 || y > sea + 1) continue;
            boolean wet = false;
            BlockPos p = new BlockPos(wx, y, wz);
            if (l.water(p)) continue;
            for (int a = -2; a <= 2 && !wet; a++) for (int b = -2; b <= 2 && !wet; b++) wet = at(h, x + a, z + b) == sea - 1 && l.water(new BlockPos(wx + a, sea - 1, wz + b));
            if (!wet || l.biome(wx, y, wz).is(BiomeTags.IS_BEACH)) continue;
            double n = l.zones.detail(wx, wz, 26);
            if (n > 0.2) l.put(p, Land.s("pebble_gravel"));
            else if (n < -0.45) {
                l.put(p, Blocks.SAND.defaultBlockState());
                if (l.get(wx, y - 1, wz).isAir()) l.put(wx, y - 1, wz, Blocks.SANDSTONE);
            }
        }
    }

    private static void river(Land l, int sea) {
        if (l.chance(9)) island(l, sea);
        else if (l.chance(4)) for (int i = 0; i < 8; i++) if (dam(l, sea, l.mx + l.random.nextInt(11) - 5, l.mz + l.random.nextInt(11) - 5)) return;
    }

    private static int depth(Land l, int x, int z, int sea) {
        int d = 0;
        while (d < 12 && l.water(new BlockPos(x, sea - 1 - d, z))) d++;
        return d;
    }

    private static void island(Land l, int sea) {
        int r = 3 + l.random.nextInt(3);
        if (depth(l, l.mx, l.mz, sea) < 2) return;
        for (int x = -r; x <= r; x++) for (int z = -r; z <= r; z++) {
            double d = Math.sqrt(x * x * 0.7 + z * z) + l.zones.detail(l.mx + x, l.mz + z, 4) * 0.8;
            if (d > r) continue;
            int up = d < r * 0.6 ? 1 : 0;
            for (int y = sea - 1 + up; y > sea - 12; y--) {
                BlockPos p = new BlockPos(l.mx + x, y, l.mz + z);
                if (y < sea - 1 && !l.water(p)) break;
                l.put(p, y == sea - 1 + up && d < r * 0.8 ? Blocks.GRASS_BLOCK.defaultBlockState() : d >= r * 0.8 ? l.pick(Land.s("pebble_gravel"), Blocks.SAND.defaultBlockState()) : Blocks.DIRT.defaultBlockState());
            }
        }
        if (r > 3) Trees.grow(l.level, l.random, new BlockPos(l.mx, sea + 1, l.mz), "willow", l.random.nextInt(2));
    }

    /** Hráz z klacků napříč řekou a bobří hrad. */
    private static boolean dam(Land l, int sea, int mx, int mz) {
        if (!l.water(new BlockPos(mx, sea - 1, mz))) return false;
        for (Direction d : new Direction[]{Direction.EAST, Direction.SOUTH}) {
            int a = 0, b = 0;
            while (a < 13 && l.water(new BlockPos(mx, sea - 1, mz).relative(d, a + 1))) a++;
            while (b < 13 && l.water(new BlockPos(mx, sea - 1, mz).relative(d, -b - 1))) b++;
            if (a + b < 4 || a + b > 20 || a == 13 || b == 13) continue;
            Direction flow = d.getClockWise();
            BlockState beam = Blocks.STRIPPED_OAK_LOG.defaultBlockState(), across = Blocks.OAK_WOOD.defaultBlockState();
            for (int i = -b - 1; i <= a + 1; i++) {
                BlockPos p = new BlockPos(mx, sea, mz).relative(d, i);
                int deep = depth(l, p.getX(), p.getZ(), sea);
                for (int y = deep; y >= 0; y--) for (int w = 0; w <= (y > 1 ? 1 : 0); w++) {
                    BlockState s = switch (l.random.nextInt(6)) {
                        case 0 -> Blocks.MUD.defaultBlockState();
                        case 1, 2 -> beam.setValue(RotatedPillarBlock.AXIS, d.getAxis());
                        case 3 -> Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, flow.getAxis());
                        default -> across.setValue(RotatedPillarBlock.AXIS, d.getAxis());
                    };
                    if (y == 0 && l.chance(3)) continue;
                    l.put(p.below(y).relative(flow, w), s);
                }
                if (l.chance(3)) l.plant(p.above(), "twigs");
            }
            // Hrad: kupole s dutinou, vchod je pod vodou
            BlockPos c = new BlockPos(mx, sea - 1, mz).relative(flow, 5).relative(d, (a - b) / 2);
            for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) for (int y = -3; y <= 3; y++) {
                double q = Math.sqrt(x * x + z * z + y * y * 1.3);
                BlockPos p = c.offset(x, y, z);
                if (q > 3.3) continue;
                if (q < 1.9 && y >= 0) l.put(p, Land.AIR);
                else if (y >= -1 || l.water(p)) l.put(p, l.random.nextInt(4) == 0 ? Blocks.MUD.defaultBlockState() : l.pick(beam, across).setValue(RotatedPillarBlock.AXIS, l.pick(Direction.Axis.X, Direction.Axis.Z)));
            }
            for (int i = 0; i < 2; i++) Animals.settle(l.level, Animals.type("beaver"), c.offset(i, 0, 0));
            return true;
        }
        return false;
    }
}
