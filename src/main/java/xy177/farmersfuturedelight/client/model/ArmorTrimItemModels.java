package xy177.farmersfuturedelight.client.model;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import javax.vecmath.Matrix4f;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.IBakedModel;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms;
import net.minecraft.client.renderer.block.model.ItemOverrideList;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;
import net.minecraftforge.client.event.ModelBakeEvent;
import net.minecraftforge.client.event.TextureStitchEvent;
import net.minecraftforge.client.model.BakedModelWrapper;
import net.minecraftforge.client.model.ItemLayerModel;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import org.apache.commons.lang3.tuple.Pair;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.api.ArmorTrims;
import xy177.farmersfuturedelight.client.ArmorTrimTextures;
import xy177.farmersfuturedelight.common.registry.FFDArmorTrims;

@Mod.EventBusSubscriber(modid = FarmerFutureDelight.MODID, value = Side.CLIENT)
public final class ArmorTrimItemModels {
    private static final Logger LOGGER = LogManager.getLogger("FFD Armor Trims");
    private static final EntityEquipmentSlot[] SLOTS = {EntityEquipmentSlot.HEAD, EntityEquipmentSlot.CHEST,
            EntityEquipmentSlot.LEGS, EntityEquipmentSlot.FEET};
    private static final String[] MASKS = {"helmet", "chestplate", "leggings", "boots"};
    private static final Map<Item, ModelResourceLocation> CUSTOM = new LinkedHashMap<>();
    private static final Map<ResourceLocation, List<BakedQuad>> OVERLAYS = new HashMap<>();

    private ArmorTrimItemModels() {
    }

    public static void registerModel(Item item, ModelResourceLocation model) {
        CUSTOM.put(item, model);
    }

