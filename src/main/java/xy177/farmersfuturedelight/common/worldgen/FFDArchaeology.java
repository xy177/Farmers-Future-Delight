package xy177.farmersfuturedelight.common.worldgen;

import net.minecraft.block.BlockSand;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.gen.feature.WorldGenDesertWells;
import net.minecraft.world.gen.structure.ComponentScatteredFeaturePieces.DesertPyramid;
import net.minecraft.world.gen.structure.StructureBoundingBox;
import net.minecraft.world.gen.structure.template.BlockRotationProcessor;
import net.minecraft.world.gen.structure.template.PlacementSettings;
import net.minecraft.world.gen.structure.template.Template;
import net.minecraft.world.storage.loot.LootTableList;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.FFDConfig;
import xy177.farmersfuturedelight.common.registry.FFDBlocks;
import xy177.farmersfuturedelight.common.tile.TileEntityBrushable;
import xy177.farmersfuturedelight.core.FFDHeightHooks;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Random;
import java.util.function.BiConsumer;
import java.util.function.LongSupplier;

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

    private static boolean enabled(World world) {
        return world instanceof WorldServer && world.provider.getDimension() == 0
            && FFDConfig.isCategoryEnabled("trails_and_tales.generation")
            && FFDConfig.isContentEnabled("suspicious_sand");
    }

    private static Template wellTemplate(World world) {
        return FFDJigsawPlacement.readTemplate(world.getSaveHandler().getStructureTemplateManager(),
            DESERT_WELL_TEMPLATE);
    }

    /**
     * Capture on the server thread. A null result leaves the vanilla well and pyramid in charge.
     */
    @Nullable
    public static Frozen capture(WorldServer world) {
        if (!world.isCallingFromMinecraftThread()) {
            throw new IllegalStateException("Archaeology capture requires the world thread");
        }
        if (!enabled(world)) return null;
        return new Frozen(world.getSeed(), FFDHeightHooks.minY(world), wellTemplate(world),
            FFDBlocks.SUSPICIOUS_SAND.getDefaultState(), new TileEntityBrushable().writeToNBT(new NBTTagCompound()));
    }

    private static BuriedLoot liveLoot(World world) {
        return (pos, table, seed) -> setBuriedLoot(world, pos, FFDBlocks.SUSPICIOUS_SAND.getDefaultState(), table, seed);
    }

    public static boolean generateDesertWell(WorldGenDesertWells legacy, World world, Random decorationRandom,
                                             BlockPos position) {
        if (!enabled(world)) return legacy.generate(world, decorationRandom, position);
        BlockPos surface = wellSurface(world, position, FFDHeightHooks.minY(world));
        if (surface == null) return false;
        wellTemplate(world).addBlocksToWorld(world, surface.add(-2, -2, -2),
            new PlacementSettings().setIgnoreEntities(true), 2);
        buryWellLoot(surface, world.getSeed(), liveLoot(world));
        return true;
    }

    @Nullable
    private static BlockPos wellSurface(World world, BlockPos position, int minY) {
        while (position.getY() > minY + 2 && world.isAirBlock(position)) position = position.down();
        IBlockState surface = world.getBlockState(position);
        if (surface.getBlock() != Blocks.SAND || surface.getValue(BlockSand.VARIANT) != BlockSand.EnumType.SAND) {
            return null;
        }
        for (BlockPos foundation : BlockPos.getAllInBox(position.add(-2, -2, -2), position.add(2, -1, 2))) {
            if (world.isAirBlock(foundation)) return null;
        }
        return position;
    }

    private static void buryWellLoot(BlockPos position, long seed, BuriedLoot loot) {
        Random wellRandom = new Random(seed ^ position.toLong());
        for (int depth = 1; depth <= 2; ++depth) {
            BlockPos buried = position.add(WELL_FLOOR[wellRandom.nextInt(WELL_FLOOR.length)]).down(depth);
            loot.place(buried, DESERT_WELL_LOOT, wellRandom.nextLong());
        }
    }

    public static boolean addPyramidExcavation(boolean generated, DesertPyramid pyramid, World world,
                                               StructureBoundingBox clip) {
        if (generated && enabled(world)) excavate(pyramid, world, clip, world::getSeed, liveLoot(world));
        return generated;
    }

    private static void excavate(DesertPyramid pyramid, World world, StructureBoundingBox clip,
                                 LongSupplier worldSeed, BuriedLoot loot) {
        EnumFacing facing = pyramid.getCoordBaseMode();
        if (facing == null || facing.getAxis().isVertical()) return;
        StructureBoundingBox bounds = pyramid.getBoundingBox();
        BlockPos origin = new BlockPos(bounds.minX, bounds.minY, bounds.minZ);
        Random digRandom = new Random(worldSeed.getAsLong() ^ origin.toLong() ^ 0xB84A3C06L);
        int tower = digRandom.nextBoolean() ? 2 : 18;
        BlockPos cap = pyramidPosition(bounds, facing, tower, 2);
        if (!clip.intersectsWith(cap.getX() - 1, cap.getZ() - 1, cap.getX() + 1, cap.getZ() + 1)) return;

        List<BlockPos> deposits = new ArrayList<>(9);
        for (BlockPos position : BlockPos.getAllInBox(cap.add(-1, -3, -1), cap.add(1, -3, 1))) {
            deposits.add(position);
        }
        Collections.shuffle(deposits, digRandom);
        int count = 5 + digRandom.nextInt(3);
        IBlockState sand = Blocks.SAND.getDefaultState();
        IBlockState air = Blocks.AIR.getDefaultState();
        for (int index = 0; index < deposits.size(); ++index) {
            BlockPos position = deposits.get(index);
            long seed = digRandom.nextLong();
            if (!clip.isVecInside(position)) continue;
            if (index < count) loot.place(position, DESERT_PYRAMID_LOOT, seed);
            else world.setBlockState(position, sand, 2);
            boolean underEntrance = position.equals(cap.down(3));
            world.setBlockState(position.up(), underEntrance ? sand : air, 2);
            world.setBlockState(position.up(2), underEntrance ? sand : air, 2);
        }
        if (clip.isVecInside(cap)) loot.place(cap, DESERT_PYRAMID_LOOT, digRandom.nextLong());
    }

    @FunctionalInterface
    private interface BuriedLoot {
        void place(BlockPos position, ResourceLocation table, long seed);
    }

    /**
     * Shareable inputs. Each call needs its own state and notification sink in the private world.
     */
    public static final class Frozen {
        private final long seed;
        private final int minY;
        private final Template template = new Template();
        private final NBTTagCompound wellTemplateData;
        private final IBlockState suspicious;
        private final NBTTagCompound brushable;

        Frozen(long seed, int minY, Template source, IBlockState suspicious, NBTTagCompound brushable) {
            this.seed = seed;
            this.minY = minY;
            this.suspicious = suspicious;
            this.brushable = brushable.copy();
            wellTemplateData = source.writeToNBT(new NBTTagCompound()).copy();
            template.read(wellTemplateData.copy());
        }

        /**
         * Immutable dimensions of the captured well template, including any save override.
         */
        public BlockPos wellSize() {
            return template.getSize().toImmutable();
        }

        /**
         * Returns a fresh copy of the template data captured on the server thread.
         */
        public NBTTagCompound wellTemplateData() {
            return wellTemplateData.copy();
        }

        /**
         * Requires air and state queries, state writes and template notifications. Custom template
         * tiles use the private world's tile access. Buried loot goes directly to the supplied sink.
         */
        public boolean well(World privateWorld, BlockPos position, BiConsumer<BlockPos, NBTTagCompound> tile) {
            Objects.requireNonNull(tile);
            BlockPos surface = wellSurface(privateWorld, position, minY);
            if (surface == null) return false;
            BlockPos origin = surface.add(-2, -2, -2);
            PlacementSettings settings = new PlacementSettings().setIgnoreEntities(true);
            BlockRotationProcessor processor = new BlockRotationProcessor(origin, settings);
            template.addBlocksToWorld(privateWorld, origin, (level, target, block) -> {
                // Vanilla writes absolute coordinates into the selected block's tile data.
                Template.BlockInfo selected = processor.processBlock(level, target, block);
                return selected == null || selected.tileentityData == null ? selected
                    : new Template.BlockInfo(selected.pos, selected.blockState, selected.tileentityData.copy());
            }, settings, 2);
            buryWellLoot(surface, seed, loot(privateWorld, tile));
            return true;
        }

        /**
         * Call only after the base pyramid succeeded, with its adjusted bounds and the same clip.
         */
        public void pyramid(DesertPyramid piece, World privateWorld, StructureBoundingBox clip,
                            BiConsumer<BlockPos, NBTTagCompound> tile) {
            Objects.requireNonNull(tile);
            excavate(piece, privateWorld, clip, () -> seed, loot(privateWorld, tile));
        }

        private BuriedLoot loot(World world, BiConsumer<BlockPos, NBTTagCompound> tile) {
            return (pos, table, lootSeed) -> {
                if (!world.setBlockState(pos, suspicious, 2)) return;
                NBTTagCompound data = brushable.copy();
                data.setInteger("x", pos.getX());
                data.setInteger("y", pos.getY());
                data.setInteger("z", pos.getZ());
                data.setString("LootTable", table.toString());
                data.setLong("LootTableSeed", lootSeed);
                tile.accept(pos, data);
            };
        }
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
