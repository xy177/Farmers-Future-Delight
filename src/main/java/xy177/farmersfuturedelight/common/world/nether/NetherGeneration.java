package xy177.farmersfuturedelight.common.world.nether;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.World;
import net.minecraft.world.WorldProviderHell;
import net.minecraft.world.gen.ChunkGeneratorHell;
import net.minecraft.world.gen.IChunkGenerator;
import net.minecraft.world.storage.MapStorage;
import net.minecraft.world.storage.WorldSavedData;
import net.minecraftforge.fml.common.Loader;
import xy177.farmersfuturedelight.common.FFDConfig;

import java.io.File;
import java.util.Map;
import java.util.WeakHashMap;

public final class NetherGeneration {
    public static final int MIN_Y = 0;
    public static final int BUILD_HEIGHT = 256;
    public static final int GENERATION_HEIGHT = 128;
    public static final int SEA_LEVEL = 32;
    private static final String DATA_NAME = "ffd_nether_generation";
    private static final String ENGINE = "modern_nether_v1";
    private static final long PLAYER_CHUNK_BUDGET_NANOS = 10000000L;
    private static final Map<World, WorldState> WORLDS = new WeakHashMap<>();

    private NetherGeneration() {
    }

    public static IChunkGenerator create(World world, boolean structures, long seed) {
        if (FFDConfig.modernNetherGenerationMode == FFDConfig.FeatureMode.DISABLED
                || world.provider.getClass() != WorldProviderHell.class
                || FFDConfig.modernNetherGenerationMode == FFDConfig.FeatureMode.AUTO
                && Loader.isModLoaded("nether_api")) {
            return new ChunkGeneratorHell(world, structures, seed);
        }
        MapStorage storage = new MapStorage(world.getSaveHandler());
        GenerationData data = (GenerationData) storage.getOrLoadData(GenerationData.class, DATA_NAME);
        if (data == null) {
            data = new GenerationData(DATA_NAME);
            File region = new File(world.getSaveHandler().getWorldDirectory(), "DIM-1/region");
            File[] existing = region.listFiles((directory, name) -> name.endsWith(".mca"));
            data.engine = existing == null || existing.length == 0 ? ENGINE : "legacy";
            storage.setData(DATA_NAME, data);
            data.markDirty();
            storage.saveAllData();
        }
        if (!ENGINE.equals(data.engine) && FFDConfig.modernNetherGenerationMode != FFDConfig.FeatureMode.ENABLED) {
            return new ChunkGeneratorHell(world, structures, seed);
        }
        if (!ENGINE.equals(data.engine)) {
            data.engine = ENGINE;
            data.markDirty();
            storage.saveAllData();
        }
        NetherBiomeSource source = new NetherBiomeSource(seed);
        synchronized (WORLDS) {
            WORLDS.computeIfAbsent(world, ignored -> new WorldState()).source = source;
        }
        return new ChunkGeneratorNether(world, structures, seed, source);
    }

    public static boolean isModern(World world) {
        if (world == null) return false;
        if (!world.isRemote) return source(world) != null;
        if (world.provider.getDimension() != -1) return false;
        synchronized (WORLDS) {
            WorldState state = WORLDS.get(world);
            return state != null && state.clientActive;
        }
    }

    public static NetherBiomeSource source(World world) {
        if (world == null || world.provider == null || world.provider.getClass() != WorldProviderHell.class)
            return null;
        synchronized (WORLDS) {
            WorldState state = WORLDS.get(world);
            return state == null ? null : state.source;
        }
    }

    public static void beginPlayerTick(World world) {
        if (world.provider.getDimension() != -1) return;
        synchronized (WORLDS) {
            WorldState state = WORLDS.get(world);
            if (state != null && (world.isRemote ? state.clientActive : state.source != null)) {
                state.playerDeadline = System.nanoTime() + PLAYER_CHUNK_BUDGET_NANOS;
                state.hasDeadline = true;
            }
        }
    }

    public static boolean canPreparePlayerChunk(World world) {
        if (world.provider.getDimension() != -1) return true;
        synchronized (WORLDS) {
            WorldState state = WORLDS.get(world);
            return state == null || !state.hasDeadline || System.nanoTime() < state.playerDeadline;
        }
    }

    public static void activateClient(World world) {
        if (world.isRemote && world.provider.getDimension() == -1) {
            synchronized (WORLDS) {
                WORLDS.computeIfAbsent(world, ignored -> new WorldState()).clientActive = true;
            }
        }
    }

    public static void unload(World world) {
        synchronized (WORLDS) {
            WORLDS.remove(world);
        }
    }

    private static final class WorldState {
        NetherBiomeSource source;
        boolean clientActive;
        boolean hasDeadline;
        long playerDeadline;
    }

    public static final class GenerationData extends WorldSavedData {
        private String engine;

        public GenerationData(String name) { super(name); }
        @Override public void readFromNBT(NBTTagCompound data) { engine = data.getString("Engine"); }
        @Override public NBTTagCompound writeToNBT(NBTTagCompound data) { data.setString("Engine", engine); return data; }
    }
}
