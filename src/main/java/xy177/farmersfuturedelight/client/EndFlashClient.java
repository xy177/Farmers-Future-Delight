package xy177.farmersfuturedelight.client;

import java.util.Random;
import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.MovingSound;
import net.minecraft.client.gui.GuiWinGame;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.DimensionType;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;
import org.lwjgl.opengl.GL11;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.FFDConfig;
import xy177.farmersfuturedelight.common.registry.FFDSounds;

@Mod.EventBusSubscriber(modid = FarmerFutureDelight.MODID, value = Side.CLIENT)
public final class EndFlashClient {
    private static final ResourceLocation TEXTURE = new ResourceLocation(FarmerFutureDelight.MODID,
            "textures/environment/celestial/end_flash.png");
    private static final int PERIOD = 600;
    private static final int SOUND_DELAY = 30;
    private static WorldClient level;
    private static Flash flash;
    private static int soundDelay;
    private static Vec3d soundDirection;

    private EndFlashClient() {
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft minecraft = Minecraft.getMinecraft();
        WorldClient world = minecraft.world;
        if (level != world || !FFDConfig.endFlashes) {
            level = world;
            flash = null;
            soundDelay = 0;
            soundDirection = null;
        }
        if (world == null || !isEnabled(world) || minecraft.isGamePaused()) return;

        if (soundDelay > 0 && --soundDelay == 0) {
            minecraft.getSoundHandler().playSound(new Rumble(world, soundDirection));
        }
        if (flash == null) flash = new Flash();
        flash.tick(world.getWorldTime());
        if (flash.current > 0.0F && flash.previous <= 0.0F && !(minecraft.currentScreen instanceof GuiWinGame)) {
            float pitch = -flash.pitch * ((float) Math.PI / 180.0F);
            float yaw = -flash.yaw * ((float) Math.PI / 180.0F) - (float) Math.PI;
            float horizontal = -(float) Math.cos(pitch);
            soundDirection = new Vec3d((float) Math.sin(yaw) * horizontal, (float) Math.sin(pitch),
                    (float) Math.cos(yaw) * horizontal).scale(10.0D);
            soundDelay = SOUND_DELAY;
        }
    }

    static void renderSky(float partialTicks) {
        float intensity = intensity(partialTicks);
        Minecraft minecraft = Minecraft.getMinecraft();
        if (intensity <= 1.0E-5F || minecraft.world.provider.getSkyRenderer() != null
                || minecraft.ingameGUI.getBossOverlay().shouldCreateFog()) return;

        GlStateManager.pushMatrix();
        GlStateManager.depthMask(false);
        GlStateManager.disableAlpha();
        GlStateManager.tryBlendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE,
                GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);
        try {
            minecraft.getTextureManager().bindTexture(TEXTURE);
            GlStateManager.color(intensity, intensity, intensity, intensity);
            GlStateManager.rotate(180.0F - flash.yaw, 0.0F, 1.0F, 0.0F);
            GlStateManager.rotate(-90.0F - flash.pitch, 1.0F, 0.0F, 0.0F);
            Tessellator tessellator = Tessellator.getInstance();
            BufferBuilder buffer = tessellator.getBuffer();
            buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX);
            buffer.pos(-60.0D, 100.0D, -60.0D).tex(0.0D, 0.0D).endVertex();
            buffer.pos(60.0D, 100.0D, -60.0D).tex(1.0D, 0.0D).endVertex();
            buffer.pos(60.0D, 100.0D, 60.0D).tex(1.0D, 1.0D).endVertex();
            buffer.pos(-60.0D, 100.0D, 60.0D).tex(0.0D, 1.0D).endVertex();
            tessellator.draw();
        } finally {
            GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
            GlStateManager.tryBlendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA,
                    GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA,
                    GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);
            GlStateManager.enableAlpha();
            GlStateManager.depthMask(true);
            GlStateManager.popMatrix();
        }
    }

    static float skyLight(float partialTicks) {
        float intensity = intensity(partialTicks);
        if (intensity <= 0.0F || FFDClientOptions.hideSkyFlashes()) return 0.0F;
        return Minecraft.getMinecraft().ingameGUI.getBossOverlay().shouldCreateFog() ? intensity / 3.0F : intensity;
    }

    static boolean isEnabled(World world) {
        return FFDConfig.endFlashes && world.provider.getDimensionType() == DimensionType.THE_END;
    }

    public static float intensity(float partialTicks) {
        return !FFDConfig.endFlashes || flash == null || level != Minecraft.getMinecraft().world ? 0.0F
                : flash.previous + (flash.current - flash.previous) * partialTicks;
    }

    private static final class Flash {
        private long period;
        private int offset;
        private int duration = 1;
        private float pitch;
        private float yaw;
        private float previous;
        private float current;

        public void tick(long clock) {
            long nextPeriod = clock / PERIOD;
            if (period != nextPeriod) {
                period = nextPeriod;
                Random random = new Random(period);
                random.nextFloat();
                offset = random.nextInt(201);
                duration = 100 + random.nextInt(Math.min(380, PERIOD - offset) - 99);
                pitch = -60.0F + 70.0F * random.nextFloat();
                yaw = -180.0F + 360.0F * random.nextFloat();
            }
            previous = current;
            long elapsed = clock % PERIOD - offset;
            current = elapsed <= 0 || elapsed >= duration ? 0.0F
                    : (float) Math.sin(elapsed * (float) Math.PI / duration);
        }
    }

    private static final class Rumble extends MovingSound {
        private final WorldClient world;
        private final Vec3d direction;

        private Rumble(WorldClient world, Vec3d direction) {
            super(FFDSounds.END_FLASH_RUMBLE, SoundCategory.WEATHER);
            this.world = world;
            this.direction = direction;
            attenuationType = AttenuationType.NONE;
            volume = 1.0F;
            update();
        }

        @Override
        public void update() {
            Minecraft minecraft = Minecraft.getMinecraft();
            Entity view = minecraft.getRenderViewEntity();
            if (!FFDConfig.endFlashes || minecraft.world != world || view == null) {
                donePlaying = true;
                return;
            }
            Vec3d position = view.getPositionEyes(1.0F).add(direction);
            xPosF = (float) position.x;
            yPosF = (float) position.y;
            zPosF = (float) position.z;
        }
    }
}
