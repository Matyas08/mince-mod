package cz.mince;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Práce s mincemi v inventáři. Částky jsou v bronzových: stříbrná = 9, zlatá = 81. */
public final class Wallet {
    public static final int SILVER = 9;
    public static final int GOLD = 81;

    private Wallet() {}

    public static int balance(Player player) {
        Inventory inv = player.getInventory();
        return inv.countItem(MinceMod.BRONZE_COIN.get())
                + SILVER * inv.countItem(MinceMod.SILVER_COIN.get())
                + GOLD * inv.countItem(MinceMod.GOLD_COIN.get());
    }

    /** Zaplatí nejdřív drobnými, větší minci podle potřeby rozmění a zbytek vrátí. */
    public static boolean pay(Player player, int price) {
        if (balance(player) < price) return false;
        int left = price;
        left -= take(player, MinceMod.BRONZE_COIN.get(), left);
        left -= SILVER * take(player, MinceMod.SILVER_COIN.get(), ceil(left, SILVER));
        if (left > 0) left -= GOLD * take(player, MinceMod.GOLD_COIN.get(), ceil(left, GOLD));
        give(player, -left);
        return true;
    }

    public static void give(Player player, int bronze) {
        give(player, MinceMod.GOLD_COIN.get(), bronze / GOLD);
        give(player, MinceMod.SILVER_COIN.get(), bronze % GOLD / SILVER);
        give(player, MinceMod.BRONZE_COIN.get(), bronze % SILVER);
    }

    static void give(Player player, Item item, int count) {
        while (count > 0) {
            ItemStack stack = new ItemStack(item, Math.min(count, item.getDefaultMaxStackSize()));
            count -= stack.getCount();
            if (!player.getInventory().add(stack)) player.drop(stack, false);
        }
    }

    private static int ceil(int value, int unit) {
        return (value + unit - 1) / unit;
    }

    private static int take(Player player, Item item, int max) {
        if (max <= 0) return 0;
        return player.getInventory().clearOrCountMatchingItems(s -> s.is(item), max, player.inventoryMenu.getCraftSlots());
    }
}
