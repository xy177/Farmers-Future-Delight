package xy177.farmersfuturedelight.common.worldgen;

import net.minecraft.block.Block;
import net.minecraft.block.BlockVine;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.Mirror;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.WorldType;
import net.minecraft.world.biome.Biome;
import net.minecraftforge.fluids.Fluid;
import xy177.farmersfuturedelight.api.IWaterloggableBlock;
import xy177.farmersfuturedelight.api.WaterloggedBlockApi;
import xy177.farmersfuturedelight.common.block.BlockGlowLichen;
import xy177.farmersfuturedelight.common.block.BlockSculkVein;
import xy177.farmersfuturedelight.common.block.WaterloggedPlantFluid;
import xy177.farmersfuturedelight.common.fluid.FFDFluidloggedData;
import xy177.farmersfuturedelight.common.fluid.FFDStoredFluidStates;
import xy177.farmersfuturedelight.common.item.FFDTreasureMaps;
import xy177.farmersfuturedelight.common.world.biome.FFDVerticalBiome;
import xy177.farmersfuturedelight.common.world.modern.ModernGenerationBridge.Height;

import javax.annotation.Nonnull;
import java.util.Objects;
import java.util.Random;

public final class FFDFeature {
    public static final String TILE = "farmers_future_delight:template_tile";
    public static final String NOTIFY = "farmers_future_delight:template_notify";
    public static final String ENTITY = "farmers_future_delight:template_entity";
    /**
     * Fluid names a source. Stored is an exact Block.getStateId, or -1 to remove the attachment.
     */
    public static final String FLUID = "farmers_future_delight:contained_fluid";
    public static final String TICK = "farmers_future_delight:fluid_tick";
    public static final String BLOCK_TICK = "farmers_future_delight:block_tick";
    public static final String BEES = "farmers_future_delight:bees";
    public static final String TREASURE = "farmers_future_delight:treasure";
    private static final EnumFacing[] HORIZONTAL = EnumFacing.Plane.HORIZONTAL.facings();

    public enum SupportKind { GLOW_LICHEN, VINE, SCULK_VEIN }

    private FFDFeature() {}

    public static Random worldGeneratorRandom(long seed, int chunkX, int chunkZ) {
        Random random = new Random(seed);
        long seedX = random.nextLong() >> 3;
        long seedZ = random.nextLong() >> 3;
        random.setSeed((seedX * chunkX + seedZ * chunkZ) ^ seed);
        return random;
    }

    static void emitEffect(ObjectPlan target, int ordinal, String type, int x, int y, int z,
                           IBlockState expected, NBTTagCompound data) {
        byte code = FFDEffectIds.code(type);
        if (code == 0) target.effect(ordinal, type, x, y, z, expected, data);
        else target.effect(ordinal, code, x, y, z, expected, data);
    }

    static boolean heightMatch(Height kind, IBlockState state) {
        Material material = state.getMaterial();
        if (kind == Height.WORLD_SURFACE || kind == Height.WORLD_SURFACE_WG) return material != Material.AIR;
        boolean solid = material.blocksMovement();
        if (kind == Height.OCEAN_FLOOR || kind == Height.OCEAN_FLOOR_WG) return solid;
        if (kind == Height.MOTION_BLOCKING_NO_LEAVES && material == Material.LEAVES) return false;
        return solid || material.isLiquid() || state.getBlock() instanceof IWaterloggableBlock
                && ((IWaterloggableBlock) state.getBlock()).isWaterloggedState(state);
    }

