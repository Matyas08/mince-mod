package cz.mince.client;

import com.mojang.blaze3d.vertex.PoseStack;
import cz.mince.MinceMod;
import cz.mince.town.Guard;
import net.minecraft.client.model.ArmedModel;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;

/** Strážce má stejné tělo jako lidé z města, jen se umí ohnat mečem a natáhnout luk. */
final class GuardRenderer extends MobRenderer<Guard, GuardRenderer.Model> {
    private static final ResourceLocation[] SKINS = new ResourceLocation[Guard.LOOKS];

    static {
        for (int i = 0; i < SKINS.length; i++) SKINS[i] = ResourceLocation.fromNamespaceAndPath(MinceMod.MODID, "textures/entity/guard/" + i + ".png");
    }

    GuardRenderer(EntityRendererProvider.Context context) {
        super(context, new Model(context.bakeLayer(TownspersonRenderer.LAYER)), 0.5f);
        addLayer(new ItemInHandLayer<>(this, context.getItemInHandRenderer()));
    }

    @Override
    public ResourceLocation getTextureLocation(Guard who) {
        return SKINS[who.look()];
    }

    static final class Model extends HierarchicalModel<Guard> implements ArmedModel {
        private final ModelPart root, hips, body, head;
        private final ModelPart[] arm = new ModelPart[2], forearm = new ModelPart[2], leg = new ModelPart[2], shin = new ModelPart[2];

        Model(ModelPart root) {
            this.root = root;
            hips = root.getChild("hips");
            body = hips.getChild("body");
            head = body.getChild("head");
            for (int i = 0; i < 2; i++) {
                String side = i == 0 ? "right" : "left";
                arm[i] = body.getChild(side + "_arm");
                forearm[i] = arm[i].getChild(side + "_forearm");
                leg[i] = hips.getChild(side + "_leg");
                shin[i] = leg[i].getChild(side + "_shin");
            }
        }

        @Override
        public ModelPart root() {
            return root;
        }

        @Override
        public void setupAnim(Guard who, float swing, float amount, float age, float yaw, float pitch) {
            root.getAllParts().forEach(ModelPart::resetPose);
            float walk = Math.min(1, amount * 2), step = swing * 0.68f, idle = 1 - walk, breath = Mth.sin(age * 0.07f + who.getId() % 20);
            for (int i = 0; i < 2; i++) {
                float phase = step + (i == 0 ? 0 : Mth.PI), side = i == 0 ? -1 : 1, forward = Mth.cos(phase), lift = Math.max(0, Mth.cos(phase + 1.35f));
                leg[i].xRot = walk * (forward * 0.7f - lift * 0.4f);
                shin[i].xRot = walk * (0.08f + lift * 1.15f);
                arm[i].xRot = walk * -forward * 0.6f + idle * breath * 0.03f;
                arm[i].zRot = -side * (0.08f + idle * breath * 0.015f);
                forearm[i].xRot = -0.25f - walk * 0.35f;
            }
            hips.y += walk * (0.7f - Math.abs(Mth.sin(step)) * 0.9f);
            body.yRot = walk * Mth.cos(step) * 0.1f;
            body.xRot = walk * 0.06f;
            head.yRot = yaw * Mth.DEG_TO_RAD - body.yRot;
            head.xRot = pitch * Mth.DEG_TO_RAD - body.xRot;

            if (!who.isAggressive()) return;
            if (who.isArcher()) {
                // Luk v pravé ruce míří dopředu, levá natahuje tětivu
                arm[0].xRot = head.xRot - 1.55f;
                arm[0].yRot = head.yRot - 0.1f;
                arm[0].zRot = 0;
                forearm[0].xRot = -0.02f;
                arm[1].xRot = head.xRot - 1.45f;
                arm[1].yRot = head.yRot + 0.55f;
                arm[1].zRot = 0;
                forearm[1].xRot = -0.5f;
                return;
            }
            arm[0].xRot = -1.1f + breath * 0.05f;
            forearm[0].xRot = -0.6f;
            arm[1].xRot = -0.75f;
            arm[1].yRot = 0.35f;
            forearm[1].xRot = -0.9f;
            if (attackTime > 0) {
                float t = 1 - attackTime, hit = Mth.sin((1 - t * t * t) * Mth.PI);
                body.yRot = Mth.sin(Mth.sqrt(attackTime) * Mth.TWO_PI) * 0.25f;
                arm[0].xRot = -1.1f - hit * 1.1f + attackTime * 0.9f;
                forearm[0].xRot = -0.6f + hit * 0.4f;
            }
        }

        @Override
        public void translateToHand(HumanoidArm side, PoseStack pose) {
            int i = side == HumanoidArm.RIGHT ? 0 : 1;
            hips.translateAndRotate(pose);
            body.translateAndRotate(pose);
            arm[i].translateAndRotate(pose);
            forearm[i].translateAndRotate(pose);
            pose.translate(0, -0.27f, 0);
        }
    }
}
