package xy177.farmersfuturedelight.client.particle;

import com.google.gson.JsonArray;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.resources.IResource;
import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.client.model.GrayKeySprite;

public final class ParticleWindGust extends Particle {
    private static ResourceLocation[] gust;
    private static ResourceLocation[] smallGust;
    private final ResourceLocation[] frames;

    private ParticleWindGust(World world, double x, double y, double z, boolean small) {
        super(world, x, y, z);
        frames = small ? smallGust : gust;
        particleMaxAge = 12 + rand.nextInt(4);
        particleScale = small ? 1.5F : 10.0F;
        updateFrame();
    }

    static ResourceLocation[] loadSprites(TextureMap atlas, String kind) {
        ResourceLocation file = new ResourceLocation(FarmerFutureDelight.MODID, "particles/" + kind + ".json");
        try (IResource resource = Minecraft.getMinecraft().getResourceManager().getResource(file);
             InputStreamReader reader = new InputStreamReader(resource.getInputStream(), StandardCharsets.UTF_8)) {
            JsonArray textures = new JsonParser().parse(reader).getAsJsonObject().getAsJsonArray("textures");
            ResourceLocation[] frames = new ResourceLocation[textures.size()];
            for (int index = 0; index < frames.length; index++) {
                ResourceLocation texture = new ResourceLocation(textures.get(index).getAsString());
                String namespace = "minecraft".equals(texture.getResourceDomain())
                        ? FarmerFutureDelight.MODID : texture.getResourceDomain();
                frames[index] = new ResourceLocation(namespace, "particle/" + texture.getResourcePath());
                if ("gust".equals(kind) || "infested".equals(kind)) {
                    atlas.setTextureEntry(new GrayKeySprite(frames[index], atlas));
                } else {
                    atlas.registerSprite(frames[index]);
                }
            }
            return frames;
        } catch (IOException error) {
            throw new IllegalStateException("Cannot read particle sprites: " + file, error);
        }
    }

    public static void stitchSprites(TextureMap atlas) {
        gust = loadSprites(atlas, "gust");
        smallGust = loadSprites(atlas, "small_gust");
    }

    public static void emit(World world, Vec3d center, boolean large) {
        Minecraft.getMinecraft().effectRenderer.addEffect(new Emitter(world, center, large));
    }

    public static void spawnSmall(World world, double x, double y, double z) {
        Minecraft.getMinecraft().effectRenderer.addEffect(new ParticleWindGust(world, x, y, z, true));
    }

    @Override
    public int getFXLayer() {
        return 1;
    }

    @Override
    public int getBrightnessForRender(float partialTick) {
        return 15728880;
    }

    @Override
    public void onUpdate() {
        if (particleAge++ >= particleMaxAge) {
            setExpired();
        } else {
            updateFrame();
        }
    }

    public void updateFrame() {
        int index = particleAge * (frames.length - 1) / particleMaxAge;
        setParticleTexture(Minecraft.getMinecraft().getTextureMapBlocks().getAtlasSprite(frames[index].toString()));
    }

    private static final class Emitter extends Particle {
        private final boolean large;

        Emitter(World world, Vec3d center, boolean large) {
            super(world, center.x, center.y, center.z);
            this.large = large;
            particleMaxAge = large ? 7 : 3;
        }

        @Override
        public void onUpdate() {
            if (large || particleAge % 3 == 0) {
                double scale = large ? 3.0D : 1.0D;
                for (int index = 0; index < 3; index++) {
                    Minecraft.getMinecraft().effectRenderer.addEffect(new ParticleWindGust(world,
                            posX + (rand.nextDouble() - rand.nextDouble()) * scale,
                            posY + (rand.nextDouble() - rand.nextDouble()) * scale,
                            posZ + (rand.nextDouble() - rand.nextDouble()) * scale, false));
                }
            }
            if (particleAge++ == particleMaxAge) setExpired();
        }

        @Override
        public void renderParticle(BufferBuilder buffer, Entity entity, float partialTick,
                                   float rotationX, float rotationZ, float rotationYZ, float rotationXY, float rotationXZ) {
        }
    }
}