    /**
     * Recheck a generated attachment in the server's post-processing region. The
     * caller owns the surrounding loaded chunks and has not published this column.
     */
    public static void updateSupport(WorldServer world, BlockPos pos, IBlockState state, boolean lushVines) {
        if (!world.isCallingFromMinecraftThread())
            throw new IllegalStateException("Support correction requires the world thread");
        if (world.getBlockState(pos) != state) throw new IllegalArgumentException("Changed generated support host");
        IBlockState next = supportState(world, pos, state, lushVines);
        if (next == state) return;
        IBlockState stored = FFDStoredFluidStates.get(world, pos, state);
        Fluid fluid = WaterloggedBlockApi.isWaterlogged(world, pos, state)
            ? WaterloggedBlockApi.getContainedFluid(world, pos, state) : null;
        boolean removed = next.getBlock() == Blocks.AIR;
        if (removed && fluid != null) {
            next = WaterloggedBlockApi.restoredFluidState(WaterloggedBlockApi.getReplacementState(world, pos, state));
        }
        // The initial chunk packet has not been sent. Suppress observers and
        // ordinary neighbor updates, including the generated waterlogging add callback.
        boolean changed;
        try (WaterloggedPlantFluid.WorldgenScope ignored = WaterloggedPlantFluid.enterWorldgen()) {
            changed = world.setBlockState(pos, next, 16);
        }
        if (!changed) return;
        if (removed) {
            FFDFluidloggedData.removeLocal(world, pos);
            FFDStoredFluidStates.remove(world, pos);
        }
        IBlockState current = world.getBlockState(pos);
        if (!removed && current == next && stored != null && next.getBlock() != state.getBlock()) {
            // A glow lichen or sculk vein face mask can change its registered block.
            // The ordinary host-change hook invalidates stored fluid on that change.
            FFDStoredFluidStates.put(world.getChunkFromBlockCoords(pos), pos, stored);
            world.checkLight(pos);
        }
        Block block = current.getBlock();
        if (removed) {
            fluid = WaterloggedBlockApi.getFluidForBlock(block);
        } else if (current != next || fluid == null) {
            return;
        }
        if (fluid != null && block != state.getBlock() && !world.isUpdateScheduled(pos, block)) {
            world.scheduleBlockUpdate(pos, block, WaterloggedBlockApi.fluidTickRate(world, fluid), 0);
        }
    }

    @FunctionalInterface
    public interface Extensions {
        void component(Editor area, int index, NBTTagCompound component);
        default boolean canPlace(Editor area, BlockPos pos, IBlockState state) {
            throw new IllegalArgumentException("Unregistered plant " + state.getBlock().getRegistryName() + " at " + pos);
        }
    }

    public abstract static class Plan {
        private int effects;

        public abstract ObjectPlan atomic(int ordinal);
        public abstract ObjectPlan compose(int ordinal);
        public final int nextEffect() { return effects++; }
    }

    private static IBlockState supportState(WorldServer world, BlockPos pos, IBlockState state, boolean lushVines) {
        if (state.getBlock() == Blocks.VINE) {
            if (!lushVines) return state;
            IBlockState next = state;
            IBlockState above = world.getBlockState(pos.up());
            for (EnumFacing face : HORIZONTAL) {
                if (state.getValue(BlockVine.getPropertyFor(face))
                    && !MapGenLushCaves.isClassicVineSupport(world, pos.offset(face), face.getOpposite())
                    && !(above.getBlock() == Blocks.VINE && above.getValue(BlockVine.getPropertyFor(face)))) {
                    next = next.withProperty(BlockVine.getPropertyFor(face), false);
                }
            }
            return BlockVine.getNumGrownFaces(next) == 0 ? Blocks.AIR.getDefaultState() : next;
        }
        boolean glow = BlockGlowLichen.isGlowLichen(state);
        if (!glow && !(state.getBlock() instanceof BlockSculkVein)) return state;
        int oldMask = glow ? BlockGlowLichen.getFaceMask(state) : BlockSculkVein.mask(state);
        int validMask = BlockSculkVein.supportedMask(world, pos, oldMask);
        if (validMask == 0) return Blocks.AIR.getDefaultState();
        if (validMask == oldMask) return state;
        return glow ? BlockGlowLichen.stateFor(validMask, BlockGlowLichen.isWaterlogged(state))
            : BlockSculkVein.stateFor(validMask, WaterloggedBlockApi.isWaterlogged(world, pos, state));
    }

    public static NBTTagCompound notification(Block block, boolean markTileDirty) {
        return notification(block, markTileDirty ? FFDNotification.MARK_TILE_DIRTY : 0);
    }

    public static NBTTagCompound notification(Block block, int flags) {
        NBTTagCompound data = new NBTTagCompound();
        writeNotificationBlock(data, block, flags);
        return data;
    }

