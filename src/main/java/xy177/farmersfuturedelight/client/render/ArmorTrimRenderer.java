package xy177.farmersfuturedelight.client.render;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.WeakHashMap;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.renderer.entity.layers.LayerArmorBase;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.client.renderer.texture.TextureUtil;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import org.apache.commons.lang3.tuple.Pair;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.api.ArmorTrims;
import xy177.farmersfuturedelight.client.ArmorTrimTextures;

public final class ArmorTrimRenderer {
    private static final Logger LOGGER = LogManager.getLogger("FFD Armor Trims");
    private static final Map<Item, EquipmentMask> MASKS = new HashMap<>();
    private static final Map<Pair<ResourceLocation, ResourceLocation>, ResourceLocation> TEXTURES = new HashMap<>();
    private static final Map<ModelBiped, Map<EntityEquipmentSlot, ArmorTrimUv>> LAYOUTS = new WeakHashMap<>();
    private static int textureCount;

    private ArmorTrimRenderer() {
    }

    public interface EquipmentMask {
        @Nullable
        ResourceLocation getMask(ItemStack stack, ResourceLocation pattern, EntityEquipmentSlot slot, ModelBase model);
    }

    public static void registerEquipmentMask(Item item, EquipmentMask mask) {
        MASKS.put(Objects.requireNonNull(item, "item"), Objects.requireNonNull(mask, "mask"));
    }

    public static void render(LayerArmorBase<?> layer, EntityEquipmentSlot slot, ModelBase model, Entity entity,
                              float limbSwing, float limbSwingAmount, float age, float yaw, float pitch, float scale) {
        if (!(entity instanceof EntityLivingBase)) return;
        ItemStack stack = ((EntityLivingBase) entity).getItemStackFromSlot(slot);
        ArmorTrims.Armor armor = ArmorTrims.getArmor(stack);
        if (armor == null || armor.slot != slot || !stack.hasTagCompound()) return;
        ArmorTrims.Trim trim = ArmorTrims.getTrim(stack);
        if (trim == null) return;
        ArmorTrims.Material material = ArmorTrims.getMaterial(trim.material);
        if (material == null) return;

        ResourceLocation mask;
        ArmorTrimUv layout = null;
        EquipmentMask registered = MASKS.get(stack.getItem());
        if (registered != null) {
            mask = registered.getMask(stack, trim.pattern, slot, model);
        } else {
            ArmorTrims.Pattern pattern = ArmorTrims.getPattern(trim.pattern);
            if (!(model instanceof ModelBiped) || pattern == null) return;
            mask = slot == EntityEquipmentSlot.LEGS ? pattern.leggings : pattern.humanoid;
            ModelBiped biped = (ModelBiped) model;
            layout = LAYOUTS.computeIfAbsent(biped, key -> new EnumMap<>(EntityEquipmentSlot.class))
                    .computeIfAbsent(slot, key -> new ArmorTrimUv(biped, key));
            if (layout.isEmpty()) return;
        }
        if (mask == null) return;
        ResourceLocation palette = material.paletteFor(armor);
        TextureManager textures = Minecraft.getMinecraft().getTextureManager();
        ResourceLocation id;
        if (layout == null || layout.isStandard() || !(stack.getItem() instanceof ItemArmor)) {
            id = TEXTURES.computeIfAbsent(Pair.of(mask, palette), key ->
                    load(textures, key.getLeft(), key.getRight(), null, null, null));
        } else {
            ResourceLocation base = layer.getArmorResource(entity, stack, slot, null);
            ResourceLocation overlay = ((ItemArmor) stack.getItem()).hasOverlay(stack)
                    ? layer.getArmorResource(entity, stack, slot, "overlay") : null;
            ArmorTrimUv projection = layout;
            id = layout.textures.computeIfAbsent(Arrays.asList(mask, palette, base, overlay), key ->
                    load(textures, mask, palette, projection, base, overlay));
        }
        if (!(textures.getTexture(id) instanceof TrimTexture)) return;
        textures.bindTexture(id);
        model.render(entity, limbSwing, limbSwingAmount, age, yaw, pitch, scale);
    }

    public static ResourceLocation load(TextureManager textures, ResourceLocation mask, ResourceLocation palette,
                                         ArmorTrimUv layout, ResourceLocation base, ResourceLocation overlay) {
        ResourceLocation id = new ResourceLocation(FarmerFutureDelight.MODID, "dynamic/armor_trims/" + textureCount++);
        textures.loadTexture(id, new TrimTexture(mask, palette, layout, base, overlay));
        return id;
    }

    private static final class TrimTexture extends AbstractTexture {
        private final ResourceLocation mask;
        private final ResourceLocation palette;
        private final ArmorTrimUv layout;
        private final ResourceLocation base;
        private final ResourceLocation overlay;

        private TrimTexture(ResourceLocation mask, ResourceLocation palette, ArmorTrimUv layout,
                            ResourceLocation base, ResourceLocation overlay) {
            this.mask = mask;
            this.palette = palette;
            this.layout = layout;
            this.base = base;
            this.overlay = overlay;
        }

        @Override
        public void loadTexture(IResourceManager resources) {
            deleteGlTexture();
            try {
                BufferedImage image = ArmorTrimTextures.colorize(resources, mask, palette);
                if (layout != null) {
                    image = layout.project(image, ArmorTrimTextures.read(resources, base),
                            overlay == null ? null : ArmorTrimTextures.read(resources, overlay));
                }
                TextureUtil.uploadTextureImageAllocate(getGlTextureId(), image, false, false);
            } catch (IOException error) {
                LOGGER.warn("Cannot load armor trim mask {} with palette {}", mask, palette, error);
                TextureUtil.uploadTextureImageAllocate(getGlTextureId(),
                        new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB), false, false);
            }
        }
    }
}
