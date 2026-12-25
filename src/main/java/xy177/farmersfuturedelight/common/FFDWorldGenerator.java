package xy177.farmersfuturedelight.common;

import java.util.BitSet;
import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.block.BlockLiquid;
import net.minecraft.block.BlockDoublePlant;
import net.minecraft.block.BlockFlower;
import net.minecraft.block.BlockNewLeaf;
import net.minecraft.block.BlockNewLog;
import net.minecraft.block.BlockOldLeaf;
import net.minecraft.block.BlockOldLog;
import net.minecraft.block.BlockPlanks;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.gen.ChunkGeneratorFlat;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.gen.NoiseGeneratorPerlin;
import net.minecraftforge.common.BiomeDictionary;
import net.minecraftforge.fml.common.IWorldGenerator;
import xy177.farmersfuturedelight.common.block.BlockBeehive;
import xy177.farmersfuturedelight.common.block.WaterloggedPlantFluid;
import xy177.farmersfuturedelight.common.biome.BiomeModernOcean;
import xy177.farmersfuturedelight.common.registry.FFDBlocks;
import xy177.farmersfuturedelight.common.registry.FFDItems;
import xy177.farmersfuturedelight.common.tile.TileEntityBeehive;
import xy177.farmersfuturedelight.common.worldgen.WorldGenCoralReefs;
import xy177.farmersfuturedelight.common.worldgen.WorldGenModernIcebergs;
import xy177.farmersfuturedelight.common.worldgen.WorldGenModernFlowers;
import xy177.farmersfuturedelight.common.worldgen.WorldGenSpringPlants;
import xy177.farmersfuturedelight.common.worldgen.WorldGenLegacyAmethystGeodes;
import xy177.farmersfuturedelight.common.worldgen.WorldGenAncientDebris;
import xy177.farmersfuturedelight.common.worldgen.WorldGenBlackstoneOre;
import xy177.farmersfuturedelight.common.worldgen.WorldGenCherryGrove;
import xy177.farmersfuturedelight.common.worldgen.WorldGenPaleOak;
import xy177.farmersfuturedelight.common.worldgen.WorldGenMangroveSwamp;
import xy177.farmersfuturedelight.common.world.modern.ModernGenerationBridge;
import xy177.farmersfuturedelight.common.worldgen.FFDOceanStructures;
import xy177.farmersfuturedelight.common.worldgen.FFDSurfacePlants;
import xy177.farmersfuturedelight.common.worldgen.MapGenFFDRuinedPortal;
import xy177.farmersfuturedelight.common.world.nether.NetherApiCompat;
import xy177.farmersfuturedelight.common.worldgen.BeeNestLeaves;
import xy177.farmersfuturedelight.core.FFDHeightHooks;

public class FFDWorldGenerator implements IWorldGenerator {
    static final int WORLDGEN_FLAGS = 2 | 16;
    private static final NoiseGeneratorPerlin KELP_NOISE =
            new NoiseGeneratorPerlin(new Random(2345L), 1);
    private final WorldGenLegacyAmethystGeodes legacyGeodes = new WorldGenLegacyAmethystGeodes();
    private final WorldGenAncientDebris ancientDebris = new WorldGenAncientDebris();
    private final WorldGenBlackstoneOre blackstoneOre = new WorldGenBlackstoneOre();

