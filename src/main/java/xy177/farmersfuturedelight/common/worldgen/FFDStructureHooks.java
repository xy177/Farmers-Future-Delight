package xy177.farmersfuturedelight.common.worldgen;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectLinkedOpenHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import net.minecraft.command.CommandBase;
import net.minecraft.command.ICommand;
import net.minecraft.command.ICommandSender;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.World;
import net.minecraft.world.gen.ChunkGeneratorFlat;
import net.minecraft.world.gen.ChunkGeneratorOverworld;
import net.minecraft.world.gen.ChunkGeneratorSettings;
import net.minecraft.world.gen.FlatGeneratorInfo;
import net.minecraft.world.gen.IChunkGenerator;
import net.minecraft.world.chunk.ChunkPrimer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.gen.structure.MapGenMineshaft;
import net.minecraft.world.gen.structure.MapGenScatteredFeature;
import net.minecraft.world.gen.structure.MapGenStructure;
import net.minecraft.world.gen.structure.MapGenVillage;
import net.minecraftforge.fml.common.Loader;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import xy177.farmersfuturedelight.common.FFDConfig;
import xy177.farmersfuturedelight.common.world.ChunkGeneratorExtended;
import xy177.farmersfuturedelight.common.world.ChunkGeneratorModern;
import xy177.farmersfuturedelight.common.world.FFDWorldgenTerrain;
import xy177.farmersfuturedelight.core.FFDHeightHooks;

public final class FFDStructureHooks {
    private static final Logger LOGGER = LogManager.getLogger("FFD Structure Hooks");
    private static final ClassValue<Map<Class<?>, Optional<GeneratorField>>> EXTERNAL_GENERATORS =
            new ClassValue<Map<Class<?>, Optional<GeneratorField>>>() {
                @Override
                protected Map<Class<?>, Optional<GeneratorField>> computeValue(Class<?> type) {
                    return new ConcurrentHashMap<>();
                }
            };

    private FFDStructureHooks() {
    }

    static FFDModernVillageGenerator villages(ChunkGeneratorOverworld generator) {
        ChunkGeneratorSettings settings = generator.settings;
        if (settings == null || !settings.useVillages) return null;
        MapGenVillage villages = generator.villageGenerator;
        return villages instanceof FFDModernVillageGenerator ? (FFDModernVillageGenerator) villages : null;
    }

    static FFDModernVillageGenerator villages(IChunkGenerator generator) {
        if (generator instanceof ChunkGeneratorFlat) {
            MapGenStructure village = ((ChunkGeneratorFlat) generator).structureGenerators.get("Village");
            return village instanceof FFDModernVillageGenerator ? (FFDModernVillageGenerator) village : null;
        }
        GeneratorField field = externalGeneratorField(generator, MapGenVillage.class);
        if (field == null) {
            return generator instanceof ChunkGeneratorOverworld ? villages((ChunkGeneratorOverworld) generator) : null;
        }
        try {
            Object value = field.read(generator);
            return value instanceof FFDModernVillageGenerator ? (FFDModernVillageGenerator) value : null;
        } catch (RuntimeException | Error failure) {
            throw failure;
        } catch (Throwable failure) {
            throw new IllegalStateException("Cannot read the installed village generator", failure);
        }
    }

    public static boolean ownsVillages(IChunkGenerator generator) {
        return FFDStructureTerrain.supportsVillageTerrain(generator) && villages(generator) != null;
    }

    public static void applyLegacyTerrain(ChunkGeneratorOverworld generator, int chunkX, int chunkZ, ChunkPrimer primer) {
        if (generator.getClass() != ChunkGeneratorOverworld.class || FFDStructureTerrain.isSampling()) return;
        World world = generator.world;
        if (!FFDModernStructures.supported(world, generator)) return;
        double[] heights = generator.heightMap;
        double[] original = heights.clone();
        FFDStructureBeard beard;
        try {
            beard = FFDModernStructures.prepareTerrain(world, generator, chunkX, chunkZ);
        } finally {
            System.arraycopy(original, 0, heights, 0, heights.length);
        }
        if (beard.isEmpty()) return;
        ChunkGeneratorSettings settings = generator.settings;
        applyLegacyTerrain(chunkX, chunkZ, primer, original, settings.seaLevel, settings.useLavaOceans, beard);
    }

