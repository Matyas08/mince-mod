package cz.tabulka;

import com.mojang.logging.LogUtils;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

import java.lang.reflect.Method;

/** Hezčí seznam hráčů pod klávesou Tab. Kreslí ho sama hra, mod proto stačí jen na serveru. */
@Mod(TabulkaMod.ID)
public final class TabulkaMod {
    public static final String ID = "tabulka";
    private static final int EVERY = 40; // obnova jednou za 2 sekundy
    private static final ForgeConfigSpec.ConfigValue<String> TITLE;
    private static final ForgeConfigSpec SPEC;
    /** Kolik má hráč u sebe v bronzových mincích; null bez modu Mince. */
    private static Method balance;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        TITLE = b.comment("Nadpis nahore v seznamu hracu (klavesa Tab).").define("nadpis", "NÁŠ SERVER");
        SPEC = b.build();
    }

    public TabulkaMod(FMLJavaModLoadingContext context) {
        context.registerConfig(ModConfig.Type.COMMON, SPEC);
        MinecraftForge.EVENT_BUS.register(TabulkaMod.class);
        if (!ModList.get().isLoaded("mince")) return;
        try {
            balance = Class.forName("cz.mince.Wallet").getMethod("balance", Player.class);
        } catch (ReflectiveOperationException | LinkageError e) {
            LogUtils.getLogger().warn("Tabulka: mince se v seznamu hracu neukazou", e);
        }
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % EVERY != 0) return;
        var players = server.getPlayerList().getPlayers();
        if (players.isEmpty()) return;
        Component header = Component.empty().append("\n")
                .append(Component.literal("★ " + TITLE.get() + " ★").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)).append("\n")
                .append(gray("Ve hře: ")).append(white(players.size() + " z " + server.getMaxPlayers())).append("\n");
        Component world = world(server), commands = commands(server);
        for (ServerPlayer player : players) {
            player.refreshTabListName();
            player.setTabListHeaderFooter(header, footer(player, world, commands));
        }
    }

    /** Jeden řádek seznamu: barevná tečka podle světa, jméno, srdce a odehrané hodiny. */
    @SubscribeEvent
    public static void onName(PlayerEvent.TabListNameFormat event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        MutableComponent name = PlayerTeam.formatNameForTeam(player.getTeam(), player.getName());
        MutableComponent row = Component.empty().append(Component.literal("● ").withStyle(color(player))).append(name);
        if (player.isSpectator()) {
            row.append(gray("  pozoruje"));
        } else {
            row.append(Component.literal("  ♥ " + Mth.ceil(player.getHealth() / 2)).withStyle(ChatFormatting.RED));
        }
        event.setDisplayName(row.append(gray("  " + played(player))));
    }

    private static ChatFormatting color(ServerPlayer player) {
        if (player.level().dimension() == Level.OVERWORLD) return ChatFormatting.GREEN;
        if (player.level().dimension() == Level.NETHER) return ChatFormatting.RED;
        return player.level().dimension() == Level.END ? ChatFormatting.LIGHT_PURPLE : ChatFormatting.AQUA;
    }

    private static String played(ServerPlayer player) {
        int minutes = player.getStats().getValue(Stats.CUSTOM.get(Stats.PLAY_TIME)) / 1200;
        return minutes < 60 ? minutes + " min" : minutes / 60 + " h";
    }

    private static Component footer(ServerPlayer player, Component world, Component commands) {
        MutableComponent text = Component.literal("\n");
        int coins = coins(player);
        if (coins >= 0) {
            text.append(gray("Mince u sebe: ")).append(Component.literal("● " + coins / 81 + "  ").withStyle(ChatFormatting.GOLD))
                    .append(white("● " + coins / 9 % 9 + "  ")).append(Component.literal("● " + coins % 9).withStyle(s -> s.withColor(0xCD7F32))).append("\n");
        }
        text.append(gray("Smrti: ")).append(white("" + player.getStats().getValue(Stats.CUSTOM.get(Stats.DEATHS))))
                .append(gray("   Zabitá monstra a zvířata: ")).append(white("" + player.getStats().getValue(Stats.CUSTOM.get(Stats.MOB_KILLS)))).append("\n");
        int ping = player.connection.latency();
        text.append(world).append(gray("   Odezva: "))
                .append(Component.literal(ping + " ms").withStyle(ping < 80 ? ChatFormatting.GREEN : ping < 200 ? ChatFormatting.YELLOW : ChatFormatting.RED)).append("\n");
        return text.append(gray("Tečka: ")).append(Component.literal("● svět  ").withStyle(ChatFormatting.GREEN))
                .append(Component.literal("● Nether  ").withStyle(ChatFormatting.RED)).append(Component.literal("● End").withStyle(ChatFormatting.LIGHT_PURPLE))
                .append(commands).append("\n");
    }

    /** Herní den a hodina a jak stíhá server. */
    private static Component world(MinecraftServer server) {
        long time = server.overworld().getDayTime();
        int hour = (int) ((time / 1000 + 6) % 24), minute = (int) (time % 1000 * 60 / 1000);
        double tps = Math.min(20, 1e9 / Math.max(1, server.getAverageTickTimeNanos()));
        return Component.empty().append(gray("Den ")).append(white((time + 6000) / 24000 + 1 + ", " + "%d:%02d".formatted(hour, minute)))
                .append(gray("   Server: ")).append(tps >= 18 ? Component.literal("plynulý").withStyle(ChatFormatting.GREEN)
                        : tps >= 13 ? Component.literal("trochu seká").withStyle(ChatFormatting.YELLOW) : Component.literal("seká").withStyle(ChatFormatting.RED));
    }

    /** Nápověda jen s příkazy, které na serveru opravdu jsou. */
    private static Component commands(MinecraftServer server) {
        StringBuilder found = new StringBuilder();
        for (String name : new String[]{"spawn", "back", "domov", "ukoly", "vyprava"}) {
            if (server.getCommands().getDispatcher().getRoot().getChild(name) != null) found.append(found.isEmpty() ? "" : "  ").append('/').append(name);
        }
        return found.isEmpty() ? Component.empty() : Component.literal("\n" + found).withStyle(ChatFormatting.YELLOW);
    }

    private static int coins(ServerPlayer player) {
        if (balance == null) return -1;
        try {
            return (int) balance.invoke(null, player);
        } catch (ReflectiveOperationException e) {
            balance = null;
            return -1;
        }
    }

    private static MutableComponent gray(String text) {
        return Component.literal(text).withStyle(ChatFormatting.GRAY);
    }

    private static MutableComponent white(String text) {
        return Component.literal(text).withStyle(ChatFormatting.WHITE);
    }
}
