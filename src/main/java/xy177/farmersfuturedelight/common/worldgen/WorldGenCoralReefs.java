package xy177.farmersfuturedelight.common.worldgen;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import java.util.List;
import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.block.BlockLiquid;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.gen.NoiseGeneratorPerlin;
import xy177.farmersfuturedelight.common.FFDCompat;
import xy177.farmersfuturedelight.common.FFDConfig;
import xy177.farmersfuturedelight.common.FFDEnumValues;
import xy177.farmersfuturedelight.common.FFDWorldGenerator;
import xy177.farmersfuturedelight.common.biome.BiomeModernOcean;
import xy177.farmersfuturedelight.common.block.BlockCoralPlant;
import xy177.farmersfuturedelight.common.block.BlockCoralWallFan;
import xy177.farmersfuturedelight.common.block.BlockSeaPickle;
import xy177.farmersfuturedelight.common.registry.FFDBlocks;
import xy177.farmersfuturedelight.common.registry.FFDItems;
import xy177.farmersfuturedelight.common.world.biome.FFDModernBiomeProvider;
import xy177.farmersfuturedelight.common.world.biome.FFDModernBiomeResolver;
import xy177.farmersfuturedelight.core.FFDHeightHooks;

public final class WorldGenCoralReefs {
    private static final EnumFacing[] HORIZONTAL = EnumFacing.Plane.HORIZONTAL.facings();
    private static final int WORLDGEN_FLAGS = 2 | 16;
    private static final NoiseGeneratorPerlin REEF_NOISE =
            new NoiseGeneratorPerlin(new Random(2345L), 1);

    private WorldGenCoralReefs() {
    }

    @FunctionalInterface
    public interface Climate {
        boolean warm(int x, int z);
    }

    public static Palette capture() {
        return FFDItems.isCoralEnabled() && FFDConfig.coralReefNoiseRatio > 0 ? new Palette() : null;
    }

    public static final class Palette {
        private final int scale = FFDConfig.coralReefNoiseScale;
        private final int ratio = FFDConfig.coralReefNoiseRatio;
        private final Reference2ObjectOpenHashMap<Block, IBlockState> states = new Reference2ObjectOpenHashMap<>();
        private final IBlockState[] pickles = new IBlockState[4];

        private Palette() {
            for (Block[] group : new Block[][]{FFDBlocks.CORAL_BLOCKS, FFDBlocks.DEAD_CORAL_BLOCKS,
                    FFDBlocks.CORALS, FFDBlocks.CORAL_FANS, FFDBlocks.CORAL_WALL_FANS}) {
                for (Block block : group) states.put(block, coralState(block));
            }
            for (int i = 0; i < pickles.length; i++) pickles[i] = seaPickleState(i + 1);
        }

        public void place(FFDFeature.View source, FFDFeature.Plan plan, Random random, int ordinal, Climate climate) {
            Reef reef = new Reef(source, this);
            generate(random, source.chunkX(), source.chunkZ(), reef, scale, ratio, climate);
            if (!reef.pending.isEmpty()) reef.pending.emit(plan, plan.atomic(ordinal));
        }
    }

    private static final class Reef {
        final World world;
        final FFDFeatureBuffer pending;
        final Palette palette;
        int[] tops;

        Reef(World world) {
            this.world = world;
            pending = null;
            palette = null;
        }

        Reef(FFDFeature.View source, Palette palette) {
            world = null;
            pending = new FFDFeatureBuffer(source);
            this.palette = palette;
        }

        IBlockState getBlockState(BlockPos pos) {
            return world != null ? world.getBlockState(pos) : pending.getBlockState(pos);
        }

        BlockPos floor(int x, int z) {
            if (world != null) return findOceanFloorWater(world, x, z);
            int i = (z & 15) << 4 | (x & 15);
            int y = tops != null && tops[i] != Integer.MIN_VALUE ? tops[i] : pending.waterBaseY(x, z);
            if (y < pending.minY() || y >= pending.maxYExclusive() || !isSourceWater(pending.get(x, y, z))) return null;
            return new BlockPos(x, y, z);
        }

        void place(BlockPos pos, IBlockState state) {
            if (world != null) {
                FFDWorldGenerator.placeAquaticBlock(world, pos, state, WORLDGEN_FLAGS);
                return;
            }
            pending.set(pos, state);
            if (!state.getMaterial().blocksMovement() || state.getMaterial() == Material.LEAVES) return;
            if (tops == null) {
                tops = new int[256];
                java.util.Arrays.fill(tops, Integer.MIN_VALUE);
            }
            int i = (pos.getZ() & 15) << 4 | (pos.getX() & 15);
            tops[i] = Math.max(tops[i], pos.getY() + 1);
        }

