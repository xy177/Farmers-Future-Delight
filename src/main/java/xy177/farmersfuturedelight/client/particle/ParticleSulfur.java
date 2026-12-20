package xy177.farmersfuturedelight.client.particle;

import java.util.Locale;

import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.api.WaterloggedBlockApi;
import xy177.farmersfuturedelight.client.model.GrayKeySprite;
import xy177.farmersfuturedelight.common.entity.EntitySulfurCube;
import xy177.farmersfuturedelight.common.tile.TileEntityPotentSulfur;

public final class ParticleSulfur {
    private ParticleSulfur() {
    }

    public static void stitchSprites(TextureMap atlas) {
        for (Kind kind : Kind.values()) {
            for (ResourceLocation sprite : kind.sprites) {
                if (kind == Kind.BASE || kind == Kind.PLUME || kind == Kind.POOF) {
                    atlas.setTextureEntry(new GrayKeySprite(sprite, atlas));
                } else {
                    atlas.registerSprite(sprite);
                }
            }
        }
    }

    public static void bubble(World world, double x, double y, double z) {
        if (canShow(x, y, z, true)) {
            Minecraft.getMinecraft().effectRenderer.addEffect(new Bubble(world, x, y, z));
        }
    }

    public static void emit(World world, BlockPos source, int depth, boolean eruption) {
        if (canShow(source.getX() + 0.5D, source.getY(), source.getZ() + 0.5D, !eruption)) {
            Minecraft.getMinecraft().effectRenderer.addEffect(new Emitter(world, source, depth, eruption));
        }
    }

    public static boolean canShow(double x, double y, double z, boolean alwaysVisible) {
        Minecraft client = Minecraft.getMinecraft();
        Entity viewer = client.getRenderViewEntity();
        return viewer != null && (alwaysVisible || client.gameSettings.particleSetting != 2
                && viewer.getDistanceSq(x, y, z) <= 1024.0D);
    }

    public static void cubeLanding(EntitySulfurCube cube) {
        if (!canShow(cube.posX, cube.posY, cube.posZ, false)) return;
        int size = cube.isChild() ? 1 : 2;
        for (int index = 0; index < size * 8; index++) {
            float angle = cube.world.rand.nextFloat() * (float) (Math.PI * 2.0D);
            double radius = (0.5F + cube.world.rand.nextFloat() * 0.5F) * size * 0.5F;
            Minecraft.getMinecraft().effectRenderer.addEffect(new Goo(cube.world,
                    cube.posX + MathHelper.sin(angle) * radius, cube.posY,
                    cube.posZ + MathHelper.cos(angle) * radius));
        }
    }

    private enum Kind {
        BUBBLE("bubble_white", 1), GAS("noxious_gas", 8), BASE("geyser_base", 8),
        PLUME("geyser_plume", 8), POOF("geyser_poof", 8), GOO("sulfur_cube_goo", 1);

        private final ResourceLocation[] sprites;

        Kind(String name, int frames) {
            sprites = new ResourceLocation[frames];
            for (int frame = 0; frame < frames; frame++) {
                String sprite = frames == 1 ? name : String.format(Locale.ROOT, "%s_%02d", name, frame + 1);
                sprites[frame] = new ResourceLocation(FarmerFutureDelight.MODID, "particle/" + sprite);
            }
        }
    }

    private abstract static class SpriteParticle extends Particle {
        private final Kind kind;

        SpriteParticle(World world, double x, double y, double z, Kind kind) {
            super(world, x, y, z);
            this.kind = kind;
            frame();
        }

        final void frame() {
            ResourceLocation[] sprites = kind.sprites;
            int frame = particleMaxAge > 0 ? Math.min(sprites.length - 1,
                    particleAge * (sprites.length - 1) / particleMaxAge) : 0;
            setParticleTexture(Minecraft.getMinecraft().getTextureMapBlocks().getAtlasSprite(sprites[frame].toString()));
        }

        final boolean step(double verticalAcceleration, double friction, boolean speedUpWhenBlocked) {
            prevPosX = posX;
            prevPosY = posY;
            prevPosZ = posZ;
            if (particleAge++ >= particleMaxAge) {
                setExpired();
                return false;
            }
            motionY += verticalAcceleration;
            move(motionX, motionY, motionZ);
            if (speedUpWhenBlocked && posY == prevPosY) {
                motionX *= 1.1D;
                motionZ *= 1.1D;
            }
            motionX *= friction;
            motionY *= friction;
            motionZ *= friction;
            if (speedUpWhenBlocked && onGround) {
                motionX *= 0.7F;
                motionZ *= 0.7F;
            }
            return true;
        }