    public static void applyLegacyTerrain(int chunkX, int chunkZ, ChunkPrimer primer, double[] original,
                                          int seaLevel, boolean lavaOceans, FFDStructureBeard beard) {
        if (beard.isEmpty()) return;
        if (original.length < 5 * 5 * 33 || !beard.targets(chunkX, chunkZ)) {
            throw new IllegalArgumentException("Invalid legacy structure density grid or target");
        }
        IBlockState fluid = (lavaOceans ? Blocks.LAVA : Blocks.WATER).getDefaultState();
        for (int gridX = 0; gridX < 4; gridX++) {
            for (int gridZ = 0; gridZ < 4; gridZ++) {
                int corner00 = (gridX * 5 + gridZ) * 33;
                int corner01 = corner00 + 33;
                int corner10 = corner00 + 165;
                int corner11 = corner10 + 33;
                for (int gridY = 0; gridY < 32; gridY++) {
                    double density00 = original[corner00 + gridY];
                    double density01 = original[corner01 + gridY];
                    double density10 = original[corner10 + gridY];
                    double density11 = original[corner11 + gridY];
                    double step00 = (original[corner00 + gridY + 1] - density00) * 0.125D;
                    double step01 = (original[corner01 + gridY + 1] - density01) * 0.125D;
                    double step10 = (original[corner10 + gridY + 1] - density10) * 0.125D;
                    double step11 = (original[corner11 + gridY + 1] - density11) * 0.125D;
                    for (int withinY = 0; withinY < 8; withinY++) {
                        double density0 = density00;
                        double density1 = density01;
                        double step0 = (density10 - density00) * 0.25D;
                        double step1 = (density11 - density01) * 0.25D;
                        int blockY = gridY * 8 + withinY;
                        for (int withinX = 0; withinX < 4; withinX++) {
                            int localX = gridX * 4 + withinX;
                            double stepZ = (density1 - density0) * 0.25D;
                            double density = density0 - stepZ;
                            for (int withinZ = 0; withinZ < 4; withinZ++) {
                                density += stepZ;
                                int localZ = gridZ * 4 + withinZ;
                                float adjustment = beard.sample(chunkX * 16 + localX, blockY, chunkZ * 16 + localZ);
                                if (adjustment == 0.0F) continue;
                                double normalized = MathHelper.clamp(density / 128.0D * 0.64D, -1.0D, 1.0D);
                                double squeezed = normalized / 2.0D - normalized * normalized * normalized / 24.0D;
                                boolean solid = squeezed + adjustment > 0.0D;
                                if (solid == (density > 0.0D)) continue;
                                primer.setBlockState(localX, blockY, localZ, solid ? Blocks.STONE.getDefaultState()
                                        : blockY < seaLevel ? fluid : Blocks.AIR.getDefaultState());
                            }
                            density0 += step0;
                            density1 += step1;
                        }
                        density00 += step00;
                        density01 += step01;
                        density10 += step10;
                        density11 += step11;
                    }
                }
            }
        }
    }

