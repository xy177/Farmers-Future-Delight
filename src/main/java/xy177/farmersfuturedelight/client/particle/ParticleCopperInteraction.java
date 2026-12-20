package xy177.farmersfuturedelight.client.particle;

import java.util.Random;
import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.entity.Entity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;
import xy177.farmersfuturedelight.common.block.CopperWeathering;

public final class ParticleCopperInteraction extends Particle {
    private static final String[] DEFINITIONS = {"wax_on", "wax_off", "scrape"};
    private static final ResourceLocation[] SPRITES = new ResourceLocation[DEFINITIONS.length];

    private ParticleCopperInteraction(World world, double x, double y, double z,
                                      double dx, double dy, double dz, int effect) {
        super(world, x, y, z);
        canCollide = false;
        particleScale = 0.75F * (1.0F + rand.nextFloat());
        if (effect == CopperWeathering.WAX_ON_EVENT) {
            setRBGColorF(0.91F, 0.55F, 0.08F);
        } else if (effect == CopperWeathering.WAX_OFF_EVENT) {
            setRBGColorF(1.0F, 0.9F, 1.0F);
        } else if (world.rand.nextBoolean()) {
            setRBGColorF(0.29F, 0.58F, 0.51F);
        } else {
            setRBGColorF(0.43F, 0.77F, 0.62F);
        }
        particleMaxAge = 10 + world.rand.nextInt(30);
        double horizontalScale = effect == CopperWeathering.SCRAPE_EVENT ? 0.01D : 0.005D;
        motionX = dx * horizontalScale;
        motionY = dy * 0.01D;
        motionZ = dz * horizontalScale;
        setParticleTexture(Minecraft.getMinecraft().getTextureMapBlocks().getAtlasSprite(
                SPRITES[effect - CopperWeathering.WAX_ON_EVENT].toString()));
    }

    public static void stitchSprites(TextureMap atlas) {
        for (int index = 0; index < DEFINITIONS.length; index++) {
            SPRITES[index] = ParticleWindGust.loadSprites(atlas, DEFINITIONS[index])[0];
        }
    }

    public static boolean handleWorldEvent(int event, BlockPos pos) {
        if (event < CopperWeathering.WAX_ON_EVENT || event > CopperWeathering.SCRAPE_EVENT) return false;
        Minecraft client = Minecraft.getMinecraft();
        World world = client.world;
        Entity camera = client.getRenderViewEntity();
        if (world == null || camera == null || client.gameSettings.particleSetting == 2) return true;
        Random random = world.rand;
        for (EnumFacing face : EnumFacing.values()) {
            int count = 3 + random.nextInt(3);
            int stepX = face.getFrontOffsetX();
            int stepY = face.getFrontOffsetY();
            int stepZ = face.getFrontOffsetZ();
            for (int index = 0; index < count; index++) {
                double dx = random.nextDouble() - 0.5D;
                double dy = random.nextDouble() - 0.5D;
                double dz = random.nextDouble() - 0.5D;
                double x = pos.getX() + 0.5D + (stepX == 0 ? random.nextDouble() - 0.5D : stepX * 0.55D);
                double y = pos.getY() + 0.5D + (stepY == 0 ? random.nextDouble() - 0.5D : stepY * 0.55D);
                double z = pos.getZ() + 0.5D + (stepZ == 0 ? random.nextDouble() - 0.5D : stepZ * 0.55D);
                if (camera.getDistanceSq(x, y, z) <= 1024.0D
                        && (client.gameSettings.particleSetting != 1 || random.nextInt(3) != 0)) {
                    client.effectRenderer.addEffect(new ParticleCopperInteraction(world, x, y, z,
                            stepX == 0 ? dx : 0.0D, stepY == 0 ? dy : 0.0D, stepZ == 0 ? dz : 0.0D, event));
                }
            }
        }
        return true;
    }

    @Override
    public int getFXLayer() {
        return 1;
    }

    @Override
    public int getBrightnessForRender(float partialTick) {
        int light = super.getBrightnessForRender(partialTick);
        int emission = (int) (240.0F * MathHelper.clamp((particleAge + partialTick) / particleMaxAge, 0.0F, 1.0F));
        return (light & 0xFF0000) | Math.min(240, (light & 0xFF) + emission);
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
        if (posY == prevPosY) {
            motionX *= 1.1D;
            motionZ *= 1.1D;
        }
        motionX *= 0.96F;
        motionY *= 0.96F;
        motionZ *= 0.96F;
    }
}
