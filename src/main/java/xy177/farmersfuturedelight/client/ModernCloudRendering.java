package xy177.farmersfuturedelight.client;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.FloatBuffer;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.MemoryCacheImageInputStream;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GLAllocation;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.resources.IReloadableResourceManager;
import net.minecraft.client.resources.IResource;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.apache.logging.log4j.LogManager;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GLContext;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.FFDConfig;

final class ModernCloudRendering {
    private static final ResourceLocation CLOUDS = new ResourceLocation(FarmerFutureDelight.MODID,
            "textures/environment/clouds.png");
    private static final int CELL_SIZE = 12;
    private static final int CLOUD_THICKNESS = 4;
    private static final int X_VERTICES = 0xF03CC3;
    private static final int Y_VERTICES = 0x6666F0;
    private static final int Z_VERTICES = 0xC3F066;
    private static final FloatBuffer VIEW = GLAllocation.createDirectFloatBuffer(16);
    private static final FloatBuffer PROJECTION = GLAllocation.createDirectFloatBuffer(16);
    private static final BufferBuilder MESH = new BufferBuilder(16384);
    private static boolean initialized;
    private static boolean unavailable;
    private static boolean[] cells;
    private static int width;
    private static int height;
    private static int lastX;
    private static int lastZ;
    private static int lastRadius = -1;
    private static int lastLayer;
    private static boolean lastFancy;
    private static int mesh;
    private static int vertices;
    private static int program;
    private static int offsetUniform;
    private static int colorUniform;
    private static int endUniform;
    private static int captureUniform;

    private ModernCloudRendering() {
    }

    static boolean render(Minecraft minecraft, float partialTicks, int pass, double x, double y, double z,
                          FloatBuffer captureProjection) {
        if (!FFDConfig.modernClouds || unavailable || pass != 2 || !minecraft.world.provider.isSurfaceWorld()
                || minecraft.world.provider.getCloudRenderer() != null || !GLContext.getCapabilities().OpenGL20
                || GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM) != 0) return false;
        if (!initialized) {
            initialized = true;
            ((IReloadableResourceManager) minecraft.getResourceManager())
                    .registerReloadListener(ModernCloudRendering::loadTexture);
        }
        if (cells == null) return false;
        if (program == 0 && !loadProgram()) return false;

        Entity view = minecraft.getRenderViewEntity();
        if (view == null) return false;
        GL11.glGetFloat(GL11.GL_MODELVIEW_MATRIX, VIEW);
        float cameraX = cameraOffset(0);
        float cameraY = cameraOffset(4);
        float cameraZ = cameraOffset(8);
        float cloudY = (float) (minecraft.world.provider.getCloudHeight() + 0.33F - y);
        float relativeY = cloudY - cameraY;
        int layer = relativeY > 0.0F ? -1 : relativeY + CLOUD_THICKNESS < 0.0F ? 1 : 0;
        float time = (minecraft.world.getTotalWorldTime() % (width * 400L)) + partialTicks;
        double driftX = x + cameraX + (double) (time * 0.030000001F);
        double driftZ = z + cameraZ + 3.9600000381469727D;
        double wrappedX = wrap(driftX, width * CELL_SIZE);
        double wrappedZ = wrap(driftZ, height * CELL_SIZE);
        int cellX = MathHelper.floor(wrappedX / CELL_SIZE);
        int cellZ = MathHelper.floor(wrappedZ / CELL_SIZE);
        float offsetX = cameraX - (float) (wrappedX - cellX * CELL_SIZE);
        float offsetZ = cameraZ - (float) (wrappedZ - cellZ * CELL_SIZE);
        int distance = FFDConfig.cloudRenderDistance * 16;
        int radius = MathHelper.ceil(distance / (float) CELL_SIZE);
        boolean fancy = minecraft.gameSettings.shouldRenderClouds() == 2;
        if (lastX != cellX || lastZ != cellZ || lastRadius != radius || lastLayer != layer || lastFancy != fancy) {
            rebuild(cellX, cellZ, radius, layer, fancy);
        }
        if (vertices == 0) return true;

