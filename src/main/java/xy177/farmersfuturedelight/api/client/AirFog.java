package xy177.farmersfuturedelight.api.client;

import net.minecraftforge.client.event.EntityViewRenderEvent.RenderFogEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import xy177.farmersfuturedelight.client.ModernFogRendering;

@SideOnly(Side.CLIENT)
public final class AirFog {
    private AirFog() {
    }

    public static void setDistances(RenderFogEvent event, float start, float end) {
        ModernFogRendering.setDistances(event, start, end);
    }

    public static void setRenderDistanceStartMultiplier(RenderFogEvent event, float multiplier) {
        ModernFogRendering.setRenderDistanceStartMultiplier(event, multiplier);
    }

    public static boolean trySetRenderDistanceStartMultiplier(RenderFogEvent event, float multiplier) {
        return ModernFogRendering.trySetRenderDistanceStartMultiplier(event, multiplier);
    }
}
