package xy177.farmersfuturedelight.common.world.modern;

import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import net.minecraft.block.material.MapColor;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.biome.BiomeProvider;
import net.minecraft.world.gen.layer.IntCache;
import net.minecraft.world.storage.MapData;
import xy177.farmersfuturedelight.common.world.biome.FFDModernBiomeResolver;
import xy177.farmersfuturedelight.common.world.biome.FFDModernBiomeResolver.Sample;

import javax.annotation.Nullable;
import java.util.concurrent.CancellationException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;

public final class ModernMapPreview {
    private static final int SIDE = 128;
    private static final int STEP = 4;
    private static final int ROWS = 16;
    private static final int LIMIT = 4;
    private static final boolean PARALLEL = Boolean.parseBoolean(System.getProperty("ffd.worldgen.parallelMaps", "true"));
    private final Long2ObjectLinkedOpenHashMap<byte[]> recent = new Long2ObjectLinkedOpenHashMap<>(LIMIT);
    private int generation;
    private Band active;

    public synchronized void clear() {
        recent.clear();
        generation++;
    }

    @Nullable
    public Sample preparedSample(int x, int z) {
        Band band = active;
        return band == null ? null : band.get(x, z);
    }

    public void draw(MapData map, BiomeProvider provider, FFDModernBiomeResolver resolver,
                     @Nullable ModernGenerationScheduler scheduler) {
        int x = (map.xCenter / STEP - 64) * STEP;
        int z = (map.zCenter / STEP - 64) * STEP;
        long key = ChunkPos.asLong(x, z);
        IntCache.resetIntCache();
        int version;
        byte[] colors;
        synchronized (this) {
            version = generation;
            colors = recent.getAndMoveToLast(key);
        }
        if (colors == null) {
            colors = render(sample(x, z, provider, resolver, PARALLEL ? scheduler : null));
            synchronized (this) {
                if (version == generation) {
                    recent.putAndMoveToLast(key, colors);
                    if (recent.size() > LIMIT) recent.removeFirst();
                }
            }
        }
        for (int dx = 1; dx < SIDE - 1; dx++) {
            for (int dz = 1; dz < SIDE - 1; dz++) {
                int index = dz * SIDE + dx;
                byte color = colors[index];
                if (color == 0) continue;
                map.colors[index] = color;
                map.updateMapData(dx, dz);
            }
        }
    }

    private byte[] sample(int x, int z, BiomeProvider provider, FFDModernBiomeResolver resolver,
                          ModernGenerationScheduler scheduler) {
        byte[] signs = new byte[SIDE * SIDE];
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        Band previous = active;
        Climate[] jobs = scheduler == null ? null : new Climate[SIDE / ROWS];
        try {
            if (jobs != null) {
                for (int i = 1; i < jobs.length; i++) {
                    Climate job = new Climate(resolver, x, z + i * STEP * ROWS);
                    if (!scheduler.scheduleMapPreview(job)) break;
                    jobs[i] = job;
                }
            }
            for (int row = 0; row < SIDE; row += ROWS) {
                Climate job = jobs == null ? null : jobs[row / ROWS];
                active = job == null ? null : job.result(scheduler, x, z + row * STEP);
                for (int dz = row; dz < row + ROWS; dz++) {
                    for (int dx = 0; dx < SIDE; dx++) {
                        float height = provider.getBiome(pos.setPos(x + dx * STEP, 0, z + dz * STEP)).getBaseHeight();
                        signs[dz * SIDE + dx] = (byte) (height < 0 ? -1 : height >= 0 ? 0 : 1);
                    }
                }
            }
            return signs;
        } finally {
            active = previous;
            if (jobs != null) {
                for (Climate job : jobs) {
                    if (job != null && !job.isDone()) {
                        scheduler.removeMapPreview(job);
                        job.cancel(true);
                    }
                }
            }
        }
    }

    public static byte[] render(byte[] signs) {
        if (signs.length != SIDE * SIDE) throw new IllegalArgumentException("Expected 128 by 128 samples");
        byte[] colors = new byte[SIDE * SIDE];
        for (int z = 1; z < SIDE - 1; z++) {
            int wave = (int) (MathHelper.sin((float) z) * 7.0F);
            for (int x = 1; x < SIDE - 1; x++) {
                int index = z * SIDE + x;
                int water = 0;
                for (int row = index - SIDE; row <= index + SIDE; row += SIDE) {
                    if (signs[row - 1] != 0) water++;
                    if (row != index && signs[row] != 0) water++;
                    if (signs[row + 1] != 0) water++;
                }
                if (signs[index] < 0) {
                    int shade;
                    if (water == 8) {
                        if ((z & 1) != 0) continue;
                        shade = (x + wave) / 8 % 5;
                        if (shade == 3) shade = 1;
                        else if (shade == 4) shade = 0;
                    } else {
                        shade = water > 5 ? 1 : water > 1 ? 0 : 3;
                    }
                    colors[index] = (byte) (MapColor.ADOBE.colorIndex * 4 + shade);
                } else if (water != 0) {
                    colors[index] = (byte) (MapColor.BROWN.colorIndex * 4 + (water > 3 ? 1 : 3));
                }
            }
        }
        return colors;
    }

    private static final class Climate extends FutureTask<Sample[]> {
        Climate(FFDModernBiomeResolver resolver, int x, int z) {
            super(() -> {
                FFDModernBiomeResolver.FuzzySampler sampler = resolver.fuzzySampler();
                Sample[] samples = new Sample[SIDE * ROWS];
                for (int dz = 0; dz < ROWS; dz++) {
                    if (Thread.currentThread().isInterrupted()) throw new CancellationException();
                    for (int dx = 0; dx < SIDE; dx++) {
                        samples[dz * SIDE + dx] = sampler.sampleFuzzy(x + dx * STEP, z + dz * STEP);
                    }
                }
                return samples;
            });
        }

        Band result(ModernGenerationScheduler scheduler, int x, int z) {
            if (!isDone() && scheduler.removeMapPreview(this)) {
                cancel(false);
                return null;
            }
            try {
                return new Band(x, z, get());
            } catch (InterruptedException stopped) {
                Thread.currentThread().interrupt();
                return null;
            } catch (ExecutionException failed) {
                if (failed.getCause() instanceof Error) throw (Error) failed.getCause();
                return null;
            } catch (CancellationException cancelled) {
                return null;
            }
        }
    }

    private static final class Band {
        final Thread owner = Thread.currentThread();
        final int x, z;
        final Sample[] samples;

        Band(int x, int z, Sample[] samples) {
            this.x = x;
            this.z = z;
            this.samples = samples;
        }

        Sample get(int blockX, int blockZ) {
            int dx = blockX - x;
            int dz = blockZ - z;
            if (Thread.currentThread() != owner || ((dx | dz) & (STEP - 1)) != 0
                    || dx < 0 || dx >= SIDE * STEP || dz < 0 || dz >= ROWS * STEP) return null;
            return samples[dz / STEP * SIDE + dx / STEP];
        }
    }
}
