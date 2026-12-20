package xy177.farmersfuturedelight.client.particle;

import java.util.Random;
import java.util.UUID;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.block.BlockTrialSpawner.Stage;
import xy177.farmersfuturedelight.common.block.BlockVault;
import xy177.farmersfuturedelight.common.registry.FFDSounds;
import xy177.farmersfuturedelight.common.tile.TileEntityVault;

public final class TrialBlockEffects {
    private static ResourceLocation[] detection;
    private static ResourceLocation[] ominousDetection;
    private static ResourceLocation[] smoke;
    private static ResourceLocation connection;

    static void stitchSprites(TextureMap atlas) {
        detection = ParticleWindGust.loadSprites(atlas, "trial_spawner_detection");
        ominousDetection = ParticleWindGust.loadSprites(atlas, "trial_spawner_detection_ominous");
        smoke = ParticleWindGust.loadSprites(atlas, "smoke");
        connection = ParticleWindGust.loadSprites(atlas, "vault_connection")[0];
        ParticleWindGust.loadSprites(atlas, "flame");
    }

    static void handleWorldEvent(World world, int event, BlockPos pos, int data) {
        switch (event) {
            case 3011:
            case 3012:
            case 3021:
                if (event != 3011) {
                    play(world, pos, event == 3012 ? FFDSounds.TRIAL_SPAWNER_SPAWN_MOB : FFDSounds.TRIAL_SPAWNER_SPAWN_ITEM, 1);
                }
                for (int i = 0; i < 20; i++) {
                    Vec3d point = offset(center(pos), world.rand, 2);
                    smoke(world, point, Vec3d.ZERO);
                    flame(world, point, Vec3d.ZERO, data == 1, false);
                }
                break;
            case 3013:
            case 3019:
                play(world, pos, FFDSounds.TRIAL_SPAWNER_DETECT_PLAYER, 1);
                detect(world, pos, data, event == 3019);
                break;
            case 3020:
                play(world, pos, FFDSounds.TRIAL_SPAWNER_OMINOUS_ACTIVATE, data == 0 ? 0.3F : 1);
                detect(world, pos, 0, true);
                for (int i = 0; i < 20; i++) {
                    Vec3d point = offset(center(pos), world.rand, 2);
                    Vec3d speed = gaussian(world.rand);
                    if (visible(world, point)) {
                        add(ParticleTrialEffect.trialOmen(world, point.x, point.y, point.z, speed.x, speed.y, speed.z));
                    }
                    flame(world, point, speed, true, false);
                }
                break;
            case 3014:
            case 3017:
                if (event == 3014) play(world, pos, FFDSounds.TRIAL_SPAWNER_EJECT_ITEM, 1);
                for (int i = 0; i < 20; i++) {
                    Vec3d point = offset(center(pos), world.rand, 0.2);
                    Vec3d speed = gaussian(world.rand);
                    smoke(world, point, speed);
                    flame(world, point, new Vec3d(speed.x, speed.y, speed.z * 0.25), false, true);
                }
                break;
            case 3015:
                TileEntity tile = world.getTileEntity(pos);
                if (!(tile instanceof TileEntityVault)) break;
                connect((TileEntityVault)tile, world.getBlockState(pos).getValue(BlockVault.FACING));
                for (int i = 0; i < 20; i++) {
                    Vec3d point = insideVault(pos, world.rand);
                    smoke(world, point, Vec3d.ZERO);
                    flame(world, point, Vec3d.ZERO, data != 0, true);
                }
                play(world, pos, FFDSounds.VAULT_ACTIVATE, 1);
                break;
            case 3016:
                for (int i = 0; i < 20; i++) {
                    flame(world, offset(center(pos), world.rand, 0.2), gaussian(world.rand), data != 0, true);
                }
                play(world, pos, FFDSounds.VAULT_DEACTIVATE, 1);
                break;
        }
    }

    public static void tickTrialSpawner(World world, BlockPos pos, Stage stage, boolean ominous) {
        if (stage == Stage.INACTIVE) return;
        Vec3d center = center(pos);
        Random random = world.rand;
        if (stage == Stage.ACTIVE) {
            Vec3d point = offset(center, random, 1);
            smoke(world, point, Vec3d.ZERO);
            flame(world, point, Vec3d.ZERO, ominous, false);
        } else if (stage == Stage.COOLDOWN) {
            Vec3d point = offset(center, random, 0.9F);
            if (random.nextInt(3) == 0) smoke(world, point, Vec3d.ZERO);
            if (world.getTotalWorldTime() % 20 == 0) {
                int count = 20 + random.nextInt(4);
                Vec3d top = center.addVector(0, 0.5, 0);
                for (int i = 0; i < count; i++) smoke(world, top, Vec3d.ZERO);
            }
        } else if (random.nextInt(2) == 0) {
            flame(world, offset(center, random, 0.9F), Vec3d.ZERO, ominous, true);
        }
    }

