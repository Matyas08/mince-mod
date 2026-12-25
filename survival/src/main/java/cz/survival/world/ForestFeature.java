package cz.survival.world;

import cz.survival.Content;
import cz.survival.plant.FruitBushBlock;
import cz.survival.plant.WaterReedBlock;
import cz.survival.wood.HollowLogBlock;
import cz.survival.wood.StumpBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.MultifaceBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/** Všechno, co roste na povrchu: hustší a staré lesy, podrost, houby, louky, břehy a mokřady. */
public final class ForestFeature extends Feature<NoneFeatureConfiguration> {
    public ForestFeature() {
        super(NoneFeatureConfiguration.CODEC);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> c) {
        Land l = new Land(c);
        int y = l.floor(l.mx, l.mz);
        Holder<Biome> b = l.biome(l.mx, y, l.mz);
        if (b.is(BiomeTags.IS_OCEAN)) return false;
        boolean wet = l.zones.wet(l.mx, l.mz) && y < l.level.getSeaLevel() + 14;
        if (Land.wooded(b)) {
            if (l.zones.wild(l.mx, l.mz)) forest(l, b);
        }
        else if (Land.open(b)) meadow(l);
        else if (b.is(BiomeTags.IS_SAVANNA) && l.chance(4)) patch(l, l.ground(7), 6, 5, "wild_flax");
        if (wet || b.is(Biomes.SWAMP)) swamp(l);
        banks(l, wet);
        if (l.chance(3) && !b.is(Biomes.DESERT) && !b.is(BiomeTags.IS_BADLANDS)) patch(l, l.ground(7), 4, 3, "pebbles");
        return true;
    }

    /** Rozhází rostliny kolem místa. */
    private static void patch(Land l, BlockPos at, int count, int spread, String... names) {
        for (int i = 0; i < count; i++) {
            int x = at.getX() + l.random.nextInt(spread * 2 + 1) - spread, z = at.getZ() + l.random.nextInt(spread * 2 + 1) - spread;
            l.plant(new BlockPos(x, l.floor(x, z) + 1, z), Land.s(l.pick(names)));
        }
    }

    private static void forest(Land l, Holder<Biome> b) {
        boolean taiga = b.is(BiomeTags.IS_TAIGA), dark = b.is(Biomes.DARK_FOREST), birch = b.is(Biomes.BIRCH_FOREST) || b.is(Biomes.OLD_GROWTH_BIRCH_FOREST), old = l.zones.old(l.mx, l.mz);
        double dense = l.zones.dense(l.mx, l.mz);
        String[] kinds = taiga ? new String[]{"pine", "pine", "spruce"} : birch ? new String[]{"birch", "beech"} : dark ? new String[]{"oak", "beech"} : new String[]{"beech", "maple", "oak"};
        if (old) {
            if (l.chance(2)) Trees.grow(l.level, l.random, l.ground(4), taiga ? l.pick("pine", "spruce") : l.pick("beech", "oak", "maple"), 3);
            moss(l);
        }
        int trees = (int) Math.round(1.5 + dense * 3) + (old ? 0 : l.random.nextInt(2));
        for (int i = 0; i < trees; i++) Trees.grow(l.level, l.random, l.ground(8), l.pick(kinds), l.random.nextInt(3));
        // Podrost
        for (int i = 0; i < 3 + (dense > 0 ? 2 : 0); i++) patch(l, l.ground(8), 9, 4, "undergrowth", "undergrowth", "wood_fern", "wood_fern", "shrub");
        patch(l, l.ground(8), 4, 6, "twigs");
        if (l.chance(3)) bush(l, l.ground(8), taiga ? "blueberry" : l.pick(Content.BUSHES));
        if (l.chance(old ? 1 : 2)) patch(l, l.ground(8), 3 + l.random.nextInt(3), 2, l.pick(Content.MUSHROOMS));
        if (l.chance(3)) patch(l, l.ground(8), 10, 4, l.pick("bluebell", "snowdrop", "primrose", "forget_me_not", "yarrow"));
        if (l.chance(12)) patch(l, l.ground(7), 5, 3, l.pick("wild_strawberry", "wild_cabbage", "wild_pea"));
        if (l.chance(old ? 1 : 3)) log(l, l.ground(5), kinds, old);
        if (l.chance(4)) {
            BlockPos p = l.ground(8);
            Block stump = Content.get(l.pick(kinds) + "_stump");
            if (l.level.getBlockState(p.below()).is(BlockTags.DIRT) && l.free(p)) l.put(p, stump.defaultBlockState().setValue(StumpBlock.MOSS, l.random.nextInt(3)));
        }
        lichen(l, old ? 40 : 14);
    }