    /**
     * Private generation payload, valid only with the same block registry mapping.
     */
    public static void writeNotificationBlock(NBTTagCompound data, Block block) {
        writeNotificationBlock(data, block, 0);
    }

    private static void writeNotificationBlock(NBTTagCompound data, Block block, int flags) {
        int id = Block.getIdFromBlock(Objects.requireNonNull(block, "block"));
        if (id < 0 || Block.REGISTRY.getObjectById(id) != block)
            throw new IllegalArgumentException("Unregistered notification block " + block);
        FFDNotification.write(data, id, flags);
    }

    public static Block readNotificationBlock(NBTTagCompound data) {
        if (data.hasKey("Block", 8)) {
            if (FFDNotification.compact(data)) throw new IllegalArgumentException("Duplicate notification block");
            ResourceLocation name = new ResourceLocation(data.getString("Block"));
            Block block = Block.REGISTRY.getObject(name);
            if (!Block.REGISTRY.containsKey(name) || block == null
                || !name.equals(Block.REGISTRY.getNameForObject(block))
                || !name.equals(block.getRegistryName())) {
                throw new IllegalArgumentException("Unknown notification block " + name);
            }
            return block;
        }
        int id = FFDNotification.blockId(data);
        Block block = id < 0 ? null : Block.REGISTRY.getObjectById(id);
        if (block == null || Block.getIdFromBlock(block) != id)
            throw new IllegalArgumentException("Unknown notification block ID " + id);
        return block;
    }

    public static void applyNotification(WorldServer world, BlockPos pos, NBTTagCompound payload) {
        if (!world.isCallingFromMinecraftThread()) throw new IllegalStateException("Template notification requires the world thread");
        Block block = readNotificationBlock(payload);
        int flags = FFDNotification.flags(payload);
        if ((flags & FFDNotification.ADDED) != 0) {
            IBlockState state = world.getBlockState(pos);
            if (state.getBlock() == block) block.onBlockAdded(world, pos, state);
            return;
        }
        if ((flags & FFDNotification.OBSERVERS_ONLY) != 0) {
            world.updateObservingBlocksAt(pos, block);
            return;
        }
        if ((flags & FFDNotification.BLOCK_UPDATE) != 0) {
            IBlockState state = world.getBlockState(pos);
            if (state.getBlock() == block) world.notifyBlockUpdate(pos, state, state, 2);
            return;
        }
        if ((flags & FFDNotification.TRIAL) != 0) TrialTemplatePlacement.notifyPlaced(world, pos, block);
        else world.notifyNeighborsRespectDebug(pos, block, (flags & FFDNotification.OBSERVERS) != 0);
        if ((flags & FFDNotification.COMPARATOR) != 0)
            world.updateComparatorOutputLevel(pos, world.getBlockState(pos).getBlock());
        if ((flags & FFDNotification.MARK_TILE_DIRTY) != 0) {
            TileEntity tile = world.getTileEntity(pos);
            if (tile != null) tile.markDirty();
        }
    }

    public static void applyTile(World world, BlockPos pos, IBlockState expected, TileEntity tile, NBTTagCompound payload) {
        if (world.isRemote || world instanceof WorldServer && !((WorldServer) world).isCallingFromMinecraftThread()
                || tile.getWorld() != world || !pos.equals(tile.getPos())) {
            throw new IllegalStateException("Mismatched structure tile");
        }
        NBTTagCompound tag = payload.getCompoundTag("Data").copy();
        boolean vanillaTemplate = payload.getBoolean("VanillaTemplate");
        ResourceLocation id = TileEntity.getKey(tile.getClass());
        if (payload.hasKey("TileSteps", 9)) {
            tag = FFDStructureProcessors.applyTileSteps(world, tag, payload.getTagList("TileSteps", 10));
        } else if (!vanillaTemplate && id != null && !id.toString().equals(tag.getString("id"))) {
            tag = FFDStructureBlockStates.tileData(world, expected, tag);
            if (tag == null) throw new IllegalStateException("Unsupported structure tile");
        }
        tag.setInteger("x", pos.getX());
        tag.setInteger("y", pos.getY());
        tag.setInteger("z", pos.getZ());
        tile.readFromNBT(tag);
        if (payload.hasKey("Mirror")) tile.mirror(FFDTransformIds.mirror(payload, "Mirror"));
        else if (vanillaTemplate) tile.mirror(Mirror.NONE);
        tile.rotate(FFDTransformIds.rotation(payload, "Rotation"));
        tile.markDirty();
    }

