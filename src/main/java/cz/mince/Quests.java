package cz.mince;

import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CocoaBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.tags.BlockTags;
import net.minecraftforge.common.Tags;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.entity.living.BabyEntitySpawnEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.ItemFishedEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.TradeWithVillagerEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Denní úkoly: dva lehké za mince a jeden střední, za který na hráče čeká na spawnu mapa k pokladu.
 * Každý hráč má každý den jinou trojici; nevyzvednuté mapy nepropadají.
 */
public final class Quests {
    public static final int MEDIUM = 2;
    private static final int EASY_REWARD = 2 * Wallet.SILVER;

    public enum Task {
        KILL(8, 25, () -> Items.IRON_SWORD), ORE(12, 40, () -> Items.IRON_PICKAXE), CROPS(24, 80, () -> Items.WHEAT),
        FISH(3, 8, () -> Items.FISHING_ROD), BREED(2, 6, () -> Items.GOLDEN_CARROT), TRADE(3, 10, () -> MinceMod.SILVER_COIN.get()),
        LOGS(24, 80, () -> Items.IRON_AXE);

        final int easy, medium;
        final java.util.function.Supplier<Item> icon;

        Task(int easy, int medium, java.util.function.Supplier<Item> icon) {
            this.easy = easy;
            this.medium = medium;
            this.icon = icon;
        }
    }

    private Quests() {}

    /** Dnešní trojice; poslední je střední. Vychází z data a hráče, takže se nemusí ukládat. */
    public static List<Task> today(Player player) {
        RandomSource random = RandomSource.create(LocalDate.now().toEpochDay() * 31L + player.getUUID().hashCode());
        List<Task> pool = new ArrayList<>(List.of(Task.values()));
        List<Task> out = new ArrayList<>();
        random.nextInt(); // první hodnota je u blízkých semínek podobná
        while (out.size() < 3) out.add(pool.remove(random.nextInt(pool.size())));
        return out;
    }

    public static int goal(Task task, int index) {
        return index == MEDIUM ? task.medium : task.easy;
    }

    public static void progress(Player who, Task task, int amount) {
        if (!(who instanceof ServerPlayer player)) return;
        int index = today(player).indexOf(task);
        if (index < 0 || amount <= 0) return;
        String key = "ukol" + index;
        int goal = goal(task, index), before = PlayerStore.get(player, key);
        if (before >= goal) return;
        int now = Math.min(goal, before + amount);
        PlayerStore.add(player, key, now - before);
        if (now < goal) {
            player.displayClientMessage(line(player, index).withStyle(ChatFormatting.YELLOW), true);
            return;
        }
        player.playNotifySound(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.MASTER, 0.7f, 1);
        if (index == MEDIUM) {
            CompoundTag data = PlayerStore.forever(player);
            data.putInt("maps", data.getInt("maps") + 1);
            player.connection.send(new ClientboundSetSubtitleTextPacket(Component.translatable("mince.quest.map_waiting_short").withStyle(ChatFormatting.YELLOW)));
            player.connection.send(new ClientboundSetTitleTextPacket(Component.translatable("mince.quest.done").withStyle(ChatFormatting.GOLD)));
            player.sendSystemMessage(Component.translatable("mince.quest.map_waiting").withStyle(ChatFormatting.GOLD));
        } else {
            Wallet.give(player, EASY_REWARD);
            player.sendSystemMessage(Component.translatable("mince.quest.done_easy", EASY_REWARD / Wallet.SILVER).withStyle(ChatFormatting.GREEN));
        }
    }

    /** Kolik už má hráč z dnešního úkolu hotovo; -1, když ho dnes nemá. */
    public static int done(Player player, Task task) {
        int index = today(player).indexOf(task);
        return index < 0 ? -1 : PlayerStore.get(player, "ukol" + index);
    }

    private static MutableComponent line(Player player, int index) {
        Task task = today(player).get(index);
        int goal = goal(task, index), now = PlayerStore.get(player, "ukol" + index);
        return Component.translatable("mince.quest." + task.name().toLowerCase(java.util.Locale.ROOT), goal)
                .append(" (" + now + "/" + goal + ")").withStyle(now >= goal ? ChatFormatting.GREEN : ChatFormatting.WHITE);
    }

    public static int waitingMaps(ServerPlayer player) {
        return PlayerStore.forever(player).getInt("maps");
    }

