package cz.matyhokuchyne.kontrola;

import cz.matyhokuchyne.MatyhoKuchyne;
import cz.matyhokuchyne.ModItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;

import java.util.function.Consumer;

/** Projde hru jako hráč a vyfotí ji: obě záložky, výrobu hamburgeru a skutečné snědení pizzy. */
final class KontrolaKlient {
    private static int step, wait;

    private KontrolaKlient() {}

    static void start() {
        MinecraftForge.EVENT_BUS.addListener((TickEvent.ClientTickEvent.Post e) -> {
            if (wait-- > 0) return;
            try {
                tick(Minecraft.getInstance());
            } catch (Exception ex) {
                ex.printStackTrace();
                System.out.println("KONTROLA klient spadl");
                Runtime.getRuntime().halt(1);
            }
        });
    }

    private static void tick(Minecraft mc) throws Exception {
        if (mc.player == null) {
            if (step > 0 || !(mc.screen instanceof TitleScreen) || mc.getOverlay() != null) return;
            step = 1;
            mc.createWorldOpenFlows().createFreshLevel("kontrola" + System.currentTimeMillis(), new net.minecraft.world.level.LevelSettings("kontrola", GameType.CREATIVE, false,
                    net.minecraft.world.Difficulty.NORMAL, true, new net.minecraft.world.level.GameRules(), net.minecraft.world.level.WorldDataConfiguration.DEFAULT),
                    new net.minecraft.world.level.levelgen.WorldOptions(1, false, false),
                    r -> r.registryOrThrow(net.minecraft.core.registries.Registries.WORLD_PRESET).getHolderOrThrow(net.minecraft.world.level.levelgen.presets.WorldPresets.FLAT).value().createWorldDimensions(), mc.screen);
            return;
        }
        if (step < 3) {
            step = 3;
            wait = 60;
            return;
        }
        switch (step++) {
            case 3 -> tab(mc, MatyhoKuchyne.SUROVINY.get());
            case 4 -> shot(mc, "suroviny");
            case 5 -> tab(mc, MatyhoKuchyne.JIDLA.get());
            case 6 -> shot(mc, "jidla");
            case 7 -> {
                mc.setScreen(null);
                server(mc, p -> {
                    p.openMenu(new SimpleMenuProvider((id, inv, who) -> new CraftingMenu(id, inv, ContainerLevelAccess.create(p.level(), p.blockPosition())) {
                        @Override
                        public boolean stillValid(net.minecraft.world.entity.player.Player player) {
                            return true;
                        }
                    }, Component.translatable("container.crafting")));
                    var m = p.containerMenu;
                    m.getSlot(2).set(new ItemStack(Items.BREAD));
                    m.getSlot(4).set(new ItemStack(ModItems.SALAT.get()));
                    m.getSlot(5).set(new ItemStack(Items.BEEF));
                    m.getSlot(6).set(new ItemStack(ModItems.RAJCE.get()));
                    m.getSlot(8).set(new ItemStack(Items.BREAD));
                    for (int i = 0; i < ModItems.JIDLA.size(); i++) p.getInventory().setItem(9 + i, new ItemStack(ModItems.JIDLA.get(i).get(), i + 1));
                });
            }
            case 8 -> shot(mc, "vyroba");
            case 9 -> {
                mc.player.closeContainer();
                server(mc, p -> {
                    p.getInventory().clearContent();
                    p.setGameMode(GameType.SURVIVAL);
                    p.getFoodData().setFoodLevel(6);
                    p.getFoodData().setSaturation(0);
                    p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.PIZZA.get(), 3));
                });
            }
            case 10 -> {
                mc.options.keyUse.setDown(true);
                wait = 18;
            }
            case 11 -> {
                shot(mc, "jedeni");
                wait = 25;
            }
            case 12 -> {
                mc.options.keyUse.setDown(false);
                server(mc, p -> System.out.println("KONTROLA klient: po pizze hlad " + p.getFoodData().getFoodLevel() + ", zbylo pizz " + p.getMainHandItem().getCount()));
            }
            default -> {
                System.out.println("KONTROLA klient hotov");
                System.out.flush();
                Runtime.getRuntime().halt(0);
            }
        }
        if (wait <= 0) wait = 15;
    }

    private static void tab(Minecraft mc, CreativeModeTab tab) throws Exception {
        var screen = new CreativeModeInventoryScreen(mc.player, mc.player.connection.enabledFeatures(), false);
        mc.setScreen(screen);
        var pages = CreativeModeInventoryScreen.class.getDeclaredField("pages");
        pages.setAccessible(true);
        for (Object p : (java.util.List<?>) pages.get(screen)) {
            var page = (net.minecraftforge.client.gui.CreativeTabsScreenPage) p;
            if (page.getVisibleTabs().contains(tab)) screen.setCurrentPage(page);
        }
        var select = CreativeModeInventoryScreen.class.getDeclaredMethod("selectTab", CreativeModeTab.class);
        select.setAccessible(true);
        select.invoke(screen, tab);
    }

    private static void server(Minecraft mc, Consumer<ServerPlayer> action) {
        var server = mc.getSingleplayerServer();
        server.execute(() -> action.accept(server.getPlayerList().getPlayers().getFirst()));
    }

    private static void shot(Minecraft mc, String name) {
        Screenshot.grab(mc.gameDirectory, name + ".png", mc.getMainRenderTarget(), c -> System.out.println("KONTROLA foto " + name));
    }
}