    public static BlockPos locate(BlockPos original, World world, String name, BlockPos origin, boolean unexplored) {
        if (FFDStructureQueries.manages(world, name)) return FFDStructureQueries.locate(world, name, origin, unexplored, 100);
        if (MapGenFFDTrialChambers.matches(name)) return MapGenFFDTrialChambers.locate(world, origin, unexplored, 100);
        if (MapGenFFDAbandonedCamp.matches(name)) return MapGenFFDAbandonedCamp.locate(world, name, origin, unexplored, 100);
        if (MapGenFFDAncientCity.matches(name)) return MapGenFFDAncientCity.locate(world, origin, unexplored);
        if (MapGenFFDTrailRuins.matches(name)) return MapGenFFDTrailRuins.locate(world, origin, unexplored);
        MapGenFFDOceanRuin.Climate oceanRuin = MapGenFFDOceanRuin.Climate.forName(name);
        if (oceanRuin != null) return MapGenFFDOceanRuin.locate(world, origin, unexplored, oceanRuin);
        if (MapGenFFDRuinedPortal.matches(name)) return MapGenFFDRuinedPortal.locate(world, origin, unexplored);
        if (FFDNetherStructures.isBastion(name)) return FFDNetherStructures.locate(world, origin, unexplored);
        return FFDModernStructures.isOutpost(name) ? FFDModernStructures.locateOutpost(world, origin, unexplored) : original;
    }

    public static String[] locateArguments(String[] arguments) {
        return arguments.length == 2 && "structure".equals(arguments[0]) && (MapGenFFDAncientCity.matches(arguments[1])
                || MapGenFFDTrialChambers.matches(arguments[1])
                || MapGenFFDTrailRuins.matches(arguments[1]) || MapGenFFDOceanRuin.Climate.forName(arguments[1]) != null)
                ? new String[] {arguments[1]} : arguments;
    }

    public static BlockPos locateFromCommand(World world, String name, BlockPos origin, boolean unexplored) {
        if (FFDStructureQueries.manages(world, name)) return FFDStructureQueries.locate(world, name, origin, unexplored, 100);
        if (MapGenFFDTrialChambers.matches(name)) return MapGenFFDTrialChambers.locate(world, origin, unexplored, 100);
        if (MapGenFFDAbandonedCamp.matches(name)) return MapGenFFDAbandonedCamp.locate(world, name, origin, unexplored, 100);
        MapGenFFDOceanRuin.Climate oceanRuin = MapGenFFDOceanRuin.Climate.forName(name);
        if (oceanRuin != null) return MapGenFFDOceanRuin.locate(world, origin, unexplored, oceanRuin);
        return MapGenFFDAncientCity.matches(name) ? MapGenFFDAncientCity.locate(world, origin, unexplored)
                : world.findNearestStructure(name, origin, unexplored);
    }

    public static List<String> completeCommand(ICommand command, MinecraftServer server, ICommandSender sender,
                                               String[] arguments, BlockPos target) {
        List<String> original = command.getTabCompletions(server, sender, arguments, target);
        if (!"locate".equals(command.getName()) || arguments.length != 1) return original;
        Set<String> result = new ObjectLinkedOpenHashSet<>(original);
        result.addAll(CommandBase.getListOfStringsMatchingLastWord(arguments,
                "Pillager_Outpost", "Bastion_Remnant", "Ruined_Portal", "Ancient_City",
                "Trail_Ruins"));
        if (FFDConfig.isContentEnabled("ocean_ruin")) {
            result.addAll(CommandBase.getListOfStringsMatchingLastWord(arguments,
                    "Ocean_Ruin", "Ocean_Ruin_Cold", "Ocean_Ruin_Warm"));
        }
        result.addAll(CommandBase.getListOfStringsMatchingLastWord(arguments, "trial_chambers"));
        if (FFDConfig.isContentEnabled("abandoned_camp")) {
            result.addAll(CommandBase.getListOfStringsMatchingLastWord(arguments, MapGenFFDAbandonedCamp.locateNames()));
        }
        return new ObjectArrayList<>(result);
    }

