package cz.mince;

import net.minecraft.world.entity.npc.VillagerTrades.ItemListing;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;

import java.util.Optional;

/** Převádí nabídky obchodníků ze smaragdů na mince: nakupuje se za stříbrné, výkup se platí bronzovými. */
public final class CoinTrades {
    private CoinTrades() {}

    /** Obalí generátor nabídky tak, aby rovnou vytvářel nabídky za mince. */
    public static ItemListing wrap(ItemListing original) {
        return (trader, random) -> {
            MerchantOffer offer = original.getOffer(trader, random);
            return offer == null ? null : convert(offer);
        };
    }

    /** Nabídku bez smaragdů vrátí beze změny, takže opakovaný převod ničemu nevadí. */
    public static MerchantOffer convert(MerchantOffer offer) {
        ItemCost costA = offer.getItemCostA();
        Optional<ItemCost> costB = offer.getItemCostB();
        ItemStack result = offer.getResult();

        boolean emeraldA = isEmerald(costA);
        boolean emeraldB = costB.filter(CoinTrades::isEmerald).isPresent();
        boolean emeraldResult = result.is(Items.EMERALD);
        if (!emeraldA && !emeraldB && !emeraldResult) {
            // Vzácnosti uložené ještě ve starých cenách
            return costA.itemStack().is(MinceMod.SILVER_COIN.get()) && rare(result) ? copy(offer, gold(costA.count()), costB, result.copy(), 2) : offer;
        }

        ItemCost newA = emeraldA ? coins(costA.count()) : costA;
        Optional<ItemCost> newB = emeraldB ? Optional.of(coins(costB.get().count())) : costB;

        if (emeraldA != emeraldB && costB.isPresent() && !emeraldResult && Config.COINS_ONLY.get()) {
            int price = emeraldA ? costA.count() : costB.get().count();
            newA = coins(price + Config.SURCHARGE.get());
            newB = Optional.empty();
        }

        ItemStack newResult = emeraldResult
                ? new ItemStack(MinceMod.BRONZE_COIN.get(), Math.min(result.getCount() * Config.SELL_PAYOUT.get(), 64))
                : result.copy();

        if (rare(newResult) && newA.itemStack().is(MinceMod.SILVER_COIN.get())) return copy(offer, gold(newA.count()), newB, newResult, 2);
        return copy(offer, newA, newB, newResult, 1000);
    }

    /** Vzácné věci se kupují jen za zlaté mince. */
    public static boolean rare(ItemStack stack) {
        String id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
        return stack.isDamageableItem() && (id.startsWith("diamond_") || id.startsWith("netherite_"))
                || stack.is(Items.ENCHANTED_BOOK) || stack.is(Items.ENDER_PEARL) || stack.is(Items.EXPERIENCE_BOTTLE)
                || stack.is(Items.NAME_TAG) || stack.is(Items.BELL) || stack.is(Items.SADDLE) || stack.is(Items.TRIDENT);
    }

    private static ItemCost gold(int silver) {
        return new ItemCost(MinceMod.GOLD_COIN.get(), Math.clamp((silver * Config.RARE_MULTIPLIER.get() + 8) / 9, 1, 64));
    }

    private static MerchantOffer copy(MerchantOffer offer, ItemCost a, Optional<ItemCost> b, ItemStack result, int stock) {
        int max = Math.min(offer.getMaxUses(), stock);
        MerchantOffer converted = new MerchantOffer(a, b, result,
                Math.min(offer.getUses(), max), max, offer.getXp(), offer.getPriceMultiplier(), offer.getDemand());
        converted.setSpecialPriceDiff(offer.getSpecialPriceDiff());
        return converted;
    }

    private static boolean isEmerald(ItemCost cost) {
        return cost.itemStack().is(Items.EMERALD);
    }

    private static ItemCost coins(int count) {
        return new ItemCost(MinceMod.SILVER_COIN.get(), Math.min(count, 64));
    }
}