        IBlockState coral(Block block) { return palette == null ? coralState(block) : palette.states.get(block); }
        IBlockState pickle(int amount) { return palette == null ? seaPickleState(amount) : palette.pickles[amount - 1]; }
        boolean isCoral(IBlockState state) {
            if (palette == null) return isCoralBlock(state);
            for (Block block : FFDBlocks.CORAL_BLOCKS) {
                IBlockState match = coral(block);
                if (match != null && match.getBlock() == state.getBlock()) return true;
            }
            for (Block block : FFDBlocks.DEAD_CORAL_BLOCKS) {
                IBlockState match = coral(block);
                if (match != null && match.getBlock() == state.getBlock()) return true;
            }
            return false;
        }
    }

    public static void generate(Random random, int chunkX, int chunkZ, World world) {
        if (!FFDItems.isCoralEnabled() || FFDConfig.coralReefNoiseRatio <= 0) {
            return;
        }
        generate(random, chunkX, chunkZ, new Reef(world), FFDConfig.coralReefNoiseScale, FFDConfig.coralReefNoiseRatio,
                (x, z) -> isWarmOceanClimate(world, x, z));
    }

    private static void generate(Random random, int chunkX, int chunkZ, Reef world, int scale, int ratio, Climate climate) {
        double noise = REEF_NOISE.getValue(chunkX * 16.0D / scale, chunkZ * 16.0D / scale);
        int attempts = (int) Math.ceil(noise * ratio);
        for (int attempt = 0; attempt < attempts; attempt++) {
            int x = chunkX * 16 + random.nextInt(16);
            int z = chunkZ * 16 + random.nextInt(16);
            if (!climate.warm(x, z)) {
                continue;
            }
            BlockPos origin = world.floor(x, z);
            if (origin == null) {
                continue;
            }
            int coralIndex = random.nextInt(FFDBlocks.CORAL_BLOCKS.length);
            switch (random.nextInt(3)) {
                case 0:
                    generateTree(world, random, origin, coralIndex, chunkX, chunkZ);
                    break;
                case 1:
                    generateClaw(world, random, origin, coralIndex, chunkX, chunkZ);
                    break;
                default:
                    generateMushroom(world, random, origin, coralIndex, chunkX, chunkZ);
                    break;
            }
        }
    }

    public static boolean isWarmOceanClimate(World world, int x, int z) {
        Biome biome = world.getBiome(new BlockPos(x, 0, z));
        if (biome instanceof BiomeModernOcean) {
            return ((BiomeModernOcean) biome).getType() == BiomeModernOcean.Type.WARM;
        }
        if (FFDHeightHooks.isExtended(world)
                && world.getBiomeProvider() instanceof FFDModernBiomeProvider) {
            FFDModernBiomeResolver.ModernBiome modern = ((FFDModernBiomeProvider) world
                    .getBiomeProvider()).resolver().sampleFuzzy(x, z).biome;
            return modern == FFDModernBiomeResolver.ModernBiome.WARM_OCEAN;
        }
        return false;
    }

    public static void generateTree(World world, Random random, BlockPos origin, int coralIndex,
                                     int chunkX, int chunkZ) {
        generateTree(new Reef(world), random, origin, coralIndex, chunkX, chunkZ);
    }

    private static void generateTree(Reef world, Random random, BlockPos origin, int coralIndex,
                                     int chunkX, int chunkZ) {
        BlockPos cursor = origin;
        int trunkHeight = random.nextInt(3) + 1;
        for (int height = 0; height < trunkHeight; height++) {
            if (!placeCoralBlock(world, random, cursor, coralIndex, chunkX, chunkZ)) {
                return;
            }
            cursor = cursor.up();
        }
        BlockPos branchOrigin = cursor;
        EnumFacing[] directions = shuffledDirections(random);
        int branches = random.nextInt(3) + 2;
        for (int branch = 0; branch < branches; branch++) {
            EnumFacing direction = directions[branch];
            cursor = branchOrigin.offset(direction);
            int length = random.nextInt(5) + 2;
            int verticalRun = 0;
            for (int step = 0; step < length; step++) {
                if (!placeCoralBlock(world, random, cursor, coralIndex, chunkX, chunkZ)) {
                    break;
                }
                verticalRun++;
                cursor = cursor.up();
                if (step == 0 || verticalRun >= 2 && random.nextFloat() < 0.25F) {
                    cursor = cursor.offset(direction);
                    verticalRun = 0;
                }
            }
        }
    }

