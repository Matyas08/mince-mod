package cz.survival.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import cz.survival.Survival;
import cz.survival.animal.Critter;
import cz.survival.animal.Kind;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Jeden kreslič pro všechna zvířata: model načte ze souboru, pohyby řídí názvy částí. */
final class CritterRenderer extends MobRenderer<Critter, CritterRenderer.Model> {
    private final ResourceLocation skin;

    CritterRenderer(EntityRendererProvider.Context context, Kind kind) {
        super(context, new Model(context.bakeLayer(layer(kind)), kind, meshes(kind)), kind.width * 0.55f);
        skin = Survival.id("textures/entity/" + kind.id() + ".png");
    }

    static ModelLayerLocation layer(Kind kind) {
        return new ModelLayerLocation(Survival.id(kind.id()), "main");
    }

    @Override
    public ResourceLocation getTextureLocation(Critter c) {
        return skin;
    }

    @Override
    protected void scale(Critter c, PoseStack pose, float partial) {
        if (c.isBaby()) pose.scale(0.55f, 0.55f, 0.55f);
        else if (c.kind() == Kind.DEER && c.male()) pose.scale(1.08f, 1.08f, 1.08f);
    }

    /** Kostra: jen klouby, povrch kreslí {@link Node}. */
    static LayerDefinition load(Kind kind) {
        MeshDefinition mesh = new MeshDefinition();
        Map<String, PartDefinition> made = new HashMap<>();
        made.put("", mesh.getRoot());
        for (var e : read(kind).entrySet()) {
            JsonObject p = e.getValue().getAsJsonObject();
            float[] o = floats(p.getAsJsonArray("pivot"));
            made.put(e.getKey(), made.get(p.get("parent").getAsString()).addOrReplaceChild(e.getKey(), CubeListBuilder.create(), PartPose.offset(o[0], o[1], o[2])));
        }
        return LayerDefinition.create(mesh, 64, 64);
    }

    private static final Map<Kind, JsonObject> FILES = new ConcurrentHashMap<>();

