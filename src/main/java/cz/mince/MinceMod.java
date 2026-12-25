package cz.mince;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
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

    public static final RegistryObject<Block> VOID_IRON = machine("iron", () -> net.minecraft.world.item.Items.IRON_INGOT);
    public static final RegistryObject<Block> VOID_GOLD = machine("gold", () -> net.minecraft.world.item.Items.GOLD_INGOT);
    public static final RegistryObject<Block> VOID_DIAMOND = machine("diamond", () -> net.minecraft.world.item.Items.DIAMOND);

    private static RegistryObject<Block> machine(String tier, java.util.function.Supplier<Item> input) {
        String name = "void_machine_" + tier;
        RegistryObject<Block> block = BLOCKS.register(name, () -> new VoidMachineBlock(
                BlockBehaviour.Properties.of().strength(-1.0f, 3600000.0f).noLootTable().noOcclusion().sound(SoundType.NETHERITE_BLOCK).lightLevel(s -> s.getValue(VoidMachineBlock.ACTIVE) ? 14 : 7), tier, input));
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
            }).build());

    public MinceMod(FMLJavaModLoadingContext context) {
        BLOCKS.register(context.getModEventBus());
        ITEMS.register(context.getModEventBus());
        TABS.register(context.getModEventBus());
        cz.mince.furniture.Furniture.register(context.getModEventBus());
        MinecraftForge.EVENT_BUS.register(TradeEvents.class);
        MinecraftForge.EVENT_BUS.register(WheelSpins.class);
        MinecraftForge.EVENT_BUS.register(SpawnProtection.class);
        context.registerConfig(ModConfig.Type.COMMON, Config.SPEC);
    }
}
