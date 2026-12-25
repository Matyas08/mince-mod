package cz.mince;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Vstup do chrámu voidu se platí. Kdo nemá zaplaceno nebo mu vypršel čas, ocitne se před dveřmi. */
public final class Temple {
    private static final String PAID = "chram";
    private static final Map<UUID, ServerBossEvent> BARS = new HashMap<>();

    private Temple() {}

    @SubscribeEvent
    public static void onTick(TickEvent.ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % 5 != 0) return;
        ServerLevel level = event.getServer().overworld();
        SpawnData data = SpawnData.get(level);
        boolean open = data.center == null || data.radius != SpawnBuilder.RADIUS || Config.TEMPLE_PRICE.get() <= 0;
        for (ServerPlayer player : event.getServer().getPlayerList().getPlayers()) {
            if (open || player.level() != level || !player.isAlive() || player.isCreative() || player.isSpectator() || !inside(data.center, player)) {
                hide(player.getUUID());
                continue;
            }
            long left = PlayerStore.forever(player).getLong(PAID) - System.currentTimeMillis();
            if (left > 0) show(player, left);
            else leave(level, data.center, player);
        }
    }

    private static boolean inside(BlockPos center, ServerPlayer player) {
        double x = player.getX() - center.getX() - 0.5, y = player.getY() - center.getY(), z = player.getZ() - center.getZ() - 0.5 - SpawnBuilder.TEMPLE_Z;
        return x * x + z * z < 8.2 * 8.2 && y > -8 && y < 17;
    }

    private static void show(ServerPlayer player, long left) {
        ServerBossEvent bar = BARS.computeIfAbsent(player.getUUID(), k -> new ServerBossEvent(Component.empty(), BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.PROGRESS));
        // Po oživení nebo novém připojení je to jiný objekt hráče
        if (!bar.getPlayers().contains(player)) {
            bar.removeAllPlayers();
            bar.addPlayer(player);
        }
        long seconds = (left + 999) / 1000;
        bar.setName(Component.translatable("mince.temple.left", "%d:%02d".formatted(seconds / 60, seconds % 60)));
        bar.setProgress(Math.clamp(left / (Config.TEMPLE_MINUTES.get() * 60_000f), 0, 1));
    }

    private static void hide(UUID player) {
        ServerBossEvent bar = BARS.remove(player);
        if (bar != null) bar.removeAllPlayers();
    }

    private static void leave(ServerLevel level, BlockPos center, ServerPlayer player) {
        boolean expired = BARS.containsKey(player.getUUID());
        hide(player.getUUID());
        player.closeContainer();
        player.teleportTo(level, center.getX() + 0.5, center.getY() + 1, center.getZ() + SpawnBuilder.TEMPLE_Z + 12.5, 180, 0);
        player.resetFallDistance();
        player.playNotifySound(SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.7f, 0.7f);
        if (expired) player.sendSystemMessage(Component.translatable("mince.temple.expired").withStyle(ChatFormatting.LIGHT_PURPLE));
        Gui.later(player, () -> ask(player));
    }

    private static void ask(ServerPlayer player) {
        Component price = Wizard.coins(Config.TEMPLE_PRICE.get());
        Gui.open(player, Component.translatable("mince.temple.title"), 1, gui -> {
            gui.button(3, Gui.icon(new ItemStack(MinceMod.SILVER_COIN.get()), Component.translatable("mince.temple.pay", price).withStyle(ChatFormatting.GREEN),
                    Component.translatable("mince.temple.lore", Config.TEMPLE_MINUTES.get())), Temple::pay);
            gui.button(5, Gui.icon(new ItemStack(Items.BARRIER), Component.translatable("mince.temple.no").withStyle(ChatFormatting.RED)), ServerPlayer::closeContainer);
        });
    }

    static void pay(ServerPlayer player) {
        player.closeContainer();
        if (PlayerStore.forever(player).getLong(PAID) > System.currentTimeMillis() || !Wizard.charge(player, Config.TEMPLE_PRICE.get())) return;
        PlayerStore.forever(player).putLong(PAID, System.currentTimeMillis() + Config.TEMPLE_MINUTES.get() * 60_000L);
        player.sendSystemMessage(Component.translatable("mince.temple.opened", Config.TEMPLE_MINUTES.get()).withStyle(ChatFormatting.LIGHT_PURPLE));
        player.playNotifySound(SoundEvents.RESPAWN_ANCHOR_CHARGE, SoundSource.BLOCKS, 1, 0.8f);
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        hide(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onStop(ServerStoppedEvent event) {
        BARS.clear();
    }
}
