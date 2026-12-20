package xy177.farmersfuturedelight.client.particle;

import java.util.Random;

import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.Particle;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;
import xy177.farmersfuturedelight.FarmerFutureDelight;

public final class ParticleFirefly extends Particle {
    private static final ResourceLocation SPRITE = new ResourceLocation(FarmerFutureDelight.MODID, "particle/firefly");

    private ParticleFirefly(World world, double x, double y, double z, Random random) {
        super(world, x, y, z, 0.5D - random.nextDouble(), 0.0D, 0.5D - random.nextDouble());
        canCollide = true;
        motionX *= 0.8D;
        motionY *= 0.8D;
        motionZ *= 0.8D;
        particleScale *= 1.125F;
        particleMaxAge = 36 + random.nextInt(145);
        particleAlpha = 0.0F;
        setParticleTexture(Minecraft.getMinecraft().getTextureMapBlocks().getAtlasSprite(SPRITE.toString()));
    }

    public static void spawn(World world, double x, double y, double z, Random random) {
        Minecraft minecraft = Minecraft.getMinecraft();
        if (minecraft.gameSettings.particleSetting < 2
                && (minecraft.gameSettings.particleSetting == 0 || random.nextInt(3) != 0)) {
            minecraft.effectRenderer.addEffect(new ParticleFirefly(world, x, y, z, random));
        }
    }

    @Override
    public int getFXLayer() {
        return 1;
    }

    @Override
    public int getBrightnessForRender(float partialTicks) {
        return (int) (255.0F * fade(particleAge + partialTicks, 0.1F, 0.3F));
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
        move(motionX, motionY, motionZ);
        motionX *= 0.96D;
        motionY *= 0.96D;
        motionZ *= 0.96D;
        if (onGround) {
            motionX *= 0.7D;
            motionZ *= 0.7D;
        }
        if (!world.isAirBlock(new BlockPos(posX, posY, posZ))) {
            setExpired();
            return;
        }
        particleAlpha = fade(particleAge, 0.3F, 0.5F);
        if (particleAge == 1 || rand.nextDouble() > 0.95D) {
            motionX += rand.nextDouble() * 0.1D - 0.05D;
            motionY += rand.nextDouble() * 0.1D - 0.05D;
            motionZ += rand.nextDouble() * 0.1D - 0.05D;
        }
    }

    public float fade(float age, float fadeOut, float fadeIn) {
        float progress = MathHelper.clamp(age / particleMaxAge, 0.0F, 1.0F);
        if (progress >= 1.0F - fadeOut) {
            return (1.0F - progress) / fadeOut;
        }
        return Math.min(1.0F, progress / fadeIn);
    }
}
