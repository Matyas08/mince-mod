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
        event.registerEntityRenderer(cz.mince.town.Guards.GUARD.get(), GuardRenderer::new);
        event.registerEntityRenderer(cz.mince.boss.Bosses.RAIDER.get(), RaiderRenderer::new);
        event.registerEntityRenderer(cz.mince.boss.Bosses.BOULDER.get(), c -> new net.minecraft.client.renderer.entity.ThrownItemRenderer<>(c, 3, false));
        event.registerBlockEntityRenderer(Furniture.DISPLAY.get(), DisplayRenderer::new);
        event.registerBlockEntityRenderer(Furniture.PICTURE.get(), PictureRenderer::new);
    }

    @SubscribeEvent
    public static void onSetup(net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent event) {
        cz.mince.picture.PictureNet.client = new PictureStore();
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(PictureStore.class);
    }

    @SubscribeEvent
    public static void onLayers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(FluffyDog.LAYER, FluffyDog::createLayer);
        event.registerLayerDefinition(TownspersonRenderer.LAYER, TownspersonRenderer::createLayer);
        for (int i = 0; i < 3; i++) {
            int family = i;
            event.registerLayerDefinition(RaiderRenderer.LAYERS[i], () -> RaiderRenderer.createLayer(family));
        }
        event.registerLayerDefinition(FluffyCat.LAYER, FluffyCat::createLayer);
    }
}
