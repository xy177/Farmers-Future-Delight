package xy177.farmersfuturedelight.client;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.renderer.ActiveRenderInfo;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraftforge.client.event.EntityViewRenderEvent;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;
import org.lwjgl.opengl.GL11;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.FFDConfig;
import xy177.farmersfuturedelight.common.entity.EntityCamel;
import xy177.farmersfuturedelight.common.network.PacketLocatorBar;
import xy177.farmersfuturedelight.common.network.PacketLocatorBar.Marker;

@Mod.EventBusSubscriber(modid = FarmerFutureDelight.MODID, value = Side.CLIENT)
public final class FFDLocatorBarClient {
    private static final ResourceLocation BACKGROUND = sprite("locator_bar_background");
    private static final ResourceLocation ARROW_UP = sprite("locator_bar_arrow_up");
    private static final ResourceLocation ARROW_DOWN = sprite("locator_bar_arrow_down");
    private static final ResourceLocation[] DOTS = {
        sprite("locator_bar_dot/default_0"), sprite("locator_bar_dot/default_1"),
        sprite("locator_bar_dot/default_2"), sprite("locator_bar_dot/default_3")
    };
    private static final Map<UUID, Marker> MARKERS = new HashMap<>();
    private static WorldClient activeWorld;
    private static EntityPlayerSP experiencePlayer;
    private static float lastExperience;
    private static int experienceStartTick = -100;
    private static float currentFov = 70.0F;
    private static float worldFov = 70.0F;

    private FFDLocatorBarClient() {
    }

