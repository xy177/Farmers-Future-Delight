package xy177.farmersfuturedelight.common.world.modern;

import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.BiomeProvider;
import net.minecraft.world.gen.structure.MapGenStronghold;
import net.minecraft.world.gen.structure.StructureStart;
import xy177.farmersfuturedelight.common.world.biome.FFDModernBiomeProvider;

import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.CancellationException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;

public final class ModernStructurePreparation {
    private static final Map<World, Map<MapGenStronghold, Preparation>> PREPARATIONS =
        new Reference2ObjectOpenHashMap<>();

    private ModernStructurePreparation() {
    }

    public static boolean skipStronghold(MapGenStronghold generator, World world, boolean initialized,
                                         double spacing, int count, int spread, int chunkX, int chunkZ) {
        if (initialized || world == null || generator.getClass() != MapGenStronghold.class
                || !ModernGenerationLifecycle.isActive(world) || spacing > 1024.0D) return false;
        double minimumRadius = spacing * 2.75D - 12.0D;
        boolean skip = minimumRadius > 0.0D
                && (double) chunkX * chunkX + (double) chunkZ * chunkZ < minimumRadius * minimumRadius;
        if (skip && count <= 4096 && world.getBiomeProvider() instanceof FFDModernBiomeProvider) {
            Map<MapGenStronghold, Preparation> preparations;
            synchronized (PREPARATIONS) {
                preparations = PREPARATIONS.get(world);
                if (preparations == null) {
                    PREPARATIONS.put(world, preparations = new Reference2ObjectOpenHashMap<>());
                }
                if (preparations.containsKey(generator)) return true;
            }
            Preparation preparation = new Preparation(world, generator, spacing, count, spread);
            synchronized (PREPARATIONS) {
                if (PREPARATIONS.get(world) == preparations && !preparations.containsKey(generator)) {
                    preparation.start();
                    preparations.put(generator, preparation);
                }
            }
        }
        return skip;
    }

    public static boolean applyPositions(MapGenStronghold generator, World world, ChunkPos[] coordinates,
                                         Long2ObjectMap<StructureStart> existing, double spacing, int spread) {
        Preparation preparation;
        synchronized (PREPARATIONS) {
            Map<MapGenStronghold, Preparation> preparations = PREPARATIONS.get(world);
            preparation = preparations == null ? null : preparations.get(generator);
            if (preparation == null || preparation.claimed) return false;
            preparation.claimed = true;
        }
        try {
            if (preparation.positions.isCancelled() || spacing != preparation.spacing || spread != preparation.spread
                    || preparation.source != world.getBiomeProvider() || preparation.seed != world.getSeed()
                    || coordinates.length != preparation.count || !generator.allowedBiomes.equals(preparation.allowed)) {
                preparation.positions.cancel(true);
                return false;
            }
            return applyPrepared(preparation.positions, coordinates, existing);
        } finally {
            synchronized (PREPARATIONS) {
                Map<MapGenStronghold, Preparation> preparations = PREPARATIONS.get(world);
                if (preparations != null && preparations.get(generator) == preparation) {
                    preparations.remove(generator);
                    if (preparations.isEmpty()) PREPARATIONS.remove(world);
                }
            }
        }
    }

    static boolean applyPrepared(FutureTask<ChunkPos[]> positions, ChunkPos[] coordinates,
                                 Long2ObjectMap<StructureStart> existing) {
        try {
            ChunkPos[] prepared = null;
            if (existing.size() < coordinates.length) {
                prepared = positions.get();
            } else {
                positions.cancel(true);
            }
            int index = 0;
            for (StructureStart start : existing.values()) {
                if (index == coordinates.length) break;
                coordinates[index++] = new ChunkPos(start.getChunkPosX(), start.getChunkPosZ());
            }
            if (index < coordinates.length) {
                System.arraycopy(prepared, index, coordinates, index, coordinates.length - index);
            }
            return true;
        } catch (CancellationException failure) {
            return false;
        } catch (InterruptedException failure) {
            positions.cancel(true);
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted stronghold preparation", failure);
        } catch (ExecutionException failure) {
            if (failure.getCause() instanceof Error) throw (Error) failure.getCause();
            return false;
        }
    }

    public static void close(World world) {
        Map<MapGenStronghold, Preparation> preparations;
        synchronized (PREPARATIONS) {
            preparations = PREPARATIONS.remove(world);
        }
        if (preparations != null) {
            for (Preparation preparation : preparations.values()) preparation.positions.cancel(true);
        }
    }

    private static final class Preparation {
        private final BiomeProvider source;
        private final long seed;
        private final double spacing;
        private final int count;
        private final int spread;
        private final List<Biome> allowed;
        private final FutureTask<ChunkPos[]> positions;
        private boolean claimed;

        private Preparation(World world, MapGenStronghold generator, double spacing, int count, int spread) {
            this.spacing = spacing;
            this.count = count;
            this.spread = spread;
            allowed = new ObjectArrayList<>(generator.allowedBiomes);
            FFDModernBiomeProvider provider = FFDModernBiomeProvider.snapshot(world);
            source = world.getBiomeProvider();
            seed = world.getSeed();
            positions = new FutureTask<>(() -> calculate(provider, seed));
        }

        private void start() {
            Thread worker = new Thread(positions, "FFD-Stronghold-Preparation");
            worker.setDaemon(true);
            worker.start();
        }

        public ChunkPos[] calculate(FFDModernBiomeProvider provider, long seed) {
            ChunkPos[] coordinates = new ChunkPos[count];
            Random random = new Random(seed);
            double angle = random.nextDouble() * Math.PI * 2.0D;
            int ring = 0;
            int inRing = 0;
            int ringSpread = spread;
            for (int index = 0; index < count; index++) {
                if (Thread.currentThread().isInterrupted()) throw new CancellationException();
                double radius = 4.0D * spacing + spacing * (double) ring * 6.0D
                        + (random.nextDouble() - 0.5D) * spacing * 2.5D;
                int chunkX = (int) Math.round(Math.cos(angle) * radius);
                int chunkZ = (int) Math.round(Math.sin(angle) * radius);
                BlockPos position = provider.findBiomePosition((chunkX << 4) + 8, (chunkZ << 4) + 8, 112, allowed, random);
                if (position != null) {
                    chunkX = position.getX() >> 4;
                    chunkZ = position.getZ() >> 4;
                }
                coordinates[index] = new ChunkPos(chunkX, chunkZ);
                angle += (Math.PI * 2D) / (double) ringSpread;
                if (++inRing == ringSpread) {
                    ring++;
                    inRing = 0;
                    ringSpread += 2 * ringSpread / (ring + 1);
                    ringSpread = Math.min(ringSpread, count - index);
                    angle += random.nextDouble() * Math.PI * 2.0D;
                }
            }
            return coordinates;
        }
    }
}
