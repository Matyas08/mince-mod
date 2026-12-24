package cz.mince;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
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
    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MODID);

    /** Drobné: 9 bronzových = 1 stříbrná. */
    public static final RegistryObject<Item> BRONZE_COIN = ITEMS.register("bronze_coin", () -> new Item(new Item.Properties()));
    /** Hlavní platidlo u vesničanů, odpovídá jednomu smaragdu. */
    public static final RegistryObject<Item> SILVER_COIN = ITEMS.register("silver_coin", () -> new Item(new Item.Properties()));
    /** Na úspory: 1 zlatá = 9 stříbrných. */
    public static final RegistryObject<Item> GOLD_COIN = ITEMS.register("gold_coin", () -> new Item(new Item.Properties()));

    public static final RegistryObject<CreativeModeTab> TAB = TABS.register("mince", () -> CreativeModeTab.builder()
            .withTabsBefore(CreativeModeTabs.SPAWN_EGGS)
            .title(Component.translatable("itemGroup.mince"))
            .icon(() -> GOLD_COIN.get().getDefaultInstance())
            .displayItems((parameters, output) -> {
                output.accept(BRONZE_COIN.get());
                output.accept(SILVER_COIN.get());
                output.accept(GOLD_COIN.get());
            }).build());

    public MinceMod(FMLJavaModLoadingContext context) {
        ITEMS.register(context.getModEventBus());
        TABS.register(context.getModEventBus());
        MinecraftForge.EVENT_BUS.register(TradeEvents.class);
        context.registerConfig(ModConfig.Type.COMMON, Config.SPEC);
    }
}
