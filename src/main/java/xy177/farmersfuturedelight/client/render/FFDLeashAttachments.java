package xy177.farmersfuturedelight.client.render;

import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.monster.EntityIronGolem;
import net.minecraft.entity.monster.EntityPolarBear;
import net.minecraft.entity.monster.EntitySnowman;
import net.minecraft.entity.passive.EntityChicken;
import net.minecraft.entity.passive.EntityCow;
import net.minecraft.entity.passive.EntityDonkey;
import net.minecraft.entity.passive.EntityHorse;
import net.minecraft.entity.passive.EntityLlama;
import net.minecraft.entity.passive.EntityMooshroom;
import net.minecraft.entity.passive.EntityMule;
import net.minecraft.entity.passive.EntityOcelot;
import net.minecraft.entity.passive.EntityParrot;
import net.minecraft.entity.passive.EntityPig;
import net.minecraft.entity.passive.EntityRabbit;
import net.minecraft.entity.passive.EntitySheep;
import net.minecraft.entity.passive.EntitySkeletonHorse;
import net.minecraft.entity.passive.EntityWolf;
import net.minecraft.entity.passive.EntityZombieHorse;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import xy177.farmersfuturedelight.common.FFDConfig;
import xy177.farmersfuturedelight.common.entity.EntityAllay;
import xy177.farmersfuturedelight.common.entity.EntityBee;
import xy177.farmersfuturedelight.common.entity.EntityCamel;
import xy177.farmersfuturedelight.common.entity.EntityCat;
import xy177.farmersfuturedelight.common.entity.EntityCopperGolem;
import xy177.farmersfuturedelight.common.entity.EntityFox;
import xy177.farmersfuturedelight.common.entity.EntityStrider;
import xy177.farmersfuturedelight.common.entity.EntitySulfurCube;
import xy177.farmersfuturedelight.common.entity.EntityTraderLlama;

final class FFDLeashAttachments {
    private FFDLeashAttachments() {
    }

    static Vec3d mobOffset(EntityLiving mob, float partial) {
        if (mob instanceof EntityCamel) return camelOffset((EntityCamel) mob, partial);
        if (mob instanceof EntitySulfurCube) return new Vec3d(0.0D, mob.height * 0.5F, 0.0D);

        float eye = eyeHeight(mob);
        float width = width(mob);
        float forward = width * 0.4F;
        if (mob instanceof EntityAllay) return new Vec3d(0.0D, eye * 0.6D, width * 0.1D);
        if (mob instanceof EntityBee) return new Vec3d(0.0D, eye * 0.5F, width * 0.2F);
        if (mob instanceof EntityLlama) return new Vec3d(0.0D, eye * 0.75D, width * 0.5D);
        if (mob instanceof EntityCopperGolem) return new Vec3d(0.0D, eye * 0.75F, 0.0D);
        if (mob instanceof EntityIronGolem) return new Vec3d(0.0D, eye * 0.875F, forward);
        if (mob instanceof EntitySnowman) return new Vec3d(0.0D, eye * 0.75F, forward);
        if (mob instanceof EntityFox) return new Vec3d(0.0D, eye * 0.55F, forward);
        if (mob instanceof EntityParrot || mob instanceof EntityOcelot && !(mob instanceof EntityCat)) {
            return new Vec3d(0.0D, eye * 0.5F, forward);
        }
        if (mob instanceof EntityPig || mob instanceof EntityRabbit || mob instanceof EntityWolf || mob instanceof EntityStrider) {
            return new Vec3d(0.0D, eye * 0.6F, forward);
        }
        return new Vec3d(0.0D, eye, forward);
    }

    public static float eyeHeight(EntityLiving mob) {
        Class<?> type = mob.getClass();
        if (type == EntityRabbit.class && !mob.isChild()) return 0.59F;
        if (type == EntityCat.class && !mob.isChild()) return 0.35F;
        if (mob.isChild() && FFDConfig.modernBabyModels) {
            if (type == EntitySheep.class) return 0.65625F;
            if (type == EntityCow.class || type == EntityMooshroom.class) return 0.69F;
            if (type == EntityPig.class) return 0.40625F;
            if (type == EntityChicken.class) return 0.28125F;
            if (type == EntityRabbit.class) return 0.39F;
            if (type == EntityWolf.class || type == EntityOcelot.class || type == EntityCat.class
                    || type == EntityPolarBear.class) return 0.34375F;
            if (type == EntityHorse.class || type == EntitySkeletonHorse.class || type == EntityZombieHorse.class) {
                return 1.52F * 0.7F;
            }
            if (type == EntityDonkey.class) return 1.425F * 0.5F;
            if (type == EntityMule.class) return 1.52F * 0.5F;
            if (type == EntityLlama.class || type == EntityTraderLlama.class) return 1.7765F * 0.5F;
        }
        return mob.getEyeHeight();
    }

    public static float width(EntityLiving mob) {
        Class<?> type = mob.getClass();
        if (type == EntityRabbit.class && !mob.isChild()) return 0.49F;
        if (mob.isChild() && FFDConfig.modernBabyModels) {
            if (type == EntityChicken.class) return 0.3F;
            if (type == EntityRabbit.class) return 0.24F;
            if (type == EntityHorse.class || type == EntitySkeletonHorse.class || type == EntityZombieHorse.class) {
                return 1.3964844F * 0.7F;
            }
            if (type == EntityDonkey.class || type == EntityMule.class) return 1.3964844F * 0.5F;
        }
        return mob.width;
    }

    public static Vec3d camelOffset(EntityCamel camel, float partial) {
        boolean baby = camel.isChild();
        boolean sitting = camel.isSitting();
        float ageScale = baby ? 0.6F : 1.0F;
        float height = camel.height - (baby ? 0.09375F : 0.375F);
        float drop = (1.43F - 0.2F) * ageScale;
        int duration = sitting ? EntityCamel.SIT_TICKS : EntityCamel.STAND_TICKS;
        int midpoint = sitting ? 28 : 24;
        float elapsed = MathHelper.clamp(camel.getPoseTicks() + partial, 0.0F, duration);
        float start = sitting ? drop : -drop;
        float middle = sitting ? drop * 0.5F : -drop * 0.4F;
        float motion = elapsed < midpoint ? start + (middle - start) * elapsed / midpoint
                : middle * (duration - elapsed) / (duration - midpoint);
        return new Vec3d(0.0D, height + motion - (sitting ? 0.0F : 0.2F * ageScale), camel.width * 0.56F);
    }
}