    public static void tickVault(TileEntityVault vault, IBlockState state) {
        World world = vault.getWorld();
        BlockPos pos = vault.getPos();
        if (world.getTotalWorldTime() % 20 == 0) connect(vault, state.getValue(BlockVault.FACING));
        boolean active = !vault.getDisplay().isEmpty();
        if (world.rand.nextFloat() <= 0.5F) {
            Vec3d point = insideVault(pos, world.rand);
            smoke(world, point, Vec3d.ZERO);
            if (active) flame(world, point, Vec3d.ZERO, state.getValue(BlockVault.OMINOUS), true);
        }
        if (active && world.rand.nextFloat() <= 0.02F) {
            world.playSound(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                    FFDSounds.VAULT_AMBIENT, SoundCategory.BLOCKS, 0.75F + world.rand.nextFloat() * 0.25F,
                    0.5F + world.rand.nextFloat(), false);
        }
    }

    public static void connect(TileEntityVault vault, EnumFacing facing) {
        World world = vault.getWorld();
        BlockPos pos = vault.getPos();
        Vec3d end = center(pos).addVector(facing.getFrontOffsetX() * 0.5, 1.25, facing.getFrontOffsetZ() * 0.5);
        for (UUID id : vault.getConnectedPlayers()) {
            EntityPlayer player = world.getPlayerEntityByUUID(id);
            if (player == null || player.getPosition().distanceSq(pos) > TileEntityVault.CONNECTION_RANGE * TileEntityVault.CONNECTION_RANGE) continue;
            Vec3d origin = player.getPositionVector().addVector(0, player.height * 0.5, 0);
            int count = 2 + world.rand.nextInt(4);
            for (int i = 0; i < count; i++) {
                Vec3d start = offset(origin, world.rand, 1);
                if (visible(world, end)) add(new VaultConnection(world, start, end));
            }
        }
    }

    public static void detect(World world, BlockPos pos, int players, boolean ominous) {
        for (int i = 0, count = 30 + 5 * Math.min(players, 10); i < count; i++) {
            double x = pos.getX() + 0.5 + (2 * world.rand.nextFloat() - 1) * 0.65;
            double z = pos.getZ() + 0.5 + (2 * world.rand.nextFloat() - 1) * 0.65;
            double y = pos.getY() + 0.1 + world.rand.nextFloat() * 0.8;
            Vec3d point = new Vec3d(x, y, z);
            if (visible(world, point)) add(new Rising(world, point, Vec3d.ZERO, true, ominous));
        }
    }

    public static void smoke(World world, Vec3d point, Vec3d speed) {
        if (visible(world, point)) add(new Rising(world, point, speed, false, false));
    }

    public static void flame(World world, Vec3d point, Vec3d speed, boolean ominous, boolean small) {
        if (visible(world, point)) add(ParticleSoulFlame.createTrial(world, point.x, point.y, point.z,
                speed.x, speed.y, speed.z, ominous, small && !ominous));
    }

    public static Vec3d center(BlockPos pos) {
        return new Vec3d(pos).addVector(0.5, 0.5, 0.5);
    }

    public static Vec3d offset(Vec3d point, Random random, double spread) {
        return point.addVector((random.nextDouble() - 0.5) * spread, (random.nextDouble() - 0.5) * spread,
                (random.nextDouble() - 0.5) * spread);
    }

    public static Vec3d gaussian(Random random) {
        return new Vec3d(random.nextGaussian() * 0.02, random.nextGaussian() * 0.02, random.nextGaussian() * 0.02);
    }

    public static Vec3d insideVault(BlockPos pos, Random random) {
        return new Vec3d(pos.getX() + 0.1 + random.nextDouble() * 0.8,
                pos.getY() + 0.25 + random.nextDouble() * 0.5, pos.getZ() + 0.1 + random.nextDouble() * 0.8);
    }

    public static boolean visible(World world, Vec3d point) {
        Minecraft client = Minecraft.getMinecraft();
        Entity view = client.getRenderViewEntity();
        int setting = client.gameSettings.particleSetting;
        return view != null && view.getDistanceSq(point.x, point.y, point.z) <= 1024.0
                && setting != 2 && (setting != 1 || world.rand.nextInt(3) != 0);
    }

