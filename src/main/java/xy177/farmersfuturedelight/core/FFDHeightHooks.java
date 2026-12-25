package xy177.farmersfuturedelight.core;

import com.google.common.base.Predicate;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import net.minecraft.block.Block;
import net.minecraft.block.BlockAir;
import net.minecraft.block.BlockLiquid;
import net.minecraft.block.BlockPistonBase;
import net.minecraft.block.material.EnumPushReaction;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.command.CommandBase;
import net.minecraft.command.ICommandSender;
import net.minecraft.command.NumberInvalidException;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.network.play.server.SPacketChunkData;
import net.minecraft.server.management.PlayerChunkMapEntry;
import net.minecraft.util.ClassInheritanceMultiMap;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.DimensionType;
import net.minecraft.world.EnumSkyBlock;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.NextTickListEntry;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.WorldServerMulti;
import net.minecraft.world.WorldType;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;
import net.minecraft.world.gen.ChunkGeneratorDebug;
import net.minecraft.world.gen.ChunkProviderServer;
import net.minecraft.world.gen.IChunkGenerator;
import net.minecraft.world.gen.structure.StructureBoundingBox;
import net.minecraft.world.gen.structure.StructureStart;
import net.minecraft.world.storage.WorldInfo;
import net.minecraftforge.common.config.Configuration;
import net.minecraftforge.common.config.Property;
import net.minecraftforge.fml.common.registry.GameRegistry;
import xy177.farmersfuturedelight.api.WaterloggedBlockApi;
import xy177.farmersfuturedelight.common.FFDConfig;
import xy177.farmersfuturedelight.common.registry.FFDBlocks;
import xy177.farmersfuturedelight.common.world.ChunkGeneratorExtended;
import xy177.farmersfuturedelight.common.world.deep.DeepCaves;
import xy177.farmersfuturedelight.common.world.deep.WorldProviderDeepCaves;
import xy177.farmersfuturedelight.common.world.modern.ModernChunkLighting;
import xy177.farmersfuturedelight.common.world.modern.ModernGenerationLifecycle;
import xy177.farmersfuturedelight.common.world.modern.ModernLightAccess;
import xy177.farmersfuturedelight.common.world.nether.NetherChunkLighting;
import xy177.farmersfuturedelight.common.world.nether.NetherGeneration;

import javax.annotation.Nullable;
import java.lang.ref.WeakReference;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.atomic.AtomicInteger;

public final class FFDHeightHooks {
    public static final String WORLD_TYPE_NAME = "ffd_cac";
    public static final int MIN_Y = -64;
    public static final int MAX_Y_EXCLUSIVE = 320;
    public static final int LEGACY_SECTION_COUNT = 16;
    public static final int EXTENDED_SECTION_COUNT = 24;
    public static final int FULL_SECTION_MASK = 0x00FFFFFF;
    private static final int WORLDGEN_HEIGHT_LEGACY = 1;
    private static final int WORLDGEN_HEIGHT_EXTENDED = 2;
    private static final ThreadLocal<HeightContext> HEIGHT_CONTEXT =
        ThreadLocal.withInitial(HeightContext::new);
    private static final AtomicInteger LEGACY_THREADS = new AtomicInteger();
    private static volatile WeakReference<Thread> firstLegacyThread;
    private static volatile World voxelMapWorld;
    private static final String WATER_LIGHTING_TAG = "FFDWaterLightingVersion";
    private static final int WATER_LIGHTING_VERSION = 3;
    private static final Set<Chunk> PENDING_WATER_RELIGHT = Collections.synchronizedSet(
            Collections.newSetFromMap(new WeakHashMap<>()));
    private static final Map<Chunk, PendingLight> PENDING_WATER_LIGHT_SYNC = new WeakHashMap<>();

    private FFDHeightHooks() {
    }

    public static boolean isExtended(World world) {
        return isOverworld(world) && hasExtendedWorldType(world);
    }

    public static boolean isExtended(WorldType type) {
        return type != null && WORLD_TYPE_NAME.equals(type.getName());
    }

    public static boolean isOverworld(World world) {
        return world != null && world.provider != null && world.provider.getDimension() == 0;
    }

    public static boolean hasExtendedWorldType(World world) {
        WorldInfo info = world.getWorldInfo();
        return info != null && isExtended(info.getTerrainType());
    }

    public static boolean usesDepthsUpdateHeight(World world) {
        return FFDCoreCompat.isDepthsUpdateHeightCorePresent() && isOverworld(world);
    }

    public static boolean usesExtendedHeight(World world) {
        return isOverworld(world) && (FFDCoreCompat.isCaveBiomesApiPresent()
                || FFDCoreCompat.isDepthsUpdateHeightCorePresent() || hasExtendedWorldType(world));
    }

    public static int sectionCount(World world) {
        return usesExtendedHeight(world) ? EXTENDED_SECTION_COUNT : LEGACY_SECTION_COUNT;
    }

    public static int minY(World world) {
        return usesExtendedHeight(world) && !usesLegacyWorldgenHeight() ? MIN_Y : 0;
    }

    public static int minY(Chunk chunk) {
        return minY(chunk.getWorld());
    }

    public static int minY(Entity entity) {
        return entity == null ? 0 : minY(entity.world);
    }

    public static int pathableY(double y, Entity entity) {
        return minY(entity) < 0 ? MathHelper.floor(y) : (int) y;
    }

    public static int batFlightMinTargetY(Entity entity) {
        return minY(entity) + 1;
    }

    public static int deadlyWorldFloorMinY(World world) {
        return minY(world) + 5;
    }

    public static void beginCompatStructure(StructureStart start,
            World world, StructureBoundingBox box) {
        String className = start == null ? "" : start.getClass().getName();
        boolean yungMineshaft = className.startsWith(
                "com.yungnickyoung.minecraft.bettermineshafts.");
        boolean deeperDepths = className.equals(
                "com.deeperdepths.common.world.chambers.WorldGenTrialChambers$Start")
                || className.equals(
                "com.deeperdepths.common.world.ancient_cities.WorldGenAncientCities$Start");
        boolean villageNames = className.equals(
                "astrotibs.villagenames.village.MapGenVillageVN$Start");
        boolean extended = isExtended(world) && (yungMineshaft || deeperDepths || villageNames);
        if (extended && (yungMineshaft || deeperDepths) && box.minY > MIN_Y) {
            box.minY = MIN_Y;
        }
        beginCompatExtendedWorldgen(extended);
    }

    public static void beginIceAndFireWorldgen(World world) {
        beginCompatExtendedWorldgen(isExtended(world));
    }

    public static void beginDeeperDepthsStructure(World world) {
        beginCompatExtendedWorldgen(isExtended(world));
    }

    public static void beginDeadlyWorldGeneration(World world) {
        beginCompatExtendedWorldgen(isExtended(world));
    }

    public static void beginTaigaEezoWorldgen(IBlockState replacementBlock, World world) {
        beginCompatExtendedWorldgen(isTaigaEezo(replacementBlock) && isExtended(world));
    }

    public static int adjustTaigaEezoMinY(int original, IBlockState replacementBlock,
            World world) {
        return isTaigaEezo(replacementBlock) && isExtended(world) ? MIN_Y : original;
    }

    public static int adjustTaigaEezoMaxY(int original, IBlockState replacementBlock,
            World world) {
        return isTaigaEezo(replacementBlock) && isExtended(world)
                ? MIN_Y + original : original;
    }

    public static boolean isTaigaEezo(IBlockState state) {
        if (state == null || state.getBlock() == null) {
            return false;
        }
        ResourceLocation id = state.getBlock().getRegistryName();
        return id != null && "taiga".equals(id.getResourceDomain())
                && "eezo_ore".equals(id.getResourcePath());
    }

    public static void endExtendedWorldgenHeight() {
        HeightContext context = HEIGHT_CONTEXT.get();
        IntArrayList scopes = context.compatScopes;
        if (!scopes.isEmpty()) {
            context.setMode(scopes.removeInt(scopes.size() - 1));
        }
    }

    public static void beginCompatExtendedWorldgen(boolean extended) {
        HeightContext context = HEIGHT_CONTEXT.get();
        context.compatScopes.add(context.mode);
        if (extended) {
            context.setMode(WORLDGEN_HEIGHT_EXTENDED);
        }
    }

    public static Property deadlyWorldHeightProperty(Configuration configuration,
            String category, String key, int defaultValue, String comment, int min, int max) {
        if (key != null && (key.endsWith("height_min") || key.endsWith("height_max"))) {
            min = Integer.MIN_VALUE;
        }
        return configuration.get(category, key, defaultValue, comment, min, max);
    }

    public static double corpseMinY(Entity entity) {
        return minY(entity);
    }

    public static int maxYExclusive(World world) {
        if (DeepCaves.isDeepCaves(world)) {
            return DeepCaves.TOP + 1;
        }
        return usesExtendedHeight(world) && !usesLegacyWorldgenHeight() ? MAX_Y_EXCLUSIVE : 256;
    }

    static int maxYExclusive(World world, int minimumY) {
        return DeepCaves.isDeepCaves(world) ? DeepCaves.TOP + 1
            : minimumY == MIN_Y ? MAX_Y_EXCLUSIVE : 256;
    }

    public static int maxYExclusive(Chunk chunk) {
        return maxYExclusive(chunk.getWorld());
    }

    public static int playerBuildLimit(World world) {
        return maxYExclusive(world);
    }

    public static int adjustProviderHeight(int originalHeight, World world) {
        return usesExtendedHeight(world) && !usesLegacyWorldgenHeight()
                ? MAX_Y_EXCLUSIVE : originalHeight;
    }

    public static int worldActualHeight(World world) {
        if (world.provider != null && world.provider.getDimension() == -1) {
            return world.provider.getActualHeight();
        }
        return maxYExclusive(world);
    }

