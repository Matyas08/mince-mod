package cz.survival;

import cz.survival.camp.*;
import cz.survival.plant.*;
import cz.survival.tool.*;
import cz.survival.wood.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.grower.TreeGrower;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.block.state.properties.WoodType;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraftforge.common.ForgeTier;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.*;
import net.minecraft.world.level.ItemLike;
import java.util.function.Function;
import java.util.function.Supplier;

/** Všechny bloky a předměty modu. Názvy odpovídají tomu, co vyrábí tools/generuj.py. */
public final class Content {
    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, Survival.ID);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, Survival.ID);
    private static final DeferredRegister<ArmorMaterial> ARMOR = DeferredRegister.create(Registries.ARMOR_MATERIAL, Survival.ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, Survival.ID);

    /** Co a v jakém pořadí ukazuje kreativní záložka. */
    public static final List<Supplier<? extends ItemLike>> SHOWN = new ArrayList<>();
    static final Map<Supplier<? extends Block>, int[]> FLAMMABLE = new LinkedHashMap<>();
    private static final Map<String, RegistryObject<? extends Block>> BY_NAME = new LinkedHashMap<>();

    // --- kempování ---
    public static final RegistryObject<Item> CAMPING_PACK = item("camping_pack", p -> new CampingPackItem(p.stacksTo(1)));
    public static final RegistryObject<TentBlock> TENT = BLOCKS.register("tent", () -> new TentBlock(props(MapColor.COLOR_ORANGE, 0.6f, SoundType.WOOL).noOcclusion().isSuffocating(Content::never).isViewBlocking(Content::never).pushReaction(PushReaction.BLOCK).ignitedByLava()));
    public static final RegistryObject<Item> TENT_ITEM = item("tent", p -> new TentItem(TENT.get(), p.stacksTo(1)));
    public static final RegistryObject<SleepingBagBlock> SLEEPING_BAG = BLOCKS.register("sleeping_bag", () -> new SleepingBagBlock(props(MapColor.COLOR_GREEN, 0.2f, SoundType.WOOL).noOcclusion().pushReaction(PushReaction.DESTROY).ignitedByLava()));
    public static final RegistryObject<Item> SLEEPING_BAG_ITEM = item("sleeping_bag", p -> new TipItem.Bed(SLEEPING_BAG.get(), p.stacksTo(1), "survival.bag.tip"));
    public static final RegistryObject<FirePitBlock> FIRE_PIT = BLOCKS.register("fire_pit", () -> new FirePitBlock(props(MapColor.STONE, 1.2f, SoundType.STONE).noOcclusion().lightLevel(s -> s.getValue(FirePitBlock.LIT) ? 15 : 0)));
    public static final RegistryObject<Item> FIRE_PIT_ITEM = item("fire_pit", p -> new TipItem.OfBlock(FIRE_PIT.get(), p, "survival.fire.tip"));
    public static final RegistryObject<Item> HATCHET = item("hatchet", p -> new AxeItem(Tiers.IRON, p.attributes(AxeItem.createAttributes(Tiers.IRON, 4, -2.8f))));
    public static final RegistryObject<ZiplinePostBlock> ZIPLINE_POST = BLOCKS.register("zipline_post", () -> new ZiplinePostBlock(props(MapColor.WOOD, 2, SoundType.WOOD).noOcclusion().pushReaction(PushReaction.BLOCK)));
    public static final RegistryObject<Item> ZIPLINE_POST_ITEM = item("zipline_post", p -> new DoubleHighBlockItem(ZIPLINE_POST.get(), p));
    public static final RegistryObject<Item> ROPE = item("rope", p -> new TipItem(p, "survival.rope.tip"));
    public static final RegistryObject<Item> PULLEY = item("pulley", p -> new TipItem(p.stacksTo(1), "survival.pulley.tip"));
    public static final RegistryObject<Item> OLD_MAP = item("old_map", p -> new OldMapItem(p.stacksTo(1)));

    public static final RegistryObject<BlockEntityType<FirePitBlock.Pit>> FIRE_PIT_ENTITY = BLOCK_ENTITIES.register("fire_pit", () -> BlockEntityType.Builder.of(FirePitBlock.Pit::new, FIRE_PIT.get()).build(null));
    public static final RegistryObject<BlockEntityType<ZiplinePostBlock.Post>> ZIPLINE_ENTITY = BLOCK_ENTITIES.register("zipline_post", () -> BlockEntityType.Builder.of(ZiplinePostBlock.Post::new, ZIPLINE_POST.get()).build(null));

    // --- dřeva ---
    public static final String[] WOODS = {"willow", "beech", "maple", "pine"};
    public static final String[] STUMPS = {"oak", "spruce", "birch", "dark_oak", "jungle", "acacia", "cherry", "mangrove", "willow", "beech", "maple", "pine"};

    static {
        for (String w : WOODS) wood(w);
        for (String w : STUMPS) {
            block(w + "_stump", () -> new StumpBlock(props(MapColor.WOOD, 1.2f, SoundType.WOOD).noOcclusion().randomTicks()), 5, 5);
            block("hollow_" + w + "_log", () -> new HollowLogBlock(props(MapColor.WOOD, 1.6f, SoundType.WOOD).noOcclusion()), 5, 5);
        }
        block("willow_branches", () -> new HangingBlock(plant(SoundType.CAVE_VINES), true), 60, 15);
    }

    // --- květiny, houby a podrost ---
    public static final String[] FLOWERS = {"bluebell", "lavender", "lupine", "snowdrop", "primrose", "heather", "yarrow", "forget_me_not"};
    public static final String[] MUSHROOMS = {"boletus", "chanterelle", "fly_agaric", "parasol", "honey_fungus"};
    public static final String[] CAVE_MUSHROOMS = {"glowcap", "bluecap", "shadecap"};
    public static final String[] BUSHES = {"raspberry", "blackberry", "blueberry", "hazelnut"};
    public static final String[] CROPS = {"strawberry", "flax", "cabbage", "pea", "pepper"};

    static {
        for (String f : FLOWERS) block(f, () -> new FlowerBlock(MobEffects.REGENERATION, 5, plant(SoundType.GRASS).offsetType(BlockBehaviour.OffsetType.XZ)), 60, 100);
        block("marsh_marigold", () -> new GroundPlant(plant(SoundType.GRASS).offsetType(BlockBehaviour.OffsetType.XZ), 11, false), 60, 100);
        block("crystal_flower", () -> new GroundPlant(plant(SoundType.AMETHYST_CLUSTER).lightLevel(s -> 7), 11, true), 0, 0);
        for (String m : MUSHROOMS) mushroom(m, 0);
        mushroom("glowcap", 11);
        mushroom("bluecap", 7);
        mushroom("shadecap", 3);
        for (String g : new String[]{"undergrowth", "wood_fern", "shrub", "cotton_grass"}) block(g, () -> new GroundPlant(grass(), 13, false), 60, 100);
        block("cave_grass", () -> new GroundPlant(grass(), 12, true), 0, 0);
        block("glow_roots", () -> new HangingBlock(plant(SoundType.CAVE_VINES).lightLevel(s -> 6), false), 0, 0);
        block("twigs", () -> new LitterBlock(plant(SoundType.WOOD), 2), 60, 60);
        block("pebbles", () -> new LitterBlock(plant(SoundType.STONE), 3), 0, 0);
        block("pebble_gravel", () -> new Block(props(MapColor.STONE, 0.7f, SoundType.GRAVEL)), 0, 0);
        for (String l : new String[]{"gray_lichen", "orange_lichen"}) block(l, () -> new GlowLichenBlock(plant(SoundType.GLOW_LICHEN).strength(0.2f)), 15, 60);
        for (String r : new String[]{"reeds", "cattail"}) tallBlock(r, () -> new WaterReedBlock(plant(SoundType.WET_GRASS)));
        block("pondweed", () -> new PondweedBlock(plant(SoundType.WET_GRASS)), 0, 0);
        for (String l : new String[]{"white_water_lily", "pink_water_lily", "duckweed"}) lily(l);
        block("thermal_stone", () -> new ThermalStoneBlock(props(MapColor.SAND, 1.5f, SoundType.TUFF).requiresCorrectToolForDrops().randomTicks()), 0, 0);

        for (int i = 0; i < BUSHES.length; i++) {
            String b = BUSHES[i];
            RegistryObject<Item>[] fruit = new RegistryObject[1];
            RegistryObject<FruitBushBlock> bush = BLOCKS.register(b + "_bush", () -> new FruitBushBlock(plant(SoundType.SWEET_BERRY_BUSH).randomTicks(), () -> fruit[0].get(), b.endsWith("berry") && !b.equals("blueberry")));
            BY_NAME.put(b + "_bush", bush);
            FLAMMABLE.put(bush, new int[]{60, 100});
            fruit[0] = item(b, p -> new ItemNameBlockItem(bush.get(), p.food(food(2, 0.3f).build())));
        }
        for (String c : CROPS) {
            RegistryObject<Item>[] seeds = new RegistryObject[1];
            RegistryObject<Block> crop = BLOCKS.register(c + "_crop", () -> new FieldCropBlock(plant(SoundType.CROP).randomTicks(), () -> seeds[0].get()));
            BY_NAME.put(c + "_crop", crop);
            block("wild_" + c, () -> new GroundPlant(plant(SoundType.CROP).offsetType(BlockBehaviour.OffsetType.XZ), 12, false), 60, 100);
            seeds[0] = item(c + "_seeds", p -> new ItemNameBlockItem(crop.get(), p));
            item(c, p -> new Item(switch (c) {
                case "flax" -> p;
                case "cabbage" -> p.food(food(4, 0.4f).build());
                default -> p.food(food(3, 0.4f).build());
            }));
        }
    }

    // --- rudy a krystaly ---
    static {
        for (String o : new String[]{"tin", "silver"}) block(o + "_ore", () -> new DropExperienceBlock(UniformInt.of(0, 0), props(MapColor.STONE, 3, SoundType.STONE).requiresCorrectToolForDrops()), 0, 0);
        for (String o : new String[]{"tin", "silver", "titanium", "ruby", "sapphire", "topaz"}) {
            boolean gem = List.of("ruby", "sapphire", "topaz").contains(o);
            block("deepslate_" + o + "_ore", () -> new DropExperienceBlock(gem ? UniformInt.of(3, 7) : UniformInt.of(0, 0), props(MapColor.DEEPSLATE, o.equals("titanium") ? 6 : 4.5f, SoundType.DEEPSLATE).requiresCorrectToolForDrops()), 0, 0);
        }
        block("amber_ore", () -> new DropExperienceBlock(UniformInt.of(1, 3), props(MapColor.DIRT, 0.8f, SoundType.GRAVEL)), 0, 0);
        for (String m : new String[]{"tin", "silver", "titanium"}) item("raw_" + m, Item::new);
        for (String m : new String[]{"tin", "silver", "titanium", "bronze"}) {
            item(m + "_ingot", Item::new);
            block(m + "_block", () -> new Block(props(MapColor.METAL, 4, SoundType.METAL).requiresCorrectToolForDrops()), 0, 0);
        }
        for (String g : new String[]{"ruby", "sapphire", "topaz"}) {
            item(g, Item::new);
            block(g + "_crystal", () -> new CrystalBlock(props(MapColor.QUARTZ, 1.5f, SoundType.AMETHYST).noOcclusion().lightLevel(s -> 9).isViewBlocking(Content::never).isSuffocating(Content::never).requiresCorrectToolForDrops()), 0, 0);
            block(g + "_cluster", () -> new AmethystClusterBlock(12, 3, props(MapColor.QUARTZ, 1.5f, SoundType.AMETHYST_CLUSTER).noOcclusion().forceSolidOn().lightLevel(s -> 8).pushReaction(PushReaction.DESTROY)), 0, 0);
            block(g + "_lantern", () -> new LanternBlock(props(MapColor.METAL, 3, SoundType.LANTERN).noOcclusion().lightLevel(s -> 15).pushReaction(PushReaction.DESTROY)), 0, 0);
        }
        item("amber", Item::new);
        block("amber_block", () -> new CrystalBlock(props(MapColor.COLOR_ORANGE, 1.5f, SoundType.AMETHYST).noOcclusion().lightLevel(s -> 5).isViewBlocking(Content::never).isSuffocating(Content::never).requiresCorrectToolForDrops()), 0, 0);
    }

    // --- nástroje a zbroj ---
    private static final Tier BRONZE = new ForgeTier(420, 5.5f, 1.8f, 16, BlockTags.NEEDS_IRON_TOOL, () -> Ingredient.of(thing("bronze_ingot")), blockTag("incorrect_for_bronze_tool"));
    private static final Tier TITANIUM = new ForgeTier(1900, 9, 3.5f, 14, BlockTags.NEEDS_DIAMOND_TOOL, () -> Ingredient.of(thing("titanium_ingot")), blockTag("incorrect_for_titanium_tool"));
    public static final RegistryObject<Item> SILVER_SWORD;
    public static final RegistryObject<Item> RUBY_PICKAXE, SAPPHIRE_AXE, TOPAZ_SHOVEL;

    static {
        tools("bronze", BRONZE);
        tools("titanium", TITANIUM);
        SILVER_SWORD = item("silver_sword", p -> new GemTools.Sword(BRONZE, p.attributes(SwordItem.createAttributes(BRONZE, 3, -2.4f))));
        RUBY_PICKAXE = item("ruby_pickaxe", p -> new GemTools.Pickaxe(TITANIUM, p.rarity(Rarity.RARE).attributes(PickaxeItem.createAttributes(TITANIUM, 1, -2.8f))));
        SAPPHIRE_AXE = item("sapphire_axe", p -> new GemTools.Axe(TITANIUM, p.rarity(Rarity.RARE).attributes(AxeItem.createAttributes(TITANIUM, 5, -3))));
        TOPAZ_SHOVEL = item("topaz_shovel", p -> new GemTools.Shovel(TITANIUM, p.rarity(Rarity.RARE).attributes(ShovelItem.createAttributes(TITANIUM, 1.5f, -3))));
        armor("bronze", 17, 2, 5, 6, 2, 0);
        armor("titanium", 35, 3, 6, 8, 3, 2.5f);

        meat("venison", 3, 8);
        meat("boar_meat", 3, 8);
        meat("duck_meat", 2, 6);
        item("crayfish_meat", p -> new Item(p.food(food(1, 0.1f).build())));
        item("cooked_crayfish", p -> new Item(p.food(food(5, 0.7f).build())));
        for (String[] s : new String[][]{{"mushroom_soup", "8"}, {"cabbage_soup", "9"}, {"forest_salad", "7"}, {"hunter_stew", "12"}})
            item(s[0], p -> new Item(p.stacksTo(16).food(food(Integer.parseInt(s[1]), 0.75f).usingConvertsTo(Items.BOWL).build())));
        item("mushroom_skewer", p -> new Item(p.food(food(6, 0.6f).build())));
        item("berry_pie", p -> new Item(p.food(food(8, 0.4f).build())));
        item("fur", Item::new);
        item("antler", Item::new);
    }

    private Content() {}

    static void register(IEventBus bus) {
        ARMOR.register(bus);
        BLOCKS.register(bus);
        ITEMS.register(bus);
        BLOCK_ENTITIES.register(bus);
    }

    // --- pomůcky ---

    public static Block get(String name) {
        return BY_NAME.get(name).get();
    }

    public static Item thing(String name) {
        return ForgeRegistries.ITEMS.getValue(Survival.id(name));
    }

    private static boolean never(Object a, Object b, Object c) {
        return false;
    }

    public static TagKey<Block> blockTag(String name) {
        return TagKey.create(Registries.BLOCK, Survival.id(name));
    }

    public static TagKey<Item> itemTag(String name) {
        return TagKey.create(Registries.ITEM, Survival.id(name));
    }

    private static Properties props(MapColor color, float hard, SoundType sound) {
        return Properties.of().mapColor(color).strength(hard, hard * (hard > 2.9 ? 1.5f : 1)).sound(sound);
    }

    private static Properties plant(SoundType sound) {
        return Properties.of().mapColor(MapColor.PLANT).noCollission().instabreak().sound(sound).pushReaction(PushReaction.DESTROY);
    }

    private static Properties grass() {
        return plant(SoundType.GRASS).replaceable().offsetType(BlockBehaviour.OffsetType.XYZ);
    }

    private static FoodProperties.Builder food(int hunger, float saturation) {
        return new FoodProperties.Builder().nutrition(hunger).saturationModifier(saturation);
    }

    public static RegistryObject<Item> item(String name, Function<Item.Properties, Item> make) {
        RegistryObject<Item> item = ITEMS.register(name, () -> make.apply(new Item.Properties()));
        SHOWN.add(item);
        return item;
    }

    private static <B extends Block> RegistryObject<B> block(String name, Supplier<B> make, int burn, int spread) {
        RegistryObject<B> block = BLOCKS.register(name, make);
        BY_NAME.put(name, block);
        item(name, p -> new BlockItem(block.get(), p));
        if (spread > 0) FLAMMABLE.put(block, new int[]{burn, spread});
        return block;
    }

    private static void tallBlock(String name, Supplier<Block> make) {
        RegistryObject<Block> block = BLOCKS.register(name, make);
        BY_NAME.put(name, block);
        item(name, p -> new DoubleHighBlockItem(block.get(), p));
    }

    private static void lily(String name) {
        RegistryObject<Block> block = BLOCKS.register(name, () -> new WaterlilyBlock(Properties.of().mapColor(MapColor.PLANT).instabreak().sound(SoundType.LILY_PAD).noOcclusion().noCollission().pushReaction(PushReaction.DESTROY)));
        BY_NAME.put(name, block);
        item(name, p -> new PlaceOnWaterBlockItem(block.get(), p));
    }

    private static void mushroom(String name, int light) {
        RegistryObject<Block> block = BLOCKS.register(name, () -> new ForestMushroomBlock(plant(light > 0 ? SoundType.FUNGUS : SoundType.GRASS).offsetType(BlockBehaviour.OffsetType.XZ).randomTicks().lightLevel(s -> light)));
        BY_NAME.put(name, block);
        FoodProperties.Builder f = switch (name) {
            case "fly_agaric" -> food(1, 0.1f).effect(effect(MobEffects.POISON, 8, 0), 1).effect(effect(MobEffects.CONFUSION, 14, 0), 1).effect(effect(MobEffects.MOVEMENT_SPEED, 20, 1), 1).alwaysEdible();
            case "glowcap" -> food(1, 0.1f).effect(effect(MobEffects.NIGHT_VISION, 40, 0), 1).alwaysEdible();
            case "bluecap" -> food(1, 0.1f).effect(effect(MobEffects.DIG_SPEED, 20, 0), 1).alwaysEdible();
            case "shadecap" -> food(1, 0.1f).effect(effect(MobEffects.INVISIBILITY, 10, 0), 1).alwaysEdible();
            default -> food(2, 0.3f);
        };
        item(name, p -> new BlockItem(block.get(), p.food(f.build())));
    }

    private static MobEffectInstance effect(Holder<MobEffect> effect, int seconds, int level) {
        return new MobEffectInstance(effect, seconds * 20, level);
    }

    private static void meat(String name, int raw, int cooked) {
        item(name, p -> new Item(p.food(food(raw, 0.3f).build())));
        item("cooked_" + name, p -> new Item(p.food(food(cooked, 0.8f).build())));
    }

    private static void wood(String w) {
        BlockSetType set = BlockSetType.register(new BlockSetType(Survival.ID + ":" + w));
        WoodType type = WoodType.register(new WoodType(Survival.ID + ":" + w, set));
        MapColor color = MapColor.WOOD;
        Supplier<Properties> planks = () -> props(color, 2, SoundType.WOOD).ignitedByLava();
        for (String kind : new String[]{"_log", "_wood"}) {
            RegistryObject<LogBlock> bare = BLOCKS.register("stripped_" + w + kind, () -> new LogBlock(planks.get(), null));
            BY_NAME.put("stripped_" + w + kind, bare);
            block(w + kind, () -> new LogBlock(planks.get(), bare), 5, 5);
            item("stripped_" + w + kind, p -> new BlockItem(bare.get(), p));
            FLAMMABLE.put(bare, new int[]{5, 5});
        }
        RegistryObject<Block> base = block(w + "_planks", () -> new Block(planks.get()), 5, 20);
        block(w + "_stairs", () -> new StairBlock(base.get().defaultBlockState(), planks.get()), 5, 20);
        block(w + "_slab", () -> new SlabBlock(planks.get()), 5, 20);
        block(w + "_fence", () -> new FenceBlock(planks.get()), 5, 20);
        block(w + "_fence_gate", () -> new FenceGateBlock(type, planks.get()), 5, 20);
        RegistryObject<Block> door = BLOCKS.register(w + "_door", () -> new DoorBlock(set, props(color, 3, SoundType.WOOD).noOcclusion().pushReaction(PushReaction.DESTROY)));
        BY_NAME.put(w + "_door", door);
        item(w + "_door", p -> new DoubleHighBlockItem(door.get(), p));
        block(w + "_trapdoor", () -> new TrapDoorBlock(set, props(color, 3, SoundType.WOOD).noOcclusion().isValidSpawn((a, b, c, d) -> false)), 0, 0);
        block(w + "_pressure_plate", () -> new PressurePlateBlock(set, props(color, 0.5f, SoundType.WOOD).noCollission().pushReaction(PushReaction.DESTROY)), 0, 0);
        block(w + "_button", () -> new ButtonBlock(set, 30, props(color, 0.5f, SoundType.WOOD).noCollission().pushReaction(PushReaction.DESTROY)), 0, 0);
        block(w + "_leaves", () -> new LeavesBlock(Properties.of().mapColor(MapColor.PLANT).strength(0.2f).randomTicks().sound(SoundType.GRASS).noOcclusion()
                .isValidSpawn((s, l, p, e) -> e == net.minecraft.world.entity.EntityType.OCELOT || e == net.minecraft.world.entity.EntityType.PARROT)
                .isSuffocating(Content::never).isViewBlocking(Content::never).isRedstoneConductor(Content::never).ignitedByLava().pushReaction(PushReaction.DESTROY)), 30, 60);
        TreeGrower grower = new TreeGrower(Survival.ID + ":" + w, Optional.empty(), Optional.of(ResourceKey.create(Registries.CONFIGURED_FEATURE, Survival.id(w + "_tree"))), Optional.empty());
        block(w + "_sapling", () -> new SaplingBlock(grower, plant(SoundType.GRASS).randomTicks()), 0, 0);
    }

    private static void tools(String m, Tier tier) {
        item(m + "_sword", p -> new SwordItem(tier, p.attributes(SwordItem.createAttributes(tier, 3, -2.4f))));
        item(m + "_pickaxe", p -> new PickaxeItem(tier, p.attributes(PickaxeItem.createAttributes(tier, 1, -2.8f))));
        item(m + "_axe", p -> new AxeItem(tier, p.attributes(AxeItem.createAttributes(tier, 6, -3.1f))));
        item(m + "_shovel", p -> new ShovelItem(tier, p.attributes(ShovelItem.createAttributes(tier, 1.5f, -3))));
        item(m + "_hoe", p -> new HoeItem(tier, p.attributes(HoeItem.createAttributes(tier, -2, -1))));
    }

    private static void armor(String m, int durability, int boots, int legs, int chest, int helmet, float toughness) {
        RegistryObject<ArmorMaterial> material = ARMOR.register(m, () -> new ArmorMaterial(new EnumMap<>(Map.of(ArmorItem.Type.BOOTS, boots, ArmorItem.Type.LEGGINGS, legs, ArmorItem.Type.CHESTPLATE, chest, ArmorItem.Type.HELMET, helmet, ArmorItem.Type.BODY, chest)),
                12, SoundEvents.ARMOR_EQUIP_IRON, () -> Ingredient.of(thing(m + "_ingot")), List.of(new ArmorMaterial.Layer(Survival.id(m))), toughness, 0));
        for (ArmorItem.Type t : List.of(ArmorItem.Type.HELMET, ArmorItem.Type.CHESTPLATE, ArmorItem.Type.LEGGINGS, ArmorItem.Type.BOOTS))
            item(m + "_" + t.getName(), p -> new ArmorItem(material.getHolder().orElseThrow(), t, p.durability(t.getDurability(durability))));
    }

    /** Sníží zásobu v ruce, v kreativu ne. */
    public static void use(ItemStack stack, net.minecraft.world.entity.player.Player player) {
        stack.consume(1, player);
    }
}
