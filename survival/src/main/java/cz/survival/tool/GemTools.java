package cz.survival.tool;

import cz.survival.camp.TipItem;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.*;

import java.util.List;

/** Nástroje se zvláštní schopností; co dělají, řeší Events a ToolLoot. */
public final class GemTools {
    private GemTools() {}

    private static void tip(Item item, List<Component> lines) {
        lines.add(TipItem.tip("survival.tool." + BuiltInRegistries.ITEM.getKey(item).getPath()));
    }

    public static final class Pickaxe extends PickaxeItem {
        public Pickaxe(Tier t, Properties p) {
            super(t, p);
        }

        @Override
        public void appendHoverText(ItemStack s, TooltipContext c, List<Component> lines, TooltipFlag f) {
            tip(this, lines);
        }
    }

    public static final class Axe extends AxeItem {
        public Axe(Tier t, Properties p) {
            super(t, p);
        }

        @Override
        public void appendHoverText(ItemStack s, TooltipContext c, List<Component> lines, TooltipFlag f) {
            tip(this, lines);
        }
    }

    public static final class Shovel extends ShovelItem {
        public Shovel(Tier t, Properties p) {
            super(t, p);
        }

        @Override
        public void appendHoverText(ItemStack s, TooltipContext c, List<Component> lines, TooltipFlag f) {
            tip(this, lines);
        }
    }

    public static final class Sword extends SwordItem {
        public Sword(Tier t, Properties p) {
            super(t, p);
        }

        @Override
        public void appendHoverText(ItemStack s, TooltipContext c, List<Component> lines, TooltipFlag f) {
            tip(this, lines);
        }
    }
}
