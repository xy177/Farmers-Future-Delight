package xy177.farmersfuturedelight.common.potion;

import java.lang.reflect.Method;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.EntitySilverfish;
import net.minecraft.entity.monster.EntitySlime;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.event.entity.living.PotionEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.ObfuscationReflectionHelper;
import net.minecraftforge.fml.common.eventhandler.Event;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.entity.WindBurst;
import xy177.farmersfuturedelight.common.registry.FFDPotions;
import xy177.farmersfuturedelight.common.registry.FFDRaidContent;
import xy177.farmersfuturedelight.common.registry.FFDSounds;

@Mod.EventBusSubscriber(modid = FarmerFutureDelight.MODID)
public final class FFDTrialEffects {
    private FFDTrialEffects() {
    }

    public static void defineKey() {
    }

    public static void initialize(EntityLivingBase entity) {
    }

    public static void updateParticles(EntityLivingBase entity) {
    }

    public static int particleMask(EntityLivingBase entity) {
        int mask = 0;
        for (PotionEffect effect : entity.getActivePotionEffects()) {
            if (!effect.doesShowParticles()) continue;
            Potion potion = effect.getPotion();
            mask |= potion == FFDPotions.INFESTED ? 1 : potion == FFDPotions.OOZING ? 2
                    : potion == FFDPotions.WEAVING ? 4 : potion == FFDPotions.WIND_CHARGED ? 8
                    : potion == FFDRaidContent.TRIAL_OMEN ? 16 : 32;
        }
        return mask;
    }

    public static void spawnEffectParticle(World world, EnumParticleTypes type, double x, double y, double z,
                                           double red, double green, double blue, int[] args, EntityLivingBase entity) {
        int mask = particleMask(entity);
        if (world.isRemote && (mask & 31) != 0) {
            if (!entity.isInvisible() && world.rand.nextBoolean()) return;
            int choice = world.rand.nextInt(Integer.bitCount(mask));
            while (choice-- > 0) mask &= mask - 1;
            int selected = Integer.lowestOneBit(mask);
            if (selected != 32) {
                FarmerFutureDelight.proxy.spawnTrialEffectParticle(world, x, y, z, selected);
                return;
            }
        }
        world.spawnParticle(type, x, y, z, red, green, blue, args);
    }

    @SubscribeEvent
    public static void onApplicable(PotionEvent.PotionApplicableEvent event) {
        EntityLivingBase entity = event.getEntityLiving();
        Potion potion = event.getPotionEffect().getPotion();
        if (potion == FFDPotions.INFESTED && entity instanceof EntitySilverfish
                || potion == FFDPotions.OOZING && entity instanceof EntitySlime) {
            event.setResult(Event.Result.DENY);
        }
    }

    public static boolean onHurt(boolean damaged, EntityLivingBase entity) {
        World world = entity.world;
        Random random = entity.getRNG();
        if (!damaged || world.isRemote || !entity.isPotionActive(FFDPotions.INFESTED)
                || random.nextFloat() > 0.1F) return damaged;
        int count = 1 + random.nextInt(2);
        for (int i = 0; i < count; i++) {
            EntitySilverfish fish = new EntitySilverfish(world);
            Vec3d look = entity.getLookVec();
            float yaw = (random.nextFloat() - 0.5F) * (float) Math.PI;
            Vec3d motion = new Vec3d(look.x * 0.3D, look.y * 0.45D, look.z * 0.3D).rotateYaw(yaw);
            fish.setLocationAndAngles(entity.posX, entity.posY + entity.height / 2.0D, entity.posZ,
                    world.rand.nextFloat() * 360.0F, 0.0F);
            fish.motionX = motion.x;
            fish.motionY = motion.y;
            fish.motionZ = motion.z;
            if (world.spawnEntity(fish)) fish.playSound(FFDSounds.TRIAL_SILVERFISH_HURT, 1.0F,
                    1.0F + (random.nextFloat() - random.nextFloat()) * 0.2F);
        }
        return damaged;
    }

    public static void onRemoval(Entity removed) {
        if (removed.world.isRemote || removed.isDead || !(removed instanceof EntityLivingBase)) return;
        EntityLivingBase entity = (EntityLivingBase) removed;
        if (entity.getHealth() > 0.0F) return;
        if (entity.isPotionActive(FFDPotions.OOZING)) spawnSlimes(entity);
        if (entity.isPotionActive(FFDPotions.WEAVING) && (entity instanceof EntityPlayer
                || ForgeEventFactory.getMobGriefingEvent(entity.world, entity))) spawnWebs(entity);
        if (entity.isPotionActive(FFDPotions.WIND_CHARGED)) {
            Vec3d center = new Vec3d(entity.posX, entity.posY + entity.height / 2.0D, entity.posZ);
            WindBurst.deathBurst(entity, center, 3.0F + entity.getRNG().nextFloat() * 2.0F);
        }
    }

    public static void spawnSlimes(EntityLivingBase entity) {
        World world = entity.world;
        int limit = world.getGameRules().getInt("maxEntityCramming");
        int count = 2;
        if (limit > 0) {
            int nearby = world.getEntitiesWithinAABB(EntitySlime.class, entity.getEntityBoundingBox().grow(2.0D),
                    slime -> slime.isEntityAlive()).size();
            count = Math.min(count, Math.max(0, limit - nearby));
        }
        for (int i = 0; i < count; i++) {
            EntitySlime slime = new EntitySlime(world);
            SlimeSize.set(slime, 2);
            slime.setLocationAndAngles(entity.posX, entity.posY + 0.5D, entity.posZ,
                    world.rand.nextFloat() * 360.0F, 0.0F);
            world.spawnEntity(slime);
        }
    }

    public static void spawnWebs(EntityLivingBase entity) {
        World world = entity.world;
        Random random = entity.getRNG();
        BlockPos center = entity.getPosition();
        Set<BlockPos> positions = new HashSet<>();
        int count = 2 + random.nextInt(2);
        for (int i = 0; i < 15 && positions.size() < count; i++) {
            BlockPos pos = center.add(random.nextInt(3) - 1, random.nextInt(3) - 1, random.nextInt(3) - 1);
            if (world.isBlockLoaded(pos) && world.getBlockState(pos).getBlock().isReplaceable(world, pos)
                    && world.isSideSolid(pos.down(), EnumFacing.UP)) positions.add(pos);
        }
        for (BlockPos pos : positions) {
            if (world.setBlockState(pos, Blocks.WEB.getDefaultState(), 3)) world.playEvent(3018, pos, 0);
        }
    }

    public static double webMultiplier(double original, Entity entity) {
        if (!(entity instanceof EntityLivingBase) || !((EntityLivingBase) entity).isPotionActive(FFDPotions.WEAVING)) {
            return original;
        }
        return original == 0.25D ? 0.5D : 0.25D;
    }

    private static final class SlimeSize {
        private static final Method SET = ObfuscationReflectionHelper.findMethod(EntitySlime.class,
                "func_70799_a", void.class, int.class, boolean.class);

        static void set(EntitySlime slime, int size) {
            try {
                SET.invoke(slime, size, true);
            } catch (ReflectiveOperationException exception) {
                throw new IllegalStateException("Cannot set slime size", exception);
            }
        }
    }
}