    @Override
    public void generate(Random random, int chunkX, int chunkZ, World world,
                         net.minecraft.world.gen.IChunkGenerator chunkGenerator,
                         net.minecraft.world.chunk.IChunkProvider chunkProvider) {
        if (ModernGenerationBridge.managed(world)) return;
        if (NetherApiCompat.isWorld(world)) {
            NetherApiCompat.decorate(world, random, chunkX, chunkZ);
        }
        if (world.provider.getDimension() == -1 && FFDItems.isNetheriteEnabled()
                && FFDItems.isBlockRegistered(FFDBlocks.ANCIENT_DEBRIS)) {
            ancientDebris.generate(world, chunkX, chunkZ);
        }
        if (world.provider.getDimension() == -1 && FFDItems.isBlackstoneEnabled()
                && FFDItems.isBlockRegistered(FFDBlocks.BLACKSTONE)) {
            blackstoneOre.generate(world, random, chunkX, chunkZ);
            return;
        }
        if (world.provider.getDimension() != 0) {
            return;
        }
        try (FFDHeightHooks.WorldgenHeightScope ignored = FFDHeightHooks.enterExtendedWorldgenHeight();
             WaterloggedPlantFluid.WorldgenScope ignoredFluid = WaterloggedPlantFluid.enterWorldgen()) {
            BlockPos chunkOrigin = new BlockPos(chunkX * 16, 0, chunkZ * 16);
            Biome biome = world.getBiome(chunkOrigin);
            WorldGenCherryGrove.generate(world, chunkX, chunkZ);
            WorldGenPaleOak.decorate(world, chunkX, chunkZ);
            xy177.farmersfuturedelight.common.worldgen.WorldGenPoplar.decorate(world, chunkX, chunkZ);
            WorldGenMangroveSwamp.generate(world, chunkX, chunkZ);
            Random flowerRandom = new Random(world.getSeed()
                    ^ ((long) chunkX * 341873128712L) ^ ((long) chunkZ * 132897987541L));
            Biome centerBiome = world.getBiome(chunkOrigin.add(8, 0, 8));
            if (!(chunkGenerator instanceof ChunkGeneratorFlat) || ((ChunkGeneratorFlat) chunkGenerator).hasDecoration) {
                WorldGenModernFlowers.generate(flowerRandom, chunkX, chunkZ, world, centerBiome);
                WorldGenSpringPlants.generate(world, chunkX, chunkZ, centerBiome);
            }
            FFDOceanStructures.generate(world, chunkX, chunkZ);
            MapGenFFDRuinedPortal.generate(world, chunkX, chunkZ);
            xy177.farmersfuturedelight.common.worldgen.FFDModernStructures.generate(world, chunkX, chunkZ);
            if (!FFDHeightHooks.isExtended(world)) {
                new WorldGenModernIcebergs(world.getSeed()).generate(world, chunkX, chunkZ);
                legacyGeodes.generate(world, chunkX, chunkZ);
            }
            if (FFDItems.isBlockRegistered(FFDBlocks.SWEET_BERRY_BUSH)
                    && BiomeDictionary.hasType(biome, BiomeDictionary.Type.CONIFEROUS)) {
                int rarity = BiomeDictionary.hasType(biome, BiomeDictionary.Type.SNOWY)
                        ? FFDConfig.sweetBerryRareRarity : FFDConfig.sweetBerryCommonRarity;
                if (random.nextInt(rarity) == 0) {
                    generateSweetBerryPatch(random, chunkX, chunkZ, world,
                            BiomeDictionary.hasType(biome, BiomeDictionary.Type.SNOWY));
                }
            }

            Biome aquaticBiome = world.getBiome(new BlockPos(chunkX * 16 + 8, 0, chunkZ * 16 + 8));
            WorldGenCoralReefs.generate(random, chunkX, chunkZ, world);
            try (AquaticColumns columns = new AquaticColumns(world)) {
                if (FFDItems.isBlockRegistered(FFDBlocks.KELP)
                        && BiomeDictionary.hasType(aquaticBiome, BiomeDictionary.Type.OCEAN)
                        && !isFrozenOcean(aquaticBiome) && !isWarmOceanOnly(aquaticBiome)) {
                    generateKelp(random, chunkX, chunkZ, aquaticBiome, columns);
                }

                SeagrassSettings seagrass = getSeagrassSettings(aquaticBiome);
                if (FFDItems.isBlockRegistered(FFDBlocks.SEAGRASS)
                        && seagrass != null && !isFrozenOcean(aquaticBiome)) {
                    seagrass(random, chunkX, chunkZ, seagrass, columns);
                }

                if (FFDItems.isBlockRegistered(FFDBlocks.SEA_PICKLE)
                        && WorldGenCoralReefs.isWarmOceanClimate(world,
                        chunkX * 16 + 8, chunkZ * 16 + 8)
                        && random.nextInt(FFDConfig.seaPickleRarity) == 0) {
                    pickles(random, chunkX, chunkZ, FFDConfig.seaPickleWorldgenAttempts, FFDConfig.seaPickleWorldgenOffsetRadius, columns);
                }
            }
        }
    }

