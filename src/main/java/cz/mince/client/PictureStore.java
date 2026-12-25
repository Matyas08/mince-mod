package cz.mince.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.logging.LogUtils;
import cz.mince.MinceMod;
import cz.mince.picture.PictureNet;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

/** Obrázky, které hra hráče už zná: nejdřív je hledá na disku, pak si je vyžádá od serveru. */
final class PictureStore implements PictureNet.Client {
    private static final class Entry {
        ResourceLocation texture;
        /** Kdy to zkusit znovu, když se obrázek nepodařilo získat. */
        long retry = Long.MAX_VALUE;
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        int next;
    }

    private static final Map<String, Entry> KNOWN = new HashMap<>();

    static ResourceLocation id(String name) {
        return ResourceLocation.fromNamespaceAndPath(MinceMod.MODID, "obraz/" + name);
    }

    private static Path file(String hash) {
        return Minecraft.getInstance().gameDirectory.toPath().resolve("mince_obrazy_cache").resolve(hash + ".png");
    }

    /** Textura, nebo null, dokud se obrázek stahuje. */
    static ResourceLocation get(String hash) {
        Entry entry = KNOWN.get(hash);
        if (entry != null && entry.retry > Util.getMillis()) return entry.texture;
        Entry fresh = new Entry();
        KNOWN.put(hash, fresh);
        Util.ioPool().execute(() -> {
            byte[] bytes = null;
            try {
                if (Files.exists(file(hash))) bytes = Files.readAllBytes(file(hash));
            } catch (IOException ignored) {
                // Stáhne se znovu ze serveru
            }
            if (bytes != null && PictureNet.hash(bytes).equals(hash)) decode(hash, fresh, bytes);
            else Minecraft.getInstance().execute(() -> {
                if (KNOWN.get(hash) == fresh && Minecraft.getInstance().getConnection() != null) PictureNet.toServer(new PictureNet.Ask(hash));
            });
        });
        return null;
    }

    /** Mimo hlavní vlákno: rozbalí PNG a pak ho nechá nahrát do grafické karty. */
    private static void decode(String hash, Entry entry, byte[] bytes) {
        NativeImage image;
        try {
            if (PictureNet.pngSize(bytes) == null) throw new IOException("neplatny soubor");
            image = NativeImage.read(new ByteArrayInputStream(bytes));
        } catch (IOException | RuntimeException e) {
            LogUtils.getLogger().warn("Obrazek {} nejde nacist: {}", hash, e.toString());
            Minecraft.getInstance().execute(() -> entry.retry = Util.getMillis() + 300_000);
            return;
        }
        Minecraft.getInstance().execute(() -> {
            if (KNOWN.get(hash) != entry) {
                image.close();
                return;
            }
            ResourceLocation id = id(hash);
            Minecraft.getInstance().getTextureManager().register(id, new PictureTexture(image));
            entry.texture = id;
        });
    }

    /** Obrázek, který hráč právě sám vložil, není potřeba stahovat zpátky. */
    static void remember(byte[] bytes) {
        String hash = PictureNet.hash(bytes);
        Util.ioPool().execute(() -> save(hash, bytes));
        Entry old = KNOWN.get(hash);
        if (old != null && old.texture != null) return;
        Entry entry = new Entry();
        KNOWN.put(hash, entry);
        Util.ioPool().execute(() -> decode(hash, entry, bytes));
    }

    private static void save(String hash, byte[] bytes) {
        try {
            Files.createDirectories(file(hash).getParent());
            Files.write(file(hash), bytes);
        } catch (IOException e) {
            LogUtils.getLogger().warn("Obrazek se nepodarilo ulozit na disk: {}", e.toString());
        }
    }

    @Override
    public void open(PictureNet.Open message) {
        Minecraft.getInstance().setScreen(new PictureScreen(message));
    }

    @Override
    public void part(PictureNet.Part m) {
        Entry entry = KNOWN.get(m.hash());
        if (entry == null || entry.texture != null) return;
        if (m.count() == 0 || m.index() != entry.next) {
            // Server ho nemá nebo se kousky pomíchaly, za chvíli to zkusí znovu
            entry.retry = Util.getMillis() + (m.count() == 0 ? 60_000 : 5_000);
            return;
        }
        entry.bytes.writeBytes(m.data());
        if (++entry.next < m.count()) return;
        byte[] bytes = entry.bytes.toByteArray();
        entry.bytes = new ByteArrayOutputStream();
        if (!PictureNet.hash(bytes).equals(m.hash())) {
            entry.retry = Util.getMillis() + 60_000;
            return;
        }
        Util.ioPool().execute(() -> {
            save(m.hash(), bytes);
            decode(m.hash(), entry, bytes);
        });
    }

    @SubscribeEvent
    public static void onLeave(ClientPlayerNetworkEvent.LoggingOut event) {
        KNOWN.values().forEach(e -> {
            if (e.texture != null) Minecraft.getInstance().getTextureManager().release(e.texture);
        });
        KNOWN.clear();
    }
}
