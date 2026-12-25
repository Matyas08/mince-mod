package cz.mince;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import cz.mince.town.Townsperson;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.npc.Villager;
import net.minecraftforge.event.PlayLevelSoundEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/** Vesničané místo hekání říkají namluvené hlášky; text se ukáže i hráčům poblízku. */
public final class Voices {
    private static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, MinceMod.MODID);
    /** Hlášky podle role, „villager“ jsou společné pro všechny ostatní. */
    public static final Map<String, List<RegistryObject<SoundEvent>>> LINES = new HashMap<>();

    /** Hlasy obyčejných vesničanů. */
    private static final List<String> MEN = List.of("m1", "m2", "m3"), WOMEN = List.of("f1", "f2", "f3");

    static {
        for (Merchants.Role role : Merchants.Role.values()) add(role.name().toLowerCase(Locale.ROOT), 3);
        for (Merchants.Role role : Merchants.Role.values()) add("en." + role.name().toLowerCase(Locale.ROOT), 3);
        for (String language : List.of("", "en.")) {
            for (String voice : MEN) addVoice(language, voice);
            for (String voice : WOMEN) addVoice(language, voice);
        }
    }

    private static final int LENGTH = 104; // nejdelší hláška trvá asi 5 sekund
    private static final int PAUSE = 240;
    private static final List<Speech> SPEAKING = new ArrayList<>();
    private static final Map<UUID, Integer> HEARD = new HashMap<>();
    private static final Map<UUID, Integer> LAST = new HashMap<>();

    private record Speech(Mob who, int end) {}

    private Voices() {}

    private static void add(String who, int count) {
        List<RegistryObject<SoundEvent>> list = new ArrayList<>();
        for (int i = 1; i <= count; i++) list.add(sound(who + "_" + i));
        LINES.put(who, list);
    }

    private static void addVoice(String language, String voice) {
        List<RegistryObject<SoundEvent>> list = new ArrayList<>();
        for (int i = 1; i <= 10; i++) list.add(sound(language + "villager_" + i + "_" + voice));
        LINES.put(language + "villager_" + voice, list);
    }

    private static RegistryObject<SoundEvent> sound(String name) {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(MinceMod.MODID, "voice." + name);
        return SOUNDS.register(id.getPath(), () -> SoundEvent.createFixedRangeEvent(id, 14));
    }

    /** Každý vesničan má svůj stálý hlas; lidé z města ho mají podle toho, jestli je to muž, nebo žena. */
    private static String voice(Mob v) {
        int n = Math.floorMod(v.getUUID().hashCode() / 30, 6);
        boolean woman = v instanceof Townsperson t ? t.isWoman() : !(v instanceof cz.mince.town.Guard) && n >= 3;
        return (woman ? WOMEN : MEN).get(n % 3);
    }

    static void register(IEventBus bus) {
        SOUNDS.register(bus);
    }

    private static boolean quiet(Mob v) {
        return SPEAKING.stream().noneMatch(s -> s.who.level() == v.level() && s.who.distanceToSqr(v) < 16 * 16);
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ServerTickEvent.Post event) {
        int now = event.getServer().getTickCount();
        SPEAKING.removeIf(s -> {
            boolean over = now >= s.end || !s.who.isAlive();
            // Při řeči lehce pokyvuje hlavou
            if (Merchants.isMerchant(s.who)) s.who.setXRot(over ? 0 : (float) Math.sin((s.end - now) * 0.9) * 6);
            return over;
        });
        if (now % 40 != 0 || !Config.VOICES.get()) return;
        HEARD.values().removeIf(t -> now - t > PAUSE || now < t);
        for (ServerPlayer player : event.getServer().getPlayerList().getPlayers()) {
            if (HEARD.containsKey(player.getUUID()) || player.getRandom().nextInt(3) != 0) continue;
            List<Mob> near = player.serverLevel().getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(9),
                    v -> (v instanceof Townsperson || v instanceof cz.mince.town.Guard g && g.getTarget() == null || v instanceof Villager villager && !v.isSleeping() && !villager.isTrading()) && quiet(v));
            if (!near.isEmpty()) speak(near.get(player.getRandom().nextInt(near.size())));
        }
    }

    /** Řekne náhodnou hlášku, ale ne dvakrát za sebou tu samou. */
    public static boolean speak(Mob v) {
        if (!Config.VOICES.get() || !quiet(v)) return false;
        String who = Merchants.role(v);
        String language = Config.VOICE_LANGUAGE.get().equals("anglicky") ? "en." : "";
        String text = who == null ? "villager" : who;
        List<RegistryObject<SoundEvent>> lines = LINES.get(language + (who == null ? "villager_" + voice(v) : who));
        int last = LAST.getOrDefault(v.getUUID(), -1), line = v.getRandom().nextInt(lines.size() - (last < 0 ? 0 : 1));
        if (last >= 0 && line >= last) line++;
        if (LAST.size() > 500) LAST.clear();
        LAST.put(v.getUUID(), line);
        int now = v.getServer().getTickCount();
        // Každý obyčejný vesničan má svou stálou výšku hlasu
        float pitch = v.isBaby() || v instanceof Townsperson t && t.isKid() ? 1.3f : who != null ? 1 : 0.97f + Math.floorMod(v.getUUID().hashCode(), 9) / 100f;
        SoundEvent sound = lines.get(line).get();
        v.level().playSound(null, v.getX(), v.getEyeY(), v.getZ(), sound, SoundSource.NEUTRAL, 1, pitch);
        SPEAKING.add(new Speech(v, now + LENGTH));
        Component subtitle = Component.empty().append(v.getDisplayName().copy().withStyle(ChatFormatting.GOLD)).append(": ")
                .append(Component.translatable("mince.voice." + text + "_" + (line + 1)).withStyle(ChatFormatting.WHITE));
        for (ServerPlayer p : v.getServer().getPlayerList().getPlayers()) {
            if (p.level() == v.level() && p.distanceToSqr(v) < 12 * 12) {
                HEARD.put(p.getUUID(), now);
                p.displayClientMessage(subtitle, true);
            }
        }
        return true;
    }

    @SubscribeEvent
    public static void onSound(PlayLevelSoundEvent.AtPosition event) {
        if (event.getSound() == null || event.getLevel().isClientSide() || !Config.VOICES.get()) return;
        SoundEvent s = event.getSound().value();
        if (s == SoundEvents.VILLAGER_AMBIENT || s == SoundEvents.VILLAGER_TRADE || s == SoundEvents.VILLAGER_YES || s == SoundEvents.VILLAGER_NO) event.setCanceled(true);
    }
}
