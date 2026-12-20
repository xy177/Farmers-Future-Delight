package xy177.farmersfuturedelight.common.entity;

import java.util.UUID;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityEnderCrystal;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EntityDamageSourceIndirect;
import net.minecraft.util.EntitySelectors;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.event.ForgeEventFactory;
import xy177.farmersfuturedelight.core.FFDHeightHooks;

public class EntityWindCharge extends Entity {
    private Entity owner;
    private UUID ownerId;
    private boolean leftOwner;

    public EntityWindCharge(World world) {
        super(world);
        setSize(0.3125F, 0.3125F);
        isImmuneToFire = true;
    }

    public void setOwner(Entity entity) {
        owner = entity;
        ownerId = entity == null ? null : entity.getUniqueID();
        leftOwner = false;
    }

    public Entity getOwner() {
        if (owner == null && ownerId != null && world instanceof WorldServer) {
            owner = ((WorldServer) world).getEntityFromUuid(ownerId);
        }
        return owner;
    }

    public boolean isBreezeCharge() {
        return false;
    }

    public void shoot(Vec3d direction, float speed, float uncertainty) {
        Vec3d aim = direction.normalize();
        double spread = 0.0172275D * uncertainty;
        setMotion(aim.addVector(triangle(spread), triangle(spread), triangle(spread)).scale(speed));
    }

    public void dispense(EnumFacing facing) {
        double spread = 0.11485000000000001D;
        setMotion(new Vec3d(facing.getFrontOffsetX() + triangle(spread),
                facing.getFrontOffsetY() + triangle(spread), facing.getFrontOffsetZ() + triangle(spread)));
    }

    public double triangle(double spread) {
        return (rand.nextDouble() - rand.nextDouble()) * spread;
    }

    public void setMotion(Vec3d motion) {
        motionX = motion.x;
        motionY = motion.y;
        motionZ = motion.z;
    }

    @Override
    protected void entityInit() {
    }

    @Override
    public void setPosition(double x, double y, double z) {
        super.setPosition(x, y, z);
        setEntityBoundingBox(getEntityBoundingBox().offset(0.0D, -0.15F, 0.0D));
    }

    @Override
    public void onUpdate() {
        super.onUpdate();
        Vec3d start = getPositionVector();
        if (!world.isRemote) {
            Entity shooter = getOwner();
            if ((shooter != null && shooter.isDead) || !world.isBlockLoaded(new BlockPos(this))) {
                setDead();
                return;
            }
            if (posY >= FFDHeightHooks.maxYExclusive(world) + 30) {
                burst(start);
                return;
            }
            if (!leftOwner && (shooter == null
                    || !getEntityBoundingBox().expand(motionX, motionY, motionZ).grow(1.0D)
                    .intersects(shooter.getLowestRidingEntity().getEntityBoundingBox()))) {
                leftOwner = true;
            }
        }
        if (isInWater()) {
            for (int index = 0; index < 4; index++) {
                world.spawnParticle(EnumParticleTypes.WATER_BUBBLE, posX - motionX * 0.25D,
                        posY - motionY * 0.25D, posZ - motionZ * 0.25D, motionX, motionY, motionZ);
            }
        }
        Vec3d end = start.addVector(motionX, motionY, motionZ);
        if (!world.isRemote) {
            RayTraceResult hit = findImpact(start, end);
            if (hit != null && !ForgeEventFactory.onProjectileImpact(this, hit)) {
                setPosition(hit.hitVec.x, hit.hitVec.y, hit.hitVec.z);
                if (hit.entityHit != null) {
                    Entity shooter = getOwner();
                    if (shooter instanceof EntityLivingBase) ((EntityLivingBase) shooter).setLastAttackedEntity(hit.entityHit);
                    DamageSource damage = new EntityDamageSourceIndirect("mob", this, shooter).setProjectile();
                    if (shooter instanceof EntityLivingBase && !(shooter instanceof EntityPlayer)) damage.setDifficultyScaled();
                    hit.entityHit.attackEntityFrom(damage, 1.0F);
                    burst(hit.hitVec);
                } else {
                    EnumFacing face = hit.sideHit;
                    burst(hit.hitVec.addVector(face.getFrontOffsetX() * 0.25D,
                            face.getFrontOffsetY() * 0.25D, face.getFrontOffsetZ() * 0.25D));
                }
                return;
            }
        }
        setPosition(end.x, end.y, end.z);
        doBlockCollisions();
    }

    public RayTraceResult findImpact(Vec3d start, Vec3d end) {
        RayTraceResult hit = world.rayTraceBlocks(start, end, false, true, false);
        Vec3d limit = hit == null ? end : hit.hitVec;
        double closest = start.squareDistanceTo(limit);
        Entity shooter = getOwner();
        for (Entity candidate : world.getEntitiesInAABBexcluding(this,
                getEntityBoundingBox().expand(motionX, motionY, motionZ).grow(1.0D),
                entity -> EntitySelectors.NOT_SPECTATING.apply(entity) && entity.canBeCollidedWith()
                        && !(entity instanceof EntityEnderCrystal))) {
            if (!leftOwner && shooter != null && candidate.getLowestRidingEntity() == shooter.getLowestRidingEntity()) continue;
            RayTraceResult intersection = candidate.getEntityBoundingBox().grow(0.3F).calculateIntercept(start, limit);
            if (intersection != null && start.squareDistanceTo(intersection.hitVec) < closest) {
                closest = start.squareDistanceTo(intersection.hitVec);
                hit = new RayTraceResult(candidate, intersection.hitVec);
            }
        }
        return hit;
    }

    @Override
    public boolean isInRangeToRenderDist(double distanceSq) {
        if (!isBreezeCharge() && ticksExisted < 2 && distanceSq < 12.25D) return false;
        double range = getEntityBoundingBox().getAverageEdgeLength() * 256.0D;
        if (Double.isNaN(range)) range = 256.0D;
        return distanceSq < range * range;
    }

    public void burst(Vec3d center) {
        if (!world.isRemote && !isDead) {
            WindBurst.explode(world, this, center, isBreezeCharge() ? 3.0F : 1.2F, isBreezeCharge());
            setDead();
        }
    }

    @Override
    protected void readEntityFromNBT(NBTTagCompound tag) {
        ownerId = tag.hasUniqueId("Owner") ? tag.getUniqueId("Owner") : null;
        leftOwner = tag.getBoolean("LeftOwner");
    }

    @Override
    protected void writeEntityToNBT(NBTTagCompound tag) {
        if (ownerId != null) tag.setUniqueId("Owner", ownerId);
        tag.setBoolean("LeftOwner", leftOwner);
    }

    public static final class BreezeCharge extends EntityWindCharge {
        public BreezeCharge(World world) {
            super(world);
        }

        @Override
        public boolean isBreezeCharge() {
            return true;
        }
    }
}
