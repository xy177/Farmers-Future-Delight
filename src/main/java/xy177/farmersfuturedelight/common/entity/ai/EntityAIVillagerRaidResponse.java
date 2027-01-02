package xy177.farmersfuturedelight.common.entity.ai;

import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.entity.ai.RandomPositionGenerator;
import net.minecraft.entity.item.EntityFireworkRocket;
import net.minecraft.entity.passive.EntityVillager;
import net.minecraft.init.Items;
import net.minecraft.item.EnumDyeColor;
import net.minecraft.item.ItemDye;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.WorldServer;
import xy177.farmersfuturedelight.common.FFDEnumValues;
import xy177.farmersfuturedelight.common.block.BlockBell;
import xy177.farmersfuturedelight.common.raid.FFDRaidManager;
import xy177.farmersfuturedelight.common.raid.FFDRaidVillagers;
import xy177.farmersfuturedelight.common.raid.RaidVillages;
import xy177.farmersfuturedelight.common.registry.FFDRaidContent;
import xy177.farmersfuturedelight.common.registry.FFDVillagerHomes;
import xy177.farmersfuturedelight.common.registry.FFDVillagerRoutines;

public final class EntityAIVillagerRaidResponse extends EntityAIBase {
    private static final int PRE_RAID = 1;
    private static final int RAID = 2;
    private static final int VICTORY = 3;
    private static final int HEARD_BELL = 4;

    private final EntityVillager villager;
    private BlockPos target;
    private int phase;
    private int raidActivity;
    private int prepStopDistance;
    private int nextPath;
    private long nextWander;

    public EntityAIVillagerRaidResponse(EntityVillager villager) {
        this.villager = villager;
        setMutexBits(3);
    }

    public int currentPhase() {
        if (raidActivity != 0) return raidActivity;
        return FFDRaidVillagers.hasHeardBell(villager) ? HEARD_BELL : 0;
    }

    public void refreshRaidActivity() {
        WorldServer world = (WorldServer) villager.world;
        BlockPos position = villager.getPosition();
        if (FFDRaidManager.hasWonRaid(world, position)) raidActivity = VICTORY;
        else if (FFDRaidManager.isPreparingRaid(world, position)) raidActivity = PRE_RAID;
        else if (FFDRaidManager.hasActiveRaid(world, position)) raidActivity = RAID;
        else raidActivity = 0;
    }

    @Override
    public boolean shouldExecute() {
        if (villager.isAIDisabled() || villager.isTrading() || villager.isRiding()
                || !villager.isEntityAlive()) return false;
        phase = currentPhase();
        return phase != 0;
    }

    @Override
    public boolean shouldContinueExecuting() {
        return villager.isEntityAlive() && !villager.isAIDisabled() && !villager.isTrading()
                && !villager.isRiding() && phase == currentPhase();
    }

    @Override
    public void startExecuting() {
        FFDVillagerHomes.wake(villager);
        nextPath = 0;
        nextWander = villager.world.getTotalWorldTime() + 20L;
        target = phase == RAID || phase == HEARD_BELL ? FFDRaidVillagers.findHidingPlace(villager,
                phase == RAID ? 24 : 32, phase == RAID ? 1 : 2) : null;
        villager.getNavigator().clearPath();
    }

    @Override
    public void updateTask() {
        if (phase == PRE_RAID) {
            BlockPos meeting = FFDVillagerRoutines.getMeeting(villager);
            ringBell(meeting);
            updatePreparationMovement(meeting);
            return;
        }
        long now = villager.world.getTotalWorldTime();
        if (phase == VICTORY) {
            celebrate();
            if (now >= nextWander && (target == null || villager.getDistanceSqToCenter(target) < 1.0D
                    || villager.getNavigator().noPath() && nextPath <= 0)) {
                nextWander = now + 20L;
                target = randomTarget(villager.getRNG().nextInt(7) < 5);
            }
        }
        if (target == null || !villager.world.isBlockLoaded(target)) return;
        double distance = villager.getDistanceSqToCenter(target);
        double stop = phase == HEARD_BELL ? 4.0D : 1.0D;
        if (distance < stop) {
            villager.getNavigator().clearPath();
            return;
        }
        if (--nextPath > 0 || !FFDVillagerHomes.canNavigate(villager, target)) return;
        nextPath = 20;
        villager.getNavigator().tryMoveToXYZ(target.getX() + 0.5D, target.getY(),
                target.getZ() + 0.5D, phase == RAID ? 0.7D : phase == VICTORY ? 0.5D : 0.625D);
    }

    public void ringBell(BlockPos meeting) {
        if (meeting != null && villager.world.rand.nextFloat() > 0.95F
                && meeting.distanceSq(villager.getPosition()) < 9.0D && villager.world.isBlockLoaded(meeting)
                && villager.world.getBlockState(meeting).getBlock() instanceof BlockBell) {
            ((BlockBell) villager.world.getBlockState(meeting).getBlock()).ring(villager.world, meeting, null);
        }
    }