    public static int netherApiGenerationHeight(World world) {
        return world.provider.getActualHeight();
    }

    public static int hbmBedrockY(World world, int relativeY) {
        return isExtended(world) ? MIN_Y + relativeY : relativeY;
    }

    public static int portalSearchHeight(World world) {
        if (world != null && world.provider != null && world.provider.getDimension() == -1
                && hasExtendedWorldType(world)) {
            return 128;
        }
        return world == null ? 256 : world.getActualHeight();
    }

    public static WorldgenHeightScope enterLegacyWorldgenHeight() {
        return new WorldgenHeightScope(WORLDGEN_HEIGHT_LEGACY);
    }

    public static WorldgenHeightScope enterExtendedWorldgenHeight() {
        return new WorldgenHeightScope(WORLDGEN_HEIGHT_EXTENDED);
    }

    public static void generateLegacyWorld(int chunkX, int chunkZ, World world,
            IChunkGenerator chunkGenerator, IChunkProvider chunkProvider) {
        try (WorldgenHeightScope ignored = enterLegacyWorldgenHeight()) {
            GameRegistry.generateWorld(chunkX, chunkZ, world, chunkGenerator, chunkProvider);
        }
    }

    public static boolean usesLegacyWorldgenHeight() {
        int active = LEGACY_THREADS.get();
        if (active == 0) return false;
        if (active == 1) {
            WeakReference<Thread> owner = firstLegacyThread;
            if (owner != null) return owner.get() == Thread.currentThread();
        }
        return HEIGHT_CONTEXT.get().mode == WORLDGEN_HEIGHT_LEGACY;
    }

    public static boolean canPush(IBlockState blockState, World world, BlockPos pos,
            EnumFacing facing, boolean destroyBlocks, EnumFacing pistonFacing) {
        if (blockState == null || world == null || pos == null || facing == null
                || pistonFacing == null) {
            return false;
        }
        Block block = blockState.getBlock();
        if (block == Blocks.OBSIDIAN || !world.getWorldBorder().contains(pos)) {
            return false;
        }
        int minY = minY(world);
        int maxY = maxYExclusive(world, minY) - 1;
        if (pos.getY() < minY || facing == EnumFacing.DOWN && pos.getY() == minY) {
            return false;
        }
        if (pos.getY() > maxY || facing == EnumFacing.UP && pos.getY() == maxY) {
            return false;
        }
        if (block != Blocks.PISTON && block != Blocks.STICKY_PISTON) {
            if (blockState.getBlockHardness(world, pos) == -1.0F) {
                return false;
            }
            EnumPushReaction reaction = blockState.getMobilityFlag();
            switch (reaction) {
                case BLOCK:
                    return false;
                case DESTROY:
                    return destroyBlocks;
                case PUSH_ONLY:
                    return facing == pistonFacing;
                default:
                    break;
            }
        } else if (blockState.getValue(BlockPistonBase.EXTENDED)) {
            return false;
        }
        return !block.hasTileEntity(blockState);
    }

    public static void prepareEntityToSpawn(Entity entity) {
        if (entity.world == null) {
            return;
        }
        while (true) {
            int minimumY = minY(entity.world);
            if (!(entity.posY > minimumY && entity.posY < maxYExclusive(entity.world, minimumY))) {
                break;
            }
            entity.setPosition(entity.posX, entity.posY, entity.posZ);
            if (entity.world.getCollisionBoxes(entity, entity.getEntityBoundingBox()).isEmpty()) {
                break;
            }
            entity.posY++;
        }
        entity.motionX = 0.0D;
        entity.motionY = 0.0D;
        entity.motionZ = 0.0D;
        entity.rotationPitch = 0.0F;
    }

    public static double outOfWorldThreshold(double originalThreshold, Entity entity) {
        return usesExtendedHeight(entity.world) ? minY(entity.world) - 64.0D : originalThreshold;
    }

    public static int adjustVoidTriggerY(Entity entity, int originalTriggerY) {
        if (entity == null || !isExtended(entity.world)) {
            return originalTriggerY;
        }
        return originalTriggerY + minY(entity.world);
    }

    public static int fallingBlockMinY(Entity entity) {
        return minY(entity.world) + 1;
    }

    public static int fallingBlockMaxY(Entity entity) {
        return maxYExclusive(entity.world);
    }

    public static BlockPos parseBlockPos(ICommandSender sender, String[] args, int startIndex,
            boolean centerBlock) throws NumberInvalidException {
        BlockPos origin = sender.getPosition();
        World world = sender.getEntityWorld();
        int minimumY = minY(world);
        return new BlockPos(
                CommandBase.parseDouble(origin.getX(), args[startIndex], -30000000, 30000000,
                        centerBlock),
            CommandBase.parseDouble(origin.getY(), args[startIndex + 1], minimumY,
                maxYExclusive(world, minimumY), false),
                CommandBase.parseDouble(origin.getZ(), args[startIndex + 2], -30000000, 30000000,
                        centerBlock));
    }

    public static double playerSpawnCeiling(Entity entity) {
        return maxYExclusive(entity.world) - 1.0D;
    }

    public static double playerTransferCeiling(Entity entity) {
        return maxYExclusive(entity.world);
    }

    public static boolean isAreaLoaded(World world, int xStart, int yStart, int zStart,
            int xEnd, int yEnd, int zEnd, boolean allowEmpty) {
        if (yEnd < MIN_Y || yStart >= MAX_Y_EXCLUSIVE) return false;
        int prepared = ModernLightAccess.areaLoaded(
                world, xStart, yStart, zStart, xEnd, yEnd, zEnd);
        if (prepared >= 0) return prepared != 0;
        int minimumY = minY(world);
        if (yEnd < minimumY || yStart >= maxYExclusive(world, minimumY)) {
            return false;
        }
        int minChunkX = xStart >> 4;
        int minChunkZ = zStart >> 4;
        int maxChunkX = xEnd >> 4;
        int maxChunkZ = zEnd >> 4;
        BlockPos.MutableBlockPos probe = new BlockPos.MutableBlockPos();
        for (int chunkX = minChunkX; chunkX <= maxChunkX; chunkX++) {
            for (int chunkZ = minChunkZ; chunkZ <= maxChunkZ; chunkZ++) {
                probe.setPos(chunkX << 4, minimumY, chunkZ << 4);
                if (!world.isBlockLoaded(probe, allowEmpty)) {
                    return false;
                }
            }
        }
        return true;
    }

    public static boolean isOutsideBuildHeight(WorldType type, BlockPos pos) {
        int y = pos.getY();
        return isExtended(type) ? y < MIN_Y || y >= MAX_Y_EXCLUSIVE : y < 0 || y >= 256;
    }

    public static boolean isOutsideBuildHeight(World world, BlockPos pos) {
        int y = pos.getY();
        if (y >= 0 && y < 256) {
            return y > DeepCaves.TOP && world != null && world.provider instanceof WorldProviderDeepCaves;
        }
        return y < MIN_Y || y >= MAX_Y_EXCLUSIVE || !usesExtendedHeight(world)
            || usesLegacyWorldgenHeight();
    }

    public static int clampYToWorld(int y, World world) {
        if (y < 0) return Math.max(y, minY(world));
        if (y <= DeepCaves.TOP) return y;
        if (DeepCaves.isDeepCaves(world)) return DeepCaves.TOP;
        return y < 256 ? y : Math.min(y, maxYInclusive(world));
    }

    public static int minCommandY(ICommandSender sender) {
        return minY(sender.getEntityWorld());
    }

    public static int maxCommandY(ICommandSender sender) {
        return maxYExclusive(sender.getEntityWorld());
    }

    public static NBTTagList sortXaeroWorldMapSections(NBTTagList sections, World world) {
        if (!isExtended(world) || sections == null) return sections;
        int count = sections.tagCount();
        if (count < 2) return sections;
        ObjectArrayList<NBTTagCompound> sorted = new ObjectArrayList<>(count);
        boolean alreadySorted = true;
        int previousY = Integer.MIN_VALUE;
        for (int i = 0; i < count; i++) {
            NBTTagCompound section = sections.getCompoundTagAt(i);
            int sectionY = section.getByte("Y");
            if (sectionY < previousY) {
                alreadySorted = false;
            }
            previousY = sectionY;
            sorted.add(section);
        }
        if (alreadySorted) {
            return sections;
        }
        sorted.sort(Comparator.comparingInt(left -> left.getByte("Y")));
        NBTTagList result = new NBTTagList();
        Object[] sectionArray = sorted.elements();
        for (int sectionIndex = 0; sectionIndex < count; sectionIndex++) {
            NBTTagCompound section = (NBTTagCompound) sectionArray[sectionIndex];
            result.appendTag(section);
        }
        return result;
    }

    public static int storageIndex(int y, World world) {
        if (FFDCoreCompat.isCaveBiomesApiPresent()) {
            return y >= MIN_Y && y < MAX_Y_EXCLUSIVE ? (y - MIN_Y) >> 4 : -1;
        }
        int sectionY = y >> 4;
        if (sectionY >= 0 && sectionY < LEGACY_SECTION_COUNT) {
            return sectionY;
        }
        boolean depths = usesDepthsUpdateHeight(world);
        if (!depths && !isExtended(world)) return sectionY;
        if (y < MIN_Y || y >= MAX_Y_EXCLUSIVE) return -1;
        return extendedSlot(sectionY, depths);
    }

    private static int extendedSlot(int sectionY, boolean depths) {
        if (depths) return sectionY < 0 ? 19 - sectionY : sectionY;
        return sectionY < 0 ? sectionY + 20 : sectionY + 4;
    }

    private static int inRangeSlot(int sectionY) {
        if (FFDCoreCompat.isCaveBiomesApiPresent()) return sectionY + 4;
        if (sectionY >= 0 && sectionY < LEGACY_SECTION_COUNT) return sectionY;
        return extendedSlot(sectionY, FFDCoreCompat.isDepthsUpdateHeightCorePresent());
    }

