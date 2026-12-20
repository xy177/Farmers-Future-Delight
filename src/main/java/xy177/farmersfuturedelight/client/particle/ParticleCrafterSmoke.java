package xy177.farmersfuturedelight.client.particle;

import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.world.World;
import xy177.farmersfuturedelight.FarmerFutureDelight;

public final class ParticleCrafterSmoke extends Particle {
    private final TextureMap textures;

    public ParticleCrafterSmoke(World world, double x, double y, double z,
                                double speedX, double speedY, double speedZ) {
        super(world, x, y, z, 0, 0, 0);
        textures = Minecraft.getMinecraft().getTextureMapBlocks();
        motionX = motionX * 0.1F + speedX;
        motionY = motionY * 0.1F + speedY;
        motionZ = motionZ * 0.1F + speedZ;
        particleGravity = -0.1F;
        particleScale *= 0.75F;
        particleMaxAge = (int) (8.0D / (rand.nextFloat() * 0.8D + 0.2D));
        setRBGColorF(186 / 255.0F, 177 / 255.0F, 194 / 255.0F);
        updateSprite();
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

        motionY -= 0.04D * particleGravity;
        move(motionX, motionY, motionZ);
        if (prevPosY == posY) {
            motionX *= 1.1D;
            motionZ *= 1.1D;
        }
        motionX *= 0.96F;
        motionY *= 0.96F;
        motionZ *= 0.96F;
        if (onGround) {
            motionX *= 0.7D;
            motionZ *= 0.7D;
        }
        updateSprite();
    }

    public void updateSprite() {
        int frame = 7 - Math.min(7, particleAge * 7 / particleMaxAge);
        setParticleTexture(textures.getAtlasSprite(FarmerFutureDelight.MODID + ":particle/generic_" + frame));
    }

    @Override
    public int getFXLayer() {
        return 1;
    }
}
