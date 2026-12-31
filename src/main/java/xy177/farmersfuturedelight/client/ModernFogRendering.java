package xy177.farmersfuturedelight.client;

import java.io.IOException;
import java.lang.reflect.Method;
import java.nio.FloatBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Objects;

import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiIngame;
import net.minecraft.client.renderer.ActiveRenderInfo;
import net.minecraft.client.renderer.GLAllocation;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.ItemRenderer;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.RenderGlobal;
import net.minecraft.client.resources.IResource;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.init.MobEffects;
import net.minecraft.init.Biomes;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.EnumSkyBlock;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import net.minecraftforge.client.event.EntityViewRenderEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;
import org.apache.commons.io.IOUtils;
import org.apache.logging.log4j.LogManager;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GLContext;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.FFDConfig;
import xy177.farmersfuturedelight.common.biome.BiomeDappledForest;
import xy177.farmersfuturedelight.common.biome.BiomeModernMangroveSwamp;
import xy177.farmersfuturedelight.common.biome.BiomePaleGarden;
import xy177.farmersfuturedelight.common.registry.FFDBlocks;
import xy177.farmersfuturedelight.common.world.biome.FFDVerticalBiome;
import xy177.farmersfuturedelight.common.world.biome.FFDVerticalBiomeManager;
import xy177.farmersfuturedelight.common.world.deep.DeepCaves;
import xy177.farmersfuturedelight.core.FFDHeightHooks;

@Mod.EventBusSubscriber(modid = FarmerFutureDelight.MODID, value = Side.CLIENT)
public final class ModernFogRendering {
    private static final FloatBuffer MATRIX = GLAllocation.createDirectFloatBuffer(16);
    private static final FloatBuffer PROJECTION = GLAllocation.createDirectFloatBuffer(16);
    private static final FloatBuffer INVERSE_ROTATION = GLAllocation.createDirectFloatBuffer(9);
    private static final int SKY_TEXTURE_UNIT = GL13.GL_TEXTURE2;
    private static final float NO_FOG = 65536.0F;
    private static final Method OPTIFINE_FOG_OFF = findOptiFineFogSetting();
    private static final double[] BIOME_KERNEL = {0, 1, 4, 6, 4, 1, 0};
    private static final int[] AIR_COLORS = new int[216];
    private static final int[] WATER_COLORS = new int[216];
    private static final boolean[] SWAMP = new boolean[216];
    private static final int OVERWORLD_FOG_COLOR = 0xC0D8FF;
    private static final BlockPos.MutableBlockPos SAMPLE_POS = new BlockPos.MutableBlockPos();
    private static World sampledWorld;
    private static long sampledTick;
    private static int sampleX;
    private static int sampleY;
    private static int sampleZ;
    private static World rainWorld;
    private static float previousRainFog;
    private static float rainFog;
    private static float tickStartVignette;
    private static boolean airFog;
    private static boolean cylindricalDistanceFog;
    private static boolean skyCaptured;
    private static int skyTexture;
    private static int skyWidth;
    private static int skyHeight;
    private static boolean unavailable;
    private static int program;
    private static int viewToWorldUniform;
    private static int fogRangeUniform;
    private static int fogModeUniform;
    private static int chunkVisibilityUniform;
    private static int cylindricalUniform;
    private static int skySizeUniform;
    private static int terrainProjectionUniform;
    private static int cloudsProjectionUniform;
    private static int hasCloudsUniform;
    private static float environmentalStart;
    private static float environmentalEnd;
    private static float distanceStart;
    private static float distanceEnd;
    private static float baseDistanceStart;
    private static EntityViewRenderEvent.RenderFogEvent airFogSetupEvent;
    private static boolean distanceFogInFixedPipeline;
    private static EntityViewRenderEvent.RenderFogEvent multiplierEvent;
    private static float startMultiplier;
    private static EntityViewRenderEvent.RenderFogEvent distanceOverrideEvent;
    private static float overrideStart;
    private static float overrideEnd;

    private ModernFogRendering() {
    }