    public static int storageIndexForChunk(int y, Chunk chunk) {
        return storageIndex(y, chunk.getWorld());
    }

    public static int storageIndexForChunkSection(int sectionY, Chunk chunk) {
        return storageIndexForSectionY(sectionY, chunk.getWorld());
    }

    public static int storageIndexForSectionY(int sectionY, World world) {
        return storageIndex(sectionY << 4, world);
    }

    public static int storageIndexForSectionY(World world, int sectionY) {
        return storageIndexForSectionY(sectionY, world);
    }

    public static int realisticPhysicsSectionIndex(World world, int sectionY) {
        return usesExtendedHeight(world) ? sectionY - (MIN_Y >> 4) : sectionY;
    }

    public static int realisticPhysicsSectionIndex(Chunk chunk, int sectionY) {
        return chunk == null ? sectionY : realisticPhysicsSectionIndex(chunk.getWorld(), sectionY);
    }

    public static int realisticPhysicsSectionY(World world, int index) {
        return usesExtendedHeight(world) ? index + (MIN_Y >> 4) : index;
    }

    public static int realisticPhysicsSectionY(Chunk chunk, int index) {
        return chunk == null ? index : realisticPhysicsSectionY(chunk.getWorld(), index);
    }

    public static int realisticPhysicsStorageIndex(Chunk chunk, int index) {
        if (chunk == null || !usesExtendedHeight(chunk.getWorld())) {
            return index;
        }
        return storageIndexForSectionY(realisticPhysicsSectionY(chunk, index), chunk.getWorld());
    }

    public static int realisticPhysicsMinSection(World world) {
        return usesExtendedHeight(world) ? MIN_Y >> 4 : 0;
    }

    public static int realisticPhysicsMinSection(Chunk chunk) {
        return chunk == null ? 0 : realisticPhysicsMinSection(chunk.getWorld());
    }

    public static int realisticPhysicsMaxSection(World world) {
        return usesExtendedHeight(world) ? MAX_Y_EXCLUSIVE >> 4 : 16;
    }

    public static int realisticPhysicsMaxSection(Chunk chunk) {
        if (chunk == null) {
            return 15;
        }
        return usesExtendedHeight(chunk.getWorld())
                ? MAX_Y_EXCLUSIVE >> 4 : chunk.getBlockStorageArray().length - 1;
    }

    public static int realisticPhysicsMinY(World world) {
        return usesExtendedHeight(world) ? MIN_Y : 0;
    }

    public static int realisticPhysicsMaxY(World world) {
        return usesExtendedHeight(world) ? MAX_Y_EXCLUSIVE - 1 : 255;
    }

    public static int realisticPhysicsPlayerSectionIndex(EntityPlayer player) {
        if (player == null) {
            return 0;
        }
        return realisticPhysicsSectionIndex(player.world, player.getPosition().getY() >> 4);
    }

    public static int minSectionY(World world) {
        return minY(world) >> 4;
    }

    public static int maxSectionYExclusive(World world) {
        return (maxYExclusive(world) + 15) >> 4;
    }

    public static int maxYInclusive(World world) {
        return maxYExclusive(world) - 1;
    }

    public static int maxYInclusive(Chunk chunk) {
        return maxYExclusive(chunk) - 1;
    }

    public static int distantHorizonsMinNonEmptyHeight(Chunk chunk) {
        int minHeight = minY(chunk);
        boolean found = false;
        ExtendedBlockStorage[] storage = chunk.getBlockStorageArray();
        for (int index = 0; index < storage.length; index++) {
            ExtendedBlockStorage section = storage[index];
            if (section != null && section != Chunk.NULL_BLOCK_STORAGE && !section.isEmpty()) {
                int sectionMinY = sectionBaseYForChunkIndex(index, chunk);
                minHeight = found ? Math.min(minHeight, sectionMinY) : sectionMinY;
                found = true;
            }
        }
        return minHeight;
    }

    public static int distantHorizonsMaxNonEmptyHeight(Chunk chunk) {
        int maxHeight = minY(chunk) + 16;
        ExtendedBlockStorage[] storage = chunk.getBlockStorageArray();
        for (int index = 0; index < storage.length; index++) {
            ExtendedBlockStorage section = storage[index];
            if (section != null && section != Chunk.NULL_BLOCK_STORAGE && !section.isEmpty()) {
                maxHeight = Math.max(maxHeight,
                        sectionBaseYForChunkIndex(index, chunk) + 16);
            }
        }
        return maxHeight;
    }

    public static int getSectionBasedHeight(Chunk chunk, int startY) {
        World world = chunk.getWorld();
        int minimumY = minY(world);
        int minSectionY = minimumY >> 4;
        int maxSectionY = (maxYExclusive(world, minimumY) - 1) >> 4;
        for (int sectionY = maxSectionY; sectionY >= minSectionY; sectionY--) {
            int index = inRangeSlot(sectionY);
            ExtendedBlockStorage[] storage = chunk.getBlockStorageArray();
            if (index >= storage.length) continue;
            ExtendedBlockStorage section = storage[index];
            if (section != null && section != Chunk.NULL_BLOCK_STORAGE && !section.isEmpty()) {
                return (sectionY << 4) + 15;
            }
        }
        return minimumY - 1;
    }

    public static int sectionMinYForStorageIndex(int storageIndex, World world) {
        return (minSectionY(world) + storageIndex) << 4;
    }

    public static int decodeXaeroHeight(int encodedHeight, int caveStart) {
        if (caveStart == -1 || caveStart == Integer.MAX_VALUE
                || caveStart == Integer.MIN_VALUE) {
            return encodedHeight & 255;
        }
        return decodeXaeroHeightNearReference(encodedHeight, caveStart);
    }

    public static int decodeXaeroWorldMapHeight(int encodedHeight, int caveStart,
            int surfaceReference) {
        int reference = caveStart == Integer.MAX_VALUE || caveStart == Integer.MIN_VALUE
                ? surfaceReference : caveStart;
        return decodeXaeroHeightNearReference(encodedHeight, reference);
    }

    public static int decodeXaeroHeightNearReference(int encodedHeight, int referenceHeight) {
        int encoded = encodedHeight & 255;
        int base = Math.floorDiv(referenceHeight, 256) * 256;
        int decoded = base + encoded;
        if (decoded > referenceHeight + 128) {
            decoded -= 256;
        } else if (decoded < referenceHeight - 128) {
            decoded += 256;
        }
        return decoded;
    }

    public static int decodeXaeroWorldMapHeightAt(int encodedHeight, int caveStart, World world,
            int chunkX, int chunkZ, int localX, int localZ) {
        if (caveStart != Integer.MAX_VALUE && caveStart != Integer.MIN_VALUE) {
            return decodeXaeroHeightNearReference(encodedHeight, caveStart);
        }
        return decodeXaeroSurfaceHeight(encodedHeight, world, chunkX, chunkZ, localX, localZ);
    }

    public static int decodeXaeroSurfaceHeight(int encodedHeight, World world,
            int chunkX, int chunkZ, int localX, int localZ) {
        if (!isExtended(world)) {
            return encodedHeight & 255;
        }
        Chunk chunk = loadedChunk(world, chunkX, chunkZ);
        if (chunk == null) {
            return encodedHeight & 255;
        }
        int surfaceHeight = chunk.getHeightValue(localX & 15, localZ & 15);
        return decodeXaeroHeightNearReference(encodedHeight, surfaceHeight);
    }

    public static int getXaeroSurfaceHeight(Chunk chunk, int localX, int localZ) {
        World world = chunk.getWorld();
        if (!isExtended(world)) {
            return chunk.getHeightValue(localX & 15, localZ & 15);
        }

        int x = localX & 15;
        int z = localZ & 15;
        int minimumY = minY(world);
        for (int sectionY = (maxYExclusive(world, minimumY) - 1) >> 4;
             sectionY >= (minimumY >> 4); sectionY--) {
            ExtendedBlockStorage section = getStorageForSectionY(chunk, sectionY);
            if (section == null || section == Chunk.NULL_BLOCK_STORAGE || section.isEmpty()) {
                continue;
            }
            int sectionBaseY = sectionY << 4;
            for (int offsetY = 15; offsetY >= 0; offsetY--) {
                int y = sectionBaseY + offsetY;
                if (chunk.getBlockLightOpacity(toWorldPos(chunk, x, y, z)) != 0) {
                    return y + 1;
                }
            }
        }
        return minimumY;
    }

    public static ExtendedBlockStorage getStorageForSectionY(Chunk chunk, int sectionY) {
        int index = storageIndexForSectionY(sectionY, chunk.getWorld());
        ExtendedBlockStorage[] storage = chunk.getBlockStorageArray();
        return index >= 0 && index < storage.length ? storage[index] : null;
    }

    public static int getVoxelMapBlockHeight(boolean nether, boolean caves, World world, int x,
            int z, int playerHeight) {
        int height = world.getChunkFromBlockCoords(new BlockPos(x, playerHeight, z))
                .getHeightValue(x & 15, z & 15);
        if (!nether && !caves || height <= playerHeight) {
            return height;
        }
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos(x, playerHeight, z);
        IBlockState state = world.getBlockState(cursor);
        if (state.getLightOpacity() == 0 && state.getMaterial() != Material.LAVA) {
            int minimumY = minY(world);
            for (int y = playerHeight - 1; y >= minimumY; y--) {
                cursor.setY(y);
                state = world.getBlockState(cursor);
                if (state.getLightOpacity() > 0 || state.getMaterial() == Material.LAVA) {
                    return y + 1;
                }
            }
            return minimumY;
        }
        int ceiling = nether ? Math.min(127, maxYExclusive(world)) : maxYExclusive(world);
        for (int y = playerHeight + 1; y <= playerHeight + 10 && y < ceiling; y++) {
            cursor.setY(y);
            state = world.getBlockState(cursor);
            if (state.getLightOpacity() == 0 && state.getMaterial() != Material.LAVA) {
                return y;
            }
        }
        return -1;
    }

