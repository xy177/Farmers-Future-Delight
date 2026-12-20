package xy177.farmersfuturedelight.client.model;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.renderer.block.model.IBakedModel;
import net.minecraft.client.renderer.block.model.ItemOverrideList;
import net.minecraft.client.renderer.block.model.ModelBakery;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;
import net.minecraft.world.storage.MapDecoration;
import net.minecraftforge.client.event.ModelBakeEvent;
import net.minecraftforge.client.event.ModelRegistryEvent;
import net.minecraftforge.client.model.BakedModelWrapper;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import xy177.farmersfuturedelight.FarmerFutureDelight;

@Mod.EventBusSubscriber(modid = FarmerFutureDelight.MODID, value = Side.CLIENT)
public final class ExplorationMapModels extends BakedModelWrapper<IBakedModel> {
    private static final String[] ICONS = {"abandoned_camp_map", "buried_ancient_city_map", "buried_mineshaft_map", "buried_trial_chambers_map",
            "buried_treasure_map", "desert_pyramid_map", "desert_village_map", "jungle_pyramid_map",
            "ocean_monument_map", "plains_village_map", "savanna_village_map", "snowy_village_map", "swamp_hut_map",
            "taiga_village_map", "warm_ocean_ruins_map", "woodland_mansion_map"};
    private static final ModelResourceLocation FILLED_MAP = new ModelResourceLocation("minecraft:filled_map", "inventory");
    private final ItemOverrideList overrides;

    private ExplorationMapModels(IBakedModel base, Map<String, IBakedModel> maps) {
        super(base);
        overrides = new ItemOverrideList(Collections.emptyList()) {
            @Override
            public IBakedModel handleItemState(IBakedModel model, ItemStack stack, World world, EntityLivingBase entity) {
                IBakedModel selected = maps.get(icon(stack));
                return selected == null ? base.getOverrides().handleItemState(base, stack, world, entity) : selected;
            }
        };
    }

    @SubscribeEvent
    public static void register(ModelRegistryEvent event) {
        ModelBakery.registerItemVariants(Items.FILLED_MAP, Items.FILLED_MAP.getRegistryName());
        for (String icon : ICONS) {
            ModelBakery.registerItemVariants(Items.FILLED_MAP, new ResourceLocation(FarmerFutureDelight.MODID, icon));
        }
    }

    @SubscribeEvent
    public static void bake(ModelBakeEvent event) {
        IBakedModel base = event.getModelRegistry().getObject(FILLED_MAP);
        if (base == null) return;
        Map<String, IBakedModel> maps = new HashMap<>();
        for (String icon : ICONS) {
            IBakedModel model = event.getModelRegistry().getObject(
                    new ModelResourceLocation(FarmerFutureDelight.MODID + ":" + icon, "inventory"));
            if (model != null && model != event.getModelManager().getMissingModel()) maps.put(icon, model);
        }
        event.getModelRegistry().putObject(FILLED_MAP, new ExplorationMapModels(base, maps));
    }

    @Override
    public ItemOverrideList getOverrides() {
        return overrides;
    }

    public static String icon(ItemStack stack) {
        NBTTagCompound display = stack.getSubCompound("display");
        if (display != null) {
            String title = display.getString("LocName");
            if (title.startsWith("ffd.map.")) return title.substring("ffd.map.".length());
            if (title.startsWith("item.minecraft.")) return title.substring("item.minecraft.".length());
            if (title.endsWith("_camp_map") && title.startsWith("filled_map.")) return "abandoned_camp_map";
            if ("filled_map.explorer_jungle".equals(title)) return "jungle_pyramid_map";
            if ("filled_map.explorer_swamp".equals(title)) return "swamp_hut_map";
            if ("filled_map.buried_treasure".equals(title)) return "buried_treasure_map";
        }
        NBTTagList markers = stack.getTagCompound() == null ? new NBTTagList()
                : stack.getTagCompound().getTagList("Decorations", 10);
        for (int i = 0; i < markers.tagCount(); i++) {
            MapDecoration.Type type = MapDecoration.Type.byIcon(markers.getCompoundTagAt(i).getByte("type"));
            if (type == MapDecoration.Type.MANSION) return "woodland_mansion_map";
            if (type == MapDecoration.Type.MONUMENT) return "ocean_monument_map";
        }
        return "";
    }
}
