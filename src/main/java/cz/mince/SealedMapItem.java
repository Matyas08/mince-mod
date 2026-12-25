package cz.mince;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

/** Zapečetěná mapa od zlatníka: poklad vznikne až při rozlomení pečeti. */
public final class SealedMapItem extends Item {
    public SealedMapItem() {
        super(new Properties().stacksTo(16));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level instanceof ServerLevel server) {
            ItemStack map = Treasures.create(server, player.getRandom());
            if (map == null) {
                player.displayClientMessage(Component.translatable("mince.treasure.nowhere").withStyle(ChatFormatting.RED), true);
                return InteractionResultHolder.fail(stack);
            }
            stack.consume(1, player);
            StarterKit.hand((ServerPlayer) player, map);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("mince.treasure.sealed").withStyle(ChatFormatting.GRAY));
    }
}
