package xy177.farmersfuturedelight.common.worldgen;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import net.minecraft.block.BlockSand;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.gen.feature.WorldGenDesertWells;
import net.minecraft.world.gen.structure.ComponentScatteredFeaturePieces.DesertPyramid;
import net.minecraft.world.gen.structure.StructureBoundingBox;
import net.minecraft.world.gen.structure.template.PlacementSettings;
import net.minecraft.world.gen.structure.template.Template;
import net.minecraft.world.storage.loot.LootTableList;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.registry.FFDBlocks;
import xy177.farmersfuturedelight.common.tile.TileEntityBrushable;
import xy177.farmersfuturedelight.core.FFDHeightHooks;

public final class FFDArchaeology {
    public static final ResourceLocation DESERT_WELL_LOOT = new ResourceLocation(FarmerFutureDelight.MODID,
            "archaeology/desert_well");
    public static final ResourceLocation DESERT_PYRAMID_LOOT = new ResourceLocation(FarmerFutureDelight.MODID,
            "archaeology/desert_pyramid");
    public static final ResourceLocation COLD_OCEAN_RUIN_LOOT = new ResourceLocation(FarmerFutureDelight.MODID,
            "archaeology/ocean_ruin_cold");
    public static final ResourceLocation WARM_OCEAN_RUIN_LOOT = new ResourceLocation(FarmerFutureDelight.MODID,
            "archaeology/ocean_ruin_warm");
    public static final ResourceLocation TRAIL_RUINS_COMMON_LOOT = new ResourceLocation("minecraft:archaeology/trail_ruins_common");
    public static final ResourceLocation TRAIL_RUINS_RARE_LOOT = new ResourceLocation("minecraft:archaeology/trail_ruins_rare");
    private static final ResourceLocation DESERT_WELL_TEMPLATE = new ResourceLocation(FarmerFutureDelight.MODID,
            "desert_well/well");
    private static final BlockPos[] WELL_FLOOR = {BlockPos.ORIGIN, new BlockPos(-1, 0, 0),
            new BlockPos(0, 0, 1), new BlockPos(1, 0, 0), new BlockPos(0, 0, -1)};

    private FFDArchaeology() {
    }

    public static void registerLootTables() {
        LootTableList.register(DESERT_WELL_LOOT);
        LootTableList.register(DESERT_PYRAMID_LOOT);
        LootTableList.register(COLD_OCEAN_RUIN_LOOT);
        LootTableList.register(WARM_OCEAN_RUIN_LOOT);
        LootTableList.register(TRAIL_RUINS_COMMON_LOOT);
        LootTableList.register(TRAIL_RUINS_RARE_LOOT);
    }

    public static boolean generateDesertWell(WorldGenDesertWells legacy, World world, Random decorationRandom,
                                            BlockPos position) {
        if (!(world instanceof WorldServer) || world.provider.getDimension() != 0
                || !xy177.farmersfuturedelight.common.FFDConfig.isCategoryEnabled("trails_and_tales.generation")
                || !xy177.farmersfuturedelight.common.FFDConfig.isContentEnabled("suspicious_sand")) {
            return legacy.generate(world, decorationRandom, position);
        }
        int minY = FFDHeightHooks.minY(world);
        while (position.getY() > minY + 2 && world.isAirBlock(position)) position = position.down();
        IBlockState surface = world.getBlockState(position);
        if (surface.getBlock() != Blocks.SAND || surface.getValue(BlockSand.VARIANT) != BlockSand.EnumType.SAND) {
            return false;
        }
        for (BlockPos foundation : BlockPos.getAllInBox(position.add(-2, -2, -2), position.add(2, -1, 2))) {
            if (world.isAirBlock(foundation)) return false;
        }

        Template template = FFDJigsawPlacement.readTemplate(world.getSaveHandler().getStructureTemplateManager(),
                DESERT_WELL_TEMPLATE);
        template.addBlocksToWorld(world, position.add(-2, -2, -2), new PlacementSettings().setIgnoreEntities(true), 2);
        Random wellRandom = new Random(world.getSeed() ^ position.toLong());
        for (int depth = 1; depth <= 2; ++depth) {
            BlockPos buried = position.add(WELL_FLOOR[wellRandom.nextInt(WELL_FLOOR.length)]).down(depth);
            setBuriedLoot(world, buried, FFDBlocks.SUSPICIOUS_SAND.getDefaultState(), DESERT_WELL_LOOT, wellRandom.nextLong());
        }
        return true;
    }

