package xy177.farmersfuturedelight.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderGlobal;
import net.minecraft.client.renderer.chunk.RenderChunk;
import net.minecraft.entity.Entity;
import net.minecraft.util.BlockRenderLayer;
import org.lwjgl.opengl.GL20;

public final class ModernChunkFade {
    public interface UploadTime {
        long ffd$getUploadTime();
    }

    private static volatile long lastUpload;
    private static long frameTime;
    private static int duration;
    private static int activeUniform = -1;
    private static float visibility;

    private ModernChunkFade() {
    }

    public static long firstUpload(long uploaded) {
        if (uploaded != 0L) return uploaded;
        long now = Minecraft.getSystemTime();
        lastUpload = now;
        return now;
    }

    static void beginWorldPass() {
        duration = FFDClientOptions.chunkSectionFadeMillis();
        frameTime = Minecraft.getSystemTime();
    }

    static boolean isFading() {
        return duration > 0 && lastUpload != 0L && frameTime - lastUpload < duration;
    }

    static int renderLayer(RenderGlobal renderer, BlockRenderLayer layer, double partialTicks,
                           int pass, Entity view, int uniform) {
        GL20.glUniform1f(uniform, 1.0F);
        visibility = 1.0F;
        activeUniform = isFading() ? uniform : -1;
        try {
            return renderer.renderBlockLayer(layer, partialTicks, pass, view);
        } finally {
            activeUniform = -1;
            if (visibility != 1.0F) GL20.glUniform1f(uniform, 1.0F);
        }
    }

    public static void prepareSection(RenderChunk chunk) {
        if (activeUniform < 0) return;
        long uploaded = ((UploadTime) chunk).ffd$getUploadTime();
        long age = frameTime - uploaded;
        float value = uploaded == 0L || age >= duration ? 1.0F : Math.max(0L, age) / (float) duration;
        if (visibility != value) {
            GL20.glUniform1f(activeUniform, value);
            visibility = value;
        }
    }
}
