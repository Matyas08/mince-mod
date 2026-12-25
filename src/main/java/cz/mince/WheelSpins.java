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
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RedStoneWireBlock;
import net.minecraft.world.level.block.RedstoneLampBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * Průběh točení. Výhra je vylosovaná hned na začátku, světlo pak po obvodu doběhne na její políčko.
 * U velkého kola na spawnu běží světlo po skutečných redstone lampách.
 */
public final class WheelSpins {
    public static final int DURATION = 100;
    private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    private static final Map<UUID, Spin> SPINS = new HashMap<>();

    private WheelSpins() {}

    private static final class Spin {
        final ServerLevel level;
        final BlockPos pos;
        final Prize prize;
        /** Střed spawnu, pokud hráč točí velkým kolem. */
        @Nullable final BlockPos spawn;
        final int steps;
        int age;
        int step = -1;

        Spin(ServerLevel level, BlockPos pos, Prize prize, @Nullable BlockPos spawn, RandomSource random) {
            this.level = level;
            this.pos = pos;
            this.prize = prize;
            this.spawn = spawn;
            int target = random.nextInt(16);
            while (Prize.SEGMENTS.get(target) != prize) target = (target + 1) % 16;
            this.steps = 3 * 16 + target;
        }

        void lamp(int index, boolean lit) {
            if (spawn == null) return;
            BlockPos lamp = SpawnBuilder.wheelLamp(spawn, index);
            if (level.getBlockState(lamp).is(Blocks.REDSTONE_LAMP)) {
                level.setBlock(lamp, Blocks.REDSTONE_LAMP.defaultBlockState().setValue(RedstoneLampBlock.LIT, lit), FLAGS);
            }
        }

        void circuit(boolean powered) {
            if (spawn == null) return;
            for (BlockPos wire : SpawnBuilder.wheelWires(spawn)) {
                BlockState s = level.getBlockState(wire);
                if (s.is(Blocks.REDSTONE_WIRE)) level.setBlock(wire, s.setValue(RedStoneWireBlock.POWER, powered ? 15 : 0), FLAGS);
            }
        }
    }

    static void start(ServerPlayer player, BlockPos pos, BlockState state) {
        if (state.getValue(FortuneWheelBlock.SPINNING) || SPINS.containsKey(player.getUUID())) {
            message(player, Component.translatable("mince.wheel.busy").withStyle(ChatFormatting.YELLOW));
            return;
        }
        long wait = PlayerStore.wheelReadyAt(player) - System.currentTimeMillis();
        if (wait > 0) {
            message(player, waiting(player));
            return;
        }
        int price = Config.WHEEL_PRICE.get();
        if (price > 0 && !Wallet.pay(player, price)) {
            message(player, Component.translatable("mince.wheel.poor", price).withStyle(ChatFormatting.RED));
            return;
        }
        PlayerStore.setWheelReadyAt(player, System.currentTimeMillis() + (long) (Config.WHEEL_HOURS.get() * 3_600_000));

        ServerLevel level = player.serverLevel();
        SpawnData data = SpawnData.get(level);
        boolean big = level == player.server.overworld() && data.center != null && pos.equals(SpawnBuilder.wheelControl(data.center));
        Spin spin = new Spin(level, pos.immutable(), Prize.roll(player.getRandom()), big ? data.center : null, player.getRandom());
        SPINS.put(player.getUUID(), spin);
        for (int i = 0; i < 16; i++) spin.lamp(i, false);
        spin.circuit(true);
        // Bez upozornění sousedů: hra by jinak drát kolem přepočítala a zhasla
        level.setBlock(pos, state.setValue(FortuneWheelBlock.SPINNING, true), FLAGS);
        level.scheduleTick(pos, state.getBlock(), DURATION);
        level.playSound(null, pos, SoundEvents.PISTON_EXTEND, SoundSource.BLOCKS, 0.8f, 0.8f);
    }

    /** /cas kola: kolik zbývá do dalšího zatočení. */
    @SubscribeEvent
    public static void onCommands(net.minecraftforge.event.RegisterCommandsEvent event) {
        com.mojang.brigadier.Command<net.minecraft.commands.CommandSourceStack> time = c -> {
            ServerPlayer player = c.getSource().getPlayerOrException();
            player.sendSystemMessage(waiting(player));
            return 1;
        };
        event.getDispatcher().register(net.minecraft.commands.Commands.literal("cas").then(net.minecraft.commands.Commands.literal("kola").executes(time)));
        event.getDispatcher().register(net.minecraft.commands.Commands.literal("wheel").executes(time));
    }

