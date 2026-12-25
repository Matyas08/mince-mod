package cz.mince;

import net.minecraftforge.common.ForgeConfigSpec;

/** Nastavení v souboru config/mince-common.toml. */
public final class Config {
    private static final ForgeConfigSpec.Builder BUILDER = new ForgeConfigSpec.Builder();

    public static final ForgeConfigSpec.BooleanValue COINS_ONLY = BUILDER
            .comment("true = nakupuje se jen za mince, druha surovina (napr. kniha u ocarovane knihy) se nahradi priplatkem.",
                    "false = druha surovina zustane soucasti ceny.")
            .define("jenZaMince", true);

    public static final ForgeConfigSpec.IntValue SURCHARGE = BUILDER
            .comment("Priplatek ve stribrnych mincich za nahrazenou druhou surovinu.")
            .defineInRange("priplatek", 1, 0, 64);

    public static final ForgeConfigSpec.IntValue SELL_PAYOUT = BUILDER
            .comment("Kolik bronzovych minci zaplati vesnican tam, kde drive daval 1 smaragd (9 = 1 stribrna).",
                    "Mene nez 9 brani tomu, aby se penize ve hre hromadily.")
            .defineInRange("vykupBronzu", 6, 1, 64);

    public static final ForgeConfigSpec.DoubleValue DROP_CHANCE = BUILDER
            .comment("Sance, ze z nepritele zabiteho hracem vypadnou bronzove mince (0 = vypnuto, 1 = vzdy).")
            .defineInRange("sanceNaMince", 0.35, 0.0, 1.0);

    public static final ForgeConfigSpec.IntValue DROP_MAX = BUILDER
            .comment("Nejvyssi pocet bronzovych minci z jednoho nepritele.")
            .defineInRange("maximumMinci", 2, 1, 64);

    public static final ForgeConfigSpec.IntValue DROP_DAILY = BUILDER
            .comment("Kolik bronzovych minci muze hrac za den ziskat z nepratel (0 = bez omezeni). Bossove se nepocitaji.")
            .defineInRange("denniLimitMinci", 128, 0, 1000000);

    public static final ForgeConfigSpec.DoubleValue WHEEL_HOURS = BUILDER
            .comment("Po kolika hodinach (skutecneho casu) muze hrac znovu tocit kolem stesti.")
            .defineInRange("kolo.hodin", 3.0, 0.0, 8760.0);

    public static final ForgeConfigSpec.IntValue WHEEL_PRICE = BUILDER
            .comment("Cena zatoceni v bronzovych mincich (0 = zdarma).")
            .defineInRange("kolo.cenaZatoceni", 0, 0, 100000);

    static final ForgeConfigSpec SPEC = BUILDER.build();

    private Config() {}
}