    public static int[] getVoxelMapSeafloorHeight(World world, int x, int z, int height) {
        int seafloorHeight = height;
        int underwaterTransparentHeight = -1;
        int minimumY = minY(world);
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos(x, seafloorHeight - 1, z);
        IBlockState state = world.getBlockState(cursor);
        while (state.getLightOpacity() < 5 && state.getMaterial() != Material.WATER
            && seafloorHeight > minimumY + 1) {
            seafloorHeight--;
            cursor.setY(seafloorHeight - 1);
            state = world.getBlockState(cursor);
            Material material = state.getMaterial();
            if (material.blocksMovement() && material != Material.ICE
                    && underwaterTransparentHeight == -1) {
                underwaterTransparentHeight = seafloorHeight;
            }
        }
        return new int[] {seafloorHeight, underwaterTransparentHeight};
    }

    public static int encodeVoxelMapHeight(int height) {
        World world = voxelMapWorld;
        if (!isExtended(world)) {
            return height;
        }
        int minimumY = minY(world);
        if (height < minimumY) {
            return 0;
        }
        return MathHelper.clamp(height - minimumY + 1, 1, 255);
    }

    private static int topExclusive(Chunk chunk, World world, int minimumY) {
        ExtendedBlockStorage top = getTopStorage(chunk);
        int base = top == null ? minimumY : top.getYLocation();
        return Math.min(maxYExclusive(world, minimumY), base + 16);
    }

    public static void setVoxelMapWorld(World world) {
        voxelMapWorld = world;
    }

    public static int getWorldLight(World world, BlockPos pos) {
        int y = pos.getY();
        int sampleY = clampYToWorld(y, world);
        if (sampleY > y) return 0;
        if (sampleY != y) {
            pos = new BlockPos(pos.getX(), sampleY, pos.getZ());
        }
        return world.getChunkFromBlockCoords(pos).getLightSubtracted(pos, 0);
    }

    public static int decodeVoxelMapHeight(int encoded) {
        World world = voxelMapWorld;
        if (!isExtended(world) || encoded == 0) {
            return encoded;
        }
        return minY(world) + encoded - 1;
    }

    public static boolean isSectionVisuallyEmpty(World world, int chunkX, int sectionY,
            int chunkZ) {
        Chunk chunk = loadedChunk(world, chunkX, chunkZ);
        if (chunk == null || chunk.isEmpty()) {
            return true;
        }
        ExtendedBlockStorage section = getStorageForSectionY(chunk, sectionY);
        return section == Chunk.NULL_BLOCK_STORAGE || section.isEmpty();
    }

    public static int entitySectionIndexForChunk(int sectionY, Chunk chunk) {
        return storageIndexForSectionY(sectionY, chunk.getWorld());
    }

    public static int sectionYForStorageIndex(int index, World world) {
        if (FFDCoreCompat.isCaveBiomesApiPresent()) {
            return -4 + index;
        }
        if (usesDepthsUpdateHeight(world)) {
            if (index >= 0 && index < 20) {
                return index;
            }
            if (index >= 20 && index < EXTENDED_SECTION_COUNT) {
                return -1 - (index - 20);
            }
            return Integer.MIN_VALUE;
        }
        if (!isExtended(world) || index < LEGACY_SECTION_COUNT) {
            return index;
        }
        if (index < 20) {
            return -4 + index - LEGACY_SECTION_COUNT;
        }
        return 16 + index - 20;
    }

    public static int sectionBaseYForStorageIndex(int index, World world) {
        return sectionYForStorageIndex(index, world) << 4;
    }

    public static int sectionBaseYForChunkIndex(int index, Chunk chunk) {
        return sectionBaseYForStorageIndex(index, chunk.getWorld());
    }

    public static int fullSectionMask(Chunk chunk) {
        return usesExtendedHeight(chunk.getWorld())
                ? FULL_SECTION_MASK : 0x0000FFFF;
    }

    public static int normalizeSectionMask(Chunk chunk, int mask) {
        return usesExtendedHeight(chunk.getWorld())
                && mask == 0x0000FFFF ? FULL_SECTION_MASK : mask;
    }

    public static int packLocalBlockChange(int x, int y, int z) {
        return (x & 15) << 12 | (z & 15) << 8 | y & 255 | (y & 0xF00) << 8;
    }

    public static int unpackLocalBlockY(int packed) {
        int y = packed & 255 | packed >> 8 & 0xF00;
        return y << 20 >> 20;
    }

    public static IBlockState getBlockState(Chunk chunk, int x, int y, int z) {
        World world = chunk.getWorld();
        if (world.getWorldType() == WorldType.DEBUG_ALL_BLOCK_STATES) {
            if (y == 60) {
                return Blocks.BARRIER.getDefaultState();
            }
            if (y == 70) {
                IBlockState state = ChunkGeneratorDebug.getBlockStateFor(x, z);
                return state == null ? Blocks.AIR.getDefaultState() : state;
            }
            return Blocks.AIR.getDefaultState();
        }

        int index = storageIndex(y, world);
        ExtendedBlockStorage[] storage = chunk.getBlockStorageArray();
        if (index < 0 || index >= storage.length) {
            return Blocks.AIR.getDefaultState();
        }
        ExtendedBlockStorage section = storage[index];
        return section == Chunk.NULL_BLOCK_STORAGE
                ? Blocks.AIR.getDefaultState()
                : section.get(x & 15, y & 15, z & 15);
    }

    public static ExtendedBlockStorage getTopStorage(Chunk chunk) {
        ExtendedBlockStorage top = null;
        for (ExtendedBlockStorage section : chunk.getBlockStorageArray()) {
            if (section != Chunk.NULL_BLOCK_STORAGE
                    && (top == null || section.getYLocation() > top.getYLocation())) {
                top = section;
            }
        }
        return top;
    }

    public static int getTopFilledSegment(Chunk chunk) {
        ExtendedBlockStorage top = getTopStorage(chunk);
        return top == null ? minY(chunk.getWorld()) : top.getYLocation();
    }

    public static int getWorldLight(World world, BlockPos pos, boolean checkNeighbors) {
        if (pos.getX() < -30000000 || pos.getZ() < -30000000
                || pos.getX() >= 30000000 || pos.getZ() >= 30000000) {
            return 15;
        }
        int y = pos.getY();
        int sampleY = clampYToWorld(y, world);
        if (sampleY > y) return 0;
        if (sampleY != y) {
            pos = new BlockPos(pos.getX(), sampleY, pos.getZ());
        } else if (checkNeighbors && world.getBlockState(pos).useNeighborBrightness()) {
            int light = getWorldLight(world, pos.up(), false);
            light = Math.max(light, getWorldLight(world, pos.east(), false));
            light = Math.max(light, getWorldLight(world, pos.west(), false));
            light = Math.max(light, getWorldLight(world, pos.south(), false));
            return Math.max(light, getWorldLight(world, pos.north(), false));
        }
        return world.getChunkFromBlockCoords(pos).getLightSubtracted(pos, world.getSkylightSubtracted());
    }

    public static int getWorldLightFromNeighborsFor(World world, EnumSkyBlock type, BlockPos pos) {
        if (!world.provider.hasSkyLight() && type == EnumSkyBlock.SKY) {
            return 0;
        }
        if (pos.getY() < 0) {
            int minimumY = minY(world);
            if (pos.getY() < minimumY) pos = new BlockPos(pos.getX(), minimumY, pos.getZ());
        }
        if (!world.isValid(pos)) return type.defaultLightValue;
        ChunkProviderServer provider = vanillaProvider(world);
        Chunk chunk = null;
        IBlockState state;
        if (provider != null) {
            chunk = provider.id2ChunkMap.get(ChunkPos.asLong(pos.getX() >> 4, pos.getZ() >> 4));
            if (chunk == null) return type.defaultLightValue;
            state = chunk.getBlockState(pos);
        } else {
            if (!world.isBlockLoaded(pos)) return type.defaultLightValue;
            state = world.getBlockState(pos);
        }
        if (state.useNeighborBrightness()) {
            int light = getWorldLightFor(world, type, pos.up());
            light = Math.max(light, getWorldLightFor(world, type, pos.east()));
            light = Math.max(light, getWorldLightFor(world, type, pos.west()));
            light = Math.max(light, getWorldLightFor(world, type, pos.south()));
            return Math.max(light, getWorldLightFor(world, type, pos.north()));
        }
        return (chunk == null ? world.getChunkFromBlockCoords(pos) : chunk).getLightFor(type, pos);
    }

    public static int getWorldLightFor(World world, EnumSkyBlock type, BlockPos pos) {
        int prepared = ModernLightAccess.light(world, type, pos);
        if (prepared >= 0) return prepared;
        if (pos.getY() < 0) {
            int minimumY = minY(world);
            if (pos.getY() < minimumY) pos = new BlockPos(pos.getX(), minimumY, pos.getZ());
        }
        if (!world.isValid(pos)) return type.defaultLightValue;
        Chunk chunk = presentColumn(world, pos);
        return chunk == null ? type.defaultLightValue : chunk.getLightFor(type, pos);
    }

    @Nullable
    private static ChunkProviderServer vanillaProvider(World world) {
        if (world.getClass() != WorldServer.class && world.getClass() != WorldServerMulti.class) return null;
        IChunkProvider provider = world.getChunkProvider();
        return provider != null && provider.getClass() == ChunkProviderServer.class ? (ChunkProviderServer) provider : null;
    }

    @Nullable
    private static Chunk loadedChunk(World world, int x, int z) {
        IChunkProvider provider = world.getChunkProvider();
        if (provider == null) return null;
        return provider.getClass() == ChunkProviderServer.class
                ? ((ChunkProviderServer) provider).id2ChunkMap.get(ChunkPos.asLong(x, z))
                : provider.getLoadedChunk(x, z);
    }

