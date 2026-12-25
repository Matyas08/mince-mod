package cz.mince.picture;

import com.google.common.hash.Hashing;
import com.mojang.logging.LogUtils;
import cz.mince.Config;
import cz.mince.MinceMod;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.network.CustomPayloadEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.network.ChannelBuilder;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.SimpleChannel;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;

/** Posílání obrázků mezi hráči a serverem po kouscích a jejich ukládání do složky světa data/mince_obrazy. */
public final class PictureNet {
    /** Největší soubor a strana obrázku; hra hráče si je na to sama zmenší. */
    public static final int MAX_BYTES = 1_500_000, MAX_SIDE = 1024;
    public static final int PART = 30_000;
    private static final int PARTS_PER_TICK = 2;
    private static final double REACH = 24;

    public record Open(BlockPos pos, String hash, int size, boolean frame) {}

    public record Look(BlockPos pos, int size, boolean frame) {}

    public record Upload(BlockPos pos, int index, int count, byte[] data) {}

    public record Ask(String hash) {}

    /** count 0 = server takový obrázek nemá. */
    public record Part(String hash, int index, int count, byte[] data) {}

    /** Co s tím udělá hra hráče; na serveru zůstane prázdné. */
    public interface Client {
        void open(Open message);

        void part(Part message);
    }

    public static Client client;

    private static final class Incoming {
        final BlockPos pos;
        final int count;
        final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        int next;

        Incoming(BlockPos pos, int count) {
            this.pos = pos;
            this.count = count;
        }
    }

    private static final class Outgoing {
        final String hash;
        byte[] bytes;
        int next;

        Outgoing(String hash) {
            this.hash = hash;
        }
    }

    /** Který obraz má hráč právě otevřený; jiný měnit nesmí. */
    private static final Map<UUID, BlockPos> EDITING = new HashMap<>();
    private static final Map<UUID, Incoming> INCOMING = new HashMap<>();
    private static final Map<UUID, ArrayDeque<Outgoing>> OUTGOING = new HashMap<>();

    private static final SimpleChannel CHANNEL = ChannelBuilder.named(ResourceLocation.fromNamespaceAndPath(MinceMod.MODID, "obrazy")).networkProtocolVersion(1).simpleChannel();

    private PictureNet() {}

    public static void register() {
        CHANNEL.messageBuilder(Open.class, 0, NetworkDirection.PLAY_TO_CLIENT).encoder((m, b) -> b.writeBlockPos(m.pos).writeUtf(m.hash, 40).writeVarInt(m.size).writeBoolean(m.frame))
                .decoder(b -> new Open(b.readBlockPos(), b.readUtf(40), b.readVarInt(), b.readBoolean())).consumerMainThread((m, c) -> { if (client != null) client.open(m); }).add();
        CHANNEL.messageBuilder(Part.class, 1, NetworkDirection.PLAY_TO_CLIENT).encoder((m, b) -> b.writeUtf(m.hash, 40).writeVarInt(m.index).writeVarInt(m.count).writeByteArray(m.data))
                .decoder(b -> new Part(b.readUtf(40), b.readVarInt(), b.readVarInt(), b.readByteArray(PART))).consumerMainThread((m, c) -> { if (client != null) client.part(m); }).add();
        CHANNEL.messageBuilder(Look.class, 2, NetworkDirection.PLAY_TO_SERVER).encoder((m, b) -> b.writeBlockPos(m.pos).writeVarInt(m.size).writeBoolean(m.frame))
                .decoder(b -> new Look(b.readBlockPos(), b.readVarInt(), b.readBoolean())).consumerMainThread(PictureNet::onLook).add();
        CHANNEL.messageBuilder(Upload.class, 3, NetworkDirection.PLAY_TO_SERVER).encoder((Upload m, RegistryFriendlyByteBuf b) -> b.writeBlockPos(m.pos).writeVarInt(m.index).writeVarInt(m.count).writeByteArray(m.data))
                .decoder(b -> new Upload(b.readBlockPos(), b.readVarInt(), b.readVarInt(), b.readByteArray(PART))).consumerMainThread(PictureNet::onUpload).add();
        CHANNEL.messageBuilder(Ask.class, 4, NetworkDirection.PLAY_TO_SERVER).encoder((m, b) -> b.writeUtf(m.hash, 40))
                .decoder(b -> new Ask(b.readUtf(40))).consumerMainThread(PictureNet::onAsk).add();
        CHANNEL.build();
    }

