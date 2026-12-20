package xy177.farmersfuturedelight.common.entity;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import javax.annotation.Nullable;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLeashKnot;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.item.EntityBoat;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.registry.FFDSounds;
import xy177.farmersfuturedelight.common.vibration.FFDVibrations;

@Mod.EventBusSubscriber(modid = FarmerFutureDelight.MODID)
public final class FFDLeashes {
    private static final Map<Entity, LeashMotion> LEASH_MOTION = Collections.synchronizedMap(new WeakHashMap<>());
    private static final Vec3d[] QUAD_ATTACHMENTS = {
            new Vec3d(-0.5D, 0.5D, 0.5D), new Vec3d(-0.5D, 0.5D, -0.5D),
            new Vec3d(0.5D, 0.5D, -0.5D), new Vec3d(0.5D, 0.5D, 0.5D)
    };

    private FFDLeashes() {
    }

    @SubscribeEvent
    public static void interact(PlayerInteractEvent.EntityInteract event) {
        Entity target = event.getTarget();
        if (target instanceof EntityLeashKnot || !target.isEntityAlive()) return;
        EntityPlayer player = event.getEntityPlayer();
        ItemStack item = event.getItemStack();
        if ((player.isSneaking() && canReceive(target) && transferToEntity(player, target))
                || (item.getItem() == Items.SHEARS && shear(target, player, item))
                || (target instanceof EntityBoat && FFDBoatLeashes.interact((EntityBoat) target, player, item))
                || (target instanceof EntityLiving && item.getItem() == Items.LEAD
                        && reclaimLiving((EntityLiving) target, player, item))) {
            event.setCancellationResult(EnumActionResult.SUCCESS);
            event.setCanceled(true);
        }
    }

    public static boolean canReceive(Entity target) {
        return target instanceof EntityBoat || target instanceof EntityLiving
                && !(target instanceof IMob) && !((EntityLiving) target).isChild();
    }

    public static boolean attachToFence(EntityPlayer player, World world, BlockPos pos) {
        if (world.isRemote) return false;
        List<Entity> sources = leashedInArea(world, new Vec3d(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D), player);
        if (sources.isEmpty()) return false;
        EntityLeashKnot knot = EntityLeashKnot.getKnotForPosition(world, pos);
        if (knot == null) {
            EntityLeashKnot newKnot = new EntityLeashKnot(world, pos);
            if (sources.stream().noneMatch(source -> canAttach(source, newKnot)) || !world.spawnEntity(newKnot)) return false;
            knot = newKnot;
        }
        if (!rebind(sources, knot)) return false;
        playKnotTie(knot, player);
        return true;
    }

    public static boolean interactKnot(EntityLeashKnot knot, EntityPlayer player, EnumHand hand) {
        if (knot.world.isRemote) return true;
        ItemStack item = player.getHeldItem(hand);
        if (item.getItem() == Items.SHEARS && shear(knot, player, item)) return true;
        boolean bound = rebind(leashedNear(knot, player), knot);
        if (!bound && !player.isSneaking()) {
            bound = rebind(leashedNear(knot, knot), player);
            if (bound) removeEmptyKnot(knot);
        }
        if (bound) playKnotTie(knot, player);
        return bound;
    }

    public static void playKnotTie(EntityLeashKnot knot, EntityPlayer player) {
        knot.playSound(FFDSounds.LEAD_TIED, 1.0F, 1.0F);
        FFDVibrations.emit(knot.world, FFDVibrations.Event.BLOCK_ATTACH, knot.getHangingPosition(), player, null);
    }

    public static boolean transferToEntity(EntityPlayer player, Entity target) {
        if (!rebind(leashedNear(target, player), target)) return false;
        if (!target.world.isRemote) {
            target.playSound(FFDSounds.LEAD_TIED, 1.0F, 1.0F);
            FFDVibrations.emit(target.world, FFDVibrations.Event.ENTITY_ACTION, target.getPosition(), player, null);
        }
        return true;
    }

