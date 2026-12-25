package cz.survival.camp;

import cz.survival.Content;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

import java.util.List;

/** Balíček s celou výbavou na táboření. */
public final class CampingPackItem extends TipItem {
    public CampingPackItem(Properties p) {
        super(p, "survival.pack.tip");
    }

    public static List<ItemStack> contents() {
        return List.of(new ItemStack(Content.TENT_ITEM.get()), new ItemStack(Content.SLEEPING_BAG_ITEM.get()), new ItemStack(Content.FIRE_PIT_ITEM.get()),
                new ItemStack(Items.COAL, 8), new ItemStack(Items.FISHING_ROD), new ItemStack(Content.HATCHET.get()));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player instanceof ServerPlayer p) {
            // Balíček zmizí i v kreativu, jinak by se výbava množila pod rukama
            stack.shrink(1);
            for (ItemStack s : contents()) if (!p.getInventory().add(s)) p.drop(s, false);
            level.playSound(null, p.blockPosition(), SoundEvents.BUNDLE_DROP_CONTENTS, SoundSource.PLAYERS, 1, 0.9f);
            p.sendSystemMessage(Component.translatable("survival.pack.done").withStyle(net.minecraft.ChatFormatting.GREEN));
        }
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide);
    }
}