    @Nullable
    private static Chunk presentColumn(World world, BlockPos pos) {
        ChunkProviderServer provider = vanillaProvider(world);
        if (provider != null) return provider.id2ChunkMap.get(ChunkPos.asLong(pos.getX() >> 4, pos.getZ() >> 4));
        return world.isBlockLoaded(pos) ? world.getChunkFromBlockCoords(pos) : null;
    }

    @Nullable
    private static Chunk heightColumn(World world, int x, int minimumY, int z) {
        ChunkProviderServer provider = vanillaProvider(world);
        if (provider != null) return provider.id2ChunkMap.get(ChunkPos.asLong(x >> 4, z >> 4));
        return world.isBlockLoaded(new BlockPos(x, minimumY, z), true)
                ? world.getChunkFromChunkCoords(x >> 4, z >> 4) : null;
    }

    public static int getWorldHeight(World world, int x, int z) {
        if (x >= -30000000 && z >= -30000000 && x < 30000000 && z < 30000000) {
            boolean legacy = usesLegacyWorldgenHeight();
            int minimumY = !legacy && usesExtendedHeight(world) ? MIN_Y : 0;
            Chunk chunk = heightColumn(world, x, minimumY, z);
            int height = chunk == null ? minimumY : chunk.getHeightValue(x & 15, z & 15);
            return legacy
                ? MathHelper.clamp(height, 0, 255) : height;
        }
        return world.getSeaLevel() + 1;
    }

    public static int getChunksLowestHorizon(World world, int x, int z) {
        if (x >= -30000000 && z >= -30000000 && x < 30000000 && z < 30000000) {
            int minimumY = minY(world);
            Chunk chunk = heightColumn(world, x, minimumY, z);
            return chunk == null ? minimumY : chunk.getLowestHeight();
        }
        return world.getSeaLevel() + 1;
    }

    public static BlockPos getTopSolidOrLiquidBlock(World world, BlockPos pos) {
        return getTopSolidOrLiquidBlock(world, world.getChunkFromBlockCoords(pos), pos);
    }

    public static BlockPos getTopSolidOrLiquidBlock(Chunk chunk, BlockPos pos) {
        return getTopSolidOrLiquidBlock(chunk.getWorld(), chunk, pos);
    }

    private static BlockPos getTopSolidOrLiquidBlock(World world, Chunk chunk, BlockPos pos) {
        int minY = minY(world);
        int y = Math.min(maxYExclusive(world, minY), chunk.getTopFilledSegment() + 16);
        BlockPos.MutableBlockPos below = new BlockPos.MutableBlockPos(pos.getX(), y, pos.getZ());
        while (y > minY) {
            below.setY(y - 1);
            IBlockState state = chunk.getBlockState(below);
            if (state.getMaterial().blocksMovement()) {
                BlockPos support = below.toImmutable();
                if (!state.getBlock().isLeaves(state, world, support)
                        && !state.getBlock().isFoliage(world, support)) break;
            }
            y--;
        }
        return new BlockPos(pos.getX(), y, pos.getZ());
    }

    public static void decorateBiome(Biome biome, World world, Random random, BlockPos pos) {
        try (WorldgenHeightScope ignored = enterLegacyWorldgenHeight()) {
            biome.decorate(world, random, pos);
        }
    }

    @Nullable
    public static Chunk loadedSpawnColumn(World world, int chunkX, int chunkZ) {
        Chunk chunk = loadedChunk(world, chunkX, chunkZ);
        return chunk != null && chunk.isLoaded() ? chunk : null;
    }

    public static boolean skipSpawnAttempt(boolean playerNearby, World world, BlockPos pos) {
        return playerNearby || loadedSpawnColumn(world, pos.getX() >> 4, pos.getZ() >> 4) == null;
    }

    @Nullable
    public static BlockPos getRandomChunkPosition(World world, int chunkX, int chunkZ) {
        Chunk chunk = loadedSpawnColumn(world, chunkX, chunkZ);
        if (chunk == null) return null;
        int x = chunkX * 16 + world.rand.nextInt(16);
        int z = chunkZ * 16 + world.rand.nextInt(16);
        int minY = minY(world);
        int height = chunk.getHeight(new BlockPos(x, minY, z));
        if (!isExtended(world)) {
            int top = MathHelper.roundUp(height + 1, 16);
            int y = world.rand.nextInt(top > 0 ? top : chunk.getTopFilledSegment() + 16 - 1);
            return new BlockPos(x, y, z);
        }
        int topExclusive = minY + MathHelper.roundUp(height + 1 - minY, 16);
        int range = Math.max(1, topExclusive - minY);
        return new BlockPos(x, minY + world.rand.nextInt(range), z);
    }

    public static List<NextTickListEntry> getPendingBlockUpdates(WorldServer world,
                                                                 Chunk chunk, boolean remove) {
        int minX = (chunk.x << 4) - 2;
        int maxX = minX + 18;
        int minZ = (chunk.z << 4) - 2;
        int maxZ = minZ + 18;
        int minimumY = minY(world);
        return world.getPendingBlockUpdates(new StructureBoundingBox(minX, minimumY, minZ,
            maxX, maxYExclusive(world, minimumY), maxZ), remove);
    }

    public static boolean canBlockFreezeBody(World world, BlockPos pos, boolean noWaterAdj) {
        Biome biome = world.getBiome(pos);
        if (biome.getTemperature(pos) >= 0.15F || isOutsideBuildHeight(world, pos)
                || world.getLightFor(EnumSkyBlock.BLOCK, pos) >= 10) {
            return false;
        }
        IBlockState state = world.getBlockState(pos);
        Block block = state.getBlock();
        if ((block != Blocks.WATER && block != Blocks.FLOWING_WATER)
                || state.getValue(BlockLiquid.LEVEL) != 0) {
            return false;
        }
        if (!noWaterAdj) {
            return true;
        }
        return !(world.getBlockState(pos.west()).getMaterial() == Material.WATER
                && world.getBlockState(pos.east()).getMaterial() == Material.WATER
                && world.getBlockState(pos.north()).getMaterial() == Material.WATER
                && world.getBlockState(pos.south()).getMaterial() == Material.WATER);
    }

    public static boolean canSnowAtBody(World world, BlockPos pos, boolean checkLight) {
        Biome biome = world.getBiome(pos);
        if (biome.getTemperature(pos) >= 0.15F) {
            return false;
        }
        if (!checkLight) {
            return true;
        }
        if (isOutsideBuildHeight(world, pos) || world.getLightFor(EnumSkyBlock.BLOCK, pos) >= 10) {
            return false;
        }
        IBlockState state = world.getBlockState(pos);
        return state.getBlock().isAir(state, world, pos) && Blocks.SNOW_LAYER.canPlaceBlockAt(world, pos);
    }

    public static IBlockState getChunkCacheBlockState(World world, int chunkX, int chunkZ,
            Chunk[][] chunks, BlockPos pos) {
        if (isOutsideBuildHeight(world, pos)) return Blocks.AIR.getDefaultState();
        return chunkCacheStateInBounds(world, chunkX, chunkZ, chunks, pos);
    }

    private static IBlockState chunkCacheStateInBounds(World world, int chunkX, int chunkZ,
                                                       Chunk[][] chunks, BlockPos pos) {
        int x = (pos.getX() >> 4) - chunkX;
        int z = (pos.getZ() >> 4) - chunkZ;
        return isChunkCacheIndexValid(chunks, x, z) ? chunks[x][z].getBlockState(pos)
                : ModernGenerationLifecycle.isActive(world)
                        ? Blocks.BARRIER.getDefaultState() : Blocks.AIR.getDefaultState();
    }

    public static int getChunkCacheLightForExt(World world, int chunkX, int chunkZ,
            Chunk[][] chunks, EnumSkyBlock type, BlockPos pos) {
        if (type == EnumSkyBlock.SKY && !world.provider.hasSkyLight()) {
            if (usesEndFlashLight(world)) {
                int x = (pos.getX() >> 4) - chunkX;
                int z = (pos.getZ() >> 4) - chunkZ;
                return isChunkCacheIndexValid(chunks, x, z) ? EndFlashLighting.sample(chunks[x][z], pos) : 0;
            }
            return 0;
        }
        if (isOutsideBuildHeight(world, pos)) {
            return type.defaultLightValue;
        }
        IBlockState state = chunkCacheStateInBounds(world, chunkX, chunkZ, chunks, pos);
        if (state.useNeighborBrightness()) {
            int light = 0;
            for (EnumFacing facing : EnumFacing.VALUES) {
                light = Math.max(light, getChunkCacheLightFor(world, chunkX, chunkZ,
                        chunks, type, pos.offset(facing)));
                if (light >= 15) {
                    return light;
                }
            }
            return light;
        }
        return getChunkCacheLightFor(world, chunkX, chunkZ, chunks, type, pos);
    }

    public static int endFlashPackedLight(int packed, World world, BlockPos pos) {
        if (!usesEndFlashLight(world) || world.provider.hasSkyLight()) return packed;
        Chunk chunk = loadedChunk(world, pos.getX() >> 4, pos.getZ() >> 4);
        return chunk == null ? packed : packed | EndFlashLighting.sample(chunk, pos) << 20;
    }

    static boolean usesEndFlashLight(World world) {
        return world.isRemote && FFDConfig.endFlashes
                && world.provider.getDimensionType() == DimensionType.THE_END;
    }

    public static int getChunkCacheLightFor(World world, int chunkX, int chunkZ,
            Chunk[][] chunks, EnumSkyBlock type, BlockPos pos) {
        if (isOutsideBuildHeight(world, pos)) {
            return type.defaultLightValue;
        }
        int x = (pos.getX() >> 4) - chunkX;
        int z = (pos.getZ() >> 4) - chunkZ;
        return isChunkCacheIndexValid(chunks, x, z) ? chunks[x][z].getLightFor(type, pos)
                : type.defaultLightValue;
    }

