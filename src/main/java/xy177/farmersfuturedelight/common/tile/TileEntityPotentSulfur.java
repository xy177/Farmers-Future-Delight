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

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.function.Consumer;

public final class TileEntityPotentSulfur extends TileEntity implements ITickable {
    private static final long GEYSER_SALT = -904011478L;
    private static final int MAX_WATER_DEPTH = 4;
    private int countdown = -1;
    private long eruptionTick = -1L;

    private static SulfurState nextGeyserState(SulfurState state) {
        return state == SulfurState.DORMANT ? SulfurState.ERUPTING : SulfurState.DORMANT;
    }

    private static PotionEffect gasEffect() {
        return new PotionEffect(MobEffects.NAUSEA, 80, 0, true, true);
    }

    public static boolean isGasReachable(World world, BlockPos source, Vec3d position) {
        return isGasReachable(world, source, position, null);
    }

    public void resetCountdown() {
        countdown = -1;
        markDirty();
    }

    private static boolean isGasReachable(World world, BlockPos source, Vec3d position,
                                          @Nullable FFDActiveBlockTicks.ActivitySink sink) {
        Vec3d center = new Vec3d(source).addVector(0.5D, 0.5D, 0.5D);
        Vec3d target = position.addVector(0.0D, -1.0D, 0.0D);
        if (position.squareDistanceTo(center) > 9.0D) return false;
        BlockPos eye = new BlockPos(position);
        if (sink != null) sink.read(eye);
        if (!isPassable(world, eye)) return false;
        BlockPos submerged = new BlockPos(target);
        if (sink != null) sink.read(submerged);
        if (!WaterloggedBlockApi.isWaterSource(world, submerged)) return false;
        Vec3d start = center.addVector(0.0D, -1.0D, 0.0D);
        if (sink != null) sink.ray(start, target);
        RayTraceResult hit = world.rayTraceBlocks(start, target, false, true, false);
        return hit == null || hit.typeOfHit != RayTraceResult.Type.BLOCK;
    }

    @Override
    public void onLoad() {
        if (!world.isRemote) {
            IBlockState state = world.getBlockState(pos);
            if (state.getBlock() instanceof BlockPotentSulfur) {
                if (!FFDActiveBlockTicks.allowSulfurSource(world, pos, state, FFDActiveBlockTicks.SulfurSource.LOAD, null)) {
                    return;
                }
                startEffects();
                ((BlockPotentSulfur) state.getBlock()).refreshState(world, pos, state);
                return;
            }
        }
        startEffects();
    }

    public void startEffects() {
        startEffects(world.getTotalWorldTime());
    }

    public void startEffects(long tick) {
        eruptionTick = tick;
    }

    @Override
    public boolean shouldRefresh(@Nonnull World world, @Nonnull BlockPos pos, IBlockState before, IBlockState after) {
        return before.getBlock() != after.getBlock();
    }

    @Override
    public void update() {
        IBlockState block = world.getBlockState(pos);
        long tick = world.getTotalWorldTime();
        if (!tickPending(block, tick)) return;
        FFDActiveBlockTicks.Gate gate = FFDActiveBlockTicks.gate(world);
        if (gate != null && !gate.beforeTick(this)) return;
        tickSulfur(block, block.getValue(BlockPotentSulfur.STATE), tick);
        if (gate != null) gate.afterTick(this);
    }

    boolean tickPending() {
        return tickPending(world.getBlockState(pos), world.getTotalWorldTime());
    }

    private boolean tickPending(IBlockState block, long tick) {
        if (!(block.getBlock() instanceof BlockPotentSulfur)) return false;
        SulfurState state = block.getValue(BlockPotentSulfur.STATE);
        return state != SulfurState.DRY && (state.launches() || tick % (world.isRemote ? 20 : 10) == 0L);
    }

    public void planActivityTick(FFDActiveBlockTicks.ActivitySink sink) {
        FFDActiveBlockTicks.requireOwner(world);
        sink.read(pos);
        IBlockState block = world.getBlockState(pos);
        long tick = world.getTotalWorldTime();
        if (!tickPending(block, tick)) return;
        BlockPos source = findGasSource(sink);
        if (source == null) return;
        SulfurState state = block.getValue(BlockPotentSulfur.STATE);
        int depth = source.getY() - pos.getY() - 1;
        if (state.launches()) {
            visitLaunchTargets(depth, sink, entity -> sink.velocity(entity, entity.motionY + 0.2F, 0.0F));
        } else {
            visitGasTargets(source, sink, entity -> sink.potion(entity, gasEffect()));
        }
        if (tick % 20L == 0L && (state == SulfurState.DORMANT || state == SulfurState.ERUPTING)) {
            sink.dirty(this);
            if (nextCountdown(state, depth) == 0) {
                ((BlockPotentSulfur) block.getBlock()).planSulfurState(pos, block, nextGeyserState(state), sink);
            }
        }
    }

