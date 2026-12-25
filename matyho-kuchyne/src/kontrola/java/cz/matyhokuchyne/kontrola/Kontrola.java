package cz.matyhokuchyne.kontrola;

import cz.matyhokuchyne.MatyhoKuchyne;
import cz.matyhokuchyne.ModItems;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.gametest.GameTestHolder;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Spustí se s hotovým modem, vyrobí každý recept, sní každé jídlo a vypíše výsledek. Do vydaného souboru nepatří. */
@GameTestHolder("kuchynekontrola")
@Mod("kuchynekontrola")
public final class Kontrola {
    private final List<String> errors = new ArrayList<>();
    private final Set<String> crafted = new HashSet<>();
    private int checks;
    private GameTestHelper helper;

    public Kontrola() {
        if (FMLEnvironment.dist == Dist.CLIENT) KontrolaKlient.start();
    }

    @GameTest(template = "kuchynekontrola:empty")
    public static void vsechno(GameTestHelper h) {
        Kontrola k = new Kontrola();
        k.helper = h;
        k.run(h.getLevel());
        k.errors.forEach(e -> System.out.println("KONTROLA CHYBA " + e));
        System.out.println("KONTROLA hotovo: " + k.checks + " kontrol, chyb " + k.errors.size());
        h.assertTrue(k.errors.isEmpty(), "chyby: " + k.errors);
        h.succeed();
    }

    private void check(boolean ok, String what) {
        checks++;
        if (!ok) errors.add(what);
    }

    private static Item item(String id) {
        return BuiltInRegistries.ITEM.get(id.contains(":") ? ResourceLocation.parse(id) : ResourceLocation.fromNamespaceAndPath(MatyhoKuchyne.MODID, id));
    }

    private void run(ServerLevel level) {
        check(ModItems.SUROVINY.size() == 11 && ModItems.JIDLA.size() == 10, "pocet predmetu");
        check(BuiltInRegistries.ITEM.keySet().stream().filter(i -> i.getNamespace().equals(MatyhoKuchyne.MODID)).count() == 21, "registrace predmetu");
        check(BuiltInRegistries.CREATIVE_MODE_TAB.keySet().stream().filter(i -> i.getNamespace().equals(MatyhoKuchyne.MODID)).count() == 2, "zalozky");

        // Recepty ze zadání: výsledek, počet, suroviny
        craft(level, "syrovy_sendvic", 2, "minecraft:bread", "minecraft:bread", "syr");
        craft(level, "hamburger", 3, "minecraft:bread", "minecraft:bread", "minecraft:cooked_beef", "syr", "salat", "rajce");
        craft(level, "pizza", 2, "testo", "syr", "rajce", "minecraft:brown_mushroom");
        craft(level, "rajcatova_polevka", 1, "rajce", "rajce", "cibule", "minecraft:bowl");
        craft(level, "kureci_ryze", 2, "varena_ryze", "varena_ryze", "minecraft:cooked_chicken");
        craft(level, "zeleninovy_salat", 2, "salat", "rajce", "cibule", "syr");
        craft(level, "syrovy_chleb", 3, "minecraft:bread", "minecraft:bread", "syr", "maslo");
        craft(level, "kureci_sendvic", 3, "minecraft:bread", "minecraft:bread", "minecraft:cooked_chicken", "salat", "rajce");
        craft(level, "kukuricna_placka", 2, "kukurice", "kukurice", "mouka");
        craft(level, "maslovy_chleb", 1, "minecraft:bread", "maslo");
        craft(level, "mouka", 1, "minecraft:wheat");
        craft(level, "ryze", 2, "minecraft:wheat_seeds", "minecraft:sugar_cane");
        craft(level, "rajce", 2, "minecraft:beetroot_seeds", "minecraft:apple");
        craft(level, "cibule", 2, "minecraft:potato", "minecraft:beetroot");
        craft(level, "salat", 2, "minecraft:beetroot_seeds", "minecraft:kelp");
        craft(level, "kukurice", 2, "minecraft:wheat_seeds", "minecraft:carrot");
        craft(level, "syr", 3, "minecraft:milk_bucket", "minecraft:bone_meal");
        craft(level, "maslo", 3, "minecraft:milk_bucket");
        craft(level, "testo", 2, "mouka", "mouka", "mouka", "minecraft:water_bucket");
        craft(level, "syrove_kureci_maso", 1, "minecraft:chicken");
        for (var type : List.of(RecipeType.SMELTING, RecipeType.SMOKING, RecipeType.CAMPFIRE_COOKING)) {
            for (String[] c : new String[][]{{"ryze", "varena_ryze"}, {"syrove_kureci_maso", "minecraft:cooked_chicken"}, {"testo", "minecraft:bread"}}) {
                var input = new SingleRecipeInput(new ItemStack(item(c[0])));
                ItemStack out = level.getRecipeManager().getRecipeFor(type, input, level).map(r -> r.value().assemble(input, level.registryAccess())).orElse(ItemStack.EMPTY);
                check(out.is(item(c[1])), type + " " + c[0] + " -> " + out);
                if (out.is(item(c[1]))) crafted.add(c[1]);
            }
        }
        long recipes = level.getServer().getRecipeManager().getRecipes().stream().filter(r -> r.id().getNamespace().equals(MatyhoKuchyne.MODID)).count();
        long expected = net.minecraftforge.fml.ModList.get().isLoaded("survival") ? 30 : 29; // pizza s kančím jen se Survivalem
        check(recipes == expected, "nacteno receptu " + recipes + " misto " + expected);
        for (RecipeHolder<?> r : level.getServer().getRecipeManager().getRecipes()) {
            ResourceLocation id = r.id();
            if (id.getNamespace().equals(MatyhoKuchyne.MODID)) check(level.getServer().getAdvancements().get(id.withPrefix("recipes/food/")) != null, "recept se neodemkne v knize: " + id);
        }

        for (var h : ModItems.ITEMS.getEntries()) {
            Item i = h.get();
            String name = h.getId().getPath();
            check(crafted.contains(name), name + " nejde nijak vyrobit");
            boolean meal = ModItems.JIDLA.contains(h);
            var food = i.getDefaultInstance().get(DataComponents.FOOD);
            if (meal) check(food != null && food.nutrition() >= 3 && food.nutrition() <= 8, name + " nema spravny hlad");
            if (food != null) eat(level, i, name);
        }
    }