    public static boolean isChunkCacheSideSolid(World world, int chunkX, int chunkZ,
            Chunk[][] chunks, BlockPos pos, EnumFacing side, boolean defaultValue) {
        if (isOutsideBuildHeight(world, pos)) {
            return defaultValue;
        }
        int x = (pos.getX() >> 4) - chunkX;
        int z = (pos.getZ() >> 4) - chunkZ;
        if (!isChunkCacheIndexValid(chunks, x, z)) {
            return defaultValue;
        }
        IBlockState state = chunks[x][z].getBlockState(pos);
        return state.getBlock().isSideSolid(state, world, pos, side);
    }

    public static boolean isChunkCacheIndexValid(Chunk[][] chunks, int x, int z) {
        return x >= 0 && x < chunks.length && z >= 0 && z < chunks[x].length && chunks[x][z] != null;
    }

    public static void queueWaterLightSync(Chunk chunk, BlockPos pos, int section) {
        World world = chunk.getWorld();
        if (!(world instanceof WorldServer)) {
            return;
        }
        PlayerChunkMapEntry entry = ((WorldServer) world).getPlayerChunkMap().getEntry(chunk.x, chunk.z);
        if (entry == null || !entry.isSentToPlayers() || entry.getWatchingPlayers().isEmpty()
            || PENDING_WATER_RELIGHT.contains(chunk)) {
            return;
        }
        if (world.provider.getDimension() != -1 || !NetherGeneration.isModern(world)) {
            IBlockState state = chunk.getBlockState(pos);
            if (state.getMaterial() != Material.WATER && !WaterloggedBlockApi.isWaterlogged(state)) return;
        }
        synchronized (PENDING_WATER_LIGHT_SYNC) {
            PendingLight pending = PENDING_WATER_LIGHT_SYNC.computeIfAbsent(chunk, k -> new PendingLight());
            pending.sections |= 1 << section;
        }
    }

    public static Set<NextTickListEntry> selectPendingTickSet(Set<NextTickListEntry> pendingTicks,
            World world) {
        return DeepCaves.isDeepCaves(world) ? new ObjectOpenHashSet<>(pendingTicks) : pendingTicks;
    }

    public static void syncWaterLighting(World world) {
        if (!(world instanceof WorldServer)) {
            return;
        }
        ObjectArrayList<Chunk> pendingChunks;
        IntArrayList masks;
        synchronized (PENDING_WATER_LIGHT_SYNC) {
            if (PENDING_WATER_LIGHT_SYNC.isEmpty()) return;
            pendingChunks = new ObjectArrayList<>();
            masks = new IntArrayList();
            Iterator<Map.Entry<Chunk, PendingLight>> iterator = PENDING_WATER_LIGHT_SYNC.entrySet().iterator();
            while (iterator.hasNext()) {
                Map.Entry<Chunk, PendingLight> pending = iterator.next();
                Chunk chunk = pending.getKey();
                if (chunk.getWorld() != world) {
                    continue;
                }
                pendingChunks.add(chunk);
                masks.add(pending.getValue().sections);
                iterator.remove();
            }
        }
        Object[] chunks = pendingChunks.elements();
        int[] sections = masks.elements();
        for (int i = 0, count = pendingChunks.size(); i < count; i++) {
            Chunk chunk = (Chunk) chunks[i];
            PlayerChunkMapEntry entry = ((WorldServer) world).getPlayerChunkMap().getEntry(chunk.x, chunk.z);
            if (entry != null && entry.getChunk() == chunk && entry.isSentToPlayers()
                && !entry.getWatchingPlayers().isEmpty() && !PENDING_WATER_RELIGHT.contains(chunk)) {
                entry.sendPacket(new SPacketChunkData(chunk, sections[i]));
            }
        }
    }

    public static int getLightFor(Chunk chunk, EnumSkyBlock type, BlockPos pos) {
        World world = chunk.getWorld();
        if (type == EnumSkyBlock.SKY && !world.provider.hasSkyLight()) {
            return 0;
        }
        int index = storageIndex(pos.getY(), world);
        ExtendedBlockStorage[] storage = chunk.getBlockStorageArray();
        if (index < 0 || index >= storage.length) {
            return type.defaultLightValue;
        }
        ExtendedBlockStorage section = storage[index];
        if (section == Chunk.NULL_BLOCK_STORAGE) {
            return chunk.canSeeSky(pos) ? type.defaultLightValue : 0;
        }
        return type == EnumSkyBlock.SKY
                ? section.getSkyLight() == null ? 0
                        : section.getSkyLight(pos.getX() & 15, pos.getY() & 15, pos.getZ() & 15)
                : type == EnumSkyBlock.BLOCK
                        ? section.getBlockLight(pos.getX() & 15, pos.getY() & 15, pos.getZ() & 15)
                        : type.defaultLightValue;
    }

    public static void setLightFor(Chunk chunk, EnumSkyBlock type, BlockPos pos, int value) {
        World world = chunk.getWorld();
        if (type == EnumSkyBlock.SKY && !world.provider.hasSkyLight()) {
            return;
        }
        int index = storageIndex(pos.getY(), world);
        ExtendedBlockStorage[] storage = chunk.getBlockStorageArray();
        if (index < 0 || index >= storage.length) {
            return;
        }
        ExtendedBlockStorage section = storage[index];
        if (section == Chunk.NULL_BLOCK_STORAGE) {
            section = new ExtendedBlockStorage(pos.getY() >> 4 << 4, world.provider.hasSkyLight());
            storage[index] = section;
            chunk.generateSkylightMap();
        }
        if (type == EnumSkyBlock.SKY) {
            int previous = section.getSkyLight(pos.getX() & 15, pos.getY() & 15, pos.getZ() & 15);
            section.setSkyLight(pos.getX() & 15, pos.getY() & 15, pos.getZ() & 15, value);
            if (previous != value) {
                queueWaterLightSync(chunk, pos, index);
            }
        } else if (type == EnumSkyBlock.BLOCK) {
            int previous = section.getBlockLight(pos.getX() & 15, pos.getY() & 15, pos.getZ() & 15);
            section.setBlockLight(pos.getX() & 15, pos.getY() & 15, pos.getZ() & 15, value);
            if (previous != value) {
                queueWaterLightSync(chunk, pos, index);
            }
        }
        chunk.markDirty();
    }

    @Nullable
    private static IBlockState standardAir(Chunk chunk, World world) {
        if (chunk.getClass() != Chunk.class || world == null
            || world.getWorldType() == WorldType.DEBUG_ALL_BLOCK_STATES) return null;
        IBlockState air = Blocks.AIR.getDefaultState();
        return air.getClass() == BlockStateContainer.StateImplementation.class
            && air.getBlock().getClass() == BlockAir.class && AirOpacity.DEFAULT ? air : null;
    }

    private static int columnHeight(Chunk chunk, World world, int x, int z, int minimumY,
                                    int topExclusive, @Nullable IBlockState air) {
        int worldX = (chunk.x << 4) + x;
        int worldZ = (chunk.z << 4) + z;
        for (int y = topExclusive - 1; y >= minimumY; y--) {
            int opacity;
            if (air == null) {
                opacity = chunk.getBlockLightOpacity(new BlockPos(worldX, y, worldZ));
            } else {
                if ((y & 15) == 15 && getStorageForSectionY(chunk, y >> 4) == Chunk.NULL_BLOCK_STORAGE
                    && air.getLightOpacity() == 0) {
                    y -= 15;
                    continue;
                }
                IBlockState state = chunk.getBlockState(worldX, y, worldZ);
                opacity = state == air ? air.getLightOpacity()
                    : state.getLightOpacity(world, new BlockPos(worldX, y, worldZ));
            }
            if (opacity != 0) return y + 1;
        }
        return minimumY;
    }

    public static void generateHeightMap(Chunk chunk, int[] precipitationHeightMap) {
        World world = chunk.getWorld();
        int minY = minY(world);
        int topExclusive = topExclusive(chunk, world, minY);
        IBlockState air = standardAir(chunk, world);
        int[] heightMap = chunk.getHeightMap();
        Arrays.fill(heightMap, minY);
        Arrays.fill(precipitationHeightMap, -999);
        if (air == null || air.getLightOpacity() != 0
                || !PacketHeightMap.scan(chunk, world, minY, topExclusive, air, heightMap)) {
            for (int x = 0; x < 16; x++) {
                for (int z = 0; z < 16; z++) {
                    heightMap[z << 4 | x] = columnHeight(chunk, world, x, z, minY, topExclusive, air);
                }
            }
        }
        chunk.setHeightMap(heightMap);
        chunk.markDirty();
    }

    public static int getLightSubtracted(Chunk chunk, BlockPos pos, int amount) {
        World world = chunk.getWorld();
        int index = storageIndex(pos.getY(), world);
        ExtendedBlockStorage[] storage = chunk.getBlockStorageArray();
        if (index < 0 || index >= storage.length) {
            return 0;
        }
        ExtendedBlockStorage section = storage[index];
        if (section == Chunk.NULL_BLOCK_STORAGE) {
            return world.provider.hasSkyLight() && chunk.canSeeSky(pos)
                    && amount < EnumSkyBlock.SKY.defaultLightValue
                    ? EnumSkyBlock.SKY.defaultLightValue - amount : 0;
        }
        int x = pos.getX() & 15;
        int y = pos.getY() & 15;
        int z = pos.getZ() & 15;
        int sky = world.provider.hasSkyLight() ? section.getSkyLight(x, y, z) - amount : 0;
        return Math.max(sky, section.getBlockLight(x, y, z));
    }