    public static NBTTagCompound blockTickPayload(int delay, int priority) {
        if (delay < 0) throw new IllegalArgumentException("Invalid block tick delay");
        NBTTagCompound payload = new NBTTagCompound();
        if (priority != 0) payload.setLong("t", (long) priority << 32 | delay);
        else if (delay <= 0xff) payload.setByte("t", (byte) delay);
        else if (delay <= 0xffff) payload.setShort("t", (short) delay);
        else payload.setInteger("t", delay);
        return payload;
    }

    /**
     * Low word is the nonnegative delay, high word is the signed scheduling priority.
     */
    public static long blockTick(NBTTagCompound data) {
        long packed;
        if (data.hasKey("Delay") || data.hasKey("Priority")) {
            if (!data.hasKey("Delay", 3) || !data.hasKey("Priority", 3) || data.hasKey("t") || data.hasKey("p"))
                throw new IllegalArgumentException("Invalid legacy block tick");
            packed = (long) data.getInteger("Priority") << 32 | data.getInteger("Delay");
        } else if (data.hasKey("p")) {
            if (!data.hasKey("t", 3) || !data.hasKey("p", 3)) throw new IllegalArgumentException("Invalid block tick");
            packed = (long) data.getInteger("p") << 32 | data.getInteger("t");
        } else {
            int type = data.getTagId("t");
            if (type < 1 || type > 4) throw new IllegalArgumentException("Missing block tick");
            packed = type == 1 ? data.getByte("t") & 0xff : type == 2 ? data.getShort("t") & 0xffff : data.getLong("t");
        }
        if ((int) packed < 0) throw new IllegalArgumentException("Negative block tick delay");
        return packed;
    }

    public interface View extends IBlockAccess {
        long seed();
        int chunkX();
        int chunkZ();
        /** Checks the admitted terrain window without requesting another chunk. */
        boolean containsColumn(int chunkX, int chunkZ);
        int minY();
        int maxYExclusive();
        int surfaceBiomeId(int x, int z);
        int height(Height kind, int x, int z);
        int waterBaseY(int x, int z);
        int waterTopY(int x, int z);
        IBlockState get(int x, int y, int z);

        /**
         * At absolute block X/Z and signed section Y, false guarantees all in-range cells are the default Blocks.AIR state.
         */
        default boolean hasBlocks(int x, int z, int sectionY) {
            return true;
        }

        /**
         * Apply soil changes to the active editor so later candidates can see them.
         * Ground is the soil being visited, while origin is the original tree root.
         * Return true when handled, even if unchanged, or false to emit PLANT_GROW.
         */
        default boolean planPlantGrowth(FFDFeature.Editor area, BlockPos ground, BlockPos origin) {
            return false;
        }

        default int verticalBiomeId(int x, int y, int z) {
            throw new IllegalStateException("Missing frozen vertical biome data");
        }

        default FFDVerticalBiome verticalBiome(int x, int y, int z) {
            return FFDVerticalBiome.byId(verticalBiomeId(x, y, z));
        }

        default boolean hasFluid(int x, int y, int z) {
            if (y < minY() || y >= maxYExclusive()) return false;
            IBlockState state = get(x, y, z);
            if (WaterloggedBlockApi.isWaterlogged(state)
                    || WaterloggedBlockApi.getFluidForBlock(state.getBlock()) != null) return true;
            IBlockState replacement = fluidReplacement(x, y, z, state);
            return replacement != null && WaterloggedBlockApi.getFluidForBlock(replacement.getBlock()) != null;
        }

        default int legacyHeight(int x, int z) {
            int minimum = minY();
            BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(x, minimum, z);
            for (int y = height(Height.WORLD_SURFACE, x, z) - 1; y >= minimum; y--) {
                pos.setY(y);
                if (get(x, y, z).getLightOpacity(this, pos) != 0) return y + 1;
            }
            return minimum;
        }

