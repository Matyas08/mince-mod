package cz.survival.plant;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Obyčejná rostlina; jeskynní roste i na kameni. */
public class GroundPlant extends BushBlock {
    private final VoxelShape shape;
    private final boolean cave;

    public GroundPlant(Properties p, int height, boolean cave) {
        super(p);
        shape = Block.box(3, 0, 3, 13, height, 13);
        this.cave = cave;
    }

    @Override
    protected MapCodec<? extends BushBlock> codec() {
        return simpleCodec(p -> new GroundPlant(p, 12, cave));
    }

    @Override
    protected boolean mayPlaceOn(BlockState ground, BlockGetter level, BlockPos pos) {
        return super.mayPlaceOn(ground, level, pos) || cave && ground.isFaceSturdy(level, pos, Direction.UP) || ground.is(BlockTags.SAND) || ground.is(net.minecraft.world.level.block.Blocks.CLAY);
    }

    @Override
    protected VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
        Vec3 o = s.getOffset(l, p);
        return shape.move(o.x, o.y, o.z);
    }
}