    public static void generateSweetBerryPatch(Random random, int chunkX, int chunkZ, World world,
                                                boolean snowy) {
        FFDSurfacePlants.generateSweetBerryPatch(world, random, chunkX, chunkZ, snowy);
    }

    public static boolean isVerticalLog(World world, BlockPos pos) {
        IBlockState state = world.getBlockState(pos);
        if (!state.getBlock().isWood(world, pos)) return false;
        IProperty<?> axis = state.getBlock().getBlockState().getProperty("axis");
        return axis == null || "y".equalsIgnoreCase(state.getProperties().get(axis).toString());
    }

    public static boolean isTreeLog(World world, BlockPos pos) {
        return world.getBlockState(pos).getBlock().isWood(world, pos);
    }

    public static boolean hasLeavesNearby(World world, BlockPos trunkTop, int chunkX, int chunkZ) {
        return hasLeavesNearby(world, trunkTop, chunkX, chunkZ, true);
    }

    public static boolean hasLeavesNearby(World world, BlockPos trunkTop, int chunkX,
                                           int chunkZ, boolean restrictToChunk) {
        IBlockState trunk = world.getBlockState(trunkTop);
        for (BlockPos.MutableBlockPos pos : BlockPos.getAllInBoxMutable(trunkTop.add(-2, 0, -2),
                trunkTop.add(2, 4, 2))) {
            if (restrictToChunk && !isInChunk(pos, chunkX, chunkZ)) {
                continue;
            }
            IBlockState leaves = world.getBlockState(pos);
            if (leaves.getBlock().isLeaves(leaves, world, pos)
                    && BeeNestLeaves.matches(leaves) && sameVanillaTree(trunk, leaves)) {
                return true;
            }
        }
        return false;
    }

    public static boolean sameVanillaTree(IBlockState trunk, IBlockState leaves) {
        BlockPlanks.EnumType logType = trunk.getBlock() == Blocks.LOG
                ? trunk.getValue(BlockOldLog.VARIANT) : trunk.getBlock() == Blocks.LOG2
                ? trunk.getValue(BlockNewLog.VARIANT) : null;
        BlockPlanks.EnumType leafType = leaves.getBlock() == Blocks.LEAVES
                ? leaves.getValue(BlockOldLeaf.VARIANT) : leaves.getBlock() == Blocks.LEAVES2
                ? leaves.getValue(BlockNewLeaf.VARIANT) : null;
        return logType == null || leafType == null || logType == leafType;
    }

    public static boolean placeBeeNest(Random random, World world, BlockPos trunkTop,
                                        int chunkX, int chunkZ) {
        return placeBeeNest(random, world, trunkTop, chunkX, chunkZ, true);
    }

    public static boolean placeBeeNest(Random random, World world, BlockPos trunkTop,
                                        int chunkX, int chunkZ, boolean restrictToChunk) {
        EnumFacing[] directions = {EnumFacing.SOUTH, EnumFacing.WEST, EnumFacing.EAST};
        for (int depth = 0; depth < 4; depth++) {
            BlockPos trunk = trunkTop.down(depth);
            if (!isVerticalLog(world, trunk)) {
                continue;
            }
            int start = random.nextInt(directions.length);
            for (int index = 0; index < directions.length; index++) {
                EnumFacing placementSide = directions[(start + index) % directions.length];
                BlockPos nestPos = trunk.offset(placementSide);
                BlockPos entrancePos = nestPos.offset(EnumFacing.SOUTH);
                if ((restrictToChunk && (!isInChunk(nestPos, chunkX, chunkZ)
                        || !isInChunk(entrancePos, chunkX, chunkZ)))
                        || !world.isAirBlock(nestPos) || !world.isAirBlock(entrancePos)) {
                    continue;
                }
                world.setBlockState(nestPos, FFDBlocks.BEE_NEST.getDefaultState()
                        .withProperty(BlockBeehive.FACING, EnumFacing.SOUTH), WORLDGEN_FLAGS);
                TileEntity tile = world.getTileEntity(nestPos);
                if (tile instanceof TileEntityBeehive) {
                    int count = FFDConfig.beeNestMinBees + random.nextInt(
                            FFDConfig.beeNestMaxBees - FFDConfig.beeNestMinBees + 1);
                    ((TileEntityBeehive) tile).addNewBees(count, random);
                }
                return true;
            }
        }
        return false;
    }

