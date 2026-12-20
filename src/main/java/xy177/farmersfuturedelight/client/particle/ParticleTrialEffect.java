package xy177.farmersfuturedelight.client.particle;

import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleBreaking;
import net.minecraft.client.particle.ParticleExplosion;
import net.minecraft.client.particle.ParticleSpell;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.entity.EntityOminousItemSpawner;
import xy177.farmersfuturedelight.common.registry.FFDSounds;

public final class ParticleTrialEffect extends ParticleSpell {
    private static ResourceLocation infestedSprite;
    private static ResourceLocation trialOmenSprite;
    private static ResourceLocation[] poofSprites;
    private static ResourceLocation ominousSpawnSprite;

    public ParticleTrialEffect(World world, double x, double y, double z, ResourceLocation texture) {
        super(world, x, y, z, 1, 1, 1);
        setParticleTexture(Minecraft.getMinecraft().getTextureMapBlocks().getAtlasSprite(texture.toString()));
    }

    public static void stitchSprites(TextureMap atlas) {
        infestedSprite = ParticleWindGust.loadSprites(atlas, "infested")[0];
        trialOmenSprite = ParticleWindGust.loadSprites(atlas, "trial_omen")[0];
        poofSprites = ParticleWindGust.loadSprites(atlas, "poof");
        ominousSpawnSprite = ParticleWindGust.loadSprites(atlas, "ominous_spawning")[0];
        TrialBlockEffects.stitchSprites(atlas);
        atlas.registerSprite(new ResourceLocation(FarmerFutureDelight.MODID, "particle/trial_slime_ball"));
        atlas.registerSprite(new ResourceLocation(FarmerFutureDelight.MODID, "particle/trial_cobweb"));
    }

    public static boolean handleWorldEvent(int event, BlockPos pos, int data) {
        if (event >= 3011 && event <= 3021 && event != 3018) {
            TrialBlockEffects.handleWorldEvent(Minecraft.getMinecraft().world, event, pos, data);
            return true;
        }
        if (event != 3018) return false;
        Minecraft client = Minecraft.getMinecraft();
        World world = client.world;
        for (int i = 0; i < 10; i++) {
            double dx = world.rand.nextGaussian() * 0.02D;
            double dy = world.rand.nextGaussian() * 0.02D;
            double dz = world.rand.nextGaussian() * 0.02D;
            client.effectRenderer.addEffect(new Poof(world, pos.getX() + world.rand.nextDouble(),
                    pos.getY() + world.rand.nextDouble(), pos.getZ() + world.rand.nextDouble(), dx, dy, dz));
        }
        world.playSound(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D,
                FFDSounds.TRIAL_COBWEB_PLACE, SoundCategory.BLOCKS, 1.0F,
                1.0F + (world.rand.nextFloat() - world.rand.nextFloat()) * 0.2F, true);
        return true;
    }

    static ParticleTrialEffect trialOmen(World world, double x, double y, double z,
                                         double dx, double dy, double dz) {
        ParticleTrialEffect particle = new ParticleTrialEffect(world, x, y, z, trialOmenSprite);
        particle.motionX += dx;
        particle.motionY += dy * 0.2D;
        particle.motionZ += dz;
        return particle;
    }

    public static void spawnOminousItemParticles(EntityOminousItemSpawner entity) {
        Minecraft client = Minecraft.getMinecraft();
        if (client.getRenderViewEntity() == null || client.getRenderViewEntity().getDistanceSq(entity) > 1024.0D
                || client.gameSettings.particleSetting == 2) return;
        World world = entity.world;
        int count = 1 + world.rand.nextInt(3);
        for (int i = 0; i < count; i++) {
            double x = (world.rand.nextGaussian() - world.rand.nextGaussian()) * 0.4D;
            double y = (world.rand.nextGaussian() - world.rand.nextGaussian()) * 0.4D;
            double z = (world.rand.nextGaussian() - world.rand.nextGaussian()) * 0.4D;
            client.effectRenderer.addEffect(new OminousSpawn(world, entity.posX, entity.posY, entity.posZ, x, y, z));
        }
    }

