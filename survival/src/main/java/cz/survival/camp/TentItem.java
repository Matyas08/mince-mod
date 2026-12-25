package cz.survival.camp;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;

public final class TentItem extends TipItem.OfBlock {
    public TentItem(net.minecraft.world.level.block.Block block, Properties p) {
        super(block, p, "survival.tent.tip");
    }

    @Override
    public InteractionResult place(BlockPlaceContext c) {
        Level level = c.getLevel();
        Direction away = c.getHorizontalDirection();
        BlockPos center = c.getClickedPos().relative(away);
        if (!TentBlock.fits(level, center, away.getOpposite()) || c.getPlayer() != null && !c.getPlayer().mayBuild()) {
            if (level.isClientSide && c.getPlayer() != null) c.getPlayer().displayClientMessage(Component.translatable("survival.tent.room"), true);
            return InteractionResult.FAIL;
        }
        if (!level.isClientSide) {
            // Cizí ochrana pozemku musí mít možnost stan zakázat
            var snapshot = net.minecraftforge.common.util.BlockSnapshot.create(level.dimension(), level, center);
            if (net.minecraftforge.event.ForgeEventFactory.onBlockPlace(c.getPlayer(), snapshot, Direction.UP)) return InteractionResult.FAIL;
            TentBlock.build(level, center, away.getOpposite());
            level.playSound(null, center, SoundEvents.WOOL_PLACE, SoundSource.BLOCKS, 1, 0.8f);
            c.getItemInHand().consume(1, c.getPlayer());
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
