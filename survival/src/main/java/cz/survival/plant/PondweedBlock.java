package cz.survival.plant;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.LiquidBlockContainer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import javax.annotation.Nullable;

/** Vodní rostlina, žije jen pod hladinou. */
public final class PondweedBlock extends BushBlock implements LiquidBlockContainer {
    private static final MapCodec<PondweedBlock> CODEC = simpleCodec(PondweedBlock::new);
    private static final VoxelShape SHAPE = Block.box(2, 0, 2, 14, 13, 14);

    public PondweedBlock(Properties p) {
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

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext c) {
        FluidState f = c.getLevel().getFluidState(c.getClickedPos());
        return f.is(Fluids.WATER) && f.getAmount() == 8 ? super.getStateForPlacement(c) : null;
    }

    @Override
    protected BlockState updateShape(BlockState s, Direction dir, BlockState other, LevelAccessor level, BlockPos pos, BlockPos from) {
        BlockState now = super.updateShape(s, dir, other, level, pos, from);
        if (!now.isAir()) level.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
        else return Fluids.WATER.getSource(false).createLegacyBlock();
        return now;
    }

    @Override
    protected FluidState getFluidState(BlockState s) {
        return Fluids.WATER.getSource(false);
    }

    @Override
    protected VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
        return SHAPE;
    }

    @Override
    public boolean canPlaceLiquid(@Nullable net.minecraft.world.entity.player.Player p, BlockGetter l, BlockPos pos, BlockState s, Fluid f) {
        return false;
    }

    @Override
    public boolean placeLiquid(LevelAccessor l, BlockPos p, BlockState s, FluidState f) {
        return false;
    }
}
