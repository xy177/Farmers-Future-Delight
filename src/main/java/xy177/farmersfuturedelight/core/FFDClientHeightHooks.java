package xy177.farmersfuturedelight.core;

import net.minecraft.block.Block;
import net.minecraft.block.BlockLiquid;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.LoadingScreenRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ActiveRenderInfo;
import net.minecraft.client.renderer.BlockRendererDispatcher;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.RegionRenderCacheBuilder;
import net.minecraft.client.renderer.RenderGlobal;
import net.minecraft.client.renderer.ViewFrustum;
import net.minecraft.client.renderer.block.model.IBakedModel;
import net.minecraft.client.renderer.chunk.RenderChunk;
import net.minecraft.entity.Entity;
import net.minecraft.init.Blocks;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumBlockRenderType;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;
import net.minecraftforge.client.MinecraftForgeClient;
import net.minecraftforge.common.property.IExtendedBlockState;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import xy177.farmersfuturedelight.api.WaterloggedBlockApi;
import xy177.farmersfuturedelight.client.AquaAcrobaticsWaterCompat;
import xy177.farmersfuturedelight.client.FFDLoadingScreenRenderer;
import xy177.farmersfuturedelight.client.ModernWaterRendering;
import xy177.farmersfuturedelight.client.model.WaterloggedPlantBakedModel;
import xy177.farmersfuturedelight.common.FFDCompat;
import xy177.farmersfuturedelight.common.FFDConfig;
import xy177.farmersfuturedelight.common.block.BlockSeaPickle;
import xy177.farmersfuturedelight.common.block.WaterloggedPlantFluid;
import xy177.farmersfuturedelight.common.fluid.FFDStoredFluidStates;
import xy177.farmersfuturedelight.common.world.WorldTypeExtended;
import xy177.farmersfuturedelight.common.world.modern.ModernGenerationSettings;

import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Method;
import java.util.Locale;
import java.util.Properties;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.Semaphore;
import java.util.concurrent.atomic.AtomicBoolean;

public final class FFDClientHeightHooks {
    private static final Logger LOGGER = LogManager.getLogger("FFD Height Core");
    private static final Object SHADER_ALIAS_LOCK = new Object();
    private static final AtomicBoolean MODERN_CONNECTION_PREPARED = new AtomicBoolean();
    private static LoadingScreenRenderer previousIntegratedWorldLoadingScreen;
    private static FFDLoadingScreenRenderer integratedWorldLoadingScreen;
    private static float previousTerrainFov = Float.NaN;
    private static volatile Object shaderAliasPack;
    private static volatile boolean shaderAliasesResolved;
    private static volatile int shaderDrySeaPickleAlias = -1;
    private static volatile int shaderWaterloggedSeaPickleAlias = -1;
    private static final Semaphore NOTHIRIUM_BUFFER_PERMITS =
            new Semaphore(defaultNothiriumBufferPermits(), true);

    private FFDClientHeightHooks() {
    }

    public static IBlockState waterloggedViewpointState(IBlockState viewpoint, World world, Entity entity,
                                                      float partialTicks) {
        if (viewpoint.getMaterial().isLiquid()) return viewpoint;
        Vec3d camera = ActiveRenderInfo.projectViewFromEntity(entity, partialTicks);
        BlockPos pos = new BlockPos(camera);
        if (!WaterloggedBlockApi.containsWater(world, pos)) return viewpoint;

        IBlockState fluid = WaterloggedBlockApi.getFluidState(world, pos);
        if (!(fluid.getBlock() instanceof BlockLiquid) || fluid.getMaterial() != Material.WATER) return viewpoint;
        int level = fluid.getValue(BlockLiquid.LEVEL);
        float height = (level & 7) == 0
                && WaterloggedBlockApi.containsWater(world, pos.up())
                ? 1.0F : 1.0F - BlockLiquid.getLiquidHeightPercent(level);
        return camera.y < pos.getY() + height ? fluid : viewpoint;
    }

    public static IBlockState waterloggedFogColorState(IBlockState state, float partialTicks) {
        Entity view = Minecraft.getMinecraft().getRenderViewEntity();
        return view == null ? state : waterloggedViewpointState(state, view.world, view, partialTicks);
    }

    public static boolean hideBlockOutlineInMaterial(Entity entity,
                                                     Material material) {
        return material == Material.WATER
                ? ModernWaterRendering.isCameraInMaterial(entity, material)
                : entity.isInsideOfMaterial(material);
    }