    private void tickSulfur(IBlockState block, SulfurState state, long tick) {
        long effectTick = state.launches() ? tick - eruptionTick : tick;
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
        countdown = nextCountdown(state, depth);
        markDirty();
        if (countdown == 0) {
            ((BlockPotentSulfur) block.getBlock()).setSulfurState(world, pos, block, nextGeyserState(state));
        }
    }

    public static boolean isPassable(World world, BlockPos location) {
        return world.getBlockState(location).getCollisionBoundingBox(world, location) == null;
    }

    private int nextCountdown(SulfurState state, int depth) {
        if (countdown > 0) return countdown - 1;
        FFDXoroshiroRandom random = new FFDXoroshiroRandom(world.getSeed() ^ GEYSER_SALT)
            .forkPositional().at(pos.getX(), pos.getY(), pos.getZ());
        if (state == SulfurState.DORMANT) return 10 * (depth - 1) + 15 + random.nextInt(16) - 1;
        random.nextInt();
        return depth + random.nextInt(2) - 1;
    }

    @Nullable
    public BlockPos findGasSource() {
        return findGasSource(null);
    }

    @Nullable
    private BlockPos findGasSource(@Nullable FFDActiveBlockTicks.ActivitySink sink) {
        for (int offset = 1; offset <= MAX_WATER_DEPTH + 1; offset++) {
            BlockPos above = pos.up(offset);
            if (sink != null) sink.read(above);
            if (!isPassable(world, above)) {
                return null;
            }
            if (!WaterloggedBlockApi.isWaterSource(world, above)) {
                return offset == 1 ? null : above;
            }
        }
        return null;
    }

    public void applyGas(BlockPos source) {
        visitGasTargets(source, null, entity -> entity.addPotionEffect(gasEffect()));
    }

    private void visitGasTargets(BlockPos source, @Nullable FFDActiveBlockTicks.ActivitySink sink,
                                 Consumer<EntityLivingBase> visitor) {
        AxisAlignedBB bounds = new AxisAlignedBB(source).grow(2.5D, 0.0D, 2.5D);
        if (sink != null) sink.entities(bounds);
        for (EntityLivingBase entity : world.getEntitiesWithinAABB(EntityLivingBase.class, bounds)) {
            if (entity.isEntityAlive() && EntitySelectors.NOT_SPECTATING.apply(entity)
                && isGasReachable(world, source, entity.getPositionEyes(1.0F), sink)) {
                visitor.accept(entity);
            }
        }
    }

    public void launchEntities(int waterDepth) {
        visitLaunchTargets(waterDepth, null, entity -> {
            entity.motionY += 0.2F;
            entity.fallDistance = 0.0F;
            entity.velocityChanged = true;
        });
    }

    private void visitLaunchTargets(int waterDepth, @Nullable FFDActiveBlockTicks.ActivitySink sink,
                                    Consumer<Entity> visitor) {
        BlockPos origin = pos.up();
        int height = 0;
        while (height < 6 * waterDepth) {
            BlockPos at = origin.up(height);
            if (sink != null) sink.read(at);
            if (!isPassable(world, at)) break;
            height++;
        }
        if (height == 0) {
            return;
        }
        AxisAlignedBB bounds = new AxisAlignedBB(origin).expand(0.0D, height - 1, 0.0D);
        if (sink != null) sink.entities(bounds);
        for (Entity entity : world.getEntitiesWithinAABB(Entity.class, bounds)) {
            if (!entity.isEntityAlive() || !EntitySelectors.NOT_SPECTATING.apply(entity)
                    || entity.isRiding() || entity instanceof EntityDragon
                    || world.isRemote && !entity.canPassengerSteer()
                    || entity instanceof EntityPlayer && ((EntityPlayer) entity).capabilities.isFlying
                    || entity.motionY >= 0.3F + waterDepth * 0.1D) {
                continue;
            }
            visitor.accept(entity);
        }
    }

    @Override
    public void readFromNBT(@Nonnull NBTTagCompound tag) {
        super.readFromNBT(tag);
        countdown = tag.hasKey("countdown") ? tag.getInteger("countdown") : -1;
    }

    @Override
    public NBTTagCompound writeToNBT(@Nonnull NBTTagCompound tag) {
        super.writeToNBT(tag);
        tag.setInteger("countdown", countdown);
        return tag;
    }
}
