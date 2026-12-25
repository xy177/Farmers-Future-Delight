package xy177.farmersfuturedelight.common.worldgen;

import xy177.farmersfuturedelight.common.FFDConfig;
import java.util.Random;

import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.Rotation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.gen.structure.template.PlacementSettings;
import net.minecraft.world.gen.structure.template.Template;
import xy177.farmersfuturedelight.api.WaterloggedBlockApi;
import xy177.farmersfuturedelight.common.FFDEnumValues;
import xy177.farmersfuturedelight.common.block.BlockPotentSulfur;
import xy177.farmersfuturedelight.common.block.BlockPotentSulfur.SulfurState;
import xy177.farmersfuturedelight.common.registry.FFDBlocks;
import xy177.farmersfuturedelight.common.registry.FFDSulfurContent;
import xy177.farmersfuturedelight.common.world.biome.FFDVerticalBiome;
import xy177.farmersfuturedelight.common.world.noise.FFDXoroshiroRandom;
import xy177.farmersfuturedelight.common.world.terrain.FFDModernWorldgenData;

final class WorldGenSulfurWaterFeatures {
    private static final int MIN_Y = FFDModernWorldgenData.MIN_Y;
    private static final int MAX_Y = FFDModernWorldgenData.MIN_Y + FFDModernWorldgenData.HEIGHT - 1;
    private static final int FEATURE_MAX_Y = 256;
    private static final int LAKES_STEP = 1;
    private static final String[] SPRING_SIZES = {"small", "medium", "large", "extra_large"};
    private static final int[] SPRING_COUNTS = {4, 3, 2, 1};
    private static final int[] TUFF_ATTEMPTS = {64, 80, 96, 128};
    private static final IBlockState AIR = Blocks.AIR.getDefaultState();
    private static final IBlockState WATER = Blocks.WATER.getDefaultState();

    private final FFDModernStoneProvider stones;
    private final FFDModernWorldgenData worldgenData;
    private final long worldSeed;
    private final long decorationXScale;
    private final long decorationZScale;

    WorldGenSulfurWaterFeatures(long worldSeed, FFDModernStoneProvider stones, FFDModernWorldgenData worldgenData) {
        this.stones = stones;
        this.worldgenData = worldgenData;
        this.worldSeed = worldSeed;
        Random decorationRandom = new DecorationRandom(worldSeed);
        decorationXScale = decorationRandom.nextLong() | 1L;
        decorationZScale = decorationRandom.nextLong() | 1L;
    }

    void generate(int chunkX, int chunkZ, WorldGenVerticalCaveBiomes.Access access) {
        for (int sourceX = chunkX - 1; sourceX <= chunkX + 1; sourceX++) {
            for (int sourceZ = chunkZ - 1; sourceZ <= chunkZ + 1; sourceZ++) {
                if (!access.containsPlanningBiome(sourceX, sourceZ, FFDVerticalBiome.SULFUR_CAVES)) continue;
                long decorationSeed = (((long) sourceX << 4) * decorationXScale
                        + ((long) sourceZ << 4) * decorationZScale) ^ worldSeed;
                FeaturePlan plan = new FeaturePlan(access);
                placeSprings(plan, sourceX, sourceZ, new DecorationRandom(decorationSeed + 10000L * LAKES_STEP + 2));
                placePools(plan, sourceX, sourceZ, new DecorationRandom(decorationSeed + 10000L * LAKES_STEP + 3));
                plan.apply();
            }
        }
    }

    public void placeSprings(FeaturePlan plan, int chunkX, int chunkZ, Random random) {
        int count = 1 + random.nextInt(2);
        for (int attempt = 0; attempt < count; attempt++) {
            BlockPos pos = randomPosition(chunkX, chunkZ, random);
            if (!air(plan.get(pos))) continue;
            for (int step = 1; step <= 12; step++) {
                BlockPos ceiling = pos.up(step);
                IBlockState state = plan.get(ceiling);
                if (solid(state)) {
                    BlockPos root = ceiling.down();
                    if (plan.access.getBiome(root.getX(), root.getY(), root.getZ()) == FFDVerticalBiome.SULFUR_CAVES) {
                        placeRootedSpring(plan, root, random);
                    }
                    break;
                }
                if (!air(state)) break;
            }
        }
    }