    public static float refreshTerrainFov(float fov, boolean worldProjection) {
        if (worldProjection) {
            Minecraft minecraft = Minecraft.getMinecraft();
            if (Float.compare(previousTerrainFov, fov) != 0 && minecraft.renderGlobal != null) {
                minecraft.renderGlobal.setDisplayListEntitiesDirty();
            }
            previousTerrainFov = fov;
        }
        return fov;
    }

    public static IBlockState shaderWaterloggedState(IBlockState state) {
        if (state != null && MinecraftForgeClient.getRenderLayer() == BlockRenderLayer.TRANSLUCENT
                && WaterloggedBlockApi.isWaterlogged(state)) {
            Fluid fluid = containedFluid(state);
            return WaterloggedBlockApi.sourceState(fluid == null ? FluidRegistry.WATER : fluid);
        }
        return state;
    }

    public static boolean canRenderWaterloggedLayer(boolean original, IBlockState state,
                                                     BlockRenderLayer layer) {
        return original || layer == BlockRenderLayer.TRANSLUCENT
                && (WaterloggedBlockApi.isWaterlogged(state)
                    || FFDStoredFluidStates.mayContain(state.getBlock()));
    }

    public static boolean canRenderWaterloggedBlockLayer(Block block, IBlockState state,
            BlockRenderLayer layer) {
        return canRenderWaterloggedLayer(block.canRenderInLayer(state, layer), state, layer);
    }

    public static IBlockState extendedWaterloggedRenderState(IBlockState state,
            IBlockAccess world, BlockPos pos) {
        return MinecraftForgeClient.getRenderLayer() == BlockRenderLayer.TRANSLUCENT
            && !(FFDCompat.isFluidloggedApiLoaded()
                    && WaterloggedBlockApi.getFluidForBlock(state.getBlock()) != null)
                ? WaterloggedBlockApi.getExtendedState(state, world, pos) : state;
    }

    public static boolean isWaterloggedSpecialRender(IBlockState state,
            IBlockAccess world, BlockPos pos) {
        return MinecraftForgeClient.getRenderLayer() == BlockRenderLayer.TRANSLUCENT
                && WaterloggedBlockApi.getFluidForBlock(state.getBlock()) == null
                && WaterloggedBlockApi.isWaterlogged(world, pos);
    }

    public static boolean renderWaterloggedSpecial(BlockRendererDispatcher renderer,
            IBlockState state, BlockPos pos, IBlockAccess world,
            BufferBuilder buffer) {
        boolean rendered = false;
        if (state.getRenderType() == EnumBlockRenderType.MODEL
                && state.getBlock().getBlockLayer() == BlockRenderLayer.TRANSLUCENT) {
            IBlockState actual = state.getActualState(world, pos);
            IBakedModel model = renderer.getModelForState(actual);
            if (model instanceof WaterloggedPlantBakedModel) {
                model = ((WaterloggedPlantBakedModel) model).getPlantModel();
            }
            rendered = renderer.getBlockModelRenderer().renderModel(world, model,
                    actual.getBlock().getExtendedState(actual, world, pos), pos, buffer, true);
        }
        IBlockState fluid = WaterloggedBlockApi.getFluidState(world, pos);
        return renderer.renderBlock(fluid, pos, world, buffer) || rendered;
    }

    public static Material renderedFluidMaterial(IBlockState state) {
        if (!WaterloggedBlockApi.isWaterlogged(state)) {
            return state.getMaterial();
        }
        Fluid fluid = containedFluid(state);
        IBlockState fluidState = WaterloggedBlockApi.sourceState(
                fluid == null ? FluidRegistry.WATER : fluid);
        return fluidState.getMaterial();
    }

    public static IBlockState fluidRenderState(IBlockAccess world,
                                               BlockPos pos) {
        IBlockState state = world.getBlockState(pos);
        return WaterloggedBlockApi.isWaterlogged(world, pos)
                ? WaterloggedBlockApi.getExtendedState(state, world, pos) : state;
    }

    public static IBlockAccess modeledLiquidRenderAccess(IBlockAccess world, IBlockState state, BlockPos pos) {
        return state.getBlock() instanceof BlockLiquid && state.getRenderType() == EnumBlockRenderType.MODEL
            && (!FFDCompat.isFluidloggedApiLoaded() || WaterloggedBlockApi.isWaterlogged(world, pos))
                ? new LiquidRenderAccess(world) : world;
    }

