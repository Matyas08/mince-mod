package cz.survival.world;

import cz.survival.Content;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.material.Fluids;

/** Pracovní pohled na jeden chunk při tvorbě světa. */
class Land {
    static final BlockState AIR = Blocks.AIR.defaultBlockState(), WATER = Blocks.WATER.defaultBlockState();
    final WorldGenLevel level;
    final RandomSource random;
    final long seed;
    final Zones zones;
    /** Roh chunku a jeho střed. */
    final int x0, z0, mx, mz;

    Land(FeaturePlaceContext<NoneFeatureConfiguration> c) {
        level = c.level();
        random = c.random();
        seed = level.getSeed();
        zones = Zones.of(seed);
        x0 = c.origin().getX() & ~15;
        z0 = c.origin().getZ() & ~15;
        mx = x0 + 8;
        mz = z0 + 8;
    }

    static BlockState s(String name) {
        return Content.get(name).defaultBlockState();
    }

    @SafeVarargs
    final <T> T pick(T... t) {
        return t[random.nextInt(t.length)];
    }

    boolean chance(int oneIn) {
        return random.nextInt(oneIn) == 0;
    }

    Holder<Biome> biome(int x, int y, int z) {
        return level.getBiome(new BlockPos(x, y, z));
    }

    static boolean wooded(Holder<Biome> b) {
        return b.is(BiomeTags.IS_FOREST) || b.is(BiomeTags.IS_TAIGA) || b.is(Biomes.WINDSWEPT_FOREST);
    }

    static boolean open(Holder<Biome> b) {
        return b.is(Biomes.PLAINS) || b.is(Biomes.SUNFLOWER_PLAINS) || b.is(Biomes.MEADOW) || b.is(Biomes.FLOWER_FOREST);
    }

    /** Kde dává smysl potok: ne poušť, moře ani věčný led. */
    static boolean watery(Holder<Biome> b) {
        return !b.is(BiomeTags.IS_OCEAN) && !b.is(BiomeTags.IS_BADLANDS) && !b.is(Biomes.DESERT) && !b.is(BiomeTags.IS_BEACH) && !b.is(Biomes.ICE_SPIKES) && !b.is(Biomes.FROZEN_PEAKS) && !b.is(Biomes.JAGGED_PEAKS) && !b.is(BiomeTags.IS_SAVANNA)
                && !b.is(Biomes.DEEP_DARK) && !b.is(Biomes.MUSHROOM_FIELDS);
    }

    /** Horní blok původního terénu, bez stromů; hladina vody se počítá. */
    int raw(int x, int z) {
        return level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z) - 1;
    }

    /** Horní blok země teď, pod stromy a rostlinami. */
    int floor(int x, int z) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(x, level.getHeight(Heightmap.Types.OCEAN_FLOOR, x, z) - 1, z);
        while (p.getY() > level.getMinBuildHeight()) {
            BlockState s = level.getBlockState(p);
            if (!s.isAir() && !s.is(BlockTags.LOGS) && !s.is(BlockTags.LEAVES) && !s.canBeReplaced() && s.blocksMotion() && !(s.getBlock() instanceof net.minecraft.world.level.block.HugeMushroomBlock)) break;
            p.move(Direction.DOWN);
        }
        return p.getY();
    }

    BlockState get(int x, int y, int z) {
        return level.getBlockState(new BlockPos(x, y, z));
    }

    boolean free(BlockPos p) {
        BlockState s = level.getBlockState(p);
        return s.isAir() || s.canBeReplaced() && s.getFluidState().isEmpty();
    }

    boolean water(BlockPos p) {
        return level.getFluidState(p).is(Fluids.WATER);
    }

    void put(BlockPos p, BlockState s) {
        if (!level.isOutsideBuildHeight(p) && level.ensureCanWrite(p)) level.setBlock(p, s, 2);
    }

    void put(int x, int y, int z, BlockState s) {
        put(new BlockPos(x, y, z), s);
    }

    void put(int x, int y, int z, Block b) {
        put(x, y, z, b.defaultBlockState());
    }

    /** Postaví rostlinu, jen když tam může růst. */
    boolean plant(BlockPos p, BlockState s) {
        if (!free(p) || !s.canSurvive(level, p)) return false;
        put(p, s);
        return true;
    }

    boolean plant(BlockPos p, String name) {
        return plant(p, s(name));
    }

    BlockPos ground(int spread) {
        int x = mx + random.nextInt(spread * 2) - spread, z = mz + random.nextInt(spread * 2) - spread;
        return new BlockPos(x, floor(x, z) + 1, z);
    }
}
