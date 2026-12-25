package cz.survival.plant;

import net.minecraft.world.item.Item;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.CropBlock;

import java.util.function.Supplier;

public final class FieldCropBlock extends CropBlock {
    private final Supplier<Item> seeds;

    public FieldCropBlock(Properties p, Supplier<Item> seeds) {
        super(p);
        this.seeds = seeds;
    }

    @Override
    protected ItemLike getBaseSeedId() {
        return seeds.get();
    }
}