    private static JsonObject read(Kind kind) {
        return FILES.computeIfAbsent(kind, k -> {
            try (var in = new InputStreamReader(CritterRenderer.class.getResourceAsStream("/assets/survival/critters/" + k.id() + ".json"), StandardCharsets.UTF_8)) {
                return JsonParser.parseReader(in).getAsJsonObject().getAsJsonObject("parts");
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        });
    }

    /** Body povrchu po osmi číslech: poloha, místo v textuře, normála. */
    private static Map<String, float[]> meshes(Kind kind) {
        Map<String, float[]> out = new HashMap<>();
        for (var e : read(kind).entrySet()) {
            float[] f = floats(e.getValue().getAsJsonObject().getAsJsonArray("mesh"));
            for (int i = 0; i < f.length; i += 8) for (int k = 0; k < 3; k++) f[i + k] /= 16;
            out.put(e.getKey(), f);
        }
        return out;
    }

    /** Jeden kloub se svým hladkým povrchem. Kreslí se mimo ModelPart, aby ho nevynechaly mody na zrychlení. */
    private record Node(ModelPart part, float[] mesh, List<Node> children) {
        void render(PoseStack pose, VertexConsumer out, int light, int overlay, int color) {
            if (!part.visible) return;
            pose.pushPose();
            part.translateAndRotate(pose);
            PoseStack.Pose at = pose.last();
            Matrix4f m = at.pose();
            Vector3f p = new Vector3f(), n = new Vector3f();
            for (int i = 0; i < mesh.length; i += 8) {
                m.transformPosition(mesh[i], mesh[i + 1], mesh[i + 2], p);
                at.transformNormal(mesh[i + 5], mesh[i + 6], mesh[i + 7], n);
                out.addVertex(p.x, p.y, p.z, color, mesh[i + 3], mesh[i + 4], overlay, light, n.x, n.y, n.z);
            }
            for (Node c : children) c.render(pose, out, light, overlay, color);
            pose.popPose();
        }
    }

    private static float[] floats(JsonArray a) {
        float[] f = new float[a.size()];
        for (int i = 0; i < f.length; i++) f[i] = a.get(i).getAsFloat();
        return f;
    }

    static final class Model extends EntityModel<Critter> {
        private final ModelPart root;
        private final Kind kind;
        private final Map<String, ModelPart> parts = new HashMap<>();
        private final List<Node> nodes = new ArrayList<>();
        private float partial;

        Model(ModelPart root, Kind kind, Map<String, float[]> meshes) {
            this.root = root;
            this.kind = kind;
            Map<String, Node> made = new HashMap<>();
            for (var e : read(kind).entrySet()) {
                String up = e.getValue().getAsJsonObject().get("parent").getAsString();
                Node parent = made.get(up), node = new Node((parent == null ? root : parent.part).getChild(e.getKey()), meshes.get(e.getKey()), new ArrayList<>());
                made.put(e.getKey(), node);
                (parent == null ? nodes : parent.children).add(node);
            }
            for (String n : new String[]{"body", "head", "neck", "tail", "tail2", "antlers", "ear0", "ear1", "wing0", "wing1", "wing2", "wing3", "leg0", "leg1", "leg2", "leg3", "claw0", "claw1"}) {
                ModelPart p = search(root, n);
                // Chybějící část nahradí prázdná, pohyby se tak nemusí ptát
                parts.put(n, p == null ? new ModelPart(List.of(), Map.of()) : p);
            }
        }

        private static ModelPart search(ModelPart in, String name) {
            if (in.hasChild(name)) return in.getChild(name);
            for (String up : new String[]{"body", "neck", "head", "tail"}) if (in.hasChild(up)) {
                ModelPart p = search(in.getChild(up), name);
                if (p != null) return p;
            }
            return null;
        }

        @Override
        public void prepareMobModel(Critter c, float swing, float amount, float partial) {
            this.partial = partial;
        }

        private float blend(Critter c, int pose) {
            float t = Mth.lerp(partial, c.blendOld[pose], c.blend[pose]);
            return t * t * (3 - 2 * t);
        }

        @Override
        public void setupAnim(Critter c, float swing, float amount, float age, float yaw, float pitch) {
            root.getAllParts().forEach(ModelPart::resetPose);
            root.zRot = root.xRot = root.y = root.z = 0;
            ModelPart body = parts.get("body"), head = parts.get("head"), neck = parts.get("neck"), tail = parts.get("tail"), tail2 = parts.get("tail2");
            float eat = blend(c, Critter.EAT), sleep = blend(c, Critter.SLEEP), stand = blend(c, Critter.STAND), fly = blend(c, Critter.FLY), climb = blend(c, Critter.CLIMB), breath = Mth.sin(age * 0.08f);
            amount = Math.min(1, amount * (kind.health < 10 ? 1.2f : 1.5f)) * (1 - fly);
            parts.get("antlers").visible = c.male() && !c.isBaby();
            head.yRot += yaw * Mth.DEG_TO_RAD * (kind == Kind.OWL ? 1 : 0.8f);
            head.xRot += pitch * Mth.DEG_TO_RAD * 0.7f;
            tail.yRot += Mth.sin(age * 0.11f) * 0.12f;
            // Uši občas zastříhají
            float twitch = Mth.sin(age * 0.05f + c.getId()) > 0.96f ? Mth.sin(age * 1.6f) * 0.35f : 0;
            parts.get("ear0").zRot += twitch;
            parts.get("ear1").zRot -= twitch * 0.6f;

            boolean four = root.hasChild("leg3") && kind != Kind.CRAYFISH;
            float pace = swing * switch (kind) {
                case DEER -> 0.62f;
                case BEAR -> 0.55f;
                case SQUIRREL, HEDGEHOG, SALAMANDER, CRAYFISH -> 1.5f;
                case DUCK, OWL -> 1.2f;
                default -> 0.85f;
            };
            // Při běhu se krok změní v cval: přední a zadní nohy v párech
            float run = Mth.clamp((amount - 0.6f) * 2.5f, 0, 1);
            for (int i = 0; i < 4; i++) {
                ModelPart leg = parts.get("leg" + i);
                float walkPhase = i == 0 || i == 3 ? 0 : Mth.PI, gallop = (i < 2 ? 0 : 2.4f) + (i % 2) * 0.5f;
                if (four) leg.xRot += amount * Mth.lerp(run, Mth.cos(pace + walkPhase) * 0.7f, Mth.cos(pace * 1.15f + gallop) * 1.05f);
                else if (kind != Kind.CRAYFISH) leg.xRot += amount * Mth.cos(pace + i * Mth.PI) * 0.8f;
                else leg.xRot += amount * Mth.cos(pace + i * 1.7f) * 0.6f;
            }
            if (four) {
                body.xRot += amount * run * Mth.sin(pace * 1.15f) * 0.09f;
                body.y -= amount * Math.abs(Mth.sin(pace)) * (0.5f + run) * kind.height;
                neck.xRot += amount * Mth.sin(pace * 2) * 0.06f;
            }
            head.y += breath * 0.12f;
            root.y += 0;

            switch (kind) {
                case DEER -> {
                    neck.xRot += eat * 1.75f + breath * 0.02f;
                    neck.y += eat * 2;
                    head.xRot += eat * (-0.75f + Mth.sin(age * 0.6f) * 0.08f);
                }
                case BEAR -> {
                    // Postaví se na zadní
                    root.xRot = -stand * 1.05f;
                    root.y = stand * 10;
                    root.z = stand * 12;
                    head.xRot += stand * 0.95f + eat * 0.7f;
                    for (int i = 0; i < 4; i++) parts.get("leg" + i).xRot += stand * (i < 2 ? -0.7f + Mth.sin(age * 0.35f + i) * 0.2f : 1.05f);
                    float hit = c.getAttackAnim(partial);
                    parts.get("leg0").xRot -= Mth.sin(hit * Mth.PI) * 1.7f;
                    head.xRot -= Mth.sin(hit * Mth.PI) * 0.4f;
                }
                case BOAR, BADGER, BEAVER, LYNX -> {
                    head.xRot += eat * (0.65f + Mth.sin(age * 0.7f) * 0.15f) - Mth.sin(c.getAttackAnim(partial) * Mth.PI) * 0.6f;
                    head.y += eat * 2;
                    if (kind == Kind.BADGER) lie(sleep);
                    if (kind == Kind.BEAVER && c.isInWater()) tail.xRot += Mth.sin(age * 0.4f) * 0.35f;
                }
                case SQUIRREL -> {
                    tail.xRot += amount * 0.7f + breath * 0.08f;
                    tail2.xRot += Mth.sin(age * 0.2f) * 0.1f;
                    body.xRot -= eat * 0.75f;
                    head.y -= eat * 1.4f;
                    head.xRot += eat * Mth.sin(age * 1.3f) * 0.1f;
                    for (int i = 0; i < 2; i++) parts.get("leg" + i).xRot -= eat * 0.9f;
                    root.xRot = -climb * Mth.HALF_PI;
                    root.y = climb * 20;
                    root.z = climb * 18;
                }
                case HEDGEHOG -> {
                    float q = sleep;
                    head.visible = q < 0.7f;
                    for (int i = 0; i < 4; i++) parts.get("leg" + i).visible = q < 0.6f;
                    body.y += q * 1.2f;
                    body.xScale = 1 + q * 0.16f;
                    body.yScale = 1 + q * 0.22f + breath * 0.02f;
                    body.zScale = 1 - q * 0.08f;
                    head.z += q * 1.6f;
                }
                case OWL -> {
                    wings(age, fly, 1.05f, 0.5f);
                    body.xRot += fly * 1.05f;
                    tail.xRot += fly * 0.9f;
                    head.z -= fly * 3.5f;
                    head.y += fly * 2.4f + sleep;
                    head.xRot += sleep * 0.35f;
                    legsBack(fly);
                }
                case DUCK -> {
                    wings(age, fly, 1.2f, 1.1f);
                    neck.xRot += fly * 1.0f - (1 - fly) * amount * Mth.sin(pace * 2) * 0.15f;
                    head.xRot -= fly * 0.9f;
                    legsBack(fly);
                    if (c.isInWater() && fly < 0.5f) {
                        root.y += 1.5f + Mth.sin(age * 0.13f) * 0.4f;
                        tail.yRot += Mth.sin(age * 0.5f) * 0.25f;
                        for (int i = 0; i < 2; i++) parts.get("leg" + i).xRot = Mth.sin(age * 0.4f + i * Mth.PI) * 0.7f;
                    }
                }
                case HERON -> {
                    wings(age, fly, 0.95f, 0.32f);
                    body.xRot += fly * 0.25f;
                    // Esíčko krku v letu, bleskový výpad při lovu
                    neck.xRot += fly * 0.9f + eat * 1.9f + stand * 0.25f + breath * 0.02f;
                    head.xRot -= fly * 0.95f + eat * 0.8f - pitch * 0;
                    legsBack(fly * 1.5f);
                    parts.get("leg1").xRot -= stand * 0.9f;
                    parts.get("leg1").y -= stand * 3;
                }
                case SALAMANDER -> {
                    float wave = Mth.sin(pace * 0.9f) * amount;
                    body.yRot += wave * 0.25f;
                    head.yRot -= wave * 0.2f;
                    tail.yRot += wave * 0.6f;
                    tail2.yRot += Mth.sin(pace * 0.9f - 1) * amount * 0.7f + Mth.sin(age * 0.1f) * 0.15f;
                }
                case CRAYFISH -> {
                    float snap = Math.max(0, Mth.sin(age * 0.15f + c.getId())) * 0.2f;
                    parts.get("claw0").yRot += snap + eat * 0.3f;
                    parts.get("claw1").yRot -= snap + eat * 0.3f;
                    tail2.xRot += Mth.sin(age * 0.2f) * 0.25f;
                }
                case DRAGONFLY -> {
                    for (int i = 0; i < 4; i++) parts.get("wing" + i).zRot += (i % 2 == 0 ? 1 : -1) * (0.1f + Mth.sin(age * 3.1f + (i < 2 ? 0 : 1.6f)) * 0.5f);
                    tail.xRot += Mth.sin(age * 0.2f) * 0.1f;
                }
            }
        }

        /** Mávání; na zemi jsou křídla složená podél těla. */
        private void wings(float age, float fly, float span, float speed) {
            float flap = Mth.sin(age * speed) * 0.75f;
            for (int i = 0; i < 2; i++) {
                float side = i == 0 ? 1 : -1;
                ModelPart w = parts.get("wing" + i);
                w.zRot += side * fly * (span + 0.35f + flap);
                w.yScale = 1 + fly * (kind == Kind.OWL ? 0.9f : 2.2f);
            }
        }

        private void legsBack(float fly) {
            for (int i = 0; i < 2; i++) parts.get("leg" + i).xRot += fly;
        }

        private void lie(float k) {
            root.y += k * 3.5f;
            for (int i = 0; i < 4; i++) parts.get("leg" + i).xRot += k * (i < 2 ? -1.4f : 1.4f);
            parts.get("head").xRot += k * 0.35f;
            parts.get("head").y += k * 1.5f;
        }

        @Override
        public void renderToBuffer(PoseStack pose, VertexConsumer buffer, int light, int overlay, int color) {
            pose.pushPose();
            root.translateAndRotate(pose);
            for (Node n : nodes) n.render(pose, buffer, light, overlay, color);
            pose.popPose();
        }
    }
}
