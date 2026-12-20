package xy177.farmersfuturedelight.common.entity;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.projectile.EntityThrowable;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.item.Item;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import xy177.farmersfuturedelight.common.registry.FFDItems;
import xy177.farmersfuturedelight.common.registry.FFDSounds;

public final class EntityIceBall extends EntityThrowable {
    public EntityIceBall(World world) {
        super(world);
    }

    public EntityIceBall(World world, EntityLivingBase thrower) {
        super(world, thrower);
    }

    public EntityIceBall(World world, double x, double y, double z) {
        super(world, x, y, z);
    }

    @Override
    protected void entityInit() {
    }

    @Override
    protected void onImpact(RayTraceResult hit) {
        if (world.isRemote) return;
        if (hit.entityHit != null) {
            double speed = Math.sqrt(motionX * motionX + motionY * motionY + motionZ * motionZ);
            hit.entityHit.attackEntityFrom(DamageSource.causeThrownDamage(this, getThrower()),
                    (float) Math.min(Integer.MAX_VALUE, Math.ceil(speed * 1.3F)));
        }
        world.setEntityState(this, (byte) 3);
        if (!isSilent()) {
            world.playSound(null, hit.hitVec.x, hit.hitVec.y, hit.hitVec.z, FFDSounds.ICE_BALL_BREAK,
                    SoundCategory.NEUTRAL, 0.5F, 0.4F / (rand.nextFloat() * 0.4F + 0.8F));
        }
        setDead();
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void handleStatusUpdate(byte id) {
        if (id == 3) {
            for (int i = 0; i < 8; i++) {
                world.spawnParticle(EnumParticleTypes.ITEM_CRACK, posX, posY, posZ,
                        0.0D, 0.0D, 0.0D, Item.getIdFromItem(FFDItems.ICE_BALL), 0);
            }
        } else {
            super.handleStatusUpdate(id);
        }
    }
}
