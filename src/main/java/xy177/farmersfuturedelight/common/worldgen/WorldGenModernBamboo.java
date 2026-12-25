package xy177.farmersfuturedelight.common.worldgen;

import net.minecraft.block.Block;
import net.minecraft.block.BlockDirt;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;
import xy177.farmersfuturedelight.common.block.BlockBamboo;
import xy177.farmersfuturedelight.common.registry.FFDBiomes;
import xy177.farmersfuturedelight.common.registry.FFDBlocks;
import xy177.farmersfuturedelight.common.registry.FFDItems;
import xy177.farmersfuturedelight.common.world.biome.FFDModernBiomeProvider;
import xy177.farmersfuturedelight.common.world.noise.FFDSimplexNoise;

import java.util.Random;

public final class WorldGenModernBamboo {
    private static final FFDSimplexNoise COUNT_NOISE =
            new FFDSimplexNoise(new Random(2345L));

    private WorldGenModernBamboo() {
    }

    public static void generate(World world, int chunkX, int chunkZ) {
        if (!(world.getBiomeProvider() instanceof FFDModernBiomeProvider) || !FFDItems.isBambooEnabled()) return;
        Block bamboo = FFDItems.effectiveBlock(FFDBlocks.BAMBOO);
        if (bamboo == null) return;
        SurfacePlantAccess area = new SurfacePlantAccess(world);
        Palette palette = new Palette(bamboo);
        generate(area, world.getSeed(), chunkX, chunkZ, palette,
                (pos, state) -> area.set(pos, state, 2),
                (base, height) -> placeColumn(area, base, palette, height, (pos, state) -> area.set(pos, state, 2)));
    }

    static int attempts(int chunkX, int chunkZ) {
        double noise = COUNT_NOISE.sample((chunkX << 4) / 80.0D, (chunkZ << 4) / 80.0D);
        return Math.max(0, MathHelper.ceil((noise + 0.3D) * 160.0D));
    }

    static void generate(SurfacePlantAccess area, long seed, int chunkX, int chunkZ, Palette palette,
                         Placement soil, ColumnPlacement columns) {
        int originX = chunkX << 4, originZ = chunkZ << 4;
        int attempts = attempts(chunkX, chunkZ);
        Random random = new Random(seed ^ ((long) chunkX * 341873128712L) ^ ((long) chunkZ * 132897987541L));
        for (int attempt = 0; attempt < attempts; attempt++) {
            int x = originX + random.nextInt(16);
            int z = originZ + random.nextInt(16);
            BlockPos base = findBase(area, x, z);
            if (base == null || area.biome(base) != FFDBiomes.BAMBOO_JUNGLE
                    || area.lushCaves(base) || !area.canPlaceBamboo(palette.block, base)) continue;
            int height = 5 + random.nextInt(12);
            if (random.nextFloat() < 0.2F) placePodzolPatch(area, base, random, soil);
            columns.place(base, height);
        }
    }

    private static BlockPos findBase(SurfacePlantAccess area, int x, int z) {
        BlockPos base = new BlockPos(x, area.height(x, z), z);
        if (!area.air(base) || !BlockBamboo.supportsBamboo(area.state(base.down()))) return null;
        return base;
    }

    private static void placePodzolPatch(SurfacePlantAccess area, BlockPos center, Random random, Placement place) {
        int radius = 1 + random.nextInt(4);
        for (int x = center.getX() - radius; x <= center.getX() + radius; x++) {
            for (int z = center.getZ() - radius; z <= center.getZ() + radius; z++) {
                int offsetX = x - center.getX(), offsetZ = z - center.getZ();
                if (offsetX * offsetX + offsetZ * offsetZ > radius * radius) continue;
                BlockPos ground = new BlockPos(x, area.height(x, z) - 1, z);
                if (isPodzolReplaceable(area.state(ground))) {
                    place.set(ground, Blocks.DIRT.getDefaultState().withProperty(BlockDirt.VARIANT, BlockDirt.DirtType.PODZOL));
                }
            }
        }
    }

    private static boolean isPodzolReplaceable(IBlockState state) {
        Block block = state.getBlock();
        if (block == Blocks.GRASS || block == Blocks.DIRT || block == Blocks.MYCELIUM) return true;
        FFDLushCaveBlockProvider provider = FFDLushCaveBlockProvider.get();
        return provider.isMossBlock(state) || provider.isRootedDirt(state);
    }

    static void placeColumn(SurfacePlantAccess area, BlockPos base, Palette palette, int height, Placement place) {
        int placed = 0;
        BlockPos top = base;
        for (; placed < height && area.air(top); placed++, top = top.up()) place.set(top, palette.body);
        if (placed >= 3) {
            place.set(top, palette.tip);
            place.set(top.down(), palette.upper);
            place.set(top.down(2), palette.lower);
        }
    }

    static final class Palette {
        final Block block;
        final IBlockState body, tip, upper, lower;

        Palette(Block block) {
            this.block = block;
            body = bambooState(block, "none", 0);
            tip = bambooState(block, "large", 1);
            upper = bambooState(block, "large", 0);
            lower = bambooState(block, "small", 0);
        }
    }

    @FunctionalInterface
    interface Placement { void set(BlockPos pos, IBlockState state); }

    @FunctionalInterface
    interface ColumnPlacement { void place(BlockPos base, int height); }

    static boolean generateForStructure(World world, BlockPos origin, Random random) {
        Block bamboo = FFDItems.effectiveBlock(FFDBlocks.BAMBOO);
        return bamboo != null && generateForStructure(new SurfacePlantAccess(world), origin, random, new Palette(bamboo));
    }

    static boolean generateForStructure(SurfacePlantAccess area, BlockPos origin, Random random, Palette bamboo) {
        if (!area.air(origin) || !area.canPlaceBamboo(bamboo.block, origin)) return false;
        placeColumn(area, origin, bamboo, 5 + random.nextInt(12), (pos, state) -> area.set(pos, state, 2));
        return area.state(origin).getBlock() == bamboo.block;
    }

    public static IBlockState bambooState(Block bamboo, String leaves, int stage) {
        IBlockState state = bamboo.getDefaultState();
        for (IProperty<?> property : state.getPropertyKeys()) {
            if ("age".equals(property.getName())) {
                state = withProperty(state, property, "1");
            } else if ("leaves".equals(property.getName())) {
                state = withProperty(state, property, leaves);
            } else if ("stage".equals(property.getName())) {
                state = withProperty(state, property, Integer.toString(stage));
            }
        }
        return state;
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    public static IBlockState withProperty(IBlockState state, IProperty property, String value) {
        for (Object allowed : property.getAllowedValues()) {
            if (value.equals(property.getName((Comparable) allowed))) {
                return state.withProperty(property, (Comparable) allowed);
            }
        }
        return state;
    }
}