    public static boolean isInside(boolean original, World world, String name, BlockPos position) {
        if (FFDStructureQueries.manages(world, name)) return FFDStructureQueries.inside(world, name, position);
        if (MapGenFFDTrialChambers.matches(name)) return MapGenFFDTrialChambers.inside(world, position);
        if (MapGenFFDAbandonedCamp.matches(name)) return MapGenFFDAbandonedCamp.inside(world, name, position);
        if (MapGenFFDAncientCity.matches(name)) return MapGenFFDAncientCity.inside(world, position);
        if (MapGenFFDTrailRuins.matches(name)) return MapGenFFDTrailRuins.inside(world, position);
        if (MapGenFFDRuinedPortal.matches(name)) return MapGenFFDRuinedPortal.inside(world, position);
        if (FFDNetherStructures.isBastion(name)) return FFDNetherStructures.inside(world, position);
        return FFDModernStructures.isOutpost(name) ? FFDModernStructures.insideOutpost(world, position) : original;
    }

    public static void installModernGenerators(ChunkGeneratorOverworld generator, World world,
                                               ChunkGeneratorExtended extendedGenerator) {
        installModernGenerators(generator, world, (FFDWorldgenTerrain) extendedGenerator);
    }

    public static void installModernGenerators(ChunkGeneratorOverworld generator, World world,
                                               FFDWorldgenTerrain extendedGenerator) {
        if (generator == null || !FFDHeightHooks.isExtended(world)) {
            return;
        }
        boolean villageInstalled = installModernVillage(generator);
        boolean mineshaftInstalled = replaceGenerator(generator, MapGenMineshaft.class,
                new FFDModernMineshaftGenerator(extendedGenerator));
        boolean scatteredFeatureInstalled = replaceScatteredFeatureGenerator(generator);
        if (villageInstalled) {
            LOGGER.info("Installed 26.3 village placement with spacing {}", FFDConfig.modernVillageSpacing);
        }
        if (mineshaftInstalled || scatteredFeatureInstalled) {
            LOGGER.info("Installed 26.3 structure placement for mineshaft heights and mountain biome structures");
        }
    }

    public static int estimateModernSurfaceHeight(World world, int x, int z) {
        return world == null ? 63 : world.getSeaLevel();
    }

    static boolean installModernVillage(IChunkGenerator generator) {
        if (!FFDConfig.modernVillageGeneration) return false;
        if (Loader.isModLoaded("villagenames")) {
            LOGGER.info("Keeping Village Names village layout");
            return false;
        }
        if (generator instanceof ChunkGeneratorFlat) {
            ChunkGeneratorFlat flat = (ChunkGeneratorFlat) generator;
            Map<String, MapGenStructure> structures = flat.structureGenerators;
            MapGenStructure village = structures.get("Village");
            if (village == null || village instanceof FFDModernVillageGenerator) return false;
            if (village.getClass() != MapGenVillage.class) {
                LOGGER.info("Keeping external village implementation {}", village.getClass().getName());
                return false;
            }
            FlatGeneratorInfo settings = flat.flatWorldGenInfo;
            structures.put("Village", new FFDModernVillageGenerator(settings.getWorldFeatures().get("village")));
            return true;
        }
        return replaceGenerator(generator, MapGenVillage.class, new FFDModernVillageGenerator());
    }

    public static boolean replaceGenerator(IChunkGenerator generator, Class<?> type,
                                            Object replacement) {
        try {
            GeneratorField field = externalGeneratorField(generator, type);
            if (field != null) {
                Object installed = field.read(generator);
                if (!canReplace(type, installed, replacement)) return false;
                field.write(generator, replacement);
                return true;
            }
            if (generator instanceof ChunkGeneratorOverworld && overworldField(type)) {
                ChunkGeneratorOverworld overworld = (ChunkGeneratorOverworld) generator;
                if (type == MapGenVillage.class) {
                    if (!canReplace(type, overworld.villageGenerator, replacement)) return false;
                    overworld.villageGenerator = (MapGenVillage) replacement;
                } else if (type == MapGenMineshaft.class) {
                    if (!canReplace(type, overworld.mineshaftGenerator, replacement)) return false;
                    overworld.mineshaftGenerator = (MapGenMineshaft) replacement;
                } else {
                    if (!canReplace(type, overworld.scatteredFeatureGenerator, replacement)) return false;
                    overworld.scatteredFeatureGenerator = (MapGenScatteredFeature) replacement;
                }
                return true;
            }
        } catch (Error error) {
            throw error;
        } catch (Throwable exception) {
            LOGGER.warn("Could not replace {} structure generator", type.getSimpleName(), exception);
            return false;
        }
        LOGGER.warn("Could not find {} structure generator field", type.getSimpleName());
        return false;
    }