    public void updatePreparationMovement(BlockPos meeting) {
        BlockPos position = villager.getPosition();
        if (target != null) {
            if (blockDistance(position, target) > prepStopDistance && !villager.getNavigator().noPath()) return;
            villager.getNavigator().clearPath();
            target = null;
        }
        if (--nextPath > 0 || !FFDVillagerHomes.canNavigate(villager, position)) return;
        if (villager.getRNG().nextInt(8) < 6) {
            if (!selectMeetingWalk(position, meeting)) strollWithinVillage(position);
        } else {
            strollWithinVillage(position);
        }
    }

    public boolean selectMeetingWalk(BlockPos position, BlockPos meeting) {
        if (meeting == null) return false;
        int distance = blockDistance(position, meeting);
        if (distance <= 2) return true;
        if (distance > 150) return false;
        if (!villager.world.isBlockLoaded(meeting) || distance > villager.getNavigator().getPathSearchRange()) {
            Vec3d waypoint = RandomPositionGenerator.findRandomTargetBlockTowards(villager, 15, 7,
                    new Vec3d(meeting.getX() + 0.5D, meeting.getY(), meeting.getZ() + 0.5D));
            if (waypoint == null) return false;
            meeting = new BlockPos(waypoint);
        }
        startPreparationPath(meeting, 2);
        return true;
    }

    public void strollWithinVillage(BlockPos position) {
        WorldServer world = (WorldServer) villager.world;
        Vec3d destination = null;
        if (!RaidVillages.isVillage(world, position)) {
            BlockPos nearest = null;
            double distance = Double.MAX_VALUE;
            for (BlockPos occupied : RaidVillages.occupied(world, position, 2)) {
                double candidate = position.distanceSq(occupied);
                if (candidate < distance) {
                    nearest = occupied;
                    distance = candidate;
                }
            }
            if (nearest != null) {
                destination = RandomPositionGenerator.findRandomTargetBlockTowards(villager, 10, 7,
                        new Vec3d(nearest.getX() + 0.5D, nearest.getY(), nearest.getZ() + 0.5D));
                if (destination != null) startPreparationPath(new BlockPos(destination), 0);
                return;
            }
        }
        destination = RandomPositionGenerator.getLandPos(villager, 10, 7);
        if (destination != null) startPreparationPath(new BlockPos(destination), 0);
    }

    public void startPreparationPath(BlockPos destination, int stopDistance) {
        if (blockDistance(villager.getPosition(), destination) <= stopDistance) return;
        if (villager.world.isBlockLoaded(destination) && villager.getNavigator().tryMoveToXYZ(
                destination.getX() + 0.5D, destination.getY(), destination.getZ() + 0.5D, 0.75D)) {
            target = destination;
            prepStopDistance = stopDistance;
        } else {
            nextPath = 5;
        }
    }

    public static int blockDistance(BlockPos from, BlockPos to) {
        return Math.abs(from.getX() - to.getX()) + Math.abs(from.getY() - to.getY()) + Math.abs(from.getZ() - to.getZ());
    }

    public BlockPos randomTarget(boolean outdoors) {
        if (outdoors && villager.world.canSeeSky(villager.getPosition())) return null;
        for (int attempt = 0; attempt < 10; attempt++) {
            BlockPos candidate = villager.getPosition().add(villager.getRNG().nextInt(20) - 10,
                    villager.getRNG().nextInt(6) - 3, villager.getRNG().nextInt(20) - 10);
            if (!villager.world.isBlockLoaded(candidate) || !villager.world.isBlockLoaded(candidate.down())
                    || outdoors && (!villager.world.canSeeSky(candidate)
                    || villager.world.getHeight(candidate).getY() > villager.posY)
                    || !villager.world.getBlockState(candidate.down()).isTopSolid()
                    || !villager.world.isAirBlock(candidate) || !villager.world.isAirBlock(candidate.up())) continue;
            return candidate;
        }
        return null;
    }

    public void celebrate() {
        if (!villager.world.canSeeSky(villager.getPosition())) return;
        if (villager.getRNG().nextInt(100) == 0) {
            villager.playSound(FFDRaidContent.VILLAGER_CELEBRATE, 1.0F, 1.0F);
        }
        if (villager.getRNG().nextInt(200) != 0) return;
        EnumDyeColor color = FFDEnumValues.dyeColor(villager.getRNG().nextInt(FFDEnumValues.DYE_COUNT));
        ItemStack rocket = new ItemStack(Items.FIREWORKS);
        NBTTagCompound fireworks = rocket.getOrCreateSubCompound("Fireworks");
        fireworks.setByte("Flight", (byte) villager.getRNG().nextInt(3));
        NBTTagCompound explosion = new NBTTagCompound();
        explosion.setByte("Type", (byte) 4);
        explosion.setIntArray("Colors", new int[] {ItemDye.DYE_COLORS[color.getDyeDamage()]});
        NBTTagList explosions = new NBTTagList();
        explosions.appendTag(explosion);
        fireworks.setTag("Explosions", explosions);
        EntityFireworkRocket entity = new EntityFireworkRocket(villager.world, villager.posX,
                villager.posY + villager.getEyeHeight(), villager.posZ, rocket);
        xy177.farmersfuturedelight.core.FFDFireworkHooks.setShooter(entity, villager);
        villager.world.spawnEntity(entity);
    }

    @Override
    public void resetTask() {
        target = null;
        villager.getNavigator().clearPath();
    }
}
