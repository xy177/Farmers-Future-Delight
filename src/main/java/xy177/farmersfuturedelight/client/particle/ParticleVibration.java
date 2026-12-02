package xy177.farmersfuturedelight.client.particle;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.Collections;
import java.util.function.Function;
import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.renderer.texture.TextureUtil;
import net.minecraft.client.resources.IResource;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import xy177.farmersfuturedelight.FarmerFutureDelight;

@SideOnly(Side.CLIENT)
public final class ParticleVibration extends Particle {
    private static final int FRAMES = 7;
    private static final int SIZE = 18;
    private static final ResourceLocation TEXTURE = new ResourceLocation(FarmerFutureDelight.MODID,
            "textures/particle/vibration.png");
    private final Vec3d target;
    private final float yaw;
    private final float pitch;

    public ParticleVibration(World world, Vec3d origin, Vec3d target, int ticks) {
        super(world, origin.x, origin.y, origin.z);
        this.target = target;
        particleMaxAge = ticks;
        Vec3d delta = origin.subtract(target);
        yaw = (float) MathHelper.atan2(delta.x, delta.z);
        pitch = (float) MathHelper.atan2(delta.y, Math.sqrt(delta.x * delta.x + delta.z * delta.z)) + (float) (Math.PI / 2);
        setParticleTexture(sprite(0));
    }

    public static void stitchSprites(TextureMap atlas) {
        for (int frame = 0; frame < FRAMES; frame++) {
            atlas.setTextureEntry(new VibrationFrame(frame, atlas.getMipmapLevels()));
        }
    }

    private static ResourceLocation frameName(int frame) {
        return new ResourceLocation(FarmerFutureDelight.MODID, "particle/vibration_frame_" + frame);
    }

    private static TextureAtlasSprite sprite(int frame) {
        return Minecraft.getMinecraft().getTextureMapBlocks().getAtlasSprite(frameName(frame).toString());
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
        double step = 1.0D / (particleMaxAge - particleAge + 1);
        setPosition(posX + (target.x - posX) * step, posY + (target.y - posY) * step,
                posZ + (target.z - posZ) * step);
        setParticleTexture(sprite(particleAge % FRAMES));
    }

    @Override
    public int getFXLayer() {
        return 1;
    }

    @Override
    public void renderParticle(BufferBuilder buffer, Entity player, float partial, float rotationX, float rotationZ,
                               float rotationYZ, float rotationXY, float rotationXZ) {
        double x = prevPosX + (posX - prevPosX) * partial - interpPosX;
        double y = prevPosY + (posY - prevPosY) * partial - interpPosY;
        double z = prevPosZ + (posZ - prevPosZ) * partial - interpPosZ;
        float swing = MathHelper.sin((particleAge + partial - (float) (2.0D * Math.PI)) * 0.05F) * 2.0F;
        quad(buffer, x, y, z, yaw, -swing, partial);
        quad(buffer, x, y, z, yaw - (float) Math.PI, swing, partial);
    }

    private void quad(BufferBuilder buffer, double x, double y, double z, float angle, float swing, float partial) {
        float minU = particleTexture.getMinU();
        float minV = particleTexture.getMinV();
        float maxU = particleTexture.getInterpolatedU(16.0D * SIZE / particleTexture.getIconWidth());
        float maxV = particleTexture.getInterpolatedV(16.0D * SIZE / particleTexture.getIconHeight());
        int sky = getBrightnessForRender(partial) >> 16 & 65535;
        vertex(buffer, x, y, z, -0.3D, -0.3D, angle, swing, maxU, maxV, sky);
        vertex(buffer, x, y, z, -0.3D, 0.3D, angle, swing, maxU, minV, sky);
        vertex(buffer, x, y, z, 0.3D, 0.3D, angle, swing, minU, minV, sky);
        vertex(buffer, x, y, z, 0.3D, -0.3D, angle, swing, minU, maxV, sky);
    }

    private void vertex(BufferBuilder buffer, double x, double y, double z, double dx, double dy,
                        float yaw, float swing, float u, float v, int sky) {
        Vec3d offset = new Vec3d(dx, dy, 0.0D).rotateYaw(swing).rotatePitch(-pitch).rotateYaw(yaw);
        buffer.pos(x + offset.x, y + offset.y, z + offset.z).tex(u, v)
                .color(1.0F, 1.0F, 1.0F, 1.0F).lightmap(sky, 240).endVertex();
    }

    private static final class VibrationFrame extends TextureAtlasSprite {
        private final int frame;
        private final int mipmapLevels;

        private VibrationFrame(int frame, int mipmapLevels) {
            super(frameName(frame).toString());
            this.frame = frame;
            this.mipmapLevels = mipmapLevels;
        }

        @Override
        public boolean hasCustomLoader(IResourceManager manager, ResourceLocation location) {
            return true;
        }

        @Override
        public boolean load(IResourceManager manager, ResourceLocation location,
                            Function<ResourceLocation, TextureAtlasSprite> sprites) {
            try (IResource resource = manager.getResource(TEXTURE)) {
                BufferedImage image = TextureUtil.readBufferedImage(resource.getInputStream());
                if (image.getWidth() != SIZE || image.getHeight() != SIZE * FRAMES) return true;
                int alignment = 1 << mipmapLevels;
                int alignedSize = (SIZE + alignment - 1) / alignment * alignment;
                int[][] pixels = new int[mipmapLevels + 1][];
                pixels[0] = new int[alignedSize * alignedSize];
                for (int row = 0; row < alignedSize; row++) {
                    for (int column = 0; column < alignedSize; column++) {
                        pixels[0][row * alignedSize + column] = image.getRGB(Math.min(column, SIZE - 1),
                                frame * SIZE + Math.min(row, SIZE - 1));
                    }
                }
                setIconWidth(alignedSize);
                setIconHeight(alignedSize);
                setFramesTextureData(Collections.singletonList(pixels));
                return false;
            } catch (IOException error) {
                return true;
            }
        }
    }
}
