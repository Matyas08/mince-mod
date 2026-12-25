package cz.mince.client;

import cz.mince.MinceMod;
import cz.mince.furniture.Furniture;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.minecraft.world.entity.EntityType;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Jen pro klienta: sedátko se nekreslí, psi a kočky mají hezčí modely, podstavec a sklenice ukazují obsah. */
@Mod.EventBusSubscriber(modid = MinceMod.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientSetup {
    private ClientSetup() {}

    @SubscribeEvent
    public static void onRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(Furniture.SEAT.get(), NoopRenderer::new);
        event.registerEntityRenderer(EntityType.WOLF, FluffyDog.Renderer::new);
        event.registerEntityRenderer(EntityType.CAT, FluffyCat.Renderer::new);
        event.registerEntityRenderer(cz.mince.town.TownLife.TOWNSPERSON.get(), TownspersonRenderer::new);
        event.registerBlockEntityRenderer(Furniture.DISPLAY.get(), DisplayRenderer::new);
    }

    @SubscribeEvent
    public static void onLayers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(FluffyDog.LAYER, FluffyDog::createLayer);
        event.registerLayerDefinition(TownspersonRenderer.LAYER, TownspersonRenderer::createLayer);
        event.registerLayerDefinition(FluffyCat.LAYER, FluffyCat::createLayer);
    }
}
