package xy177.farmersfuturedelight.client;

import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.renderer.RenderGlobal;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.init.MobEffects;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;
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
    private static final int FADE_TICKS = 22;
    private static final EffectBlend PLAYER_BLEND = new EffectBlend();
    private static final EffectBlend CAMERA_BLEND = new EffectBlend();

    private DarknessClientEffects() {
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft minecraft = Minecraft.getMinecraft();
        if (minecraft.isGamePaused()) return;
        Entity view = minecraft.world == null ? null : minecraft.getRenderViewEntity();
        boolean local = minecraft.isSingleplayer();
        PLAYER_BLEND.tick(minecraft.player, local);
        CAMERA_BLEND.tick(view == minecraft.player ? null : view, local);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void fogColor(EntityViewRenderEvent.FogColors event) {
        if (!usesFog(event.getEntity(), event.getState())) return;
        float light = 1.0F - darkness(event.getEntity(), (float) event.getRenderPartialTicks());
        light *= light;
        event.setRed(event.getRed() * light);
        event.setGreen(event.getGreen() * light);
        event.setBlue(event.getBlue() * light);
    }

    static boolean isActive(Entity view) {
        return view instanceof EntityLivingBase && ((EntityLivingBase) view).isPotionActive(FFDPotions.DARKNESS);
    }

    static boolean usesFog(Entity view, IBlockState state) {
        return isActive(view) && !((EntityLivingBase) view).isPotionActive(MobEffects.BLINDNESS)
                && state.getMaterial() != Material.LAVA && state.getBlock() != FFDBlocks.POWDER_SNOW;
    }

    public static void renderSky(RenderGlobal renderer, float partialTicks, int pass) {
        if (!isActive(Minecraft.getMinecraft().getRenderViewEntity())) {
            renderer.renderSky(partialTicks, pass);
            EndFlashClient.renderSky(partialTicks);
        }
    }

    static float darkness(Entity view, float partialTicks) {
        return view == PLAYER_BLEND.entity ? PLAYER_BLEND.get(view, partialTicks) : CAMERA_BLEND.get(view, partialTicks);
    }

    static float lightPulse(Entity player, float partialTicks) {
        float phase = (player.ticksExisted % 80 - partialTicks) * (float) Math.PI * 0.025F;
        return Math.max(0.0F, (float) Math.cos(phase) * 0.45F * darkness(player, partialTicks));
    }

    public static void updateLightmap(int[] colors, float partialTicks, float flicker, float bossPrevious, float bossCurrent) {
        updateLightmap(colors, partialTicks, flicker, lerp(partialTicks, bossPrevious, bossCurrent));
    }

    public static void updateLightmap(int[] colors, float partialTicks, float flicker, float boss) {
        Minecraft minecraft = Minecraft.getMinecraft();
        EntityPlayerSP player = minecraft.player;
        if (player == null) return;
        float blend = darkness(player, partialTicks);
        World world = player.world;
        if (blend <= 0.0F && !EndFlashClient.isEnabled(world)) return;

        int dimension = world.provider.getDimensionType().getId();
        float dayTime = Math.abs(Math.floorMod(world.getWorldTime() + 6000L, 24000L) + partialTicks - 12000.0F);
        float night = MathHelper.clamp((dayTime - 5270.0F) / 1870.0F, 0.0F, 1.0F);
        float skyTint = lerp(night, 1.0F, 122.0F / 255.0F);
        float skyFactor = dimension == 1 || !world.provider.hasSkyLight() ? 0.0F : lerp(night, 1.0F, 0.24F);
        float flashLight = EndFlashClient.skyLight(partialTicks);
        if (world.getLastLightningBolt() > 0 && skyFactor > 0.0F) skyFactor = 1.0F;
        int ambient = dimension == -1 ? 0x302821 : dimension == 1 ? 0x3F473F : 0;
        float vision = nightVision(player, partialTicks);
        float ambientRed = Math.max((ambient >> 16 & 255) / 255.0F, vision);
        float ambientGreen = Math.max((ambient >> 8 & 255) / 255.0F, vision);
        float ambientBlue = Math.max((ambient & 255) / 255.0F, vision);
        float blockFactor = flicker * 0.1F + 1.4F;
        float bossRed = lerp(boss, 1.0F, 0.7F);
        float bossGreenBlue = lerp(boss, 1.0F, 0.6F);
        float pulse = lightPulse(player, partialTicks);
        float gamma = Math.max(0.0F, minecraft.gameSettings.gammaSetting - blend);

        for (int skyLevel = 0; skyLevel < 16; skyLevel++) {
            float sky = lightLevel(skyLevel / 15.0F) * skyFactor;
            float flash = lightLevel(skyLevel / 15.0F) * flashLight;
            float tintedSky = sky * skyTint;
            for (int blockLevel = 0; blockLevel < 16; blockLevel++) {
                float level = blockLevel / 15.0F;
                float block = lightLevel(level) * blockFactor;
                float tint = 2.0F * level - 1.0F;
                float warmth = 1.0F - 0.9F * tint * tint;
                float red = MathHelper.clamp((ambientRed + tintedSky + flash * 172.0F / 255.0F + block)
                        * bossRed - pulse, 0.0F, 1.0F);
                float green = MathHelper.clamp((ambientGreen + tintedSky + flash * 96.0F / 255.0F
                        + block * (1.0F - warmth * 39.0F / 255.0F))
                        * bossGreenBlue - pulse, 0.0F, 1.0F);
                float blue = MathHelper.clamp((ambientBlue + sky + flash * 205.0F / 255.0F
                        + block * (1.0F - warmth * 115.0F / 255.0F))
                        * bossGreenBlue - pulse, 0.0F, 1.0F);
                float max = Math.max(red, Math.max(green, blue));
                float inverse = 1.0F - max;
                float lift = max > 0.0F ? lerp(gamma, 1.0F, (1.0F - inverse * inverse * inverse * inverse) / max) : 1.0F;
                colors[skyLevel * 16 + blockLevel] = 0xFF000000 | Math.round(red * lift * 255.0F) << 16
                        | Math.round(green * lift * 255.0F) << 8 | Math.round(blue * lift * 255.0F);
            }
        }
    }

    public static float nightVision(EntityPlayerSP player, float partialTicks) {
        PotionEffect effect = player.getActivePotionEffect(MobEffects.NIGHT_VISION);
        if (effect == null) return ModernWaterRendering.conduitLightmapVision(player) * 0.6F;
        int duration = effect.getDuration();
        return 0.6F * (duration > 200 ? 1.0F
                : 0.7F + MathHelper.sin((duration - partialTicks) * (float) Math.PI * 0.2F) * 0.3F);
    }

    public static float lightLevel(float level) {
        return level / (4.0F - 3.0F * level);
    }

    public static float lerp(float fraction, float from, float to) {
        return from + fraction * (to - from);
    }

    private static final class EffectBlend {
        private Entity entity;
        private boolean fadingIn;
        private int elapsed;
        private float start;
        private float previous;
        private float current;

        void tick(Entity view, boolean local) {
            PotionEffect effect = view instanceof EntityLivingBase
                    ? ((EntityLivingBase) view).getActivePotionEffect(FFDPotions.DARKNESS) : null;
            if (view != entity || effect == null) {
                entity = view;
                fadingIn = false;
                elapsed = 0;
                start = previous = current = 0.0F;
            }
            if (effect == null) return;
            boolean active = effect.getDuration() > FADE_TICKS;
            if (local) advance(active);
            advance(active);
        }

        private void advance(boolean active) {
            previous = current;
            if (active != fadingIn) {
                fadingIn = active;
                start = current;
                elapsed = 0;
            } else if (elapsed < FADE_TICKS) {
                ++elapsed;
            }
            current = lerp((float) elapsed / FADE_TICKS, start, fadingIn ? 1.0F : 0.0F);
        }

        float get(Entity view, float partialTicks) {
            return view == entity && isActive(view) ? lerp(partialTicks, previous, current) : 0.0F;
        }
    }
}
