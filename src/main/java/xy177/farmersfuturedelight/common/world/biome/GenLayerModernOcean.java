package xy177.farmersfuturedelight.common.world.biome;

import java.util.Random;

import net.minecraft.init.Biomes;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.gen.NoiseGeneratorImproved;
import net.minecraft.world.gen.layer.GenLayer;
import net.minecraft.world.gen.layer.IntCache;
import net.minecraftforge.common.BiomeDictionary;
import xy177.farmersfuturedelight.common.registry.FFDBiomes;

public final class GenLayerModernOcean extends GenLayer {
    private static final int WARM = 0;
    private static final int LUKEWARM = 1;
    private static final int NORMAL = 2;
    private static final int COLD = 3;
    private static final int FROZEN = 4;

    private static final int TEMPERATURE_GRID_SHIFT = 5;
    private static final int TEMPERATURE_GRID_SIZE = 1 << TEMPERATURE_GRID_SHIFT;
    private static final int TEMPERATURE_GRID_MASK = TEMPERATURE_GRID_SIZE - 1;
    private static final double TEMPERATURE_FREQUENCY = 1.0D / 2048.0D;
    private static final int[] NO_COAST = new int[0];

    private final NoiseGeneratorImproved temperatureNoise;
    private final int coordinateScale;

    public GenLayerModernOcean(long layerSeed, long worldSeed, GenLayer parent, int coordinateScale) {
        super(layerSeed);
        if (coordinateScale != 1 && coordinateScale != 4) {
            throw new IllegalArgumentException("Unsupported ocean coordinate scale: " + coordinateScale);
        }
        this.parent = parent;
        this.coordinateScale = coordinateScale;
        this.temperatureNoise = new NoiseGeneratorImproved(new Random(worldSeed ^ 0x6A09E667F3BCC909L));
    }

    public boolean wraps(GenLayer layer) {
        return parent == layer;
    }

    @Override
    public int[] getInts(int areaX, int areaZ, int areaWidth, int areaHeight) {
        int coastRadius = Math.max(1, 32 / coordinateScale);
        int radiusSquared = coastRadius * coastRadius;
        int parentX = areaX - coastRadius;
        int parentZ = areaZ - coastRadius;
        int parentWidth = areaWidth + coastRadius * 2;
        int parentHeight = areaHeight + coastRadius * 2;
        int[] parentBiomes = parent.getInts(parentX, parentZ, parentWidth, parentHeight);
        int startX = areaX * coordinateScale;
        int startZ = areaZ * coordinateScale;
        int gridX = startX >> TEMPERATURE_GRID_SHIFT;
        int gridZ = startZ >> TEMPERATURE_GRID_SHIFT;
        int gridWidth = ((startX + (areaWidth - 1) * coordinateScale) >> TEMPERATURE_GRID_SHIFT) - gridX + 2;
        int gridHeight = ((startZ + (areaHeight - 1) * coordinateScale) >> TEMPERATURE_GRID_SHIFT) - gridZ + 2;
        double[] temperatures = null;
        int[] coastDistances = null;
        int[] result = IntCache.getIntCache(areaWidth * areaHeight);
        int oceanId = Biome.getIdForBiome(Biomes.OCEAN);
        int deepOceanId = Biome.getIdForBiome(Biomes.DEEP_OCEAN);
        int frozenOceanId = Biome.getIdForBiome(Biomes.FROZEN_OCEAN);

        for (int z = 0; z < areaHeight; z++) {
            int blockZ = startZ + z * coordinateScale;
            int sampleZ = (blockZ >> TEMPERATURE_GRID_SHIFT) - gridZ;
            double fractionZ = (blockZ & TEMPERATURE_GRID_MASK) / (double) TEMPERATURE_GRID_SIZE;
            for (int x = 0; x < areaWidth; x++) {
                int parentIndex = x + coastRadius + (z + coastRadius) * parentWidth;
                int original = parentBiomes[parentIndex];
                if (original != oceanId && original != deepOceanId && original != frozenOceanId) {
                    result[x + z * areaWidth] = original;
                    continue;
                }
                if (temperatures == null) {
                    temperatures = new double[gridWidth * gridHeight];
                    double gridFrequency = TEMPERATURE_GRID_SIZE * TEMPERATURE_FREQUENCY;
                    temperatureNoise.populateNoiseArray(temperatures, gridX * gridFrequency, 0.0D,
                            gridZ * gridFrequency, gridWidth, 1, gridHeight, gridFrequency, 1.0D,
                            gridFrequency, 1.0D);
                }
                int blockX = startX + x * coordinateScale;
                int sampleX = (blockX >> TEMPERATURE_GRID_SHIFT) - gridX;
                double fractionX = (blockX & TEMPERATURE_GRID_MASK) / (double) TEMPERATURE_GRID_SIZE;
                int west = sampleX * gridHeight + sampleZ;
                int east = west + gridHeight;
                double north = lerp(temperatures[west], temperatures[east], fractionX);
                double south = lerp(temperatures[west + 1], temperatures[east + 1], fractionX);
                double value = lerp(north, south, fractionZ);
                if (Math.abs(value) > 0.4D) {
                    if (coastDistances == null) {
                        coastDistances = horizontalCoastDistances(parentBiomes, parentWidth, parentHeight,
                                coastRadius, oceanId, deepOceanId, frozenOceanId);
                    }
                    if (coastDistances != NO_COAST) {
                        int distanceSquared = closestCoastSquared(coastDistances, parentWidth,
                                x + coastRadius, z + coastRadius, coastRadius, radiusSquared);
                        double magnitude = lerp(0.3D, Math.abs(value), distanceSquared / (double) radiusSquared);
                        value = Math.copySign(magnitude, value);
                    }
                }
                result[x + z * areaWidth] = biomeId(classify(value), original == deepOceanId);
            }
        }
        return result;
    }