    public static boolean addPyramidExcavation(boolean generated, DesertPyramid pyramid, World world,
                                                StructureBoundingBox clip) {
        if (!generated || !(world instanceof WorldServer) || world.provider.getDimension() != 0
                || !xy177.farmersfuturedelight.common.FFDConfig.isCategoryEnabled("trails_and_tales.generation")
                || !xy177.farmersfuturedelight.common.FFDConfig.isContentEnabled("suspicious_sand")) return generated;
        EnumFacing facing = pyramid.getCoordBaseMode();
        if (facing == null || facing.getAxis().isVertical()) return true;
        StructureBoundingBox bounds = pyramid.getBoundingBox();
        BlockPos origin = new BlockPos(bounds.minX, bounds.minY, bounds.minZ);
        Random digRandom = new Random(world.getSeed() ^ origin.toLong() ^ 0xB84A3C06L);
        int tower = digRandom.nextBoolean() ? 2 : 18;
        BlockPos cap = pyramidPosition(bounds, facing, tower, 2);
        if (!clip.intersectsWith(cap.getX() - 1, cap.getZ() - 1, cap.getX() + 1, cap.getZ() + 1)) return true;

        List<BlockPos> deposits = new ArrayList<>(9);
        for (BlockPos position : BlockPos.getAllInBox(cap.add(-1, -3, -1), cap.add(1, -3, 1))) {
            deposits.add(position);
        }
        Collections.shuffle(deposits, digRandom);
        int count = 5 + digRandom.nextInt(3);
        IBlockState sand = Blocks.SAND.getDefaultState();
        IBlockState suspicious = FFDBlocks.SUSPICIOUS_SAND.getDefaultState();
        IBlockState air = Blocks.AIR.getDefaultState();
        for (int index = 0; index < deposits.size(); ++index) {
            BlockPos position = deposits.get(index);
            long seed = digRandom.nextLong();
            if (!clip.isVecInside(position)) continue;
            if (index < count) setBuriedLoot(world, position, suspicious, DESERT_PYRAMID_LOOT, seed);
            else world.setBlockState(position, sand, 2);
            boolean underEntrance = position.equals(cap.down(3));
            world.setBlockState(position.up(), underEntrance ? sand : air, 2);
            world.setBlockState(position.up(2), underEntrance ? sand : air, 2);
        }
        if (clip.isVecInside(cap)) setBuriedLoot(world, cap, suspicious, DESERT_PYRAMID_LOOT, digRandom.nextLong());
        return true;
    }

    public static BlockPos pyramidPosition(StructureBoundingBox bounds, EnumFacing facing, int width, int depth) {
        switch (facing) {
            case NORTH: return new BlockPos(bounds.minX + width, bounds.minY, bounds.maxZ - depth);
            case WEST: return new BlockPos(bounds.maxX - depth, bounds.minY, bounds.minZ + width);
            case EAST: return new BlockPos(bounds.minX + depth, bounds.minY, bounds.minZ + width);
            default: return new BlockPos(bounds.minX + width, bounds.minY, bounds.minZ + depth);
        }
    }

    static void setBuriedLoot(World world, BlockPos position, IBlockState state, ResourceLocation table, long seed) {
        if (world.setBlockState(position, state, 2)) {
            TileEntity tile = world.getTileEntity(position);
            if (tile instanceof TileEntityBrushable) ((TileEntityBrushable) tile).setLootTable(table, seed);
        }
    }
}
