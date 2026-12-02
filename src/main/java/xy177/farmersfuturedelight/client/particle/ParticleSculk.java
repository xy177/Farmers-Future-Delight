package xy177.farmersfuturedelight.client.particle;

import java.util.Random;
import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.network.PacketSculkParticles;
import xy177.farmersfuturedelight.common.registry.FFDSounds;

public final class ParticleSculk extends Particle {
    private final Kind kind;

    private ParticleSculk(World world, Kind kind, double x, double y, double z, double dx, double dy, double dz,
                          float angle) {
        super(world, x, y, z, dx, dy, dz);
        this.kind = kind;
        if (kind == Kind.SONIC) {
            canCollide = false;
            motionX = motionY = motionZ = 0.0D;
            particleMaxAge = 16;
            particleScale = 15.0F;
        } else if (kind == Kind.SOUL) {
            motionX = motionX * 0.01D + dx;
            motionY = motionY * 0.01D + dy;
            motionZ = motionZ * 0.01D + dz;
            setPosition(x + (rand.nextFloat() - rand.nextFloat()) * 0.05F,
                    y + (rand.nextFloat() - rand.nextFloat()) * 0.05F,
                    z + (rand.nextFloat() - rand.nextFloat()) * 0.05F);
            particleMaxAge = (int) (8.0D / (rand.nextFloat() * 0.8D + 0.2D)) + 4;
        } else {
            canCollide = false;
            motionX = dx;
            motionY = dy;
            motionZ = dz;
            particleMaxAge = kind == Kind.POP ? rand.nextInt(4) + 6 : rand.nextInt(12) + 8;
        }
        if (kind == Kind.SOUL || kind == Kind.CHARGE) particleScale *= 1.5F;
        particleAngle = prevParticleAngle = angle;
        frame();
    }

    public static void stitchSprites(TextureMap map) {
        map.registerSprite(ParticleSculkShriek.SPRITE);
        for (Kind kind : Kind.values()) {
            for (ResourceLocation sprite : kind.sprites) map.registerSprite(sprite);
        }
    }

    public static void spawn(Minecraft client, BlockPos pos, int effect) {
        World world = client.world;
        Random random = world.rand;
        double x = pos.getX() + 0.5D;
        double y = pos.getY() + 0.5D;
        double z = pos.getZ() + 0.5D;
        if (effect == PacketSculkParticles.SHRIEK) {
            for (int index = 0; index < 10; ++index) {
                if (showParticle(client, x, y, z)) {
                    client.effectRenderer.addEffect(new ParticleSculkShriek(world, x, y, z, index * 5));
                }
            }
            return;
        }
        if (effect == -1) {
            for (int index = 0; index < 2; ++index) {
                add(client, Kind.SOUL, x + random.nextGaussian() * 0.2D, y + 0.65D,
                        z + random.nextGaussian() * 0.2D, 0, 0, 0, 0);
            }
            return;
        }
        if (effect == 0) {
            world.playSound(x, y, z, FFDSounds.SCULK_CHARGE, SoundCategory.BLOCKS, 1.0F, 1.0F, false);
            boolean solid = world.getBlockState(pos).isFullCube();
            int count = solid ? 40 : 20;
            double width = solid ? 0.45D : 0.25D;
            for (int index = 0; index < count; ++index) {
                double dx = random.nextFloat() * 2.0D - 1.0D;
                double dy = random.nextFloat() * 2.0D - 1.0D;
                double dz = random.nextFloat() * 2.0D - 1.0D;
                add(client, Kind.POP, x + dx * width, y + dy * width, z + dz * width,
                        dx * 0.07D, dy * 0.07D, dz * 0.07D, 0);
            }
            return;
        }
        int count = effect >> 6;
        int faces = effect & 63;
        if (random.nextFloat() < 0.3F + count * 0.1F) {
            float volume = 0.15F + 0.02F * count * count * random.nextFloat();
            float pitch = 0.4F + 0.3F * count * random.nextFloat();
            world.playSound(x, y, z, FFDSounds.SCULK_CHARGE, SoundCategory.BLOCKS, volume, pitch, false);
        }
        for (EnumFacing face : EnumFacing.VALUES) {
            if (faces != 0 && (faces & 1 << face.getIndex()) == 0) continue;
            double offset = faces != 0 ? 0.35D : face.getAxis() == EnumFacing.Axis.Y ? 0.65D : 0.57D;
            float angle = face == (faces == 0 ? EnumFacing.DOWN : EnumFacing.UP) ? (float) Math.PI : 0;
            int repetitions = random.nextInt(count + 1);
            for (int index = 0; index < repetitions; ++index) {
                add(client, Kind.CHARGE, x + axis(random, face.getFrontOffsetX(), offset),
                        y + axis(random, face.getFrontOffsetY(), offset), z + axis(random, face.getFrontOffsetZ(), offset),
                        speed(random), speed(random), speed(random), angle);
            }
        }
    }

    public static void spawnSonicBoom(Minecraft client, Vec3d origin, Vec3d direction) {
        int count = MathHelper.floor(direction.lengthVector()) + 7;
        Vec3d step = direction.normalize();
        for (int offset = 1; offset < count; ++offset) {
            Vec3d point = origin.add(step.scale(offset));
            add(client, Kind.SONIC, point.x, point.y, point.z, 0.0D, 0.0D, 0.0D, 0.0F);
        }
    }

    private static double axis(Random random, int direction, double offset) {
        return direction == 0 ? random.nextDouble() - 0.5D : direction * offset;
    }

    private static double speed(Random random) {
        return random.nextDouble() * 0.01D - 0.005D;
    }

    private static void add(Minecraft client, Kind kind, double x, double y, double z,
                            double dx, double dy, double dz, float angle) {
        if (showParticle(client, x, y, z)) {
            client.effectRenderer.addEffect(new ParticleSculk(client.world, kind, x, y, z, dx, dy, dz, angle));
        }
    }

    private static boolean showParticle(Minecraft client, double x, double y, double z) {
        int setting = client.gameSettings.particleSetting;
        return setting < 2 && (setting == 0 || client.world.rand.nextInt(3) != 0)
                && client.getRenderViewEntity() != null && client.getRenderViewEntity().getDistanceSq(x, y, z) <= 1024.0D;
    }

    private void frame() {
        int index = Math.min(kind.sprites.length - 1, particleAge * (kind.sprites.length - 1) / particleMaxAge);
        setParticleTexture(Minecraft.getMinecraft().getTextureMapBlocks().getAtlasSprite(kind.sprites[index].toString()));
    }

    @Override
    public int getFXLayer() {
        return 1;
    }

    @Override
    public int getBrightnessForRender(float partialTicks) {
        if (kind == Kind.SONIC) return 0xF000F0;
        return super.getBrightnessForRender(partialTicks) & 0xFFFF0000 | 240;
    }

    @Override
    public void onUpdate() {
        super.onUpdate();
        if (isAlive()) frame();
    }

    private enum Kind {
        SOUL("sculk_soul", 11), CHARGE("sculk_charge", 7), POP("sculk_charge_pop", 4), SONIC("sonic_boom", 16);

        private final ResourceLocation[] sprites;

        Kind(String name, int count) {
            sprites = new ResourceLocation[count];
            for (int index = 0; index < count; ++index) {
                sprites[index] = new ResourceLocation(FarmerFutureDelight.MODID, "particle/" + name + "_" + index);
            }
        }
    }
}