    public static boolean tryAddSaplingBeeNest(Random random, World world, BlockPos trunkBase) {
        return tryAddSaplingBeeNest(random, world, trunkBase, hasNearbyFlower(world, trunkBase));
    }

    public static boolean tryAddSaplingBeeNest(Random random, World world, BlockPos trunkBase,
                                               boolean hadFlowers) {
        if (world.isRemote || !FFDItems.isBlockRegistered(FFDBlocks.BEE_NEST)
                || !xy177.farmersfuturedelight.common.registry.FFDEntities.isLocalBeeEnabled()) {
            return false;
        }
        IBlockState trunk = world.getBlockState(trunkBase);
        if (!isOakOrBirchLog(trunk) || !hadFlowers
                || random.nextFloat() >= 0.05F) {
            return false;
        }
        BlockPos trunkTop = trunkBase;
        while (trunkTop.getY() + 1 < FFDHeightHooks.maxYExclusive(world)
                && isVerticalLog(world, trunkTop.up())) {
            trunkTop = trunkTop.up();
        }
        if (!hasLeavesNearby(world, trunkTop, 0, 0, false)) {
            return false;
        }
        int nestY = saplingNestY(world, trunkBase, trunkTop, trunk);
        if (nestY > trunkTop.getY()) return false;
        BlockPos log = new BlockPos(trunkBase.getX(), nestY, trunkBase.getZ());
        EnumFacing[] directions = {EnumFacing.SOUTH, EnumFacing.WEST, EnumFacing.EAST};
        FFDEnumValues.shuffle(directions, random);
        for (EnumFacing direction : directions) {
            BlockPos candidate = log.offset(direction);
            if (!world.isAirBlock(candidate) || !world.isAirBlock(candidate.south())) continue;
            if (!world.setBlockState(candidate, FFDBlocks.BEE_NEST.getDefaultState()
                    .withProperty(BlockBeehive.FACING, EnumFacing.SOUTH), WORLDGEN_FLAGS)) continue;
            TileEntity tile = world.getTileEntity(candidate);
            if (tile instanceof TileEntityBeehive) {
                int count = FFDConfig.beeNestMinBees + random.nextInt(
                        FFDConfig.beeNestMaxBees - FFDConfig.beeNestMinBees + 1);
                ((TileEntityBeehive) tile).addNewBees(count, random);
            }
            return true;
        }
        return false;
    }

    static int saplingNestY(World world, BlockPos base, BlockPos top, IBlockState trunk) {
        int first = base.getY() + (isVerticalLog(world, base) ? 0 : 1);
        BlockPos.MutableBlockPos leaf = new BlockPos.MutableBlockPos();
        for (int y = first; y <= top.getY(); y++) {
            for (int z = base.getZ() - 2; z <= base.getZ() + 2; z++) {
                for (int x = base.getX() - 2; x <= base.getX() + 2; x++) {
                    leaf.setPos(x, y, z);
                    IBlockState state = world.getBlockState(leaf);
                    if (state.getBlock().isLeaves(state, world, leaf)
                            && BeeNestLeaves.matches(state) && sameVanillaTree(trunk, state)) {
                        return Math.max(y - 1, base.getY() + 1);
                    }
                }
            }
        }
        return Math.max(top.getY(), base.getY() + 1);
    }

    public static boolean isOakOrBirchLog(IBlockState state) {
        if (state.getBlock() != Blocks.LOG) {
            return false;
        }
        BlockPlanks.EnumType type = state.getValue(BlockOldLog.VARIANT);
        return type == BlockPlanks.EnumType.OAK || type == BlockPlanks.EnumType.BIRCH;
    }

