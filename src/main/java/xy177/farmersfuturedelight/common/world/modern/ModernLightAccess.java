package xy177.farmersfuturedelight.common.world.modern;

import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.EnumSkyBlock;
import net.minecraft.world.World;
import net.minecraft.world.WorldProviderSurface;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.NibbleArray;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;
import net.minecraft.world.gen.ChunkProviderServer;
import net.minecraft.world.gen.ChunkGeneratorOverworld;
import net.minecraftforge.fml.common.Loader;
import xy177.farmersfuturedelight.common.block.WaterloggedPlantFluid;
import xy177.farmersfuturedelight.common.fluid.FFDStoredFluidStates;
import xy177.farmersfuturedelight.common.world.ChunkGeneratorExtended;
import xy177.farmersfuturedelight.common.world.deep.WorldProviderDeepCaves;
import xy177.farmersfuturedelight.core.FFDCoreCompat;
import xy177.farmersfuturedelight.core.FFDHeightHooks;

public final class ModernLightAccess implements AutoCloseable {
    private static final ThreadLocal<ModernLightAccess> CURRENT = new ThreadLocal<>();
    private static final int[] NEIGHBOR_X = {0, 0, 0, 0, -1, 1};
    private static final int[] NEIGHBOR_Y = {-1, 1, 0, 0, 0, 0};
    private static final int[] NEIGHBOR_Z = {0, 0, -1, 1, 0, 0};
    private static final int[] NEIGHBOR_LIGHT_OFFSETS = {-256, 256, -16, 16, -1, 1};
    private static final int[] AREA_ROWS = {0x1, 0x21, 0x421, 0x8421, 0x108421};
    private static final int LIGHT_CHECK_AREA = 0x1ce7;
    private final ModernLightAccess previous;
    private final WorldServer world;
    private final int minimumY;
    private final int maximumY;
    private final int[] sectionIndices;
    private final int originX;
    private final int originZ;
    private final boolean standardLighting;
    private final Chunk[] chunks = new Chunk[25];
    private final ExtendedBlockStorage[][] chunkStorage = new ExtendedBlockStorage[25][];
    private int loadedMask;

    private ModernLightAccess(Chunk center) {
        previous = CURRENT.get();
        world = (WorldServer) center.getWorld();
        Class<?> provider = world.provider.getClass();
        standardLighting = (provider == WorldProviderSurface.class || provider == WorldProviderDeepCaves.class)
                && !ExternalLighting.PRESENT;
        minimumY = FFDHeightHooks.minY(world);
        maximumY = FFDHeightHooks.maxYExclusive(world);
        sectionIndices = new int[FFDHeightHooks.maxSectionYExclusive(world) - FFDHeightHooks.minSectionY(world)];
        for (int section = 0; section < sectionIndices.length; section++) {
            sectionIndices[section] = FFDHeightHooks.storageIndex(minimumY + (section << 4), world);
        }
        originX = center.x - 2;
        originZ = center.z - 2;
        for (int offsetZ = 0; offsetZ < 5; offsetZ++) {
            for (int offsetX = 0; offsetX < 5; offsetX++) {
                chunk(originX + offsetX, originZ + offsetZ);
            }
        }
        CURRENT.set(this);
    }

    public static boolean isOpenFor(World world) {
        return currentFor(world) != null;
    }

    static ModernLightAccess currentFor(World world) {
        ModernLightAccess access = CURRENT.get();
        return access != null && access.world == world ? access : null;
    }

    private static final class ExternalLighting {
        private static final boolean PULSAR = Loader.isModLoaded("pulsar");
        private static final boolean PRESENT = Loader.isModLoaded("alfheim")
                || Loader.isModLoaded("phosphor") || Loader.isModLoaded("starlight")
                || Loader.isModLoaded("fluidlogged_api")
                || FFDCoreCompat.detect("atomicstryker/dynamiclights/client/DynamicLights.class");
    }

    public static boolean supportsVanillaColumns(World world, ChunkProviderServer provider) {
        return provider != null && provider.getClass() == ChunkProviderServer.class
                && provider.chunkGenerator != null && provider.chunkGenerator.getClass() == ChunkGeneratorOverworld.class
                && world.getClass() == WorldServer.class && world.provider.getClass() == WorldProviderSurface.class
                && !ExternalLighting.PRESENT && !ExternalLighting.PULSAR && !WaterloggedPlantFluid.hasRegisteredAdapters();
    }

