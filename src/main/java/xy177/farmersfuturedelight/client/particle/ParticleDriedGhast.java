package xy177.farmersfuturedelight.client.particle;

import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.Particle;
import net.minecraft.world.World;
import xy177.farmersfuturedelight.FarmerFutureDelight;

public final class ParticleDriedGhast extends Particle {
    public ParticleDriedGhast(World world, double x, double y, double z, double speedY) {
        super(world, x, y, z, 0, speedY, 0);
        setSize(0.02F, 0.02F);
        motionX *= 0.02D;
        motionY *= 0.02D;
        motionZ *= 0.02D;
        particleScale *= 0.5F + rand.nextFloat() * 0.6F;
        particleMaxAge = (int) (20.0D / (rand.nextFloat() * 0.8D + 0.2D));
        canCollide = false;
        setParticleTexture(Minecraft.getMinecraft().getTextureMapBlocks()
                .getAtlasSprite(FarmerFutureDelight.MODID + ":particle/glint"));
    }

    @Override
    public int getFXLayer() {
        return 1;
    }
}
