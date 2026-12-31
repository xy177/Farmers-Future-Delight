package xy177.farmersfuturedelight.client;

import java.io.File;
import java.io.IOException;
import java.util.List;
import java.util.Map;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ActiveRenderInfo;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.color.BlockColors;
import net.minecraft.client.renderer.color.IBlockColor;
import net.minecraft.client.resources.IResourcePack;
import net.minecraft.client.resources.IResource;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.MobEffects;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.BiomeColorHelper;
import net.minecraftforge.client.event.ColorHandlerEvent;
import net.minecraftforge.client.event.EntityViewRenderEvent;
import net.minecraftforge.client.event.TextureStitchEvent;
import net.minecraftforge.client.resource.VanillaResourceType;
import net.minecraft.init.Biomes;
import net.minecraftforge.fml.client.FMLClientHandler;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.ObfuscationReflectionHelper;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.registries.IRegistryDelegate;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.api.WaterloggedBlockApi;
import xy177.farmersfuturedelight.common.FFDConfig;
import xy177.farmersfuturedelight.common.biome.BiomeModernMangroveSwamp;
import xy177.farmersfuturedelight.common.biome.ModernWaterBiome;
import xy177.farmersfuturedelight.common.registry.FFDPotions;
import xy177.farmersfuturedelight.common.world.biome.FFDVerticalBiome;
import xy177.farmersfuturedelight.common.world.biome.FFDVerticalBiomeManager;
import xy177.farmersfuturedelight.common.world.deep.DeepCaves;
import xy177.farmersfuturedelight.core.FFDHeightHooks;

@Mod.EventBusSubscriber(modid = FarmerFutureDelight.MODID, value = Side.CLIENT)
public final class ModernWaterRendering {
    private static final int LEGACY_DEFAULT_WATER_COLOR = 0xFFFFFF;
    private static final int MODERN_DEFAULT_WATER_COLOR = 0x3F76E4;
    private static final int MODERN_DEFAULT_FOG_COLOR = 0x050533;
    private static final int MODERN_SWAMP_WATER_COLOR = 0x617B64;
    private static final int MODERN_SWAMP_FOG_COLOR = 0x232317;
    private static final int MODERN_FROZEN_WATER_COLOR = 0x3938C9;
    private static final int LEGACY_PERCEIVED_WATER_COLOR = 0x2B3BF4;
    private static final String PACK_NAME = "farmers_future_delight_modern_water";
    private static final int WATER_BLEND_RADIUS = 2;
    private static EntityPlayer trackedPlayer;
    private static int timeUnderwater;
    private static IBlockColor externalWaterColor;
    private static volatile boolean modernWaterTextures;

    private ModernWaterRendering() {
    }

    public static boolean isModernEnabled() {
        return FFDConfig.waterVisualMode == FFDConfig.WaterVisualMode.MODERN;
    }

    public static boolean usesModernWaterTextures() {
        return modernWaterTextures;
    }

    public static boolean isThirdPersonCameraUnderwater() {
        Minecraft minecraft = Minecraft.getMinecraft();
        return minecraft.gameSettings.thirdPersonView != 0
                && isCameraInMaterial(minecraft.getRenderViewEntity(), Material.WATER);
    }

