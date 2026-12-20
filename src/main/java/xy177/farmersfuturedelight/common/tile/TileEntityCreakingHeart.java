package xy177.farmersfuturedelight.common.tile;

import xy177.farmersfuturedelight.common.FFDConfig;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Queue;
import java.util.Set;
import java.util.UUID;

import javax.annotation.Nullable;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ITickable;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import xy177.farmersfuturedelight.api.WaterloggedBlockApi;
import xy177.farmersfuturedelight.common.block.BlockCreakingHeart;
import xy177.farmersfuturedelight.common.block.BlockCreakingHeart.Phase;
import xy177.farmersfuturedelight.common.block.BlockGlowLichen;
import xy177.farmersfuturedelight.common.entity.EntityCreaking;
import xy177.farmersfuturedelight.common.network.FFDNetwork;
import xy177.farmersfuturedelight.common.registry.FFDBlocks;
import xy177.farmersfuturedelight.common.registry.FFDSounds;
import xy177.farmersfuturedelight.common.vibration.FFDVibrations;

public final class TileEntityCreakingHeart extends TileEntity implements ITickable {
    private UUID protectorId;
    private int age;
    private int checkDelay;
    private int hurtSignalTicks;
    private int signal;
    private Vec3d hurtOrigin;

    @Override
    public boolean shouldRefresh(World world, BlockPos pos, IBlockState before, IBlockState after) {
        return before.getBlock() != after.getBlock();
    }

    @Override
    public void update() {
        if (!(world instanceof WorldServer)) {
            return;
        }
        age++;
        EntityCreaking protector = protector();
        int nextSignal = protector == null ? 0 : 15 - MathHelper.floor(15.0D
                * MathHelper.clamp(distance(protector), 0.0D, 32.0D) / 32.0D);
        if (signal != nextSignal) {
            signal = nextSignal;
            world.updateComparatorOutputLevel(pos, FFDBlocks.CREAKING_HEART);
        }
        if (hurtSignalTicks > 0) {
            tickHurtSignal(protector);
        }
        if (checkDelay-- > 0) {
            return;
        }
        checkDelay = 20 + world.rand.nextInt(5);
        Phase phase = updatePhase();
        if (protectorId != null) {
            if (protector != null && (distance(protector) > 34.0D || protector.isPlayerStuck()
                    || phase == Phase.DORMANT && !protector.hasCustomName())) {
                removeProtector(false);
            } else if (protector == null && age > 30) {
                protectorId = null;
                markDirty();
            }
            return;
        }
        if (phase == Phase.AWAKE && world.getDifficulty() != EnumDifficulty.PEACEFUL
                && world.getGameRules().getBoolean("doMobSpawning")
                && world.getClosestPlayer(pos.getX(), pos.getY(), pos.getZ(), 32.0D, false) != null) {
            spawnProtector();
        }
    }

    public void tickHurtSignal(@Nullable EntityCreaking protector) {
        if (hurtSignalTicks > 50 && protector != null) {
            emitTrail(protector, false);
            emitTrail(protector, true);
        }
        if (hurtSignalTicks % 10 == 0) {
            if (protector != null) {
                hurtOrigin = center(protector);
            }
            Vec3d heart = FFDVibrations.center(pos);
            Vec3d call = hurtOrigin.add(heart.subtract(hurtOrigin)
                    .scale(0.2D + 0.8D * (100 - hurtSignalTicks) / 100.0D));
            world.playSound(null, new BlockPos(call), FFDSounds.CREAKING_HEART_HURT,
                    SoundCategory.BLOCKS, 0.5F + hurtSignalTicks / 200.0F, 1.0F);
        }
        hurtSignalTicks--;
    }

    public Phase updatePhase() {
        IBlockState state = world.getBlockState(pos);
        if (state.getBlock() != FFDBlocks.CREAKING_HEART) {
            return Phase.UPROOTED;
        }
        Phase phase = FFDBlocks.CREAKING_HEART.getPhase(world, pos, state, protectorId != null);
        if (phase != state.getValue(BlockCreakingHeart.PHASE)) {
            world.setBlockState(pos, state.withProperty(BlockCreakingHeart.PHASE, phase), 3);
        }
        return phase;
    }

    public double distance(EntityCreaking protector) {
        return protector.getDistance(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D);
    }

    @Nullable
    public EntityCreaking protector() {
        if (protectorId == null || !(world instanceof WorldServer)) {
            return null;
        }
        Entity entity = ((WorldServer) world).getEntityFromUuid(protectorId);
        return entity instanceof EntityCreaking && entity.isEntityAlive()
                && pos.equals(((EntityCreaking) entity).getHeart()) ? (EntityCreaking) entity : null;
    }

    public boolean owns(EntityCreaking creaking) {
        return creaking.getUniqueID().equals(protectorId) && pos.equals(creaking.getHeart());
    }