    public void placeRootedSpring(FeaturePlan plan, BlockPos root, Random random) {
        for (int dy = 1; dy <= 184; dy++) {
            BlockPos opening = root.up(dy);
            if (opening.getY() + 5 > MAX_Y
                    || opening.getY() > plan.access.getPlanningOceanFloorY(opening.getX(), opening.getZ()) + 1) return;
            if (!air(plan.get(opening)) || !springSpace(plan, opening)) continue;
            IBlockState support = plan.get(opening.down());
            if (!solid(support) || support.getBlock() == Blocks.BEDROCK) return;
            placeSpringTemplate(plan, opening, random);
            for (int y = 0; y < dy - 1; y++) {
                BlockPos column = root.up(y);
                for (int attempt = 0; attempt < 20; attempt++) {
                    BlockPos target = column.add(random.nextInt(3) - random.nextInt(3), 0,
                            random.nextInt(3) - random.nextInt(3));
                    if (rootReplaceable(plan.get(target))) {
                        plan.set(target, FFDSulfurContent.SULFUR.getDefaultState());
                    }
                }
            }
            if (air(plan.get(root)) && solid(plan.get(root.up()))) {
                plan.set(root, FFDSulfurContent.SULFUR.getDefaultState());
            }
            return;
        }
    }

    public static boolean springSpace(FeaturePlan plan, BlockPos opening) {
        for (int height = 1; height <= 5; height++) {
            if (!air(plan.get(opening.up(height)))) return false;
        }
        for (EnumFacing direction : EnumFacing.Plane.HORIZONTAL) {
            BlockPos corner = opening.offset(direction, 8);
            if (air(plan.get(corner.down(2))) || !air(plan.get(corner.up(2)))) return false;
        }
        return true;
    }

    public void placeSpringTemplate(FeaturePlan plan, BlockPos center, Random random) {
        int weight = random.nextInt(315);
        int size = weight < 200 ? 0 : weight < 290 ? 1 : weight < 310 ? 2 : 3;
        IBlockState tuff = stones.tuff();
        if (tuff == null) tuff = Blocks.STONE.getDefaultState();
        int radius = 7 + size;
        for (int attempt = 0; attempt < TUFF_ATTEMPTS[size]; attempt++) {
            BlockPos pos = center.add(triangle(random, radius), triangle(random, 3), triangle(random, radius));
            for (int step = 0; step <= 4; step++) {
                BlockPos target = pos.down(step);
                if (solid(plan.get(target))) {
                    plan.set(target, tuff);
                    break;
                }
            }
        }
        Template template = Springs.TEMPLATES[size][random.nextInt(SPRING_COUNTS[size])];
        Rotation rotation = FFDEnumValues.rotation(random.nextInt(FFDEnumValues.ROTATION_COUNT));
        EnumFacing negativeX = rotation.rotate(EnumFacing.WEST);
        EnumFacing negativeZ = rotation.rotate(EnumFacing.NORTH);
        BlockPos origin = center.down(7).offset(negativeX, template.getSize().getX() / 2)
                .offset(negativeZ, template.getSize().getZ() / 2);
        PlacementSettings placement = new PlacementSettings().setRotation(rotation);
        for (Template.BlockInfo block : FFDJigsawPlacement.blocks(template)) {
            BlockPos pos = origin.add(Template.transformedBlockPos(placement, block.pos));
            plan.set(pos, block.blockState.withRotation(rotation));
        }
    }

    public void placePools(FeaturePlan plan, int chunkX, int chunkZ, Random random) {
        for (int attempt = 0; attempt < 256; attempt++) {
            BlockPos pos = randomPosition(chunkX, chunkZ, random);
            if (!solid(plan.get(pos))) continue;
            BlockPos floor = null;
            for (int step = 1; step <= 32; step++) {
                BlockPos opening = pos.up(step);
                if (air(plan.get(opening))) {
                    floor = opening.down();
                    break;
                }
            }
            if (floor == null || !isSulfurFloor(plan, floor)) {
                continue;
            }
            if (placePool(plan, floor, random)) {
                for (int step = 0; step <= 4; step++) {
                    BlockPos bottom = floor.down(step);
                    if (solid(plan.get(bottom)) && water(plan.get(bottom.up()))) {
                        if (FFDConfig.isContentEnabled("potent_sulfur")) plan.set(bottom, FFDSulfurContent.POTENT_SULFUR.getDefaultState()
                                .withProperty(BlockPotentSulfur.STATE, SulfurState.WET));
                        break;
                    }
                }
            }
        }
    }

