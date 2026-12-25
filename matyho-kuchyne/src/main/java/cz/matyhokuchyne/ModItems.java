package cz.matyhokuchyne;

import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.Consumables;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.List;

/** Všechny předměty modu. U jídel je první číslo hlad (20 = plný ukazatel) a druhé násobek saturace. */
public final class ModItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MatyhoKuchyne.MODID);

    // Suroviny; zelenina, sýr a rýže se dají i sníst, ale moc nezasytí
    public static final DeferredItem<Item> MOUKA = ITEMS.registerSimpleItem("mouka");
    public static final DeferredItem<Item> RYZE = ITEMS.registerSimpleItem("ryze");
    public static final DeferredItem<Item> VARENA_RYZE = food("varena_ryze", 3, 0.4f);
    public static final DeferredItem<Item> SYR = food("syr", 2, 0.4f);
    public static final DeferredItem<Item> RAJCE = food("rajce", 2, 0.3f);
    public static final DeferredItem<Item> CIBULE = food("cibule", 1, 0.3f);
    public static final DeferredItem<Item> SALAT = food("salat", 1, 0.3f);
    /** Stejně jako obyčejné syrové kuře může způsobit hlad. */
    public static final DeferredItem<Item> SYROVE_KURECI_MASO = ITEMS.registerSimpleItem("syrove_kureci_maso", p -> p.food(values(2, 0.3f), Consumables.CHICKEN));
    public static final DeferredItem<Item> MASLO = ITEMS.registerSimpleItem("maslo");
    public static final DeferredItem<Item> TESTO = ITEMS.registerSimpleItem("testo");
    public static final DeferredItem<Item> KUKURICE = food("kukurice", 2, 0.3f);

    // Menší jídla
    public static final DeferredItem<Item> ZELENINOVY_SALAT = food("zeleninovy_salat", 4, 0.6f);
    public static final DeferredItem<Item> KUKURICNA_PLACKA = food("kukuricna_placka", 4, 0.5f);
    // Běžná jídla
    public static final DeferredItem<Item> SYROVY_SENDVIC = food("syrovy_sendvic", 6, 0.7f);
    public static final DeferredItem<Item> SYROVY_CHLEB = food("syrovy_chleb", 6, 0.65f);
    public static final DeferredItem<Item> MASLOVY_CHLEB = food("maslovy_chleb", 6, 0.6f);
    /** Po snězení zůstane miska. */
    public static final DeferredItem<Item> RAJCATOVA_POLEVKA = ITEMS.registerSimpleItem("rajcatova_polevka",
            p -> p.food(values(6, 0.6f)).usingConvertsTo(Items.BOWL).stacksTo(16));
    // Vydatná jídla
    public static final DeferredItem<Item> KURECI_SENDVIC = food("kureci_sendvic", 7, 0.7f);
    public static final DeferredItem<Item> KURECI_RYZE = food("kureci_ryze", 8, 0.7f);
    public static final DeferredItem<Item> PIZZA = food("pizza", 8, 0.7f);
    public static final DeferredItem<Item> HAMBURGER = food("hamburger", 8, 0.8f);

    /** Pořadí v kreativním inventáři. */
    public static final List<DeferredItem<Item>> SUROVINY = List.of(MOUKA, RYZE, VARENA_RYZE, SYR, RAJCE, CIBULE, SALAT, SYROVE_KURECI_MASO, MASLO, TESTO, KUKURICE);
    public static final List<DeferredItem<Item>> JIDLA = List.of(SYROVY_SENDVIC, HAMBURGER, PIZZA, RAJCATOVA_POLEVKA, KURECI_RYZE, ZELENINOVY_SALAT, SYROVY_CHLEB,
            KURECI_SENDVIC, KUKURICNA_PLACKA, MASLOVY_CHLEB);

    private ModItems() {}

    private static DeferredItem<Item> food(String name, int nutrition, float saturation) {
        return ITEMS.registerSimpleItem(name, p -> p.food(values(nutrition, saturation)));
    }

    private static FoodProperties values(int nutrition, float saturation) {
        return new FoodProperties.Builder().nutrition(nutrition).saturationModifier(saturation).build();
    }
}