    public static ModernLightAccess openTreeLighting(World world, int x, int z) {
        if (world.getClass() != WorldServer.class || world.provider.getClass() != WorldProviderSurface.class
                || isOpenFor(world) || ExternalLighting.PRESENT || ExternalLighting.PULSAR
                || WaterloggedPlantFluid.hasRegisteredAdapters()) return null;
        ChunkProviderServer provider = ((WorldServer) world).getChunkProvider();
        if (provider == null || provider.getClass() != ChunkProviderServer.class) return null;
        Chunk chunk = provider.id2ChunkMap.get(ChunkPos.asLong(x >> 4, z >> 4));
        return chunk != null && chunk.getClass() == Chunk.class ? open(chunk) : null;
    }

    boolean canCheckColumnLight(Chunk chunk) {
        if (!standardLighting || chunk.getClass() != Chunk.class
                || WaterloggedPlantFluid.hasRegisteredAdapters()) return false;
        int chunkX = chunk.x;
        int chunkZ = chunk.z;
        int offsetX = chunkX - originX;
        int offsetZ = chunkZ - originZ;
        if (offsetX < 1 || offsetX > 3 || offsetZ < 1 || offsetZ > 3
                || chunkX < -1875000 || chunkX >= 1875000 || chunkZ < -1875000 || chunkZ >= 1875000
                || chunks[offsetZ * 5 + offsetX] != chunk) return false;
        int area = LIGHT_CHECK_AREA << ((offsetZ - 1) * 5 + offsetX - 1);
        return (loadedMask & area) == area;
    }

    boolean nonEmittingLightMatches(Chunk chunk, ExtendedBlockStorage section, BlockPos pos,
                                   int opacity, boolean hasSkyLight) {
        int y = pos.getY();
        int localY = y & 15;
        if (y <= minimumY || y >= maximumY - 1 || section == Chunk.NULL_BLOCK_STORAGE
                || section.getClass() != ExtendedBlockStorage.class) return false;
        int localX = pos.getX() & 15;
        int localZ = pos.getZ() & 15;
        int index = localY << 8 | localZ << 4 | localX;
        int attenuation = Math.max(1, opacity);
        if (localX == 0 || localX == 15 || localY == 0 || localY == 15 || localZ == 0 || localZ == 15) {
            return boundaryLightMatches(chunk, section, pos, index, attenuation, hasSkyLight);
        }
        if (!attenuatedLightUnchanged(section.getBlockLight(), index, attenuation)) return false;
        if (hasSkyLight) {
            NibbleArray sky = section.getSkyLight();
            if (sky == null || sky.getClass() != NibbleArray.class) return false;
            int stored = sky.getFromIndex(index);
            if (stored == 15 ? !chunk.canSeeSky(pos)
                    : !attenuatedLightMatches(sky, index, attenuation, stored) || chunk.canSeeSky(pos)) return false;
        }
        return true;
    }

    private boolean boundaryLightMatches(Chunk chunk, ExtendedBlockStorage section, BlockPos pos,
                                         int index, int attenuation, boolean hasSkyLight) {
        NibbleArray block = section.getBlockLight();
        NibbleArray sky = hasSkyLight ? section.getSkyLight() : null;
        if (!isStandardLightArray(block) || hasSkyLight && !isStandardLightArray(sky)) return false;
        int storedBlock = block.getFromIndex(index);
        int storedSky = hasSkyLight ? sky.getFromIndex(index) : 0;
        int x = pos.getX();
        int y = pos.getY();
        int z = pos.getZ();
        int sectionY = y >> 4;
        int rawBlock = 0;
        int rawSky = 0;
        for (int direction = 0; direction < NEIGHBOR_X.length; direction++) {
            int neighborX = x + NEIGHBOR_X[direction];
            int neighborY = y + NEIGHBOR_Y[direction];
            int neighborZ = z + NEIGHBOR_Z[direction];
            int light;
            if (neighborX >> 4 == chunk.x && neighborY >> 4 == sectionY && neighborZ >> 4 == chunk.z) {
                int neighbor = index + NEIGHBOR_LIGHT_OFFSETS[direction];
                light = block.getFromIndex(neighbor) | (hasSkyLight ? sky.getFromIndex(neighbor) << 4 : 0);
            } else {
                light = boundaryLight(neighborX, neighborY, neighborZ, hasSkyLight);
                if (light < 0) return false;
            }
            rawBlock = Math.max(rawBlock, (light & 15) - attenuation);
            rawSky = Math.max(rawSky, (light >> 4) - attenuation);
        }
        return rawBlock == storedBlock && (!hasSkyLight || storedSky == (chunk.canSeeSky(pos) ? 15 : rawSky));
    }

