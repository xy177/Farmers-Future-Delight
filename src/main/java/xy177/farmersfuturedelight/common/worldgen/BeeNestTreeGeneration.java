package xy177.farmersfuturedelight.common.worldgen;

import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import java.util.Collections;
import java.util.Random;
import java.util.Set;
import java.util.function.BooleanSupplier;
import net.minecraft.block.state.IBlockState;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.WorldServerMulti;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.gen.ChunkProviderServer;
import net.minecraft.world.gen.feature.WorldGenMegaPineTree;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.gen.feature.WorldGenerator;
import net.minecraftforge.common.BiomeDictionary;
import xy177.farmersfuturedelight.common.FFDConfig;
import xy177.farmersfuturedelight.common.FFDWorldGenerator;
import xy177.farmersfuturedelight.common.block.BlockBeehive;
import xy177.farmersfuturedelight.common.registry.FFDBlocks;
import xy177.farmersfuturedelight.common.registry.FFDEntities;
import xy177.farmersfuturedelight.common.registry.FFDItems;
import xy177.farmersfuturedelight.common.tile.TileEntityBeehive;
import xy177.farmersfuturedelight.core.FFDHeightHooks;

public final class BeeNestTreeGeneration {
    private static final ThreadLocal<Context> CURRENT = new ThreadLocal<>();

    private BeeNestTreeGeneration() {
    }

    public static boolean generateNatural(WorldGenerator generator, World world,
                                           Random random, BlockPos origin) {
        Biome biome = world.getBiome(origin);
        if (world.provider.getDimension() == 0 && WorldGenFallenTree.generate(world, origin, biome)) {
            return true;
        }
        boolean generated = generate(generator, world, random, origin, naturalChance(biome));
        if (generated && world.provider.getDimension() == 0) {
            WorldGenSpringPlants.decorateForestTree(world, origin, biome);
        }
        return generated;
    }

    public static boolean generateSapling(WorldGenerator generator, World world,
                                           Random random, BlockPos origin) {
        boolean generated = generate(generator, world, random, origin,
                enabled(world) && FFDWorldGenerator.hasNearbyFlower(world, origin) ? 0.05F : 0.0F);
        if (generated && generator instanceof WorldGenMegaPineTree) {
            SprucePodzolGeneration.decorate(world, random, origin);
        }
        return generated;
    }

    public static boolean generate(WorldGenerator generator, World world, Random random,
                                     BlockPos origin, float probability) {
        if (probability <= 0.0F || !enabled(world)) {
            return generator.generate(world, random, origin);
        }
        return generate(() -> generator.generate(world, random, origin), world, random, probability, null);
    }

    @FunctionalInterface
    interface PrivateTree {
        boolean generate(FFDFeature.Editor area, Random random, BlockPos origin);
    }

    static boolean generatePrivate(PrivateTree generator, FFDFeature.Editor area, Random random,
                                       BlockPos origin, float probability) {
        return generatePrivate(generator, area, random, origin, probability, FFDCanopyFeatures.beeSettings(area));
    }

    static boolean generatePrivate(PrivateTree generator, FFDFeature.Editor area, Random random,
                                       BlockPos origin, float probability, Settings settings) {
        if (probability <= 0.0F || !settings.enabled) return generator.generate(area, random, origin);
        return generate(() -> generator.generate(area, random, origin), area, random, probability, settings);
    }

    static Settings freezeSettings() {
        return new Settings(enabledOnServer(), FFDConfig.beeNestMinBees, FFDConfig.beeNestMaxBees,
                BeeNestLeaves.snapshot());
    }

    static final class Settings {
        final boolean enabled;
        final int min, max;
        final Set<IBlockState> allowed;

        Settings(boolean enabled, int min, int max, Set<IBlockState> allowed) {
            this.enabled = enabled;
            this.min = min;
            this.max = max;
            this.allowed = allowed;
        }
    }

    private static boolean generate(BooleanSupplier generation, IBlockAccess area, Random random,
                                        float probability, Settings settings) {
        Context parent = CURRENT.get();
        Context context = new Context(area, settings);
        CURRENT.set(context);
        boolean generated;
        try {
            generated = generation.getAsBoolean();
        } finally {
            if (parent == null) {
                CURRENT.remove();
            } else {
                CURRENT.set(parent);
            }
        }
        if (generated) {
            context.decorate(random, probability);
        }
        return generated;
    }

    public static void recordPlacement(World world, BlockPos pos, IBlockState requested) {
        recordPlacement((IBlockAccess) world, pos, requested);
    }

    static void recordPlacement(IBlockAccess area, BlockPos pos, IBlockState requested) {
        Context context = CURRENT.get();
        if (context == null || context.area != area || context.stateAt(pos) != requested) {
            return;
        }
        if (requested.getBlock().isWood(area, pos)) {
            context.logs.add(pos.toLong());
            context.lowestLog = Math.min(context.lowestLog, pos.getY());
        } else if (requested.getBlock().isLeaves(requested, area, pos)) {
            context.leaves.add(pos.toLong());
            context.lowestLeaves = Math.min(context.lowestLeaves, pos.getY());
        }
    }