    public static void toServer(Object message) {
        CHANNEL.send(message, PacketDistributor.SERVER.noArg());
    }

    private static void toPlayer(ServerPlayer player, Object message) {
        CHANNEL.send(message, PacketDistributor.PLAYER.with(player));
    }

    public static boolean isHash(String s) {
        return s.length() == 40 && s.chars().allMatch(c -> c >= '0' && c <= '9' || c >= 'a' && c <= 'f');
    }

    @SuppressWarnings("deprecation") // jen otisk souboru, ne zabezpečení
    public static String hash(byte[] bytes) {
        return Hashing.sha1().hashBytes(bytes).toString();
    }

    private static int number(byte[] b, int at) {
        return (b[at] & 255) << 24 | (b[at + 1] & 255) << 16 | (b[at + 2] & 255) << 8 | b[at + 3] & 255;
    }

    /** Šířka a výška, nebo null, když to není PNG rozumné velikosti. */
    public static int[] pngSize(byte[] b) {
        if (b.length < 45 || b.length > MAX_BYTES || number(b, 0) != 0x89504E47 || number(b, 4) != 0x0D0A1A0A || number(b, 12) != 0x49484452) return null;
        int w = number(b, 16), h = number(b, 20);
        return w < 1 || h < 1 || w > MAX_SIDE || h > MAX_SIDE ? null : new int[]{w, h};
    }

    static void open(ServerPlayer player, PictureBlockEntity picture) {
        EDITING.put(player.getUUID(), picture.getBlockPos());
        INCOMING.remove(player.getUUID());
        toPlayer(player, new Open(picture.getBlockPos(), picture.hash(), picture.size(), picture.frame()));
    }

    private static PictureBlockEntity edited(ServerPlayer player, BlockPos pos) {
        if (player == null || !pos.equals(EDITING.get(player.getUUID())) || !player.level().isLoaded(pos)
                || player.distanceToSqr(pos.getCenter()) > REACH * REACH || !player.mayBuild()) return null;
        return player.level().getBlockEntity(pos) instanceof PictureBlockEntity picture ? picture : null;
    }

    private static void onLook(Look m, CustomPayloadEvent.Context context) {
        PictureBlockEntity picture = edited(context.getSender(), m.pos);
        if (picture != null) picture.setLook(m.size, m.frame);
    }

    private static void onUpload(Upload m, CustomPayloadEvent.Context context) {
        ServerPlayer player = context.getSender();
        PictureBlockEntity picture = edited(player, m.pos);
        if (picture == null || m.count < 1 || m.count > MAX_BYTES / PART + 1) return;
        UUID id = player.getUUID();
        if (m.index == 0) INCOMING.put(id, new Incoming(m.pos, m.count));
        Incoming in = INCOMING.get(id);
        if (in == null || in.next != m.index || in.count != m.count || !in.pos.equals(m.pos)) {
            INCOMING.remove(id);
            return;
        }
        in.bytes.writeBytes(m.data);
        if (++in.next < in.count) return;
        INCOMING.remove(id);
        byte[] bytes = in.bytes.toByteArray();
        int[] size = pngSize(bytes);
        String problem = size == null ? "mince.picture.bad" : store(player.server, bytes);
        if (problem != null) {
            player.sendSystemMessage(Component.translatable(problem).withStyle(ChatFormatting.RED));
            return;
        }
        picture.setPicture(hash(bytes), size[0], size[1]);
        LogUtils.getLogger().info("{} vlozil(a) obrazek {} na {}", player.getGameProfile().getName(), picture.hash(), m.pos.toShortString());
    }