    public static void generateClaw(World world, Random random, BlockPos origin, int coralIndex,
                                     int chunkX, int chunkZ) {
        generateClaw(new Reef(world), random, origin, coralIndex, chunkX, chunkZ);
    }

    private static void generateClaw(Reef world, Random random, BlockPos origin, int coralIndex,
                                     int chunkX, int chunkZ) {
        if (!placeCoralBlock(world, random, origin, coralIndex, chunkX, chunkZ)) {
            return;
        }
        EnumFacing mainDirection = HORIZONTAL[random.nextInt(HORIZONTAL.length)];
        EnumFacing[] directions = {mainDirection, mainDirection.rotateY(), mainDirection.rotateYCCW()};
        FFDEnumValues.shuffle(directions, random);
        int branches = random.nextInt(2) + 2;
        for (int branch = 0; branch < branches; branch++) {
            EnumFacing branchDirection = directions[branch];
            BlockPos cursor = origin.offset(branchDirection);
            int initialLength = random.nextInt(2) + 1;
            EnumFacing travelDirection;
            int extensionLength;
            if (branchDirection == mainDirection) {
                travelDirection = mainDirection;
                extensionLength = random.nextInt(3) + 2;
            } else {
                cursor = cursor.up();
                travelDirection = random.nextBoolean() ? branchDirection : EnumFacing.UP;
                extensionLength = random.nextInt(3) + 3;
            }
            for (int step = 0; step < initialLength; step++) {
                if (!placeCoralBlock(world, random, cursor, coralIndex, chunkX, chunkZ)) {
                    break;
                }
                cursor = cursor.offset(travelDirection);
            }
            cursor = cursor.offset(travelDirection.getOpposite()).up();
            for (int step = 0; step < extensionLength; step++) {
                cursor = cursor.offset(mainDirection);
                if (!placeCoralBlock(world, random, cursor, coralIndex, chunkX, chunkZ)) {
                    break;
                }
                if (random.nextFloat() < 0.25F) {
                    cursor = cursor.up();
                }
            }
        }
    }

    public static void generateMushroom(World world, Random random, BlockPos origin,
                                         int coralIndex, int chunkX, int chunkZ) {
        generateMushroom(new Reef(world), random, origin, coralIndex, chunkX, chunkZ);
    }

    private static void generateMushroom(Reef world, Random random, BlockPos origin,
                                         int coralIndex, int chunkX, int chunkZ) {
        int xSize = random.nextInt(3) + 3;
        int ySize = random.nextInt(3) + 3;
        int zSize = random.nextInt(3) + 3;
        int lower = random.nextInt(3) + 1;
        for (int x = 0; x <= ySize; x++) {
            for (int y = 0; y <= xSize; y++) {
                for (int z = 0; z <= zSize; z++) {
                    boolean interiorXy = x != 0 && x != ySize || y != 0 && y != xSize;
                    boolean interiorZy = z != 0 && z != zSize || y != 0 && y != xSize;
                    boolean interiorXz = x != 0 && x != ySize || z != 0 && z != zSize;
                    boolean onFace = x == 0 || x == ySize || y == 0 || y == xSize
                            || z == 0 || z == zSize;
                    if (interiorXy && interiorZy && interiorXz && onFace
                            && random.nextFloat() >= 0.1F) {
                        placeCoralBlock(world, random,
                                origin.add(x, y - lower, z), coralIndex, chunkX, chunkZ);
                    }
                }
            }
        }
    }

    public static boolean placeCoralBlock(World world, Random random, BlockPos pos,
                                           int coralIndex, int chunkX, int chunkZ) {
        return placeCoralBlock(new Reef(world), random, pos, coralIndex, chunkX, chunkZ);
    }

    private static boolean placeCoralBlock(Reef world, Random random, BlockPos pos,
                                           int coralIndex, int chunkX, int chunkZ) {
        if (!isInChunk(pos, chunkX, chunkZ)) {
            return false;
        }
        IBlockState current = world.getBlockState(pos);
        if ((!isSourceWater(current) && !world.isCoral(current))
                || !isSourceWater(world.getBlockState(pos.up()))) {
            return false;
        }
        IBlockState coralBlock = world.coral(FFDBlocks.CORAL_BLOCKS[coralIndex]);
        if (coralBlock == null) {
            return false;
        }
        world.place(pos, coralBlock);
        if (random.nextFloat() < 0.25F) {
            placeFloorCoral(world, random, pos.up(), chunkX, chunkZ);
        } else if (random.nextFloat() < 0.05F) {
            IBlockState pickle = world.pickle(random.nextInt(4) + 1);
            if (pickle != null) {
                if (isInChunk(pos.up(), chunkX, chunkZ)) {
                    world.place(pos.up(), pickle);
                }
            }
        }
        for (EnumFacing direction : HORIZONTAL) {
            BlockPos side = pos.offset(direction);
            if (!isInChunk(side, chunkX, chunkZ)
                    || random.nextFloat() >= 0.2F
                    || !isSourceWater(world.getBlockState(side))) {
                continue;
            }
            int decoration = random.nextInt(FFDBlocks.CORAL_WALL_FANS.length);
            IBlockState state = world.coral(FFDBlocks.CORAL_WALL_FANS[decoration]);
            state = withNamedProperty(state, "facing", direction);
            state = withWater(state);
            if (state != null) {
                world.place(side, state);
            }
        }
        return true;
    }