        @Override
        public int getFXLayer() {
            return 1;
        }
    }

    private static final class Bubble extends SpriteParticle {
        private final double startY;
        private final float startSize;

        Bubble(World world, double x, double y, double z) {
            super(world, x, y, z, Kind.BUBBLE);
            setSize(0.02F, 0.02F);
            startY = y;
            startSize = 0.02F + 0.02F * rand.nextFloat();
            particleScale = startSize * 10.0F;
            particleMaxAge = 650;
            motionX = (rand.nextFloat() * 2.0F - 1.0F) * 0.02F;
            motionZ = (rand.nextFloat() * 2.0F - 1.0F) * 0.02F;
        }

        @Override
        public void onUpdate() {
            if (!step(0.04F * 0.04F, 0.85F, false)) return;
            if (posY <= prevPosY || posY - startY >= 3.0D
                    || !WaterloggedBlockApi.isWaterSource(world, new BlockPos(posX, posY, posZ))) {
                setExpired();
                return;
            }
            motionX += (rand.nextBoolean() ? 1 : -1) * rand.nextFloat() * 0.0015F;
            motionZ += (rand.nextBoolean() ? 1 : -1) * rand.nextFloat() * 0.0015F;
            move(motionX, 0.0D, motionZ);
            particleScale = (startSize + (float) ((posY - startY) / 3.0D) * (0.15F - startSize)) * 10.0F;
        }
    }

    private static final class Goo extends SpriteParticle {
        Goo(World world, double x, double y, double z) {
            super(world, x, y, z, Kind.GOO);
            particleScale *= 0.75F;
            particleMaxAge = (int) (8.0D / (rand.nextDouble() * 0.8D + 0.2D));
            motionX = (rand.nextDouble() - 0.5D) * 0.1D;
            motionY = rand.nextDouble() * 0.1D;
            motionZ = (rand.nextDouble() - 0.5D) * 0.1D;
        }

        @Override
        public void onUpdate() {
            step(-0.04D, 0.98D, false);
        }
    }

    private static final class Emitter extends Particle {
        private final BlockPos source;
        private final int depth;
        private final boolean eruption;

        Emitter(World world, BlockPos source, int depth, boolean eruption) {
            super(world, source.getX() + 0.5D, source.getY(), source.getZ() + 0.5D);
            this.source = source;
            this.depth = depth;
            this.eruption = eruption;
        }

        @Override
        public void onUpdate() {
            if (++particleAge > 20) {
                setExpired();
                return;
            }
            if (eruption) {
                if (particleAge % 2 == 0) {
                    burst(Kind.BASE, 2, 1.5F);
                }
                for (int index = 0; index < depth + 2; index++) {
                    add(new Plume(world, posX + (rand.nextFloat() - 0.5F) * 0.2F,
                            posY + rand.nextFloat(), posZ + (rand.nextFloat() - 0.5F) * 0.2F, depth));
                }
                if (particleAge % 10 == 0) {
                    burst(Kind.POOF, 20, 2.0F);
                }
            } else if (particleAge % 2 == 0) {
                Vec3d direction = new Vec3d(rand.nextFloat() - 0.5F, 0, rand.nextFloat() - 0.5F).normalize();
                Vec3d position = new Vec3d(posX, posY + 0.25D, posZ).add(direction.scale(rand.nextFloat() * 3.0F));
                if (TileEntityPotentSulfur.isGasReachable(world, source, position)) {
                    add(new Cloud(world, position.x, position.y, position.z, Kind.GAS, 0, 3.0F));
                }
            }
        }

        public void burst(Kind kind, int count, float impulse) {
            for (int index = 0; index < count; index++) {
                add(new Cloud(world, posX + (rand.nextFloat() - 0.5F) * 0.5F,
                        posY + 0.2D + (rand.nextFloat() - 0.5F) * 0.5F,
                        posZ + (rand.nextFloat() - 0.5F) * 0.5F, kind, impulse + 0.25F * depth,
                        3.0F + 0.125F * depth));
            }
        }