    private static Path folder(MinecraftServer server) {
        return server.getWorldPath(LevelResource.ROOT).resolve("data").resolve("mince_obrazy");
    }

    /** Vrátí klíč chyby, nebo null. Stejný obrázek se ukládá jen jednou. */
    private static String store(MinecraftServer server, byte[] bytes) {
        try {
            Path dir = folder(server), file = dir.resolve(hash(bytes) + ".png");
            Files.createDirectories(dir);
            if (Files.exists(file)) return null;
            try (Stream<Path> files = Files.list(dir)) {
                if (files.count() >= Config.PICTURES.get()) return "mince.picture.full";
            }
            Files.write(file, bytes);
            return null;
        } catch (IOException e) {
            LogUtils.getLogger().error("Obrazek se nepodarilo ulozit", e);
            return "mince.picture.disk";
        }
    }

    private static void onAsk(Ask m, CustomPayloadEvent.Context context) {
        ServerPlayer player = context.getSender();
        if (player == null || !isHash(m.hash)) return;
        ArrayDeque<Outgoing> queue = OUTGOING.computeIfAbsent(player.getUUID(), k -> new ArrayDeque<>());
        if (queue.size() < 256 && queue.stream().noneMatch(o -> o.hash.equals(m.hash))) queue.add(new Outgoing(m.hash));
    }

    /** Každému hráči pár kousků za tik, aby obrázky neucpaly připojení. */
    @SubscribeEvent
    public static void onTick(TickEvent.ServerTickEvent.Post event) {
        if (OUTGOING.isEmpty()) return;
        for (Iterator<Map.Entry<UUID, ArrayDeque<Outgoing>>> it = OUTGOING.entrySet().iterator(); it.hasNext(); ) {
            var entry = it.next();
            ServerPlayer player = event.getServer().getPlayerList().getPlayer(entry.getKey());
            ArrayDeque<Outgoing> queue = entry.getValue();
            if (player == null || queue.isEmpty()) {
                it.remove();
                continue;
            }
            for (int n = 0; n < PARTS_PER_TICK && !queue.isEmpty(); n++) {
                Outgoing out = queue.peek();
                if (out.bytes == null) {
                    try {
                        out.bytes = Files.readAllBytes(folder(event.getServer()).resolve(out.hash + ".png"));
                    } catch (IOException e) {
                        out.bytes = new byte[0];
                    }
                    if (out.bytes.length == 0) {
                        toPlayer(player, new Part(out.hash, 0, 0, out.bytes));
                        queue.poll();
                        continue;
                    }
                }
                toPlayer(player, part(out.hash, out.bytes, out.next));
                if (++out.next >= parts(out.bytes)) queue.poll();
            }
        }
    }

    public static int parts(byte[] bytes) {
        return (bytes.length + PART - 1) / PART;
    }

    public static byte[] slice(byte[] bytes, int index) {
        return java.util.Arrays.copyOfRange(bytes, index * PART, Math.min(bytes.length, (index + 1) * PART));
    }

    private static Part part(String hash, byte[] bytes, int index) {
        return new Part(hash, index, parts(bytes), slice(bytes, index));
    }

    @SubscribeEvent
    public static void onQuit(PlayerEvent.PlayerLoggedOutEvent event) {
        UUID id = event.getEntity().getUUID();
        EDITING.remove(id);
        INCOMING.remove(id);
        OUTGOING.remove(id);
    }

    @SubscribeEvent
    public static void onStop(ServerStoppedEvent event) {
        EDITING.clear();
        INCOMING.clear();
        OUTGOING.clear();
    }
}