    private int boundaryLight(int x, int y, int z, boolean hasSkyLight) {
        if (x < -30000000 || x >= 30000000 || z < -30000000 || z >= 30000000) return -1;
        int slot = slot(x >> 4, z >> 4);
        if (slot < 0) return -1;
        ExtendedBlockStorage[] storage = chunkStorage[slot];
        if (storage == null) return -1;
        int sectionIndex = sectionIndices[(y - minimumY) >> 4];
        if (sectionIndex < 0 || sectionIndex >= storage.length) return -1;
        ExtendedBlockStorage section = storage[sectionIndex];
        if (section == Chunk.NULL_BLOCK_STORAGE || section.getClass() != ExtendedBlockStorage.class) return -1;
        NibbleArray block = section.getBlockLight();
        NibbleArray sky = hasSkyLight ? section.getSkyLight() : null;
        if (!isStandardLightArray(block) || hasSkyLight && !isStandardLightArray(sky)) return -1;
        int index = (y & 15) << 8 | (z & 15) << 4 | x & 15;
        return block.getFromIndex(index) | (hasSkyLight ? sky.getFromIndex(index) << 4 : 0);
    }

    private static boolean isStandardLightArray(NibbleArray light) {
        return light != null && light.getClass() == NibbleArray.class;
    }

    private static boolean attenuatedLightUnchanged(NibbleArray light, int index, int attenuation) {
        return light != null && light.getClass() == NibbleArray.class
                && attenuatedLightMatches(light, index, attenuation, light.getFromIndex(index));
    }

    private static boolean attenuatedLightMatches(NibbleArray light, int index, int attenuation, int stored) {
        if (attenuation >= 15) return stored == 0;
        if (stored == 0) {
            for (int offset : NEIGHBOR_LIGHT_OFFSETS) {
                if (light.getFromIndex(index + offset) > attenuation) return false;
            }
            return true;
        }
        int maximum = 0;
        for (int offset : NEIGHBOR_LIGHT_OFFSETS) {
            maximum = Math.max(maximum, light.getFromIndex(index + offset));
            if (maximum == 15) break;
        }
        return maximum - attenuation == stored;
    }

    public static ModernLightAccess open(Chunk chunk) {
        World world = chunk.getWorld();
        if (world.getClass() != WorldServer.class) return null;
        ChunkProviderServer provider = ((WorldServer) world).getChunkProvider();
        return provider != null && provider.getClass() == ChunkProviderServer.class
                && ((chunk.getClass() == Chunk.class && provider.chunkGenerator instanceof ChunkGeneratorExtended)
                    || ModernGenerationLifecycle.schedulerFor(provider) != null)
                ? new ModernLightAccess(chunk) : null;
    }

    public static int areaLoaded(World world, int startX, int startY, int startZ,
                                 int endX, int endY, int endZ) {
        ModernLightAccess access = CURRENT.get();
        if (access == null || access.world != world) return -1;
        if (endY < access.minimumY || startY >= access.maximumY) return 0;
        int firstX = startX >> 4;
        int firstZ = startZ >> 4;
        int lastX = endX >> 4;
        int lastZ = endZ >> 4;
        if (firstX < access.originX || firstZ < access.originZ
                || lastX >= access.originX + 5 || lastZ >= access.originZ + 5) return -1;
        if (access.loadedMask == 0x1ffffff) return 1;
        if (firstX > lastX || firstZ > lastZ) return 1;
        int columns = (1 << (lastX - firstX + 1)) - 1;
        int firstSlot = (firstZ - access.originZ) * 5 + firstX - access.originX;
        int areaMask = (AREA_ROWS[lastZ - firstZ] * columns) << firstSlot;
        if ((access.loadedMask & areaMask) == areaMask) return 1;
        for (int chunkX = firstX; chunkX <= lastX; chunkX++) {
            for (int chunkZ = firstZ; chunkZ <= lastZ; chunkZ++) {
                if (access.chunk(chunkX, chunkZ) == null) return 0;
            }
        }
        return 1;
    }