    public static boolean reclaimLiving(EntityLiving target, EntityPlayer player, ItemStack item) {
        Entity holder = holderOf(target);
        if (holder == null || holder instanceof EntityPlayer || !canAttach(target, player)) return false;
        if (!target.world.isRemote) {
            detach(target);
            tieLiving(target, player, true);
            if (!player.capabilities.isCreativeMode) item.shrink(1);
        }
        return true;
    }

    public static boolean shear(Entity target, EntityPlayer player, ItemStack tool) {
        if (!cutConnections(target, player.getSoundCategory())) return false;
        if (!target.world.isRemote) tool.damageItem(1, player);
        return true;
    }

    public static boolean cutConnections(Entity target, SoundCategory category) {
        List<Entity> linked = leashedNear(target, target);
        boolean ownLeash = holderOf(target) != null;
        if (linked.isEmpty() && !ownLeash) return false;
        if (!target.world.isRemote) {
            if (ownLeash) detach(target);
            for (Entity source : linked) detach(source);
            target.world.playSound(null, target.getPosition(), FFDSounds.SHEARS_SNIP, category, 1.0F, 1.0F);
        }
        return true;
    }

    static void detach(Entity source) {
        Entity holder = holderOf(source);
        if (source instanceof EntityBoat) FFDBoatLeashes.clear((EntityBoat) source, true);
        else {
            ((EntityLiving) source).clearLeashed(true, true);
            resetMotion(source);
        }
        if (holder instanceof EntityLeashKnot) removeEmptyKnot((EntityLeashKnot) holder);
    }

    public static void removeEmptyKnot(EntityLeashKnot knot) {
        if (leashedNear(knot, knot).isEmpty()) knot.setDead();
    }

    public static boolean rebind(List<Entity> sources, Entity holder) {
        boolean transferred = false;
        for (Entity source : sources) {
            if (!canAttach(source, holder)) continue;
            if (!holder.world.isRemote) {
                if (source instanceof EntityBoat) FFDBoatLeashes.setHolder((EntityBoat) source, holder);
                else {
                    ((EntityLiving) source).setLeashHolder(holder, true);
                    resetMotion(source);
                }
            }
            transferred = true;
        }
        return transferred;
    }

    static boolean canAttach(Entity source, Entity holder) {
        return source != holder && source.isEntityAlive() && source.world == holder.world && !(source instanceof IMob)
                && centerDistance(source, holder) <= (source instanceof EntityHappyGhast ? 16.0D : 12.0D);
    }

    @Nullable
    public static Entity holderOf(Entity source) {
        if (source instanceof EntityBoat) return FFDBoatLeashes.getHolder((EntityBoat) source);
        if (source instanceof EntityLiving && ((EntityLiving) source).getLeashed()) return ((EntityLiving) source).getLeashHolder();
        return null;
    }

    public static List<Entity> leashedNear(Entity target, Entity holder) {
        AxisAlignedBB box = target.getEntityBoundingBox();
        return leashedInArea(target.world, new Vec3d((box.minX + box.maxX) * 0.5D,
                (box.minY + box.maxY) * 0.5D, (box.minZ + box.maxZ) * 0.5D), holder);
    }

    public static List<Entity> leashedInArea(World world, Vec3d center, Entity holder) {
        AxisAlignedBB area = new AxisAlignedBB(center.x - 16.0D, center.y - 16.0D, center.z - 16.0D,
                center.x + 16.0D, center.y + 16.0D, center.z + 16.0D);
        return world.getEntitiesWithinAABB(Entity.class, area, source -> source != null && holderOf(source) == holder);
    }

    public static void tieLiving(EntityLiving entity, Entity holder, boolean synchronize) {
        if (!entity.world.isRemote) LEASH_MOTION.remove(entity);
        entity.setLeashHolder(holder, synchronize);
        if (!entity.world.isRemote) entity.playSound(FFDSounds.LEAD_TIED, 1.0F, 1.0F);
    }