    public boolean isSulfurFloor(FeaturePlan plan, BlockPos floor) {
        if (plan.access.getBiome(floor.getX(), floor.getY(), floor.getZ()) != FFDVerticalBiome.SULFUR_CAVES) {
            return false;
        }
        IBlockState state = plan.get(floor);
        if (state.getBlock() == FFDSulfurContent.SULFUR) {
            return true;
        }
        if (state.getBlock() != Blocks.STONE && !stones.isDeepBase(state)) {
            return false;
        }
        double band = worldgenData.sampleNoise("minecraft:sulfur_cave_gradient", floor.getX(), floor.getY(), floor.getZ());
        return band >= 0.0D && band <= 0.4F;
    }

    public boolean placePool(FeaturePlan plan, BlockPos center, Random random) {
        if (center.getY() <= MIN_Y + 4 || center.getY() + 3 > MAX_Y) return false;
        BlockPos origin = center.add(-8, -4, -8);
        boolean[] cavity = new boolean[16 * 16 * 8];
        int blobs = 4 + random.nextInt(4);
        for (int blob = 0; blob < blobs; blob++) {
            double width = 3 + random.nextDouble() * 6;
            double height = 2 + random.nextDouble() * 4;
            double depth = 3 + random.nextDouble() * 6;
            double cx = 1 + width / 2 + random.nextDouble() * (14 - width);
            double cy = 2 + height / 2 + random.nextDouble() * (4 - height);
            double cz = 1 + depth / 2 + random.nextDouble() * (14 - depth);
            for (int x = 1; x < 15; x++) {
                double nx = (x - cx) / (width / 2);
                for (int z = 1; z < 15; z++) {
                    double nz = (z - cz) / (depth / 2);
                    for (int y = 1; y < 7; y++) {
                        double ny = (y - cy) / (height / 2);
                        if (nx * nx + ny * ny + nz * nz < 1) cavity[index(x, y, z)] = true;
                    }
                }
            }
        }
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                for (int y = 0; y < 8; y++) {
                    if (!boundary(cavity, x, y, z)) continue;
                    IBlockState state = plan.get(origin.add(x, y, z));
                    if (state.getBlock() == FFDSulfurContent.SULFUR_SPIKE
                            || y >= 4 && state.getMaterial().isLiquid()
                            || y < 4 && !solid(state) && state != WATER) return false;
                }
            }
        }
        for (int x = 1; x < 15; x++) {
            for (int z = 1; z < 15; z++) {
                for (int y = 1; y < 7; y++) {
                    if (cavity[index(x, y, z)]) plan.set(origin.add(x, y, z), y < 4 ? WATER : AIR);
                }
            }
        }
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                for (int y = 0; y < 8; y++) {
                    if (!boundary(cavity, x, y, z) || y >= 4 && random.nextInt(2) == 0) continue;
                    BlockPos pos = origin.add(x, y, z);
                    IBlockState state = plan.get(pos);
                    if (solid(state) && state.getMaterial() != Material.WOOD
                            && state.getMaterial() != Material.LEAVES) {
                        plan.set(pos, FFDSulfurContent.SULFUR.getDefaultState());
                    }
                }
            }
        }
        return true;
    }

    public boolean rootReplaceable(IBlockState state) {
        Block block = state.getBlock();
        return block == Blocks.STONE || stones.isDeepBase(state)
                || block == Blocks.DIRT || block == Blocks.GRASS || block == Blocks.SAND
                || block == Blocks.GRAVEL || block == Blocks.CLAY || block == Blocks.HARDENED_CLAY
                || block == Blocks.STAINED_HARDENED_CLAY || block == Blocks.SNOW
                || block == FFDSulfurContent.SULFUR || block == FFDSulfurContent.CINNABAR;
    }

    public static BlockPos randomPosition(int chunkX, int chunkZ, Random random) {
        int x = (chunkX << 4) + random.nextInt(16);
        int z = (chunkZ << 4) + random.nextInt(16);
        int y = MIN_Y + random.nextInt(FEATURE_MAX_Y - MIN_Y + 1);
        return new BlockPos(x, y, z);
    }

    public static int triangle(Random random, int radius) {
        return random.nextInt(radius + 1) - random.nextInt(radius + 1);
    }

    public static int index(int x, int y, int z) {
        return (x * 16 + z) * 8 + y;
    }

    public static boolean boundary(boolean[] cavity, int x, int y, int z) {
        return !cavity[index(x, y, z)]
                && (x > 0 && cavity[index(x - 1, y, z)]
                || x < 15 && cavity[index(x + 1, y, z)]
                || z > 0 && cavity[index(x, y, z - 1)]
                || z < 15 && cavity[index(x, y, z + 1)]
                || y > 0 && cavity[index(x, y - 1, z)]
                || y < 7 && cavity[index(x, y + 1, z)]);
    }

    public static boolean air(IBlockState state) {
        return state.getMaterial() == Material.AIR;
    }

    public static boolean solid(IBlockState state) {
        return state.getMaterial().isSolid();
    }

    public static boolean water(IBlockState state) {
        return state == WATER || WaterloggedBlockApi.isWaterlogged(state);
    }

    public static boolean replaceable(IBlockState state) {
        Block block = state.getBlock();
        return block != Blocks.BEDROCK && block != Blocks.MOB_SPAWNER && block != Blocks.CHEST
                && block != Blocks.END_PORTAL_FRAME && block != FFDBlocks.REINFORCED_DEEPSLATE;
    }

    private static final class DecorationRandom extends Random {
        private static final long serialVersionUID = 1L;
        private final FFDXoroshiroRandom source;

        private DecorationRandom(long seed) {
            super(0L);
            source = new FFDXoroshiroRandom(seed);
        }

        @Override
        protected int next(int bits) {
            return (int) (source.nextLong() >>> (64 - bits));
        }
    }

    private static final class FeaturePlan {
        private final WorldGenVerticalCaveBiomes.Access access;
        private final Long2ObjectOpenHashMap<IBlockState> changes = new Long2ObjectOpenHashMap<>();

        private FeaturePlan(WorldGenVerticalCaveBiomes.Access access) {
            this.access = access;
        }

        public IBlockState get(BlockPos pos) {
            if (pos.getY() < MIN_Y || pos.getY() > MAX_Y) return AIR;
            IBlockState changed = changes.get(pos.toLong());
            return changed == null ? access.getPlanningState(pos.getX(), pos.getY(), pos.getZ()) : changed;
        }

        public void set(BlockPos pos, IBlockState state) {
            if (pos.getY() >= MIN_Y && pos.getY() <= MAX_Y && replaceable(get(pos))) {
                changes.put(pos.toLong(), state);
            }
        }

        public void apply() {
            for (Long2ObjectMap.Entry<IBlockState> entry : changes.long2ObjectEntrySet()) {
                BlockPos pos = BlockPos.fromLong(entry.getLongKey());
                IBlockState state = entry.getValue();
                access.setState(pos.getX(), pos.getY(), pos.getZ(), state);
                if (state.getMaterial() == Material.WATER || WaterloggedBlockApi.isWaterlogged(state)) {
                    access.markFluidUpdate(pos.getX(), pos.getY(), pos.getZ());
                }
            }
        }
    }

    private static final class Springs {
        private static final Template[][] TEMPLATES = load();

        public static Template[][] load() {
            Template[][] result = new Template[SPRING_COUNTS.length][];
            for (int size = 0; size < result.length; size++) {
                result[size] = new Template[SPRING_COUNTS[size]];
                for (int variant = 0; variant < SPRING_COUNTS[size]; variant++) {
                    ResourceLocation id = new ResourceLocation("farmers_future_delight",
                            "spring/sulfur_spring_" + SPRING_SIZES[size] + "_" + (variant + 1));
                    result[size][variant] = FFDJigsawPlacement.readBundledTemplate(id);
                }
            }
            return result;
        }
    }
}
