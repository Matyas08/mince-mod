package cz.mince.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import cz.mince.furniture.DisplayBlock;
import cz.mince.furniture.DisplayBlockEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/** Předmět se nad podstavcem pomalu otáčí, ve sklenici leží podle množství na hromádce. */
final class DisplayRenderer implements BlockEntityRenderer<DisplayBlockEntity> {
    private final ItemRenderer items;

    DisplayRenderer(BlockEntityRendererProvider.Context context) {
        items = context.getItemRenderer();
    }

    @Override
    public void render(DisplayBlockEntity be, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        ItemStack item = be.item();
        if (item.isEmpty() || be.getLevel() == null) return;
        if (be.getBlockState().getBlock() instanceof DisplayBlock block && block.jar) {
            int copies = 1 + Math.min(7, item.getCount() * 7 / item.getMaxStackSize());
            for (int i = 0; i < copies; i++) {
                pose.pushPose();
                pose.translate(0.5 + 0.06 * Math.cos(i * 2.4), 0.11 + i * 0.075, 0.5 + 0.06 * Math.sin(i * 2.4));
                pose.mulPose(Axis.YP.rotationDegrees(i * 137));
                pose.mulPose(Axis.XP.rotationDegrees(82));
                pose.scale(0.42f, 0.42f, 0.42f);
                items.renderStatic(item, ItemDisplayContext.FIXED, light, overlay, pose, buffers, be.getLevel(), i);
                pose.popPose();
            }
            return;
        }
        float time = (be.getLevel().getGameTime() % 36000) + partial;
        pose.pushPose();
        pose.translate(0.5, 1.22 + Math.sin(time * 0.06) * 0.04, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(time * 1.5f));
        pose.scale(0.62f, 0.62f, 0.62f);
        items.renderStatic(item, ItemDisplayContext.FIXED, light, overlay, pose, buffers, be.getLevel(), 0);
        pose.popPose();
    }
}
