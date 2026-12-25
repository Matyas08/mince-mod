package cz.mince.test;

import cz.mince.MinceMod;
import cz.mince.SpawnData;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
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

/** Vývojová pomůcka: s -Dmince.shots=soubor projde scénář ve skutečném klientovi a uloží snímky. Do modu se nebalí. */
@Mod.EventBusSubscriber(modid = MinceMod.MODID, value = Dist.CLIENT)
public final class ClientShots {
    private static final String SCRIPT = System.getProperty("mince.shots");
    private static final ArrayDeque<String> STEPS = new ArrayDeque<>();
    private static int wait = 20;
    private static boolean started;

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
            if (mc.getLevelSource().levelExists(world)) mc.createWorldOpenFlows().openWorld(world, () -> {});
            else mc.createWorldOpenFlows().createFreshLevel(world, new LevelSettings(world, GameType.CREATIVE, false, Difficulty.NORMAL, true, new GameRules(), WorldDataConfiguration.DEFAULT),
                    new WorldOptions(Long.getLong("mince.seed", 1L), true, false), WorldPresets::createNormalWorldDimensions, mc.screen);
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
        ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
        SpawnData data = SpawnData.get(server.overworld());
        switch (a[0]) {
            case "wait" -> wait = Integer.parseInt(a[1]);
            case "gui" -> mc.options.hideGui = !a[1].equals("on");
            case "close" -> mc.setScreen(null);
            case "respawn" -> {
                mc.player.respawn();
                mc.setScreen(null);
            }
            case "chat" -> mc.player.connection.sendCommand(line.substring(5));
            case "cmd" -> server.execute(() -> server.getCommands().performPrefixedCommand(player.createCommandSourceStack().withPermission(4).withSuppressedOutput(),
                    place(line.substring(4), player, data)));
            // cam x y z  tx ty tz (vše s předponou c/m od středu spawnu nebo náměstí)
            case "cam" -> {
                Vec3 from = pos(a, 1, player, data), to = pos(a, 4, player, data);
                server.execute(() -> {
                    Vec3 d = to.subtract(from);
                    player.teleportTo(server.overworld(), from.x, from.y - player.getEyeHeight(), from.z, (float) Math.toDegrees(Math.atan2(-d.x, d.z)),
                            (float) -Math.toDegrees(Math.atan2(d.y, d.horizontalDistance())));
                });
                wait = 12;
            }
            case "click" -> {
                BlockPos p = BlockPos.containing(pos(a, 1, player, data));
                mc.gameMode.useItemOn(mc.player, net.minecraft.world.InteractionHand.MAIN_HAND,
                        new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(p), net.minecraft.core.Direction.SOUTH, p, false));
            }
            // přehlídka: lidé jdou zleva doprava, dva vzadu předvádějí gesta
            case "walk" -> server.execute(() -> {
                for (int i = 0; i < 6; i++) {
                    var who = cz.mince.town.TownLife.TOWNSPERSON.get().create(server.overworld());
                    boolean walks = i < 3;
                    BlockPos b = data.center().offset(walks ? -7 + i * 3 : -2 + (i - 3) * 2, 1, walks ? 21 : 18);
                    who.moveTo(b.getX() + 0.5, b.getY(), b.getZ() + 0.5, walks ? -90 : 0, 0);
                    who.setYBodyRot(who.getYRot());
                    who.setYHeadRot(who.getYRot());
                    who.setLook(new int[]{8, 6, 0, 2, 3, 7}[i]);
                    who.goalSelector.removeAllGoals(g -> true);
                    server.overworld().addFreshEntity(who);
                    if (!walks) who.show(i - 2);
                }
            });
            case "go" -> server.execute(() -> server.overworld().getEntities(cz.mince.town.TownLife.TOWNSPERSON.get(), w -> w.getZ() > data.center().getZ() + 20 && w.getZ() < data.center().getZ() + 22)
                    .forEach(w -> w.getNavigation().moveTo(w.getX() + 13, w.getY(), w.getZ(), w.isKid() ? 1.5 : 1)));
            // počká, až se výprava najde
            case "trip" -> {
                if (cz.mince.ExpeditionData.get(server.overworld()).center() == null) {
                    STEPS.addFirst(line);
                    wait = 10;
                } else System.out.println("SHOT vyprava " + cz.mince.ExpeditionData.get(server.overworld()).center());
            }
            case "fly" -> server.execute(() -> {
                player.setGameMode(GameType.CREATIVE);
                player.getAbilities().flying = true;
                player.onUpdateAbilities();
            });
            case "move" -> server.execute(() -> server.overworld().getEntities(cz.mince.boss.Bosses.RAIDER.get(), r -> r.kind().isBoss())
                    .forEach(r -> r.perform(cz.mince.boss.Raider.Move.valueOf(a[1]))));
            case "talk" -> mc.level.getEntitiesOfClass(net.minecraft.world.entity.npc.Villager.class, mc.player.getBoundingBox().inflate(5)).stream().findFirst()
                    .ifPresent(v -> mc.gameMode.interact(mc.player, v, net.minecraft.world.InteractionHand.MAIN_HAND));
            case "voices" -> {
                int ok = 0;
                for (var list : cz.mince.Voices.LINES.values()) for (var voice : list) {
                    var sound = mc.getSoundManager().getSoundEvent(voice.getId()).getSound(net.minecraft.util.RandomSource.create());
                    try (var in = mc.getResourceManager().open(sound.getPath()); var ogg = new net.minecraft.client.sounds.JOrbisAudioStream(in)) {
                        float seconds = ogg.readAll().remaining() / 2f / ogg.getFormat().getSampleRate();
                        if (seconds > 1 && seconds < 6 && ogg.getFormat().getChannels() == 1) ok++;
                        else System.out.println("SHOT podezrela nahravka " + voice.getId() + " " + seconds + " s");
                    }
                }
                System.out.println("SHOT nahravek v poradku: " + ok);
            }
            case "shot" -> Screenshot.grab(new File("."), a[1] + ".png", mc.getMainRenderTarget(), c -> System.out.println("SHOT " + c.getString()));
            default -> System.out.println("SHOT neznamy krok " + line);
        }
    }

    private static BlockPos base(char c, ServerPlayer player, SpawnData data) {
        if (c == 't') {
            BlockPos trip = cz.mince.ExpeditionData.get(player.serverLevel()).center();
            return trip == null ? player.blockPosition() : trip;
        }
        if (data.center() == null) return player.blockPosition();
        return c == 'm' ? data.market() : data.center();
    }

    private static double num(String s, ServerPlayer player, SpawnData data, int axis) {
        char c = s.charAt(0);
        if (c != 'c' && c != 'm' && c != 't') return Double.parseDouble(s);
        BlockPos b = base(c, player, data);
        return (axis == 0 ? b.getX() : axis == 1 ? b.getY() : b.getZ()) + 0.5 + Double.parseDouble(s.substring(1));
    }

    private static Vec3 pos(String[] a, int i, ServerPlayer p, SpawnData d) {
        return new Vec3(num(a[i], p, d, 0), num(a[i + 1], p, d, 1), num(a[i + 2], p, d, 2));
    }

    /** V příkazech se {c1,2,3} nahradí skutečnými souřadnicemi. */
    private static String place(String command, ServerPlayer p, SpawnData d) {
        return java.util.regex.Pattern.compile("\\{([cmt])(-?[\\d.]+),(-?[\\d.]+),(-?[\\d.]+)}").matcher(command).replaceAll(m -> {
            BlockPos b = base(m.group(1).charAt(0), p, d);
            if (command.startsWith("setblock") || command.startsWith("fill") || command.startsWith("data")) {
                return (b.getX() + (int) Double.parseDouble(m.group(2))) + " " + (b.getY() + (int) Double.parseDouble(m.group(3))) + " " + (b.getZ() + (int) Double.parseDouble(m.group(4)));
            }
            return (b.getX() + 0.5 + Double.parseDouble(m.group(2))) + " " + (b.getY() + Double.parseDouble(m.group(3))) + " " + (b.getZ() + 0.5 + Double.parseDouble(m.group(4)));
        });
    }
}
