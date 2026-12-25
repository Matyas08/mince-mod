package cz.survival.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import cz.survival.camp.ZiplinePostBlock;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/** Napnuté lano mezi sloupy. Kreslí ho jen jeden z obou konců. */
final class RopeRenderer implements BlockEntityRenderer<ZiplinePostBlock.Post> {
    RopeRenderer(BlockEntityRendererProvider.Context c) {}

    @Override
    public void render(ZiplinePostBlock.Post post, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        BlockPos here = post.getBlockPos();
        if (post.other == null || here.compareTo(post.other) > 0 || post.getLevel() == null) return;
        Vec3 a = ZiplinePostBlock.knot(here), b = ZiplinePostBlock.knot(post.other);
        Vec3 side = b.subtract(a).multiply(1, 0, 1).normalize().yRot((float) Math.PI / 2).scale(0.05);
        VertexConsumer out = buffers.getBuffer(RenderType.leash());
        pose.pushPose();
        pose.translate(-here.getX(), -here.getY(), -here.getZ());
        Matrix4f m = pose.last().pose();
        int n = Math.max(12, (int) (a.distanceTo(b) * 1.5));
        // Dva zkřížené pásy vypadají ze všech stran jako kulaté lano
        for (int band = 0; band < 2; band++) {
            Vec3 w = band == 0 ? side : new Vec3(0, 0.05, 0);
            for (int i = 0; i <= n; i++) {
                Vec3 p = ZiplinePostBlock.point(a, b, (double) i / n);
                int lit = LevelRenderer.getLightColor(post.getLevel(), BlockPos.containing(p));
                float k = i % 2 == 0 ? 1 : 0.78f;
                if (i == 0) vertex(out, m, p.add(w), k, lit);
                vertex(out, m, p.add(w), k, lit);
                vertex(out, m, p.subtract(w), k, lit);
                if (i == n) vertex(out, m, p.subtract(w), k, lit);
            }
        }
        pose.popPose();
    }

    private static void vertex(VertexConsumer out, Matrix4f m, Vec3 p, float k, int light) {
        out.addVertex(m, (float) p.x, (float) p.y, (float) p.z).setColor(0.72f * k, 0.56f * k, 0.34f * k, 1).setLight(light);
    }

    @Override
    public boolean shouldRenderOffScreen(ZiplinePostBlock.Post post) {
        return true;
    }

    @Override
    public int getViewDistance() {
        return 160;
    }
}