    public static void generateSkylightMap(Chunk chunk, int[] precipitationHeightMap) {
        World world = chunk.getWorld();
        int minY = minY(world);
        int topExclusive = topExclusive(chunk, world, minY);
        IBlockState air = standardAir(chunk, world);
        int[] heightMap = chunk.getHeightMap();
        Arrays.fill(heightMap, minY);
        Arrays.fill(precipitationHeightMap, -999);
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                heightMap[z << 4 | x] = columnHeight(chunk, world, x, z, minY, topExclusive, air);
                if (!world.provider.hasSkyLight()) {
                    continue;
                }
                int skyLight = 15;
                for (int y = topExclusive - 1; y >= minY && skyLight > 0; y--) {
                    int opacity = chunk.getBlockLightOpacity(toWorldPos(chunk, x, y, z));
                    if (opacity == 0 && skyLight != 15) {
                        opacity = 1;
                    }
                    skyLight -= opacity;
                    if (skyLight <= 0) {
                        break;
                    }
                    int index = storageIndex(y, world);
                    ExtendedBlockStorage section = index < 0 ? Chunk.NULL_BLOCK_STORAGE
                            : chunk.getBlockStorageArray()[index];
                    if (section != Chunk.NULL_BLOCK_STORAGE) {
                        section.setSkyLight(x, y & 15, z, skyLight);
                    }
                }
            }
        }
        chunk.setHeightMap(heightMap);
        chunk.markDirty();
    }

    public static BlockPos getPrecipitationHeight(Chunk chunk, int[] precipitationHeightMap, BlockPos pos) {
        int y = precipitationHeightY(chunk, precipitationHeightMap, pos.getX(), pos.getZ());
        return new BlockPos(pos.getX(), y, pos.getZ());
    }

    public static int precipitationHeightY(Chunk chunk, int worldX, int worldZ) {
        return precipitationHeightY(chunk, chunk.precipitationHeightMap, worldX, worldZ);
    }

    private static int precipitationHeightY(Chunk chunk, int[] precipitationHeightMap, int worldX, int worldZ) {
        int localX = worldX & 15;
        int localZ = worldZ & 15;
        int key = localX | localZ << 4;
        if (precipitationHeightMap[key] == -999) {
            World world = chunk.getWorld();
            int minY = minY(world);
            int topY = topExclusive(chunk, world, minY) - 1;
            int result = minY;
            BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos(worldX, topY, worldZ);
            for (int y = topY; y >= minY; y--) {
                cursor.setY(y);
                IBlockState state = chunk.getBlockState(cursor);
                Material material = state.getMaterial();
                if (material.blocksMovement() || material.isLiquid()) {
                    result = y + 1;
                    break;
                }
            }
            precipitationHeightMap[key] = result;
        }
        return precipitationHeightMap[key];
    }

    public static boolean isEmptyBetween(Chunk chunk, int startY, int endY) {
        World world = chunk.getWorld();
        if (startY < 0 || endY >= 256 || endY > DeepCaves.TOP && DeepCaves.isDeepCaves(world)) {
            int minY = minY(world);
            startY = Math.max(startY, minY);
            endY = Math.min(endY, maxYExclusive(world, minY) - 1);
        }
        if (startY > endY) return true;
        int startSectionY = startY >> 4;
        int endSectionY = endY >> 4;
        ExtendedBlockStorage[] storage = chunk.getBlockStorageArray();
        for (int sectionY = startSectionY; sectionY <= endSectionY; sectionY++) {
            int index = inRangeSlot(sectionY);
            if (storage[index] != Chunk.NULL_BLOCK_STORAGE && !storage[index].isEmpty()) {
                return false;
            }
        }
        return true;
    }

    public static int enqueueRelightChecks(Chunk chunk, int queuedLightChecks) {
        World world = chunk.getWorld();
        int sectionCount = sectionCount(world);
        int totalChecks = sectionCount * 16 * 16;
        if (!world.isRemote && world.provider.getDimension() == -1
                && NetherChunkLighting.isInitialized(chunk)) {
            if (PENDING_WATER_RELIGHT.remove(chunk)) chunk.markDirty();
            return totalChecks;
        }
        if (queuedLightChecks >= totalChecks) {
            return queuedLightChecks;
        }
        boolean updatingWater = PENDING_WATER_RELIGHT.contains(chunk);
        ExtendedBlockStorage[] storage = chunk.getBlockStorageArray();
        for (int batch = 0; batch < 8 && queuedLightChecks < totalChecks; batch++, queuedLightChecks++) {
            int sectionIndex = queuedLightChecks % sectionCount;
            int localX = queuedLightChecks / sectionCount % 16;
            int localZ = queuedLightChecks / (sectionCount * 16);
            int baseY = sectionBaseYForStorageIndex(sectionIndex, world);
            ExtendedBlockStorage section = storage[sectionIndex];
            for (int localY = 0; localY < 16; localY++) {
                BlockPos pos = new BlockPos((chunk.x << 4) + localX, baseY + localY,
                        (chunk.z << 4) + localZ);
                boolean edge = localY == 0 || localY == 15 || localX == 0 || localX == 15
                        || localZ == 0 || localZ == 15;
                IBlockState state = section == Chunk.NULL_BLOCK_STORAGE
                        ? Blocks.AIR.getDefaultState() : section.get(localX, localY, localZ);
                if (section == Chunk.NULL_BLOCK_STORAGE && edge
                        || section != Chunk.NULL_BLOCK_STORAGE
                        && (state.getBlock().isAir(state, world, pos) || state.getMaterial() == Material.WATER)) {
                    if (updatingWater && state.getMaterial() == Material.WATER
                            && !world.isAreaLoaded(pos, 17, false)) {
                        return queuedLightChecks;
                    }
                    for (EnumFacing facing : EnumFacing.VALUES) {
                        BlockPos neighbor = pos.offset(facing);
                        if (world.getBlockState(neighbor).getLightValue(world, neighbor) > 0) {
                            world.checkLight(neighbor);
                        }
                    }
                    world.checkLight(pos);
                }
            }
        }
        if (queuedLightChecks >= totalChecks && PENDING_WATER_RELIGHT.remove(chunk)) {
            chunk.markDirty();
            if (world instanceof WorldServer) {
                PlayerChunkMapEntry entry =
                        ((WorldServer) world).getPlayerChunkMap().getEntry(chunk.x, chunk.z);
                if (entry != null && !entry.getWatchingPlayers().isEmpty()) {
                    entry.sendPacket(new SPacketChunkData(
                            chunk, fullSectionMask(chunk)));
                }
            }
        }
        return queuedLightChecks;
    }

    public static void getEntitiesWithinAABBForEntity(Chunk chunk, Entity excluded, AxisAlignedBB bounds,
                                                      List<Entity> output, Predicate<? super Entity> filter) {
        World world = chunk.getWorld();
        int minSectionY = MathHelper.floor((bounds.minY - World.MAX_ENTITY_RADIUS) / 16.0D);
        int maxSectionY = MathHelper.floor((bounds.maxY + World.MAX_ENTITY_RADIUS) / 16.0D);
        boolean extendedHeight = (minSectionY < 0 || maxSectionY >= LEGACY_SECTION_COUNT)
                && usesExtendedHeight(world) && !usesLegacyWorldgenHeight();
        int worldMinSectionY = extendedHeight ? MIN_Y >> 4 : 0;
        int worldMaxSectionY = maxEntitySectionY(world, extendedHeight, maxSectionY);
        minSectionY = MathHelper.clamp(minSectionY, worldMinSectionY, worldMaxSectionY);
        maxSectionY = MathHelper.clamp(maxSectionY, worldMinSectionY, worldMaxSectionY);
        EntitySectionReader reader = chunk instanceof EntitySectionReader ? (EntitySectionReader) chunk : null;
        ClassInheritanceMultiMap<Entity>[] entityLists = reader == null ? chunk.getEntityLists() : null;
        for (int sectionY = minSectionY; sectionY <= maxSectionY; sectionY++) {
            int storageIndex = storageIndexForSectionY(sectionY, world);
            if (storageIndex < 0) continue;
            Iterator<? extends Entity> candidates;
            if (reader == null) {
                if (storageIndex >= entityLists.length) continue;
                ClassInheritanceMultiMap<Entity> section = entityLists[storageIndex];
                if (section.isEmpty()) continue;
                candidates = section.iterator();
            } else {
                candidates = reader.ffd$getEntityCandidates(storageIndex, excluded, bounds, filter);
                if (candidates == null) continue;
            }
            while (candidates.hasNext()) {
                Entity entity = candidates.next();
                if (entity == excluded || !entity.getEntityBoundingBox().intersects(bounds)) {
                    continue;
                }
                if (filter == null || filter.apply(entity)) {
                    output.add(entity);
                }
                Entity[] parts = entity.getParts();
                if (parts == null) {
                    continue;
                }
                for (Entity part : parts) {
                    if (part != excluded && part.getEntityBoundingBox().intersects(bounds)
                        && (filter == null || filter.apply(part))) {
                        output.add(part);
                    }
                }
            }
        }
    }

    public static void relightBlock(Chunk chunk, int x, int y, int z) {
        World world = chunk.getWorld();
        int minY = minY(world);
        int[] heightMap = chunk.getHeightMap();
        int oldHeight = heightMap[z << 4 | x];
        int newHeight = Math.max(y, oldHeight);
        while (newHeight > minY
            && chunk.getBlockLightOpacity(toWorldPos(chunk, x, newHeight - 1, z)) == 0) {
            newHeight--;
        }
        if (newHeight == oldHeight) {
            return;
        }

        world.markBlocksDirtyVertical(x + chunk.x * 16, z + chunk.z * 16, newHeight, oldHeight);
        heightMap[z << 4 | x] = newHeight;
        int worldX = chunk.x * 16 + x;
        int worldZ = chunk.z * 16 + z;
        ExtendedBlockStorage[] storage = chunk.getBlockStorageArray();
        if (world.provider.hasSkyLight()) {
            int from = Math.min(newHeight, oldHeight);
            int to = Math.max(newHeight, oldHeight);
            int light = newHeight < oldHeight ? 15 : 0;
            for (int currentY = from; currentY < to; currentY++) {
                int index = storageIndex(currentY, world);
                if (index >= 0 && storage[index] != Chunk.NULL_BLOCK_STORAGE) {
                    storage[index].setSkyLight(x, currentY & 15, z, light);
                    world.notifyLightSet(new BlockPos(worldX, currentY, worldZ));
                }
            }

            int skyLight = 15;
            for (int currentY = newHeight - 1; currentY >= minY && skyLight > 0; currentY--) {
                int opacity = chunk.getBlockLightOpacity(toWorldPos(chunk, x, currentY, z));
                skyLight -= opacity == 0 ? 1 : opacity;
                skyLight = Math.max(0, skyLight);
                int index = storageIndex(currentY, world);
                if (index >= 0 && storage[index] != Chunk.NULL_BLOCK_STORAGE) {
                    storage[index].setSkyLight(x, currentY & 15, z, skyLight);
                }
            }
        }

        chunk.setHeightMap(heightMap);
        if (world.provider.hasSkyLight()) {
            int from = Math.min(oldHeight, newHeight);
            int to = Math.max(oldHeight, newHeight);
            for (EnumFacing facing : EnumFacing.Plane.HORIZONTAL) {
                updateSkylightNeighborHeight(world, worldX + facing.getFrontOffsetX(),
                    worldZ + facing.getFrontOffsetZ(), from, to);
            }
            updateSkylightNeighborHeight(world, worldX, worldZ, from, to);
        }
        chunk.markDirty();
    }

    public static BlockPos toWorldPos(Chunk chunk, int localX, int y, int localZ) {
        return new BlockPos((chunk.x << 4) + localX, y, (chunk.z << 4) + localZ);
    }

    public static void updateSkylightNeighborHeight(World world, int x, int z, int startY, int endY) {
        if (endY <= startY || !world.isAreaLoaded(new BlockPos(x, minY(world), z), 16)) {
            return;
        }
        for (int y = startY; y < endY; y++) {
            world.checkLightFor(EnumSkyBlock.SKY, new BlockPos(x, y, z));
        }
    }

    public static int totalRelightChecks(World world) {
        return sectionCount(world) * 16 * 16;
    }

    public static void loadWaterLighting(Chunk chunk, NBTTagCompound data) {
        if (!chunk.getWorld().isRemote && data.getInteger(WATER_LIGHTING_TAG) < WATER_LIGHTING_VERSION) {
            boolean repairedBubbleColumns = repairBubbleColumnHeightMap(chunk);
            if (data.getInteger(WATER_LIGHTING_TAG) >= 2 && !repairedBubbleColumns) {
                return;
            }
            PENDING_WATER_RELIGHT.add(chunk);
            synchronized (PENDING_WATER_LIGHT_SYNC) {
                PENDING_WATER_LIGHT_SYNC.remove(chunk);
            }
            chunk.resetRelightChecks();
        }
    }

    public static boolean repairBubbleColumnHeightMap(Chunk chunk) {
        int[] heights = chunk.getHeightMap();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int column = 0; column < heights.length; column++) {
            pos.setPos((chunk.x << 4) + (column & 15), heights[column],
                (chunk.z << 4) + (column >> 4));
            if (chunk.getBlockState(pos).getBlock()
                == FFDBlocks.BUBBLE_COLUMN) {
                chunk.generateSkylightMap();
                return true;
            }
        }
        return false;
    }

    public static void saveWaterLighting(Chunk chunk, NBTTagCompound data) {
        if (!chunk.getWorld().isRemote && !PENDING_WATER_RELIGHT.contains(chunk)) {
            data.setInteger(WATER_LIGHTING_TAG, WATER_LIGHTING_VERSION);
        }
    }

    public interface EntitySectionReader {
        @Nullable
        Iterator<? extends Entity> ffd$getEntityCandidates(int storageIndex, @Nullable Entity excluded,
                                                           AxisAlignedBB bounds, @Nullable Predicate<? super Entity> filter);
    }

    private static final class HeightContext {
        private final WeakReference<Thread> owner = new WeakReference<>(Thread.currentThread());
        private final IntArrayList compatScopes = new IntArrayList(4);
        private int mode;

        private void setMode(int next) {
            if (next == mode) return;
            if (next == WORLDGEN_HEIGHT_LEGACY) {
                if (LEGACY_THREADS.incrementAndGet() == 1) firstLegacyThread = owner;
            } else if (mode == WORLDGEN_HEIGHT_LEGACY) {
                if (firstLegacyThread == owner) firstLegacyThread = null;
                LEGACY_THREADS.decrementAndGet();
            }
            mode = next;
        }
    }

    public static final class WorldgenHeightScope implements AutoCloseable {
        private final int previousMode;
        private final int compatDepth;
        private boolean closed;

        private WorldgenHeightScope(int mode) {
            HeightContext context = HEIGHT_CONTEXT.get();
            previousMode = context.mode;
            compatDepth = context.compatScopes.size();
            context.setMode(mode);
        }

        @Override
        public void close() {
            if (closed) {
                return;
            }
            closed = true;
            HeightContext context = HEIGHT_CONTEXT.get();
            if (context.compatScopes.size() > compatDepth) {
                context.compatScopes.size(compatDepth);
            }
            context.setMode(previousMode);
        }
    }

    public static boolean checkChunkColumnLight(Chunk chunk, int x, int z) {
        World world = chunk.getWorld();
        if (chunk.getClass() == Chunk.class && world instanceof WorldServer) {
            ChunkProviderServer provider = ((WorldServer) world).getChunkProvider();
            if ((world.getClass() == WorldServer.class && provider != null
                    && provider.getClass() == ChunkProviderServer.class
                    && provider.chunkGenerator instanceof ChunkGeneratorExtended)
                    || ModernGenerationLifecycle.schedulerFor(provider) != null) {
                return ModernChunkLighting.checkColumn(chunk, x, z);
            }
            if (ModernLightAccess.supportsVanillaColumns(world, provider)) {
                return ModernChunkLighting.checkColumnLight(chunk, x, z);
            }
        }
        int minY = minY(world);
        int topY = getTopFilledSegment(chunk) + 15;
        boolean foundOpaque = false;
        boolean foundFullOpaqueBelowSea = false;
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos((chunk.x << 4) + x, minY,
                (chunk.z << 4) + z);
        for (int y = topY; y > world.getSeaLevel() || y > minY && !foundFullOpaqueBelowSea; y--) {
            cursor.setY(y);
            int opacity = chunk.getBlockLightOpacity(cursor);
            if (opacity == 255 && y < world.getSeaLevel()) {
                foundFullOpaqueBelowSea = true;
            }
            if (!foundOpaque && opacity > 0) {
                foundOpaque = true;
            } else if (foundOpaque) {
                IBlockState state = chunk.getBlockState(cursor);
                if ((opacity == 0 || state.getMaterial() == Material.WATER
                        || chunk.getLightFor(EnumSkyBlock.BLOCK, cursor) > 0
                        || chunk.getLightFor(EnumSkyBlock.SKY, cursor) > 0
                        || WaterloggedBlockApi.isWaterlogged(state)) && !world.checkLight(cursor)) {
                    return false;
                }
            }
        }
        for (int y = cursor.getY(); y > minY; y--) {
            cursor.setY(y);
            IBlockState state = chunk.getBlockState(cursor);
            if ((state.getLightValue(world, cursor) > 0 || state.getMaterial() == Material.WATER
                    || chunk.getLightFor(EnumSkyBlock.BLOCK, cursor) > 0
                    || chunk.getLightFor(EnumSkyBlock.SKY, cursor) > 0
                    || WaterloggedBlockApi.isWaterlogged(state)) && !world.checkLight(cursor)) {
                return false;
            }
        }
        return true;
    }

    public static int maxEntitySectionY(World world, boolean extendedHeight, int maxSectionY) {
        int deepCavesMaxSectionY = DeepCaves.TOP >> 4;
        if (maxSectionY > deepCavesMaxSectionY && DeepCaves.isDeepCaves(world)) {
            return deepCavesMaxSectionY;
        }
        return extendedHeight ? (MAX_Y_EXCLUSIVE - 1) >> 4 : LEGACY_SECTION_COUNT - 1;
    }

    private static final class PendingLight {
        private int sections;
    }

    private static final class AirOpacity {
        static final boolean DEFAULT = inheritsDefaultOpacity();

        private static boolean inheritsDefaultOpacity() {
            try {
                return BlockAir.class.getMethod("getLightOpacity", IBlockState.class,
                    IBlockAccess.class, BlockPos.class).getDeclaringClass() == Block.class;
            } catch (ReflectiveOperationException | LinkageError | SecurityException unavailable) {
                return false;
            }
        }
    }

    public static int clampEntityQuerySection(int sectionY, int minSectionY, int maxSectionY,
            Chunk chunk) {
        World world = chunk.getWorld();
        int deepCavesMaxSectionY = DeepCaves.TOP >> 4;
        if (sectionY > deepCavesMaxSectionY && DeepCaves.isDeepCaves(world)) {
            return deepCavesMaxSectionY;
        }
        if (sectionY < minSectionY || sectionY >= LEGACY_SECTION_COUNT) {
            if (usesExtendedHeight(world) && !usesLegacyWorldgenHeight()) {
                return MathHelper.clamp(sectionY, MIN_Y >> 4, (MAX_Y_EXCLUSIVE - 1) >> 4);
            }
            return MathHelper.clamp(sectionY, minSectionY, Math.min(maxSectionY, LEGACY_SECTION_COUNT - 1));
        }
        return Math.min(sectionY, maxSectionY);
    }
}
