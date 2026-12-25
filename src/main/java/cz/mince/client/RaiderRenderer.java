package cz.mince.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import cz.mince.MinceMod;
import cz.mince.boss.Raider;
import net.minecraft.client.model.ArmedModel;
import net.minecraft.client.model.EntityModel;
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

/** Bossové výprav: tři postavy se společnou kostrou, každá s vlastní výstrojí a pohyby útoků. */
final class RaiderRenderer extends MobRenderer<Raider, RaiderRenderer.Model> {
    static final ModelLayerLocation[] LAYERS = new ModelLayerLocation[3];
    private static final ResourceLocation[] SKINS = new ResourceLocation[Raider.Kind.values().length];

    static {
        for (int i = 0; i < 3; i++) LAYERS[i] = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath(MinceMod.MODID, "raider" + i), "main");
        for (Raider.Kind k : Raider.Kind.values()) SKINS[k.ordinal()] = ResourceLocation.fromNamespaceAndPath(MinceMod.MODID, "textures/entity/raider/" + k.name().toLowerCase(java.util.Locale.ROOT) + ".png");
    }

    RaiderRenderer(EntityRendererProvider.Context context) {
        super(context, new Model(context), 0.55f);
        addLayer(new ItemInHandLayer<>(this, context.getItemInHandRenderer()));
    }

    @Override
    public ResourceLocation getTextureLocation(Raider who) {
        return SKINS[who.kind().ordinal()];
    }

    static LayerDefinition createLayer(int family) {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition hips = mesh.getRoot().addOrReplaceChild("hips", CubeListBuilder.create(), PartPose.offset(0, 12, 0));
        PartDefinition body = hips.addOrReplaceChild("body", CubeListBuilder.create().texOffs(16, 20).addBox(-4, -12, -3, 8, 12, 6, new CubeDeformation(family == 2 ? 0.9f : 0)), PartPose.ZERO);
        CubeListBuilder skull = CubeListBuilder.create().texOffs(0, 0).addBox(-4, -10, -4, 8, 10, 8);
        if (family == 0) skull.texOffs(24, 0).addBox(-1, -3, -6, 2, 4, 2);
        skull.texOffs(32, 0).addBox(-4, -10, -4, 8, 10, 8, new CubeDeformation(0.45f));
        PartDefinition head = body.addOrReplaceChild("head", skull, PartPose.offset(0, family == 2 ? -11 : -12, family == 2 ? -2 : 0));
        CubeListBuilder onHead = CubeListBuilder.create(), onBody = CubeListBuilder.create(), cape = CubeListBuilder.create();
        switch (family) {
            case 0 -> {
                onHead.texOffs(64, 6).addBox(-4.5f, -13, -4.5f, 9, 4, 9, new CubeDeformation(0.2f)).texOffs(64, 0).addBox(-3.5f, -2.5f, -4.8f, 7, 5, 1);
                cape.texOffs(64, 20).addBox(-5.5f, 0, 0, 11, 19, 1);
            }
            case 1 -> {
                for (int s : new int[]{-1, 1}) {
                    onHead.mirror(s > 0).texOffs(64, 0).addBox(s < 0 ? -8 : 4, -9, -1, 4, 2, 2).texOffs(64, 6).addBox(s < 0 ? -9 : 7, -14, -1, 2, 6, 2);
                }
                onBody.texOffs(64, 53).addBox(-4.5f, -1, -3.5f, 9, 4, 7);
                cape.texOffs(64, 20).addBox(-5.5f, 0, 0, 11, 19, 1);
            }
            default -> {
                onHead.texOffs(64, 0).addBox(-4.5f, -3, -6, 9, 4, 5);
                for (int s : new int[]{-1, 1}) onHead.texOffs(94, 0).addBox(s < 0 ? -4 : 3, -6, -6.2f, 1, 4, 1);
                onBody.texOffs(64, 20).addBox(-5, -13, 3, 10, 9, 5).texOffs(96, 10).addBox(-2, -16.5f, 2, 5, 5, 4).texOffs(64, 36).addBox(-4.5f, -6.5f, -5, 9, 7, 8);
            }
        }
        head.addOrReplaceChild("extra", onHead, PartPose.ZERO);
        body.addOrReplaceChild("extra", onBody, PartPose.ZERO);
        body.addOrReplaceChild("cape", cape, PartPose.offset(0, -12, 3.1f));
        float big = family == 2 ? 1 : 0.02f;
        for (int s : new int[]{-1, 1}) {
            String side = s < 0 ? "right" : "left";
            PartDefinition arm = body.addOrReplaceChild(side + "_arm", CubeListBuilder.create().mirror(s > 0)
                    .texOffs(44, 20).addBox(-2, -1.5f, -2, 4, 7, 4, new CubeDeformation(big * 0.7f)), PartPose.offset(s * (family == 2 ? 7.4f : 5.9f), -10, 0));
            arm.addOrReplaceChild("extra", CubeListBuilder.create().mirror(s > 0).texOffs(family == 2 ? 98 : 64, family == 2 ? 20 : 42).addBox(-3, -3, -3, 6, 4, 6, new CubeDeformation(family == 2 ? 0.5f : 0)), PartPose.ZERO);
            arm.addOrReplaceChild(side + "_forearm", CubeListBuilder.create().mirror(s > 0)
                    .texOffs(44, 32).addBox(-2, 0, -2, 4, 6, 4, new CubeDeformation(big)), PartPose.offset(0, family == 2 ? 5.5f : 4, 0));
            PartDefinition leg = hips.addOrReplaceChild(side + "_leg", CubeListBuilder.create().mirror(s > 0)
                    .texOffs(0, 20).addBox(-2, 0, -2, 4, 7, 4, new CubeDeformation(big * 0.6f)), PartPose.offset(s * (family == 2 ? 3 : 2), 0, 0));
            leg.addOrReplaceChild(side + "_shin", CubeListBuilder.create().mirror(s > 0)
                    .texOffs(0, 32).addBox(-2, 0, -2, 4, 6, 4, new CubeDeformation(family == 2 ? 0.55f : 0, 0, family == 2 ? 0.55f : 0)), PartPose.offset(0, 6, 0));
        }
        return LayerDefinition.create(mesh, 128, 64);
    }

    static final class Model extends EntityModel<Raider> implements ArmedModel {
        private final Body[] bodies = new Body[3];
        private Body now;
        private float partial;

        private static final class Body {
            final ModelPart root, hips, body, head, cape;
            final ModelPart[] arm = new ModelPart[2], forearm = new ModelPart[2], leg = new ModelPart[2], shin = new ModelPart[2];

            Body(ModelPart root) {
                this.root = root;
                hips = root.getChild("hips");
                body = hips.getChild("body");
                head = body.getChild("head");
                cape = body.getChild("cape");
                for (int i = 0; i < 2; i++) {
                    String side = i == 0 ? "right" : "left";
                    arm[i] = body.getChild(side + "_arm");
                    forearm[i] = arm[i].getChild(side + "_forearm");
                    leg[i] = hips.getChild(side + "_leg");
                    shin[i] = leg[i].getChild(side + "_shin");
                }
            }
        }

        Model(EntityRendererProvider.Context context) {
            for (int i = 0; i < 3; i++) bodies[i] = new Body(context.bakeLayer(LAYERS[i]));
            now = bodies[0];
        }

        @Override
        public void prepareMobModel(Raider who, float swing, float amount, float partial) {
            this.partial = partial;
        }

        private static float ease(float x) {
            x = Mth.clamp(x, 0, 1);
            return x * x * (3 - 2 * x);
        }

        @Override
        public void setupAnim(Raider who, float swing, float amount, float age, float yaw, float pitch) {
            int family = who.kind().family;
            Body m = now = bodies[family];
            m.root.getAllParts().forEach(ModelPart::resetPose);
            boolean boss = who.kind().isBoss();
            m.cape.visible = boss;
            // Pomocníci nemají korunu ani rohy, skřet si čelist nechá
            m.head.getChild("extra").visible = boss || family == 2;
            for (ModelPart a : m.arm) a.getChild("extra").visible = boss || family == 1;

            boolean giant = family == 2;
            float walk = Math.min(1, amount * 1.7f), step = swing * (giant && boss ? 0.45f : 0.62f), idle = 1 - walk, breath = Mth.sin(age * 0.09f);
            for (int i = 0; i < 2; i++) {
                float phase = step + (i == 0 ? 0 : Mth.PI), side = i == 0 ? -1 : 1, forward = Mth.cos(phase), lift = Math.max(0, Mth.cos(phase + 1.35f));
                m.leg[i].xRot = walk * (forward * 0.65f - lift * 0.4f) - (giant ? 0.12f : 0);
                m.leg[i].zRot = giant ? -side * 0.08f : -side * 0.03f;
                m.shin[i].xRot = walk * (0.08f + lift * 1.05f) + (giant ? 0.18f : 0);
                m.arm[i].xRot = walk * (-forward * 0.55f) + (i == 0 && !giant ? -0.25f : 0) + idle * breath * 0.04f;
                m.arm[i].zRot = -side * ((giant ? 0.22f : 0.1f) + idle * breath * 0.02f);
                m.forearm[i].xRot = -0.3f - walk * 0.3f - (i == 0 ? 0.25f : 0);
            }
            m.hips.y += walk * (0.7f - Math.abs(Mth.sin(step)) * 1.1f);
            m.hips.zRot = walk * Mth.sin(step) * (giant ? 0.08f : 0.035f);
            m.body.yRot = walk * Mth.cos(step) * 0.14f;
            m.body.xRot = walk * 0.08f + (giant ? 0.2f : 0.04f) + idle * breath * 0.015f;
            m.head.yRot = yaw * Mth.DEG_TO_RAD;
            m.head.xRot = pitch * Mth.DEG_TO_RAD - m.body.xRot;
            m.cape.xRot = 0.12f + walk * 0.65f + breath * 0.04f;

            Raider.Move move = who.move();
            if (move != Raider.Move.NONE) attack(m, move, who.moveAge() + partial);
            m.head.yRot -= m.body.yRot;
        }

        /** Nápřah končí přesně ve chvíli, kdy útok zasáhne. */
        private void attack(Body m, Raider.Move move, float t) {
            float wind = ease(t / move.hit), after = t - move.hit, out = ease((move.length - t) / 8);
            float k = Math.min(ease(t / 5), out);
            ModelPart arm = m.arm[0], fore = m.forearm[0], off = m.arm[1], offFore = m.forearm[1];
            switch (move) {
                case SWING -> {
                    float cut = ease((after + 2) / 4);
                    arm.xRot = Mth.lerp(k, arm.xRot, Mth.lerp(cut, -2.6f * wind, -0.4f));
                    arm.yRot = k * Mth.lerp(cut, 0.35f, -0.7f);
                    fore.xRot = Mth.lerp(k, fore.xRot, Mth.lerp(cut, -0.9f, -0.15f));
                    m.body.yRot = Mth.lerp(k, m.body.yRot, Mth.lerp(cut, 0.55f, -0.6f));
                    m.body.xRot += k * cut * 0.3f;
                    off.xRot = Mth.lerp(k, off.xRot, Mth.lerp(cut, -0.6f, 0.6f));
                }
                case DASH -> {
                    if (after < 0) {
                        m.hips.y += k * 2.6f;
                        for (int i = 0; i < 2; i++) {
                            m.leg[i].xRot = Mth.lerp(k, m.leg[i].xRot, i == 0 ? -1.05f : 0.1f);
                            m.shin[i].xRot = Mth.lerp(k, m.shin[i].xRot, i == 0 ? 1.1f : 1.0f);
                        }
                        m.body.xRot += k * 0.45f;
                        arm.xRot = Mth.lerp(k, arm.xRot, 0.9f);
                        fore.xRot = Mth.lerp(k, fore.xRot, -0.5f);
                        off.xRot = Mth.lerp(k, off.xRot, -1.4f);
                    } else {
                        m.body.xRot = Mth.lerp(k, m.body.xRot, 0.65f);
                        m.body.yRot = k * -0.5f;
                        arm.xRot = Mth.lerp(k, arm.xRot, -2.1f);
                        fore.xRot = Mth.lerp(k, fore.xRot, -0.05f);
                        off.xRot = Mth.lerp(k, off.xRot, 1.1f);
                        m.leg[0].xRot = Mth.lerp(k, m.leg[0].xRot, 0.8f);
                        m.leg[1].xRot = Mth.lerp(k, m.leg[1].xRot, -0.9f);
                        m.shin[1].xRot = Mth.lerp(k, m.shin[1].xRot, 0.9f);
                        m.cape.xRot = Mth.lerp(k, m.cape.xRot, 1.3f);
                    }
                }
                case SUMMON -> {
                    float shake = Mth.sin(t * 0.9f) * 0.08f;
                    off.xRot = Mth.lerp(k, off.xRot, -2.9f + shake);
                    off.zRot = Mth.lerp(k, off.zRot, -0.35f);
                    offFore.xRot = Mth.lerp(k, offFore.xRot, -0.1f);
                    arm.xRot = Mth.lerp(k, arm.xRot, -0.7f);
                    arm.zRot = Mth.lerp(k, arm.zRot, 0.7f);
                    m.body.xRot -= k * 0.25f;
                    m.head.xRot -= k * 0.45f;
                }
                case WHIRL -> {
                    float spin = after < 0 ? -0.8f * wind : Math.min(after, 40) * 0.785f;
                    m.hips.yRot = spin * (after < 0 ? 1 : 1) * (after > 40 ? out : 1);
                    arm.xRot = Mth.lerp(k, arm.xRot, -1.5f);
                    arm.yRot = k * 1.3f;
                    fore.xRot = Mth.lerp(k, fore.xRot, 0);
                    off.xRot = Mth.lerp(k, off.xRot, -0.2f);
                    off.zRot = Mth.lerp(k, off.zRot, -1.3f);
                    m.hips.y += k * 1.2f;
                    m.cape.xRot = Mth.lerp(k, m.cape.xRot, 1.2f);
                }
                case FANGS, THROW -> {
                    float cast = ease(after / 4);
                    arm.xRot = Mth.lerp(k, arm.xRot, Mth.lerp(cast, -2.95f * wind, move == Raider.Move.FANGS ? -0.6f : -0.7f));
                    off.xRot = Mth.lerp(k, off.xRot, Mth.lerp(cast, -2.95f * wind, -0.7f));
                    fore.xRot = Mth.lerp(k, fore.xRot, Mth.lerp(cast, -0.35f, 0));
                    offFore.xRot = Mth.lerp(k, offFore.xRot, Mth.lerp(cast, -0.35f, 0));
                    arm.zRot = Mth.lerp(k, arm.zRot, -0.15f);
                    off.zRot = Mth.lerp(k, off.zRot, 0.15f);
                    m.body.xRot += k * Mth.lerp(cast, -0.35f, 0.5f);
                    m.hips.y += k * cast * 1.5f;
                }
                case SLAM -> {
                    float land = ease((after - 14) / 4);
                    float up = Math.min(1, wind);
                    arm.xRot = Mth.lerp(k, arm.xRot, Mth.lerp(land, -3 * up, -0.55f));
                    off.xRot = Mth.lerp(k, off.xRot, Mth.lerp(land, -3 * up, -0.55f));
                    fore.xRot = Mth.lerp(k, fore.xRot, -0.1f);
                    offFore.xRot = Mth.lerp(k, offFore.xRot, -0.1f);
                    m.body.xRot += k * Mth.lerp(land, -0.4f, 0.75f);
                    float crouch = after < 0 ? wind : land;
                    m.hips.y += k * crouch * 2.6f;
                    for (int i = 0; i < 2; i++) {
                        m.leg[i].xRot = Mth.lerp(k, m.leg[i].xRot, Mth.lerp(crouch, 0.25f, -0.95f));
                        m.shin[i].xRot = Mth.lerp(k, m.shin[i].xRot, Mth.lerp(crouch, 0.5f, 1.6f));
                    }
                }
                default -> {}
            }
        }

        @Override
        public void renderToBuffer(PoseStack pose, VertexConsumer buffer, int light, int overlay, int color) {
            now.root.render(pose, buffer, light, overlay, color);
        }

        @Override
        public void translateToHand(HumanoidArm side, PoseStack pose) {
            int i = side == HumanoidArm.RIGHT ? 0 : 1;
            now.hips.translateAndRotate(pose);
            now.body.translateAndRotate(pose);
            now.arm[i].translateAndRotate(pose);
            now.forearm[i].translateAndRotate(pose);
            pose.translate(0, -0.25f, 0);
            if (now == bodies[2]) pose.scale(1.5f, 1.5f, 1.5f);
        }
    }
}
