package cz.mince.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.logging.LogUtils;
import cz.mince.picture.PictureBlockEntity;
import cz.mince.picture.PictureNet;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.util.tinyfd.TinyFileDialogs;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.nio.file.Path;
import java.util.List;

/** Nastavení obrazu: výběr fotky z počítače (nebo přetažení myší), velikost a rám. */
final class PictureScreen extends Screen {
    private static final int WIDTH = 230;
    private static final ResourceLocation PREVIEW = PictureStore.id("nahled");

    private final PictureNet.Open picture;
    private int size;
    private boolean frame;
    private byte[] chosen;
    private PictureTexture preview;
    private Component status = Component.translatable("mince.picture.hint");
    private boolean busy, closed;
    private Button smaller, bigger, choose, done;

    PictureScreen(PictureNet.Open picture) {
        super(Component.translatable("block.mince.picture"));
        this.picture = picture;
        size = picture.size();
        frame = picture.frame();
    }

    @Override
    protected void init() {
        int x = (width - WIDTH) / 2, y = height / 2 + 26;
        choose = addRenderableWidget(Button.builder(Component.translatable("mince.picture.choose"), b -> choose()).bounds(x, y, WIDTH, 20).build());
        smaller = addRenderableWidget(Button.builder(Component.literal("-"), b -> resize(-1)).bounds(x, y + 24, 20, 20).build());
        bigger = addRenderableWidget(Button.builder(Component.literal("+"), b -> resize(1)).bounds(x + 92, y + 24, 20, 20).build());
        addRenderableWidget(Button.builder(frameText(), b -> {
            frame = !frame;
            b.setMessage(frameText());
        }).bounds(x + 118, y + 24, WIDTH - 118, 20).build());
        done = addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> finish()).bounds(x, y + 48, WIDTH / 2 - 2, 20).build());
        addRenderableWidget(Button.builder(CommonComponents.GUI_CANCEL, b -> onClose()).bounds(x + WIDTH / 2 + 2, y + 48, WIDTH / 2 - 2, 20).build());
        refresh();
    }

    private Component frameText() {
        return Component.translatable(frame ? "mince.picture.frame_on" : "mince.picture.frame_off");
    }

    private void resize(int by) {
        size = Math.clamp(size + by, 1, PictureBlockEntity.MAX_SIZE);
        refresh();
    }

    private void refresh() {
        smaller.active = size > 1;
        bigger.active = size < PictureBlockEntity.MAX_SIZE;
        choose.active = done.active = !busy;
    }

    /** Okno pro výběr souboru by zastavilo hru, proto běží stranou (na Macu to jinak než z hlavního vlákna nejde). */
    private void choose() {
        busy = true;
        refresh();
        Runnable dialog = () -> {
            String path = null;
            try (MemoryStack stack = MemoryStack.stackPush()) {
                PointerBuffer filters = stack.mallocPointer(3);
                for (String s : new String[]{"*.png", "*.jpg", "*.jpeg"}) filters.put(stack.UTF8(s));
                filters.flip();
                path = TinyFileDialogs.tinyfd_openFileDialog("Vyber fotku", null, filters, "PNG, JPG", false);
            } catch (Throwable e) {
                LogUtils.getLogger().warn("Okno pro vyber souboru nejde otevrit", e);
            }
            String result = path;
            minecraft().execute(() -> {
                busy = false;
                if (closed) return;
                refresh();
                if (result != null) use(new File(result));
            });
        };
        if (Util.getPlatform() == Util.OS.OSX) dialog.run();
        else {
            Thread thread = new Thread(dialog, "Mince vyber souboru");
            thread.setDaemon(true);
            thread.start();
        }
    }

    private static Minecraft minecraft() {
        return Minecraft.getInstance();
    }

    @Override
    public void onFilesDrop(List<Path> files) {
        if (!busy && !files.isEmpty()) use(files.getFirst().toFile());
    }

    private void use(File file) {
        busy = true;
        status = Component.translatable("mince.picture.loading");
        refresh();
        Util.ioPool().execute(() -> {
            byte[] bytes = null;
            NativeImage image = null;
            try {
                bytes = PictureFile.prepare(file);
                image = NativeImage.read(new ByteArrayInputStream(bytes));
            } catch (Exception | OutOfMemoryError e) {
                LogUtils.getLogger().warn("Obrazek se nepodarilo nacist: {}", e.toString());
            }
            byte[] ready = bytes;
            NativeImage shown = image;
            minecraft().execute(() -> {
                busy = false;
                if (closed) {
                    if (shown != null) shown.close();
                    return;
                }
                if (shown == null) status = Component.translatable("mince.picture.bad");
                else {
                    dropPreview();
                    preview = new PictureTexture(shown);
                    minecraft().getTextureManager().register(PREVIEW, preview);
                    chosen = ready;
                    status = Component.literal(file.getName());
                }
                refresh();
            });
        });
    }

    private void dropPreview() {
        if (preview != null) minecraft().getTextureManager().release(PREVIEW);
        preview = null;
    }

    private void finish() {
        if (chosen != null) {
            PictureStore.remember(chosen);
            int parts = PictureNet.parts(chosen);
            for (int i = 0; i < parts; i++) PictureNet.toServer(new PictureNet.Upload(picture.pos(), i, parts, PictureNet.slice(chosen, i)));
        }
        PictureNet.toServer(new PictureNet.Look(picture.pos(), size, frame));
        onClose();
    }

    @Override
    public void removed() {
        closed = true;
        dropPreview();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        super.render(g, mouseX, mouseY, partial);
        int middle = width / 2, y = height / 2 + 26;
        g.drawCenteredString(font, title, middle, y - 146, 0xFFFFFF);
        g.drawCenteredString(font, font.substrByWidth(status, WIDTH + 60).getString(), middle, y - 14, 0xE0C080);
        g.drawCenteredString(font, Component.translatable("mince.picture.size", size), (width - WIDTH) / 2 + 56, y + 30, 0xFFFFFF);
        // náhled
        int box = 108, top = y - 130, w = box, h = box;
        ResourceLocation texture = PictureRenderer.EMPTY;
        if (preview != null) {
            texture = PREVIEW;
            w = box * preview.width / Math.max(preview.width, preview.height);
            h = box * preview.height / Math.max(preview.width, preview.height);
        } else if (!picture.hash().isEmpty()) {
            ResourceLocation current = PictureStore.get(picture.hash());
            if (current != null && minecraft().getTextureManager().getTexture(current) instanceof PictureTexture t) {
                texture = current;
                w = box * t.width / Math.max(t.width, t.height);
                h = box * t.height / Math.max(t.width, t.height);
            }
        }
        w = Math.max(1, w);
        h = Math.max(1, h);
        int left = middle - w / 2, up = top + (box - h) / 2;
        if (frame) g.fill(left - 4, up - 4, left + w + 4, up + h + 4, 0xFF6B4524);
        g.blit(texture, left, up, w, h, 0, 0, 1, 1, 1, 1);
    }
}