    /** Okno s úkoly: nástěnka, příkaz /daily i kapitán v domku. */
    public static void open(ServerPlayer player) {
        Gui.open(player, Component.translatable("mince.quest.title"), 3, gui -> {
            List<Task> tasks = today(player);
            for (int i = 0; i < 3; i++) {
                boolean done = PlayerStore.get(player, "ukol" + i) >= goal(tasks.get(i), i);
                ItemStack icon = new ItemStack(done ? Items.LIME_DYE : tasks.get(i).icon.get());
                gui.button(10 + 2 * i + (i == MEDIUM ? 1 : 0), Gui.icon(icon, line(player, i),
                        Component.translatable(i == MEDIUM ? "mince.quest.reward_map" : "mince.quest.reward_coins", EASY_REWARD / Wallet.SILVER),
                        Component.translatable("mince.quest.reset")), null);
            }
            int maps = waitingMaps(player);
            if (maps > 0) gui.button(16 + 1, Gui.icon(new ItemStack(Items.FILLED_MAP), Component.translatable("mince.quest.maps", maps).withStyle(ChatFormatting.GOLD)), null);
        });
    }

    /** Kapitán v domku s poklady. */
    public static void claim(ServerPlayer player) {
        CompoundTag data = PlayerStore.forever(player);
        int maps = data.getInt("maps");
        if (maps <= 0) {
            player.displayClientMessage(Component.translatable("mince.quest.no_map").withStyle(ChatFormatting.YELLOW), true);
            open(player);
            return;
        }
        ItemStack map = Treasures.create(player.serverLevel(), player.getRandom());
        if (map == null) {
            player.sendSystemMessage(Component.translatable("mince.treasure.nowhere").withStyle(ChatFormatting.RED));
            return;
        }
        data.putInt("maps", maps - 1);
        StarterKit.hand(player, map);
        player.playNotifySound(SoundEvents.UI_CARTOGRAPHY_TABLE_TAKE_RESULT, SoundSource.MASTER, 1, 1);
        player.sendSystemMessage(Component.translatable("mince.treasure.given").withStyle(ChatFormatting.GOLD));
    }

    // --- co se počítá ---

    @SubscribeEvent
    public static void onKill(LivingDeathEvent event) {
        // Počítá se i dobití ohněm, pádem nebo ochočeným psem, pokud předtím bojoval hráč
        if (event.getEntity() instanceof Enemy && (event.getSource().getEntity() instanceof Player || event.getEntity().getKillCredit() instanceof Player)) {
            progress(event.getSource().getEntity() instanceof Player p ? p : (Player) event.getEntity().getKillCredit(), Task.KILL, 1);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onBreak(BlockEvent.BreakEvent event) {
        if (event.isCanceled()) return;
        BlockState state = event.getState();
        Player player = event.getPlayer();
        if (state.is(Tags.Blocks.ORES)) {
            if (player.isCreative() || player.hasCorrectToolForDrops(state)) progress(player, Task.ORE, 1);
        } else if (state.getBlock() instanceof CropBlock crop && crop.isMaxAge(state) || state.is(Blocks.MELON)
                || state.is(Blocks.NETHER_WART) && state.getValue(NetherWartBlock.AGE) == NetherWartBlock.MAX_AGE
                || state.is(Blocks.COCOA) && state.getValue(CocoaBlock.AGE) == CocoaBlock.MAX_AGE) {
            progress(player, Task.CROPS, 1);
        } else if (state.is(BlockTags.LOGS)) {
            progress(player, Task.LOGS, 1);
        }
    }

    @SubscribeEvent
    public static void onFish(ItemFishedEvent event) {
        progress(event.getEntity(), Task.FISH, 1);
    }

    @SubscribeEvent
    public static void onBreed(BabyEntitySpawnEvent event) {
        if (event.getCausedByPlayer() != null) progress(event.getCausedByPlayer(), Task.BREED, 1);
    }

    @SubscribeEvent
    public static void onTrade(TradeWithVillagerEvent event) {
        progress(event.getEntity(), Task.TRADE, 1);
    }

    @SubscribeEvent
    public static void onCommands(RegisterCommandsEvent event) {
        for (String name : List.of("daily", "ukoly")) {
            event.getDispatcher().register(Commands.literal(name).executes(c -> {
                open(c.getSource().getPlayerOrException());
                return 1;
            }));
        }
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && waitingMaps(player) > 0) {
            player.sendSystemMessage(Component.translatable("mince.quest.map_waiting").withStyle(ChatFormatting.GOLD));
        }
    }
}
