package cz.survival.client;

import com.mojang.blaze3d.vertex.PoseStack;
import cz.survival.Content;
import cz.survival.camp.ZiplineSeat;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;

/** Kladka nad hlavou jezdce. */
final class SeatRenderer extends EntityRenderer<ZiplineSeat> {
    private final ItemRenderer items;

    SeatRenderer(EntityRendererProvider.Context c) {
        super(c);
        items = c.getItemRenderer();
    }

    @Override
    public void render(ZiplineSeat seat, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        pose.pushPose();
        pose.translate(0, ZiplineSeat.HANG - 0.12, 0);
        pose.mulPose(entityRenderDispatcher.cameraOrientation());
        pose.scale(0.8f, 0.8f, 0.8f);
        items.renderStatic(Content.PULLEY.get().getDefaultInstance(), ItemDisplayContext.FIXED, light, OverlayTexture.NO_OVERLAY, pose, buffers, seat.level(), 0);
        pose.popPose();
    }

    @Override
    public ResourceLocation getTextureLocation(ZiplineSeat seat) {
        return TextureAtlas.LOCATION_BLOCKS;
    }
}