    public static double lerp(double first, double second, double fraction) {
        return first + (second - first) * fraction;
    }

    public static int classify(double value) {
        if (value > 0.4D) {
            return WARM;
        }
        if (value > 0.2D) {
            return LUKEWARM;
        }
        if (value < -0.4D) {
            return FROZEN;
        }
        return value < -0.2D ? COLD : NORMAL;
    }

    public static int biomeId(int temperature, boolean deep) {
        if (temperature == WARM) {
            return Biome.getIdForBiome(FFDBiomes.WARM_OCEAN);
        }
        if (temperature == LUKEWARM) {
            return Biome.getIdForBiome(deep
                    ? FFDBiomes.DEEP_LUKEWARM_OCEAN : FFDBiomes.LUKEWARM_OCEAN);
        }
        if (temperature == COLD) {
            return Biome.getIdForBiome(deep
                    ? FFDBiomes.DEEP_COLD_OCEAN : FFDBiomes.COLD_OCEAN);
        }
        if (temperature == FROZEN) {
            return Biome.getIdForBiome(deep
                    ? FFDBiomes.DEEP_FROZEN_OCEAN : FFDBiomes.FROZEN_OCEAN);
        }
        return Biome.getIdForBiome(deep ? Biomes.DEEP_OCEAN : Biomes.OCEAN);
    }

    public static int[] horizontalCoastDistances(int[] biomes, int width, int height, int radius,
                                                  int oceanId, int deepOceanId, int frozenOceanId) {
        int[] distances = IntCache.getIntCache(width * height);
        boolean hasCoast = false;
        for (int z = 0; z < height; z++) {
            int row = z * width;
            int distance = radius;
            boolean hasLand = false;
            for (int x = 0; x < width; x++) {
                int id = biomes[row + x];
                if (id != oceanId && id != deepOceanId && id != frozenOceanId && !isAnyOcean(id)) {
                    distance = 0;
                    hasLand = true;
                } else if (distance < radius) {
                    distance++;
                }
                distances[row + x] = distance;
            }
            if (hasLand) {
                hasCoast = true;
                distance = radius;
                for (int x = width - 1; x >= 0; x--) {
                    int previous = distances[row + x];
                    distance = Math.min(previous, distance + 1);
                    distances[row + x] = distance;
                }
            }
        }
        return hasCoast ? distances : NO_COAST;
    }

    public static int closestCoastSquared(int[] distances, int width, int x, int z,
                                           int radius, int radiusSquared) {
        int center = x + z * width;
        int horizontal = distances[center];
        int best = horizontal * horizontal;
        for (int offset = 1; offset < radius; offset++) {
            int verticalSquared = offset * offset;
            if (verticalSquared >= best) {
                break;
            }
            horizontal = Math.min(distances[center - offset * width], distances[center + offset * width]);
            best = Math.min(best, horizontal * horizontal + verticalSquared);
        }
        return Math.min(best, radiusSquared);
    }

    public static boolean isAnyOcean(int id) {
        Biome biome = Biome.getBiome(id);
        return biome != null && BiomeDictionary.hasType(biome, BiomeDictionary.Type.OCEAN);
    }
}