        float fadeEnd = distance;
        if (minecraft.ingameGUI.getBossOverlay().shouldCreateFog()) fadeEnd = Math.min(fadeEnd, 96.0F);
        Vec3d color = minecraft.world.getCloudColour(partialTicks);
        extendProjection(distance, captureProjection);
        try {
            draw(offsetX, cloudY, offsetZ, color, fadeEnd, fancy, captureProjection != null);
        } finally {
            GlStateManager.matrixMode(GL11.GL_PROJECTION);
            GlStateManager.popMatrix();
            GlStateManager.matrixMode(GL11.GL_MODELVIEW);
        }
        return true;
    }

    public static float cameraOffset(int axis) {
        return -(VIEW.get(axis) * VIEW.get(12) + VIEW.get(axis + 1) * VIEW.get(13)
                + VIEW.get(axis + 2) * VIEW.get(14));
    }

    public static double wrap(double value, int period) {
        return value - Math.floor(value / period) * period;
    }

    public static void loadTexture(IResourceManager resources) {
        lastRadius = -1;
        cells = null;
        try (IResource resource = resources.getResource(CLOUDS);
             MemoryCacheImageInputStream input = new MemoryCacheImageInputStream(resource.getInputStream())) {
            ImageReader reader = ImageIO.getImageReadersByFormatName("png").next();
            try {
                reader.setInput(input);
                loadCells(reader);
            } finally {
                reader.dispose();
            }
        } catch (IOException failure) {
            LogManager.getLogger("FFD Clouds").warn("Could not load the cloud texture", failure);
        }
    }

    public static void loadCells(ImageReader reader) throws IOException {
        BufferedImage image = reader.read(0);
        int gray = -1;
        if (!image.getColorModel().hasAlpha()) {
            Element metadata = (Element) reader.getImageMetadata(0).getAsTree("javax_imageio_png_1.0");
            NodeList keys = metadata.getElementsByTagName("tRNS_Grayscale");
            if (keys.getLength() != 0) gray = Integer.parseInt(((Element) keys.item(0)).getAttribute("gray"));
        }
        width = image.getWidth();
        height = image.getHeight();
        cells = new boolean[width * height];
        for (int z = 0; z < height; z++) {
            for (int x = 0; x < width; x++) {
                cells[x + z * width] = (image.getRGB(x, z) >>> 24) >= 10
                        && (gray < 0 || image.getRaster().getSample(x, z, 0) != gray);
            }
        }
    }

    public static boolean cell(int x, int z) {
        return cells[Math.floorMod(x, width) + Math.floorMod(z, height) * width];
    }

    public static void rebuild(int cellX, int cellZ, int radius, int layer, boolean fancy) {
        MESH.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);
        for (int ring = 0; ring <= radius * 2; ring++) {
            for (int x = -Math.min(ring, radius); x <= Math.min(ring, radius); x++) {
                int z = ring - Math.abs(x);
                if (x * x + z * z > radius * radius) continue;
                if (z != 0) appendCell(cellX, cellZ, x, -z, layer, fancy);
                appendCell(cellX, cellZ, x, z, layer, fancy);
            }
        }
        MESH.finishDrawing();
        vertices = MESH.getVertexCount();
        if (mesh == 0) mesh = GL15.glGenBuffers();
        int previous = GL11.glGetInteger(GL15.GL_ARRAY_BUFFER_BINDING);
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, mesh);
        GL15.glBufferData(GL15.GL_ARRAY_BUFFER, MESH.getByteBuffer(), GL15.GL_STATIC_DRAW);
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, previous);
        MESH.reset();
        lastX = cellX;
        lastZ = cellZ;
        lastRadius = radius;
        lastLayer = layer;
        lastFancy = fancy;
    }

    public static void appendCell(int centerX, int centerZ, int x, int z, int layer, boolean fancy) {
        int sx = centerX + x;
        int sz = centerZ + z;
        if (!cell(sx, sz)) return;
        if (!fancy) {
            face(x, z, 0, 1, false);
            return;
        }
        if (layer >= 0) face(x, z, 1, 1, false);
        if (layer <= 0) face(x, z, 0, 0, false);
        if (z > 0 && !cell(sx, sz - 1)) face(x, z, 2, 2, false);
        if (z < 0 && !cell(sx, sz + 1)) face(x, z, 3, 3, false);
        if (x > 0 && !cell(sx - 1, sz)) face(x, z, 4, 4, false);
        if (x < 0 && !cell(sx + 1, sz)) face(x, z, 5, 5, false);
        if (Math.abs(x) <= 1 && Math.abs(z) <= 1) {
            for (int direction = 0; direction < 6; direction++) {
                face(x, z, direction, direction, true);
            }
        }
    }

    public static void face(int x, int z, int direction, int shade, boolean inside) {
        for (int vertex = 0; vertex < 4; vertex++) {
            int bit = direction * 4 + (inside ? 3 - vertex : vertex);
            MESH.pos((x + (X_VERTICES >> bit & 1)) * CELL_SIZE,
                    (Y_VERTICES >> bit & 1) * CLOUD_THICKNESS,
                    (z + (Z_VERTICES >> bit & 1)) * CELL_SIZE).color(shade, 0, 0, 255).endVertex();
        }
    }

    public static void extendProjection(int distance, FloatBuffer captureProjection) {
        GL11.glGetFloat(GL11.GL_PROJECTION_MATRIX, PROJECTION);
        double near = PROJECTION.get(14) / (PROJECTION.get(10) - 1.0F);
        double far = Math.max(distance + CELL_SIZE, PROJECTION.get(14) / (PROJECTION.get(10) + 1.0F));
        PROJECTION.put(10, (float) (-(far + near) / (far - near)));
        PROJECTION.put(14, (float) (-2.0D * near * far / (far - near)));
        if (captureProjection != null) {
            captureProjection.put(10, PROJECTION.get(10));
            captureProjection.put(14, PROJECTION.get(14));
        }
        GlStateManager.matrixMode(GL11.GL_PROJECTION);
        GlStateManager.pushMatrix();
        GL11.glLoadMatrix(PROJECTION);
        GlStateManager.matrixMode(GL11.GL_MODELVIEW);
    }

    public static void draw(float x, float y, float z, Vec3d color, float fadeEnd, boolean fancy, boolean capture) {
        boolean blend = GL11.glIsEnabled(GL11.GL_BLEND);
        boolean cull = GL11.glIsEnabled(GL11.GL_CULL_FACE);
        boolean depthWrite = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
        int blendSrc = GL11.glGetInteger(GL14.GL_BLEND_SRC_RGB);
        int blendDst = GL11.glGetInteger(GL14.GL_BLEND_DST_RGB);
        int blendSrcAlpha = GL11.glGetInteger(GL14.GL_BLEND_SRC_ALPHA);
        int blendDstAlpha = GL11.glGetInteger(GL14.GL_BLEND_DST_ALPHA);
        int previous = GL11.glGetInteger(GL15.GL_ARRAY_BUFFER_BINDING);
        GL20.glUseProgram(program);
        GL20.glUniform3f(offsetUniform, x, y, z);
        GL20.glUniform4f(colorUniform, (float) color.x, (float) color.y, (float) color.z, 0.8F);
        GL20.glUniform1f(endUniform, fadeEnd);
        GL20.glUniform1i(captureUniform, capture ? 1 : 0);
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, mesh);
        GL11.glVertexPointer(3, GL11.GL_FLOAT, 16, 0L);
        GL11.glColorPointer(4, GL11.GL_UNSIGNED_BYTE, 16, 12L);
        GL11.glEnableClientState(GL11.GL_VERTEX_ARRAY);
        GL11.glEnableClientState(GL11.GL_COLOR_ARRAY);
        try {
            if (fancy) GlStateManager.enableCull();
            else GlStateManager.disableCull();
            GlStateManager.depthMask(true);
            if (capture) GlStateManager.disableBlend();
            else {
                GlStateManager.enableBlend();
                GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA,
                        GL11.GL_ONE, GL11.GL_ZERO);
            }
            if (fancy && !capture) {
                GlStateManager.colorMask(false, false, false, false);
                GL11.glDrawArrays(GL11.GL_QUADS, 0, vertices);
                GlStateManager.colorMask(true, true, true, true);
                GlStateManager.depthMask(false);
            }
            GL11.glDrawArrays(GL11.GL_QUADS, 0, vertices);
        } finally {
            GL11.glDisableClientState(GL11.GL_COLOR_ARRAY);
            GL11.glDisableClientState(GL11.GL_VERTEX_ARRAY);
            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, previous);
            GL20.glUseProgram(0);
            GlStateManager.resetColor();
            GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
            GlStateManager.depthMask(depthWrite);
            GlStateManager.tryBlendFuncSeparate(blendSrc, blendDst, blendSrcAlpha, blendDstAlpha);
            if (blend) GlStateManager.enableBlend();
            else GlStateManager.disableBlend();
            if (cull) GlStateManager.enableCull();
            else GlStateManager.disableCull();
        }
    }

    public static boolean loadProgram() {
        int vertex = 0;
        int fragment = 0;
        try {
            vertex = ModernFogRendering.compile(GL20.GL_VERTEX_SHADER, "modern_clouds.vsh");
            fragment = ModernFogRendering.compile(GL20.GL_FRAGMENT_SHADER, "modern_clouds.fsh");
            program = GL20.glCreateProgram();
            GL20.glAttachShader(program, vertex);
            GL20.glAttachShader(program, fragment);
            GL20.glLinkProgram(program);
            if (GL20.glGetProgrami(program, GL20.GL_LINK_STATUS) == GL11.GL_FALSE) {
                throw new IOException(GL20.glGetProgramInfoLog(program, 4096));
            }
            offsetUniform = GL20.glGetUniformLocation(program, "CloudOffset");
            colorUniform = GL20.glGetUniformLocation(program, "CloudColor");
            endUniform = GL20.glGetUniformLocation(program, "CloudEnd");
            captureUniform = GL20.glGetUniformLocation(program, "CaptureClouds");
            return true;
        } catch (IOException failure) {
            unavailable = true;
            if (program != 0) GL20.glDeleteProgram(program);
            program = 0;
            LogManager.getLogger("FFD Clouds").warn("Could not initialize modern cloud rendering", failure);
            return false;
        } finally {
            if (vertex != 0) GL20.glDeleteShader(vertex);
            if (fragment != 0) GL20.glDeleteShader(fragment);
        }
    }
}
