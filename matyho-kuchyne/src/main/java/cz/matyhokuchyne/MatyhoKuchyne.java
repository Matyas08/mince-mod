package cz.matyhokuchyne;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

import java.util.List;

/** Vstupní bod modu: zaregistruje předměty a dvě záložky v kreativním inventáři. */
@Mod(MatyhoKuchyne.MODID)
public final class MatyhoKuchyne {
    public static final String MODID = "matyhokuchyne";

    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MODID);
    public static final RegistryObject<CreativeModeTab> SUROVINY = tab("suroviny", CreativeModeTabs.SPAWN_EGGS, ModItems.RAJCE, ModItems.SUROVINY);
    public static final RegistryObject<CreativeModeTab> JIDLA = tab("jidla", SUROVINY.getKey(), ModItems.HAMBURGER, ModItems.JIDLA);

    public MatyhoKuchyne(FMLJavaModLoadingContext context) {
        var modBus = context.getModEventBus();
        ModItems.ITEMS.register(modBus);
        TABS.register(modBus);
    }

    private static RegistryObject<CreativeModeTab> tab(String name, ResourceKey<CreativeModeTab> before, RegistryObject<Item> icon, List<RegistryObject<Item>> items) {
        return TABS.register(name, () -> CreativeModeTab.builder()
                .title(Component.translatable("itemGroup." + MODID + "." + name))
                .withTabsBefore(before)
                .icon(() -> icon.get().getDefaultInstance())
                .displayItems((parameters, output) -> items.forEach(i -> output.accept(i.get())))
                .build());
    }
}
