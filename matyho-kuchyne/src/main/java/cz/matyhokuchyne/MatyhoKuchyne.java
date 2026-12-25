package cz.matyhokuchyne;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.List;

/** Vstupní bod modu: zaregistruje předměty a dvě záložky v kreativním inventáři. */
@Mod(MatyhoKuchyne.MODID)
public final class MatyhoKuchyne {
    public static final String MODID = "matyhokuchyne";

    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MODID);
    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> SUROVINY = tab("suroviny", CreativeModeTabs.SPAWN_EGGS, ModItems.RAJCE, ModItems.SUROVINY);
    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> JIDLA = tab("jidla", SUROVINY.getKey(), ModItems.HAMBURGER, ModItems.JIDLA);

    public MatyhoKuchyne(IEventBus modBus) {
        ModItems.ITEMS.register(modBus);
        TABS.register(modBus);
    }

    private static DeferredHolder<CreativeModeTab, CreativeModeTab> tab(String name, ResourceKey<CreativeModeTab> before, DeferredItem<Item> icon, List<DeferredItem<Item>> items) {
        return TABS.register(name, () -> CreativeModeTab.builder()
                .title(Component.translatable("itemGroup." + MODID + "." + name))
                .withTabsBefore(before)
                .icon(() -> icon.get().getDefaultInstance())
                .displayItems((parameters, output) -> items.forEach(output::accept))
                .build());
    }
}