        default IBlockState fluidReplacement(int x, int y, int z, IBlockState host) {
            return WaterloggedBlockApi.getReplacementState(host);
        }

        default Biome surface(int x, int z) {
            int id = surfaceBiomeId(x, z);
            Biome biome = Biome.getBiome(id);
            if (biome == null) throw new IllegalStateException("Unknown surface biome " + id);
            return biome;
        }

        @Override default IBlockState getBlockState(BlockPos pos) {
            int y = pos.getY();
            return y < minY() || y >= maxYExclusive() ? Blocks.AIR.getDefaultState() : get(pos.getX(), y, pos.getZ());
        }
        @Override default Biome getBiome(BlockPos pos) { return surface(pos.getX(), pos.getZ());
        }

        @Override
        default boolean isAirBlock(@Nonnull BlockPos pos) {
            IBlockState state = getBlockState(pos);
            return state.getBlock().isAir(state, this, pos);
        }

        @Override
        default boolean isSideSolid(@Nonnull BlockPos pos, @Nonnull EnumFacing side, boolean fallback) {
            return getBlockState(pos).isSideSolid(this, pos, side);
        }

        @Override
        default int getStrongPower(@Nonnull BlockPos pos, @Nonnull EnumFacing side) {
            return getBlockState(pos).getStrongPower(this, pos, side);
        }
        @Override default WorldType getWorldType() {
            return WorldType.DEFAULT;
        }

        @Override
        default TileEntity getTileEntity(@Nonnull BlockPos pos) {
            throw new IllegalStateException("Block entities have not been installed");
        }

        @Override
        default int getCombinedLight(@Nonnull BlockPos pos, int light) {
            throw new IllegalStateException("Initial lighting has not run");
        }
    }

    public static NBTTagCompound treasurePayload(int slot, FFDTreasureMaps.Preview preview) {
        if (slot < 0) throw new IllegalArgumentException("Invalid treasure slot");
        NBTTagCompound payload = new NBTTagCompound();
        payload.setInteger("Slot", slot);
        payload.setTag("Preview", preview.save());
        return payload;
    }

    public static NBTTagCompound beesPayload(NBTTagList bees) {
        NBTTagCompound payload = new NBTTagCompound();
        payload.setTag("Bees", bees);
        return payload;
    }

    public static NBTTagCompound beesPayload(int count, long seed) {
        if (count < 0) throw new IllegalArgumentException("Invalid bee count");
        NBTTagCompound payload = new NBTTagCompound();
        payload.setInteger("Count", count);
        payload.setLong("Seed", seed);
        return payload;
    }

    public static NBTTagCompound beesPayload(int[] ticks) {
        NBTTagCompound payload = new NBTTagCompound();
        payload.setIntArray("Ticks", ticks.clone());
        return payload;
    }

    public interface Editor extends View {
        void set(int x, int y, int z, IBlockState state);
        void effect(String type, BlockPos pos, NBTTagCompound data);

        default void actor(String type, BlockPos pos, int biomeY, NBTTagCompound data) {
            // Initial spawn can create climate-sensitive passengers or mounts even for a monster.
            FFDVerticalBiome vertical = biomeY < minY() || biomeY >= maxYExclusive() ? FFDVerticalBiome.NONE
                : verticalBiome(pos.getX(), biomeY, pos.getZ());
            FFDStructureActors.storeVerticalBiome(data, vertical);
            effect(type, pos, data);
        }

        default void set(BlockPos pos, IBlockState state) { set(pos.getX(), pos.getY(), pos.getZ(), state); }
    }

    public interface ObjectPlan {
        void set(int x, int y, int z, IBlockState expected, IBlockState next);
        void reserve(int x, int y, int z);
        void effect(int ordinal, String type, int x, int y, int z, IBlockState expected, NBTTagCompound data);

        default void effect(int ordinal, byte type, int x, int y, int z, IBlockState expected, NBTTagCompound data) {
            effect(ordinal, FFDEffectIds.name(type), x, y, z, expected, data);
        }
    }

    @FunctionalInterface
    public interface PositionTest {
        boolean test(int x, int y, int z);
    }
}
