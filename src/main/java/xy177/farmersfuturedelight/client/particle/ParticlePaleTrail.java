package xy177.farmersfuturedelight.client.particle;

import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.Particle;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import xy177.farmersfuturedelight.FarmerFutureDelight;

@SideOnly(Side.CLIENT)
public final class ParticlePaleTrail extends Particle {
    private final Vec3d target;

    public ParticlePaleTrail(World world, Vec3d origin, Vec3d target, int color, int duration) {
        super(world, origin.x, origin.y, origin.z);
        this.target = target;
        particleMaxAge = duration;
        particleScale = 0.26F;
        setRBGColorF(channel(color >> 16), channel(color >> 8), channel(color));
        setParticleTexture(Minecraft.getMinecraft().getTextureMapBlocks()
                .getAtlasSprite(FarmerFutureDelight.MODID + ":particle/pale_trail"));
    }

    public float channel(int value) {
        return MathHelper.clamp((value & 255) * (0.875F + rand.nextFloat() * 0.25F), 0.0F, 255.0F) / 255.0F;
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
        double step = 1.0D / Math.max(1, particleMaxAge - particleAge);
        setPosition(posX + (target.x - posX) * step, posY + (target.y - posY) * step,
                posZ + (target.z - posZ) * step);
    }

    @Override
    public int getFXLayer() {
        return 1;
    }

    @Override
    public int getBrightnessForRender(float partialTicks) {
        return 15728880;
    }
}
