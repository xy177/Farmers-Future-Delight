package xy177.farmersfuturedelight.client;

import com.dhj.actinium.api.client.FogSetupEvent;
import com.dhj.actinium.api.client.LightmapUpdateEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

public final class ActiniumRenderEvents {
    private ActiniumRenderEvents() {
    }

    @SubscribeEvent
    public static void setupFog(FogSetupEvent event) {
        ModernFogRendering.setupDarknessFog(event.getFogMode(), event.getPartialTicks(), event.getFarPlaneDistance());
    }

    @SubscribeEvent
    public static void updateLightmap(LightmapUpdateEvent event) {
        DarknessClientEffects.updateLightmap(event.getColors(), event.getPartialTicks(), event.getTorchFlicker(),
                event.getBossTint());
    }
}
