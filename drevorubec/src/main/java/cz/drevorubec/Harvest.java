package cz.drevorubec;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CocoaBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.ForgeHooks;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import javax.annotation.Nullable;
import java.util.List;

/** Zralá plodina se pravým tlačítkem sklidí a sama znovu zasadí. */
public final class Harvest {
    private Harvest() {}

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onUse(PlayerInteractEvent.RightClickBlock event) {
        if (event.getHand() != InteractionHand.MAIN_HAND || !(event.getEntity() instanceof ServerPlayer player)
                || !(event.getLevel() instanceof ServerLevel level) || player.isSpectator() || player.isShiftKeyDown()
                || event.getUseBlock() == Event.Result.DENY) return;
        BlockPos pos = event.getPos();
        BlockState ripe = level.getBlockState(pos), young = replanted(ripe);
        if (young == null) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.FAIL);
        // Stejná otázka jako při ničení: ochrana města a domovů smí říct ne a úkoly na sklizeň se započítají
        if (ForgeHooks.onBlockBreakEvent(level, player.gameMode.getGameModeForPlayer(), player, pos) == -1) return;
        List<ItemStack> drops = Block.getDrops(ripe, level, pos, null, player, player.getMainHandItem());
        // Jedno semínko z úrody padne na nové zasazení
        ItemStack seed = ripe.getBlock().getCloneItemStack(level, pos, ripe);
        for (ItemStack drop : drops) {
            if (drop.is(seed.getItem())) {
                drop.shrink(1);
                break;
            }
        }
        level.levelEvent(LevelEvent.PARTICLES_DESTROY_BLOCK, pos, Block.getId(ripe));
        level.setBlock(pos, young, Block.UPDATE_ALL);
        for (ItemStack drop : drops) if (!drop.isEmpty()) Block.popResource(level, pos, drop);
        player.swing(InteractionHand.MAIN_HAND, true);
        event.setCancellationResult(InteractionResult.SUCCESS);
    }

    /** Čerstvě zasazená podoba zralé plodiny; null, když to plodina není nebo ještě neuzrála. */
    @Nullable
    private static BlockState replanted(BlockState state) {
        if (state.getBlock() instanceof CropBlock crop) return crop.isMaxAge(state) ? crop.getStateForAge(0) : null;
        if (state.getBlock() instanceof NetherWartBlock) return state.getValue(NetherWartBlock.AGE) == NetherWartBlock.MAX_AGE ? state.setValue(NetherWartBlock.AGE, 0) : null;
        if (state.getBlock() instanceof CocoaBlock) return state.getValue(CocoaBlock.AGE) == CocoaBlock.MAX_AGE ? state.setValue(CocoaBlock.AGE, 0) : null;
        return null;
    }
}
