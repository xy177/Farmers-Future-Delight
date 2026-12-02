package xy177.farmersfuturedelight.client;

import java.io.IOException;

import net.minecraft.block.material.Material;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.shader.ShaderManager;
import net.minecraft.world.DimensionType;
import org.apache.logging.log4j.LogManager;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GLContext;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.FFDConfig;
import xy177.farmersfuturedelight.core.FFDHeightHooks;

public final class ModernSkyOcclusion {
    private static ShaderManager shader;
    private static boolean shaderUnavailable;

    private ModernSkyOcclusion() {
    }

    public static boolean render(float partialTicks) {
        if (!FFDConfig.modernSkyOcclusion || shaderUnavailable) {
            return false;
        }
        Minecraft minecraft = Minecraft.getMinecraft();
        if (minecraft.player == null || minecraft.world == null
                || minecraft.world.provider.getDimensionType() != DimensionType.OVERWORLD
                || !GLContext.getCapabilities().OpenGL21 || !OpenGlHelper.areShadersSupported()
                || GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM) != 0) {
            return false;
        }
        if (shader == null) {
            try {
                shader = new ShaderManager(minecraft.getResourceManager(),
                        FarmerFutureDelight.MODID + ":sky_occluder");
            } catch (IOException ex) {
                shaderUnavailable = true;
                LogManager.getLogger().warn("Unable to load Overworld sky occlusion shader", ex);
                return false;
            }
        }

        if (minecraft.player.getPositionEyes(partialTicks).y < FFDHeightHooks.minY(minecraft.world)) {
            shader.getShaderUniformOrDefault("OcclusionAngles").set(15.0F, 10.0F);
        } else if (ModernWaterRendering.isCameraInMaterial(minecraft.getRenderViewEntity(), Material.WATER)) {
            shader.getShaderUniformOrDefault("OcclusionAngles").set(40.0F, 20.0F);
        } else {
            shader.getShaderUniformOrDefault("OcclusionAngles").set(-1.0F, -8.0F);
        }

        boolean cull = GL11.glIsEnabled(GL11.GL_CULL_FACE);
        GlStateManager.disableAlpha();
        try {
            shader.useShader();
            GlStateManager.enableBlend();
            GlStateManager.tryBlendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA,
                    GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA, GlStateManager.SourceFactor.ONE,
                    GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
            Tessellator tessellator = Tessellator.getInstance();
            BufferBuilder buffer = tessellator.getBuffer();
            buffer.begin(GL11.GL_TRIANGLES, DefaultVertexFormats.POSITION);
            buffer.pos(-1.0, -1.0, 0.0).endVertex();
            buffer.pos(3.0, -1.0, 0.0).endVertex();
            buffer.pos(-1.0, 3.0, 0.0).endVertex();
            tessellator.draw();
        } finally {
            shader.endShader();
            if (!cull) {
                GlStateManager.disableCull();
            }
            GlStateManager.tryBlendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA,
                    GlStateManager.DestFactor.ONE, GlStateManager.SourceFactor.ONE,
                    GlStateManager.DestFactor.ZERO);
            GlStateManager.disableBlend();
            GlStateManager.enableAlpha();
        }
        return true;
    }
}