    public static boolean usesWeatherVignette(World world) {
        return FFDConfig.modernAtmosphericFog && world.provider.getDimension() == 0
                && world.provider.hasSkyLight() && world.getRainStrength(1.0F) > 0.0F;
    }

    public static void updateFrameVignette(GuiIngame hud, float brightness) {
        hud.prevVignetteBrightness = frameVignetteBrightness(brightness, hud);
    }

    public static float frameVignetteBrightness(float brightness, GuiIngame hud) {
        World world = Minecraft.getMinecraft().world;
        return EndFlashClient.isEnabled(world) || usesWeatherVignette(world)
                ? hud.prevVignetteBrightness : brightness;
    }

    public static void updateVignette(Minecraft minecraft, Entity view) {
        updateVignette(minecraft, view, minecraft.ingameGUI.prevVignetteBrightness);
    }

    private static void updateVignette(Minecraft minecraft, Entity view, float previousBrightness) {
        World world = view.world;
        boolean end = EndFlashClient.isEnabled(world);
        if (!end && !usesWeatherVignette(world)) return;
        BlockPos eyes = new BlockPos(view.posX, view.posY + view.getEyeHeight(), view.posZ);
        int packed = world.getCombinedLight(eyes, 0);
        int sky = (packed >> 20 & 15) - (end ? 0 : world.calculateSkylightSubtracted(1.0F));
        float light = Math.max(sky, packed >> 4 & 15) / 15.0F;
        float darkness = (end ? 0.75F : 1.0F) * (1.0F - light / (4.0F - 3.0F * light));
        minecraft.ingameGUI.prevVignetteBrightness = previousBrightness + (darkness - previousBrightness) * 0.01F;
    }

