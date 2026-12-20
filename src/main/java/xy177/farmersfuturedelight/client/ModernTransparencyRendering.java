package xy177.farmersfuturedelight.client;

import java.io.IOException;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GLAllocation;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.RenderGlobal;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.shader.Framebuffer;
import net.minecraft.entity.Entity;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.text.Style;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.util.text.TextFormatting;
import org.apache.logging.log4j.LogManager;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GLContext;
import xy177.farmersfuturedelight.common.FFDConfig;

public final class ModernTransparencyRendering {
    private static final int BOUNDS = 0;
    private static final int BINS_FIRST = 1;
    private static final int BINS_SECOND = 2;
    private static final int ACCUMULATION = 3;
    private static final int FIRST_AUX_UNIT = GL13.GL_TEXTURE2;
    private static final int[] TEXTURES = new int[4];
    private static final int[] FRAMES = new int[3];
    private static final int[] PREVIOUS_TEXTURES = new int[7];
    private static final IntBuffer BINS_ATTACHMENTS = GLAllocation.createDirectByteBuffer(8).asIntBuffer();
    private static final FloatBuffer ZERO = GLAllocation.createDirectFloatBuffer(4);
    private static final FloatBuffer EMPTY_DEPTH = GLAllocation.createDirectFloatBuffer(4);
    private static final FloatBuffer EMPTY_BOUNDS = GLAllocation.createDirectFloatBuffer(4);
    private static final FloatBuffer PROJECTION = GLAllocation.createDirectFloatBuffer(16);
    private static final FloatBuffer CLOUD_PROJECTION = GLAllocation.createDirectFloatBuffer(16);
    private static final List<EffectBatch> effects = new ArrayList<>();
    private static boolean enabled = true;
    private static boolean active;
    private static boolean capturedClouds;
    private static boolean unavailable;
    private static int program;
    private static int width;
    private static int height;
    private static int depthBuffer;
    private static int cloudsFrame;
    private static int cloudsColor;
    private static int cloudsDepth;
    private static int phaseUniform;
    private static int targetSizeUniform;
    private static int projectionUniform;
    private static int fogModeUniform;
    private static int chunkVisibilityUniform;
    private static int rotationUniform;
    private static int rangeUniform;
    private static int cylindricalUniform;
    private static int skySizeUniform;
    private static int cloudsProjectionUniform;
    private static int cloudsGeometryUniform;
    private static int hasCloudsUniform;

    static {
        BINS_ATTACHMENTS.put(GL30.GL_COLOR_ATTACHMENT0).put(GL30.GL_COLOR_ATTACHMENT1).flip();
        EMPTY_BOUNDS.put(-1.0e20F).put(0.0F).put(-1.0F).put(-1.0F).flip();
        EMPTY_DEPTH.put(0, 1.0F);
    }

    private ModernTransparencyRendering() {
    }

    static boolean toggle() {
        Minecraft minecraft = Minecraft.getMinecraft();
        if (minecraft.world == null || minecraft.currentScreen != null) return false;
        enabled = !enabled;
        minecraft.ingameGUI.getChatGUI().printChatMessage(new TextComponentString("")
                .appendSibling(new TextComponentTranslation("debug.prefix")
                        .setStyle(new Style().setColor(TextFormatting.YELLOW).setBold(true)))
                .appendText(" ").appendSibling(new TextComponentTranslation(
                        "debug.farmers_future_delight.transparency." + (enabled ? "on" : "off"))));
        return true;
    }