    public static Component waiting(ServerPlayer player) {
        long wait = PlayerStore.wheelReadyAt(player) - System.currentTimeMillis();
        if (wait <= 0) return Component.translatable("mince.wheel.ready").withStyle(ChatFormatting.GREEN);
        long minutes = (wait + 59_999) / 60_000;
        return Component.translatable("mince.wheel.wait", minutes / 60, minutes % 60).withStyle(ChatFormatting.YELLOW);
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % 100 == 0) upgrade(event.getServer().overworld());
        if (SPINS.isEmpty()) return;
        MinecraftServer server = event.getServer();
        for (Iterator<Map.Entry<UUID, Spin>> it = SPINS.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<UUID, Spin> entry = it.next();
            Spin spin = entry.getValue();
            ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
            if (player == null) {
                spin.circuit(false);
                it.remove();
                continue;
            }
            spin.age++;
            if (spin.age <= DURATION) advance(player, spin);
            if (spin.age == DURATION) spin.circuit(false);
            if (spin.age >= DURATION && player.isAlive()) { // mrtvému hráči výhra počká na oživení
                it.remove();
                finish(player, spin);
            }
        }
    }

    /** Města z dřívějších verzí dostanou menší kolo samy, jakmile je někdo poblízku a nikdo netočí. */
    private static void upgrade(ServerLevel level) {
        SpawnData data = SpawnData.get(level);
        BlockPos c = data.center;
        if (c == null || data.wheel >= SpawnBuilder.WHEEL_VERSION || !SPINS.isEmpty()) return;
        if (!level.isPositionEntityTicking(c) || !level.hasChunksAt(c.offset(-12, 0, -12), c.offset(12, 0, 12))) return;
        if (data.radius == SpawnBuilder.RADIUS && SpawnBuilder.oldWheel(level, c)) new SpawnBuilder(level, c, net.minecraft.core.Direction.SOUTH).replaceWheel();
        data.wheel = SpawnBuilder.WHEEL_VERSION;
        data.setDirty();
    }

    /** Posune světlo; na konci zpomaluje a zastaví přesně na vylosovaném políčku. */
    private static void advance(ServerPlayer player, Spin spin) {
        double left = 1 - (double) spin.age / DURATION;
        int step = (int) Math.round(spin.steps * (1 - left * left * left));
        if (step == spin.step) return;
        if (spin.step >= 0) spin.lamp(spin.step % 16, false);
        spin.step = step;
        spin.lamp(step % 16, true);
        message(player, Component.literal("» ").append(Prize.SEGMENTS.get(step % 16).label()).append(" «").withStyle(ChatFormatting.GOLD));
        spin.level.playSound(null, spin.pos, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 0.5f, 0.8f + 0.8f * (float) left);
    }

    /** Kdo se odpojí během točení, o výhru nepřijde. */
    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        Spin spin = SPINS.remove(event.getEntity().getUUID());
        if (spin != null) {
            spin.circuit(false);
            spin.prize.award(event.getEntity());
            if (spin.prize != Prize.NOTHING && event.getEntity().getServer() != null) announce(event.getEntity().getServer(), event.getEntity().getDisplayName(), spin.prize);
        }
    }

    private static void finish(ServerPlayer player, Spin spin) {
        spin.prize.award(player);
        boolean won = spin.prize != Prize.NOTHING;
        Component text = won
                ? Component.translatable("mince.wheel.win", spin.prize.label()).withStyle(ChatFormatting.GREEN)
                : Component.translatable("mince.wheel.lose").withStyle(ChatFormatting.GRAY);
        message(player, text);
        if (!won) player.sendSystemMessage(text);
        spin.level.playSound(null, spin.pos, won ? SoundEvents.PLAYER_LEVELUP : SoundEvents.VILLAGER_NO, SoundSource.BLOCKS, 0.7f, 1f);
        if (won) {
            BlockPos p = spin.spawn != null ? SpawnBuilder.wheelLamp(spin.spawn, spin.step % 16) : spin.pos;
            spin.level.sendParticles(ParticleTypes.FIREWORK, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 1.2, 40, 0.4, 0.4, 0.2, 0.1);
        }
        if (won) announce(player.server, player.getDisplayName(), spin.prize);
    }

    /** Každou výhru uvidí v chatu všichni. */
    private static void announce(net.minecraft.server.MinecraftServer server, Component who, Prize prize) {
        boolean jackpot = prize == Prize.JACKPOT;
        server.getPlayerList().broadcastSystemMessage((jackpot ? Component.translatable("mince.wheel.jackpot", who)
                : Component.translatable("mince.wheel.announce", who, prize.label())).withStyle(jackpot ? ChatFormatting.GOLD : ChatFormatting.YELLOW), false);
    }

    private static void message(ServerPlayer player, Component text) {
        player.displayClientMessage(text, true);
    }
}