    @SubscribeEvent
    public static void updateWeather(TickEvent.ClientTickEvent event) {
        Minecraft minecraft = Minecraft.getMinecraft();
        if (event.phase == TickEvent.Phase.START) {
            tickStartVignette = minecraft.ingameGUI.prevVignetteBrightness;
            return;
        }
        if (minecraft.world == null) sampledWorld = null;
        if (rainWorld != minecraft.world) {
            rainWorld = minecraft.world;
            previousRainFog = 0.0F;
            rainFog = 0.0F;
        }
        Entity view = minecraft.getRenderViewEntity();
        if (view == null || minecraft.world == null || minecraft.isGamePaused()) return;
        updateVignette(minecraft, view, tickStartVignette);
        if (!FFDConfig.modernAtmosphericFog) return;
        BlockPos position = new BlockPos(ActiveRenderInfo.projectViewFromEntity(view, 1.0F));
        float exposure = MathHelper.clamp((view.world.getLightFor(EnumSkyBlock.SKY, position) - 8.0F) / 7.0F, 0.0F, 1.0F);
        Biome biome = view.world.getBiome(position);
        float precipitation = biome.canRain() || biome.getEnableSnow() ? 1.0F : 0.5F;
        previousRainFog = rainFog;
        rainFog += (view.world.getRainStrength(1.0F) * exposure * precipitation - rainFog) * 0.2F;
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void applyBiomeFog(EntityViewRenderEvent.FogColors event) {
        if (!isOrdinaryAir(event)) return;
        Entity view = event.getEntity();
        World world = view.world;
        if (world.provider.getDimension() == -1) return;
        float partialTicks = (float) event.getRenderPartialTicks();
        Vec3d position = ActiveRenderInfo.projectViewFromEntity(view, partialTicks);
        BlockPos camera = new BlockPos(position);
        int color = FFDConfig.smoothBiomeFog ? sampleBiomeFog(world, position, false).color
                : airColor(world.getBiome(camera), FFDVerticalBiomeManager.getBiome(world, camera));
        if (color == OVERWORLD_FOG_COLOR) return;
        float baseRed = (OVERWORLD_FOG_COLOR >> 16 & 255) / 255.0F;
        float baseGreen = (OVERWORLD_FOG_COLOR >> 8 & 255) / 255.0F;
        event.setRed(event.getRed() * (color >> 16 & 255) / (255.0F * baseRed));
        event.setGreen(event.getGreen() * (color >> 8 & 255) / (255.0F * baseGreen));
        event.setBlue(event.getBlue() * (color & 255) / 255.0F);
    }

    static BiomeFog sampleBiomeFog(World world, Vec3d position, boolean water) {
        double qx = position.x * 0.25 - 0.5;
        double qy = position.y * 0.25 - 0.5;
        double qz = position.z * 0.25 - 0.5;
        int x = MathHelper.floor(qx);
        int y = MathHelper.floor(qy);
        int z = MathHelper.floor(qz);
        if (sampledWorld != world || sampledTick != world.getTotalWorldTime() || sampleX != x || sampleY != y || sampleZ != z) {
            sampledWorld = world;
            sampledTick = world.getTotalWorldTime();
            sampleX = x;
            sampleY = y;
            sampleZ = z;
            boolean caveBiomes = FFDHeightHooks.isExtended(world) || DeepCaves.isDeepCaves(world);
            for (int dx = 0; dx < 6; ++dx) {
                for (int dz = 0; dz < 6; ++dz) {
                    SAMPLE_POS.setPos((x + dx - 2) * 4 + 2, (y - 2) * 4 + 2, (z + dz - 2) * 4 + 2);
                    Biome biome = world.getBiome(SAMPLE_POS);
                    boolean swamp = biome == Biomes.SWAMPLAND || biome == Biomes.MUTATED_SWAMPLAND
                            || biome instanceof BiomeModernMangroveSwamp;
                    for (int dy = 0; dy < 6; ++dy) {
                        SAMPLE_POS.setY((y + dy - 2) * 4 + 2);
                        FFDVerticalBiome vertical = caveBiomes ? FFDVerticalBiomeManager.getBiome(world, SAMPLE_POS) : FFDVerticalBiome.NONE;
                        int index = (dx * 6 + dz) * 6 + dy;
                        AIR_COLORS[index] = airColor(biome, vertical);
                        WATER_COLORS[index] = waterColor(biome, vertical);
                        SWAMP[index] = swamp;
                    }
                }
            }
        }
        double red = 0.0;
        double green = 0.0;
        double blue = 0.0;
        double swamp = 0.0;
        double total = 0.0;
        int[] colors = water ? WATER_COLORS : AIR_COLORS;
        for (int dx = 0; dx < 6; ++dx) {
            double wx = weight(dx, qx - x);
            for (int dz = 0; dz < 6; ++dz) {
                double wxz = wx * weight(dz, qz - z);
                for (int dy = 0; dy < 6; ++dy) {
                    double w = wxz * weight(dy, qy - y);
                    int index = (dx * 6 + dz) * 6 + dy;
                    int color = colors[index];
                    red += w * (color >> 16 & 255);
                    green += w * (color >> 8 & 255);
                    blue += w * (color & 255);
                    if (SWAMP[index]) swamp += w;
                    total += w;
                }
            }
        }
        int color = (int) Math.round(red / total) << 16
                | (int) Math.round(green / total) << 8 | (int) Math.round(blue / total);
        return new BiomeFog(color, 1.0F - 0.15F * (float) (swamp / total));
    }

    public static double weight(int index, double fraction) {
        return BIOME_KERNEL[index + 1] + (BIOME_KERNEL[index] - BIOME_KERNEL[index + 1]) * fraction;
    }

    public static int airColor(Biome biome, FFDVerticalBiome vertical) {
        if (vertical == FFDVerticalBiome.ICE_CAVES) return 0x14559B;
        if (vertical == FFDVerticalBiome.SULFUR_CAVES) return 0x8CB831;
        if (biome instanceof BiomePaleGarden) return BiomePaleGarden.FOG_COLOR;
        if (biome instanceof BiomeDappledForest) return BiomeDappledForest.FOG_COLOR;
        return OVERWORLD_FOG_COLOR;
    }

    static int waterFogColor(World world, BlockPos pos) {
        return waterColor(world.getBiome(pos), FFDVerticalBiomeManager.getBiome(world, pos));
    }

    public static int waterColor(Biome biome, FFDVerticalBiome vertical) {
        if (vertical == FFDVerticalBiome.ICE_CAVES) return 0x14559B;
        if (vertical == FFDVerticalBiome.SULFUR_CAVES) return 0x17543C;
        return ModernWaterRendering.fogColor(biome);
    }

    static final class BiomeFog {
        final int color;
        final float waterDistanceMultiplier;

        BiomeFog(int color, float waterDistanceMultiplier) {
            this.color = color;
            this.waterDistanceMultiplier = waterDistanceMultiplier;
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void setupAirFog(EntityViewRenderEvent.RenderFogEvent event) {
        airFogSetupEvent = event;
        distanceFogInFixedPipeline = false;
        if (event.getFogMode() < 0) return;
        airFog = false;
        AirFogMode mode = getAirFogMode(event);
        distanceFogInFixedPipeline = mode == AirFogMode.DISTANCE;
        if (mode == AirFogMode.NONE) return;

        float far = event.getFarPlaneDistance();
        cylindricalDistanceFog = FFDConfig.modernRenderDistanceFog;
        baseDistanceStart = cylindricalDistanceFog ? far - MathHelper.clamp(far / 10.0F, 4.0F, 64.0F) : far * 0.75F;
        distanceStart = baseDistanceStart;
        distanceEnd = far;
        environmentalStart = NO_FOG;
        environmentalEnd = airFogEnvironmentalEnd(event);
        if (FFDConfig.modernAtmosphericFog) {
            boolean nether = event.getEntity().world.provider.getDimension() == -1;
            float rain = interpolatedRainFog(event);
            environmentalStart = (nether ? 10.0F : 0.0F) - 160.0F * rain;
            if (mode == AirFogMode.FORCED_ENVIRONMENT) environmentalEnd = 96.0F;
        } else if (mode == AirFogMode.FORCED_ENVIRONMENT) {
            environmentalStart = GL11.glGetFloat(GL11.GL_FOG_START);
            environmentalEnd = GL11.glGetFloat(GL11.GL_FOG_END);
        }
        airFog = true;

        if (!distanceFogInFixedPipeline) {
            GlStateManager.setFogStart(environmentalStart);
            GlStateManager.setFogEnd(environmentalEnd);
        } else {
            if (multiplierEvent == event) {
                applyRenderDistanceStartMultiplier();
            } else if (cylindricalDistanceFog) {
                GlStateManager.setFogStart(distanceStart);
            }
            if (cylindricalDistanceFog) {
                GlStateManager.setFogEnd(distanceEnd);
            }
        }
    }

    public static void setDistances(EntityViewRenderEvent.RenderFogEvent event, float start, float end) {
        if (!Float.isFinite(start) || !Float.isFinite(end) || start >= end) {
            throw new IllegalArgumentException("Fog distances must be finite with start below end");
        }
        distanceOverrideEvent = Objects.requireNonNull(event, "event");
        overrideStart = start;
        overrideEnd = end;
    }

    public static void setRenderDistanceStartMultiplier(EntityViewRenderEvent.RenderFogEvent event, float multiplier) {
        trySetRenderDistanceStartMultiplier(event, multiplier);
    }

    public static boolean trySetRenderDistanceStartMultiplier(EntityViewRenderEvent.RenderFogEvent event, float multiplier) {
        if (!Float.isFinite(multiplier) || multiplier > 1.0F) {
            throw new IllegalArgumentException("Air fog start multiplier must be finite and at most 1");
        }
        if (distanceOverrideEvent == event) return false;
        boolean setupComplete = airFogSetupEvent == event;
        if (setupComplete ? !distanceFogInFixedPipeline : getAirFogMode(event) != AirFogMode.DISTANCE) return false;
        multiplierEvent = event;
        startMultiplier = multiplier;
        if (setupComplete) applyRenderDistanceStartMultiplier();
        return true;
    }

    private static void applyRenderDistanceStartMultiplier() {
        distanceStart = (float) MathHelper.clamp((double) baseDistanceStart * startMultiplier,
                -Float.MAX_VALUE, Float.MAX_VALUE);
        GlStateManager.setFogStart(distanceStart);
    }

    private enum AirFogMode {
        NONE, DISTANCE, ENVIRONMENT, FORCED_ENVIRONMENT
    }

    private static AirFogMode getAirFogMode(EntityViewRenderEvent.RenderFogEvent event) {
        if (event.getFogMode() < 0
                || !FFDConfig.modernAtmosphericFog && !FFDConfig.modernRenderDistanceFog && !FFDConfig.improvedSkyFog
                || !isOrdinaryAir(event) || DarknessClientEffects.isActive(event.getEntity())) {
            return AirFogMode.NONE;
        }
        Entity view = event.getEntity();
        if (view.world.provider.getDimension() == -1 || Minecraft.getMinecraft().ingameGUI.getBossOverlay().shouldCreateFog()) {
            return AirFogMode.FORCED_ENVIRONMENT;
        }
        if (isOptiFineFogOff() || view.world.provider.doesXZShowFog(MathHelper.floor(view.posX), MathHelper.floor(view.posZ))) {
            return AirFogMode.NONE;
        }
        return airFogEnvironmentalEnd(event) < event.getFarPlaneDistance() ? AirFogMode.ENVIRONMENT : AirFogMode.DISTANCE;
    }

    private static float airFogEnvironmentalEnd(EntityViewRenderEvent.RenderFogEvent event) {
        return FFDConfig.modernAtmosphericFog ? Math.max(96.0F, 1024.0F - 256.0F * interpolatedRainFog(event)) : NO_FOG + 1.0F;
    }

    private static float interpolatedRainFog(EntityViewRenderEvent.RenderFogEvent event) {
        return previousRainFog + (rainFog - previousRainFog) * (float) event.getRenderPartialTicks();
    }

    public static void setupDarknessFog(int mode, float partialTicks, float far) {
        EntityViewRenderEvent.RenderFogEvent event = airFogSetupEvent;
        airFogSetupEvent = null;
        boolean override = event != null && event == distanceOverrideEvent && event.getFogMode() == mode;
        distanceOverrideEvent = null;
        if (override) {
            GlStateManager.setFog(GlStateManager.FogMode.LINEAR);
            GlStateManager.setFogStart(overrideStart);
            GlStateManager.setFogEnd(overrideEnd);
            if (mode < 0) return;
            environmentalStart = distanceStart = overrideStart;
            environmentalEnd = distanceEnd = overrideEnd;
            cylindricalDistanceFog = FFDConfig.modernRenderDistanceFog;
            airFog = true;
            return;
        }
        if (mode >= 0 && event == null) airFog = false;
        Minecraft minecraft = Minecraft.getMinecraft();
        Entity view = minecraft.getRenderViewEntity();
        if (!DarknessClientEffects.isActive(view)
                || !DarknessClientEffects.usesFog(view,
                        ActiveRenderInfo.getBlockStateAtEntityViewpoint(minecraft.world, view, partialTicks))) return;

        float blend = DarknessClientEffects.darkness(view, partialTicks);
        float end = far + (15.0F - far) * blend;
        float start = end * 0.75F;
        GlStateManager.setFog(GlStateManager.FogMode.LINEAR);
        GlStateManager.setFogStart(mode < 0 ? 0.0F : start);
        GlStateManager.setFogEnd(end);
        if (mode < 0) return;

        environmentalStart = start;
        environmentalEnd = end;
        distanceStart = far - MathHelper.clamp(far / 10.0F, 4.0F, 64.0F);
        distanceEnd = far;
        cylindricalDistanceFog = true;
        airFog = true;
    }

    public static void renderHand(ItemRenderer renderer, float partialTicks) {
        if (!airFog || !FFDConfig.modernAtmosphericFog || !canUseTerrainProgram()) {
            renderer.renderItemInFirstPerson(partialTicks);
            return;
        }
        boolean fogEnabled = GL11.glIsEnabled(GL11.GL_FOG);
        float start = GL11.glGetFloat(GL11.GL_FOG_START);
        float end = GL11.glGetFloat(GL11.GL_FOG_END);
        GlStateManager.enableFog();
        GlStateManager.setFogStart(environmentalStart);
        GlStateManager.setFogEnd(environmentalEnd);
        try {
            renderer.renderItemInFirstPerson(partialTicks);
        } finally {
            GlStateManager.setFogStart(start);
            GlStateManager.setFogEnd(end);
            if (!fogEnabled) GlStateManager.disableFog();
        }
    }

    public static boolean isOrdinaryAir(EntityViewRenderEvent event) {
        return isOrdinaryAir(event.getEntity(), event.getState());
    }

    public static boolean isOrdinaryAir(Entity view, IBlockState state) {
        Material material = state.getMaterial();
        return material != Material.WATER && material != Material.LAVA && state.getBlock() != FFDBlocks.POWDER_SNOW
                && (!(view instanceof EntityLivingBase) || !((EntityLivingBase) view).isPotionActive(MobEffects.BLINDNESS));
    }

    public static void beginWorldPass() {
        airFog = false;
        airFogSetupEvent = null;
        distanceFogInFixedPipeline = false;
        multiplierEvent = null;
        distanceOverrideEvent = null;
        skyCaptured = false;
        ModernChunkFade.beginWorldPass();
        if (FFDConfig.improvedTransparency) ModernTransparencyRendering.beginWorldPass();
    }

    public static void captureSky(float partialTicks) {
        if (!FFDConfig.improvedSkyFog) return;
        Minecraft minecraft = Minecraft.getMinecraft();
        Entity view = minecraft.getRenderViewEntity();
        if (!isOrdinaryAir(view, ActiveRenderInfo.getBlockStateAtEntityViewpoint(minecraft.world, view, partialTicks))
                || DarknessClientEffects.isActive(view) || !canUseTerrainProgram()) return;
        int width = minecraft.displayWidth;
        int height = minecraft.displayHeight;
        if (width <= 0 || height <= 0) return;
        if (skyTexture == 0) skyTexture = GlStateManager.generateTexture();
        int activeTexture = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);
        GlStateManager.setActiveTexture(SKY_TEXTURE_UNIT);
        int previousTexture = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        GlStateManager.bindTexture(skyTexture);
        try {
            if (width != skyWidth || height != skyHeight) {
                GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
                GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
                GL11.glCopyTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGB8, 0, 0, width, height, 0);
                skyWidth = width;
                skyHeight = height;
            } else {
                GL11.glCopyTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, 0, 0, width, height);
            }
            skyCaptured = true;
        } finally {
            GlStateManager.bindTexture(previousTexture);
            GlStateManager.setActiveTexture(activeTexture);
        }
    }