    public static boolean hasNearbyFlower(World world, BlockPos origin) {
        for (BlockPos flowerPos : BlockPos.getAllInBoxMutable(origin.add(-2, -1, -2),
                origin.add(2, 1, 2))) {
            IBlockState flower = world.getBlockState(flowerPos);
            Block block = flower.getBlock();
            if (block instanceof BlockFlower
                    || xy177.farmersfuturedelight.common.block.BlockFutureFlower.isFlower(block)) {
                return true;
            }
            if (block instanceof BlockDoublePlant) {
                if (flower.getValue(BlockDoublePlant.HALF) == BlockDoublePlant.EnumBlockHalf.UPPER) {
                    flower = world.getBlockState(flowerPos.down());
                }
                if (flower.getBlock() != block) continue;
                BlockDoublePlant.EnumPlantType type = flower.getValue(BlockDoublePlant.VARIANT);
                if (type != BlockDoublePlant.EnumPlantType.GRASS
                        && type != BlockDoublePlant.EnumPlantType.FERN) return true;
            }
        }
        return false;
    }

    public static boolean addGuaranteedBeeNest(Random random, World world, BlockPos trunkBase) {
        if (!FFDItems.isBlockRegistered(FFDBlocks.BEE_NEST)
                || !isVerticalLog(world, trunkBase)) {
            return false;
        }
        BlockPos trunkTop = trunkBase;
        while (trunkTop.getY() + 1 < FFDHeightHooks.maxYExclusive(world)
                && isVerticalLog(world, trunkTop.up())) {
            trunkTop = trunkTop.up();
        }
        if (!hasLeavesNearby(world, trunkTop, trunkBase.getX() >> 4, trunkBase.getZ() >> 4)) {
            return false;
        }
        return placeBeeNest(random, world, trunkTop,
                trunkBase.getX() >> 4, trunkBase.getZ() >> 4);
    }

    public void generateKelp(Random random, int chunkX, int chunkZ, World world, Biome biome) {
        try (AquaticColumns columns = new AquaticColumns(world)) {
            generateKelp(random, chunkX, chunkZ, biome, columns);
        }
    }

    private void generateKelp(Random random, int chunkX, int chunkZ, Biome biome,
                               AquaticColumns columns) {
        boolean warm = isWarmOcean(biome);
        int ratio = warm ? FFDConfig.kelpWarmNoiseRatio : FFDConfig.kelpColdNoiseRatio;
        kelp(random, chunkX, chunkZ, warm, kelpAttempts(chunkX, chunkZ, ratio, FFDConfig.kelpNoiseScale),
                FFDConfig.kelpWorldgenMaxBodyHeight, columns);
    }

    static int kelpAttempts(int chunkX, int chunkZ, int ratio, int scale) {
        double noise = KELP_NOISE.getValue(chunkX * 16.0D / scale, chunkZ * 16.0D / scale);
        return (int) Math.ceil(noise * ratio);
    }

    static void kelp(Random random, int chunkX, int chunkZ, boolean warm, int attempts, int maxBody,
                     FFDAquaticFeatures.Plants columns) {
        for (int attempt = 0; attempt < attempts; attempt++) {
            int x = chunkX * 16 + random.nextInt(16);
            int z = chunkZ * 16 + random.nextInt(16);
            if (!columns.kelpBiome(x, z, warm)) continue;
            BlockPos pos = columns.base(x, z);
            if (pos == null || !columns.canKelp(pos)) continue;
            int requested = maxBody <= 0 ? 0 : 1 + random.nextInt(maxBody);
            int body = columns.kelpHeight(pos, requested);
            if (body >= 0) columns.kelp(pos, body, random);
        }
    }

    public static boolean isSourceWater(World world, BlockPos pos) {
        return isSourceWater(world.getBlockState(pos));
    }

    private static boolean isSourceWater(IBlockState state) {
        return (state.getBlock() == Blocks.WATER || state.getBlock() == Blocks.FLOWING_WATER)
                && state.getValue(BlockLiquid.LEVEL) == 0;
    }