    public static boolean fluidSideVisible(boolean original, IBlockState state,
            IBlockAccess world, BlockPos pos, EnumFacing side) {
        Fluid fluid = FluidRegistry.lookupFluidForBlock(state.getBlock());
        return original && !(fluid != null
                && WaterloggedBlockApi.containsFluid(world, pos.offset(side), fluid));
    }

    public static boolean waterTopFaceVisible(boolean original, IBlockAccess world,
            IBlockState state, BlockPos pos, float northWest, float southWest,
            float southEast, float northEast) {
        if (!original || northWest < 1.0F || southWest < 1.0F || southEast < 1.0F
                || northEast < 1.0F || state.getMaterial() != Material.WATER) {
            return original;
        }
        BlockPos above = pos.up();
        return !world.getBlockState(above).doesSideBlockRendering(world, above, EnumFacing.DOWN);
    }

    public static Fluid containedFluid(IBlockState state) {
        if (state instanceof IExtendedBlockState) {
            String name = ((IExtendedBlockState) state)
                    .getValue(WaterloggedPlantFluid
                            .CONTAINED_FLUID);
            if (name != null) {
                return FluidRegistry.getFluid(name);
            }
        }
        return null;
    }

    public static IBlockState waterloggedDestroyParticleState(Block block, int meta, int data) {
        IBlockState decoded = WaterloggedBlockApi.decodeUniversalStateId(null, data);
        if (decoded != null) {
            return decoded;
        }
        if (block == null) {
            return Blocks.AIR.getDefaultState();
        }
        try {
            return block.getStateFromMeta(meta);
        } catch (RuntimeException ignored) {
            return block.getDefaultState();
        }
    }

    public static IBlockState waterloggedDestroyParticleState(IBlockState original, int data) {
        IBlockState decoded = WaterloggedBlockApi.decodeUniversalStateId(null, data);
        return decoded == null ? original : decoded;
    }

    public static boolean hwylaTreatAsLiquid(boolean originalIsLiquid, IBlockState state) {
        boolean waterloggedPlant = state != null
                && state.getBlock() != Blocks.WATER
                && state.getBlock() != Blocks.FLOWING_WATER
                && WaterloggedBlockApi.isWaterlogged(state);
        return originalIsLiquid && !waterloggedPlant;
    }

    public static float fluidBottomColorComponent(float original, int color, int shift,
            IBlockState state) {
        if (!ModernWaterRendering.usesModernWaterTextures() || AquaAcrobaticsWaterCompat.isEnabled()
                || state == null || state.getMaterial() != Material.WATER) {
            return original;
        }
        return original * (color >> shift & 255) / 255.0F;
    }

    public static int shaderBlockAlias(IBlockState state, int mappedId) {
        if (state == null || !(state.getBlock() instanceof BlockSeaPickle)) {
            return mappedId;
        }
        boolean waterlogged = state.getValue(BlockSeaPickle.WATERLOGGED);
        int alias = getSeaPickleShaderAlias(waterlogged);
        return alias >= 0 ? alias : mappedId;
    }

    public static int getSeaPickleShaderAlias(boolean waterlogged) {
        Object pack = getActiveShaderPack();
        if (!shaderAliasesResolved || shaderAliasPack != pack) {
            synchronized (SHADER_ALIAS_LOCK) {
                if (!shaderAliasesResolved || shaderAliasPack != pack) {
                    int[] aliases = readSeaPickleShaderAliases(pack);
                    shaderDrySeaPickleAlias = aliases[0];
                    shaderWaterloggedSeaPickleAlias = aliases[1];
                    shaderAliasPack = pack;
                    shaderAliasesResolved = true;
                    if (aliases[0] >= 0 || aliases[1] >= 0) {
                        LOGGER.info("Resolved shader sea-pickle aliases: dry={}, waterlogged={}",
                                aliases[0], aliases[1]);
                    }
                }
            }
        }
        return waterlogged ? shaderWaterloggedSeaPickleAlias : shaderDrySeaPickleAlias;
    }

    public static Object getActiveShaderPack() {
        try {
            Class<?> shaders = Class.forName("net.optifine.shaders.Shaders", false,
                    FFDClientHeightHooks.class.getClassLoader());
            Method getter = shaders.getMethod("getShaderPack");
            return getter.invoke(null);
        } catch (ReflectiveOperationException | LinkageError ignored) {
            return null;
        }
    }