    public static void untieLiving(EntityLiving entity, boolean synchronize, boolean drop) {
        Entity holder = entity.getLeashHolder();
        entity.clearLeashed(synchronize, drop);
        if (!entity.world.isRemote) {
            LEASH_MOTION.remove(entity);
            entity.playSound(FFDSounds.LEAD_UNTIED, 1.0F, 1.0F);
            FFDVibrations.emit(entity.world, FFDVibrations.Event.ENTITY_INTERACT, entity.getPosition(), holder, null);
        }
    }

    public static float snapDistance(EntityLiving entity) {
        return entity instanceof EntityHappyGhast ? 16.0F : 12.0F;
    }

    public static float distance(EntityLiving entity) {
        Entity holder = entity.getLeashHolder();
        return holder == null ? 0 : (float) centerDistance(entity, holder);
    }

    static double centerDistance(Entity entity, Entity holder) {
        AxisAlignedBB source = entity.getEntityBoundingBox();
        AxisAlignedBB target = holder.getEntityBoundingBox();
        double x = (target.minX + target.maxX - source.minX - source.maxX) * 0.5D;
        double y = (target.minY + target.maxY - source.minY - source.maxY) * 0.5D;
        double z = (target.minZ + target.maxZ - source.minZ - source.maxZ) * 0.5D;
        return Math.sqrt(x * x + y * y + z * z);
    }

    public static void snapLiving(EntityLiving entity, boolean synchronize, boolean drop) {
        Entity holder = entity.getLeashHolder();
        if (!entity.world.isRemote) {
            LEASH_MOTION.remove(entity);
            if (holder != null) holder.playSound(FFDSounds.LEAD_BREAK, 1.0F, 1.0F);
        }
        entity.clearLeashed(synchronize, drop);
    }

    public static boolean pullCreature(EntityLiving entity, Entity holder) {
        boolean pulled = pull(entity, holder);
        if (entity instanceof EntityHappyGhast) {
            if (pulled) entity.getNavigator().clearPath();
            return true;
        }
        return pulled;
    }

    static void tickAllay(EntityLiving entity) {
        Entity holder = entity.getLeashHolder();
        if (!entity.getLeashed() || holder == null || holder.world != entity.world) {
            LEASH_MOTION.remove(entity);
        } else if (centerDistance(entity, holder) > snapDistance(entity)) {
            snapLiving(entity, true, true);
        } else {
            pull(entity, holder);
        }
    }

    static void resetMotion(Entity entity) {
        LEASH_MOTION.remove(entity);
    }

    public static boolean usesQuadLeash(Entity source, Entity holder) {
        return source instanceof EntityBoat && holder instanceof EntityHappyGhast;
    }

    public static Vec3d boatLeashOffset(EntityBoat boat, int point) {
        Vec3d side = QUAD_ATTACHMENTS[point];
        return new Vec3d(side.x * 0.764D * boat.width, 0.88D * boat.height, side.z * 1.28D * boat.width);
    }

    public static Vec3d ghastLeashOffset(EntityHappyGhast ghast, int point) {
        Vec3d side = QUAD_ATTACHMENTS[point];
        return new Vec3d(side.x * 0.9375D * ghast.width, 0.03125D * ghast.height,
                (side.z * 0.875D - 0.03125D) * ghast.width);
    }

    public static Vec3d rotateAttachment(Vec3d offset, float angle) {
        long index = Math.round(Math.abs((double) angle) * 10430.378350470453D);
        float sin = (float) Math.sin((index & 65535L) / 10430.378350470453D);
        float cos = (float) Math.sin(((index + 16384L) & 65535L) / 10430.378350470453D);
        if (angle < 0.0F) sin = -sin;
        return new Vec3d(offset.x * cos + offset.z * sin, offset.y, offset.z * cos - offset.x * sin);
    }

