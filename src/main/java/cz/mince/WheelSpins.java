package cz.mince;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/** Průběh točení. Výhra je vylosovaná hned při zaplacení, zbytek je jen podívaná. */
public final class WheelSpins {
    public static final int DURATION = 60;
    private static final Map<UUID, Spin> SPINS = new HashMap<>();

    private WheelSpins() {}

    private static final class Spin {
        final ServerLevel level;
        final BlockPos pos;
        final Prize prize;
        int age;

        Spin(ServerLevel level, BlockPos pos, Prize prize) {
            this.level = level;
            this.pos = pos;
            this.prize = prize;
        }
    }

    static void start(ServerPlayer player, BlockPos pos, BlockState state) {
        if (state.getValue(FortuneWheelBlock.SPINNING) || SPINS.containsKey(player.getUUID())) {
            message(player, Component.translatable("mince.wheel.busy").withStyle(ChatFormatting.YELLOW));
            return;
        }
        int price = Config.WHEEL_PRICE.get();
        if (Config.WHEEL_FREE.get() && PlayerStore.get(player, "zdarma") == 0) {
            PlayerStore.add(player, "zdarma", 1);
            player.sendSystemMessage(Component.translatable("mince.wheel.free").withStyle(ChatFormatting.GREEN));
        } else if (!Wallet.pay(player, price)) {
            message(player, Component.translatable("mince.wheel.poor", price).withStyle(ChatFormatting.RED));
            return;
        }
        ServerLevel level = player.serverLevel();
        SPINS.put(player.getUUID(), new Spin(level, pos.immutable(), Prize.roll(player.getRandom())));
        level.setBlockAndUpdate(pos, state.setValue(FortuneWheelBlock.SPINNING, true));
        level.scheduleTick(pos, state.getBlock(), DURATION);
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ServerTickEvent.Post event) {
        if (SPINS.isEmpty()) return;
        MinecraftServer server = event.getServer();
        for (Iterator<Map.Entry<UUID, Spin>> it = SPINS.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<UUID, Spin> entry = it.next();
            Spin spin = entry.getValue();
            ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
            if (player == null) {
                it.remove();
                continue;
            }
            spin.age++;
            if (spin.age >= DURATION) {
                if (player.isAlive()) { // mrtvému hráči výhra počká na oživení
                    it.remove();
                    finish(player, spin);
                }
            } else if (spin.age % (2 + spin.age / 10) == 0) { // postupné zpomalování
                message(player, Component.literal("» ").append(Prize.values()[player.getRandom().nextInt(Prize.values().length)].label())
                        .append(" «").withStyle(ChatFormatting.GOLD));
                spin.level.playSound(null, spin.pos, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 0.4f, 1.6f - spin.age / 80f);
            }
        }
    }

    /** Kdo se odpojí během točení, o výhru nepřijde. */
    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        Spin spin = SPINS.remove(event.getEntity().getUUID());
        if (spin != null) spin.prize.award(event.getEntity());
    }

    private static void finish(ServerPlayer player, Spin spin) {
        spin.prize.award(player);
        boolean won = spin.prize != Prize.NOTHING;
        Component text = won
                ? Component.translatable("mince.wheel.win", spin.prize.label()).withStyle(ChatFormatting.GREEN)
                : Component.translatable("mince.wheel.lose").withStyle(ChatFormatting.GRAY);
        message(player, text);
        player.sendSystemMessage(text);
        spin.level.playSound(null, spin.pos, won ? SoundEvents.PLAYER_LEVELUP : SoundEvents.VILLAGER_NO, SoundSource.BLOCKS, 0.7f, 1f);
        if (won) {
            spin.level.sendParticles(ParticleTypes.HAPPY_VILLAGER, spin.pos.getX() + 0.5, spin.pos.getY() + 0.7, spin.pos.getZ() + 0.5, 20, 0.6, 0.5, 0.6, 0);
        }
        if (spin.prize == Prize.JACKPOT) {
            player.server.getPlayerList().broadcastSystemMessage(
                    Component.translatable("mince.wheel.jackpot", player.getDisplayName()).withStyle(ChatFormatting.GOLD), false);
        }
    }

    private static void message(ServerPlayer player, Component text) {
        player.displayClientMessage(text, true);
    }
}
