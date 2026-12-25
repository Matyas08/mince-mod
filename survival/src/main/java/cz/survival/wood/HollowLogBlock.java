package cz.survival.wood;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Dutý kmen: malá zvířata jím prolezou a schovávají se v něm. */
public final class HollowLogBlock extends RotatedPillarBlock {
    public static final BooleanProperty MOSSY = BooleanProperty.create("mossy");
    private static final VoxelShape Y = Shapes.or(Block.box(0, 0, 0, 3, 16, 16), Block.box(13, 0, 0, 16, 16, 16), Block.box(3, 0, 0, 13, 16, 3), Block.box(3, 0, 13, 13, 16, 16));
    private static final VoxelShape Z = Shapes.or(Block.box(0, 0, 0, 3, 16, 16), Block.box(13, 0, 0, 16, 16, 16), Block.box(3, 0, 0, 13, 3, 16), Block.box(3, 13, 0, 13, 16, 16));
    private static final VoxelShape X = Shapes.or(Block.box(0, 0, 0, 16, 16, 3), Block.box(0, 0, 13, 16, 16, 16), Block.box(0, 0, 3, 16, 3, 13), Block.box(0, 13, 3, 16, 16, 13));

    public HollowLogBlock(Properties p) {
        super(p);
        registerDefaultState(defaultBlockState().setValue(MOSSY, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        super.createBlockStateDefinition(b);
        b.add(MOSSY);
    }

    @Override
    protected VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
        return s.getValue(AXIS) == Direction.Axis.Y ? Y : s.getValue(AXIS) == Direction.Axis.X ? X : Z;
    }
}
