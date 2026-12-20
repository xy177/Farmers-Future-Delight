package xy177.farmersfuturedelight.client.render;

import java.io.IOException;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.layers.LayerRenderer;
import net.minecraft.client.renderer.texture.SimpleTexture;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.client.renderer.texture.TextureUtil;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.entity.passive.EntityWolf;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.client.ArmorTrimTextures;
import xy177.farmersfuturedelight.client.model.ModelModernAdultWolf;
import xy177.farmersfuturedelight.common.entity.FFDWolfArmor;
import xy177.farmersfuturedelight.common.item.ItemLeatherHorseArmor;

public final class LayerWolfArmor implements LayerRenderer<EntityWolf> {
    private static final ResourceLocation BASE = texture("equipment/wolf_body/armadillo_scute");
    private static final ResourceLocation DYE = texture("equipment/wolf_body/armadillo_scute_overlay");
    private static final ResourceLocation[] CRACKS = {null, texture("wolf/wolf_armor_crackiness_low"),
            texture("wolf/wolf_armor_crackiness_medium"), texture("wolf/wolf_armor_crackiness_high")};
    private final ModelModernAdultWolf model = new ModelModernAdultWolf(true);

    @Override
    public void doRenderLayer(EntityWolf wolf, float swing, float amount, float partial, float tail,
                              float yaw, float pitch, float scale) {
        if (wolf.isChild()) return;
        ItemStack armor = FFDWolfArmor.get(wolf);
        if (armor.isEmpty()) return;
        bind(BASE);
        model.renderAdult(wolf, swing, amount, partial, tail, yaw, pitch, scale);
        if (ItemLeatherHorseArmor.hasColor(armor)) {
            int rgb = ItemLeatherHorseArmor.getColor(armor);
            GlStateManager.color((rgb >> 16 & 255) / 255.0F, (rgb >> 8 & 255) / 255.0F, (rgb & 255) / 255.0F);
            bind(DYE);
            model.renderAdult(wolf, swing, amount, partial, tail, yaw, pitch, scale);
            GlStateManager.color(1.0F, 1.0F, 1.0F);
        }
        ResourceLocation cracks = CRACKS[FFDWolfArmor.crackLevel(armor)];
        if (cracks != null) {
            bind(cracks);
            GlStateManager.enableBlend();
            GlStateManager.tryBlendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA,
                    GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA, GlStateManager.SourceFactor.ONE,
                    GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
            try {
                model.renderAdult(wolf, swing, amount, partial, tail, yaw, pitch, scale);
            } finally {
                GlStateManager.disableBlend();
            }
        }
    }

    public static void bind(ResourceLocation texture) {
        TextureManager textures = Minecraft.getMinecraft().getTextureManager();
        if (texture.equals(DYE) && textures.getTexture(texture) == null) {
            textures.loadTexture(texture, new SimpleTexture(texture) {
                @Override
                public void loadTexture(IResourceManager resources) throws IOException {
                    deleteGlTexture();
                    TextureUtil.uploadTextureImage(getGlTextureId(), ArmorTrimTextures.read(resources, textureLocation));
                }
            });
        }
        textures.bindTexture(texture);
    }

    public static ResourceLocation texture(String path) {
        return new ResourceLocation(FarmerFutureDelight.MODID, "textures/entity/" + path + ".png");
    }

    @Override
    public boolean shouldCombineTextures() {
        return false;
    }
}