    public static int[] readSeaPickleShaderAliases(Object pack) {
        int[] aliases = {-1, -1};
        if (pack == null) {
            return aliases;
        }
        try {
            Method resourceGetter = pack.getClass().getMethod("getResourceAsStream", String.class);
            try (InputStream input = (InputStream) resourceGetter.invoke(pack,
                    "/shaders/block.properties")) {
                if (input == null) {
                    return aliases;
                }
                Properties properties = new Properties();
                properties.load(input);
                aliases[0] = findSeaPickleShaderAlias(properties, false);
                aliases[1] = findSeaPickleShaderAlias(properties, true);
            }
        } catch (ReflectiveOperationException | LinkageError | IOException ignored) {
            return new int[] {-1, -1};
        }
        return aliases;
    }

    public static int findSeaPickleShaderAlias(Properties properties, boolean waterlogged) {
        int genericAlias = -1;
        String stateProperty = "waterlogged=" + waterlogged;
        for (String propertyName : properties.stringPropertyNames()) {
            if (!propertyName.startsWith("block.")) {
                continue;
            }
            int alias;
            try {
                alias = Integer.parseInt(propertyName.substring("block.".length()));
            } catch (NumberFormatException ignored) {
                continue;
            }
            String value = properties.getProperty(propertyName, "");
            for (String token : value.toLowerCase(Locale.ROOT).split("\\s+")) {
                if (!(token.equals("sea_pickle") || token.startsWith("sea_pickle:")
                        || token.equals("minecraft:sea_pickle")
                        || token.startsWith("minecraft:sea_pickle:"))) {
                    continue;
                }
                if (token.contains(stateProperty)) {
                    return alias;
                }
                if (!token.contains("waterlogged=")) {
                    genericAlias = alias;
                }
            }
        }
        return genericAlias;
    }

    public static void prepareIntegratedConnection(WorldSettings settings) {
        if (settings == null) return;
        if (settings.getTerrainType() instanceof WorldTypeExtended) {
            String options = ModernGenerationSettings.withDefaultEngine(settings.getGeneratorOptions());
            settings.setGeneratorOptions(options);
            if (ModernGenerationSettings.read(options) == null) return;
        }
        if (!MODERN_CONNECTION_PREPARED.compareAndSet(false, true)) return;
        Thread preparation = new Thread(() -> {
            try {
                Class.forName("io.netty.channel.DefaultChannelId", true,
                        FFDClientHeightHooks.class.getClassLoader());
            } catch (ClassNotFoundException | LinkageError | RuntimeException failure) {
                LOGGER.debug("Integrated connection preparation deferred to connection setup", failure);
            }
        }, "FFD Connection Preparation");
        preparation.setDaemon(true);
        preparation.start();
    }

    public static void beginIntegratedWorldLoad(Minecraft minecraft, WorldSettings settings) {
        if (!FFDConfig.modernWorldLoadingScreen
                || minecraft.loadingScreen instanceof FFDLoadingScreenRenderer) {
            return;
        }
        previousIntegratedWorldLoadingScreen = minecraft.loadingScreen;
        integratedWorldLoadingScreen = new FFDLoadingScreenRenderer(minecraft, settings != null);
        minecraft.loadingScreen = integratedWorldLoadingScreen;
    }

    public static void endIntegratedWorldLoad(Minecraft minecraft) {
        try {
            if (integratedWorldLoadingScreen != null
                    && minecraft.loadingScreen == integratedWorldLoadingScreen) {
                integratedWorldLoadingScreen.finish();
            }
        } finally {
            cancelIntegratedWorldLoad(minecraft);
        }
    }

    public static void cancelIntegratedWorldLoad(Minecraft minecraft) {
        if (integratedWorldLoadingScreen == null) {
            return;
        }
        FFDLoadingScreenRenderer renderer = integratedWorldLoadingScreen;
        if (minecraft.loadingScreen == integratedWorldLoadingScreen) {
            minecraft.loadingScreen = previousIntegratedWorldLoadingScreen == null
                    ? new LoadingScreenRenderer(minecraft) : previousIntegratedWorldLoadingScreen;
        }
        integratedWorldLoadingScreen = null;
        previousIntegratedWorldLoadingScreen = null;
        renderer.close();
    }

