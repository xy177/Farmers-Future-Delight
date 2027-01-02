package xy177.farmersfuturedelight.common.worldgen;

import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import net.minecraft.world.gen.IChunkGenerator;
import xy177.farmersfuturedelight.common.FFDConfig;
import xy177.farmersfuturedelight.common.registry.FFDBlocks;
import xy177.farmersfuturedelight.common.registry.FFDItems;
import xy177.farmersfuturedelight.common.world.ChunkGeneratorExtended;
import xy177.farmersfuturedelight.common.world.ChunkGeneratorModern;
import xy177.farmersfuturedelight.common.world.biome.FFDVerticalBiomeData;
import xy177.farmersfuturedelight.core.FFDGameplayHooks;
import xy177.farmersfuturedelight.core.FFDHeightHooks;

import javax.annotation.Nullable;
import java.util.Objects;
import java.util.function.IntBinaryOperator;

public final class FFDTerrainFeatures {
    public static final String FOSSIL_NOTIFY = "farmers_future_delight:fossil_notify";
    public static final String PUMPKIN_PLACED = "farmers_future_delight:mountain_pumpkin_placed";
    public static final int ICEBERG_CHUNK_RADIUS = 1;
    public static final int MOUNTAIN_CANOPY_CHUNK_RADIUS = 1;
    public static final int MOUNTAIN_COVER_CHUNK_RADIUS = 0;

    private FFDTerrainFeatures() {}

    public static boolean supports(IChunkGenerator generator) {
        return generator instanceof ChunkGeneratorModern || generator instanceof ChunkGeneratorExtended;
    }

    @FunctionalInterface
    public interface VerticalData {
        FFDVerticalBiomeData at(int chunkX, int chunkZ);
    }