    public static boolean replaceScatteredFeatureGenerator(ChunkGeneratorOverworld generator) {
        Class<?> type = MapGenScatteredFeature.class;
        try {
            GeneratorField field = externalGeneratorField(generator, type);
            MapGenScatteredFeature installed = field == null
                    ? generator.scatteredFeatureGenerator : (MapGenScatteredFeature) field.read(generator);
            if (!canReplace(type, installed, null)) return false;
            MapGenScatteredFeature replacement = new FFDModernScatteredFeatureGenerator(installed);
            if (field == null) generator.scatteredFeatureGenerator = replacement;
            else field.write(generator, replacement);
            return true;
        } catch (Error error) {
            throw error;
        } catch (Throwable exception) {
            LOGGER.warn("Could not replace {} structure generator", type.getSimpleName(), exception);
            return false;
        }
    }

    private static boolean canReplace(Class<?> type, Object installed, Object replacement) {
        if (installed == null) return true;
        if (replacement != null && installed.getClass() == replacement.getClass()) return false;
        if (installed.getClass() == type) return true;
        LOGGER.info("Keeping external {} implementation {} in ffd_cac",
                type.getSimpleName(), installed.getClass().getName());
        return false;
    }

    private static boolean overworldField(Class<?> type) {
        return type == MapGenVillage.class || type == MapGenMineshaft.class || type == MapGenScatteredFeature.class;
    }

    private static GeneratorField externalGeneratorField(IChunkGenerator generator, Class<?> type) {
        Class<?> generatorClass = generator.getClass();
        if (overworldField(type) && (generatorClass == ChunkGeneratorOverworld.class
                || generatorClass == ChunkGeneratorExtended.class || generatorClass == ChunkGeneratorModern.class)) {
            return null;
        }
        return EXTERNAL_GENERATORS.get(generatorClass).computeIfAbsent(type,
                fieldType -> findExternalGeneratorField(generatorClass, fieldType)).orElse(null);
    }

    private static Optional<GeneratorField> findExternalGeneratorField(Class<?> generator, Class<?> type) {
        for (Class<?> current = generator; current != null; current = current.getSuperclass()) {
            if (current == ChunkGeneratorOverworld.class && overworldField(type)) break;
            for (Field field : current.getDeclaredFields()) {
                if (!type.isAssignableFrom(field.getType())) continue;
                try {
                    return Optional.of(new GeneratorField(field));
                } catch (IllegalAccessException exception) {
                    throw new IllegalStateException("Cannot access external structure generator", exception);
                }
            }
        }
        return Optional.empty();
    }

    private static final class GeneratorField {
        private final MethodHandle get;
        private final MethodHandle set;

        private GeneratorField(Field field) throws IllegalAccessException {
            field.setAccessible(true);
            MethodHandles.Lookup lookup = MethodHandles.lookup();
            MethodHandle getter = lookup.unreflectGetter(field);
            MethodHandle setter = lookup.unreflectSetter(field);
            if (Modifier.isStatic(field.getModifiers())) {
                getter = MethodHandles.dropArguments(getter, 0, IChunkGenerator.class);
                setter = MethodHandles.dropArguments(setter, 0, IChunkGenerator.class);
            }
            get = getter.asType(MethodType.methodType(Object.class, IChunkGenerator.class));
            set = setter.asType(MethodType.methodType(void.class, IChunkGenerator.class, Object.class));
        }

        private Object read(IChunkGenerator generator) throws Throwable {
            return (Object) get.invokeExact(generator);
        }

        private void write(IChunkGenerator generator, Object value) throws Throwable {
            set.invokeExact(generator, value);
        }
    }
}
