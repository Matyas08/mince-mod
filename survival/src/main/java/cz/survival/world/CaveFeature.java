package cz.survival.world;

import cz.survival.Content;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.AmethystClusterBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HugeMushroomBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.phys.Vec3;

/** Krystalové jeskyně, velké hlubinné síně a jeskynní rostliny. */
public final class CaveFeature extends Feature<NoneFeatureConfiguration> {
    public CaveFeature() {
        super(NoneFeatureConfiguration.CODEC);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> c) {
        Land l = new Land(c);
        int cx = l.x0 >> 4, cz = l.z0 >> 4;
        if (Places.here(l.seed, Places.CRYSTAL, cx, cz)) crystal(l, new BlockPos(l.mx, Places.crystalDepth(l.seed, cx, cz), l.mz));
        else if (l.chance(34)) hall(l, new BlockPos(l.mx, -44 + l.random.nextInt(34), l.mz));
        flora(l);
        return true;
    }

    /** Vyhloubí dutinu nepravidelného tvaru a utěsní ji proti lávě a vodě. */
    private static void carve(Land l, BlockPos c, double r, double ry, Block... wall) {
        int n = (int) r + 2, m = (int) ry + 2;
        for (int x = -n; x <= n; x++) for (int z = -n; z <= n; z++) for (int y = -m; y <= m; y++) {
            BlockPos p = c.offset(x, y, z);
            double bump = l.zones.detail(p.getX() + p.getY() * 0.7, p.getZ() - p.getY() * 0.7, 7) * 0.14;
            double d = Math.sqrt((x * x + z * z) / (r * r) + y * y / (ry * ry)) + bump;
            if (d < 1) l.put(p, Land.AIR);
            else if (d < 1.22) {
                BlockState s = l.level.getBlockState(p);
                if (!s.getFluidState().isEmpty() || d < 1.12 && !s.isAir() && !s.is(Blocks.BEDROCK) && !s.hasBlockEntity()) {
                    // Souvislé plochy jednoho kamene, ne náhodná mozaika
                    double patch = l.zones.detail(p.getX() + p.getY() * 0.5, p.getZ() + p.getY() * 0.5, 9) * 0.5 + 0.5;
                    l.put(p, wall[Math.clamp((int) (patch * wall.length), 0, wall.length - 1)].defaultBlockState());
                }
            }
        }
    }

    private static BlockPos drop(Land l, BlockPos p, int most) {
        for (int i = 0; i < most && l.level.getBlockState(p.below()).isAir(); i++) p = p.below();
        return p;
    }