    public static int renderLayer(RenderGlobal renderer, BlockRenderLayer layer, double partialTicks, int pass, Entity view) {
        if (layer == BlockRenderLayer.SOLID && FFDConfig.improvedTransparency) ModernTransparencyRendering.beginTerrain();
        if (layer == BlockRenderLayer.TRANSLUCENT && FFDConfig.improvedTransparency
                && ModernTransparencyRendering.isActive()) {
            return ModernTransparencyRendering.renderLayer(renderer, layer, partialTicks, pass, view);
        }
        return renderLegacyLayer(renderer, layer, partialTicks, pass, view);
    }

    static int renderLegacyLayer(RenderGlobal renderer, BlockRenderLayer layer, double partialTicks, int pass, Entity view) {
        boolean fog = terrainFogEnabled(view, partialTicks);
        if ((!airFog || !fog) && !ModernChunkFade.isFading() || !canUseTerrainProgram() || !loadProgram()) {
            return renderer.renderBlockLayer(layer, partialTicks, pass, view);
        }
        int previousSkyTexture = 0;
        int previousCloudColor = 0;
        int previousCloudDepth = 0;
        boolean cloudBackground = skyCaptured && FFDConfig.improvedTransparency
                && ModernTransparencyRendering.hasCloudBackground();
        if (skyCaptured) {
            GlStateManager.setActiveTexture(SKY_TEXTURE_UNIT);
            previousSkyTexture = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
            GlStateManager.bindTexture(skyTexture);
            if (cloudBackground) {
                previousCloudColor = bindFogTexture(GL13.GL_TEXTURE3, ModernTransparencyRendering.cloudColorTexture());
                previousCloudDepth = bindFogTexture(GL13.GL_TEXTURE4, ModernTransparencyRendering.cloudDepthTexture());
            }
            GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
        }
        GL20.glUseProgram(program);
        try {
            setTerrainFog(viewToWorldUniform, fogRangeUniform, cylindricalUniform, skySizeUniform);
            GL20.glUniform1i(fogModeUniform, getFogMode(fog));
            GL20.glUniform1i(hasCloudsUniform, cloudBackground ? 1 : 0);
            if (cloudBackground) {
                GL11.glGetFloat(GL11.GL_PROJECTION_MATRIX, PROJECTION);
                GL20.glUniform2f(terrainProjectionUniform, PROJECTION.get(14), PROJECTION.get(10));
                ModernTransparencyRendering.setCloudProjection(cloudsProjectionUniform);
            }
            return ModernChunkFade.renderLayer(renderer, layer, partialTicks, pass, view, chunkVisibilityUniform);
        } finally {
            GL20.glUseProgram(0);
            if (skyCaptured) {
                if (cloudBackground) {
                    bindFogTexture(GL13.GL_TEXTURE3, previousCloudColor);
                    bindFogTexture(GL13.GL_TEXTURE4, previousCloudDepth);
                }
                GlStateManager.setActiveTexture(SKY_TEXTURE_UNIT);
                GlStateManager.bindTexture(previousSkyTexture);
                GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
            }
        }
    }

