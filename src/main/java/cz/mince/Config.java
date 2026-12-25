package cz.mince;

import net.minecraftforge.common.ForgeConfigSpec;

/** Nastavení v souboru config/mince-common.toml. Názvy klíčů se nemění, aby zůstalo platné už uložené nastavení. */
public final class Config {
    private static final ForgeConfigSpec.Builder BUILDER = new ForgeConfigSpec.Builder();

    public static final ForgeConfigSpec.BooleanValue COINS_ONLY = BUILDER
            .comment("true = vesnicane berou jen mince, druha surovina v cene se nahradi priplatkem.")
            .define("jenZaMince", true);

    public static final ForgeConfigSpec.IntValue SURCHARGE = BUILDER
            .comment("Priplatek ve stribrnych mincich za nahrazenou druhou surovinu.")
            .defineInRange("priplatek", 1, 0, 64);

    public static final ForgeConfigSpec.IntValue SELL_PAYOUT = BUILDER
            .comment("Kolik bronzovych minci zaplati vesnican tam, kde drive daval 1 smaragd (9 = 1 stribrna).")
            .defineInRange("vykupBronzu", 6, 1, 64);

    public static final ForgeConfigSpec.DoubleValue DROP_CHANCE = BUILDER
            .comment("Sance, ze z nepritele zabiteho hracem vypadnou bronzove mince.")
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

    public static final ForgeConfigSpec.IntValue PROTECTION = BUILDER
            .comment("Kolik bloku kolem mesta, cesty a namesti je taky chranenych.")
            .defineInRange("spawn.protection", 15, 0, 200);

    public static final ForgeConfigSpec.BooleanValue AUTO_SPAWN = BUILDER
            .comment("true = v uplne novem svete se mesto s namestim postavi samo a hraci se objevi rovnou v nem. Rozehranych svetu se netyka.")
            .define("spawn.automaticky", true);

    public static final ForgeConfigSpec.IntValue HOME_PRICE = BUILDER
            .comment("Cena teleportu domu v bronzovych mincich (81 = 1 zlata).")
            .defineInRange("home.price", 81, 0, 100000);

    public static final ForgeConfigSpec.IntValue HOME_DAILY = BUILDER
            .comment("Kolikrat za den se hrac muze teleportovat domu.")
            .defineInRange("home.perDay", 2, 0, 1000);

    public static final ForgeConfigSpec.IntValue HOME_RADIUS = BUILDER
            .comment("Kolik bloku na kazdou stranu od domova smi menit jen majitel a jeho kamaradi (50 = pozemek 101x101; 3. uroven domova ma o polovinu vic).")
            .defineInRange("home.velikost", 50, 0, 200);

    public static final ForgeConfigSpec.IntValue RARE_MULTIPLIER = BUILDER
            .comment("Kolikrat drazsi nez drive jsou u vesnicanu vzacne veci (diamantove vybaveni, ocarovane knihy, ...). Plati se zlatymi mincemi.")
            .defineInRange("vzacnosti.nasobek", 3, 1, 50);

    public static final ForgeConfigSpec.BooleanValue VOICES = BUILDER
            .comment("true = vesnicane misto hekani rikaji namluvene hlasky.")
            .define("vesnicane.mluvi", true);

    public static final ForgeConfigSpec.ConfigValue<String> VOICE_LANGUAGE = BUILDER
            .comment("Jakym hlasem vesnicane mluvi: anglicky (ruzne muzske a zenske hlasy, text nad inventarem zustava cesky) nebo cesky (jeden hlas).")
            .defineInList("vesnicane.hlas", "anglicky", java.util.List.of("anglicky", "cesky"));

    public static final ForgeConfigSpec.IntValue TOWNSFOLK = BUILDER
            .comment("Kolik lidi se prochazi po meste a namesti (0 = nikdo).")
            .defineInRange("mesto.obyvatele", 28, 0, 60);

    public static final ForgeConfigSpec.IntValue POSTAGE = BUILDER
            .comment("Cena za poslani jednoho baliku v bronzovych mincich.")
            .defineInRange("post.price", 3, 0, 100000);

    public static final ForgeConfigSpec.IntValue TREASURE_MIN = BUILDER
            .comment("Nejmensi vzdalenost pokladu od spawnu v blocich.")
            .defineInRange("treasure.minDistance", 250, 50, 20000);

    public static final ForgeConfigSpec.IntValue TREASURE_MAX = BUILDER
            .comment("Nejvetsi vzdalenost pokladu od spawnu v blocich.")
            .defineInRange("treasure.maxDistance", 700, 100, 30000);

    public static final ForgeConfigSpec.DoubleValue TRIP_HOURS = BUILDER
            .comment("Po kolika hodinach hrani se objevi dalsi vyprava s bossem (0 = samy se neobjevuji). Cas bezi, jen kdyz nekdo hraje.")
            .defineInRange("vyprava.hodin", 2.0, 0.0, 1000.0);

    public static final ForgeConfigSpec.IntValue TRIP_MINUTES = BUILDER
            .comment("Kolik minut vyprava na hrace ceka, nez zmizi.")
            .defineInRange("vyprava.minut", 60, 5, 10000);

    public static final ForgeConfigSpec.IntValue TRIP_MIN = BUILDER
            .comment("Nejmensi vzdalenost vypravy od spawnu v blocich.")
            .defineInRange("vyprava.minVzdalenost", 400, 150, 20000);

    public static final ForgeConfigSpec.IntValue TRIP_MAX = BUILDER
            .comment("Nejvetsi vzdalenost vypravy od spawnu v blocich.")
            .defineInRange("vyprava.maxVzdalenost", 1100, 200, 30000);

    public static final ForgeConfigSpec.IntValue PICTURES = BUILDER
            .comment("Kolik ruznych obrazku smi byt ulozenych na serveru (jeden ma nejvys 1,5 MB). 0 = nove obrazky vkladat nejde.")
            .defineInRange("obrazy.nejvic", 500, 0, 100000);

    static final ForgeConfigSpec SPEC = BUILDER.build();

    private Config() {}
}