    public static boolean mountainCandidate(int chunkX, int chunkZ, VerticalData snapshot) {
        boolean candidate = false;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                FFDVerticalBiomeData data = snapshot.at(chunkX + dx, chunkZ + dz);
                if (data == null) throw new IllegalStateException("Missing mountain biome neighborhood");
                candidate |= data.hasOverrides() || data.hasMountains();
            }
        }
        return candidate;
    }

    public static Frozen capture(WorldServer world) {
        if (!world.isCallingFromMinecraftThread()) throw new IllegalStateException("FFD terrain features require the world thread");
        IChunkGenerator generator = FFDStructureTerrain.generator(world);
        if (generator instanceof ChunkGeneratorExtended) {
            return ((ChunkGeneratorExtended) generator).captureTerrainFeatures(world);
        }
        if (!(generator instanceof ChunkGeneratorModern)) {
            throw new IllegalArgumentException("Expected an FFD overworld generator");
        }
        return ((ChunkGeneratorModern) generator).captureTerrainFeatures(world);
    }

    @Nullable
    public static Icebergs captureIcebergs(WorldServer world) {
        if (!world.isCallingFromMinecraftThread()) throw new IllegalStateException("Iceberg capture requires the world thread");
        if (world.provider.getDimension() != 0) return null;
        IChunkGenerator generator = FFDStructureTerrain.generator(world);
        if (supports(generator) || FFDHeightHooks.isExtended(world)) return null;
        WorldGenModernIcebergs icebergs = new WorldGenModernIcebergs(world.getSeed());
        synchronized (FFDConfig.class) {
            Block blue = FFDItems.effectiveBlock(FFDBlocks.BLUE_ICE);
            return new Icebergs(world.getSeed(), icebergs, blue == null ? null : blue.getDefaultState());
        }
    }

    public static void applyFossilNotification(WorldServer world, BlockPos pos, NBTTagCompound payload) {
        FFDFeature.applyNotification(world, pos, payload);
    }

    public static void applyPumpkinPlacement(WorldServer world, BlockPos pos, IBlockState expected) {
        if (!world.isCallingFromMinecraftThread() || expected.getBlock() != Blocks.PUMPKIN) {
            throw new IllegalStateException("Expected a vanilla pumpkin on the world thread");
        }
        Blocks.PUMPKIN.onBlockAdded(world, pos, expected);
    }

    public static Frozen capture(WorldServer world, WorldGenModernIcebergs icebergs,
                                 WorldGenModernMountainBiomes mountains, WorldGenModernFossils fossils) {
        if (!world.isCallingFromMinecraftThread()) throw new IllegalStateException("FFD terrain features require the world thread");
        long seed = world.getSeed();
        synchronized (FFDConfig.class) {
            Block blue = FFDItems.effectiveBlock(FFDBlocks.BLUE_ICE);
            return new Frozen(seed, icebergs, blue == null ? null : blue.getDefaultState(),
                    mountains, FFDItems.effectiveBlock(FFDBlocks.POWDER_SNOW),
                    FFDGameplayHooks.pumpkinStemFruit(Blocks.PUMPKIN), BeeNestTreeGeneration.freezeSettings(),
                    fossils.freeze(world));
        }
    }

    static int opacityHeight(FFDFeature.View area, int x, int z) {
        return area.legacyHeight(x, z);
    }

    public static class Icebergs {
        private final long seed;
        private final WorldGenModernIcebergs icebergs;
        private final IBlockState blue;

        private Icebergs(long seed, WorldGenModernIcebergs icebergs, IBlockState blue) {
            this.seed = seed;
            this.icebergs = Objects.requireNonNull(icebergs);
            this.blue = blue;
        }

        public boolean icebergCandidate(int sourceX, int sourceZ) {
            return icebergs.candidate(sourceX, sourceZ, blue);
        }

        public boolean icebergMayWrite(int sourceX, int sourceZ, int targetX, int targetZ) {
            return icebergs.candidate(sourceX, sourceZ, targetX, targetZ, blue);
        }

        public boolean icebergCandidate(int sourceX, int sourceZ, IntBinaryOperator surfaceBiomes) {
            return icebergMayWrite(sourceX, sourceZ, sourceX, sourceZ, surfaceBiomes);
        }

        public boolean icebergMayWrite(int sourceX, int sourceZ, int targetX, int targetZ, IntBinaryOperator surfaceBiomes) {
            return icebergs.candidate(sourceX, sourceZ, targetX, targetZ, blue, Objects.requireNonNull(surfaceBiomes));
        }

        public boolean icebergs(FFDFeature.View source, FFDFeature.Plan plan, int ordinal) {
            check(source, ordinal);
            return icebergs.plan(source, plan, ordinal, blue);
        }

        final void check(FFDFeature.View source, int ordinal) {
            if (source.seed() != seed || ordinal < 0) throw new IllegalArgumentException("Invalid FFD terrain feature input");
        }
    }

    public static final class Frozen extends Icebergs {
        private final WorldGenModernMountainBiomes mountains;
        private final Block powderSnow;
        private final Block pumpkin;
        private final BeeNestTreeGeneration.Settings hiveSettings;
        private final WorldGenModernFossils.Frozen fossils;

        private Frozen(long seed, WorldGenModernIcebergs icebergs, IBlockState blue, WorldGenModernMountainBiomes mountains,
                       Block powderSnow, Block pumpkin, BeeNestTreeGeneration.Settings hiveSettings,
                       WorldGenModernFossils.Frozen fossils) {
            super(seed, icebergs, blue);
            this.mountains = Objects.requireNonNull(mountains);
            this.powderSnow = powderSnow;
            this.pumpkin = pumpkin;
            this.hiveSettings = hiveSettings;
            this.fossils = fossils;
        }

        public boolean mountains(FFDFeature.View source, FFDFeature.Plan plan, int ordinal) {
            check(source, ordinal);
            return mountains.planCanopy(source, plan, ordinal, powderSnow, pumpkin, hiveSettings);
        }

        public boolean mountainCover(FFDFeature.View source, FFDFeature.Plan plan, int ordinal) {
            check(source, ordinal);
            return mountains.planCover(source, plan, ordinal);
        }

        public WorldGenModernFossils.Frozen fossils() { return fossils; }

    }
}