    public static int light(World world, EnumSkyBlock type, BlockPos pos) {
        ModernLightAccess access = CURRENT.get();
        if (access == null || access.world != world) return -1;
        return access.lightAt(type, pos.getX(), pos.getY(), pos.getZ());
    }

    public static int neighborLight(World world, BlockPos pos, EnumSkyBlock type, int value, int opacity) {
        ModernLightAccess access = CURRENT.get();
        if (access == null || access.world != world) return -1;
        int originX = pos.getX();
        int originY = pos.getY();
        int originZ = pos.getZ();
        int localX = originX & 15;
        int localY = originY & 15;
        int localZ = originZ & 15;
        if (localX > 0 && localX < 15 && localY > 0 && localY < 15 && localZ > 0 && localZ < 15
                && originY > access.minimumY && originY < access.maximumY - 1
                && originX >= -30000000 && originX < 30000000 && originZ >= -30000000 && originZ < 30000000) {
            NibbleArray lights = access.lightArray(type, originX, originY, originZ);
            if (lights != null) {
                int index = localY << 8 | localZ << 4 | localX;
                for (int offset : NEIGHBOR_LIGHT_OFFSETS) {
                    value = Math.max(value, lights.getFromIndex(index + offset) - opacity);
                    if (value >= 14) return value;
                }
                return value;
            }
        }
        for (int direction = 0; direction < NEIGHBOR_X.length; direction++) {
            int blockX = originX + NEIGHBOR_X[direction];
            int blockY = originY + NEIGHBOR_Y[direction];
            int blockZ = originZ + NEIGHBOR_Z[direction];
            int light = access.lightAt(type, blockX, blockY, blockZ);
            if (light < 0) light = world.getLightFor(type, new BlockPos(blockX, blockY, blockZ));
            value = Math.max(value, light - opacity);
            if (value >= 14) return value;
        }
        return value;
    }

    private NibbleArray lightArray(EnumSkyBlock type, int x, int y, int z) {
        int chunkX = x >> 4;
        int chunkZ = z >> 4;
        int slot = slot(chunkX, chunkZ);
        if (slot < 0) return null;
        ExtendedBlockStorage[] storage = storage(slot, chunkX, chunkZ);
        if (storage == null) return null;
        if (type == EnumSkyBlock.SKY && !world.provider.hasSkyLight()) return null;
        int index = sectionIndices[(y - minimumY) >> 4];
        if (index < 0 || index >= storage.length) return null;
        ExtendedBlockStorage section = storage[index];
        if (section == Chunk.NULL_BLOCK_STORAGE || section.getClass() != ExtendedBlockStorage.class) return null;
        NibbleArray lights = type == EnumSkyBlock.SKY ? section.getSkyLight() : section.getBlockLight();
        return lights != null && lights.getClass() == NibbleArray.class ? lights : null;
    }

    public int lightAt(EnumSkyBlock type, int blockX, int blockY, int blockZ) {
        int height = Math.max(blockY, minimumY);
        if (height >= maximumY || blockX < -30000000 || blockZ < -30000000
                || blockX >= 30000000 || blockZ >= 30000000) return type.defaultLightValue;
        int chunkX = blockX >> 4;
        int chunkZ = blockZ >> 4;
        if (chunkX < originX || chunkZ < originZ
                || chunkX >= originX + 5 || chunkZ >= originZ + 5) return -1;
        Chunk chunk = chunk(chunkX, chunkZ);
        if (chunk == null) return type.defaultLightValue;
        if (chunk.getClass() != Chunk.class) return -1;
        if (type == EnumSkyBlock.SKY && !world.provider.hasSkyLight()) return 0;
        ExtendedBlockStorage[] storage = chunk.getBlockStorageArray();
        int index = sectionIndices[(height - minimumY) >> 4];
        if (index < 0 || index >= storage.length) return type.defaultLightValue;
        ExtendedBlockStorage section = storage[index];
        if (section == Chunk.NULL_BLOCK_STORAGE) {
            return height >= chunk.getHeightValue(blockX & 15, blockZ & 15) ? type.defaultLightValue : 0;
        }
        return type == EnumSkyBlock.SKY ? section.getSkyLight() == null ? 0
                : section.getSkyLight(blockX & 15, height & 15, blockZ & 15)
                : section.getBlockLight(blockX & 15, height & 15, blockZ & 15);
    }

