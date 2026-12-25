package cz.survival.test;

import cz.survival.Survival;
import cz.survival.world.Places;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.TreeMap;

/** Vývojová pomůcka: s -Dmince.shots=soubor projde scénář ve skutečném klientovi a uloží snímky. Do modu se nebalí. */
@Mod.EventBusSubscriber(modid = Survival.ID, value = Dist.CLIENT)
public final class ClientShots {
    private static final String SCRIPT = System.getProperty("mince.shots");
    private static final ArrayDeque<String> STEPS = new ArrayDeque<>();
    private static int wait = 20;
    private static boolean started;
    /** Vztažný bod: k němu se vážou souřadnice s předponou c. */
    private static BlockPos anchor = BlockPos.ZERO;

    private ClientShots() {}

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent.Post event) throws Exception {
        if (SCRIPT == null) return;
        Minecraft mc = Minecraft.getInstance();
        if (!started) {
            if (!(mc.screen instanceof TitleScreen) || mc.getOverlay() != null) return;
            started = true;
            STEPS.addAll(Files.readAllLines(Path.of(SCRIPT)));
            String world = System.getProperty("mince.world", "shots");
            boolean flat = world.startsWith("flat");
            GameRules rules = new GameRules();
            if (mc.getLevelSource().levelExists(world)) mc.createWorldOpenFlows().openWorld(world, () -> {});
            else mc.createWorldOpenFlows().createFreshLevel(world, new LevelSettings(world, GameType.CREATIVE, false, Difficulty.NORMAL, true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(Long.getLong("mince.seed", 1L), true, false), r -> flat ? r.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions() : WorldPresets.createNormalWorldDimensions(r), mc.screen);
            return;
        }
        // Varování o upravené tvorbě světa
        if (mc.player == null && mc.screen instanceof net.minecraft.client.gui.screens.BackupConfirmScreen screen) {
            screen.children().stream().filter(c -> c instanceof net.minecraft.client.gui.components.Button).skip(1).findFirst().ifPresent(c -> ((net.minecraft.client.gui.components.Button) c).onPress());
            return;
        }
        if (mc.player == null || mc.getSingleplayerServer() == null || --wait > 0) return;
        if (STEPS.isEmpty()) {
            mc.stop();
            return;
        }
        String line = STEPS.poll().trim();
        if (line.isEmpty() || line.startsWith("#")) return;
        String[] a = line.split(" +");
        var server = mc.getSingleplayerServer();
        ServerLevel level = server.overworld();
        ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
        switch (a[0]) {
            case "wait" -> wait = Integer.parseInt(a[1]);
            case "gui" -> mc.options.hideGui = !a[1].equals("on");
            case "view" -> mc.options.setCameraType(net.minecraft.client.CameraType.valueOf(a[1]));
            case "dist" -> mc.options.renderDistance().set(Integer.parseInt(a[1]));
            case "use" -> mc.gameMode.useItem(mc.player, net.minecraft.world.InteractionHand.MAIN_HAND);
            case "close" -> mc.setScreen(null);
            case "cmd" -> server.execute(() -> server.getCommands().performPrefixedCommand(player.createCommandSourceStack().withPermission(4).withSuppressedOutput(), place(line.substring(4))));
            case "anchor" -> server.submit(() -> {
                int x = Integer.parseInt(a[1]), z = Integer.parseInt(a[2]);
                anchor = a.length > 3 ? new BlockPos(x, Integer.parseInt(a[3]), z) : top(level, x, z);
            }).join();
            // find místo: krystal, chata, tábor, biom nebo blok
            case "find" -> {
                server.submit(() -> {
                    BlockPos from = player.blockPosition(), got;
                    long t = System.currentTimeMillis();
                    if (a[1].equals("place")) {
                        got = null;
                        for (var p : Places.candidates(level, from, Integer.parseInt(a[2]))) if (got == null) {
                            level.getChunk(p.x, p.z);
                            got = Places.marker(level, p, Integer.parseInt(a[2]));
                        }
                    }
                    else if (a[1].equals("biome")) {
                        var hit = level.findClosestBiome3d(b -> b.is(ResourceKey.create(Registries.BIOME, ResourceLocation.parse(a[2]))), from, 3000, 32, 64);
                        got = hit == null ? null : top(level, hit.getFirst().getX(), hit.getFirst().getZ());
                    } else if (a[1].equals("zone")) got = zone(level, from, a[2]);
                    else if (a[1].equals("fall")) got = fall(level, from, Integer.parseInt(a[2]));
                    else got = block(level, from, a[2], Integer.parseInt(a[3]));
                    System.out.println("SHOT nalezeno " + line + " -> " + got + " za " + (System.currentTimeMillis() - t) + " ms");
                    if (got != null) anchor = got;
                }).join();
            }
            case "cam" -> {
                Vec3 from = pos(a, 1), to = pos(a, 4);
                server.execute(() -> {
                    Vec3 d = to.subtract(from);
                    player.getAbilities().flying = true;
                    player.onUpdateAbilities();
                    player.teleportTo(level, from.x, from.y - player.getEyeHeight(), from.z, (float) Math.toDegrees(Math.atan2(-d.x, d.z)), (float) -Math.toDegrees(Math.atan2(d.y, d.horizontalDistance())));
                });
                wait = 12;
            }
            case "survey" -> server.submit(() -> survey(level, Integer.parseInt(a[1]))).join();
            case "shot" -> Screenshot.grab(new File("."), a[1] + ".png", mc.getMainRenderTarget(), c -> System.out.println("SHOT " + c.getString()));
            default -> System.out.println("SHOT neznamy krok " + line);
        }
    }

    private static BlockPos top(ServerLevel level, int x, int z) {
        level.getChunk(x >> 4, z >> 4);
        return new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
    }

    /** Střed nejbližší oblasti: old, wet, stream. */
    private static BlockPos zone(ServerLevel level, BlockPos from, String kind) {
        var z = cz.survival.world.Zones.of(level.getSeed());
        for (int r = 0; r < 2400; r += 12) for (int i = 0; i < 40; i++) {
            int x = from.getX() + (int) (Math.cos(i * 0.157) * r), y = from.getZ() + (int) (Math.sin(i * 0.157) * r);
            boolean in = switch (kind) {
                case "old" -> z.old(x, y) && z.old(x + 40, y) && z.old(x - 40, y) && z.old(x, y - 40);
                case "wet" -> z.wet(x, y) && z.wet(x + 30, y) && z.wet(x, y - 30);
                default -> z.stream(x, y) > 1 && z.detail(x, y, 700) > 0;
            };
            var b = level.getUncachedNoiseBiome(x >> 2, 17, y >> 2);
            if (in && (b.is(net.minecraft.tags.BiomeTags.IS_FOREST) || b.is(net.minecraft.tags.BiomeTags.IS_TAIGA) || !kind.equals("old") && b.is(net.minecraft.world.level.biome.Biomes.PLAINS))) {
                BlockPos t = top(level, x, y);
                if (t.getY() < 63 || kind.equals("wet") && t.getY() > 72) continue;
                return t;
            }
        }
        return null;
    }

    /** Nejvyšší vodopád v okolí. */
    private static BlockPos fall(ServerLevel level, BlockPos from, int radius) {
        BlockPos best = null;
        int most = 4;
        for (int cx = -radius; cx <= radius; cx++) for (int cz = -radius; cz <= radius; cz++) {
            LevelChunk chunk = level.getChunk((from.getX() >> 4) + cx, (from.getZ() >> 4) + cz);
            for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) {
                BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(chunk.getPos().getMinBlockX() + x, chunk.getHeight(Heightmap.Types.WORLD_SURFACE, x, z), chunk.getPos().getMinBlockZ() + z);
                int n = 0;
                while (!chunk.getFluidState(p).isEmpty() && !chunk.getFluidState(p).isSource()) {
                    n++;
                    p.move(0, -1, 0);
                }
                if (n > most) {
                    most = n;
                    best = p.immutable();
                }
            }
        }
        System.out.println("SHOT vodopad vysoky " + most);
        return best;
    }

    private static BlockPos block(ServerLevel level, BlockPos from, String id, int radius) {
        var want = BuiltInRegistries.BLOCK.get(ResourceLocation.parse(id));
        BlockPos best = null;
        for (int r = 0; r <= radius && best == null; r++) for (int cx = -r; cx <= r; cx++) for (int cz = -r; cz <= r; cz++) {
            if (Math.max(Math.abs(cx), Math.abs(cz)) != r || best != null) continue;
            LevelChunk chunk = level.getChunk((from.getX() >> 4) + cx, (from.getZ() >> 4) + cz);
            for (var section : chunk.getSections()) if (section.maybeHas(s -> s.is(want))) {
                for (BlockPos p : BlockPos.betweenClosed(chunk.getPos().getMinBlockX(), -64, chunk.getPos().getMinBlockZ(), chunk.getPos().getMaxBlockX(), 200, chunk.getPos().getMaxBlockZ())) if (chunk.getBlockState(p).is(want)) {
                    best = p.immutable();
                    break;
                }
                break;
            }
        }
        return best;
    }

    /** Vytvoří kus světa a spočítá, co v něm z modu vyrostlo. */
    private static void survey(ServerLevel level, int r) {
        long t = System.currentTimeMillis();
        TreeMap<String, Integer> count = new TreeMap<>();
        int cx = anchor.getX() >> 4, cz = anchor.getZ() >> 4;
        for (int x = -r; x <= r; x++) for (int z = -r; z <= r; z++) {
            LevelChunk c = level.getChunk(cx + x, cz + z);
            for (var s : c.getSections()) if (!s.hasOnlyAir()) for (int i = 0; i < 4096; i++) {
                BlockState b = s.getBlockState(i & 15, i >> 8, i >> 4 & 15);
                var id = BuiltInRegistries.BLOCK.getKey(b.getBlock());
                if (id.getNamespace().equals(Survival.ID)) count.merge(id.getPath(), 1, Integer::sum);
            }
        }
        int n = (2 * r + 1) * (2 * r + 1);
        System.out.println("SHOT pruzkum " + n + " chunku za " + (System.currentTimeMillis() - t) + " ms: " + count);
    }

    private static double num(String s, int axis) {
        if (s.charAt(0) != 'c') return Double.parseDouble(s);
        return (axis == 0 ? anchor.getX() + 0.5 : axis == 1 ? anchor.getY() : anchor.getZ() + 0.5) + Double.parseDouble(s.substring(1));
    }

    private static Vec3 pos(String[] a, int i) {
        return new Vec3(num(a[i], 0), num(a[i + 1], 1), num(a[i + 2], 2));
    }

    /** V příkazech se {1,2,3} nahradí souřadnicemi od vztažného bodu. */
    private static String place(String command) {
        return java.util.regex.Pattern.compile("\\{(-?[\\d.]+),(-?[\\d.]+),(-?[\\d.]+)}").matcher(command).replaceAll(m -> {
            boolean whole = command.startsWith("setblock") || command.startsWith("fill") || command.startsWith("data");
            double x = Double.parseDouble(m.group(1)), y = Double.parseDouble(m.group(2)), z = Double.parseDouble(m.group(3));
            return whole ? (anchor.getX() + (int) x) + " " + (anchor.getY() + (int) y) + " " + (anchor.getZ() + (int) z) : (anchor.getX() + 0.5 + x) + " " + (anchor.getY() + y) + " " + (anchor.getZ() + 0.5 + z);
        });
    }
}