    public static long waitIntegratedWorldLoad(long millis) throws InterruptedException {
        if (integratedWorldLoadingScreen == null) {
            return millis;
        }
        integratedWorldLoadingScreen.renderWhileWaiting(millis);
        return 0L;
    }

    public static void resizeIntegratedWorldLoad(Minecraft minecraft) {
        if (integratedWorldLoadingScreen != null
                && minecraft.loadingScreen != null
                && minecraft.loadingScreen.getClass() == LoadingScreenRenderer.class) {
            previousIntegratedWorldLoadingScreen = minecraft.loadingScreen;
            minecraft.loadingScreen = integratedWorldLoadingScreen;
        }
    }

    public static RenderChunk getRenderChunkOffset(World world, ViewFrustum viewFrustum,
            int renderDistanceChunks, BlockPos playerPos, RenderChunk renderChunkBase, EnumFacing facing) {
        BlockPos offset = renderChunkBase.getBlockPosOffset16(facing);
        if (MathHelper.abs(playerPos.getX() - offset.getX()) > renderDistanceChunks * 16
                || FFDHeightHooks.isOutsideBuildHeight(world, offset)
                || MathHelper.abs(playerPos.getZ() - offset.getZ()) > renderDistanceChunks * 16) {
            return null;
        }
        return ((FFDViewFrustumAccess) viewFrustum).ffd$getRenderChunk(offset);
    }

    public static int storageIndexForClientSectionY(int sectionY) {
        World world = Minecraft.getMinecraft().world;
        return world == null ? Math.max(0, sectionY)
                : FFDHeightHooks.storageIndexForSectionY(sectionY, world);
    }

    public static int currentWorldMinY() {
        return FFDHeightHooks.minY(Minecraft.getMinecraft().world);
    }

    public static int currentWorldMaxYInclusive() {
        return FFDHeightHooks.maxYInclusive(Minecraft.getMinecraft().world);
    }

    public static boolean shouldUseVoxelMapWaypointFallback(int waypointY) {
        World world = Minecraft.getMinecraft().world;
        return !FFDHeightHooks.isExtended(world) && waypointY <= 0;
    }

    public static int decodeXaeroMinimapHeight(int encodedHeight, int caveStart,
            int chunkX, int chunkZ, int localX, int localZ) {
        if (caveStart != -1) {
            return FFDHeightHooks.decodeXaeroHeightNearReference(encodedHeight, caveStart);
        }
        return FFDHeightHooks.decodeXaeroSurfaceHeight(encodedHeight,
                Minecraft.getMinecraft().world, chunkX, chunkZ, localX, localZ);
    }

    public static int resolveXaeroFullMapCaveStart(int debouncedCaveStart,
            boolean isMapScreen, int configuredCaveStart, int detectedCaveStart, World world) {
        if (isMapScreen && configuredCaveStart == Integer.MAX_VALUE
                && FFDHeightHooks.isExtended(world)) {
            return detectedCaveStart;
        }
        return debouncedCaveStart;
    }

    public static int prepareXaeroFullMapAutoCaveStart(int candidateCaveStart,
            boolean isMapScreen, int configuredCaveStart, World world) {
        if (isMapScreen && configuredCaveStart == Integer.MAX_VALUE
                && FFDHeightHooks.isExtended(world)) {
            return Integer.MIN_VALUE;
        }
        return candidateCaveStart;
    }

    public static String resolveXaeroCacheFolderName(String originalName, World world) {
        return FFDHeightHooks.isExtended(world)
                ? originalName + "_ffd_ext_height_v2" : originalName;
    }

