package cz.mince.client;

import cz.mince.MinceMod;
import net.minecraft.client.model.CatModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.entity.CatRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.animal.Cat;

import static cz.mince.client.FluffyDog.grow;

/** Oblejší kočka se špičatýma ušima, tlapkami a plnějším ocasem; textury zůstávají původní. */
final class FluffyCat {
    static final ModelLayerLocation LAYER = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath(MinceMod.MODID, "fluffy_cat"), "main");
    private static final float HALF = (float) Math.PI / 2;

    private FluffyCat() {}

    static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition head = root.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-2.5f, -2, -3, 5, 4, 5, grow(0.1, -0.2, 0))
                .texOffs(0, 0).addBox(-2.5f, -2, -3, 5, 4, 5, grow(-0.45, 0.2, -0.15))
                .texOffs(0, 24).addBox(-1.5f, -0.001f, -4, 3, 2, 2, grow(0, -0.1, -0.1)), PartPose.offset(0, 15, -9));
        for (int s : new int[]{-1, 1}) {
            head.addOrReplaceChild("ear" + s, CubeListBuilder.create()
                            .texOffs(s < 0 ? 0 : 6, 10).addBox(-0.5f, -1, -1, 1, 1, 2, grow(0.35, 0.15, -0.35))
                            .texOffs(s < 0 ? 0 : 6, 10).addBox(-0.5f, -1.9f, -1, 1, 1, 2, grow(0, 0.05, -0.55)),
                    PartPose.offsetAndRotation(s * 1.65f, -1.9f, 0.4f, 0, s * -0.2f, s * 0.2f));
        }
        root.addOrReplaceChild("body", CubeListBuilder.create()
                        .texOffs(20, 0).addBox(-2, 3, -8, 4, 16, 6, grow(0.35, -0.2, -0.9))
                        .texOffs(20, 0).addBox(-2, 3, -8, 4, 16, 6, grow(-0.45, 0, 0))
                        .texOffs(20, 0).addBox(-2, 3, -8, 4, 16, 6, grow(0, -0.1, -0.4)),
                PartPose.offsetAndRotation(0, 12, -10, HALF, 0, 0));
        root.addOrReplaceChild("tail1", CubeListBuilder.create().texOffs(0, 15).addBox(-0.5f, 0, 0, 1, 8, 1, grow(0.2, 0, 0.2)),
                PartPose.offsetAndRotation(0, 15, 8, 0.9f, 0, 0));
        root.addOrReplaceChild("tail2", CubeListBuilder.create()
                .texOffs(4, 15).addBox(-0.5f, 0, 0, 1, 7, 1, grow(0.3, 0.1, 0.3))
                .texOffs(4, 16).addBox(-0.5f, 0, 0, 1, 8, 1, grow(0, 0.1, 0)), PartPose.offset(0, 20, 14));
        CubeListBuilder hind = CubeListBuilder.create()
                .texOffs(8, 13).addBox(-1, 0, 1, 2, 6, 2, grow(-0.15, 0, -0.1))
                .texOffs(8, 13).addBox(-1, -1, 0.8f, 2, 4, 2, grow(0.2, 0, 0.6))
                .texOffs(8, 13).addBox(-1, 4.6f, 0.4f, 2, 1, 2, grow(0.1, 0.2, 0.3));
        root.addOrReplaceChild("left_hind_leg", hind, PartPose.offset(1.1f, 18, 5));
        root.addOrReplaceChild("right_hind_leg", hind, PartPose.offset(-1.1f, 18, 5));
        CubeListBuilder front = CubeListBuilder.create()
                .texOffs(40, 0).addBox(-1, 0, 0, 2, 10, 2, grow(-0.15, 0, -0.1))
                .texOffs(40, 0).addBox(-1, 8.5f, -0.6f, 2, 1, 2, grow(0.1, 0.25, 0.3));
        root.addOrReplaceChild("left_front_leg", front, PartPose.offset(1.2f, 14.1f, -5));
        root.addOrReplaceChild("right_front_leg", front, PartPose.offset(-1.2f, 14.1f, -5));
        return LayerDefinition.create(mesh, 64, 32);
    }

    static final class Model extends CatModel<Cat> {
        Model(ModelPart root) {
            super(root);
        }

        @Override
        public void setupAnim(Cat cat, float walk, float speed, float bob, float yaw, float pitch) {
            super.setupAnim(cat, walk, speed, bob, yaw, pitch);
            body.yRot = 0;
            tail1.yRot = tail2.yRot = 0;
            tail1.x = tail2.x = 0;
            head.x = 0;
            if (cat.getLieDownAmount(1) <= 0) head.zRot = 0;
            if (!FluffyDog.curled(cat)) return;
            // schoulená jako bochník, ocas podél těla
            float breath = (float) Math.sin(cat.tickCount * 0.08f) * 0.1f;
            body.setPos(0, 18.6f - breath, -10);
            body.xRot = HALF;
            head.setPos(0.4f, 21, -8);
            head.setRotation(0.25f, 0.5f, 0.1f);
            for (ModelPart leg : new ModelPart[]{leftFrontLeg, rightFrontLeg}) {
                leg.xRot = -HALF;
                leg.y = 23.2f;
                leg.z = 1;
            }
            for (ModelPart leg : new ModelPart[]{leftHindLeg, rightHindLeg}) {
                leg.xRot = -HALF;
                leg.y = 24.5f;
                leg.z = 7;
            }
            tail1.setPos(0.5f, 22.5f, 7.5f);
            tail1.setRotation(HALF, 1.35f, 0);
            tail2.setPos(8, 22.5f, 9);
            tail2.setRotation(HALF, 2.9f, 0);
        }
    }

    static final class Renderer extends CatRenderer {
        Renderer(EntityRendererProvider.Context context) {
            super(context);
            model = new Model(context.bakeLayer(LAYER));
        }
    }
}