    private static void crystal(Land l, BlockPos c) {
        String gem = l.pick("ruby", "sapphire", "topaz");
        double r = 12 + l.random.nextDouble() * 2.5, ry = 7 + l.random.nextDouble() * 2;
        carve(l, c, r, ry, Blocks.CALCITE, Blocks.SMOOTH_BASALT, Blocks.CALCITE, Blocks.DEEPSLATE);
        BlockState core = Land.s(gem + "_crystal");
        // Jezírko, od kterého se světlo odráží
        BlockPos pond = drop(l, c.offset(5, 0, 4), 14);
        for (int x = -4; x <= 4; x++) for (int z = -4; z <= 4; z++) {
            if (x * x + z * z > 14) continue;
            BlockPos p = pond.offset(x, -1, z);
            for (int y = 0; y < 3; y++) l.put(p.above(1 + y), Land.AIR);
            l.put(p, Land.WATER);
            l.put(p.below(), Blocks.CALCITE.defaultBlockState());
            for (Direction d : Direction.Plane.HORIZONTAL) if (l.level.getBlockState(p.relative(d)).isAir()) l.put(p.relative(d), Blocks.CALCITE.defaultBlockState());
        }
        // Šikmé krystalové hroty z podlahy, stěn i stropu
        for (int i = 0; i < 22; i++) {
            double a = l.random.nextDouble() * 6.283, b = Math.asin(l.random.nextDouble() * 2 - 1);
            Vec3 out = new Vec3(Math.cos(a) * Math.cos(b) * r, Math.sin(b) * ry, Math.sin(a) * Math.cos(b) * r);
            Vec3 way = out.scale(-1).normalize().add(l.random.nextGaussian() * 0.25, l.random.nextGaussian() * 0.25, l.random.nextGaussian() * 0.25).normalize();
            int length = 3 + l.random.nextInt(6);
            boolean thick = length > 5;
            String kind = l.chance(6) ? l.pick("ruby", "sapphire", "topaz") : gem;
            Vec3 p = Vec3.atCenterOf(c).add(out.scale(1.04));
            for (int k = 0; k < length; k++) {
                BlockPos q = BlockPos.containing(p.add(way.scale(k)));
                l.put(q, Land.s(kind + "_crystal"));
                if (thick && k < length - 2) {
                    l.put(q.east(), Land.s(kind + "_crystal"));
                    l.put(q.south(), Land.s(kind + "_crystal"));
                }
            }
            // Ostrá špička ve směru růstu
            Direction to = Direction.getNearest(way.x, way.y, way.z);
            BlockPos end = BlockPos.containing(p.add(way.scale(length - 1))).relative(to);
            if (l.level.getBlockState(end).isAir()) l.put(end, Land.s(kind + "_cluster").setValue(AmethystClusterBlock.FACING, to));
        }
        // Střed poznává stará mapa
        BlockPos mid = drop(l, c, 13);
        l.put(mid.below(), core);
        for (int y = 0; y < 3; y++) l.put(mid.above(y), Land.AIR);
        clusters(l, c, (int) r, (int) ry, gem, 260);
        for (int i = 0; i < 26; i++) {
            BlockPos p = drop(l, c.offset(l.random.nextInt(19) - 9, 0, l.random.nextInt(19) - 9), 13);
            l.plant(p, "crystal_flower");
        }
        BlockPos chest = drop(l, c.offset(-6, 0, -3), 13);
        l.put(chest, Blocks.CHEST.defaultBlockState());
        net.minecraft.world.RandomizableContainer.setBlockEntityLootTable(l.level, l.random, chest, Rooms.loot("crystal"));
    }

    private static void clusters(Land l, BlockPos c, int r, int ry, String gem, int tries) {
        for (int i = 0; i < tries; i++) {
            BlockPos p = c.offset(l.random.nextInt(r * 2 + 1) - r, l.random.nextInt(ry * 2 + 1) - ry, l.random.nextInt(r * 2 + 1) - r);
            if (!l.level.getBlockState(p).isAir()) continue;
            Direction d = Direction.getRandom(l.random);
            BlockPos on = p.relative(d.getOpposite());
            if (l.level.getBlockState(on).isFaceSturdy(l.level, on, d)) l.put(p, Land.s((l.chance(8) ? l.pick("ruby", "sapphire", "topaz") : gem) + "_cluster").setValue(AmethystClusterBlock.FACING, d));
        }
    }

    /** Hlubinná síň s obřími svítícími houbami. */
    private static void hall(Land l, BlockPos c) {
        double r = 12 + l.random.nextDouble() * 5, ry = 7 + l.random.nextDouble() * 4;
        carve(l, c, r, ry, Blocks.DEEPSLATE, Blocks.DEEPSLATE, Blocks.TUFF, Blocks.MOSS_BLOCK);
        for (int x = (int) -r; x <= r; x++) for (int z = (int) -r; z <= r; z++) {
            if (x * x + z * z > r * r) continue;
            BlockPos p = drop(l, c.offset(x, 0, z), 14).below();
            if (l.level.getBlockState(p).isAir()) continue;
            double n = l.zones.detail(p.getX(), p.getZ(), 6);
            if (n > -0.1) l.put(p, Blocks.MOSS_BLOCK.defaultBlockState());
            if (n < -0.62 && !l.level.getBlockState(p.below()).isAir()) {
                l.put(p.below(), Blocks.CLAY.defaultBlockState());
                boolean closed = Direction.Plane.HORIZONTAL.stream().allMatch(d -> !l.level.getBlockState(p.relative(d)).isAir());
                if (closed) l.put(p, Land.WATER);
            }
        }
        for (int i = 0; i < 5; i++) giant(l, drop(l, c.offset(l.random.nextInt(17) - 8, 0, l.random.nextInt(17) - 8), 14));
        for (int i = 0; i < 170; i++) dress(l, c.offset(l.random.nextInt((int) r * 2) - (int) r, l.random.nextInt((int) ry * 2) - (int) ry, l.random.nextInt((int) r * 2) - (int) r));
        for (int i = 0; i < 3; i++) cz.survival.animal.Animals.settle(l.level, cz.survival.animal.Animals.type("salamander"), drop(l, c.offset(i * 2 - 2, 0, 3), 14));
    }

