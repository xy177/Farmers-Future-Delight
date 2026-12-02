package xy177.farmersfuturedelight.client;

import net.minecraft.client.LoadingScreenRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.shader.Framebuffer;
import net.minecraft.server.integrated.IntegratedServer;
import net.minecraftforge.fml.common.ObfuscationReflectionHelper;

public final class FFDLoadingScreenRenderer extends LoadingScreenRenderer {
    private final Minecraft minecraft;
    private final Framebuffer framebuffer;
    private final FFDLoadingPanoramaRenderer panoramaRenderer =
            new FFDLoadingPanoramaRenderer();
    private final FFDLoadingProgress progress;
    private long lastDrawTime;
    private boolean terrainScreenCreated;

    public FFDLoadingScreenRenderer(Minecraft minecraft, boolean creatingWorld) {
        super(minecraft);
        this.minecraft = minecraft;
        this.framebuffer = ObfuscationReflectionHelper.getPrivateValue(
                LoadingScreenRenderer.class, this, "field_146588_g");
        this.framebuffer.setFramebufferFilter(9728);
        this.progress = FFDLoadingProgress.begin(creatingWorld);
    }

    public void close() {
        if (!terrainScreenCreated) FFDLoadingProgress.end(progress);
        panoramaRenderer.close();
        framebuffer.deleteFramebuffer();
    }

    public void finish() {
        lastDrawTime = 0L;
        setLoadingProgress(-1);
    }

    public void renderWhileWaiting(long millis) throws InterruptedException {
        long until = Minecraft.getSystemTime() + millis;
        while (Minecraft.getSystemTime() < until) {
            setLoadingProgress(-1);
            Thread.sleep(Math.min(16L, Math.max(1L, until - Minecraft.getSystemTime())));
        }
    }

    @Override
    public void resetProgressAndMessage(String message) {
        setLoadingProgress(-1);
    }

    @Override
    public void displaySavingString(String message) {
        setLoadingProgress(-1);
    }

    @Override
    public void displayLoadingString(String message) {
        lastDrawTime = 0L;
        setLoadingProgress(-1);
    }

    @Override
    public void setLoadingProgress(int suppliedProgress) {
        long now = Minecraft.getSystemTime();
        if (now - lastDrawTime < 16L) {
            return;
        }
        lastDrawTime = now;

        IntegratedServer server = minecraft.getIntegratedServer();
        if (server != null && server.serverIsInRunLoop()) {
            progress.serverReady(server);
        }
        progress.tickWhileWaiting(now);
        render();
    }

    FFDDownloadTerrainScreen createTerrainScreen() {
        terrainScreenCreated = true;
        return new FFDDownloadTerrainScreen(progress);
    }

    private void render() {
        ScaledResolution resolution = new ScaledResolution(minecraft);
        int scale = resolution.getScaleFactor();
        int width = resolution.getScaledWidth();
        int height = resolution.getScaledHeight();

        if (framebuffer.framebufferWidth != minecraft.displayWidth
                || framebuffer.framebufferHeight != minecraft.displayHeight) {
            framebuffer.createBindFramebuffer(minecraft.displayWidth, minecraft.displayHeight);
        }
        if (OpenGlHelper.isFramebufferEnabled()) {
            framebuffer.framebufferClear();
        } else {
            GlStateManager.clear(256);
        }
        framebuffer.bindFramebuffer(false);
        GlStateManager.matrixMode(5889);
        GlStateManager.loadIdentity();
        GlStateManager.ortho(0.0D, resolution.getScaledWidth_double(),
                resolution.getScaledHeight_double(), 0.0D, 100.0D, 300.0D);
        GlStateManager.matrixMode(5888);
        GlStateManager.loadIdentity();
        GlStateManager.translate(0.0F, 0.0F, -200.0F);
        if (!OpenGlHelper.isFramebufferEnabled()) {
            GlStateManager.clear(16640);
        }

        boolean forgeHandled;
        try {
            forgeHandled = net.minecraftforge.fml.client.FMLClientHandler.instance()
                    .handleLoadingScreen(resolution);
        } catch (java.io.IOException failure) {
            throw new RuntimeException(failure);
        }
        if (!forgeHandled) {
            panoramaRenderer.renderLoadingBackground(minecraft, width, height, framebuffer);
            FFDLoadingProgress.draw(progress, minecraft.fontRenderer, width / 2, height / 2);
        }

        framebuffer.unbindFramebuffer();
        if (OpenGlHelper.isFramebufferEnabled()) {
            framebuffer.framebufferRender(width * scale, height * scale);
        }
        minecraft.updateDisplay();
        Thread.yield();
    }

    @Override
    public void setDoneWorking() {
    }
}
