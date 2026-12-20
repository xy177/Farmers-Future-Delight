package xy177.farmersfuturedelight.client.render;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.tileentity.TileEntityBeaconRenderer;
import net.minecraft.client.renderer.tileentity.TileEntityRendererDispatcher;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityBeacon;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.registry.FFDItems;
import xy177.farmersfuturedelight.core.FFDGameplayHooks;

public final class RenderModernBeacon extends TileEntityBeaconRenderer {
    private static final ResourceLocation BEAM_TEXTURE =
            new ResourceLocation(FarmerFutureDelight.MODID, "textures/entity/beacon_beam.png");

    public static int compareRenderDistance(int comparison, TileEntity tile, TileEntityRendererDispatcher dispatcher) {
        if (tile.getClass() != TileEntityBeacon.class) return comparison;
        BlockPos pos = tile.getPos();
        double distance = horizontalDistanceSquared(
                dispatcher.entityX - pos.getX() - 0.5D, dispatcher.entityZ - pos.getZ() - 0.5D);
        double range = Minecraft.getMinecraft().gameSettings.renderDistanceChunks * 16.0D;
        return distance <= range * range ? -1 : 0;
    }

    @Override
    public void renderBeacon(double x, double y, double z, double partialTicks, double visibility,
                             List<TileEntityBeacon.BeamSegment> segments, double time) {
        if (visibility <= 0.0D || segments.isEmpty()) return;
        Minecraft minecraft = Minecraft.getMinecraft();
        boolean scoping = minecraft.player != null && minecraft.player.isHandActive()
                && minecraft.player.getActiveItemStack().getItem() == FFDItems.SPYGLASS;
        double distance = Math.sqrt(horizontalDistanceSquared(x + 0.5D, z + 0.5D));
        double scale = scoping ? 1.0D : Math.max(1.0D, distance / 96.0D);
        GlStateManager.alphaFunc(516, 0.1F);
        bindTexture(BEAM_TEXTURE);
        GlStateManager.disableFog();
        int startY = 0;
        for (int index = 0; index < segments.size(); index++) {
            TileEntityBeacon.BeamSegment segment = segments.get(index);
            int length = index == segments.size() - 1 ? FFDGameplayHooks.BEACON_FINAL_BEAM_HEIGHT : segment.getHeight();
            renderBeamSegment(x, y, z, partialTicks, 1.0D, time, startY, length,
                    segment.getColors(), 0.2D * scale, 0.25D * scale);
            startY += segment.getHeight();
        }
        GlStateManager.enableFog();
    }

    public static double horizontalDistanceSquared(double x, double z) {
        return x * x + z * z;
    }
}