    public static void markBlockRangeForRenderUpdate(World world, RenderGlobal renderGlobal,
            ViewFrustum viewFrustum,
            int x1, int y1, int z1, int x2, int y2, int z2) {
        if (world != null && FFDHeightHooks.usesEndFlashLight(world) && !world.provider.hasSkyLight()) {
            EndFlashLighting.invalidate(world, x1, z1, x2, z2);
            int minY = FFDHeightHooks.minY(world);
            int maxY = FFDHeightHooks.maxYExclusive(world, minY) - 1;
            ((FFDRenderGlobalAccess) renderGlobal).ffd$markBlocksForUpdate(
                    x1 - 15, Math.max(minY, y1 - 15), z1 - 15,
                    x2 + 15, Math.min(maxY, y2 + 15), z2 + 15, false);
            return;
        }
        if (FFDHeightHooks.isExtended(world) && viewFrustum != null
                && !hasExtendedVerticalSections(viewFrustum)) {
            renderGlobal.loadRenderers();
            return;
        }
        if (FFDHeightHooks.isExtended(world)) {
            int minY = FFDHeightHooks.minY(world);
            int maxY = FFDHeightHooks.maxYExclusive(world, minY) - 1;
            if (y1 == 0 && (y2 == 255 || y2 == 256)) {
                y1 = minY;
                y2 = maxY;
            }
            if (y2 < minY || y1 > maxY) {
                return;
            }
            y1 = Math.max(minY, y1 - 1);
            y2 = Math.min(maxY, y2 + 1);
            ((FFDRenderGlobalAccess) renderGlobal).ffd$markBlocksForUpdate(
                    x1 - 1, y1, z1 - 1,
                    x2 + 1, y2, z2 + 1, false);
            return;
        }
        ((FFDRenderGlobalAccess) renderGlobal).ffd$markBlocksForUpdate(
                x1 - 1, y1 - 1, z1 - 1,
                x2 + 1, y2 + 1, z2 + 1, false);
    }

    public static int renderSectionIndex(int sectionY, int countChunksY, World world) {
        if (countChunksY <= 0) {
            return 0;
        }
        if (FFDHeightHooks.isExtended(world)
                && countChunksY == FFDHeightHooks.EXTENDED_SECTION_COUNT) {
            int index = FFDHeightHooks.storageIndexForSectionY(sectionY, world);
            if (index >= 0 && index < countChunksY) {
                return index;
            }
        }
        return Math.floorMod(sectionY, countChunksY);
    }

    public static int optiFineDefaultMaxChunkY(int original, World world) {
        return FFDHeightHooks.isExtended(world)
                ? FFDHeightHooks.maxYInclusive(world) : original;
    }

    public static int optiFineDynamicMaxChunkY(int original, World world) {
        return FFDHeightHooks.isExtended(world)
                ? FFDHeightHooks.maxYInclusive(world) : original;
    }

    public static boolean hasExtendedVerticalSections(ViewFrustum viewFrustum) {
        FFDViewFrustumAccess access = (FFDViewFrustumAccess) viewFrustum;
        RenderChunk bottom = access.ffd$getRenderChunk(new BlockPos(0, FFDHeightHooks.MIN_Y, 0));
        RenderChunk top = access.ffd$getRenderChunk(
                new BlockPos(0, FFDHeightHooks.MAX_Y_EXCLUSIVE - 16, 0));
        return bottom != null && bottom.getPosition().getY() == FFDHeightHooks.MIN_Y
                && top != null
                && top.getPosition().getY() == FFDHeightHooks.MAX_Y_EXCLUSIVE - 16;
    }

    public static int topRenderSectionCenter(World world) {
        return FFDHeightHooks.maxYExclusive(world) - 8;
    }

    public static int bottomRenderSectionCenter(World world) {
        return FFDHeightHooks.minY(world) + 8;
    }

    public static double worldBorderTop(World world) {
        return FFDHeightHooks.maxYExclusive(world);
    }

    public static double worldBorderBottom(World world) {
        return FFDHeightHooks.minY(world);
    }

    public static float worldBorderTextureSpan(World world) {
        int minY = FFDHeightHooks.minY(world);
        return (FFDHeightHooks.maxYExclusive(world, minY) - minY) * 0.5F;
    }

    public static int getDirectBiomeSkyColour(World world, BlockPos pos) {
        Biome biome = world.getBiome(pos);
        return biome.getSkyColorByTemp(biome.getTemperature(pos));
    }

    public static ExtendedBlockStorage getNothiriumSection(World world, int sectionX,
            int sectionY, int sectionZ) {
        if (world == null) {
            return null;
        }
        int storageIndex = FFDHeightHooks.storageIndexForSectionY(sectionY, world);
        if (storageIndex < 0) {
            return null;
        }
        Chunk chunk = world.getChunkFromChunkCoords(sectionX, sectionZ);
        if (chunk == null) {
            return null;
        }
        ExtendedBlockStorage[] storage = chunk.getBlockStorageArray();
        return storageIndex < storage.length ? storage[storageIndex] : null;
    }

