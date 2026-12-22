package xy177.farmersfuturedelight.common.tile;

import net.minecraft.block.state.IBlockState;
import net.minecraft.block.Block;
import net.minecraft.init.SoundEvents;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.AxisAlignedBB;
import xy177.farmersfuturedelight.common.entity.EntityCopperGolem;
import net.minecraft.world.World;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.items.CapabilityItemHandler;
import net.minecraftforge.items.VanillaDoubleChestItemHandler;
import xy177.farmersfuturedelight.common.block.BlockCopperChest;
import xy177.farmersfuturedelight.common.block.ModernChestPlacement;
import xy177.farmersfuturedelight.common.registry.FFDSounds;

public final class TileEntityCopperChest extends TileEntityChest {
    @Override
    public void checkForAdjacentChests() {
        if (adjacentChestChecked || !hasWorld() || !world.isAreaLoaded(pos, 1)) return;
        IBlockState state = world.getBlockState(pos);
        BlockPos partner = BlockCopperChest.partner(world, pos, state);
        TileEntity tile = partner == null ? null : world.getTileEntity(partner);
        TileEntityChest other = tile instanceof TileEntityCopperChest ? (TileEntityCopperChest) tile : null;
        adjacentChestXNeg = pos.west().equals(partner) ? other : null;
        adjacentChestXPos = pos.east().equals(partner) ? other : null;
        adjacentChestZNeg = pos.north().equals(partner) ? other : null;
        adjacentChestZPos = pos.south().equals(partner) ? other : null;
        adjacentChestChecked = other != null || (partner == null
                && (!ModernChestPlacement.manages(state) || ModernChestPlacement.connectedSide(state) == null));
    }

    @Override
    public <T> T getCapability(Capability<T> capability, EnumFacing facing) {
        if (capability != CapabilityItemHandler.ITEM_HANDLER_CAPABILITY) return super.getCapability(capability, facing);
        checkForAdjacentChests();
        if (doubleChestHandler == null || doubleChestHandler.needsRefresh()) {
            if (adjacentChestXNeg != null) {
                doubleChestHandler = new VanillaDoubleChestItemHandler(this, adjacentChestXNeg, false);
            } else if (adjacentChestZNeg != null) {
                doubleChestHandler = new VanillaDoubleChestItemHandler(this, adjacentChestZNeg, false);
            } else if (adjacentChestXPos != null) {
                doubleChestHandler = new VanillaDoubleChestItemHandler(this, adjacentChestXPos, true);
            } else if (adjacentChestZPos != null) {
                doubleChestHandler = new VanillaDoubleChestItemHandler(this, adjacentChestZPos, true);
            } else {
                doubleChestHandler = null;
            }
        }
        return CapabilityItemHandler.ITEM_HANDLER_CAPABILITY.cast(
                doubleChestHandler == null ? getSingleChestHandler() : doubleChestHandler);
    }

    public static int countGolemOpeners(TileEntityChest chest) {
        return chest.getWorld().getEntitiesWithinAABB(EntityCopperGolem.class,
                new AxisAlignedBB(chest.getPos()).grow(5.0D),
                golem -> golem.isEntityAlive() && golem.getTransportTask().hasOpened(chest)).size();
    }

    public static boolean allowsAdjacency(boolean adjacent, TileEntityChest chest, BlockPos pos) {
        if (!adjacent) return false;
        Block local = chest.getBlockType();
        Block neighbor = chest.getWorld().getBlockState(pos).getBlock();
        if (local != neighbor && (local instanceof BlockCopperChest || neighbor instanceof BlockCopperChest)) return false;
        return ModernChestPlacement.allowsAdjacency(chest, pos);
    }

    public static SoundEvent hingeSound(SoundEvent sound, TileEntityChest chest) {
        if (!(chest instanceof TileEntityCopperChest) || !(chest.getBlockType() instanceof BlockCopperChest)) return sound;
        boolean open = sound == SoundEvents.BLOCK_CHEST_OPEN;
        switch (((BlockCopperChest) chest.getBlockType()).getWeatherState()) {
            case WEATHERED: return open ? FFDSounds.COPPER_CHEST_WEATHERED_OPEN : FFDSounds.COPPER_CHEST_WEATHERED_CLOSE;
            case OXIDIZED: return open ? FFDSounds.COPPER_CHEST_OXIDIZED_OPEN : FFDSounds.COPPER_CHEST_OXIDIZED_CLOSE;
            default: return open ? FFDSounds.COPPER_CHEST_OPEN : FFDSounds.COPPER_CHEST_CLOSE;
        }
    }

    @Override
    public boolean shouldRefresh(World world, BlockPos pos, IBlockState oldState, IBlockState newState) {
        return !(newState.getBlock() instanceof BlockCopperChest);
    }

    @Override
    public String getName() {
        return hasCustomName() ? super.getName() : "container.farmers_future_delight.copper_chest";
    }
}