    public void spawnProtector() {
        for (int attempt = 0; attempt < 5; attempt++) {
            int dx = world.rand.nextInt(33) - 16;
            int dz = world.rand.nextInt(33) - 16;
            BlockPos origin = pos.add(dx, 0, dz);
            if (!world.isBlockLoaded(origin)) {
                continue;
            }
            for (int dy = 8; dy >= -8; dy--) {
                BlockPos spawn = origin.up(dy);
                BlockPos below = spawn.down();
                IBlockState support = world.getBlockState(below);
                if (!support.isSideSolid(world, below, EnumFacing.UP)
                        || support.getBlock().isLeaves(support, world, below)) {
                    continue;
                }
                if (!FFDConfig.isContentEnabled("creaking")) return;
                EntityCreaking candidate = new EntityCreaking(world);
                candidate.setLocationAndAngles(spawn.getX() + 0.5D, spawn.getY(), spawn.getZ() + 0.5D,
                        world.rand.nextFloat() * 360.0F, 0.0F);
                if (!world.getCollisionBoxes(candidate, candidate.getEntityBoundingBox()).isEmpty()
                        || world.containsAnyLiquid(candidate.getEntityBoundingBox())
                        || !world.checkNoEntityCollision(candidate.getEntityBoundingBox())) {
                    continue;
                }
                candidate.bind(pos);
                if (world.spawnEntity(candidate)) {
                    protectorId = candidate.getUniqueID();
                    candidate.playSound(FFDSounds.CREAKING_SPAWN, 1.0F, 1.0F);
                    world.playSound(null, pos, FFDSounds.CREAKING_HEART_SPAWN, SoundCategory.BLOCKS, 1.0F, 1.0F);
                    markDirty();
                    return;
                }
            }
        }
    }

    public void removeProtector(boolean broken) {
        EntityCreaking creaking = protector();
        if (creaking != null) {
            creaking.tearDown(broken);
        }
        if (protectorId != null) {
            protectorId = null;
            signal = 0;
            markDirty();
            world.updateComparatorOutputLevel(pos, FFDBlocks.CREAKING_HEART);
        }
    }

    public void onProtectorHurt(EntityCreaking creaking) {
        if (!owns(creaking) || hurtSignalTicks > 0) {
            return;
        }
        hurtOrigin = center(creaking);
        for (int particle = 0; particle < 20; particle++) {
            emitTrail(creaking, false);
        }
        hurtSignalTicks = 100;
        if (world.getBlockState(pos).getValue(BlockCreakingHeart.PHASE) == Phase.AWAKE) {
            int clumps = 2 + world.rand.nextInt(2);
            for (int i = 0; i < clumps; i++) {
                BlockPos resin = spreadResin();
                if (resin != null) {
                    world.playSound(null, resin, FFDSounds.RESIN.getPlaceSound(), SoundCategory.BLOCKS, 1.0F, 1.0F);
                    FFDVibrations.emit(world, FFDVibrations.Event.BLOCK_PLACE, resin, creaking, world.getBlockState(resin));
                }
            }
        }
    }

    @Nullable
    public BlockPos spreadResin() {
        if (!FFDConfig.isContentEnabled("resin_clump")) return null;
        Queue<BlockPos> pending = new ArrayDeque<>();
        Set<BlockPos> visited = new HashSet<>();
        pending.add(pos);
        visited.add(pos);
        List<EnumFacing> sides = Arrays.asList(EnumFacing.values());
        while (!pending.isEmpty() && visited.size() <= 64) {
            BlockPos log = pending.remove();
            Collections.shuffle(sides, world.rand);
            for (EnumFacing side : sides) {
                BlockPos next = log.offset(side);
                if (!world.isBlockLoaded(next)) {
                    continue;
                }
                IBlockState state = world.getBlockState(next);
                if (BlockCreakingHeart.isPaleLog(state)) {
                    if (hereOrNeighborOfHeart(log) && visited.add(next)) {
                        pending.add(next);
                    }
                    continue;
                }
                if (log.equals(pos)) {
                    continue;
                }
                boolean resin = BlockGlowLichen.isResin(state);
                boolean wet = resin ? WaterloggedBlockApi.containsWater(state) : BlockGlowLichen.isSourceWater(state);
                if (!resin && !world.isAirBlock(next) && !wet) {
                    continue;
                }
                int newFace = BlockGlowLichen.faceBit(side.getOpposite());
                int mask = resin ? BlockGlowLichen.getFaceMask(state) : 0;
                if ((mask & newFace) == 0 && world.setBlockState(
                        next, BlockGlowLichen.resinStateFor(mask | newFace, wet), 3)) {
                    return next;
                }
            }
        }
        return null;
    }

    public boolean hereOrNeighborOfHeart(BlockPos log) {
        return pos.distanceSq(log) <= 1.0D;
    }

    public void emitTrail(EntityCreaking protector, boolean towardProtector) {
        Vec3d heart = FFDVibrations.center(pos).addVector(world.rand.nextDouble() - 0.5D,
                world.rand.nextDouble() - 0.5D, world.rand.nextDouble() - 0.5D);
        Vec3d outer = new Vec3d(protector.posX + (world.rand.nextDouble() - 0.5D) * protector.width,
                protector.posY + world.rand.nextDouble() * protector.height,
                protector.posZ + (world.rand.nextDouble() - 0.5D) * protector.width);
        FFDNetwork.sendPaleTrail(world, towardProtector ? heart : outer, towardProtector ? outer : heart,
                towardProtector ? 0xFC7812 : 0x5F5F5F, 10 + world.rand.nextInt(40));
    }

    public static Vec3d center(EntityCreaking creaking) {
        return new Vec3d(creaking.posX, creaking.posY + creaking.height * 0.5D, creaking.posZ);
    }

    public int getSignal() {
        return signal;
    }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound tag) {
        super.writeToNBT(tag);
        if (protectorId != null) {
            tag.setUniqueId("Creaking", protectorId);
        }
        return tag;
    }

    @Override
    public void readFromNBT(NBTTagCompound tag) {
        super.readFromNBT(tag);
        protectorId = tag.hasUniqueId("Creaking") ? tag.getUniqueId("Creaking") : null;
    }
}