    public static void apply(PacketLocatorBar packet) {
        WorldClient world = Minecraft.getMinecraft().world;
        if (world == null || world.provider.getDimension() != packet.dimension) return;
        if (packet.reset || activeWorld != world) MARKERS.clear();
        activeWorld = world;
        for (UUID id : packet.removals) MARKERS.remove(id);
        for (Marker marker : packet.updates) MARKERS.put(marker.id, marker);
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft minecraft = Minecraft.getMinecraft();
        if (activeWorld != minecraft.world) {
            MARKERS.clear();
            activeWorld = minecraft.world;
        }
        EntityPlayerSP player = minecraft.player;
        if (player != experiencePlayer) {
            experiencePlayer = player;
            experienceStartTick = -100;
            lastExperience = player == null ? 0.0F : player.experience;
        } else if (player != null && lastExperience != player.experience) {
            lastExperience = player.experience;
            experienceStartTick = player.ticksExisted;
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onFov(EntityViewRenderEvent.FOVModifier event) {
        currentFov = event.getFOV();
    }

    @SubscribeEvent
    public static void captureWorldFov(RenderWorldLastEvent event) {
        worldFov = currentFov;
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void render(RenderGameOverlayEvent.Pre event) {
        RenderGameOverlayEvent.ElementType type = event.getType();
        if (type != RenderGameOverlayEvent.ElementType.EXPERIENCE
                && type != RenderGameOverlayEvent.ElementType.JUMPBAR) return;
        Minecraft minecraft = Minecraft.getMinecraft();
        EntityPlayerSP player = minecraft.player;
        if (!FFDConfig.playerLocatorBar || MARKERS.isEmpty() || player == null
                || activeWorld != minecraft.world || minecraft.getRenderViewEntity() == null) return;

        boolean hasExperience = minecraft.playerController.gameIsSurvivalOrAdventure();
        boolean showExperience = hasExperience && player.ticksExisted - experienceStartTick < 100;
        if (type == RenderGameOverlayEvent.ElementType.JUMPBAR) {
            Entity mount = player.getRidingEntity();
            boolean cooling = mount instanceof EntityCamel && ((EntityCamel) mount).getDashCooldown() > 0;
            if (player.getHorseJumpPower() > 0.0F || cooling) return;
            if (showExperience) {
                drawExperienceBar(minecraft, event.getResolution());
                event.setCanceled(true);
                return;
            }
        } else if (showExperience) {
            return;
        }

        drawLocator(minecraft, event.getResolution(), event.getPartialTicks(), hasExperience);
        event.setCanceled(true);
    }

    public static void drawLocator(Minecraft minecraft, ScaledResolution resolution, float partialTicks,
                                    boolean hasExperience) {
        Entity view = minecraft.getRenderViewEntity();
        int width = resolution.getScaledWidth();
        int top = resolution.getScaledHeight() - 29;
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA,
                GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA, GlStateManager.SourceFactor.ONE,
                GlStateManager.DestFactor.ZERO);
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        drawBackground(minecraft, (width - 182) / 2, top);
        if (hasExperience) drawLevel(minecraft, width, top);

        Vec3d camera = minecraft.gameSettings.thirdPersonView == 0
                ? view.getPositionEyes(partialTicks) : ActiveRenderInfo.projectViewFromEntity(view, partialTicks);
        float yaw = view.prevRotationYaw + MathHelper.wrapDegrees(view.rotationYaw - view.prevRotationYaw) * partialTicks;
        float pitch = view.prevRotationPitch + (view.rotationPitch - view.prevRotationPitch) * partialTicks;
        if (minecraft.gameSettings.thirdPersonView == 2) {
            yaw += 180.0F;
            pitch = -pitch;
        }
        List<Marker> markers = new ArrayList<>(MARKERS.values());
        markers.sort(Comparator.comparingDouble((Marker marker) -> distanceSquared(marker, view)).reversed());
        for (Marker marker : markers) {
            if (marker.id.equals(view.getUniqueID())) continue;
            drawMarker(minecraft, resolution, marker, view, camera, yaw, pitch, top, partialTicks);
        }
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        minecraft.getTextureManager().bindTexture(Gui.ICONS);
    }

    public static void drawMarker(Minecraft minecraft, ScaledResolution resolution, Marker marker,
                                   Entity view, Vec3d camera, float yaw, float pitch, int top, float partialTicks) {
        Vec3d target = markerPosition(marker, camera, partialTicks);
        float bearing = marker.mode == PacketLocatorBar.AZIMUTH ? marker.azimuth
                : (float) MathHelper.atan2(camera.x - target.x, target.z - camera.z);
        float difference = MathHelper.wrapDegrees(bearing * 57.295776F - yaw);
        if (difference <= -60.0F || difference > 60.0F) return;
        int x = MathHelper.ceil((resolution.getScaledWidth() - 9) / 2.0F)
                + MathHelper.floor(difference * 173.0D / 120.0D);
        float distance = MathHelper.sqrt(distanceSquared(marker, view));
        int dot = distance < 128.0F ? 0
                : distance >= 332.0F ? 3 : 1 + MathHelper.floor((distance - 128.0F) / 204.0F * 2.0F);
        int color = marker.color;
        GlStateManager.color((color >> 16 & 255) / 255.0F, (color >> 8 & 255) / 255.0F,
                (color & 255) / 255.0F, 1.0F);
        minecraft.getTextureManager().bindTexture(DOTS[dot]);
        Gui.drawModalRectWithCustomSizedTexture(x, top - 2, 0, 0, 9, 9, 9, 9);
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);

        int direction = arrowDirection(marker, target.subtract(camera), yaw, pitch, worldFov);
        if (direction != 0) {
            minecraft.getTextureManager().bindTexture(direction > 0 ? ARROW_UP : ARROW_DOWN);
            int frame = minecraft.ingameGUI.getUpdateCounter() % 14 < 10 ? 0 : 5;
            Gui.drawModalRectWithCustomSizedTexture(x + 1, top - direction * 6, 0, frame, 7, 5, 7, 10);
        }
    }

    public static Vec3d markerPosition(Marker marker, Vec3d camera, float partialTicks) {
        if (marker.mode == PacketLocatorBar.AZIMUTH) return camera;
        if (marker.mode == PacketLocatorBar.CHUNK) {
            return new Vec3d((marker.x << 4) + 8.5D, camera.y, (marker.z << 4) + 8.5D);
        }
        EntityPlayer player = activeWorld.getPlayerEntityByUUID(marker.id);
        if (player != null) {
            BlockPos pos = player.getPosition();
            if (Math.abs(pos.getX() - marker.x) + Math.abs(pos.getY() - marker.y)
                    + Math.abs(pos.getZ() - marker.z) <= 3) return player.getPositionEyes(partialTicks);
        }
        return new Vec3d(marker.x + 0.5D, marker.y + 0.5D, marker.z + 0.5D);
    }

    public static double distanceSquared(Marker marker, Entity view) {
        if (marker.mode == PacketLocatorBar.AZIMUTH) return Double.POSITIVE_INFINITY;
        if (marker.mode == PacketLocatorBar.CHUNK) {
            return view.getDistanceSq((marker.x << 4) + 8.5D, MathHelper.floor(view.posY) + 0.5D,
                    (marker.z << 4) + 8.5D);
        }
        return view.getDistanceSq(marker.x + 0.5D, marker.y + 0.5D, marker.z + 0.5D);
    }

    public static int arrowDirection(Marker marker, Vec3d delta, float yaw, float pitch, float fov) {
        double verticalLimit = Math.tan(Math.toRadians(fov) * 0.5D);
        double pitchRadians = Math.toRadians(pitch);
        double sin = Math.sin(pitchRadians);
        double cos = Math.cos(pitchRadians);
        if (marker.mode != PacketLocatorBar.BLOCK) {
            return sin > cos * verticalLimit ? 1
                    : sin < -cos * verticalLimit ? -1 : 0;
        }
        double yawRadians = Math.toRadians(yaw);
        double horizontal = delta.z * Math.cos(yawRadians) - delta.x * Math.sin(yawRadians);
        double depth = horizontal * cos - delta.y * sin;
        double up = delta.y * cos + horizontal * sin;
        if (depth <= 0.0D || Math.abs(up) > depth * verticalLimit) return (int) Math.signum(up);
        return 0;
    }

    public static void drawExperienceBar(Minecraft minecraft, ScaledResolution resolution) {
        int width = resolution.getScaledWidth();
        int x = (width - 182) / 2;
        int top = resolution.getScaledHeight() - 29;
        minecraft.getTextureManager().bindTexture(Gui.ICONS);
        Gui.drawModalRectWithCustomSizedTexture(x, top, 0, 64, 182, 5, 256, 256);
        int filled = MathHelper.floor(minecraft.player.experience * 183.0F);
        if (filled > 0) Gui.drawModalRectWithCustomSizedTexture(x, top, 0, 69, filled, 5, 256, 256);
        drawLevel(minecraft, width, top);
    }

    public static void drawLevel(Minecraft minecraft, int width, int top) {
        if (minecraft.player.experienceLevel <= 0) return;
        String text = Integer.toString(minecraft.player.experienceLevel);
        int x = (width - minecraft.fontRenderer.getStringWidth(text)) / 2;
        int y = top - 6;
        minecraft.fontRenderer.drawString(text, x + 1, y, 0);
        minecraft.fontRenderer.drawString(text, x - 1, y, 0);
        minecraft.fontRenderer.drawString(text, x, y + 1, 0);
        minecraft.fontRenderer.drawString(text, x, y - 1, 0);
        minecraft.fontRenderer.drawString(text, x, y, 0x80FF20);
    }

    public static void drawBackground(Minecraft minecraft, int x, int y) {
        minecraft.getTextureManager().bindTexture(BACKGROUND);
        Tessellator tessellator = Tessellator.getInstance();
        BufferBuilder buffer = tessellator.getBuffer();
        buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX);
        tile(buffer, x, y, 0, 5);
        for (int offset = 5; offset < 177; offset += 2) tile(buffer, x + offset, y, 5, 2);
        tile(buffer, x + 177, y, 7, 5);
        tessellator.draw();
    }

    public static void tile(BufferBuilder buffer, int x, int y, int textureX, int width) {
        double left = textureX / 12.0D;
        double right = (textureX + width) / 12.0D;
        buffer.pos(x, y + 5, 0).tex(left, 1).endVertex();
        buffer.pos(x + width, y + 5, 0).tex(right, 1).endVertex();
        buffer.pos(x + width, y, 0).tex(right, 0).endVertex();
        buffer.pos(x, y, 0).tex(left, 0).endVertex();
    }

    public static ResourceLocation sprite(String name) {
        return new ResourceLocation(FarmerFutureDelight.MODID, "textures/gui/sprites/hud/" + name + ".png");
    }
}
