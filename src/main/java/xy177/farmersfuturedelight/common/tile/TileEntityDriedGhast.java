package xy177.farmersfuturedelight.common.tile;

import xy177.farmersfuturedelight.common.FFDConfig;
import net.minecraft.block.BlockHorizontal;
import net.minecraft.block.state.IBlockState;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ITickable;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import xy177.farmersfuturedelight.api.WaterloggedBlockApi;
import xy177.farmersfuturedelight.common.block.BlockDriedGhast;
import xy177.farmersfuturedelight.common.entity.EntityHappyGhast;
import xy177.farmersfuturedelight.common.registry.FFDSounds;
import xy177.farmersfuturedelight.common.vibration.FFDVibrations;

public final class TileEntityDriedGhast extends TileEntity implements ITickable {
    public static final int HYDRATION_DELAY = 5000;
    private long nextHydration = -1;

    public void scheduleHydration() {
        if (nextHydration >= 0) return;
        nextHydration = world.getTotalWorldTime() + HYDRATION_DELAY;
        markDirty();
    }

    @Override
    public void update() {
        if (!FFDConfig.isContentEnabled("happy_ghast")) return;
        if (world.isRemote || nextHydration < 0 || world.getTotalWorldTime() < nextHydration) return;
        nextHydration = -1;
        markDirty();
        IBlockState state = world.getBlockState(pos);
        if (!(state.getBlock() instanceof BlockDriedGhast)) return;
        int hydration = state.getValue(BlockDriedGhast.HYDRATION);
        if (WaterloggedBlockApi.containsWater(world, pos)) {
            if (hydration == 3) {
                EntityHappyGhast ghast = new EntityHappyGhast(world);
                ghast.setGrowingAge(-24000);
                float yaw = state.getValue(BlockHorizontal.FACING).getHorizontalAngle();
                ghast.setLocationAndAngles(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D, yaw, 0);
                ghast.setRotationYawHead(yaw);
                WaterloggedBlockApi.restoreFluid(world, pos, state, 3);
                world.spawnEntity(ghast);
                world.playSound(null, pos, FFDSounds.GHASTLING_SPAWN, SoundCategory.BLOCKS, 1.0F, 1.0F);
                return;
            }
            world.playSound(null, pos, FFDSounds.DRIED_GHAST_TRANSITION, SoundCategory.BLOCKS, 1.0F, 1.0F);
            hydration++;
        } else if (hydration > 0) {
            hydration--;
        } else {
            return;
        }
        world.setBlockState(pos, state.withProperty(BlockDriedGhast.HYDRATION, hydration), 2);
        FFDVibrations.emit(world, FFDVibrations.Event.BLOCK_CHANGE, pos, null, state);
    }

    @Override
    public boolean shouldRefresh(World world, BlockPos pos, IBlockState oldState, IBlockState newState) {
        return !(newState.getBlock() instanceof BlockDriedGhast);
    }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound tag) {
        super.writeToNBT(tag);
        tag.setLong("NextHydration", nextHydration);
        return tag;
    }

    @Override
    public void readFromNBT(NBTTagCompound tag) {
        super.readFromNBT(tag);
        nextHydration = tag.hasKey("NextHydration", 99) ? tag.getLong("NextHydration") : -1;
    }
}