    private static void giant(Land l, BlockPos p) {
        if (!l.level.getBlockState(p).isAir() || l.level.getBlockState(p.below()).isAir()) return;
        int h = 4 + l.random.nextInt(4), r = 2 + l.random.nextInt(2);
        for (int y = 0; y <= h + 1; y++) if (!l.level.getBlockState(p.above(y)).isAir()) return;
        BlockState stem = Blocks.MUSHROOM_STEM.defaultBlockState().setValue(HugeMushroomBlock.UP, false).setValue(HugeMushroomBlock.DOWN, false), cap = l.pick(Blocks.WARPED_WART_BLOCK, Blocks.WARPED_WART_BLOCK, Blocks.BROWN_MUSHROOM_BLOCK).defaultBlockState();
        for (int y = 0; y < h; y++) l.put(p.above(y), stem);
        for (int x = -r; x <= r; x++) for (int z = -r; z <= r; z++) {
            double d = Math.sqrt(x * x + z * z);
            if (d > r + 0.4) continue;
            BlockPos q = p.offset(x, h - (d > r - 0.6 ? 1 : 0), z);
            if (l.level.getBlockState(q).isAir()) l.put(q, d > 0.5 && d < r - 0.6 && l.chance(4) ? Blocks.SHROOMLIGHT.defaultBlockState() : cap);
        }
    }

    /** Osadí jedno místo v jeskyni, podle toho, jestli je u podlahy, nebo u stropu. */
    private static void dress(Land l, BlockPos p) {
        if (!l.level.getBlockState(p).isAir()) return;
        if (l.random.nextInt(4) > 0) {
            BlockPos q = drop(l, p, 9);
            if (l.level.getBlockState(q).isAir()) l.plant(q, l.pick("cave_grass", "cave_grass", "glowcap", "bluecap", "shadecap", "cave_grass"));
            return;
        }
        for (int i = 0; i < 10 && l.level.getBlockState(p.above()).isAir(); i++) p = p.above();
        BlockState roots = Land.s("glow_roots");
        for (int i = 0, n = 1 + l.random.nextInt(3); i < n; i++) if (l.level.getBlockState(p.below(i)).isAir() && roots.canSurvive(l.level, p.below(i))) l.put(p.below(i), roots);
    }

    private static void flora(Land l) {
        if (l.zones.cave(l.mx, l.mz) < 0.1) return;
        for (int i = 0; i < 26; i++) {
            BlockPos p = new BlockPos(l.x0 + l.random.nextInt(16), -54 + l.random.nextInt(100), l.z0 + l.random.nextInt(16));
            if (!l.level.getBlockState(p).isAir() || l.level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR, p.getX(), p.getZ()) < p.getY() + 6) continue;
            BlockPos floor = drop(l, p, 12);
            if (l.level.getBlockState(floor.below()).is(BlockTags.BASE_STONE_OVERWORLD) && l.chance(2)) {
                for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) for (int y = 0; y >= -1; y--) {
                    BlockPos q = floor.offset(x, y - 1, z);
                    if (x * x + z * z < 5 + l.random.nextInt(3) && l.level.getBlockState(q).is(BlockTags.BASE_STONE_OVERWORLD) && l.level.getBlockState(q.above()).isAir()) l.put(q, Blocks.MOSS_BLOCK.defaultBlockState());
                }
            }
            for (int k = 0; k < 7; k++) dress(l, floor.offset(l.random.nextInt(7) - 3, 1 + l.random.nextInt(2), l.random.nextInt(7) - 3));
        }
    }
}
