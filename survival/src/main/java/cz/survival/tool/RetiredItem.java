package cz.survival.tool;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Nářadí ze starší verze modu. Jakmile ho má hráč u sebe, promění se v obyčejné, očarování a jméno zůstanou. */
public final class RetiredItem extends Item {
    private final ResourceLocation now;

    public RetiredItem(Properties p, ResourceLocation now) {
        super(p);
        this.now = now;
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        if (level.isClientSide || !(entity instanceof Player player)) return;
        Inventory inv = player.getInventory();
        // Pořadí ve zbroji a druhé ruce se počítá zvlášť, proto se hledá přímo tenhle kus
        for (int i = 0; i < inv.getContainerSize(); i++) {
            if (inv.getItem(i) != stack) continue;
            ItemStack fresh = stack.transmuteCopy(BuiltInRegistries.ITEM.get(now), 1);
            if (fresh.isDamageableItem()) fresh.setDamageValue(Math.min(fresh.getDamageValue(), fresh.getMaxDamage() - 1));
            inv.setItem(i, fresh);
            return;
        }
    }
}
