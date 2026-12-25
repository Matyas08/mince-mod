package cz.mince;

import net.minecraftforge.common.ForgeConfigSpec;

/** Nastavení v souboru config/mince-common.toml. Názvy klíčů se nemění, aby zůstalo platné už uložené nastavení. */
public final class Config {
    private static final ForgeConfigSpec.Builder BUILDER = new ForgeConfigSpec.Builder();

    public static final ForgeConfigSpec.BooleanValue COINS_ONLY = BUILDER
            .comment("true = villagers only take coins, a second item in the price is replaced by a surcharge.")
            .define("jenZaMince", true);

    public static final ForgeConfigSpec.IntValue SURCHARGE = BUILDER
            .comment("Surcharge in silver coins for a replaced second item.")
            .defineInRange("priplatek", 1, 0, 64);

    public static final ForgeConfigSpec.IntValue SELL_PAYOUT = BUILDER
            .comment("Bronze coins a villager pays where it used to pay 1 emerald (9 = 1 silver).")
            .defineInRange("vykupBronzu", 6, 1, 64);

    public static final ForgeConfigSpec.DoubleValue DROP_CHANCE = BUILDER
            .comment("Chance that a hostile mob killed by a player drops bronze coins.")
            .defineInRange("sanceNaMince", 0.35, 0.0, 1.0);

    public static final ForgeConfigSpec.IntValue DROP_MAX = BUILDER
            .comment("Highest number of bronze coins from one mob.")
            .defineInRange("maximumMinci", 2, 1, 64);

    public static final ForgeConfigSpec.IntValue DROP_DAILY = BUILDER
            .comment("Bronze coins one player can get from mobs per day (0 = no limit). Bosses do not count.")
            .defineInRange("denniLimitMinci", 128, 0, 1000000);

    public static final ForgeConfigSpec.DoubleValue WHEEL_HOURS = BUILDER
            .comment("Real hours between two spins of the Wheel of Fortune.")
            .defineInRange("kolo.hodin", 3.0, 0.0, 8760.0);

    public static final ForgeConfigSpec.IntValue WHEEL_PRICE = BUILDER
            .comment("Price of a spin in bronze coins (0 = free).")
            .defineInRange("kolo.cenaZatoceni", 0, 0, 100000);

    public static final ForgeConfigSpec.IntValue PROTECTION = BUILDER
            .comment("How many blocks around the spawn town, the path and the market are protected too.")
            .defineInRange("spawn.protection", 15, 0, 200);

    public static final ForgeConfigSpec.IntValue HOME_PRICE = BUILDER
            .comment("Price of a teleport home in bronze coins (81 = 1 gold).")
            .defineInRange("home.price", 81, 0, 100000);

    public static final ForgeConfigSpec.IntValue HOME_DAILY = BUILDER
            .comment("How many times a day a player can teleport home.")
            .defineInRange("home.perDay", 2, 0, 1000);

    public static final ForgeConfigSpec.IntValue POSTAGE = BUILDER
            .comment("Price of sending one parcel in bronze coins.")
            .defineInRange("post.price", 3, 0, 100000);

    public static final ForgeConfigSpec.IntValue TREASURE_MIN = BUILDER
            .comment("Shortest distance of a treasure from the spawn in blocks.")
            .defineInRange("treasure.minDistance", 250, 50, 20000);

    public static final ForgeConfigSpec.IntValue TREASURE_MAX = BUILDER
            .comment("Longest distance of a treasure from the spawn in blocks.")
            .defineInRange("treasure.maxDistance", 700, 100, 30000);

    static final ForgeConfigSpec SPEC = BUILDER.build();

    private Config() {}
}
