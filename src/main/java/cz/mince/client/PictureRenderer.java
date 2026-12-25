package cz.mince.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import cz.mince.MinceMod;
import cz.mince.picture.PictureBlock;
import cz.mince.picture.PictureBlockEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

/** Fotka přes celou velikost obrazu a kolem ní dřevěný rám; střed je vždy na bloku, který hráč položil. */
final class PictureRenderer implements BlockEntityRenderer<PictureBlockEntity> {
    static final ResourceLocation EMPTY = ResourceLocation.fromNamespaceAndPath(MinceMod.MODID, "textures/block/picture_empty.png");
    private static final ResourceLocation FRAME = ResourceLocation.fromNamespaceAndPath(MinceMod.MODID, "textures/block/picture_frame.png");
    private static final float BAR = 0.09f, DEPTH = 0.085f, PHOTO = 0.045f;

    PictureRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public void render(PictureBlockEntity be, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        ResourceLocation photo = be.hash().isEmpty() ? EMPTY : PictureStore.get(be.hash());
        float w = be.wide() / 2, h = be.high() / 2;
        pose.pushPose();
        pose.translate(0.5, 0.5, 0.5);
        // Po otočení míří obraz na +z a zeď je v z = -0.5
        pose.mulPose(Axis.YP.rotationDegrees(-be.getBlockState().getValue(PictureBlock.FACING).toYRot()));
        pose.translate(0, 0, -0.5);
        float inside = be.frame() ? BAR : 0;
        quad(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(photo == null ? EMPTY : photo)), light, -w + inside, -h + inside, w - inside, h - inside, PHOTO);
        VertexConsumer wood = buffers.getBuffer(RenderType.entityCutoutNoCull(FRAME));
        if (be.frame()) {
            box(pose, wood, light, -w, h - BAR, w, h, DEPTH);
            box(pose, wood, light, -w, -h, w, -h + BAR, DEPTH);
            box(pose, wood, light, -w, -h + BAR, -w + BAR, h - BAR, DEPTH);
            box(pose, wood, light, w - BAR, -h + BAR, w, h - BAR, DEPTH);
        } else {
            sides(pose, wood, light, -w, -h, w, h, PHOTO);
        }
        pose.popPose();
    }

    private static void vertex(PoseStack.Pose p, VertexConsumer v, int light, float x, float y, float z, float u, float t, float nx, float ny, float nz) {
        v.addVertex(p, x, y, z).setColor(255, 255, 255, 255).setUv(u, t).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, nx, ny, nz);
    }

    /** Přední plocha s celým obrázkem. */
    private static void quad(PoseStack pose, VertexConsumer v, int light, float x0, float y0, float x1, float y1, float z) {
        PoseStack.Pose p = pose.last();
        vertex(p, v, light, x0, y0, z, 0, 1, 0, 0, 1);
        vertex(p, v, light, x1, y0, z, 1, 1, 0, 0, 1);
        vertex(p, v, light, x1, y1, z, 1, 0, 0, 0, 1);
        vertex(p, v, light, x0, y1, z, 0, 0, 0, 0, 1);
    }

    /** Lišta rámu; dřevo se po délce opakuje. */
    private static void box(PoseStack pose, VertexConsumer v, int light, float x0, float y0, float x1, float y1, float z) {
        PoseStack.Pose p = pose.last();
        boolean flat = x1 - x0 > y1 - y0;
        float length = flat ? x1 - x0 : y1 - y0, a = 0, b = BAR * 4;
        if (flat) {
            vertex(p, v, light, x0, y0, z, 0, b, 0, 0, 1);
            vertex(p, v, light, x1, y0, z, length, b, 0, 0, 1);
            vertex(p, v, light, x1, y1, z, length, a, 0, 0, 1);
            vertex(p, v, light, x0, y1, z, 0, a, 0, 0, 1);
        } else {
            vertex(p, v, light, x0, y0, z, 0, a, 0, 0, 1);
            vertex(p, v, light, x1, y0, z, 0, b, 0, 0, 1);
            vertex(p, v, light, x1, y1, z, length, b, 0, 0, 1);
            vertex(p, v, light, x0, y1, z, length, a, 0, 0, 1);
        }
        sides(pose, v, light, x0, y0, x1, y1, z);
    }

    private static void sides(PoseStack pose, VertexConsumer v, int light, float x0, float y0, float x1, float y1, float z) {
        PoseStack.Pose p = pose.last();
        float w = x1 - x0, h = y1 - y0, d = z * 3;
        vertex(p, v, light, x0, y1, z, 0, 0, 0, 1, 0);
        vertex(p, v, light, x1, y1, z, w, 0, 0, 1, 0);
        vertex(p, v, light, x1, y1, 0, w, d, 0, 1, 0);
        vertex(p, v, light, x0, y1, 0, 0, d, 0, 1, 0);
        vertex(p, v, light, x0, y0, 0, 0, 0, 0, -1, 0);
        vertex(p, v, light, x1, y0, 0, w, 0, 0, -1, 0);
        vertex(p, v, light, x1, y0, z, w, d, 0, -1, 0);
        vertex(p, v, light, x0, y0, z, 0, d, 0, -1, 0);
        vertex(p, v, light, x0, y0, 0, 0, 0, -1, 0, 0);
        vertex(p, v, light, x0, y0, z, 0, d, -1, 0, 0);
        vertex(p, v, light, x0, y1, z, h, d, -1, 0, 0);
        vertex(p, v, light, x0, y1, 0, h, 0, -1, 0, 0);
        vertex(p, v, light, x1, y0, z, 0, 0, 1, 0, 0);
        vertex(p, v, light, x1, y0, 0, 0, d, 1, 0, 0);
        vertex(p, v, light, x1, y1, 0, h, d, 1, 0, 0);
        vertex(p, v, light, x1, y1, z, h, 0, 1, 0, 0);
    }

    @Override
    public boolean shouldRenderOffScreen(PictureBlockEntity be) {
        return true;
    }

    @Override
    public int getViewDistance() {
        return 96;
    }
}
