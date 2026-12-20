package xy177.farmersfuturedelight.client.particle;

import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;

public final class ParticleSoulFlame extends Particle {
    private final float flameScale;

    private ParticleSoulFlame(World world, double x, double y, double z, String texture) {
        this(world, x, y, z, 0, 0, 0, 1, texture);
    }

    private ParticleSoulFlame(World world, double x, double y, double z,
                              double dx, double dy, double dz, float scale, String texture) {
        super(world, x, y, z, dx, dy, dz);
        motionX = motionX * 0.01F + dx;
        motionY = motionY * 0.01F + dy;
        motionZ = motionZ * 0.01F + dz;
        posX += (rand.nextFloat() - rand.nextFloat()) * 0.05F;
        posY += (rand.nextFloat() - rand.nextFloat()) * 0.05F;
        posZ += (rand.nextFloat() - rand.nextFloat()) * 0.05F;
        flameScale = particleScale * scale;
        particleMaxAge = (int) (8.0D / (rand.nextDouble() * 0.8D + 0.2D)) + 4;
        setParticleTexture(Minecraft.getMinecraft().getTextureMapBlocks().getAtlasSprite(
                "farmers_future_delight:particle/" + texture));
    }

    public static ParticleSoulFlame create(World world, double x, double y, double z) {
        return new ParticleSoulFlame(world, x, y, z, "soul_fire_flame");
    }

    public static ParticleSoulFlame createCopper(World world, double x, double y, double z) {
        return new ParticleSoulFlame(world, x, y, z, "copper_fire_flame");
    }

    static ParticleSoulFlame createTrial(World world, double x, double y, double z,
                                        double dx, double dy, double dz, boolean ominous, boolean small) {
        return new ParticleSoulFlame(world, x, y, z, dx, dy, dz, small ? 0.5F : 1,
                ominous ? "soul_fire_flame" : "flame");
    }

    @Override
    public int getFXLayer() {
        return 1;
    }

    @Override
    public void move(double x, double y, double z) {
        setBoundingBox(getBoundingBox().offset(x, y, z));
        resetPositionToBB();
    }

    @Override
    public void renderParticle(BufferBuilder buffer, Entity entity, float partialTicks,
                               float rotationX, float rotationZ, float rotationYZ,
                               float rotationXY, float rotationXZ) {
        float progress = (particleAge + partialTicks) / particleMaxAge;
        particleScale = flameScale * (1.0F - progress * progress * 0.5F);
        super.renderParticle(buffer, entity, partialTicks, rotationX, rotationZ,
                rotationYZ, rotationXY, rotationXZ);
    }

    @Override
    public int getBrightnessForRender(float partialTicks) {
        float progress = MathHelper.clamp((particleAge + partialTicks) / particleMaxAge, 0.0F, 1.0F);
        int brightness = super.getBrightnessForRender(partialTicks);
        return Math.min(240, (brightness & 255) + (int) (progress * 240.0F)) | brightness & 0xFF0000;
    }

    @Override
    public void onUpdate() {
        prevPosX = posX;
        prevPosY = posY;
        prevPosZ = posZ;
        if (particleAge++ >= particleMaxAge) setExpired();
        move(motionX, motionY, motionZ);
        motionX *= 0.96D;
        motionY *= 0.96D;
        motionZ *= 0.96D;
        if (onGround) {
            motionX *= 0.7D;
            motionZ *= 0.7D;
        }
    }
}