    public static int bindFogTexture(int unit, int texture) {
        GlStateManager.setActiveTexture(unit);
        int previous = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        GlStateManager.bindTexture(texture);
        return previous;
    }

    static void setTerrainFog(int rotation, int ranges, int cylindrical, int skySize) {
        GL11.glGetFloat(GL11.GL_MODELVIEW_MATRIX, MATRIX);
        INVERSE_ROTATION.clear();
        for (int row = 0; row < 3; ++row) {
            for (int column = 0; column < 3; ++column) {
                INVERSE_ROTATION.put(MATRIX.get(row * 4 + column));
            }
        }
        INVERSE_ROTATION.flip();
        GL20.glUniformMatrix3(rotation, false, INVERSE_ROTATION);
        GL20.glUniform4f(ranges, environmentalStart, environmentalEnd, distanceStart, distanceEnd);
        GL20.glUniform1i(cylindrical, cylindricalDistanceFog ? 1 : 0);
        GL20.glUniform2f(skySize, skyCaptured ? skyWidth : 0.0F, skyCaptured ? skyHeight : 0.0F);
    }

    static int getFogMode(boolean fog) {
        if (!fog) return 0;
        if (airFog) return 1;
        int mode = GL11.glGetInteger(GL11.GL_FOG_MODE);
        return mode == GL11.GL_EXP ? 3 : mode == GL11.GL_EXP2 ? 4 : 2;
    }