    public static boolean isNothiriumSectionInWorld(int sectionY) {
        World world = Minecraft.getMinecraft().world;
        if (world == null) {
            return sectionY >= 0 && sectionY < FFDHeightHooks.LEGACY_SECTION_COUNT;
        }
        int minY = FFDHeightHooks.minY(world);
        return sectionY >= (minY >> 4)
                && sectionY < ((FFDHeightHooks.maxYExclusive(world, minY) + 15) >> 4);
    }

    public static int currentWorldMinSectionY() {
        World world = Minecraft.getMinecraft().world;
        return world == null ? 0 : FFDHeightHooks.minSectionY(world);
    }

    public static int currentWorldMaxSectionYExclusive() {
        World world = Minecraft.getMinecraft().world;
        return world == null ? FFDHeightHooks.LEGACY_SECTION_COUNT
                : FFDHeightHooks.maxSectionYExclusive(world);
    }

    public static int nothiriumVerticalRenderDistance(int horizontalRenderDistance) {
        World world = Minecraft.getMinecraft().world;
        if (!isExtendedHeightWorld(world)) {
            return horizontalRenderDistance;
        }
        return Math.min(horizontalRenderDistance, FFDHeightHooks.EXTENDED_SECTION_COUNT / 2);
    }

    public static int nothiriumTotalSections(int horizontalRenderDistance) {
        int horizontalSize = horizontalRenderDistance * 2 + 1;
        World world = Minecraft.getMinecraft().world;
        if (isExtendedHeightWorld(world)) {
            return horizontalSize * horizontalSize * Math.min(horizontalSize,
                    FFDHeightHooks.EXTENDED_SECTION_COUNT);
        }
        return horizontalSize * horizontalSize * Math.min(horizontalSize,
                FFDHeightHooks.LEGACY_SECTION_COUNT);
    }

    public static boolean acquireNothiriumBufferPermit() {
        try {
            NOTHIRIUM_BUFFER_PERMITS.acquire();
            return true;
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            return false;
        }
    }

    public static void releaseNothiriumBuffer(BlockingQueue<RegionRenderCacheBuilder> queue,
            RegionRenderCacheBuilder buffer) {
        try {
            if (queue != null && buffer != null) {
                queue.add(buffer);
            }
        } finally {
            NOTHIRIUM_BUFFER_PERMITS.release();
        }
    }

    public static int nothiriumBufferPermitLimit() {
        return NOTHIRIUM_BUFFER_PERMITS.availablePermits();
    }

    public static boolean isExtendedHeightWorld(World world) {
        return world != null && FFDHeightHooks.sectionCount(world)
                > FFDHeightHooks.LEGACY_SECTION_COUNT;
    }

    public static int defaultNothiriumBufferPermits() {
        int workers = Math.max(Runtime.getRuntime().availableProcessors() - 2, 1);
        return Math.max(2, Math.min(workers, 8));
    }

    private static final class LiquidRenderAccess implements IBlockAccess {
        private final IBlockAccess world;

        private LiquidRenderAccess(IBlockAccess world) {
            this.world = world;
        }

        @Override
        public IBlockState getBlockState(BlockPos pos) {
            IBlockState state = world.getBlockState(pos);
            if (WaterloggedBlockApi.isWaterlogged(state)
                    || FFDStoredFluidStates.mayContain(state.getBlock())) {
                IBlockState fluid = WaterloggedBlockApi.getFluidState(world, pos);
                if (fluid.getBlock() instanceof BlockLiquid) {
                    return fluid;
                }
            }
            return state;
        }

        @Override
        public TileEntity getTileEntity(BlockPos pos) {
            return world.getTileEntity(pos);
        }

        @Override
        public int getCombinedLight(BlockPos pos, int lightValue) {
            return world.getCombinedLight(pos, lightValue);
        }

        @Override
        public boolean isAirBlock(BlockPos pos) {
            return world.isAirBlock(pos);
        }

        @Override
        public Biome getBiome(BlockPos pos) {
            return world.getBiome(pos);
        }

        @Override
        public int getStrongPower(BlockPos pos, EnumFacing direction) {
            return world.getStrongPower(pos, direction);
        }

        @Override
        public WorldType getWorldType() {
            return world.getWorldType();
        }

        @Override
        public boolean isSideSolid(BlockPos pos, EnumFacing side, boolean defaultValue) {
            return world.isSideSolid(pos, side, defaultValue);
        }
    }
}
