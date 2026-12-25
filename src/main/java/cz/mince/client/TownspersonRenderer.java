package cz.mince.client;

import com.mojang.blaze3d.vertex.PoseStack;
import cz.mince.MinceMod;
import cz.mince.town.Townsperson;
import net.minecraft.client.model.ArmedModel;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;

/** Obyvatel města s klouby v kolenou a loktech, aby chůze vypadala jako chůze. */
final class TownspersonRenderer extends MobRenderer<Townsperson, TownspersonRenderer.Model> {
    static final ModelLayerLocation LAYER = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath(MinceMod.MODID, "townsperson"), "main");
    private static final ResourceLocation[] SKINS = new ResourceLocation[Townsperson.LOOKS];

    static {
        for (int i = 0; i < SKINS.length; i++) SKINS[i] = ResourceLocation.fromNamespaceAndPath(MinceMod.MODID, "textures/entity/townsperson/" + i + ".png");
    }

    TownspersonRenderer(EntityRendererProvider.Context context) {
        super(context, new Model(context.bakeLayer(LAYER)), 0.45f);
        addLayer(new ItemInHandLayer<>(this, context.getItemInHandRenderer()));
    }

    @Override
    public ResourceLocation getTextureLocation(Townsperson who) {
        return SKINS[who.look()];
    }

    static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        // Kyčle nesou trup i nohy, takže se celé tělo může houpat
        PartDefinition hips = mesh.getRoot().addOrReplaceChild("hips", CubeListBuilder.create(), PartPose.offset(0, 12, 0));
        PartDefinition body = hips.addOrReplaceChild("body", CubeListBuilder.create().texOffs(16, 20).addBox(-4, -12, -3, 8, 12, 6), PartPose.ZERO);
        body.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-4, -10, -4, 8, 10, 8)
                .texOffs(24, 0).addBox(-1, -3, -6, 2, 4, 2)
                .texOffs(32, 0).addBox(-4, -10, -4, 8, 10, 8, new CubeDeformation(0.45f)), PartPose.offset(0, -12, 0));
        for (int s : new int[]{-1, 1}) {
            String side = s < 0 ? "right" : "left";
            PartDefinition arm = body.addOrReplaceChild(side + "_arm", CubeListBuilder.create().mirror(s > 0)
                    .texOffs(44, 20).addBox(-2, -1.5f, -2, 4, 7, 4, new CubeDeformation(0.02f)), PartPose.offset(s * 5.9f, -10, 0));
            arm.addOrReplaceChild(side + "_forearm", CubeListBuilder.create().mirror(s > 0)
                    .texOffs(44, 32).addBox(-2, 0, -2, 4, 6, 4), PartPose.offset(0, 4, 0));
            PartDefinition leg = hips.addOrReplaceChild(side + "_leg", CubeListBuilder.create().mirror(s > 0)
                    .texOffs(0, 20).addBox(-2, 0, -2, 4, 7, 4, new CubeDeformation(0.02f)), PartPose.offset(s * 2, 0, 0));
            leg.addOrReplaceChild(side + "_shin", CubeListBuilder.create().mirror(s > 0)
                    .texOffs(0, 32).addBox(-2, 0, -2, 4, 6, 4), PartPose.offset(0, 6, 0));
        }
        return LayerDefinition.create(mesh, 64, 64);
    }

    static final class Model extends HierarchicalModel<Townsperson> implements ArmedModel {
        private final ModelPart root, hips, body, head;
        private final ModelPart[] arm = new ModelPart[2], forearm = new ModelPart[2], leg = new ModelPart[2], shin = new ModelPart[2];
        private float partial;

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
        public void prepareMobModel(Townsperson who, float swing, float amount, float partial) {
            this.partial = partial;
        }

        @Override
        public void setupAnim(Townsperson who, float swing, float amount, float age, float yaw, float pitch) {
            root.getAllParts().forEach(ModelPart::resetPose);
            float own = who.getId() % 20;
            // Dítě drobí rychlejšími kroky, starý pán šourá
            boolean old = who.look() == 6;
            float walk = Math.min(1, amount * (old ? 1.7f : 2.7f)), step = swing * (who.isKid() ? 0.62f : 0.72f);
            float idle = 1 - walk, breath = Mth.sin(age * 0.07f + own);

            for (int i = 0; i < 2; i++) {
                float phase = step + (i == 0 ? 0 : Mth.PI), side = i == 0 ? -1 : 1;
                float forward = Mth.cos(phase);
                // Koleno se ohne, když jde noha dopředu, a při došlápnutí se narovná
                float lift = Math.max(0, Mth.cos(phase + 1.35f));
                leg[i].xRot = walk * (forward * 0.7f - lift * 0.4f);
                shin[i].xRot = walk * (0.08f + lift * (old ? 0.5f : 1.15f));
                arm[i].xRot = walk * (-forward * 0.72f) + idle * breath * 0.03f;
                arm[i].zRot = -side * (0.06f + idle * (0.03f + breath * 0.015f));
                forearm[i].xRot = -0.18f - walk * (0.35f + Math.max(0, forward) * 0.15f);
            }
            // Dvakrát za krok se tělo zhoupne nahoru a dolů, ramena jdou proti nohám
            hips.y += walk * (0.7f - Math.abs(Mth.sin(step)) * 0.9f);
            hips.x += walk * Mth.sin(step) * 0.35f + idle * Mth.sin(age * 0.025f + own) * 0.25f;
            hips.zRot = walk * Mth.sin(step) * 0.035f;
            body.yRot = walk * Mth.cos(step) * 0.13f;
            body.xRot = walk * 0.05f + (old ? 0.22f : 0) + idle * breath * 0.012f;
            body.zRot = -hips.zRot * 1.6f;

            head.yRot = yaw * Mth.DEG_TO_RAD - body.yRot;
            head.xRot = pitch * Mth.DEG_TO_RAD - body.xRot + walk * Mth.cos(step * 2) * 0.03f;
            head.zRot = idle * Mth.sin(age * 0.03f + own * 2) * 0.05f;
            float grow = who.isKid() ? 1.3f : 1;
            head.xScale = head.yScale = head.zScale = grow;

            float g = Mth.lerp(partial, who.gestureOld, who.gesture);
            g = g * g * (3 - 2 * g);
            if (g <= 0) return;
            switch (who.shownGesture) {
                case Townsperson.WAVE -> {
                    arm[1].xRot = Mth.lerp(g, arm[1].xRot, -0.3f);
                    arm[1].zRot = Mth.lerp(g, arm[1].zRot, -2.35f);
                    forearm[1].xRot = Mth.lerp(g, forearm[1].xRot, -0.15f);
                    forearm[1].zRot = g * (-0.25f + Mth.sin(age * 0.55f) * 0.5f);
                    head.zRot += g * 0.1f;
                }
                case Townsperson.TALK -> {
                    for (int i = 0; i < 2; i++) {
                        float beat = Mth.sin(age * 0.21f + own + i * 1.9f);
                        arm[i].xRot = Mth.lerp(g, arm[i].xRot, -0.45f + beat * 0.25f);
                        forearm[i].xRot = Mth.lerp(g, forearm[i].xRot, -1.05f + Mth.sin(age * 0.33f + i * 2.3f) * 0.4f);
                    }
                    head.xRot += g * Mth.sin(age * 0.3f) * 0.07f;
                }
                case Townsperson.LAUGH -> {
                    float shake = Mth.sin(age * 1.3f);
                    for (int i = 0; i < 2; i++) {
                        arm[i].xRot = Mth.lerp(g, arm[i].xRot, -0.55f);
                        arm[i].yRot = g * (i == 0 ? -0.45f : 0.45f);
                        forearm[i].xRot = Mth.lerp(g, forearm[i].xRot, -1.5f);
                    }
                    body.xRot -= g * (0.12f + shake * 0.03f);
                    body.y += g * shake * 0.18f;
                    head.xRot -= g * 0.25f;
                }
                default -> {}
            }
        }

        @Override
        public void translateToHand(HumanoidArm side, PoseStack pose) {
            int i = side == HumanoidArm.RIGHT ? 0 : 1;
            hips.translateAndRotate(pose);
            body.translateAndRotate(pose);
            arm[i].translateAndRotate(pose);
            forearm[i].translateAndRotate(pose);
            pose.translate(0, -0.27f, 0); // vrstva s předmětem počítá s delší rukou
        }
    }
}