    static boolean terrainFogEnabled(Entity view, double partialTicks) {
        if (!GL11.glIsEnabled(GL11.GL_FOG)) return false;
        if (!isOptiFineFogOff() || view.world.provider.getDimension() == -1 || DarknessClientEffects.isActive(view)
                || Minecraft.getMinecraft().ingameGUI.getBossOverlay().shouldCreateFog()
                || view.world.provider.doesXZShowFog(MathHelper.floor(view.posX), MathHelper.floor(view.posZ))) {
            return true;
        }
        return !isOrdinaryAir(view, ActiveRenderInfo.getBlockStateAtEntityViewpoint(view.world, view, (float) partialTicks));
    }

    private static Method findOptiFineFogSetting() {
        try {
            return Class.forName("Config", false, ModernFogRendering.class.getClassLoader()).getMethod("isFogOff");
        } catch (ReflectiveOperationException | LinkageError unavailable) {
            return null;
        }
    }

    private static boolean isOptiFineFogOff() {
        if (OPTIFINE_FOG_OFF == null) return false;
        try {
            return (Boolean) OPTIFINE_FOG_OFF.invoke(null);
        } catch (ReflectiveOperationException unavailable) {
            return false;
        }
    }

    static int getSkyTexture() {
        return skyCaptured ? skyTexture : 0;
    }

