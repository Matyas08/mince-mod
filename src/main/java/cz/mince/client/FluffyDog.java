package cz.mince.client;

import cz.mince.MinceMod;
import cz.mince.pets.PetBedBlock;
import net.minecraft.client.model.WolfModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.WolfRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.animal.Wolf;

/**
 * Chlupatější pes. Používá původní textury (místa na nich se jen opakují), takže fungují všechna plemena,
 * obojky, brnění i jiné balíčky textur.
 */
final class FluffyDog {
    static final ModelLayerLocation LAYER = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath(MinceMod.MODID, "fluffy_dog"), "main");
    private static final float HALF = (float) Math.PI / 2;

    private FluffyDog() {}

    static CubeDeformation grow(double x, double y, double z) {
        return new CubeDeformation((float) x, (float) y, (float) z);
    }

    static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition head = root.addOrReplaceChild("head", CubeListBuilder.create(), PartPose.offset(-1, 13.5f, -7));
        PartDefinition real = head.addOrReplaceChild("real_head", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-2, -3, -2, 6, 6, 4, grow(0, -0.25, 0))
                .texOffs(0, 0).addBox(-2, -3, -2, 6, 6, 4, grow(-0.5, 0.2, -0.2))
                // čenich ve dvou stupních a brada
                .texOffs(0, 10).addBox(-0.5f, -0.001f, -5, 3, 3, 4, grow(-0.1, -0.35, 0))
                .texOffs(0, 10).addBox(-0.5f, -0.001f, -5, 3, 3, 4, grow(0.25, -0.75, -0.9)), PartPose.ZERO);
        // licousy
        for (int s : new int[]{-1, 1}) {
            real.addOrReplaceChild("cheek" + s, CubeListBuilder.create().texOffs(18, 14).addBox(-0.5f, -1.6f, -1, 1, 4, 3, grow(0.1, 0, 0)),
                    PartPose.offsetAndRotation(1 + s * 3.1f, 0.6f, 0.6f, 0.15f, s * 0.35f, s * -0.22f));
            // špičaté uši
            real.addOrReplaceChild("ear" + s, CubeListBuilder.create()
                            .texOffs(16, 14).addBox(-1, -2, 0, 2, 2, 1, grow(0.15, 0.1, 0.1))
                            .texOffs(16, 14).addBox(-1, -3.1f, 0, 2, 2, 1, grow(-0.35, 0, -0.1)),
                    PartPose.offsetAndRotation(1 + s * 2.05f, -2.7f, 0.2f, -0.1f, s * -0.15f, s * 0.16f));
        }
        root.addOrReplaceChild("body", CubeListBuilder.create()
                        .texOffs(18, 14).addBox(-3, -2, -3, 6, 9, 6, grow(0, 0, -0.7))
                        .texOffs(18, 14).addBox(-3, -2, -3, 6, 9, 6, grow(-0.7, 0.15, 0))
                        .texOffs(18, 14).addBox(-3, -2, -3, 6, 9, 6, grow(-0.35, 0.05, -0.35)),
                PartPose.offsetAndRotation(0, 14, 2, HALF, 0, 0));
        PartDefinition upper = root.addOrReplaceChild("upper_body", CubeListBuilder.create()
                        .texOffs(21, 0).addBox(-3, -3, -3, 8, 6, 7, grow(0.1, 0, -0.9))
                        .texOffs(21, 0).addBox(-3, -3, -3, 8, 6, 7, grow(-0.9, 0.1, 0.1))
                        .texOffs(21, 0).addBox(-3, -3, -3, 8, 6, 7, grow(-0.35, 0.2, -0.35)),
                PartPose.offsetAndRotation(-1, 14, -3, HALF, 0, 0));
        // náprsenka
        upper.addOrReplaceChild("chest", CubeListBuilder.create().texOffs(18, 14).addBox(-2, -2, -1, 4, 4, 2, grow(0.2, 0, 0)),
                PartPose.offsetAndRotation(1, -2.6f, -2.2f, 0.55f, 0, 0));
        CubeListBuilder front = CubeListBuilder.create()
                .texOffs(0, 18).addBox(0, 0, -1, 2, 8, 2, grow(-0.05, 0, -0.05))
                .texOffs(0, 18).addBox(0, 0, -1, 2, 3, 2, grow(0.3, 0.2, 0.35))
                .texOffs(0, 18).addBox(0, 6, -1.5f, 2, 2, 2, grow(0.18, -0.35, 0.35).extend(0, 0.33f, 0));
        CubeListBuilder hind = CubeListBuilder.create()
                .texOffs(0, 18).addBox(0, 0, -1, 2, 8, 2, grow(-0.05, 0, -0.05))
                .texOffs(0, 18).addBox(0, -1, -1.2f, 2, 4, 2, grow(0.35, 0.3, 0.8))
                .texOffs(0, 18).addBox(0, 6, -1.5f, 2, 2, 2, grow(0.18, -0.35, 0.35).extend(0, 0.33f, 0));
        root.addOrReplaceChild("right_hind_leg", hind, PartPose.offset(-2.5f, 16, 7));
        root.addOrReplaceChild("left_hind_leg", hind, PartPose.offset(0.5f, 16, 7));
        root.addOrReplaceChild("right_front_leg", front, PartPose.offset(-2.5f, 16, -4));
        root.addOrReplaceChild("left_front_leg", front, PartPose.offset(0.5f, 16, -4));
        // huňatý ocas ze tří ohnutých dílů
        PartDefinition tail = root.addOrReplaceChild("tail", CubeListBuilder.create(), PartPose.offsetAndRotation(-1, 12, 8, 0.628f, 0, 0));
        PartDefinition t1 = tail.addOrReplaceChild("real_tail", CubeListBuilder.create().texOffs(9, 18).addBox(0, 0, -1, 2, 3, 2, grow(0, 0, 0)), PartPose.ZERO);
        PartDefinition t2 = t1.addOrReplaceChild("middle", CubeListBuilder.create().texOffs(9, 20).addBox(0, 0, -1, 2, 4, 2, grow(0.5, 0, 0.5)),
                PartPose.offsetAndRotation(0, 2.6f, 0, 0.28f, 0, 0));
        t2.addOrReplaceChild("tip", CubeListBuilder.create().texOffs(9, 22).addBox(0, 0, -1, 2, 3, 2, grow(0.1, 0, 0.1))
                .texOffs(9, 24).addBox(0, 2.6f, -1, 2, 2, 2, grow(-0.4, -0.2, -0.4)), PartPose.offsetAndRotation(0, 3.7f, 0, 0.32f, 0, 0));
        return LayerDefinition.create(mesh, 64, 32);
    }

    static boolean curled(net.minecraft.world.entity.TamableAnimal pet) {
        return pet.isInSittingPose() && pet.level().getBlockState(pet.blockPosition()).getBlock() instanceof PetBedBlock;
    }

    static final class Model extends WolfModel<Wolf> {
        private final ModelPart root;

        Model(ModelPart root) {
            super(root);
            this.root = root;
        }

        @Override
        public void setupAnim(Wolf wolf, float walk, float speed, float bob, float yaw, float pitch) {
            super.setupAnim(wolf, walk, speed, bob, yaw, pitch);
            ModelPart head = root.getChild("head");
            head.setPos(-1, 13.5f, -7);
            head.zRot = 0;
            root.getChild("tail").zRot = 0;
            if (!curled(wolf)) return;
            // stočený v pelíšku: tělo na zemi, hlava na packách, ocas okolo
            float breath = Mth.sin(wolf.tickCount * 0.08f) * 0.12f;
            pose(root.getChild("body"), 0, 20.6f - breath, 1.5f, HALF, 0, 0);
            pose(root.getChild("upper_body"), -1, 20.4f - breath, -2.8f, HALF, 0, 0);
            pose(head, -1.4f, 20.6f, -5.6f, 0.32f, 0.55f, 0.12f);
            pose(root.getChild("right_hind_leg"), -3.6f, 22.6f, 6, -HALF, 0.15f, 0);
            pose(root.getChild("left_hind_leg"), 1.6f, 22.6f, 6, -HALF, -0.15f, 0);
            pose(root.getChild("right_front_leg"), -3, 22.6f, -1.5f, -HALF, -0.2f, 0);
            pose(root.getChild("left_front_leg"), 1, 22.6f, -1.5f, -HALF, 0.2f, 0);
            pose(root.getChild("tail"), 0, 21.5f, 7, HALF, 0, 0);
            root.getChild("tail").xRot = 1.45f;
            root.getChild("tail").yRot = -2;
        }

        private static void pose(ModelPart p, float x, float y, float z, float xr, float yr, float zr) {
            p.setPos(x, y, z);
            p.setRotation(xr, yr, zr);
        }
    }

    static final class Renderer extends WolfRenderer {
        Renderer(EntityRendererProvider.Context context) {
            super(context);
            model = new Model(context.bakeLayer(LAYER));
        }

        @Override
        protected void scale(Wolf wolf, com.mojang.blaze3d.vertex.PoseStack pose, float partial) {
            super.scale(wolf, pose, partial);
            if (curled(wolf)) pose.scale(0.82f, 0.82f, 0.82f);
        }
    }
}
