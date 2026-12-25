package xy177.farmersfuturedelight.common.worldgen;

import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ReferenceOpenHashSet;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.WorldServer;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.chunk.ChunkPrimer;
import net.minecraft.world.gen.ChunkGeneratorFlat;
import net.minecraft.world.gen.ChunkGeneratorOverworld;
import net.minecraft.world.gen.IChunkGenerator;
import xy177.farmersfuturedelight.api.IntIntFunction;
import xy177.farmersfuturedelight.common.world.FFDWorldgenTerrain;
import xy177.farmersfuturedelight.core.FFDHeightHooks;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.function.IntBinaryOperator;

final class FFDStructureTerrain {
    private static final String BOP_GENERATOR = "biomesoplenty.common.world.ChunkGeneratorOverworldBOP";
    private static final ThreadLocal<Boolean> SAMPLING = ThreadLocal.withInitial(() -> false);
    private static final ClassValue<Optional<BopTerrainAccess>> BOP_TERRAIN_ACCESS = new ClassValue<Optional<BopTerrainAccess>>() {
        @Override
        protected Optional<BopTerrainAccess> computeValue(Class<?> type) {
            if (!BOP_GENERATOR.equals(type.getName())) return Optional.empty();
            try {
                Method generateTerrain = type.getMethod("setChunkAirStoneWater", int.class, int.class, ChunkPrimer.class);
                Method replaceBiomeBlocks = type.getMethod("replaceBlocksForBiome", int.class, int.class,
                        ChunkPrimer.class, Biome[].class);
                Field random = type.getDeclaredField("rand");
                if (!Random.class.isAssignableFrom(random.getType())) return Optional.empty();
                random.setAccessible(true);
                MethodHandles.Lookup lookup = MethodHandles.lookup();
                return Optional.of(new BopTerrainAccess(
                        lookup.unreflect(generateTerrain).asType(MethodType.methodType(
                                void.class, IChunkGenerator.class, int.class, int.class, ChunkPrimer.class)),
                        lookup.unreflect(replaceBiomeBlocks).asType(MethodType.methodType(
                                void.class, IChunkGenerator.class, int.class, int.class, ChunkPrimer.class, Biome[].class)),
                        lookup.unreflectGetter(random).asType(MethodType.methodType(Random.class, IChunkGenerator.class)),
                        lookup.unreflectSetter(random).asType(MethodType.methodType(void.class, IChunkGenerator.class, Random.class))));
            } catch (ReflectiveOperationException | SecurityException exception) {
                return Optional.empty();
            }
        }
    };
    private static final ClassValue<Optional<MethodHandle>> GENERATOR_DELEGATES = new ClassValue<Optional<MethodHandle>>() {
        @Override
        protected Optional<MethodHandle> computeValue(Class<?> type) {
            String fieldName;
            switch (type.getName()) {
                case "co.aikar.timings.TimedChunkGenerator":
                    fieldName = "timedGenerator";
                    break;
                case "org.bukkit.craftbukkit.v1_12_R1.generator.NormalChunkGenerator":
                    fieldName = "generator";
                    break;
                default:
                    return Optional.empty();
            }
            try {
                Field field = type.getDeclaredField(fieldName);
                if (!IChunkGenerator.class.isAssignableFrom(field.getType())) return Optional.empty();
                field.setAccessible(true);
                MethodHandle getter = MethodHandles.lookup().unreflectGetter(field);
                if (Modifier.isStatic(field.getModifiers())) {
                    getter = MethodHandles.dropArguments(getter, 0, IChunkGenerator.class);
                }
                return Optional.of(getter.asType(
                        MethodType.methodType(IChunkGenerator.class, IChunkGenerator.class)));
            } catch (ReflectiveOperationException | SecurityException exception) {
                return Optional.empty();
            }
        }
    };

    private FFDStructureTerrain() {
    }

    static boolean isSampling() {
        return SAMPLING.get();
    }

    static IntBinaryOperator heights(WorldServer world) {
        return heights(world, false, false);
    }

    static IntBinaryOperator floorHeights(WorldServer world) {
        return heights(world, false, true);
    }

    static IntIntFunction<IBlockState[]> columns(WorldServer world) {
        IChunkGenerator generator = generator(world);
        if (generator instanceof FFDWorldgenTerrain) return ((FFDWorldgenTerrain) generator)::structureBaseColumn;
        if (generator == null) return (blockX, blockZ) -> null;
        if (generator instanceof ChunkGeneratorFlat) {
            IBlockState[] column = flatColumn(world, (ChunkGeneratorFlat) generator);
            return (blockX, blockZ) -> column;
        }
        Optional<BopTerrainAccess> access = BOP_TERRAIN_ACCESS.get(generator.getClass());
        if (!access.isPresent() && generator.getClass() != ChunkGeneratorOverworld.class) return (blockX, blockZ) -> null;
        Long2ObjectOpenHashMap<ChunkPrimer> cache = new Long2ObjectOpenHashMap<>();
        return (blockX, blockZ) -> {
            long key = ChunkPos.asLong(blockX >> 4, blockZ >> 4);
            ChunkPrimer terrain = cache.get(key);
            if (terrain == null) {
                terrain = access.map(bopTerrainAccess -> terrain(bopTerrainAccess, generator, world, blockX >> 4, blockZ >> 4)).orElseGet(() -> terrain((ChunkGeneratorOverworld) generator, blockX >> 4, blockZ >> 4, false));
                cache.put(key, terrain);
            }
            int minimum = FFDHeightHooks.minY(world);
            IBlockState[] states = new IBlockState[FFDHeightHooks.maxYExclusive(world) - minimum];
            for (int offset = 0; offset < states.length; offset++) {
                int height = minimum + offset;
                states[offset] = height < 0 || height >= 256 ? Blocks.AIR.getDefaultState()
                        : terrain.getBlockState(blockX & 15, height, blockZ & 15);
            }
            return states;
        };
    }