    public static void placeFloorCoral(World world, Random random, BlockPos pos,
                                        int chunkX, int chunkZ) {
        placeFloorCoral(new Reef(world), random, pos, chunkX, chunkZ);
    }

    private static void placeFloorCoral(Reef world, Random random, BlockPos pos,
                                        int chunkX, int chunkZ) {
        if (!isInChunk(pos, chunkX, chunkZ)) {
            return;
        }
        int decoration = random.nextInt(FFDBlocks.CORALS.length + FFDBlocks.CORAL_FANS.length);
        IBlockState state;
        if (decoration < FFDBlocks.CORALS.length) {
            state = world.coral(FFDBlocks.CORALS[decoration]);
        } else {
            state = world.coral(FFDBlocks.CORAL_FANS[decoration - FFDBlocks.CORALS.length]);
            state = withNamedProperty(state, "facing", EnumFacing.UP);
        }
        state = withWater(state);
        if (state != null) {
            world.place(pos, state);
        }
    }

    public static List<EnumFacing> horizontalDirections(Random random) {
        return ObjectArrayList.wrap(shuffledDirections(random));
    }

    private static EnumFacing[] shuffledDirections(Random random) {
        EnumFacing[] directions = HORIZONTAL.clone();
        FFDEnumValues.shuffle(directions, random);
        return directions;
    }

    public static BlockPos findOceanFloorWater(World world, int x, int z) {
        return FFDWorldGenerator.findWaterPlantBase(world, x, z);
    }

    public static boolean isSourceWater(IBlockState state) {
        Block block = state.getBlock();
        return (block == Blocks.WATER || block == Blocks.FLOWING_WATER)
                && state.getValue(BlockLiquid.LEVEL) == 0;
    }

    public static boolean isInChunk(BlockPos pos, int chunkX, int chunkZ) {
        return (pos.getX() >> 4) == chunkX && (pos.getZ() >> 4) == chunkZ;
    }

    public static boolean isCoralBlock(IBlockState state) {
        for (Block block : FFDBlocks.CORAL_BLOCKS) {
            IBlockState effective = coralState(block);
            if (effective != null && state.getBlock() == effective.getBlock()) {
                return true;
            }
        }
        for (Block block : FFDBlocks.DEAD_CORAL_BLOCKS) {
            IBlockState effective = coralState(block);
            if (effective != null && state.getBlock() == effective.getBlock()) {
                return true;
            }
        }
        return false;
    }

    public static IBlockState coralState(Block local) {
        if (FFDItems.isBlockRegistered(local)) {
            return local.getDefaultState();
        }
        ResourceLocation registryName = local.getRegistryName();
        return registryName == null ? null : FFDCompat.getExternalBlockState(
                FFDCompat.Feature.CORAL, registryName.getResourcePath());
    }

    public static IBlockState seaPickleState(int amount) {
        IBlockState state;
        if (FFDItems.isBlockRegistered(FFDBlocks.SEA_PICKLE)) {
            state = FFDBlocks.SEA_PICKLE.getDefaultState();
        } else {
            state = FFDCompat.getExternalBlockState(FFDCompat.Feature.SEA_PICKLE,
                    "sea_pickle");
        }
        state = withNamedProperty(state, "pickles", amount);
        state = withNamedProperty(state, "amount", amount);
        return withWater(state);
    }

    public static IBlockState withWater(IBlockState state) {
        state = withNamedProperty(state, "waterlogged", true);
        return withNamedProperty(state, "in_water", true);
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    public static IBlockState withNamedProperty(IBlockState state, String name,
                                                 Comparable value) {
        if (state == null) {
            return null;
        }
        for (IProperty property : state.getPropertyKeys()) {
            if (name.equals(property.getName()) && property.getAllowedValues().contains(value)) {
                return state.withProperty(property, value);
            }
        }
        return state;
    }
}
