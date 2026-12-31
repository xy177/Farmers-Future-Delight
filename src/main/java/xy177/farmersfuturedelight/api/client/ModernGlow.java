package xy177.farmersfuturedelight.api.client;

import java.io.IOException;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.resources.IReloadableResourceManager;
import net.minecraft.client.shader.Framebuffer;
import net.minecraft.client.shader.ShaderGroup;
import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.apache.logging.log4j.LogManager;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;
import xy177.farmersfuturedelight.FarmerFutureDelight;

@SideOnly(Side.CLIENT)
public final class ModernGlow {
    private static final ResourceLocation EFFECT = new ResourceLocation(FarmerFutureDelight.MODID,
            "shaders/post/modern_glow.json");
    private static final ModernGlow INSTANCE = new ModernGlow();
    private final Map<Entity, Long> deadlines = new IdentityHashMap<>();
    private final List<Entity> targets = new ArrayList<>();
    private long tick;
    private boolean registered;
    private boolean unavailable;
    private boolean pending;
    private ShaderGroup effect;
    private Framebuffer outline;

    private ModernGlow() {
    }

    public static void show(Entity entity, int ticks) {
        if (ticks <= 0) {
            clear(entity);
            return;
        }
        Minecraft mc = Minecraft.getMinecraft();
        if (entity.world != mc.world || entity.isDead) return;
        if (!INSTANCE.registered) {
            MinecraftForge.EVENT_BUS.register(INSTANCE);
            ((IReloadableResourceManager) mc.getResourceManager()).registerReloadListener(manager -> {
                INSTANCE.release();
                INSTANCE.unavailable = false;
            });
            INSTANCE.registered = true;
        }
        INSTANCE.deadlines.put(entity, INSTANCE.tick + ticks);
    }

    public static void clear(Entity entity) {
        INSTANCE.deadlines.remove(entity);
    }

    @SubscribeEvent
    public void onTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.START) return;
        if (deadlines.isEmpty()) {
            release();
            return;
        }
        Minecraft mc = Minecraft.getMinecraft();
        if (!mc.isGamePaused()) tick++;
        deadlines.entrySet().removeIf(entry -> {
            Entity entity = entry.getKey();
            return tick >= entry.getValue() || entity.isDead || entity.world != mc.world
                    || mc.world.getEntityByID(entity.getEntityId()) != entity;
        });
    }

    private void release() {
        pending = false;
        if (effect != null) {
            effect.deleteShaderGroup();
            effect = null;
            outline = null;
        }
    }

    private boolean prepare(Minecraft mc) {
        try {
            if (effect == null) {
                effect = new ShaderGroup(mc.getTextureManager(), mc.getResourceManager(), mc.getFramebuffer(), EFFECT);
                outline = effect.getFramebufferRaw("final");
                effect.createBindFramebuffers(mc.displayWidth, mc.displayHeight);
            } else if (outline.framebufferWidth != mc.displayWidth || outline.framebufferHeight != mc.displayHeight) {
                effect.createBindFramebuffers(mc.displayWidth, mc.displayHeight);
            }
            return true;
        } catch (IOException | RuntimeException exception) {
            LogManager.getLogger().warn("Unable to load the modern glow effect", exception);
            release();
            unavailable = true;
            return false;
        }
    }

    private static boolean isMainPass(Framebuffer main) {
        return GL11.glGetInteger(GL30.GL_FRAMEBUFFER_BINDING) == main.framebufferObject
                && GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM) == 0;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void render(RenderWorldLastEvent event) {
        if (deadlines.isEmpty() || unavailable || !OpenGlHelper.isFramebufferEnabled()
                || !OpenGlHelper.areShadersSupported()) return;
        Minecraft mc = Minecraft.getMinecraft();
        Framebuffer main = mc.getFramebuffer();
        if (!isMainPass(main)) return;
        for (Entity entity : deadlines.keySet()) {
            if (entity.world == mc.world && !entity.isDead
                    && (entity != mc.getRenderViewEntity() || mc.gameSettings.thirdPersonView != 0)) {
                targets.add(entity);
            }
        }
        if (targets.isEmpty()) return;
        float lightX = OpenGlHelper.lastBrightnessX;
        float lightY = OpenGlHelper.lastBrightnessY;
        GlStateManager.setActiveTexture(OpenGlHelper.lightmapTexUnit);
        boolean lightmapEnabled = GL11.glIsEnabled(GL11.GL_TEXTURE_2D);
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
        int texture = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        try {
            if (!prepare(mc)) return;
            outline.framebufferClear();
            outline.bindFramebuffer(false);
            GlStateManager.depthFunc(GL11.GL_ALWAYS);
            RenderManager renderer = mc.getRenderManager();
            renderer.setRenderOutlines(true);
            try {
                for (Entity target : targets) renderer.renderEntityStatic(target, event.getPartialTicks(), false);
            } finally {
                renderer.setRenderOutlines(false);
            }
            GlStateManager.setActiveTexture(OpenGlHelper.lightmapTexUnit);
            GlStateManager.disableTexture2D();
            GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
            effect.render(event.getPartialTicks());
            pending = true;
        } finally {
            targets.clear();
            main.bindFramebuffer(true);
            GlStateManager.depthFunc(GL11.GL_LEQUAL);
            GlStateManager.depthMask(true);
            GlStateManager.enableDepth();
            GlStateManager.enableAlpha();
            GlStateManager.enableCull();
            GlStateManager.disableBlend();
            GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);
            GlStateManager.setActiveTexture(OpenGlHelper.lightmapTexUnit);
            if (lightmapEnabled) GlStateManager.enableTexture2D();
            else GlStateManager.disableTexture2D();
            GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
            GlStateManager.bindTexture(texture);
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, lightX, lightY);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void beforeHud(RenderGameOverlayEvent.Pre event) {
        if (pending && event.getType() == RenderGameOverlayEvent.ElementType.ALL) composite();
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onFrame(TickEvent.RenderTickEvent event) {
        if (event.phase == TickEvent.Phase.START) pending = false;
        else if (pending) composite();
    }

    private void composite() {
        Minecraft mc = Minecraft.getMinecraft();
        if (!isMainPass(mc.getFramebuffer())) return;
        pending = false;
        int texture = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        boolean depth = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        boolean alpha = GL11.glIsEnabled(GL11.GL_ALPHA_TEST);
        boolean blend = GL11.glIsEnabled(GL11.GL_BLEND);
        GlStateManager.matrixMode(GL11.GL_PROJECTION);
        GlStateManager.pushMatrix();
        GlStateManager.matrixMode(GL11.GL_MODELVIEW);
        GlStateManager.pushMatrix();
        try {
            GlStateManager.enableBlend();
            GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ZERO, GL11.GL_ONE);
            outline.framebufferRenderExt(mc.displayWidth, mc.displayHeight, false);
        } finally {
            GlStateManager.matrixMode(GL11.GL_PROJECTION);
            GlStateManager.popMatrix();
            GlStateManager.matrixMode(GL11.GL_MODELVIEW);
            GlStateManager.popMatrix();
            if (depth) GlStateManager.enableDepth();
            if (alpha) GlStateManager.enableAlpha();
            if (!blend) GlStateManager.disableBlend();
            GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);
            GlStateManager.bindTexture(texture);
        }
    }
}