    private static void bush(Land l, BlockPos at, String kind) {
        BlockState s = Land.s(kind + "_bush");
        for (int i = 0; i < 7; i++) {
            int x = at.getX() + l.random.nextInt(7) - 3, z = at.getZ() + l.random.nextInt(7) - 3;
            l.plant(new BlockPos(x, l.floor(x, z) + 1, z), s.setValue(FruitBushBlock.AGE, 1 + l.random.nextInt(3)));
        }
    }

    private static void moss(Land l) {
        for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) {
            int wx = l.x0 + x, wz = l.z0 + z;
            double n = l.zones.detail(wx, wz, 9);
            if (n < 0) continue;
            BlockPos p = new BlockPos(wx, l.floor(wx, wz), wz);
            BlockState s = l.level.getBlockState(p);
            if (n > 0.35 && (s.is(Blocks.GRASS_BLOCK) || s.is(Blocks.PODZOL))) l.put(p, Blocks.MOSS_BLOCK.defaultBlockState());
            else if (s.is(BlockTags.DIRT) && l.chance(2)) l.plant(p.above(), Blocks.MOSS_CARPET.defaultBlockState());
        }
    }

    /** Padlý kmen, někdy dutý. */
    private static void log(Land l, BlockPos at, String[] kinds, boolean old) {
        String kind = l.pick(kinds);
        Direction d = Direction.Plane.HORIZONTAL.getRandomDirection(l.random);
        int length = 4 + l.random.nextInt(old ? 7 : 4);
        boolean hollow = l.chance(2), mossy = old || l.chance(2);
        for (int i = 0; i < length; i++) {
            BlockPos p = at.relative(d, i);
            if (!l.free(p) || l.level.getBlockState(p.below()) == Rooms.CLEARING || !l.level.getBlockState(p.below()).isFaceSturdy(l.level, p.below(), Direction.UP) && i % 3 != 1) length = i;
        }
        if (length < 3) return;
        Block block = switch (kind) {
            case "oak" -> Blocks.OAK_LOG;
            case "spruce" -> Blocks.SPRUCE_LOG;
            case "birch" -> Blocks.BIRCH_LOG;
            default -> Content.get(kind + "_log");
        };
        BlockState s = hollow ? Land.s("hollow_" + kind + "_log").setValue(HollowLogBlock.MOSSY, mossy) : block.defaultBlockState();
        for (int i = 0; i < length; i++) {
            BlockPos p = at.relative(d, i);
            l.put(p, s.setValue(RotatedPillarBlock.AXIS, d.getAxis()));
            if (l.chance(mossy ? 2 : 5) && l.free(p.above())) l.put(p.above(), l.chance(4) ? Land.s(l.pick("honey_fungus", "chanterelle")) : Blocks.MOSS_CARPET.defaultBlockState());
        }
        // Pařez, ze kterého se strom zlomil
        BlockPos stump = at.relative(d, -2);
        if (l.free(stump) && l.level.getBlockState(stump.below()).is(BlockTags.DIRT)) l.put(stump, Content.get(kind + "_stump").defaultBlockState().setValue(StumpBlock.MOSS, mossy ? 2 : 1));
        if (hollow && l.chance(3)) cz.survival.animal.Animals.settle(l.level, cz.survival.animal.Animals.type("hedgehog"), at.relative(d, 1));
    }

    private static void lichen(Land l, int tries) {
        for (int i = 0; i < tries; i++) {
            BlockPos g = l.ground(8);
            BlockPos p = g.above(l.random.nextInt(5));
            if (!l.level.getBlockState(p).isAir()) continue;
            for (Direction d : Direction.values()) {
                BlockState on = l.level.getBlockState(p.relative(d));
                if (!on.is(BlockTags.LOGS) && !on.is(BlockTags.BASE_STONE_OVERWORLD) && !on.is(Blocks.MOSSY_COBBLESTONE) || !on.isFaceSturdy(l.level, p.relative(d), d.getOpposite())) continue;
                l.put(p, Land.s(l.chance(3) ? "orange_lichen" : "gray_lichen").setValue(MultifaceBlock.getFaceProperty(d), true));
                break;
            }
        }
    }

    private static void meadow(Land l) {
        if (l.zones.meadow(l.mx, l.mz)) {
            // Louka: každý druh má svůj koberec, druhy se plynule prolínají
            for (int i = 0; i < 46; i++) {
                BlockPos p = l.ground(8);
                double n = l.zones.detail(p.getX(), p.getZ(), 38) * 4 + 4 + l.random.nextDouble();
                l.plant(p, Land.s(Content.FLOWERS[Math.floorMod((int) n, Content.FLOWERS.length)]));
            }
        } else if (l.chance(4)) patch(l, l.ground(8), 7, 4, l.pick(Content.FLOWERS));
        if (l.chance(9)) patch(l, l.ground(7), 6, 3, l.pick("wild_flax", "wild_pepper", "wild_cabbage", "wild_pea", "wild_strawberry"));
        if (l.chance(12)) Trees.grow(l.level, l.random, l.ground(7), l.pick("beech", "maple"), 1 + l.random.nextInt(2));
        if (l.chance(8)) bush(l, l.ground(7), "hazelnut");
    }

    private static void swamp(Land l) {
        if (l.chance(2)) Trees.grow(l.level, l.random, l.ground(7), "willow", l.random.nextInt(3));
        patch(l, l.ground(8), 8, 5, "cotton_grass", "marsh_marigold", "undergrowth");
        patch(l, l.ground(8), 10, 6, "undergrowth", "wood_fern");
        // Vrby stojící ve vodě
        for (int i = 0; i < 4; i++) {
            BlockPos p = l.ground(7);
            if (l.water(p) && !l.water(p.above()) && Trees.grow(l.level, l.random, p, "willow", l.random.nextInt(2))) break;
        }
        for (int i = 0; i < 26; i++) {
            BlockPos p = l.ground(8);
            if (!l.water(p)) continue;
            while (l.water(p)) p = p.above();
            if (l.level.getBlockState(p).isAir()) l.put(p, Land.s(l.pick("duckweed", "duckweed", "white_water_lily", "pink_water_lily")));
        }
    }

    /** Rákosí, orobinec a rostliny ve vodě a u ní. */
    private static void banks(Land l, boolean wet) {
        for (int i = 0; i < (wet ? 60 : 34); i++) {
            BlockPos p = l.ground(8);
            if (!l.water(p)) {
                if (l.chance(4) && Direction.Plane.HORIZONTAL.stream().anyMatch(d -> l.water(p.below().relative(d)))) l.plant(p, l.pick("marsh_marigold", "wood_fern", "undergrowth"));
                continue;
            }
            if (l.biome(p.getX(), p.getY(), p.getZ()).is(BiomeTags.IS_OCEAN) || !l.level.getBlockState(p).is(Blocks.WATER)) continue;
            double n = l.zones.detail(p.getX(), p.getZ(), 22);
            if (l.level.getBlockState(p.above()).isAir()) {
                BlockState reed = Land.s(n > 0.1 ? "reeds" : "cattail");
                if (Math.abs(n) > 0.12 && reed.setValue(WaterReedBlock.WATERLOGGED, true).canSurvive(l.level, p)) {
                    l.put(p, reed.setValue(WaterReedBlock.WATERLOGGED, true));
                    l.put(p.above(), reed.setValue(DoublePlantBlock.HALF, DoubleBlockHalf.UPPER));
                }
            } else {
                if (l.chance(2)) l.put(p, Land.s("pondweed"));
                BlockPos up = p;
                while (l.water(up)) up = up.above();
                if (n < -0.25 && l.level.getBlockState(up).isAir() && l.chance(3)) l.put(up, Land.s(l.pick("white_water_lily", "pink_water_lily")));
            }
        }
    }
}
