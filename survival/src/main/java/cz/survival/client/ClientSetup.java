package cz.survival.client;

import cz.survival.Content;
import cz.survival.Survival;
import cz.survival.animal.Animals;
import cz.survival.animal.Kind;
import net.minecraft.client.renderer.blockentity.CampfireRenderer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = Survival.ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientSetup {
    private ClientSetup() {}

    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(Content.FIRE_PIT_ENTITY.get(), CampfireRenderer::new);
        event.registerBlockEntityRenderer(Content.ZIPLINE_ENTITY.get(), RopeRenderer::new);
        event.registerEntityRenderer(Survival.SEAT.get(), SeatRenderer::new);
        for (Kind k : Kind.values()) event.registerEntityRenderer(Animals.TYPES.get(k).get(), c -> new CritterRenderer(c, k));
    }

    @SubscribeEvent
    public static void layers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        for (Kind k : Kind.values()) event.registerLayerDefinition(CritterRenderer.layer(k), () -> CritterRenderer.load(k));
    }
}