    public static boolean canUseTerrainProgram() {
        return !unavailable && GLContext.getCapabilities().OpenGL21
                && GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM) == 0;
    }

    public static boolean loadProgram() {
        if (program != 0) return true;
        int vertex = 0;
        int fragment = 0;
        int linked = 0;
        try {
            vertex = compile(GL20.GL_VERTEX_SHADER, "modern_fog.vsh");
            fragment = compile(GL20.GL_FRAGMENT_SHADER, "modern_fog.fsh");
            linked = GL20.glCreateProgram();
            GL20.glAttachShader(linked, vertex);
            GL20.glAttachShader(linked, fragment);
            GL20.glLinkProgram(linked);
            if (GL20.glGetProgrami(linked, GL20.GL_LINK_STATUS) == GL11.GL_FALSE) {
                throw new IOException(GL20.glGetProgramInfoLog(linked, 4096));
            }
            viewToWorldUniform = GL20.glGetUniformLocation(linked, "ViewToWorld");
            fogRangeUniform = GL20.glGetUniformLocation(linked, "FogRange");
            fogModeUniform = GL20.glGetUniformLocation(linked, "FogMode");
            chunkVisibilityUniform = GL20.glGetUniformLocation(linked, "ChunkVisibility");
            cylindricalUniform = GL20.glGetUniformLocation(linked, "CylindricalFog");
            skySizeUniform = GL20.glGetUniformLocation(linked, "SkySize");
            terrainProjectionUniform = GL20.glGetUniformLocation(linked, "TerrainProjection");
            cloudsProjectionUniform = GL20.glGetUniformLocation(linked, "CloudsProjection");
            hasCloudsUniform = GL20.glGetUniformLocation(linked, "HasClouds");
            GL20.glUseProgram(linked);
            GL20.glUniform1i(GL20.glGetUniformLocation(linked, "BlockAtlas"), 0);
            GL20.glUniform1i(GL20.glGetUniformLocation(linked, "Lightmap"), 1);
            GL20.glUniform1i(GL20.glGetUniformLocation(linked, "Sky"), 2);
            GL20.glUniform1i(GL20.glGetUniformLocation(linked, "CloudsColor"), 3);
            GL20.glUniform1i(GL20.glGetUniformLocation(linked, "CloudsDepth"), 4);
            GL20.glUseProgram(0);
            program = linked;
            return true;
        } catch (IOException ex) {
            if (linked != 0) GL20.glDeleteProgram(linked);
            unavailable = true;
            LogManager.getLogger().warn("Unable to load modern terrain fog shader", ex);
            return false;
        } finally {
            if (vertex != 0) GL20.glDeleteShader(vertex);
            if (fragment != 0) GL20.glDeleteShader(fragment);
        }
    }

    static int compile(int type, String name) throws IOException {
        String source;
        ResourceLocation location = new ResourceLocation(FarmerFutureDelight.MODID, "shaders/program/" + name);
        try (IResource resource = Minecraft.getMinecraft().getResourceManager().getResource(location)) {
            source = IOUtils.toString(resource.getInputStream(), StandardCharsets.UTF_8);
        }
        int shader = GL20.glCreateShader(type);
        GL20.glShaderSource(shader, source);
        GL20.glCompileShader(shader);
        if (GL20.glGetShaderi(shader, GL20.GL_COMPILE_STATUS) == GL11.GL_FALSE) {
            String log = GL20.glGetShaderInfoLog(shader, 4096);
            GL20.glDeleteShader(shader);
            throw new IOException(name + ": " + log);
        }
        return shader;
    }
}
