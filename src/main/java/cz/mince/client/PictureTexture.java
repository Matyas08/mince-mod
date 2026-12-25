package cz.mince.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.platform.TextureUtil;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.Mth;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

/** Obrázek nahraný do grafické karty. Fotky se vyhlazují, malé kostičkované obrázky zůstanou ostré. */
final class PictureTexture extends AbstractTexture {
    private final boolean smooth;
    final int width, height;

    /** Obrázek po nahrání uvolní. */
    PictureTexture(NativeImage image) {
        try (image) {
            width = image.getWidth();
            height = image.getHeight();
            smooth = Math.max(width, height) > 128;
            TextureUtil.prepareImage(getId(), Math.min(4, Mth.log2(Math.min(width, height))), width, height);
            image.upload(0, 0, 0, false);
            bind();
            GL30.glGenerateMipmap(GL11.GL_TEXTURE_2D);
            setFilter(smooth, true);
        }
    }

    @Override
    public void setFilter(boolean blur, boolean mipmap) {
        super.setFilter(smooth, true);
    }

    @Override
    public void load(ResourceManager manager) {}

    @Override
    public void close() {
        releaseId();
    }
}
