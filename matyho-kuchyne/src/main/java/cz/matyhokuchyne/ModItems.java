package cz.matyhokuchyne;

import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.food.Foods;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.List;

/** Všechny předměty modu. U jídel je první číslo hlad (20 = plný ukazatel) a druhé násobek saturace. */
public final class ModItems {
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, MatyhoKuchyne.MODID);

    // Suroviny; zelenina, sýr a rýže se dají i sníst, ale moc nezasytí
    public static final RegistryObject<Item> MOUKA = item("mouka", new Item.Properties());
    public static final RegistryObject<Item> RYZE = item("ryze", new Item.Properties());
    public static final RegistryObject<Item> VARENA_RYZE = food("varena_ryze", 3, 0.4f);
    public static final RegistryObject<Item> SYR = food("syr", 2, 0.4f);
    public static final RegistryObject<Item> RAJCE = food("rajce", 2, 0.3f);
    public static final RegistryObject<Item> CIBULE = food("cibule", 1, 0.3f);
    public static final RegistryObject<Item> SALAT = food("salat", 1, 0.3f);
    /** Stejně jako obyčejné syrové kuře může způsobit hlad. */
    public static final RegistryObject<Item> SYROVE_KURECI_MASO = item("syrove_kureci_maso", new Item.Properties().food(Foods.CHICKEN));
    public static final RegistryObject<Item> MASLO = item("maslo", new Item.Properties());
    public static final RegistryObject<Item> TESTO = item("testo", new Item.Properties());
    public static final RegistryObject<Item> KUKURICE = food("kukurice", 2, 0.3f);

    // Menší jídla
    public static final RegistryObject<Item> ZELENINOVY_SALAT = food("zeleninovy_salat", 4, 0.6f);
    public static final RegistryObject<Item> KUKURICNA_PLACKA = food("kukuricna_placka", 4, 0.5f);
    // Běžná jídla
    public static final RegistryObject<Item> SYROVY_SENDVIC = food("syrovy_sendvic", 6, 0.7f);
    public static final RegistryObject<Item> SYROVY_CHLEB = food("syrovy_chleb", 6, 0.65f);
    public static final RegistryObject<Item> MASLOVY_CHLEB = food("maslovy_chleb", 6, 0.6f);
    /** Po snězení zůstane miska. */
    public static final RegistryObject<Item> RAJCATOVA_POLEVKA = item("rajcatova_polevka",
            new Item.Properties().food(values(6, 0.6f).usingConvertsTo(Items.BOWL).build()).stacksTo(16));
    // Vydatná jídla
    public static final RegistryObject<Item> KURECI_SENDVIC = food("kureci_sendvic", 7, 0.7f);
    public static final RegistryObject<Item> KURECI_RYZE = food("kureci_ryze", 8, 0.7f);
    public static final RegistryObject<Item> PIZZA = food("pizza", 8, 0.7f);
    public static final RegistryObject<Item> HAMBURGER = food("hamburger", 8, 0.8f);

    /** Pořadí v kreativním inventáři. */
    public static final List<RegistryObject<Item>> SUROVINY = List.of(MOUKA, RYZE, VARENA_RYZE, SYR, RAJCE, CIBULE, SALAT, SYROVE_KURECI_MASO, MASLO, TESTO, KUKURICE);
    public static final List<RegistryObject<Item>> JIDLA = List.of(SYROVY_SENDVIC, HAMBURGER, PIZZA, RAJCATOVA_POLEVKA, KURECI_RYZE, ZELENINOVY_SALAT, SYROVY_CHLEB,
            KURECI_SENDVIC, KUKURICNA_PLACKA, MASLOVY_CHLEB);

    private ModItems() {}

    private static RegistryObject<Item> item(String name, Item.Properties properties) {
        return ITEMS.register(name, () -> new Item(properties));
    }

    private static RegistryObject<Item> food(String name, int nutrition, float saturation) {
        return item(name, new Item.Properties().food(values(nutrition, saturation).build()));
    }

    private static FoodProperties.Builder values(int nutrition, float saturation) {
        return new FoodProperties.Builder().nutrition(nutrition).saturationModifier(saturation);
    }
}
