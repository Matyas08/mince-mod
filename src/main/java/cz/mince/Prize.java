package cz.mince;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

import java.util.List;
import java.util.function.Supplier;

/** Výhry kola štěstí. Součet vah je 100, váha je tedy šance v procentech. */
public enum Prize {
    NOTHING(20, 0, null, Blocks.BLACK_CONCRETE),
    BRONZE_6(20, 6, null, Blocks.ORANGE_CONCRETE),
    SILVER_1(20, 9, null, Blocks.WHITE_CONCRETE),
    SILVER_3(14, 27, null, Blocks.LIGHT_BLUE_CONCRETE),
    SILVER_5(9, 45, null, Blocks.BLUE_CONCRETE),
    GOLDEN_APPLE(7, 0, () -> Items.GOLDEN_APPLE, Blocks.RED_CONCRETE),
    DIAMOND(5, 0, () -> Items.DIAMOND, Blocks.DIAMOND_BLOCK),
    GOLD_1(4, 81, null, Blocks.LIME_CONCRETE),
    JACKPOT(1, 405, null, Blocks.GOLD_BLOCK);

    /** Pořadí 16 políček velkého kola po směru hodinových ručiček odshora. */
    public static final List<Prize> SEGMENTS = List.of(JACKPOT, NOTHING, BRONZE_6, SILVER_1, DIAMOND, NOTHING, SILVER_3, BRONZE_6,
            GOLD_1, NOTHING, SILVER_1, GOLDEN_APPLE, BRONZE_6, NOTHING, SILVER_5, SILVER_1);

    public final int weight;
    public final int bronze;
    private final Supplier<Item> item;
    final Block color;

    Prize(int weight, int bronze, Supplier<Item> item, Block color) {
        this.weight = weight;
        this.bronze = bronze;
        this.item = item;
        this.color = color;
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