    public static void add(Particle particle) { Minecraft.getMinecraft().effectRenderer.addEffect(particle); }

    public static void play(World world, BlockPos pos, SoundEvent sound, float volume) {
        world.playSound(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, sound, SoundCategory.BLOCKS,
                volume, 1 + (world.rand.nextFloat() - world.rand.nextFloat()) * 0.2F, true);
    }

    private static final class Rising extends Particle {
        private final ResourceLocation[] frames;
        private final boolean detector;
        private final float scale;

        Rising(World world, Vec3d pos, Vec3d speed, boolean detector, boolean ominous) {
            super(world, pos.x, pos.y, pos.z, 0, 0, 0);
            this.detector = detector;
            frames = detector ? (ominous ? ominousDetection : detection) : smoke;
            float size = detector ? 1.5F : 1;
            scale = particleScale * 0.75F * size;
            double factor = detector ? 0 : 0.1F;
            motionX = motionX * factor + speed.x;
            motionY = motionY * (detector ? 0.9 : factor) + speed.y;
            motionZ = motionZ * factor + speed.z;
            particleMaxAge = (int)(8 / (detector ? 0.5F + 0.5F * rand.nextFloat() : 0.2 + 0.8 * rand.nextFloat()) * size);
            if (!detector) {
                float gray = rand.nextFloat() * 0.3F;
                setRBGColorF(gray, gray, gray);
            }
            updateSprite();
        }

        public void updateSprite() {
            setParticleTexture(Minecraft.getMinecraft().getTextureMapBlocks().getAtlasSprite(
                    frames[Math.min(frames.length - 1, particleAge * (frames.length - 1) / particleMaxAge)].toString()));
        }

        @Override public int getFXLayer() { return 1; }

        @Override public int getBrightnessForRender(float partial) {
            int light = super.getBrightnessForRender(partial);
            return detector ? (light & 0xFFFF0000) | 240 : light;
        }

        @Override public void onUpdate() {
            prevPosX = posX;
            prevPosY = posY;
            prevPosZ = posZ;
            if (particleAge++ >= particleMaxAge) {
                setExpired();
                return;
            }
            motionY += 0.004D;
            move(motionX, motionY, motionZ);
            if (posY == prevPosY) {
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

        @Override public void renderParticle(BufferBuilder buffer, Entity entity, float partial,
                float rotationX, float rotationZ, float rotationYZ, float rotationXY, float rotationXZ) {
            particleScale = scale * MathHelper.clamp((particleAge + partial) / particleMaxAge * 32, 0, 1);
            super.renderParticle(buffer, entity, partial, rotationX, detector ? 1 : rotationZ,
                    detector ? 0 : rotationYZ, detector ? 0 : rotationXY, rotationXZ);
        }
    }

    private static final class VaultConnection extends Particle {
        private final Vec3d start;
        private final Vec3d end;

        VaultConnection(World world, Vec3d start, Vec3d end) {
            super(world, start.x, start.y, start.z);
            this.start = start;
            this.end = end;
            particleScale = (0.2F + rand.nextFloat() * 0.5F) * 1.5F;
            float tint = 0.4F + rand.nextFloat() * 0.6F;
            setRBGColorF(tint * 0.9F, tint * 0.9F, tint);
            setAlphaF(0);
            particleMaxAge = 30 + rand.nextInt(10);
            setParticleTexture(Minecraft.getMinecraft().getTextureMapBlocks().getAtlasSprite(connection.toString()));
        }

        @Override public int getFXLayer() { return 1; }

        @Override public int getBrightnessForRender(float partial) {
            return (super.getBrightnessForRender(partial) & 0xFFFF0000) | 240;
        }

        @Override public void onUpdate() {
            prevPosX = posX;
            prevPosY = posY;
            prevPosZ = posZ;
            if (++particleAge >= particleMaxAge) {
                setExpired();
                return;
            }
            float time = particleAge / (float)particleMaxAge;
            float dip = time * time;
            setPosition(start.x + (end.x - start.x) * time,
                    start.y + (end.y - start.y) * time - dip * dip * 1.2F,
                    start.z + (end.z - start.z) * time);
        }

        @Override public void renderParticle(BufferBuilder buffer, Entity entity, float partial,
                float rotationX, float rotationZ, float rotationYZ, float rotationXY, float rotationXZ) {
            float age = (particleAge + partial) / particleMaxAge;
            particleAlpha = 0.6F * MathHelper.clamp((age - 0.25F) / 0.75F, 0, 1);
            super.renderParticle(buffer, entity, partial, rotationX, rotationZ, rotationYZ, rotationXY, rotationXZ);
        }
    }
}
