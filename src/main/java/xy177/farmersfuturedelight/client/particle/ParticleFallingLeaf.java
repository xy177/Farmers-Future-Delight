package xy177.farmersfuturedelight.client.particle;

import java.util.Random;

import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.renderer.ActiveRenderInfo;
import net.minecraft.entity.Entity;
import net.minecraft.world.World;

abstract class ParticleFallingLeaf extends Particle {
    private static final int LIFETIME = 300;
    private static final float ACCELERATION = 0.0025F;
    private final boolean cherry;
    private final double windAngle;
    private final float spinAcceleration;
    private float spin;

    ParticleFallingLeaf(World world, double x, double y, double z, Random random, boolean cherry) {
        super(world, x, y, z);
        this.cherry = cherry;
        spin = (float) Math.toRadians(random.nextBoolean() ? -30.0D : 30.0D);
        spinAcceleration = (float) Math.toRadians(random.nextBoolean() ? -5.0D : 5.0D);
        float size = (cherry ? 1.0F : 2.0F) * (random.nextBoolean() ? 0.05F : 0.075F);
        setSize(size, size);
        particleScale = size * 10.0F;
        float phase = random.nextFloat();
        windAngle = Math.toRadians(cherry ? phase * 60.0F : 1000.0F + phase * 3000.0F);
        particleMaxAge = LIFETIME;
        particleGravity = (cherry ? 0.25F : 0.07F) * 1.2F * ACCELERATION;
        motionY = cherry ? 0.0D : -0.021F;
    }

    static boolean canSpawn(World world, double x, double y, double z) {
        Minecraft client = Minecraft.getMinecraft();
        Entity camera = client.getRenderViewEntity();
        int setting = client.gameSettings.particleSetting;
        return camera != null && setting != 2
                && ActiveRenderInfo.projectViewFromEntity(camera, 1.0F).squareDistanceTo(x, y, z) <= 32.0D * 32.0D
                && (setting != 1 || world.rand.nextInt(3) != 0);
    }

    @Override
    public void onUpdate() {
        prevPosX = posX;
        prevPosY = posY;
        prevPosZ = posZ;
        if (particleAge++ >= particleMaxAge) {
            setExpired();
            return;
        }
        double progress = particleAge / (float) LIFETIME;
        double angle = cherry ? windAngle : progress * windAngle;
        double force = cherry ? 2.0D * Math.pow(progress, 1.25D) : 10.0D * progress * progress;
        motionX += force * Math.cos(angle) * ACCELERATION;
        motionZ += force * Math.sin(angle) * ACCELERATION;
        motionY -= particleGravity;
        spin += spinAcceleration / 20.0F;
        prevParticleAngle = particleAngle;
        particleAngle += spin / 20.0F;
        move(motionX, motionY, motionZ);
        if (onGround || particleAge > 1 && (motionX == 0.0D || motionZ == 0.0D)) {
            setExpired();
        }
    }

    @Override
    public int getFXLayer() {
        return 1;
    }
}