    public static int containedLight(int original, net.minecraft.world.IBlockAccess world, BlockPos pos) {
        ModernLightAccess access = CURRENT.get();
        if (access == null || access.world != world) return -1;
        return !ModernChunkLighting.isWaterlogged(state(access.world, pos), true)
                && !xy177.farmersfuturedelight.common.fluid.FFDStoredFluidStates.has(world, pos)
                ? original : -1;
    }

    public static net.minecraft.block.state.IBlockState state(World world, BlockPos pos) {
        ModernLightAccess access = CURRENT.get();
        if (access == null || access.world != world) return world.getBlockState(pos);
        int height = pos.getY();
        if (height < access.minimumY || height >= access.maximumY) {
            return net.minecraft.init.Blocks.AIR.getDefaultState();
        }
        int x = pos.getX();
        int z = pos.getZ();
        int chunkX = x >> 4;
        int chunkZ = z >> 4;
        int slot = access.slot(chunkX, chunkZ);
        if (slot < 0) return world.getBlockState(pos);
        ExtendedBlockStorage[] storage = access.storage(slot, chunkX, chunkZ);
        if (storage == null) return world.getBlockState(pos);
        int index = access.sectionIndices[(height - access.minimumY) >> 4];
        ExtendedBlockStorage section = index < 0 || index >= storage.length ? null : storage[index];
        return section == null ? net.minecraft.init.Blocks.AIR.getDefaultState()
                : section.get(x & 15, height & 15, z & 15);
    }

    public static boolean skyVisible(World world, BlockPos pos) {
        ModernLightAccess access = CURRENT.get();
        if (access == null || access.world != world) return world.canSeeSky(pos);
        Chunk chunk = access.at(pos);
        return chunk == null || chunk.getClass() != Chunk.class
                ? world.canSeeSky(pos) : chunk.canSeeSky(pos);
    }

    public Chunk at(BlockPos pos) {
        int chunkX = pos.getX() >> 4;
        int chunkZ = pos.getZ() >> 4;
        int slot = slot(chunkX, chunkZ);
        if (slot < 0) return null;
        Chunk chunk = chunks[slot];
        return chunk != null ? chunk : chunk(chunkX, chunkZ);
    }

    private int slot(int chunkX, int chunkZ) {
        int x = chunkX - originX;
        int z = chunkZ - originZ;
        return x < 0 || x >= 5 || z < 0 || z >= 5 ? -1 : z * 5 + x;
    }

    private ExtendedBlockStorage[] storage(int slot, int chunkX, int chunkZ) {
        ExtendedBlockStorage[] storage = chunkStorage[slot];
        if (storage != null || chunks[slot] != null) return storage;
        chunk(chunkX, chunkZ);
        return chunkStorage[slot];
    }

    int columnSectionIndex(int blockY) {
        int index = (blockY - minimumY) >> 4;
        return index >= 0 && index < sectionIndices.length ? sectionIndices[index]
                : FFDHeightHooks.storageIndex(blockY, world);
    }

    public Chunk chunk(int chunkX, int chunkZ) {
        int index = (chunkZ - originZ) * 5 + chunkX - originX;
        Chunk chunk = chunks[index];
        if (chunk == null) {
            chunk = world.getChunkProvider().id2ChunkMap.get(ChunkPos.asLong(chunkX, chunkZ));
            chunks[index] = chunk;
            if (chunk != null) {
                loadedMask |= 1 << index;
                if (chunk.getClass() == Chunk.class) chunkStorage[index] = chunk.getBlockStorageArray();
            }
        }
        return chunk;
    }

    @Override
    public void close() {
        if (previous == null) CURRENT.remove();
        else CURRENT.set(previous);
    }
}