        public void add(Particle particle) {
            Minecraft.getMinecraft().effectRenderer.addEffect(particle);
        }

        @Override
        public void renderParticle(BufferBuilder buffer, Entity viewer, float partialTicks,
                                   float rotationX, float rotationZ, float rotationYZ, float rotationXY, float rotationXZ) {
        }
    }

    private static final class Cloud extends SpriteParticle {
        private final boolean gas;

        Cloud(World world, double x, double y, double z, Kind kind, float impulse, float size) {
            super(world, x, y, z, kind);
            gas = kind == Kind.GAS;
            if (gas) {
                motionX = (rand.nextFloat() - 0.5F) * 0.1F;
                motionY = Math.abs((rand.nextFloat() - 0.5F) * 0.1F);
                motionZ = (rand.nextFloat() - 0.5F) * 0.1F;
            } else {
                Vec3d direction = new Vec3d(rand.nextFloat() * 2.0F - 1.0F,
                        rand.nextFloat() * 2.0F - 1.0F, rand.nextFloat() * 2.0F - 1.0F).normalize();
                double speed = (rand.nextFloat() + rand.nextFloat() + 1.0F) * 0.15F * 0.4F;
                motionX = direction.x * speed * impulse;
                motionY = Math.abs((direction.y * speed + 0.1F) * impulse);
                motionZ = direction.z * speed * impulse;
            }
            particleScale *= gas ? size : 0.75F * size;
            particleMaxAge = gas ? (int) (6.0D / (rand.nextFloat() * 0.5D + 0.5D) * size)
                    : (int) (25.0F * (0.8F + 0.2F * rand.nextFloat()));
            if (gas) {
                setAlphaF(0.999F);
            }
        }

        @Override
        public void onUpdate() {
            if (!step(gas ? 0.02F * 0.04F : 0.0D, gas ? 0.98D : 0.725F, !gas)) return;
            frame();
            if (gas && particleAge > particleMaxAge * 0.5F) {
                setAlphaF(1.5F - (float) particleAge / particleMaxAge);
            }
        }

        @Override
        public void renderParticle(BufferBuilder buffer, Entity viewer, float partialTicks,
                                   float rotationX, float rotationZ, float rotationYZ, float rotationXY, float rotationXZ) {
            float scale = particleScale;
            if (!gas) {
                particleScale *= MathHelper.clamp((particleAge + partialTicks) / particleMaxAge * 32.0F, 0.0F, 1.0F);
            }
            super.renderParticle(buffer, viewer, partialTicks, rotationX, rotationZ, rotationYZ, rotationXY, rotationXZ);
            particleScale = scale;
        }
    }

    private static final class Plume extends SpriteParticle {
        private final double startY;
        private final double height;
        private final double propulsion;
        private final double sprayX;
        private final double sprayZ;
        private final float minSize;
        private final float maxSize;
        private double acceleration;
        private boolean stopped;

        Plume(World world, double x, double y, double z, int depth) {
            super(world, x, y, z, Kind.PLUME);
            int plumeHeight = 5 * Math.max(1, depth);
            startY = y;
            height = plumeHeight - 1;
            propulsion = (depth == 1 ? 1.5F : 1.0F) * plumeHeight * 1.45F;
            acceleration = propulsion;
            sprayX = (rand.nextFloat() - 0.5F) * 0.2F;
            sprayZ = (rand.nextFloat() - 0.5F) * 0.2F;
            float initial = particleScale * 0.75F;
            minSize = initial * (2.0F + plumeHeight / 8.0F);
            maxSize = initial * (3.0F + plumeHeight / 8.0F);
            particleScale = minSize;
            particleMaxAge = plumeHeight * 5;
        }

        @Override
        public void onUpdate() {
            if (!step(acceleration * 0.04D, stopped ? 0.0D : 1.0D, true)) return;
            if (!stopped && (motionY < 0.0D || posY > startY + height || posY == prevPosY)) {
                particleMaxAge = Math.min(particleMaxAge, particleAge + 5);
                stopped = true;
            }
            double progress = MathHelper.clamp((posY - startY) / height, 0.0D, 1.0D);
            acceleration = -propulsion * progress * progress * progress * 0.12F;
            motionX = progress * sprayX;
            motionZ = progress * sprayZ;
            particleScale = minSize + (float) progress * (maxSize - minSize);
            frame();
        }
    }
}
