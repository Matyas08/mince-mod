package cz.survival.wood;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Pařez, který časem zaroste mechem. */
public final class StumpBlock extends Block {
    public static final IntegerProperty MOSS = IntegerProperty.create("moss", 0, 2);
    private static final VoxelShape SHAPE = Block.box(2, 0, 2, 14, 7, 14);

    public StumpBlock(Properties p) {
        super(p);
        registerDefaultState(stateDefinition.any().setValue(MOSS, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(MOSS);
    }

    @Override
    protected boolean isRandomlyTicking(BlockState s) {
        return s.getValue(MOSS) < 2;
    }

    @Override
    protected void randomTick(BlockState s, ServerLevel level, BlockPos pos, RandomSource random) {
        // V dešti roste mech rychleji
        if (random.nextInt(level.isRainingAt(pos.above()) ? 6 : 18) == 0) level.setBlock(pos, s.cycle(MOSS), 2);
    }

    @Override
    protected VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
        return SHAPE;
    }
}
