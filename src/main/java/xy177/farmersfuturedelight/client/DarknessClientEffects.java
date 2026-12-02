package xy177.farmersfuturedelight.client;

import net.minecraft.block.material.Material;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.init.MobEffects;
import net.minecraft.util.math.MathHelper;
import net.minecraftforge.client.event.EntityViewRenderEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.registry.FFDBlocks;
import xy177.farmersfuturedelight.common.registry.FFDPotions;

@Mod.EventBusSubscriber(modid = FarmerFutureDelight.MODID, value = Side.CLIENT)
public final class DarknessClientEffects {
    private static final float FADE_PER_TICK = 0.05F;
    private static Entity camera;
    private static float previousStrength;
    private static float strength;

    private DarknessClientEffects() {
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft minecraft = Minecraft.getMinecraft();
        Entity view = minecraft.world == null ? null : minecraft.getRenderViewEntity();
        if (view != camera) {
            camera = view;
            previousStrength = 0.0F;
            strength = 0.0F;
        }
        if (view == null || minecraft.isGamePaused()) return;
        boolean active = view instanceof EntityLivingBase && ((EntityLivingBase) view).isPotionActive(FFDPotions.DARKNESS);
        previousStrength = strength;
        strength = MathHelper.clamp(strength + (active ? FADE_PER_TICK : -FADE_PER_TICK), 0.0F, 1.0F);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void fogColor(EntityViewRenderEvent.FogColors event) {
        float darkness = darkness(event.getEntity(), (float) event.getRenderPartialTicks());
        if (darkness <= 0.0F) return;
        float light = 1.0F - darkness * 0.9F;
        event.setRed(event.getRed() * light);
        event.setGreen(event.getGreen() * light);
        event.setBlue(event.getBlue() * light);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void fogDistance(EntityViewRenderEvent.RenderFogEvent event) {
        float darkness = darkness(event.getEntity(), (float) event.getRenderPartialTicks());
        if (darkness <= 0.0F || ((EntityLivingBase) camera).isPotionActive(MobEffects.BLINDNESS)) return;
        Material material = event.getState().getMaterial();
        if (material == Material.WATER || material == Material.LAVA || event.getState().getBlock() == FFDBlocks.POWDER_SNOW) return;

        float far = event.getFarPlaneDistance();
        float end = far + (Math.min(far, 16.0F) - far) * darkness;
        float start = event.getFogMode() < 0 ? 0.0F : end * (0.75F - 0.5F * darkness);
        GlStateManager.setFog(GlStateManager.FogMode.LINEAR);
        GlStateManager.setFogStart(start);
        GlStateManager.setFogEnd(end);
    }

    public static void dimLightmap(int[] colors, float partialTicks) {
        float darkness = darkness(Minecraft.getMinecraft().getRenderViewEntity(), partialTicks);
        if (darkness <= 0.0F) return;
        float light = 1.0F - darkness * 0.65F;
        for (int index = 0; index < colors.length; index++) {
            int color = colors[index];
            int red = (int) ((color >>> 16 & 255) * light);
            int green = (int) ((color >>> 8 & 255) * light);
            int blue = (int) ((color & 255) * light);
            colors[index] = (color & 0xFF000000) | (red << 16) | (green << 8) | blue;
        }
    }

    private static float darkness(Entity view, float partialTicks) {
        if (!(view instanceof EntityLivingBase) || view != camera) return 0.0F;
        float fade = previousStrength + (strength - previousStrength) * MathHelper.clamp(partialTicks, 0.0F, 1.0F);
        if (fade <= 0.0F) return 0.0F;
        float phase = ((view.ticksExisted % 120) + partialTicks) * (float) (Math.PI / 60.0D);
        return fade * (0.8F + 0.2F * MathHelper.cos(phase));
    }
}