    static IntBinaryOperator projectedHeights(WorldServer world) {
        return heights(world, true, false);
    }

    static boolean supportsBiomesOPlenty(IChunkGenerator generator) {
        return generator != null && BOP_TERRAIN_ACCESS.get(generator.getClass()).isPresent();
    }

    static boolean supportsVillageTerrain(IChunkGenerator generator) {
        return generator != null && (generator.getClass() == ChunkGeneratorOverworld.class
                || generator.getClass() == ChunkGeneratorFlat.class || generator instanceof FFDWorldgenTerrain
                || supportsBiomesOPlenty(generator));
    }

    public static IBlockState[] flatColumn(WorldServer world, ChunkGeneratorFlat generator) {
        IBlockState[] layers = generator.cachedBlockIDs;
        int minimum = FFDHeightHooks.minY(world);
        IBlockState[] column = new IBlockState[FFDHeightHooks.maxYExclusive(world) - minimum];
        for (int offset = 0; offset < column.length; offset++) {
            int height = minimum + offset;
            column[offset] = height >= 0 && height < layers.length && layers[height] != null
                    ? layers[height] : Blocks.AIR.getDefaultState();
        }
        return column;
    }

    public static IntBinaryOperator heights(WorldServer world, boolean includeStructures, boolean solid) {
        IChunkGenerator generator = generator(world);
        if (generator == null) return null;
        if (generator instanceof ChunkGeneratorFlat) {
            IBlockState[] column = flatColumn(world, (ChunkGeneratorFlat) generator);
            for (int offset = column.length - 1; offset >= 0; offset--) {
                Material material = column[offset].getMaterial();
                if (solid ? !material.blocksMovement() : material == Material.AIR) continue;
                int height = FFDHeightHooks.minY(world) + offset + 1;
                return (blockX, blockZ) -> height;
            }
            return (blockX, blockZ) -> FFDHeightHooks.minY(world);
        }
        if (generator instanceof FFDWorldgenTerrain && generator instanceof ChunkGeneratorOverworld) {
            FFDWorldgenTerrain extended = (FFDWorldgenTerrain) generator;
            if (!includeStructures) return solid ? extended::structureFloorHeight : extended::structureSurfaceHeight;
            Long2ObjectOpenHashMap<FFDStructureBeard> beards = new Long2ObjectOpenHashMap<>();
            Long2IntOpenHashMap surfaces = new Long2IntOpenHashMap();
            surfaces.defaultReturnValue(Integer.MIN_VALUE);
            return (blockX, blockZ) -> {
                long key = (long) blockX << 32 ^ blockZ & 0xffffffffL;
                int height = surfaces.get(key);
                if (height != Integer.MIN_VALUE || surfaces.containsKey(key)) return height;
                long chunkKey = ChunkPos.asLong(blockX >> 4, blockZ >> 4);
                FFDStructureBeard beard = beards.get(chunkKey);
                if (beard == null) {
                    beard = FFDModernStructures.prepareTerrain(world, (ChunkGeneratorOverworld) generator,
                        blockX >> 4, blockZ >> 4);
                    beards.put(chunkKey, beard);
                }
                height = extended.structureSurfaceHeight(blockX, blockZ, beard);
                surfaces.put(key, height);
                return height;
            };
        }
        Optional<BopTerrainAccess> bopAccess = BOP_TERRAIN_ACCESS.get(generator.getClass());
        if (bopAccess.isPresent()) {
            BopTerrainAccess access = bopAccess.get();
            Long2ObjectOpenHashMap<int[]> cache = new Long2ObjectOpenHashMap<>();
            return (blockX, blockZ) -> {
                int chunkX = blockX >> 4;
                int chunkZ = blockZ >> 4;
                long key = ChunkPos.asLong(chunkX, chunkZ);
                int[] heights = cache.get(key);
                if (heights == null) {
                    heights = surfaceHeights(terrain(access, generator, world, chunkX, chunkZ), solid);
                    cache.put(key, heights);
                }
                return heights[(blockZ & 15) * 16 + (blockX & 15)];
            };
        }
        if (generator.getClass() != ChunkGeneratorOverworld.class) return null;
        ChunkGeneratorOverworld overworld = (ChunkGeneratorOverworld) generator;
        Long2ObjectOpenHashMap<int[]> cache = new Long2ObjectOpenHashMap<>();
        return (blockX, blockZ) -> {
            long key = ChunkPos.asLong(blockX >> 4, blockZ >> 4);
            int[] heights = cache.get(key);
            if (heights == null) {
                heights = surfaceHeights(terrain(overworld, blockX >> 4, blockZ >> 4, includeStructures), solid);
                cache.put(key, heights);
            }
            return heights[(blockZ & 15) * 16 + (blockX & 15)];
        };
    }