    @SubscribeEvent
    public static void stitch(TextureStitchEvent.Pre event) {
        TextureMap map = event.getMap();
        if (map != Minecraft.getMinecraft().getTextureMapBlocks()) return;
        FFDArmorTrims.registerInputs();
        OVERLAYS.clear();
        for (int i = 0; i < SLOTS.length; i++) {
            ResourceLocation mask = ArmorTrimTextures.texture("trims/items/" + MASKS[i] + "_trim");
            for (ArmorTrims.Material material : ArmorTrims.getMaterials()) {
                map.setTextureEntry(new TrimSprite(sprite(SLOTS[i], material.palette), mask, material.palette, map));
                if (material.matchingArmorPalette != null) {
                    map.setTextureEntry(new TrimSprite(sprite(SLOTS[i], material.matchingArmorPalette), mask,
                            material.matchingArmorPalette, map));
                }
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void bake(ModelBakeEvent event) {
        for (Item item : ArmorTrims.getArmorItems()) {
            ModelResourceLocation location = CUSTOM.getOrDefault(item,
                    new ModelResourceLocation(item.getRegistryName(), "inventory"));
            IBakedModel model = event.getModelRegistry().getObject(location);
            if (model != null && model != event.getModelManager().getMissingModel() && !(model instanceof Selector)) {
                event.getModelRegistry().putObject(location, new Selector(model));
            }
        }
    }

    private static ResourceLocation sprite(EntityEquipmentSlot slot, ResourceLocation palette) {
        return new ResourceLocation(FarmerFutureDelight.MODID, "armor_trim_items/" + slot.getName()
                + "/" + palette.getResourceDomain() + "/" + palette.getResourcePath());
    }

    private static List<BakedQuad> overlay(ArmorTrims.Armor armor, ArmorTrims.Material material) {
        ResourceLocation key = sprite(armor.slot, material.paletteFor(armor));
        return OVERLAYS.computeIfAbsent(key, id -> {
            TextureMap map = Minecraft.getMinecraft().getTextureMapBlocks();
            TextureAtlasSprite texture = map.getAtlasSprite(id.toString());
            if (texture == map.getMissingSprite()) return Collections.emptyList();
            List<BakedQuad> quads = new ArrayList<>();
            for (BakedQuad quad : ItemLayerModel.getQuadsForSprite(0, texture, DefaultVertexFormats.ITEM,
                    java.util.Optional.empty())) {
                quads.add(new BakedQuad(quad.getVertexData(), -1, quad.getFace(), quad.getSprite(),
                        quad.shouldApplyDiffuseLighting(), quad.getFormat()));
            }
            return quads;
        });
    }

    private static final class Selector extends BakedModelWrapper<IBakedModel> {
        private final ItemOverrideList overrides;

        Selector(IBakedModel original) {
            super(original);
            overrides = new ItemOverrideList(Collections.emptyList()) {
                @Override
                public IBakedModel handleItemState(IBakedModel model, ItemStack stack,
                                                   World world, EntityLivingBase entity) {
                    IBakedModel base = original.getOverrides().handleItemState(original, stack, world, entity);
                    ArmorTrims.Armor armor = ArmorTrims.getArmor(stack);
                    if (armor == null || base.isBuiltInRenderer()) return base;
                    ArmorTrims.Trim trim = ArmorTrims.getTrim(stack);
                    if (trim == null || FFDArmorTrims.getTemplate(trim.pattern) == null) return base;
                    ArmorTrims.Material material = ArmorTrims.getMaterial(trim.material);
                    if (material == null) return base;
                    List<BakedQuad> quads = overlay(armor, material);
                    return quads.isEmpty() ? base : new TrimmedModel(base, quads);
                }
            };
        }

        @Override
        public ItemOverrideList getOverrides() {
            return overrides;
        }
    }

    private static final class TrimmedModel extends BakedModelWrapper<IBakedModel> {
        private final List<BakedQuad> trim;

        TrimmedModel(IBakedModel original, List<BakedQuad> trim) {
            super(original);
            this.trim = trim;
        }

        @Override
        public List<BakedQuad> getQuads(IBlockState state, EnumFacing side, long seed) {
            List<BakedQuad> base = super.getQuads(state, side, seed);
            if (side != null) return base;
            List<BakedQuad> quads = new ArrayList<>(base.size() + trim.size());
            quads.addAll(base);
            quads.addAll(trim);
            return quads;
        }

        @Override
        public Pair<? extends IBakedModel, Matrix4f> handlePerspective(ItemCameraTransforms.TransformType type) {
            Pair<? extends IBakedModel, Matrix4f> pose = originalModel.handlePerspective(type);
            return Pair.of(pose.getLeft() == originalModel ? this : new TrimmedModel(pose.getLeft(), trim),
                    pose.getRight());
        }
    }

    private static final class TrimSprite extends TextureAtlasSprite {
        private final ResourceLocation mask;
        private final ResourceLocation palette;
        private final TextureMap atlas;

        TrimSprite(ResourceLocation name, ResourceLocation mask, ResourceLocation palette, TextureMap atlas) {
            super(name.toString());
            this.mask = mask;
            this.palette = palette;
            this.atlas = atlas;
        }

        @Override
        public boolean hasCustomLoader(IResourceManager resources, ResourceLocation location) {
            return true;
        }

        @Override
        public boolean load(IResourceManager resources, ResourceLocation location,
                            Function<ResourceLocation, TextureAtlasSprite> getter) {
            try {
                BufferedImage image = ArmorTrimTextures.colorize(resources, mask, palette);
                int width = image.getWidth();
                int height = image.getHeight();
                int[][] levels = new int[atlas.getMipmapLevels() + 1][];
                levels[0] = image.getRGB(0, 0, width, height, null, 0, width);
                setIconWidth(width);
                setIconHeight(height);
                setFramesTextureData(new ArrayList<>(Collections.singletonList(levels)));
                return false;
            } catch (IOException error) {
                LOGGER.warn("Cannot stitch armor trim item mask {} with palette {}", mask, palette, error);
                return true;
            }
        }
    }
}