    public static boolean isCameraInMaterial(Entity entity, Material material) {
        if (entity == null || entity.world == null) {
            return false;
        }
        Minecraft minecraft = Minecraft.getMinecraft();
        if (minecraft.gameSettings.thirdPersonView == 0
                || minecraft.getRenderViewEntity() != entity) {
            if (entity.isInsideOfMaterial(material)) {
                return true;
            }
        }
        IBlockState state = ActiveRenderInfo.getBlockStateAtEntityViewpoint(
                entity.world, entity, minecraft.getRenderPartialTicks());
        return state != null && state.getMaterial() == material;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void stitchWaterTextures(TextureStitchEvent.Pre event) {
        if (event.getMap() != Minecraft.getMinecraft().getTextureMapBlocks()) {
            return;
        }
        modernWaterTextures = isModernEnabled() && !AquaAcrobaticsWaterCompat.isEnabled()
                && isDefaultWaterResource("water_still") && isDefaultWaterResource("water_flow");
        if (modernWaterTextures) {
            event.getMap().registerSprite(new ResourceLocation(FarmerFutureDelight.MODID,
                    "blocks/modern_water_still"));
            event.getMap().registerSprite(new ResourceLocation(FarmerFutureDelight.MODID,
                    "blocks/modern_water_flow"));
        }
    }

    public static boolean isDefaultWaterResource(String name) {
        try (IResource resource = Minecraft.getMinecraft().getResourceManager().getResource(
                new ResourceLocation("minecraft", "textures/blocks/" + name + ".png"))) {
            return "Default".equals(resource.getResourcePackName());
        } catch (IOException exception) {
            return false;
        }
    }

    public static String waterTexture(String original) {
        if (modernWaterTextures) {
            if ("minecraft:blocks/water_still".equals(original)) {
                return FarmerFutureDelight.MODID + ":blocks/modern_water_still";
            }
            if ("minecraft:blocks/water_flow".equals(original)) {
                return FarmerFutureDelight.MODID + ":blocks/modern_water_flow";
            }
        }
        return original;
    }

    public static int renderedWaterColor(int original, IBlockAccess world, IBlockState state,
            BlockPos pos) {
        return modernWaterTextures && state.getMaterial() == Material.WATER
                ? getWaterColor(world, pos) : original;
    }

    public static void installResourcePack(File source) {
        if (!isModernEnabled() || AquaAcrobaticsWaterCompat.isEnabled()) {
            return;
        }
        Minecraft minecraft = Minecraft.getMinecraft();
        List<IResourcePack> packs = ObfuscationReflectionHelper.getPrivateValue(
                Minecraft.class, minecraft, "field_110449_ao");
        for (IResourcePack pack : packs) {
            if (PACK_NAME.equals(pack.getPackName())) {
                return;
            }
        }
        packs.add(new ModernWaterResourcePack(source));
        FMLClientHandler.instance().refreshResources(VanillaResourceType.TEXTURES);
    }

    public static void registerWaterBlockColors(ColorHandlerEvent.Block event) {
        if (AquaAcrobaticsWaterCompat.isEnabled()) {
            return;
        }
        BlockColors blockColors = event.getBlockColors();
        Map<IRegistryDelegate<Block>, IBlockColor> handlers =
                ObfuscationReflectionHelper.getPrivateValue(BlockColors.class, blockColors,
                        "blockColorMap", "field_186725_a");
        for (Block block : new Block[]{Blocks.WATER, Blocks.FLOWING_WATER}) {
            IBlockColor original = handlers.get(block.delegate);
            boolean customHandler = original != null && !original.getClass().getName()
                    .startsWith("net.minecraft.client.renderer.color.BlockColors$");
            if (customHandler && externalWaterColor == null) {
                externalWaterColor = original;
            }
        }
    }

    public static int getWaterColor(IBlockAccess world, BlockPos pos) {
        if (externalWaterColor != null) {
            int color = externalWaterColor.colorMultiplier(
                    Blocks.WATER.getDefaultState(), world, pos, 0);
            if (color != -1) {
                return color & 0xFFFFFF;
            }
        }
        if (!modernWaterTextures) {
            return OptiFineWaterColorCompat.getColor(world, pos,
                    BiomeColorHelper.getWaterColorAtPos(world, pos));
        }
        return OptiFineWaterColorCompat.getColor(world, pos, getBiomeWaterColor(world, pos));
    }

    public static int getBiomeWaterColor(IBlockAccess world, BlockPos pos) {
        World renderWorld = world instanceof World ? (World) world : Minecraft.getMinecraft().world;
        boolean caveBiomes = FFDHeightHooks.isExtended(renderWorld) || DeepCaves.isDeepCaves(renderWorld);
        int red = 0;
        int green = 0;
        int blue = 0;
        BlockPos.MutableBlockPos sample = new BlockPos.MutableBlockPos();
        for (int x = -WATER_BLEND_RADIUS; x <= WATER_BLEND_RADIUS; x++) {
            for (int z = -WATER_BLEND_RADIUS; z <= WATER_BLEND_RADIUS; z++) {
                sample.setPos(pos.getX() + x, pos.getY(), pos.getZ() + z);
                Biome biome = world.getBiome(sample);
                FFDVerticalBiome vertical = caveBiomes ? FFDVerticalBiomeManager.getBiome(renderWorld, sample)
                        : FFDVerticalBiome.NONE;
                int color = vertical == FFDVerticalBiome.SULFUR_CAVES ? 0x34BF89
                        : vertical == FFDVerticalBiome.ICE_CAVES ? 0x14559B
                        : modernWaterColor(biome, biome.getWaterColor());
                red += color >> 16 & 255;
                green += color >> 8 & 255;
                blue += color & 255;
            }
        }
        int samples = (WATER_BLEND_RADIUS * 2 + 1) * (WATER_BLEND_RADIUS * 2 + 1);
        int biomeColor = red / samples << 16 | green / samples << 8 | blue / samples;
        return biomeColor;
    }

    @SubscribeEvent
    public static void updateWaterVision(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        EntityPlayer player = Minecraft.getMinecraft().player;
        if (player == null) {
            trackedPlayer = null;
            timeUnderwater = 0;
            return;
        }
        if (player != trackedPlayer) {
            trackedPlayer = player;
            timeUnderwater = 0;
        }
        if (isCameraInMaterial(player, Material.WATER)) {
            timeUnderwater = MathHelper.clamp(timeUnderwater + (player.isSpectator() ? 10 : 1), 0, 600);
        } else {
            timeUnderwater = MathHelper.clamp(timeUnderwater - 10, 0, 600);
        }
    }

    @SubscribeEvent
    public static void renderWaterFogDensity(EntityViewRenderEvent.FogDensity event) {
        Entity entity = event.getEntity();
        if (!FFDConfig.modernUnderwaterFog || AquaAcrobaticsWaterCompat.isEnabled()
                || event.getState().getMaterial() != Material.WATER
                || !isCameraInMaterial(entity, Material.WATER)
                || entity instanceof EntityPlayer
                && ((EntityPlayer) entity).isPotionActive(MobEffects.BLINDNESS)) {
            return;
        }
        float vision = entity instanceof EntityPlayer
                ? waterVision((EntityPlayer) entity, true) : 0.0F;
        float partialTicks = (float) event.getRenderPartialTicks();
        Biome biome = cameraBiome(entity, partialTicks);
        float distance = FFDConfig.smoothBiomeFog
                ? ModernFogRendering.sampleBiomeFog(entity.world,
                        ActiveRenderInfo.projectViewFromEntity(entity, partialTicks), true).waterDistanceMultiplier
                : (biome == Biomes.SWAMPLAND || biome == Biomes.MUTATED_SWAMPLAND || biome instanceof BiomeModernMangroveSwamp
                        ? 0.85F : 1.0F);
        GlStateManager.setFog(GlStateManager.FogMode.LINEAR);
        GlStateManager.setFogStart(-8.0F);
        GlStateManager.setFogEnd(96.0F * distance * (entity instanceof EntityPlayer ? Math.max(0.25F, vision) : 1.0F));
        event.setDensity(0.0F);
        event.setCanceled(true);
    }

    @SubscribeEvent
    public static void renderMangroveAirFogColor(EntityViewRenderEvent.FogColors event) {
        Minecraft minecraft = Minecraft.getMinecraft();
        Entity entity = event.getEntity();
        if (!usesMangroveAirFog(event) || minecraft.gameSettings.anaglyph
                || entity instanceof EntityLivingBase
                && ((EntityLivingBase) entity).isPotionActive(MobEffects.NIGHT_VISION)) {
            return;
        }
        float partialTicks = (float) event.getRenderPartialTicks();
        World world = entity.world;
        float timeFromNoon = Math.abs(Math.floorMod(world.getWorldTime() + 6000L, 24000L) + partialTicks - 12000.0F);
        float day = 1.0F - MathHelper.clamp((timeFromNoon - 5867.0F) / 1803.0F, 0.0F, 1.0F);
        float red = 192.0F / 255.0F * lerp(day, 15.0F / 255.0F, 1.0F);
        float green = 216.0F / 255.0F * lerp(day, 15.0F / 255.0F, 1.0F);
        float blue = lerp(day, 22.0F / 255.0F, 1.0F);
        int chunks = minecraft.gameSettings.renderDistanceChunks;
        if (chunks >= 4) {
            float angle = world.getCelestialAngle(partialTicks);
            float[] sunset = world.provider.calcSunriseSunsetColors(angle, partialTicks);
            if (sunset != null) {
                Vec3d look = entity.getLook(partialTicks);
                float towardSun = (float) look.x * (MathHelper.sin(angle * (float) (Math.PI * 2.0)) > 0.0F ? -1.0F : 1.0F);
                float strength = Math.max(0.0F, towardSun) * sunset[3];
                red = lerp(strength, red, sunset[0]);
                green = lerp(strength, green, sunset[1]);
                blue = lerp(strength, blue, sunset[2]);
            }
        }
        float mix = 1.0F - (float) Math.pow(lerp(Math.min(chunks, 32) / 32.0F, 0.25F, 1.0F), 0.25D);
        float rain = world.getRainStrength(partialTicks);
        float sky = day * (1.0F - world.getThunderStrength(partialTicks) * 0.5F);
        float skyRedGreen = sky * (1.0F - rain * 0.5F);
        event.setRed(lerp(mix, red, 120.0F / 255.0F * skyRedGreen));
        event.setGreen(lerp(mix, green, 167.0F / 255.0F * skyRedGreen));
        event.setBlue(lerp(mix, blue, sky * (1.0F - rain * 0.4F)));
    }

    @SubscribeEvent
    public static void renderMangroveAirFogDistance(EntityViewRenderEvent.RenderFogEvent event) {
        if (event.getFogMode() < 0 || !usesMangroveAirFog(event)) return;
        if (FFDConfig.modernRenderDistanceFog || FFDConfig.modernAtmosphericFog) return;
        float end = event.getFarPlaneDistance();
        GlStateManager.setFogStart(end - MathHelper.clamp(end / 10.0F, 4.0F, 64.0F));
    }

    public static boolean usesMangroveAirFog(EntityViewRenderEvent event) {
        Entity entity = event.getEntity();
        Minecraft minecraft = Minecraft.getMinecraft();
        return event.getState().getMaterial() == Material.AIR
                && !minecraft.ingameGUI.getBossOverlay().shouldCreateFog()
                && (!(entity instanceof EntityLivingBase)
                        || !((EntityLivingBase) entity).isPotionActive(MobEffects.BLINDNESS))
                && cameraBiome(entity, (float) event.getRenderPartialTicks()) instanceof BiomeModernMangroveSwamp;
    }

    public static Biome cameraBiome(Entity entity, float partialTicks) {
        return entity.world.getBiome(new BlockPos(ActiveRenderInfo.projectViewFromEntity(entity, partialTicks)));
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void renderWaterFogColor(EntityViewRenderEvent.FogColors event) {
        Entity entity = event.getEntity();
        if (!FFDConfig.modernUnderwaterFog || AquaAcrobaticsWaterCompat.isEnabled()) {
            return;
        }
        if (event.getState().getMaterial() != Material.WATER
                || !isCameraInMaterial(entity, Material.WATER)
                || !(entity instanceof EntityPlayer)) {
            return;
        }
        EntityPlayer player = (EntityPlayer) entity;
        Vec3d position = ActiveRenderInfo.projectViewFromEntity(entity, event.getRenderPartialTicks());
        int biomeFogColor = FFDConfig.smoothBiomeFog
                ? ModernFogRendering.sampleBiomeFog(entity.world, position, true).color
                : ModernFogRendering.waterFogColor(entity.world, new BlockPos(position));
        float red = (biomeFogColor >> 16 & 255) / 255.0F;
        float green = (biomeFogColor >> 8 & 255) / 255.0F;
        float blue = (biomeFogColor & 255) / 255.0F;
        float vision = waterVision(player, true);
        float brightness = Math.min(1.0F / Math.max(red, 0.0001F),
                Math.min(1.0F / Math.max(green, 0.0001F),
                        1.0F / Math.max(blue, 0.0001F)));
        red = red * (1.0F - vision) + red * brightness * vision;
        green = green * (1.0F - vision) + green * brightness * vision;
        blue = blue * (1.0F - vision) + blue * brightness * vision;
        PotionEffect blindness = player.getActivePotionEffect(MobEffects.BLINDNESS);
        if (blindness != null) {
            float factor = blindness.getDuration() < 20
                    ? 1.0F - blindness.getDuration() / 20.0F : 0.0F;
            factor *= factor;
            red *= factor;
            green *= factor;
            blue *= factor;
        }
        event.setRed(red);
        event.setGreen(green);
        event.setBlue(blue);
    }

    public static int modernWaterColor(Biome biome, int oldColor) {
        if (biome instanceof ModernWaterBiome) {
            return ((ModernWaterBiome) biome).getModernWaterColor();
        }
        ResourceLocation name = biome.getRegistryName();
        if (name != null && "minecraft".equals(name.getResourceDomain())) {
            String path = name.getResourcePath();
            if ("swampland".equals(path) || "mutated_swampland".equals(path)) {
                return MODERN_SWAMP_WATER_COLOR;
            }
            if ("frozen_ocean".equals(path) || "frozen_river".equals(path)) {
                return MODERN_FROZEN_WATER_COLOR;
            }
        }
        return oldColor == LEGACY_DEFAULT_WATER_COLOR
                ? MODERN_DEFAULT_WATER_COLOR : emulateLegacyColor(oldColor);
    }

    static int fogColor(Biome biome) {
        if (biome instanceof ModernWaterBiome) {
            return ((ModernWaterBiome) biome).getModernWaterFogColor();
        }
        ResourceLocation name = biome.getRegistryName();
        if (name != null && "minecraft".equals(name.getResourceDomain())) {
            String path = name.getResourcePath();
            if ("swampland".equals(path) || "mutated_swampland".equals(path)) {
                return MODERN_SWAMP_FOG_COLOR;
            }
        }
        return MODERN_DEFAULT_FOG_COLOR;
    }

    public static int emulateLegacyColor(int color) {
        int red = (color >> 16 & 255) * (LEGACY_PERCEIVED_WATER_COLOR >> 16 & 255) / 255;
        int green = (color >> 8 & 255) * (LEGACY_PERCEIVED_WATER_COLOR >> 8 & 255) / 255;
        int blue = (color & 255) * (LEGACY_PERCEIVED_WATER_COLOR & 255) / 255;
        return red << 16 | green << 8 | blue;
    }

    public static float conduitLightmapVision(EntityLivingBase entity) {
        return entity instanceof EntityPlayer && FFDPotions.hasConduitPower(entity)
                ? waterVision((EntityPlayer) entity,
                        isCameraInMaterial(entity, Material.WATER)) : 0.0F;
    }

    public static float waterVision(EntityPlayer player, boolean cameraInWater) {
        if (player != trackedPlayer || !cameraInWater) {
            return 0.0F;
        }
        if (timeUnderwater >= 600) {
            return 1.0F;
        }
        float initial = MathHelper.clamp(timeUnderwater / 100.0F, 0.0F, 1.0F);
        float remaining = timeUnderwater < 100 ? 0.0F
                : MathHelper.clamp((timeUnderwater - 100.0F) / 500.0F, 0.0F, 1.0F);
        return initial * 0.6F + remaining * 0.4F;
    }

    public static float lerp(float amount, float start, float end) {
        return start + amount * (end - start);
    }
}