    public static BlockPos findWaterPlantBase(World world, int x, int z) {
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos(
                world.getTopSolidOrLiquidBlock(new BlockPos(x, 0, z)));
        int minY = FFDHeightHooks.minY(world);
        while (true) {
            IBlockState state = world.getBlockState(cursor);
            if (isSourceWater(state)) break;
            if (cursor.getY() <= minY || state.getMaterial() != Material.WATER) return null;
            cursor.setY(cursor.getY() - 1);
        }
        while (cursor.getY() > minY) {
            cursor.setY(cursor.getY() - 1);
            if (!isSourceWater(world, cursor)) return cursor.up();
        }
        return cursor.toImmutable();
    }

    public static boolean isWarmOcean(Biome biome) {
        if (biome instanceof BiomeModernOcean) {
            BiomeModernOcean.Type type = ((BiomeModernOcean) biome).getType();
            return type == BiomeModernOcean.Type.WARM
                    || type == BiomeModernOcean.Type.LUKEWARM
                    || type == BiomeModernOcean.Type.DEEP_LUKEWARM;
        }
        return biome.getDefaultTemperature() > 0.5F;
    }

    public static boolean isWarmOceanOnly(Biome biome) {
        return biome instanceof BiomeModernOcean
                && ((BiomeModernOcean) biome).getType() == BiomeModernOcean.Type.WARM;
    }

    public void generateSeagrass(Random random, int chunkX, int chunkZ, World world,
                                  SeagrassSettings settings) {
        try (AquaticColumns columns = new AquaticColumns(world)) {
            seagrass(random, chunkX, chunkZ, settings, columns);
        }
    }

    static void seagrass(Random random, int chunkX, int chunkZ, SeagrassSettings settings,
                         FFDAquaticFeatures.Plants columns) {
        int baseX = chunkX * 16 + random.nextInt(16);
        int baseZ = chunkZ * 16 + random.nextInt(16);
        BitSet rejected = null;
        for (int attempt = 0; attempt < settings.attempts; attempt++) {
            int x = baseX + triangleOffset(random, 7);
            int z = baseZ + triangleOffset(random, 7);
            if (!isInChunk(x, z, chunkX, chunkZ)) continue;
            int column = (z & 15) * 16 + (x & 15);
            if (rejected != null && rejected.get(column) || !columns.grassBiome(x, z, settings)) continue;
            BlockPos pos = columns.base(x, z);
            if (pos == null || !columns.canGrass(pos, false)) continue;
            boolean tall = random.nextInt(100) < settings.tallPercent;
            if (tall && !columns.canGrass(pos, true)) continue;
            if (!columns.allowGrass(pos) || tall && !columns.allowGrass(pos.up())) {
                if (rejected == null) rejected = new BitSet(256);
                rejected.set(column);
                continue;
            }
            columns.grass(pos, tall);
        }
    }

    public static SeagrassSettings getSeagrassSettings(Biome biome) {
        if (BiomeDictionary.hasType(biome, BiomeDictionary.Type.RIVER)) {
            return new SeagrassSettings(SeagrassType.RIVER, FFDConfig.seagrassRiverAttempts,
                    FFDConfig.seagrassRiverTallPercent);
        }
        if (BiomeDictionary.hasType(biome, BiomeDictionary.Type.SWAMP)) {
            return new SeagrassSettings(SeagrassType.SWAMP, FFDConfig.seagrassSwampAttempts,
                    FFDConfig.seagrassSwampTallPercent);
        }
        if (!BiomeDictionary.hasType(biome, BiomeDictionary.Type.OCEAN)) {
            return null;
        }

        boolean deep = biome.getRegistryName() != null
                && biome.getRegistryName().getResourcePath().contains("deep");
        boolean cold = biome.getDefaultTemperature() < 0.5F
                || biome.getRegistryName() != null
                && biome.getRegistryName().getResourcePath().contains("cold");
        boolean warm = isWarmOcean(biome);
        if (deep && warm) {
            return new SeagrassSettings(SeagrassType.DEEP_WARM, FFDConfig.seagrassDeepWarmAttempts,
                    FFDConfig.seagrassDeepWarmTallPercent);
        }
        if (deep && cold) {
            return new SeagrassSettings(SeagrassType.DEEP_COLD, FFDConfig.seagrassDeepColdAttempts,
                    FFDConfig.seagrassDeepColdTallPercent);
        }
        if (deep) {
            return new SeagrassSettings(SeagrassType.DEEP, FFDConfig.seagrassDeepAttempts,
                    FFDConfig.seagrassDeepTallPercent);
        }
        if (warm) {
            return new SeagrassSettings(SeagrassType.WARM, FFDConfig.seagrassWarmAttempts,
                    FFDConfig.seagrassWarmTallPercent);
        }
        if (cold) {
            return new SeagrassSettings(SeagrassType.COLD, FFDConfig.seagrassColdAttempts,
                    FFDConfig.seagrassColdTallPercent);
        }
        return new SeagrassSettings(SeagrassType.NORMAL, FFDConfig.seagrassNormalAttempts,
                FFDConfig.seagrassNormalTallPercent);
    }