    static IChunkGenerator generator(WorldServer world) {
        if (world == null || world.getChunkProvider() == null) return null;
        IChunkGenerator generator = world.getChunkProvider().chunkGenerator;
        if (generator == null) return null;
        MethodHandle getter = GENERATOR_DELEGATES.get(generator.getClass()).orElse(null);
        if (getter == null) return generator;
        Set<IChunkGenerator> visited = new ReferenceOpenHashSet<>();
        for (int depth = 0; depth < 16 && getter != null && visited.add(generator); depth++) {
            try {
                IChunkGenerator delegate = (IChunkGenerator) getter.invokeExact(generator);
                if (delegate == null || visited.contains(delegate)) break;
                generator = delegate;
            } catch (SecurityException exception) {
                break;
            } catch (RuntimeException | Error failure) {
                throw failure;
            } catch (Throwable failure) {
                break;
            }
            getter = GENERATOR_DELEGATES.get(generator.getClass()).orElse(null);
        }
        return generator;
    }

    public static ChunkPrimer terrain(ChunkGeneratorOverworld generator, int chunkX, int chunkZ, boolean includeStructures) {
        ChunkPrimer terrain = new ChunkPrimer();
        Biome[] previous = generator.biomesForGeneration;
        generator.biomesForGeneration = null;
        boolean sampling = SAMPLING.get();
        SAMPLING.set(!includeStructures);
        try {
            generator.setBlocksInChunk(chunkX, chunkZ, terrain);
        } finally {
            if (sampling) SAMPLING.set(true);
            else SAMPLING.remove();
            generator.biomesForGeneration = previous;
        }
        return terrain;
    }

    public static ChunkPrimer terrain(BopTerrainAccess access, IChunkGenerator generator, WorldServer world,
                                int chunkX, int chunkZ) {
        ChunkPrimer terrain = new ChunkPrimer();
        Random previousRandom;
        try {
            previousRandom = (Random) access.getRandom.invokeExact(generator);
            access.setRandom.invokeExact(generator, new Random((long) chunkX * 341873128712L
                    + (long) chunkZ * 132897987541L));
        } catch (Throwable exception) {
            throw new IllegalStateException("Unable to sample Biomes O' Plenty terrain", exception);
        }
        try {
            access.generate(generator, chunkX, chunkZ, terrain);
            Biome[] biomes = world.getBiomeProvider().getBiomes(null, chunkX * 16, chunkZ * 16, 16, 16);
            access.replace(generator, chunkX, chunkZ, terrain, biomes);
        } finally {
            try {
                access.setRandom.invokeExact(generator, previousRandom);
            } catch (Throwable exception) {
                throw new IllegalStateException("Unable to restore Biomes O' Plenty generator state", exception);
            }
        }
        return terrain;
    }

    public static int[] surfaceHeights(ChunkPrimer terrain, boolean solid) {
        int[] result = new int[256];
        for (int localZ = 0; localZ < 16; localZ++) {
            for (int localX = 0; localX < 16; localX++) {
                for (int height = 255; height >= 0; height--) {
                    Material material = terrain.getBlockState(localX, height, localZ).getMaterial();
                    if (solid ? !material.blocksMovement() : material == Material.AIR) continue;
                    result[localZ * 16 + localX] = height + 1;
                    break;
                }
            }
        }
        return result;
    }

    private static final class BopTerrainAccess {
        private final MethodHandle generateTerrain;
        private final MethodHandle replaceBiomeBlocks;
        private final MethodHandle getRandom;
        private final MethodHandle setRandom;

        private BopTerrainAccess(MethodHandle generateTerrain, MethodHandle replaceBiomeBlocks, MethodHandle getRandom,
                                 MethodHandle setRandom) {
            this.generateTerrain = generateTerrain;
            this.replaceBiomeBlocks = replaceBiomeBlocks;
            this.getRandom = getRandom;
            this.setRandom = setRandom;
        }

        private void generate(IChunkGenerator generator, int x, int z, ChunkPrimer primer) {
            try {
                generateTerrain.invokeExact(generator, x, z, primer);
            } catch (Throwable exception) {
                throw new IllegalStateException("Unable to sample Biomes O' Plenty terrain", exception);
            }
        }

        private void replace(IChunkGenerator generator, int x, int z, ChunkPrimer primer, Biome[] biomes) {
            try {
                replaceBiomeBlocks.invokeExact(generator, x, z, primer, biomes);
            } catch (Throwable exception) {
                throw new IllegalStateException("Unable to sample Biomes O' Plenty terrain", exception);
            }
        }
    }
}