    static boolean pull(Entity entity, Entity holder) {
        double restLength = entity instanceof EntityHappyGhast ? 10.0D : 6.0D;
        LeashMotion motion = LEASH_MOTION.get(entity);
        if (motion != null && motion.holderId != holder.getEntityId()) {
            LEASH_MOTION.remove(entity);
            motion = null;
        }
        boolean quad = usesQuadLeash(entity, holder);
        boolean pulled = false;
        if (centerDistance(entity, holder) > restLength - holder.width - entity.width) {
            float yaw = -entity.rotationYaw * 0.017453292F;
            float holderYaw = -holder.rotationYaw * 0.017453292F;
            Vec3d delta = holder.getPositionVector().subtract(entity.getPositionVector());
            Vec3d force = Vec3d.ZERO;
            double torque = 0.0D;
            int count = quad ? 4 : 1;
            for (int point = 0; point < count; point++) {
                Vec3d local = quad ? scaledAttachment(entity, QUAD_ATTACHMENTS[point])
                        : new Vec3d(0.0D, entity.height * 0.5D, entity.width * 0.5D);
                Vec3d attachment = rotateAttachment(local, yaw);
                Vec3d target = quad ? rotateAttachment(scaledAttachment(holder, QUAD_ATTACHMENTS[point]), holderYaw)
                        : new Vec3d(0.0D, holder.height * 0.5D, 0.0D);
                Vec3d displacement = delta.add(target).subtract(attachment);
                double length = Math.sqrt(displacement.lengthSquared());
                if (length < restLength) continue;
                pulled = true;
                Vec3d tension = displacement.scale((length - restLength) / length);
                torque += attachment.z * tension.x - attachment.x * tension.z;
                boolean noMovement = entity instanceof EntityLiving && ((EntityLiving) entity).isAIDisabled();
                double dot = entity.motionX * tension.x + entity.motionY * tension.y + entity.motionZ * tension.z;
                force = force.add(tension.scale(noMovement || dot >= 0.0D ? (double) 0.3F : 1.0D));
            }
            if (pulled) {
                if (motion == null) {
                    motion = new LeashMotion(holder.getEntityId());
                    LEASH_MOTION.put(entity, motion);
                }
                motion.angular += 10.0D * torque / count;
                applyForce(entity, holder, force.scale(1.0D / count));
            }
        }
        if (motion != null) {
            entity.rotationYaw = (float) (entity.rotationYaw - motion.angular);
            motion.angular *= angularFriction(entity);
        }
        return pulled;
    }

    public static Vec3d scaledAttachment(Entity entity, Vec3d offset) {
        return new Vec3d(offset.x * entity.width, offset.y * entity.height, offset.z * entity.width);
    }

    public static void applyForce(Entity entity, Entity holder, Vec3d force) {
        boolean holderNoMovement = holder instanceof EntityLiving && ((EntityLiving) holder).isAIDisabled();
        entity.motionX += force.x * 0.8D + ((holderNoMovement ? 0.0D : holder.motionX) - entity.motionX) * 0.11D;
        entity.motionY += force.y * 0.2D + ((holderNoMovement ? 0.0D : holder.motionY) - entity.motionY) * 0.11D;
        entity.motionZ += force.z * 0.8D + ((holderNoMovement ? 0.0D : holder.motionZ) - entity.motionZ) * 0.11D;
        if (entity.motionY > -0.5D && entity.fallDistance > 1.0F) entity.fallDistance = 1.0F;
    }

    public static float angularFriction(Entity entity) {
        if (entity.onGround) {
            BlockPos pos = new BlockPos(entity.posX, entity.posY - 0.500001F, entity.posZ);
            IBlockState ground = entity.world.getBlockState(pos);
            return ground.getBlock().getSlipperiness(ground, entity.world, pos, entity) * 0.91F;
        }
        return entity.isInWater() || entity.isInLava() ? 0.8F : 0.91F;
    }

    private static final class LeashMotion {
        private final int holderId;
        private double angular;

        private LeashMotion(int holderId) {
            this.holderId = holderId;
        }
    }
}