    public static boolean enabled(World world) {
        return !world.isRemote && enabledOnServer();
    }

    private static boolean enabledOnServer() {
        return FFDItems.isBlockRegistered(FFDBlocks.BEE_NEST) && FFDEntities.isLocalBeeEnabled();
    }

    public static float naturalChance(Biome biome) {
        ResourceLocation id = biome.getRegistryName();
        if (id == null) return 0.0F;
        String path = id.getResourcePath();
        if ("minecraft".equals(id.getResourceDomain())) {
            if ("mutated_forest".equals(path)) return FFDConfig.beeNestFlowerForestChance;
            if ("plains".equals(path) || "mutated_plains".equals(path)) {
                return FFDConfig.beeNestPlainsChance;
            }
            if ("forest".equals(path) || "forest_hills".equals(path)
                    || "birch_forest".equals(path) || "birch_forest_hills".equals(path)
                    || "mutated_birch_forest".equals(path)
                    || "mutated_birch_forest_hills".equals(path)) {
                return FFDConfig.beeNestForestChance;
            }
            return 0.0F;
        }
        if (BiomeDictionary.hasType(biome, BiomeDictionary.Type.PLAINS)) {
            return FFDConfig.beeNestPlainsChance;
        }
        return BiomeDictionary.hasType(biome, BiomeDictionary.Type.FOREST)
                ? FFDConfig.beeNestForestChance : 0.0F;
    }

    private static final class Context {
        private final IBlockAccess area;
        private final World world;
        private final Settings settings;
        private final LongLinkedOpenHashSet logs = new LongLinkedOpenHashSet(8);
        private final LongLinkedOpenHashSet leaves = new LongLinkedOpenHashSet(64);
        private final boolean direct;
        private Chunk last;
        private int lowestLog = Integer.MAX_VALUE;
        private int lowestLeaves = Integer.MAX_VALUE;

        private Context(IBlockAccess area, Settings settings) {
            this.area = area;
            this.settings = settings;
            world = area instanceof World ? (World) area : null;
            direct = world != null && (world.getClass() == WorldServer.class || world.getClass() == WorldServerMulti.class)
                    && world.getChunkProvider().getClass() == ChunkProviderServer.class;
        }

        private IBlockState stateAt(BlockPos pos) {
            if (direct && !FFDHeightHooks.isOutsideBuildHeight(world, pos)) {
                int x = pos.getX() >> 4;
                int z = pos.getZ() >> 4;
                if (last == null || last.x != x || last.z != z || !last.isLoaded()) {
                    last = world.getChunkProvider().getLoadedChunk(x, z);
                }
                if (last != null && last.getClass() == Chunk.class && last.isLoaded()) return last.getBlockState(pos);
            }
            return area.getBlockState(pos);
        }

        private boolean hasEligibleLeaves() {
            for (LongIterator it = leaves.iterator(); it.hasNext(); ) {
                IBlockState state = stateAt(BlockPos.fromLong(it.nextLong()));
                if (settings == null ? BeeNestLeaves.matches(state) : settings.allowed.contains(state)) return true;
            }
            return false;
        }

        public void decorate(Random random, float probability) {
            if (logs.isEmpty() || !hasEligibleLeaves() || random.nextFloat() >= probability) return;
            int hiveY = Math.max(lowestLeaves - 1, lowestLog + 1);
            ObjectArrayList<BlockPos> candidates = new ObjectArrayList<>(3);
            for (LongIterator it = logs.iterator(); it.hasNext(); ) {
                BlockPos log = BlockPos.fromLong(it.nextLong());
                if (log.getY() != hiveY) continue;
                candidates.add(log.south());
                candidates.add(log.west());
                candidates.add(log.east());
            }
            Collections.shuffle(candidates, random);
            Object[] positions = candidates.elements();
            for (int i = 0, size = candidates.size(); i < size; i++) {
                BlockPos candidate = (BlockPos) positions[i];
                if (!area.isAirBlock(candidate) || !area.isAirBlock(candidate.south())) continue;
                if (!FFDFeatureAccess.set(area, candidate, FFDBlocks.BEE_NEST.getDefaultState()
                        .withProperty(BlockBeehive.FACING, EnumFacing.SOUTH), 2 | 16)) continue;
                if (world == null) {
                    int count = settings.min + random.nextInt(settings.max - settings.min + 1);
                    int[] ticks = new int[Math.min(count, TileEntityBeehive.MAX_BEES)];
                    for (int j = 0; j < ticks.length; j++) ticks[j] = random.nextInt(599);
                    ((FFDFeature.Editor) area).effect(FFDFeature.BEES, candidate, FFDFeature.beesPayload(ticks));
                } else {
                    TileEntity tile = world.getTileEntity(candidate);
                    if (tile instanceof TileEntityBeehive) {
                        int count = FFDConfig.beeNestMinBees + random.nextInt(
                                FFDConfig.beeNestMaxBees - FFDConfig.beeNestMinBees + 1);
                        ((TileEntityBeehive) tile).addNewBees(count, random);
                    }
                }
                return;
            }
        }
    }
}
