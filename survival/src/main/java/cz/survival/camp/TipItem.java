package cz.survival.camp;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BedItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.Block;

import java.util.List;

/** Předmět s krátkou radou v popisku. */
public class TipItem extends Item {
    private final String tip;

    public TipItem(Properties p, String tip) {
        super(p);
        this.tip = tip;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(tip(tip));
    }

    public static Component tip(String key) {
        return Component.translatable(key).withStyle(ChatFormatting.GRAY);
    }

    public static class OfBlock extends BlockItem {
        private final String tip;

        public OfBlock(Block block, Properties p, String tip) {
            super(block, p);
            this.tip = tip;
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
            lines.add(tip(tip));
        }
    }

    public static class Bed extends BedItem {
        private final String tip;

        public Bed(Block block, Properties p, String tip) {
            super(block, p);
            this.tip = tip;
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
            lines.add(tip(tip));
        }
    }
}
