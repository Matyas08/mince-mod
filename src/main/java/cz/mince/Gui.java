package cz.mince;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;

/** Jednoduché nabídky z obyčejného okna truhly: předměty jsou tlačítka a nedají se vzít. */
public final class Gui {
    private final SimpleContainer items;
    private final Map<Integer, Consumer<ServerPlayer>> actions = new HashMap<>();

    private Gui(int rows) {
        items = new SimpleContainer(rows * 9);
    }

    public static void open(ServerPlayer player, Component title, int rows, Consumer<Gui> fill) {
        Gui gui = new Gui(rows);
        fill.accept(gui);
        player.openMenu(new SimpleMenuProvider((id, inventory, p) -> new Menu(id, inventory, gui, rows), title));
    }

    void button(int slot, ItemStack icon, Consumer<ServerPlayer> action) {
        items.setItem(slot, icon);
        if (action != null) actions.put(slot, action);
    }

    static ItemStack icon(ItemStack stack, Component name, Component... lore) {
        stack.set(DataComponents.CUSTOM_NAME, name.copy().withStyle(s -> s.withItalic(false)));
        if (lore.length > 0) {
            stack.set(DataComponents.LORE, new ItemLore(Arrays.stream(lore)
                    .map(l -> (Component) l.copy().withStyle(s -> s.withItalic(false).applyFormat(ChatFormatting.GRAY))).toList()));
        }
        return stack;
    }

    /** Nabídku nejde otevřít uprostřed zpracování kliknutí, proto až v dalším ticku. */
    static void later(ServerPlayer player, Runnable action) {
        player.server.tell(new TickTask(player.server.getTickCount() + 1, () -> {
            if (!player.hasDisconnected()) action.run();
        }));
    }

    static MenuType<ChestMenu> type(int rows) {
        return switch (rows) {
            case 1 -> MenuType.GENERIC_9x1;
            case 2 -> MenuType.GENERIC_9x2;
            case 3 -> MenuType.GENERIC_9x3;
            case 4 -> MenuType.GENERIC_9x4;
            case 5 -> MenuType.GENERIC_9x5;
            default -> MenuType.GENERIC_9x6;
        };
    }

    public static final class Menu extends ChestMenu {
        private final Gui gui;

        private Menu(int id, Inventory inventory, Gui gui, int rows) {
            super(type(rows), id, inventory, (Container) gui.items, rows);
            this.gui = gui;
        }

        @Override
        public void clicked(int slot, int button, ClickType type, Player player) {
            // Nic se nepřesouvá; klient si případný odhad opraví podle serveru
            sendAllDataToRemote();
            Consumer<ServerPlayer> action = gui.actions.get(slot);
            if (action != null && type == ClickType.PICKUP && player instanceof ServerPlayer p) {
                p.playNotifySound(SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.MASTER, 0.4f, 1);
                action.accept(p);
            }
        }

        @Override
        public ItemStack quickMoveStack(Player player, int slot) {
            return ItemStack.EMPTY;
        }
    }
}
