package xy177.farmersfuturedelight.client.particle;

import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;
import xy177.farmersfuturedelight.FarmerFutureDelight;

final class ParticleSculkShriek extends Particle {
    static final ResourceLocation SPRITE = new ResourceLocation(FarmerFutureDelight.MODID, "particle/shriek");
    private int delay;

    ParticleSculkShriek(World world, double originX, double originY, double originZ, int delay) {
        super(world, originX, originY, originZ);
        this.delay = delay;
        motionY = 0.1D;
        particleMaxAge = 30;
        particleAlpha = 0.999F;
        setParticleTexture(Minecraft.getMinecraft().getTextureMapBlocks().getAtlasSprite(SPRITE.toString()));
    }

    @Override
    public int getFXLayer() {
        return 1;
    }

    @Override
    public void onUpdate() {
        if (delay > 0) --delay;
        else super.onUpdate();
    }

    @Override
    public void renderParticle(BufferBuilder buffer, Entity camera, float partialTicks, float rotationX,
                               float rotationZ, float rotationYZ, float rotationXY, float rotationXZ) {
        if (delay > 0) return;
        float progress = MathHelper.clamp((particleAge + partialTicks) / particleMaxAge, 0.0F, 1.0F);
        float extent = progress * 0.85F * 0.75F;
        double centerX = prevPosX + (posX - prevPosX) * partialTicks - interpPosX;
        double centerY = prevPosY + (posY - prevPosY) * partialTicks - interpPosY;
        double centerZ = prevPosZ + (posZ - prevPosZ) * partialTicks - interpPosZ;
        drawSide(buffer, centerX, centerY, centerZ, extent, 1.0F - progress);
        drawSide(buffer, centerX, centerY, centerZ, -extent, 1.0F - progress);
    }

    private void drawSide(BufferBuilder buffer, double centerX, double centerY, double centerZ,
                          float extent, float alpha) {
        float rise = Math.abs(extent) * 0.5F;
        float run = Math.abs(extent) * 0.8660254F;
        vertex(buffer, centerX - extent, centerY - rise, centerZ + run, particleTexture.getMaxU(), particleTexture.getMaxV(), alpha);
        vertex(buffer, centerX - extent, centerY + rise, centerZ - run, particleTexture.getMaxU(), particleTexture.getMinV(), alpha);
        vertex(buffer, centerX + extent, centerY + rise, centerZ - run, particleTexture.getMinU(), particleTexture.getMinV(), alpha);
        vertex(buffer, centerX + extent, centerY - rise, centerZ + run, particleTexture.getMinU(), particleTexture.getMaxV(), alpha);
    }

    private void vertex(BufferBuilder buffer, double pointX, double pointY, double pointZ, float textureU,
                        float textureV, float alpha) {
        buffer.pos(pointX, pointY, pointZ).tex(textureU, textureV).color(1.0F, 1.0F, 1.0F, alpha)
                .lightmap(240, 240).endVertex();
    }
}
