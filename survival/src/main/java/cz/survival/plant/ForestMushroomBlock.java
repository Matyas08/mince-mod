package cz.survival.plant;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Houba: roste ve stínu na čemkoli pevném a pomalu se šíří. */
public final class ForestMushroomBlock extends BushBlock {
    private static final MapCodec<ForestMushroomBlock> CODEC = simpleCodec(ForestMushroomBlock::new);
    private static final VoxelShape SHAPE = Block.box(3, 0, 3, 13, 11, 13);

    public ForestMushroomBlock(Properties p) {
        super(p);
    }

    @Override
    protected MapCodec<? extends BushBlock> codec() {
        return CODEC;
    }

    @Override
    protected boolean mayPlaceOn(BlockState ground, BlockGetter level, BlockPos pos) {
        return ground.isFaceSturdy(level, pos, Direction.UP);
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return mayPlaceOn(level.getBlockState(pos.below()), level, pos.below());
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (random.nextInt(40) != 0) return;
        int near = 0;
        for (BlockPos p : BlockPos.betweenClosed(pos.offset(-4, -1, -4), pos.offset(4, 1, 4))) if (level.getBlockState(p).is(this) && ++near >= 5) return;
        BlockPos to = pos.offset(random.nextInt(3) - 1, random.nextInt(2) - random.nextInt(2), random.nextInt(3) - 1);
        if (level.isEmptyBlock(to) && canSurvive(state, level, to) && level.getRawBrightness(to, 0) < 13) level.setBlock(to, state, 2);
    }

    @Override
    protected VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
        Vec3 o = s.getOffset(l, p);
        return SHAPE.move(o.x, o.y, o.z);
    }
}
