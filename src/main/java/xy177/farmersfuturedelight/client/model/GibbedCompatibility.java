package xy177.farmersfuturedelight.client.model;

import java.util.AbstractMap;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelBox;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderLivingBase;
import net.minecraft.entity.EntityLivingBase;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import xy177.farmersfuturedelight.client.render.RenderAgeableSquid;
import xy177.farmersfuturedelight.client.render.RenderPiglin;
import xy177.farmersfuturedelight.client.render.RenderPufferfish;
import xy177.farmersfuturedelight.client.render.RenderTropicalFish;
import xy177.farmersfuturedelight.common.entity.EntityCreaking;
import xy177.farmersfuturedelight.common.entity.EntitySulfurCube;

public final class GibbedCompatibility {
    private static final Map<EntityLivingBase, ModelBase> RENDERED_MODELS = new WeakHashMap<>();

    private GibbedCompatibility() {
    }

    @SubscribeEvent
    public static void rememberRenderedModel(RenderLivingEvent.Post<?> event) {
        RenderLivingBase<?> renderer = event.getRenderer();
        EntityLivingBase entity = event.getEntity();
        if (renderer.getClass().getName().startsWith("xy177.farmersfuturedelight.client.render.")) {
            RENDERED_MODELS.put(entity, renderer.getMainModel());
        } else {
            RENDERED_MODELS.remove(entity);
        }
    }

    public static boolean keepsOriginalDeathRender(EntityLivingBase entity) {
        if (!entity.world.isRemote) return false;
        if (entity instanceof EntityCreaking || entity instanceof EntitySulfurCube) return true;
        Render<?> renderer = Minecraft.getMinecraft().getRenderManager().getEntityRenderObject(entity);
        return renderer instanceof RenderLivingBase
                && hasExternalGeometry(modelForFragments((RenderLivingBase<?>) renderer, entity), entity);
    }

    public static ModelBase modelForFragments(RenderLivingBase<?> renderer, EntityLivingBase entity) {
        ModelBase rendered = RENDERED_MODELS.get(entity);
        if (rendered != null) return rendered;
        if (renderer instanceof RenderAgeableSquid) {
            return ((RenderAgeableSquid) renderer).modelFor(entity);
        }
        if (renderer instanceof RenderPiglin) {
            return ((RenderPiglin<?>) renderer).modelFor(entity);
        }
        return renderer.getMainModel();
    }

    public static Object fragmentCacheKey(RenderLivingBase<?> renderer, EntityLivingBase entity) {
        if (RENDERED_MODELS.containsKey(entity) || renderer instanceof RenderAgeableSquid
                || renderer instanceof RenderPiglin || renderer instanceof RenderPufferfish
                || renderer instanceof RenderTropicalFish) {
            return new AbstractMap.SimpleImmutableEntry<>(renderer, modelForFragments(renderer, entity));
        }
        return renderer;
    }

    static boolean hasExternalGeometry(ModelBase model, EntityLivingBase entity) {
        if (model instanceof ModelModernAdultWolf && !ModelModernAdultWolf.usesAdultModel(entity)) return false;
        if (model.boxList == null) return false;
        for (ModelRenderer mesh : model.boxList) {
            if (mesh instanceof AnimatedEntityModelParts.PartMesh) return true;
            for (ModelBox box : mesh.cubeList) {
                if (box instanceof ModelModernBaby.BakedBox) return true;
            }
        }
        return false;
    }
}