    static boolean canRender() {
        if (!enabled || unavailable || !OpenGlHelper.isFramebufferEnabled() || !GLContext.getCapabilities().OpenGL30
                || GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM) != 0) return false;
        Minecraft minecraft = Minecraft.getMinecraft();
        Framebuffer main = minecraft.getFramebuffer();
        return !minecraft.gameSettings.anaglyph && main.depthBuffer > 0
                && GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING) == main.framebufferObject
                && GL11.glGetInteger(GL20.GL_MAX_DRAW_BUFFERS) >= 2
                && GL11.glGetInteger(GL20.GL_MAX_TEXTURE_IMAGE_UNITS) >= 9
                && GL11.glGetInteger(GL20.GL_MAX_COMBINED_TEXTURE_IMAGE_UNITS) >= 9;
    }

    static void beginWorldPass() {
        active = false;
        capturedClouds = false;
        effects.clear();
    }

    static void beginTerrain() {
        if (canRender()) {
            active = prepare(Minecraft.getMinecraft().getFramebuffer(), GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE));
        }
    }

    static boolean isActive() {
        return active;
    }

    static boolean hasCloudBackground() {
        return capturedClouds;
    }

    static int cloudColorTexture() {
        return cloudsColor;
    }

    static int cloudDepthTexture() {
        return cloudsDepth;
    }

    static void setCloudProjection(int uniform) {
        GL20.glUniform2f(uniform, CLOUD_PROJECTION.get(14), CLOUD_PROJECTION.get(10));
    }

    public static int cloudRenderOrder(int original) {
        if (FFDConfig.improvedTransparency && Minecraft.getMinecraft().world.provider.getCloudRenderer() == null) {
            beginTerrain();
            if (active) return -1;
        }
        return original;
    }

    public static void renderClouds(RenderGlobal renderer, float partialTicks, int pass,
            double x, double y, double z) {
        Minecraft minecraft = Minecraft.getMinecraft();
        if (!active || minecraft.world.provider.getCloudRenderer() != null) {
            if (!ModernCloudRendering.render(minecraft, partialTicks, pass, x, y, z, null)) {
                renderer.renderClouds(partialTicks, pass, x, y, z);
            }
            return;
        }
        if (capturedClouds) return;
        boolean writeDepth = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
        GL11.glGetFloat(GL11.GL_PROJECTION_MATRIX, CLOUD_PROJECTION);
        GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, cloudsFrame);
        try {
            GlStateManager.depthMask(true);
            GL30.glClearBuffer(GL11.GL_COLOR, 0, ZERO);
            GL30.glClearBuffer(GL11.GL_DEPTH, 0, EMPTY_DEPTH);
            if (!ModernCloudRendering.render(minecraft, partialTicks, pass, x, y, z, CLOUD_PROJECTION)) {
                renderer.renderClouds(partialTicks, pass, x, y, z);
            }
            capturedClouds = true;
        } finally {
            GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, minecraft.getFramebuffer().framebufferObject);
            GlStateManager.depthMask(writeDepth);
        }
    }

    public static void drawEffectBatch(Tessellator tessellator) {
        if (!FFDConfig.improvedTransparency || !active || GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK)
                || GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM) != 0) {
            tessellator.draw();
            return;
        }
        BufferBuilder buffer = tessellator.getBuffer();
        if (buffer.getVertexCount() > 0) {
            effects.add(new EffectBatch(buffer.getVertexState(), buffer.getDrawMode(),
                    GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D), GL11.glIsEnabled(GL11.GL_CULL_FACE)));
        }
        buffer.finishDrawing();
        buffer.reset();
    }

    public static void renderEffects() {
        if (effects.isEmpty()) return;
        int atlas = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        boolean cull = GL11.glIsEnabled(GL11.GL_CULL_FACE);
        Minecraft.getMinecraft().entityRenderer.enableLightmap();
        try {
            for (EffectBatch effect : effects) {
                if (effect.cull) GlStateManager.enableCull();
                else GlStateManager.disableCull();
                GlStateManager.bindTexture(effect.texture);
                Tessellator tessellator = Tessellator.getInstance();
                BufferBuilder buffer = tessellator.getBuffer();
                buffer.begin(effect.drawMode, effect.vertices.getVertexFormat());
                buffer.setVertexState(effect.vertices);
                tessellator.draw();
            }
        } finally {
            if (cull) GlStateManager.enableCull();
            else GlStateManager.disableCull();
            Minecraft.getMinecraft().entityRenderer.disableLightmap();
            GlStateManager.bindTexture(atlas);
        }
    }

    static int renderLayer(RenderGlobal renderer, BlockRenderLayer layer, double partialTicks, int pass, Entity view) {
        Minecraft minecraft = Minecraft.getMinecraft();
        Framebuffer main = minecraft.getFramebuffer();
        int activeTexture = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);
        if (!prepare(main, activeTexture)) return ModernFogRendering.renderLegacyLayer(renderer, layer, partialTicks, pass, view);

        int blendSrc = GL11.glGetInteger(GL14.GL_BLEND_SRC_RGB);
        int blendDst = GL11.glGetInteger(GL14.GL_BLEND_DST_RGB);
        int blendSrcAlpha = GL11.glGetInteger(GL14.GL_BLEND_SRC_ALPHA);
        int blendDstAlpha = GL11.glGetInteger(GL14.GL_BLEND_DST_ALPHA);
        int blendEquation = GL11.glGetInteger(GL20.GL_BLEND_EQUATION_RGB);
        int blendEquationAlpha = GL11.glGetInteger(GL20.GL_BLEND_EQUATION_ALPHA);
        boolean blend = GL11.glIsEnabled(GL11.GL_BLEND);
        boolean depth = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        boolean writeDepth = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
        boolean alpha = GL11.glIsEnabled(GL11.GL_ALPHA_TEST);
        boolean fog = ModernFogRendering.terrainFogEnabled(view, partialTicks);
        for (int i = 0; i < PREVIOUS_TEXTURES.length; ++i) {
            GL13.glActiveTexture(FIRST_AUX_UNIT + i);
            PREVIOUS_TEXTURES[i] = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        }
        GL13.glActiveTexture(activeTexture);
        GlStateManager.disableAlpha();
        GlStateManager.depthMask(false);
        GlStateManager.enableBlend();
        GL20.glUseProgram(program);
        try {
            bindAuxiliary(0, ModernFogRendering.getSkyTexture());
            bindAuxiliary(1, 0);
            bindAuxiliary(2, 0);
            bindAuxiliary(3, 0);
            bindAuxiliary(4, 0);
            bindAuxiliary(5, capturedClouds ? cloudsColor : 0);
            bindAuxiliary(6, capturedClouds ? cloudsDepth : 0);
            GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
            GL11.glGetFloat(GL11.GL_PROJECTION_MATRIX, PROJECTION);
            GL20.glUniform2f(projectionUniform, PROJECTION.get(14), PROJECTION.get(10));
            GL20.glUniform2f(targetSizeUniform, width, height);
            setCloudProjection(cloudsProjectionUniform);
            GL20.glUniform1i(hasCloudsUniform, capturedClouds ? 1 : 0);
            GL20.glUniform1i(cloudsGeometryUniform, 0);
            int fogMode = ModernFogRendering.getFogMode(fog);
            GL20.glUniform1i(fogModeUniform, fogMode);
            GL20.glUniform1f(chunkVisibilityUniform, 1.0F);
            ModernFogRendering.setTerrainFog(rotationUniform, rangeUniform, cylindricalUniform, skySizeUniform);

            bindPhase(0, GL14.GL_MAX, EMPTY_BOUNDS);
            int chunks = renderTerrainCoverage(renderer, layer, partialTicks, pass, view, fogMode);
            if (chunks == 0 && effects.isEmpty() && !capturedClouds) return 0;
            renderEffects();
            renderCloudGeometry();

            bindAuxiliary(1, TEXTURES[BOUNDS]);
            GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
            bindPhase(1, GL14.GL_FUNC_ADD, ZERO);
            GL30.glClearBuffer(GL11.GL_COLOR, 1, ZERO);
            renderTerrainCoverage(renderer, layer, partialTicks, pass, view, fogMode);
            renderEffects();
            renderCloudGeometry();

            bindAuxiliary(2, TEXTURES[BINS_FIRST]);
            bindAuxiliary(3, TEXTURES[BINS_SECOND]);
            GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
            bindPhase(2, GL14.GL_FUNC_ADD, ZERO);
            ModernChunkFade.renderLayer(renderer, layer, partialTicks, pass, view, chunkVisibilityUniform);
            renderEffects();
            renderCloudGeometry();

            bindAuxiliary(4, TEXTURES[ACCUMULATION]);
            GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
            GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, main.framebufferObject);
            GL20.glUniform1i(phaseUniform, 3);
            GlStateManager.disableDepth();
            GlStateManager.tryBlendFuncSeparate(GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA,
                    GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA);
            drawFullscreen();
            return chunks;
        } finally {
            effects.clear();
            GL20.glUseProgram(0);
            GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, main.framebufferObject);
            for (int i = 0; i < PREVIOUS_TEXTURES.length; ++i) {
                bindAuxiliary(i, PREVIOUS_TEXTURES[i]);
            }
            GlStateManager.setActiveTexture(activeTexture);
            GL20.glBlendEquationSeparate(blendEquation, blendEquationAlpha);
            GlStateManager.tryBlendFuncSeparate(blendSrc, blendDst, blendSrcAlpha, blendDstAlpha);
            if (!blend) GlStateManager.disableBlend();
            if (depth) GlStateManager.enableDepth();
            GlStateManager.depthMask(writeDepth);
            if (alpha) GlStateManager.enableAlpha();
        }
    }

    private static int renderTerrainCoverage(RenderGlobal renderer, BlockRenderLayer layer, double partialTicks,
                                             int pass, Entity view, int fogMode) {
        return fogMode == 0 && ModernChunkFade.isFading()
                ? ModernChunkFade.renderLayer(renderer, layer, partialTicks, pass, view, chunkVisibilityUniform)
                : renderer.renderBlockLayer(layer, partialTicks, pass, view);
    }

    public static void renderCloudGeometry() {
        if (!capturedClouds) return;
        GL20.glUniform1i(cloudsGeometryUniform, 1);
        drawFullscreen();
        GL20.glUniform1i(cloudsGeometryUniform, 0);
    }

    public static void drawFullscreen() {
        Tessellator tessellator = Tessellator.getInstance();
        BufferBuilder buffer = tessellator.getBuffer();
        buffer.begin(GL11.GL_TRIANGLES, DefaultVertexFormats.POSITION);
        buffer.pos(-1, -1, 0).endVertex();
        buffer.pos(3, -1, 0).endVertex();
        buffer.pos(-1, 3, 0).endVertex();
        tessellator.draw();
    }

    public static void bindPhase(int phase, int equation, FloatBuffer clear) {
        GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, FRAMES[phase]);
        GL20.glUniform1i(phaseUniform, phase);
        GlStateManager.glBlendEquation(equation);
        GlStateManager.tryBlendFuncSeparate(GL11.GL_ONE, GL11.GL_ONE, GL11.GL_ONE, GL11.GL_ONE);
        GL30.glClearBuffer(GL11.GL_COLOR, 0, clear);
    }

    public static void bindAuxiliary(int index, int texture) {
        int activeTexture = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);
        GL13.glActiveTexture(FIRST_AUX_UNIT + index);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture);
        GL13.glActiveTexture(activeTexture);
    }

    public static boolean prepare(Framebuffer main, int activeTexture) {
        if (program != 0 && width == main.framebufferTextureWidth && height == main.framebufferTextureHeight
                && depthBuffer == main.depthBuffer) return true;
        try {
            if (program == 0) loadProgram();
            width = main.framebufferTextureWidth;
            height = main.framebufferTextureHeight;
            depthBuffer = main.depthBuffer;
            GlStateManager.setActiveTexture(FIRST_AUX_UNIT);
            int texture = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
            try {
                deleteTargets();
                for (int i = 0; i < TEXTURES.length; ++i) {
                    TEXTURES[i] = GlStateManager.generateTexture();
                    GlStateManager.bindTexture(TEXTURES[i]);
                    GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
                    GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
                    GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, i == BOUNDS ? GL30.GL_RGBA32F : GL30.GL_RGBA16F,
                            width, height, 0, GL11.GL_RGBA, GL11.GL_FLOAT, (java.nio.ByteBuffer) null);
                }
                createTarget(0, TEXTURES[BOUNDS], 0);
                createTarget(1, TEXTURES[BINS_FIRST], TEXTURES[BINS_SECOND]);
                createTarget(2, TEXTURES[ACCUMULATION], 0);
                createCloudTarget();
            } finally {
                GlStateManager.bindTexture(texture);
                GlStateManager.setActiveTexture(activeTexture);
                GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, main.framebufferObject);
            }
            return true;
        } catch (IOException failure) {
            deleteTargets();
            if (program != 0) GL20.glDeleteProgram(program);
            program = 0;
            unavailable = true;
            LogManager.getLogger().warn("Unable to initialize improved transparency", failure);
            return false;
        }
    }

    public static void createTarget(int phase, int first, int second) throws IOException {
        FRAMES[phase] = GL30.glGenFramebuffers();
        GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, FRAMES[phase]);
        GL30.glFramebufferRenderbuffer(GL30.GL_DRAW_FRAMEBUFFER, GL30.GL_DEPTH_ATTACHMENT, GL30.GL_RENDERBUFFER, depthBuffer);
        GL30.glFramebufferTexture2D(GL30.GL_DRAW_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0, GL11.GL_TEXTURE_2D, first, 0);
        if (second == 0) {
            GL11.glDrawBuffer(GL30.GL_COLOR_ATTACHMENT0);
        } else {
            GL30.glFramebufferTexture2D(GL30.GL_DRAW_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT1, GL11.GL_TEXTURE_2D, second, 0);
            GL20.glDrawBuffers(BINS_ATTACHMENTS);
        }
        int status = GL30.glCheckFramebufferStatus(GL30.GL_DRAW_FRAMEBUFFER);
        if (status != GL30.GL_FRAMEBUFFER_COMPLETE) throw new IOException("Transparency framebuffer status " + status);
    }

    public static void deleteTargets() {
        if (cloudsFrame != 0) GL30.glDeleteFramebuffers(cloudsFrame);
        if (cloudsColor != 0) GlStateManager.deleteTexture(cloudsColor);
        if (cloudsDepth != 0) GlStateManager.deleteTexture(cloudsDepth);
        cloudsFrame = 0;
        cloudsColor = 0;
        cloudsDepth = 0;
        for (int i = 0; i < FRAMES.length; ++i) {
            if (FRAMES[i] != 0) GL30.glDeleteFramebuffers(FRAMES[i]);
            FRAMES[i] = 0;
        }
        for (int i = 0; i < TEXTURES.length; ++i) {
            if (TEXTURES[i] != 0) GlStateManager.deleteTexture(TEXTURES[i]);
            TEXTURES[i] = 0;
        }
    }

    public static void createCloudTarget() throws IOException {
        cloudsColor = createCloudTexture(GL11.GL_RGBA8, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE);
        cloudsDepth = createCloudTexture(GL14.GL_DEPTH_COMPONENT24, GL11.GL_DEPTH_COMPONENT, GL11.GL_UNSIGNED_INT);
        cloudsFrame = GL30.glGenFramebuffers();
        GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, cloudsFrame);
        GL30.glFramebufferTexture2D(GL30.GL_DRAW_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0, GL11.GL_TEXTURE_2D, cloudsColor, 0);
        GL30.glFramebufferTexture2D(GL30.GL_DRAW_FRAMEBUFFER, GL30.GL_DEPTH_ATTACHMENT, GL11.GL_TEXTURE_2D, cloudsDepth, 0);
        GL11.glDrawBuffer(GL30.GL_COLOR_ATTACHMENT0);
        int status = GL30.glCheckFramebufferStatus(GL30.GL_DRAW_FRAMEBUFFER);
        if (status != GL30.GL_FRAMEBUFFER_COMPLETE) throw new IOException("Cloud framebuffer status " + status);
    }

    public static int createCloudTexture(int internal, int format, int type) {
        int texture = GlStateManager.generateTexture();
        GlStateManager.bindTexture(texture);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
        GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, internal, width, height, 0, format, type, (java.nio.ByteBuffer) null);
        return texture;
    }

    public static void loadProgram() throws IOException {
        int vertex = 0;
        int fragment = 0;
        try {
            vertex = ModernFogRendering.compile(GL20.GL_VERTEX_SHADER, "modern_transparency.vsh");
            fragment = ModernFogRendering.compile(GL20.GL_FRAGMENT_SHADER, "modern_transparency.fsh");
            program = GL20.glCreateProgram();
            GL20.glAttachShader(program, vertex);
            GL20.glAttachShader(program, fragment);
            GL20.glLinkProgram(program);
            if (GL20.glGetProgrami(program, GL20.GL_LINK_STATUS) == GL11.GL_FALSE) {
                throw new IOException(GL20.glGetProgramInfoLog(program, 4096));
            }
            GL20.glUseProgram(program);
            String[] samplers = {"BlockAtlas", "Lightmap", "Sky", "Bounds", "Transmittance0", "Transmittance1", "Accumulation",
                    "CloudsColor", "CloudsDepth"};
            for (int i = 0; i < samplers.length; ++i) GL20.glUniform1i(GL20.glGetUniformLocation(program, samplers[i]), i);
            phaseUniform = GL20.glGetUniformLocation(program, "Phase");
            targetSizeUniform = GL20.glGetUniformLocation(program, "TargetSize");
            projectionUniform = GL20.glGetUniformLocation(program, "ProjectionDepth");
            fogModeUniform = GL20.glGetUniformLocation(program, "FogMode");
            chunkVisibilityUniform = GL20.glGetUniformLocation(program, "ChunkVisibility");
            rotationUniform = GL20.glGetUniformLocation(program, "ViewToWorld");
            rangeUniform = GL20.glGetUniformLocation(program, "FogRange");
            cylindricalUniform = GL20.glGetUniformLocation(program, "CylindricalFog");
            skySizeUniform = GL20.glGetUniformLocation(program, "SkySize");
            cloudsProjectionUniform = GL20.glGetUniformLocation(program, "CloudsProjection");
            cloudsGeometryUniform = GL20.glGetUniformLocation(program, "CloudGeometry");
            hasCloudsUniform = GL20.glGetUniformLocation(program, "HasClouds");
        } finally {
            GL20.glUseProgram(0);
            if (vertex != 0) GL20.glDeleteShader(vertex);
            if (fragment != 0) GL20.glDeleteShader(fragment);
        }
    }

    private static final class EffectBatch {
        final BufferBuilder.State vertices;
        final int drawMode;
        final int texture;
        final boolean cull;

        EffectBatch(BufferBuilder.State vertices, int drawMode, int texture, boolean cull) {
            this.vertices = vertices;
            this.drawMode = drawMode;
            this.texture = texture;
            this.cull = cull;
        }
    }
}
