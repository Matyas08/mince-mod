package cz.survival.wood;

import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.ToolAction;
import net.minecraftforge.common.ToolActions;

import javax.annotation.Nullable;
import java.util.function.Supplier;

/** Kmen, který jde sekerou oloupat. */
public final class LogBlock extends RotatedPillarBlock {
    @Nullable private final Supplier<? extends Block> bare;

    public LogBlock(Properties p, @Nullable Supplier<? extends Block> bare) {
        super(p);
        this.bare = bare;
    }

    @Nullable
    @Override
    public BlockState getToolModifiedState(BlockState state, UseOnContext context, ToolAction action, boolean simulate) {
        if (bare != null && action == ToolActions.AXE_STRIP && context.getItemInHand().canPerformAction(action)) return bare.get().withPropertiesOf(state);
        return super.getToolModifiedState(state, context, action, simulate);
    }
}
