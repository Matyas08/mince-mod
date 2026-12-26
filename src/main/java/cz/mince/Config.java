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

    public static final ForgeConfigSpec.IntValue HOME_MINUTES = BUILDER
            .comment("Po kolika minutach se hrac muze znovu teleportovat domu (0 = bez cekani). Teleport je zdarma.")
            .defineInRange("home.minut", 3, 0, 1440);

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
            .comment("Jakym hlasem vesnicane mluvi: cesky nebo anglicky. Text nad inventarem je vzdy cesky.")
            .defineInList("vesnicane.jazykHlasu", "cesky", java.util.List.of("cesky", "anglicky"));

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

    public static final ForgeConfigSpec.IntValue RESCUE_PRICE = BUILDER
            .comment("Kouzelnik: cena za zachranu veci po smrti v bronzovych mincich (405 = 5 zlatych).")
            .defineInRange("kouzelnik.zachrana", 405, 0, 100000);

    public static final ForgeConfigSpec.IntValue ENCHANT_PRICE = BUILDER
            .comment("Kouzelnik: cena za ocarovani v bronzovych mincich (162 = 2 zlate).")
            .defineInRange("kouzelnik.ocarovani", 162, 0, 100000);

    public static final ForgeConfigSpec.DoubleValue ENCHANT_RISK = BUILDER
            .comment("Kouzelnik: sance, ze se ocarovani nepovede a vec se znici (0.25 = 25 %).")
            .defineInRange("kouzelnik.riziko", 0.25, 0.0, 1.0);

    public static final ForgeConfigSpec.IntValue POTION_PRICE = BUILDER
            .comment("Kouzelnik: cena jednoho lektvaru v bronzovych mincich (90 = 10 stribrnych).")
            .defineInRange("kouzelnik.lektvar", 90, 0, 100000);

    public static final ForgeConfigSpec.IntValue TEMPLE_PRICE = BUILDER
            .comment("Vstup do chramu voidu v bronzovych mincich (9 = 1 stribrna, 0 = zdarma).")
            .defineInRange("chram.vstup", 9, 0, 100000);

    public static final ForgeConfigSpec.IntValue TEMPLE_MINUTES = BUILDER
            .comment("Na kolik minut vstup do chramu plati.")
            .defineInRange("chram.minut", 15, 1, 1440);

    public static final ForgeConfigSpec.DoubleValue SICKNESS = BUILDER
            .comment("Jak casto je Zlatomil Nugetka nemocny (0.4 = 40 % hernich dnu, 0 = nikdy).")
            .defineInRange("nugetka.nemoc", 0.4, 0.0, 1.0);

    public static final ForgeConfigSpec.IntValue GUARDS = BUILDER
            .comment("Kolik strazcu hlida jednu vesnici (0 = zadni).")
            .defineInRange("straze.vesnice", 4, 0, 12);

    public static final ForgeConfigSpec.IntValue HOME_GUARDS = BUILDER
            .comment("Kolik strazcu si muze hrac najmout k domovu (0 = zadne).")
            .defineInRange("straze.domov", 4, 0, 20);

    public static final ForgeConfigSpec.IntValue HOME_GUARD_IRON = BUILDER
            .comment("Kolik zeleza stoji jeden strazce k domovu (surove zelezo nebo ingoty, 0 = zdarma).")
            .defineInRange("straze.domovZelezo", 8, 0, 2000);

    public static final ForgeConfigSpec.IntValue PATROLS = BUILDER
            .comment("Prumerne po kolika minutach nekde poblizku hracu projde hlidka strazcu (0 = nikdy).")
            .defineInRange("straze.hlidky", 20, 0, 1440);

    public static final ForgeConfigSpec.IntValue PICTURES = BUILDER
            .comment("Kolik ruznych obrazku smi byt ulozenych na serveru (jeden ma nejvys 1,5 MB). 0 = nove obrazky vkladat nejde.")
            .defineInRange("obrazy.nejvic", 500, 0, 100000);

    static final ForgeConfigSpec SPEC = BUILDER.build();

    private Config() {}
}