    /** Suroviny položí do mřížky 3×3 jako hráč a zkusí i opačné pořadí. */
    private void craft(ServerLevel level, String result, int count, String... parts) {
        for (boolean reversed : new boolean[]{false, true}) {
            List<ItemStack> grid = new ArrayList<>();
            for (String p : parts) {
                check(item(p) != Items.AIR, "neznama surovina " + p);
                grid.add(new ItemStack(item(p)));
            }
            while (grid.size() < 9) grid.add(ItemStack.EMPTY);
            CraftingInput input = CraftingInput.of(3, 3, reversed ? grid.reversed() : grid);
            var found = level.getServer().getRecipeManager().getRecipes().stream().filter(r -> r.value().getType() == RecipeType.CRAFTING)
                    .map(r -> (net.minecraft.world.item.crafting.CraftingRecipe) r.value()).filter(r -> r.matches(input, level)).toList();
            check(found.size() == 1, result + ": odpovida receptu " + found.size());
            if (found.isEmpty()) continue;
            ItemStack out = found.getFirst().assemble(input, level.registryAccess());
            check(out.is(item(result)) && out.getCount() == count, result + ": vyslo " + out);
            if (out.is(item(result))) crafted.add(result);
            long buckets = found.getFirst().getRemainingItems(input).stream().filter(s -> s.is(Items.BUCKET)).count();
            check(buckets == java.util.Arrays.stream(parts).filter(p -> p.endsWith("_bucket")).count(), result + ": nevratil se kybl");
        }
    }

    private void eat(ServerLevel level, Item item, String name) {
        var player = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        player.getFoodData().setFoodLevel(5);
        player.getFoodData().setSaturation(0);
        ItemStack stack = new ItemStack(item);
        var food = stack.get(DataComponents.FOOD);
        ItemStack left = stack.finishUsingItem(level, player);
        check(player.getFoodData().getFoodLevel() == 5 + food.nutrition(), name + ": hlad " + player.getFoodData().getFoodLevel());
        check(player.getFoodData().getSaturationLevel() > 0, name + ": bez saturace");
        check(name.equals("rajcatova_polevka") ? left.is(Items.BOWL) : left.isEmpty(), name + ": po snezeni zbylo " + left);
        System.out.println("KONTROLA jidlo " + name + " hlad " + food.nutrition() + " saturace " + food.saturation());
    }
}
