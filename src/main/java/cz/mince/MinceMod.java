package cz.mince;

import com.google.common.collect.ImmutableSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

@Mod(MinceMod.MODID)
public final class MinceMod {
    public static final String MODID = "mince";

    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, MODID);
    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, MODID);
    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MODID);

    /** Drobné: 9 bronzových = 1 stříbrná. */
    public static final RegistryObject<Item> BRONZE_COIN = ITEMS.register("bronze_coin", () -> new Item(new Item.Properties()));
    /** Hlavní platidlo u vesničanů, odpovídá jednomu smaragdu. */
    public static final RegistryObject<Item> SILVER_COIN = ITEMS.register("silver_coin", () -> new Item(new Item.Properties()));
    /** Na úspory: 1 zlatá = 9 stříbrných. */
    public static final RegistryObject<Item> GOLD_COIN = ITEMS.register("gold_coin", () -> new Item(new Item.Properties()));

    /** Bez receptu a nerozbitné: umisťuje ho správce serveru. */
    public static final RegistryObject<Block> FORTUNE_WHEEL = BLOCKS.register("fortune_wheel", () -> new FortuneWheelBlock(
            BlockBehaviour.Properties.of().strength(-1.0f, 3600000.0f).noLootTable().sound(SoundType.WOOD).lightLevel(s -> 10)));
    public static final RegistryObject<Item> FORTUNE_WHEEL_ITEM = ITEMS.register("fortune_wheel",
            () -> new BlockItem(FORTUNE_WHEEL.get(), new Item.Properties()));

    public static final RegistryObject<Block> VOID_IRON = machine("iron", () -> net.minecraft.world.item.Items.IRON_INGOT, 2);
    public static final RegistryObject<Block> VOID_GOLD = machine("gold", () -> net.minecraft.world.item.Items.GOLD_INGOT, 4);
    public static final RegistryObject<Block> VOID_DIAMOND = machine("diamond", () -> net.minecraft.world.item.Items.DIAMOND_BLOCK, 1);

    /** Bez předmětu: do vchodu chrámu ji dává mod sám. */
    public static final RegistryObject<Block> VOID_GATE = BLOCKS.register("void_gate", () -> new VoidGateBlock(
            BlockBehaviour.Properties.of().strength(-1.0f, 3600000.0f).noLootTable().noOcclusion().sound(SoundType.GLASS).lightLevel(s -> 11)));

    public static final RegistryObject<Item> WIZARD_HAT = ITEMS.register("wizard_hat", HatItem::new);
    public static final RegistryObject<Item> CAPTAIN_HAT = ITEMS.register("captain_hat", HatItem::new);
    public static final RegistryObject<Item> POSTMAN_CAP = ITEMS.register("postman_cap", HatItem::new);
    public static final RegistryObject<Item> SEALED_MAP = ITEMS.register("sealed_map", SealedMapItem::new);
    public static final RegistryObject<Item> PET_FOOD = ITEMS.register("pet_food", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> PUPPY = ITEMS.register("puppy_adoption", () -> new cz.mince.pets.AdoptionItem(() -> net.minecraft.world.entity.EntityType.WOLF));
    public static final RegistryObject<Item> KITTEN = ITEMS.register("kitten_adoption", () -> new cz.mince.pets.AdoptionItem(() -> net.minecraft.world.entity.EntityType.CAT));

    private static final DeferredRegister<VillagerProfession> PROFESSIONS = DeferredRegister.create(ForgeRegistries.VILLAGER_PROFESSIONS, MODID);
    public static final RegistryObject<VillagerProfession> WIZARD = profession("wizard");
    public static final RegistryObject<VillagerProfession> POSTMASTER = profession("postmaster");
    public static final RegistryObject<VillagerProfession> CAPTAIN = profession("captain");
    public static final RegistryObject<VillagerProfession> GOLDSMITH = profession("goldsmith");
    public static final RegistryObject<VillagerProfession> PETKEEPER = profession("petkeeper");

    /** Povolání jen kvůli vzhledu; obyčejný vesničan ho nikdy nezíská. */
    private static RegistryObject<VillagerProfession> profession(String name) {
        return PROFESSIONS.register(name, () -> new VillagerProfession(name, p -> false, p -> false, ImmutableSet.of(), ImmutableSet.of(), null));
    }

    private static RegistryObject<Block> machine(String tier, java.util.function.Supplier<Item> input, int count) {
        String name = "void_machine_" + tier;
        RegistryObject<Block> block = BLOCKS.register(name, () -> new VoidMachineBlock(
                BlockBehaviour.Properties.of().strength(-1.0f, 3600000.0f).noLootTable().noOcclusion().sound(SoundType.NETHERITE_BLOCK).lightLevel(s -> s.getValue(VoidMachineBlock.ACTIVE) ? 14 : 7), tier, input, count));
        ITEMS.register(name, () -> new BlockItem(block.get(), new Item.Properties()));
        return block;
    }

    public static final RegistryObject<CreativeModeTab> TAB = TABS.register("mince", () -> CreativeModeTab.builder()
            .withTabsBefore(CreativeModeTabs.SPAWN_EGGS)
            .title(Component.translatable("itemGroup.mince"))
            .icon(() -> GOLD_COIN.get().getDefaultInstance())
            .displayItems((parameters, output) -> {
                output.accept(BRONZE_COIN.get());
                output.accept(SILVER_COIN.get());
                output.accept(GOLD_COIN.get());
                output.accept(FORTUNE_WHEEL_ITEM.get());
                output.accept(VOID_IRON.get());
                output.accept(VOID_GOLD.get());
                output.accept(VOID_DIAMOND.get());
                output.accept(SEALED_MAP.get());
                output.accept(PET_FOOD.get());
                output.accept(PUPPY.get());
                output.accept(KITTEN.get());
                output.accept(WIZARD_HAT.get());
                output.accept(CAPTAIN_HAT.get());
                output.accept(POSTMAN_CAP.get());
                output.accept(cz.mince.town.Guards.EGG.get());
                cz.mince.boss.Bosses.weapons().forEach(w -> output.accept(w.get()));
            }).build());

    public MinceMod(FMLJavaModLoadingContext context) {
        BLOCKS.register(context.getModEventBus());
        ITEMS.register(context.getModEventBus());
        TABS.register(context.getModEventBus());
        PROFESSIONS.register(context.getModEventBus());
        Voices.register(context.getModEventBus());
        cz.mince.boss.Bosses.register(context.getModEventBus());
        cz.mince.town.TownLife.register(context.getModEventBus());
        cz.mince.town.Guards.register(context.getModEventBus());
        cz.mince.furniture.Furniture.register(context.getModEventBus());
        MinecraftForge.EVENT_BUS.register(TradeEvents.class);
        MinecraftForge.EVENT_BUS.register(WheelSpins.class);
        MinecraftForge.EVENT_BUS.register(SpawnProtection.class);
        MinecraftForge.EVENT_BUS.register(Merchants.class);
        MinecraftForge.EVENT_BUS.register(Homes.class);
        MinecraftForge.EVENT_BUS.register(HomeProtection.class);
        MinecraftForge.EVENT_BUS.register(Voices.class);
        MinecraftForge.EVENT_BUS.register(cz.mince.town.TownLife.class);
        MinecraftForge.EVENT_BUS.register(cz.mince.town.Guards.class);
        MinecraftForge.EVENT_BUS.register(Wizard.class);
        MinecraftForge.EVENT_BUS.register(Temple.class);
        MinecraftForge.EVENT_BUS.register(Nugetka.class);
        MinecraftForge.EVENT_BUS.register(Expeditions.class);
        MinecraftForge.EVENT_BUS.register(cz.mince.boss.Bosses.class);
        MinecraftForge.EVENT_BUS.register(Quests.class);
        MinecraftForge.EVENT_BUS.register(PostOffice.class);
        MinecraftForge.EVENT_BUS.register(cz.mince.pets.PetEvents.class);
        MinecraftForge.EVENT_BUS.register(AutoSpawn.class);
        MinecraftForge.EVENT_BUS.register(cz.mince.picture.PictureNet.class);
        cz.mince.picture.PictureNet.register();
        context.registerConfig(ModConfig.Type.COMMON, Config.SPEC);
    }
}
