package cz.mince;

import com.mojang.logging.LogUtils;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.util.Unit;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

/** V úplně novém světě najde rovné místo a město s náměstím tam postaví samo. Rozehraných světů si nevšímá. */
public final class AutoSpawn {
    private static final TicketType<Unit> TICKET = TicketType.create("mince_spawn", (a, b) -> 0);
    /** Okolí, které stavba potřebuje mít načtené: město, cesta i náměstí na kteroukoliv stranu. */
    private static final int REACH = Terrain.distance() + MarketBuilder.RADIUS + 40;
    private static final int SEARCH = 256, STEP = 64, TRIES = 5, BATCH = 24;

    private record Place(int x, int z, double score) {}

    private static List<Place> places;
    private static int asked, tries;
    private static List<ChunkPos> chunks;
    private static int loading;
    private static BlockPos ready;

    private AutoSpawn() {}

    @SubscribeEvent
    public static void onNewWorld(LevelEvent.CreateSpawnPosition event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.getServer().overworld() != level) return;
        if (!Config.AUTO_SPAWN.get() || level.getServer() instanceof net.minecraft.gametest.framework.GameTestServer) return;
        SpawnData data = SpawnData.get(level);
        data.fresh = true;
        data.setDirty();
    }

    /** Svět často vznikne ještě bez modu (třeba po přeinstalování serveru). Když v něm skoro nikdo nehrál, město se postaví taky. */
    @SubscribeEvent
    public static void onStarted(net.minecraftforge.event.server.ServerStartedEvent event) {
        var server = event.getServer();
        SpawnData data = SpawnData.get(server.overworld());
        if (data.fresh || data.settled || data.center != null || !Config.AUTO_SPAWN.get() || server instanceof net.minecraft.gametest.framework.GameTestServer) return;
        if (!barelyPlayed(server)) return;
        LogUtils.getLogger().info("Ve svete skoro nikdo nehral, mesto se postavi samo");
        data.fresh = true;
        data.setDirty();
    }

    /** Všichni hráči dohromady tu strávili méně než hodinu. Když to nejde zjistit, svět se bere jako rozehraný. */
    private static boolean barelyPlayed(net.minecraft.server.MinecraftServer server) {
        var players = files(server, net.minecraft.world.level.storage.LevelResource.PLAYER_DATA_DIR, ".dat");
        var stats = files(server, net.minecraft.world.level.storage.LevelResource.PLAYER_STATS_DIR, ".json");
        if (players == null || stats == null || stats.size() < players.size()) return false;
        long ticks = 0;
        for (var file : stats) {
            try (var in = java.nio.file.Files.newBufferedReader(file)) {
                var all = com.google.gson.JsonParser.parseReader(in).getAsJsonObject().getAsJsonObject("stats");
                var custom = all == null ? null : all.getAsJsonObject("minecraft:custom");
                if (custom != null && custom.has("minecraft:play_time")) ticks += custom.get("minecraft:play_time").getAsLong();
            } catch (java.io.IOException | RuntimeException e) {
                return false;
            }
        }
        return ticks < 72000;
    }

    private static List<java.nio.file.Path> files(net.minecraft.server.MinecraftServer server, net.minecraft.world.level.storage.LevelResource where, String end) {
        var dir = server.getWorldPath(where);
        if (!java.nio.file.Files.isDirectory(dir)) return List.of();
        try (var list = java.nio.file.Files.list(dir)) {
            return list.filter(p -> p.getFileName().toString().endsWith(end)).toList();
        } catch (java.io.IOException e) {
            return null;
        }
    }

    @SubscribeEvent
    public static void onStop(ServerStoppedEvent event) {
        reset();
    }

    private static void reset() {
        places = null;
        chunks = null;
        ready = null;
        asked = tries = loading = 0;
    }

    @SubscribeEvent
    public static void onJoin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && SpawnData.get(player.serverLevel()).fresh) wait(player);
    }

    private static void wait(ServerPlayer player) {
        player.sendSystemMessage(Component.translatable("mince.spawn.auto_wait").withStyle(ChatFormatting.GOLD));
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ServerTickEvent.Post event) {
        ServerLevel level = event.getServer().overworld();
        SpawnData data = SpawnData.get(level);
        if (!data.fresh) return;
        if (data.center != null || !Config.AUTO_SPAWN.get()) finish(level, data);
        else if (places == null || asked < side() * side()) search(level);
        else if (ready != null) build(level, data);
        else load(level, data);
    }

    private static int side() {
        return 2 * SEARCH / STEP + 1;
    }

    /** Pár míst za tik ohodnotí jen podle výpočtu krajiny, nic se kvůli tomu nenačítá. */
    private static void search(ServerLevel level) {
        if (places == null) places = new ArrayList<>();
        BlockPos spawn = level.getSharedSpawnPos();
        for (int n = 0; n < 3 && asked < side() * side(); n++, asked++) {
            int dx = (asked % side()) * STEP - SEARCH, dz = (asked / side()) * STEP - SEARCH;
            places.add(new Place(spawn.getX() + dx, spawn.getZ() + dz, score(level, spawn.getX() + dx, spawn.getZ() + dz) + Math.sqrt(dx * dx + dz * dz) / 60));
        }
        if (asked == side() * side()) places.sort(Comparator.comparingDouble(Place::score));
    }

    /** Čím menší, tím lepší: rozdíly výšek ve městě a kolem něj, voda se počítá jako velká vada. */
    private static double score(ServerLevel level, int cx, int cz) {
        ChunkGenerator generator = level.getChunkSource().getGenerator();
        RandomState random = level.getChunkSource().randomState();
        int[] heights = new int[49];
        double wet = 0;
        for (int i = 0; i < 49; i++) {
            int x = cx + (i % 7 - 3) * 22, z = cz + (i / 7 - 3) * 22;
            heights[i] = generator.getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, level, random);
            if (heights[i] > generator.getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, level, random)) wet++;
        }
        int[] sorted = heights.clone();
        Arrays.sort(sorted);
        double rough = 0;
        for (int h : heights) rough += Math.abs(h - sorted[24]);
        return rough / 49 + wet / 49 * 25 + Math.max(0, sorted[24] - 110) / 4.0;
    }

    /** Krajina se načítá po částech na pozadí, aby se server nezasekl. */
    private static void load(ServerLevel level, SpawnData data) {
        if (tries >= TRIES) {
            LogUtils.getLogger().warn("Pro mesto se v novem svete nenaslo vhodne misto, postavit ho jde prikazem /mince spawn");
            for (ServerPlayer player : level.getServer().getPlayerList().getPlayers()) player.sendSystemMessage(Component.translatable("mince.spawn.auto_fail").withStyle(ChatFormatting.RED));
            finish(level, data);
            return;
        }
        Place place = places.get(tries);
        if (chunks == null) {
            chunks = new ArrayList<>();
            for (int x = place.x - REACH >> 4; x <= place.x + REACH >> 4; x++) {
                for (int z = place.z - REACH >> 4; z <= place.z + REACH >> 4; z++) chunks.add(new ChunkPos(x, z));
            }
            loading = 0;
        }
        while (loading < chunks.size()) {
            // Další dávka až po dokončení předchozí
            if (loading >= BATCH && !loaded(level, loading - BATCH, loading)) return;
            int end = Math.min(chunks.size(), loading + BATCH);
            for (; loading < end; loading++) level.getChunkSource().addRegionTicket(TICKET, chunks.get(loading), 0, Unit.INSTANCE);
        }
        if (!loaded(level, 0, chunks.size())) return;
        if (tries < TRIES - 1 && occupied(level, place)) {
            release(level);
            tries++;
            return;
        }
        int[] heights = new int[81];
        for (int i = 0; i < 81; i++) heights[i] = Terrain.solid(level, place.x + (i % 9 - 4) * 11, place.z + (i / 9 - 4) * 11);
        Arrays.sort(heights);
        ready = new BlockPos(place.x, Math.max(heights[40], level.getSeaLevel()), place.z);
    }

    private static boolean loaded(ServerLevel level, int from, int to) {
        for (int i = from; i < to; i++) if (level.getChunkSource().getChunkNow(chunks.get(i).x, chunks.get(i).z) == null) return false;
        return true;
    }

    /** Stojí tu vesnice nebo jiná velká stavba? */
    private static boolean occupied(ServerLevel level, Place place) {
        for (ChunkPos pos : chunks) {
            LevelChunk chunk = level.getChunkSource().getChunkNow(pos.x, pos.z);
            if (chunk == null) continue;
            for (var entry : chunk.getAllStarts().entrySet()) {
                StructureStart start = entry.getValue();
                if (start.isValid() && entry.getKey().step() == GenerationStep.Decoration.SURFACE_STRUCTURES && entry.getKey().type() != StructureType.RUINED_PORTAL
                        && start.getBoundingBox().intersects(place.x - REACH + 24, place.z - REACH + 24, place.x + REACH - 24, place.z + REACH - 24)) return true;
            }
        }
        return false;
    }

    private static void release(ServerLevel level) {
        if (chunks != null) for (int i = 0; i < loading; i++) level.getChunkSource().removeRegionTicket(TICKET, chunks.get(i), 0, Unit.INSTANCE);
        chunks = null;
        loading = 0;
    }

    private static void build(ServerLevel level, SpawnData data) {
        String result = SpawnManager.build(level, ready);
        ready = null;
        if (!result.startsWith("mince.spawn.ok.")) {
            LogUtils.getLogger().warn("Mesto se na miste {} nepostavilo: {}", places.get(tries), result);
            release(level);
            tries++;
            return;
        }
        BlockPos spawn = level.getSharedSpawnPos();
        for (ServerPlayer player : level.getServer().getPlayerList().getPlayers()) {
            if (player.level() != level) continue;
            player.teleportTo(level, spawn.getX() + 0.5, spawn.getY(), spawn.getZ() + 0.5, level.getSharedSpawnAngle(), 0);
            player.resetFallDistance();
            player.sendSystemMessage(Component.translatable("mince.spawn.auto_done").withStyle(ChatFormatting.GOLD));
        }
        LogUtils.getLogger().info("Mesto stoji na {}", spawn.toShortString());
        finish(level, data);
    }

    private static void finish(ServerLevel level, SpawnData data) {
        release(level);
        reset();
        data.fresh = false;
        data.settled = true;
        data.setDirty();
    }
}
