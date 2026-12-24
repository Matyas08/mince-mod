package cz.mince;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

import java.util.function.Supplier;

/** Výhry kola štěstí. Součet vah je 100, váha je tedy šance v procentech. */
public enum Prize {
    NOTHING(30, 0, null),
    BRONZE_3(22, 3, null),
    BRONZE_6(16, 6, null),
    SILVER_1(14, 9, null),
    SILVER_2(9, 18, null),
    SILVER_5(4, 45, null),
    GOLDEN_APPLE(2, 0, () -> Items.GOLDEN_APPLE),
    DIAMOND(2, 0, () -> Items.DIAMOND),
    JACKPOT(1, 81, null);

    public final int weight;
    public final int bronze;
    private final Supplier<Item> item;

    Prize(int weight, int bronze, Supplier<Item> item) {
        this.weight = weight;
        this.bronze = bronze;
        this.item = item;
    }

    public static Prize roll(RandomSource random) {
        int n = random.nextInt(100);
        for (Prize p : values()) {
            n -= p.weight;
            if (n < 0) return p;
        }
        throw new IllegalStateException("Soucet vah neni 100");
    }

    public void award(Player player) {
        if (bronze > 0) Wallet.give(player, bronze);
        if (item != null) Wallet.give(player, item.get(), 1);
    }

    public MutableComponent label() {
        return item != null ? Component.translatable(item.get().getDescriptionId())
                : Component.translatable("mince.prize." + name().toLowerCase(java.util.Locale.ROOT));
    }
}
