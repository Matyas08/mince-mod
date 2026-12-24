package cz.mince.furniture;

import cz.mince.MinceMod;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Jen pro klienta: sedátko se nekreslí. */
@Mod.EventBusSubscriber(modid = MinceMod.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class FurnitureClient {
    private FurnitureClient() {}

    @SubscribeEvent
    public static void onRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(Furniture.SEAT.get(), NoopRenderer::new);
    }
}