    public static void spawn(World world, double x, double y, double z, int effect) {
        Minecraft client = Minecraft.getMinecraft();
        if (client.getRenderViewEntity() == null || client.getRenderViewEntity().getDistanceSq(x, y, z) > 1024.0D
                || client.gameSettings.particleSetting == 2
                || client.gameSettings.particleSetting == 1 && world.rand.nextInt(3) == 0) return;
        if (effect == 8) {
            ParticleWindGust.spawnSmall(world, x, y, z);
        } else if (effect == 1 || effect == 16) {
            client.effectRenderer.addEffect(new ParticleTrialEffect(world, x, y, z,
                    effect == 1 ? infestedSprite : trialOmenSprite));
        } else {
            boolean slime = effect == 2;
            client.effectRenderer.addEffect(new Fragment(world, x, y, z,
                    slime ? Items.SLIME_BALL : Item.getItemFromBlock(Blocks.WEB),
                    slime ? "trial_slime_ball" : "trial_cobweb"));
        }
    }

    public static TextureAtlasSprite sprite(String name) {
        return Minecraft.getMinecraft().getTextureMapBlocks().getAtlasSprite(
                FarmerFutureDelight.MODID + ":particle/" + name);
    }

    @Override
    public int getFXLayer() {
        return 1;
    }

    @Override
    public void setParticleTextureIndex(int index) {
    }

    private static final class Fragment extends ParticleBreaking {
        Fragment(World world, double x, double y, double z, Item item, String texture) {
            super(world, x, y, z, item);
            setParticleTexture(sprite(texture));
        }
    }

    private static final class OminousSpawn extends Particle {
        private final double targetX, targetY, targetZ;

        OminousSpawn(World world, double x, double y, double z, double dx, double dy, double dz) {
            super(world, x + dx, y + dy, z + dz);
            targetX = x;
            targetY = y;
            targetZ = z;
            motionX = dx;
            motionY = dy;
            motionZ = dz;
            particleScale = (0.2F + rand.nextFloat() * 0.5F) * (3 + world.rand.nextFloat() * 2);
            particleMaxAge = 25 + rand.nextInt(5);
            setParticleTexture(Minecraft.getMinecraft().getTextureMapBlocks().getAtlasSprite(ominousSpawnSprite.toString()));
        }

        @Override public void onUpdate() {
            prevPosX = posX;
            prevPosY = posY;
            prevPosZ = posZ;
            if (particleAge++ >= particleMaxAge) {
                setExpired();
                return;
            }
            float progress = particleAge / (float)particleMaxAge;
            setPosition(targetX + motionX * (1 - progress), targetY + motionY * (1 - progress),
                    targetZ + motionZ * (1 - progress));
            setRBGColorF(brighten(0x45, progress), brighten(0xAF, progress), brighten(0xFE, progress));
        }

        public float brighten(int channel, float progress) {
            return (float)Math.sqrt((channel * channel / 65025.0F) * (1 - progress) + progress);
        }

        @Override public int getFXLayer() { return 1; }

        @Override public int getBrightnessForRender(float partialTick) {
            return super.getBrightnessForRender(partialTick) & 0xFFFF0000 | 240;
        }
    }

    private static final class Poof extends ParticleExplosion {
        Poof(World world, double x, double y, double z, double dx, double dy, double dz) {
            super(world, x, y, z, dx, dy, dz);
            setParticleTextureIndex(7);
        }

        @Override
        public int getFXLayer() {
            return 1;
        }

        @Override
        public void setParticleTextureIndex(int index) {
            int frame = Math.max(0, Math.min(7, 7 - index));
            setParticleTexture(Minecraft.getMinecraft().getTextureMapBlocks().getAtlasSprite(poofSprites[frame].toString()));
        }
    }
}
