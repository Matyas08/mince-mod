package cz.mince.pets;

import com.mojang.serialization.MapCodec;
import cz.mince.furniture.FurnitureBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Pelíšek: ochočený pes nebo kočka si do něj v noci chodí lehnout. */
public final class PetBedBlock extends FurnitureBlock {
    /** Vchod je vepředu (na sever), aby se tam mládě dostalo. */
    private static final VoxelShape SHAPE = Shapes.or(Block.box(0, 0, 0, 16, 3, 16), Block.box(0, 3, 13, 16, 8, 16),
            Block.box(0, 3, 0, 3, 7, 13), Block.box(13, 3, 0, 16, 7, 13));

    public PetBedBlock(Properties properties) {
        super(properties, SHAPE, 0);
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return simpleCodec(PetBedBlock::new);
    }
}
