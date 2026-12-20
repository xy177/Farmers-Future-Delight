package xy177.farmersfuturedelight.common.tile;

import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.boss.EntityDragon;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.MobEffects;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.potion.PotionEffect;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EntitySelectors;
import net.minecraft.util.ITickable;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.api.WaterloggedBlockApi;
import xy177.farmersfuturedelight.common.block.BlockPotentSulfur;
import xy177.farmersfuturedelight.common.block.BlockPotentSulfur.SulfurState;
import xy177.farmersfuturedelight.common.registry.FFDSounds;
import xy177.farmersfuturedelight.common.world.noise.FFDXoroshiroRandom;

public final class TileEntityPotentSulfur extends TileEntity implements ITickable {
    private static final long GEYSER_SALT = -904011478L;
    private static final int MAX_WATER_DEPTH = 4;
    private int countdown = -1;
    private long eruptionTick = -1L;

    @Override
    public void onLoad() {
        startEffects();
        if (!world.isRemote) {
            IBlockState state = world.getBlockState(pos);
            if (state.getBlock() instanceof BlockPotentSulfur) {
                ((BlockPotentSulfur) state.getBlock()).refreshState(world, pos, state);
            }
        }
    }

    public void startEffects() {
        eruptionTick = world.getTotalWorldTime();
    }

    public void resetCountdown() {
        countdown = -1;
        markDirty();
    }

    @Override
    public boolean shouldRefresh(World world, BlockPos pos, IBlockState before, IBlockState after) {
        return before.getBlock() != after.getBlock();
    }

    @Override
    public void update() {
        IBlockState block = world.getBlockState(pos);
        if (!(block.getBlock() instanceof BlockPotentSulfur)) {
            return;
        }
        SulfurState state = block.getValue(BlockPotentSulfur.STATE);
        if (state == SulfurState.DRY) {
            return;
        }
        long tick = world.getTotalWorldTime();
        long effectTick = state.launches() ? tick - eruptionTick : tick;
        if (!state.launches() && tick % (world.isRemote ? 20 : 10) != 0L) {
            return;
        }
        BlockPos source = findGasSource();
        if (source == null) {
            return;
        }
        int depth = source.getY() - pos.getY() - 1;
        if (world.isRemote) {
            if (effectTick % 20L == 0L) {
                FarmerFutureDelight.proxy.spawnSulfurEffect(world, source, depth, state.launches());
            }
            if (state.launches() && effectTick % 40L == 0L) {
                world.playSound(source.getX() + 0.5D, source.getY() + 0.5D, source.getZ() + 0.5D,
                        state == SulfurState.CONTINUOUS ? FFDSounds.GEYSER_CONTINUOUS_ACTIVE
                                : FFDSounds.GEYSER_ERUPTION_ACTIVE, SoundCategory.BLOCKS, 1.0F, 1.0F, false);
            }
        }
        if (state.launches()) {
            launchEntities(depth);
        } else if (!world.isRemote) {
            applyGas(source);
        }
        if (!world.isRemote && tick % 20L == 0 && (state == SulfurState.DORMANT || state == SulfurState.ERUPTING)) {
            tickGeyser(block, state, depth);
        }
    }

    public void tickGeyser(IBlockState block, SulfurState state, int depth) {
        if (countdown <= 0) {
            FFDXoroshiroRandom random = new FFDXoroshiroRandom(world.getSeed() ^ GEYSER_SALT)
                    .forkPositional().at(pos.getX(), pos.getY(), pos.getZ());
            if (state == SulfurState.DORMANT) {
                countdown = 10 * (depth - 1) + 15 + random.nextInt(16);
            } else {
                random.nextInt();
                countdown = depth + random.nextInt(2);
            }
        }
        countdown--;
        markDirty();
        if (countdown == 0) {
            ((BlockPotentSulfur) block.getBlock()).setSulfurState(world, pos, block,
                    state == SulfurState.DORMANT ? SulfurState.ERUPTING : SulfurState.DORMANT);
        }
    }

    public BlockPos findGasSource() {
        for (int offset = 1; offset <= MAX_WATER_DEPTH + 1; offset++) {
            BlockPos above = pos.up(offset);
            if (!isPassable(world, above)) {
                return null;
            }
            if (!WaterloggedBlockApi.isWaterSource(world, above)) {
                return offset == 1 ? null : above;
            }
        }
        return null;
    }

    public static boolean isPassable(World world, BlockPos location) {
        return world.getBlockState(location).getCollisionBoundingBox(world, location) == null;
    }

    public void applyGas(BlockPos source) {
        for (EntityLivingBase entity : world.getEntitiesWithinAABB(EntityLivingBase.class,
                new AxisAlignedBB(source).grow(2.5D, 0.0D, 2.5D))) {
            if (entity.isEntityAlive() && EntitySelectors.NOT_SPECTATING.apply(entity)
                    && isGasReachable(world, source, entity.getPositionEyes(1.0F))) {
                entity.addPotionEffect(new PotionEffect(MobEffects.NAUSEA, 80, 0, true, true));
            }
        }
    }

    public static boolean isGasReachable(World world, BlockPos source, Vec3d position) {
        Vec3d center = new Vec3d(source).addVector(0.5D, 0.5D, 0.5D);
        Vec3d target = position.addVector(0.0D, -1.0D, 0.0D);
        if (position.squareDistanceTo(center) > 9.0D || !isPassable(world, new BlockPos(position))
                || !WaterloggedBlockApi.isWaterSource(world, new BlockPos(target))) {
            return false;
        }
        RayTraceResult hit = world.rayTraceBlocks(center.addVector(0.0D, -1.0D, 0.0D), target, false, true, false);
        return hit == null || hit.typeOfHit != RayTraceResult.Type.BLOCK;
    }

    public void launchEntities(int waterDepth) {
        BlockPos origin = pos.up();
        int height = 0;
        while (height < 6 * waterDepth && isPassable(world, origin.up(height))) {
            height++;
        }
        if (height == 0) {
            return;
        }
        for (Entity entity : world.getEntitiesWithinAABB(Entity.class,
                new AxisAlignedBB(origin).expand(0.0D, height - 1, 0.0D))) {
            if (!entity.isEntityAlive() || !EntitySelectors.NOT_SPECTATING.apply(entity)
                    || entity.isRiding() || entity instanceof EntityDragon
                    || world.isRemote && !entity.canPassengerSteer()
                    || entity instanceof EntityPlayer && ((EntityPlayer) entity).capabilities.isFlying
                    || entity.motionY >= 0.3F + waterDepth * 0.1D) {
                continue;
            }
            entity.motionY += 0.2F;
            entity.fallDistance = 0.0F;
            entity.velocityChanged = true;
        }
    }

    @Override
    public void readFromNBT(NBTTagCompound tag) {
        super.readFromNBT(tag);
        countdown = tag.hasKey("countdown") ? tag.getInteger("countdown") : -1;
    }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound tag) {
        super.writeToNBT(tag);
        tag.setInteger("countdown", countdown);
        return tag;
    }
}