    public void generateSeaPickles(Random random, int chunkX, int chunkZ, World world) {
        try (AquaticColumns columns = new AquaticColumns(world)) {
            pickles(random, chunkX, chunkZ, FFDConfig.seaPickleWorldgenAttempts, FFDConfig.seaPickleWorldgenOffsetRadius, columns);
        }
    }

    static void pickles(Random random, int chunkX, int chunkZ, int attempts, int radius,
                        FFDAquaticFeatures.Plants columns) {
        int baseX = chunkX * 16 + random.nextInt(16);
        int baseZ = chunkZ * 16 + random.nextInt(16);
        for (int attempt = 0; attempt < attempts; attempt++) {
            int x = baseX + triangleOffset(random, radius);
            int z = baseZ + triangleOffset(random, radius);
            if (!isInChunk(x, z, chunkX, chunkZ)) continue;
            BlockPos pos = columns.base(x, z);
            if (pos != null && columns.canPickle(pos)) columns.pickle(pos, random.nextInt(4) + 1);
        }
    }

    public static boolean placeAquaticBlock(World world, BlockPos pos, IBlockState state, int flags) {
        if (world.isAreaLoaded(pos, 16, false)) return world.setBlockState(pos, state, flags);
        IBlockState previous = world.getBlockState(pos);
        int opacity = previous.getLightOpacity(world, pos);
        int emission = previous.getLightValue(world, pos);
        if (!world.setBlockState(pos, state, flags)) return false;
        IBlockState actual = world.getBlockState(pos);
        if (actual.getLightOpacity(world, pos) != opacity || actual.getLightValue(world, pos) != emission) {
            Chunk chunk = world.getChunkProvider().getLoadedChunk(pos.getX() >> 4, pos.getZ() >> 4);
            if (chunk != null && chunk.isLightPopulated()) chunk.setLightPopulated(false);
        }
        return true;
    }

    public static boolean isInChunk(BlockPos pos, int chunkX, int chunkZ) {
        return isInChunk(pos.getX(), pos.getZ(), chunkX, chunkZ);
    }

    public static boolean isInChunk(int x, int z, int chunkX, int chunkZ) {
        return x >> 4 == chunkX && z >> 4 == chunkZ;
    }

    public static int triangleOffset(Random random, int radius) {
        return radius == 0 ? 0 : random.nextInt(radius + 1) - random.nextInt(radius + 1);
    }

    public static boolean isFrozenOcean(Biome biome) {
        if (biome.getRegistryName() == null) {
            return false;
        }
        return biome.getRegistryName().getResourcePath().contains("frozen");
    }

    public static final class SeagrassSettings {
        public final SeagrassType type;
        public final int attempts;
        public final int tallPercent;

        private SeagrassSettings(SeagrassType type, int attempts, int tallPercent) {
            this.type = type;
            this.attempts = attempts;
            this.tallPercent = tallPercent;
        }
    }

    public enum SeagrassType {
        WARM,
        NORMAL,
        COLD,
        RIVER,
        SWAMP,
        DEEP_WARM,
        DEEP,
        DEEP_COLD
    }
}
