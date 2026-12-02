package xy177.farmersfuturedelight.client.render;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.client.renderer.texture.TextureUtil;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import org.apache.commons.lang3.tuple.Pair;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.api.ArmorTrims;
import xy177.farmersfuturedelight.client.ArmorTrimTextures;
import xy177.farmersfuturedelight.common.registry.FFDArmorTrims;

public final class ArmorTrimRenderer {
    private static final Logger LOGGER = LogManager.getLogger("FFD Armor Trims");
    private static final Map<Item, EquipmentMask> MASKS = new HashMap<>();
    private static final Map<Pair<ResourceLocation, ResourceLocation>, ResourceLocation> TEXTURES = new HashMap<>();

    private ArmorTrimRenderer() {
    }

    public interface EquipmentMask {
        @Nullable
        ResourceLocation getMask(ItemStack stack, ResourceLocation pattern, EntityEquipmentSlot slot, ModelBase model);
    }

    public static void registerEquipmentMask(Item item, EquipmentMask mask) {
        MASKS.put(Objects.requireNonNull(item, "item"), Objects.requireNonNull(mask, "mask"));
    }

    public static void render(EntityEquipmentSlot slot, ModelBase model, Entity entity, float limbSwing,
                              float limbSwingAmount, float age, float yaw, float pitch, float scale) {
        if (!(entity instanceof EntityLivingBase)) return;
        ItemStack stack = ((EntityLivingBase) entity).getItemStackFromSlot(slot);
        ArmorTrims.Armor armor = ArmorTrims.getArmor(stack);
        if (armor == null || armor.slot != slot || !stack.hasTagCompound()) return;
        ArmorTrims.Trim trim = ArmorTrims.getTrim(stack);
        if (trim == null) return;
        ArmorTrims.Material material = ArmorTrims.getMaterial(trim.material);
        if (material == null) return;

        ResourceLocation mask;
        EquipmentMask registered = MASKS.get(stack.getItem());
        if (registered != null) {
            mask = registered.getMask(stack, trim.pattern, slot, model);
        } else if (model instanceof ModelBiped && FFDArmorTrims.getTemplate(trim.pattern) != null) {
            String layer = slot == EntityEquipmentSlot.LEGS ? "humanoid_leggings" : "humanoid";
            mask = ArmorTrimTextures.texture("trims/entity/" + layer + "/" + trim.pattern.getResourcePath());
        } else {
            mask = null;
        }
        if (mask == null) return;
        ResourceLocation palette = material.paletteFor(armor);
        TextureManager textures = Minecraft.getMinecraft().getTextureManager();
        Pair<ResourceLocation, ResourceLocation> key = Pair.of(mask, palette);
        ResourceLocation id = TEXTURES.computeIfAbsent(key, pair -> {
            ResourceLocation location = new ResourceLocation(FarmerFutureDelight.MODID,
                    "dynamic/armor_trims/" + TEXTURES.size());
            textures.loadTexture(location, new TrimTexture(pair.getLeft(), pair.getRight()));
            return location;
        });
        if (!(textures.getTexture(id) instanceof TrimTexture)) return;
        textures.bindTexture(id);
        model.render(entity, limbSwing, limbSwingAmount, age, yaw, pitch, scale);
    }

    private static final class TrimTexture extends AbstractTexture {
        private final ResourceLocation mask;
        private final ResourceLocation palette;

        private TrimTexture(ResourceLocation mask, ResourceLocation palette) {
            this.mask = mask;
            this.palette = palette;
        }

        @Override
        public void loadTexture(IResourceManager resources) {
            deleteGlTexture();
            try {
                BufferedImage image = ArmorTrimTextures.colorize(resources, mask, palette);
                TextureUtil.uploadTextureImageAllocate(getGlTextureId(), image, false, false);
            } catch (IOException error) {
                LOGGER.warn("Cannot load armor trim mask {} with palette {}", mask, palette, error);
                TextureUtil.uploadTextureImageAllocate(getGlTextureId(),
                        new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB), false, false);
            }
        }
    }
}
