package xy177.farmersfuturedelight.client.render;

import java.util.ArrayList;
import java.util.List;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ReferenceOpenHashSet;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderLivingBase;
import net.minecraft.client.renderer.entity.layers.LayerArmorBase;
import net.minecraft.client.renderer.entity.layers.LayerRenderer;
import net.minecraft.entity.EntityLivingBase;
import net.minecraftforge.client.event.RenderLivingEvent;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import xy177.farmersfuturedelight.client.FFDMoBendsCompat;

final class FFDRenderLayerBridge<T extends EntityLivingBase> {
    private static final Logger LOGGER = LogManager.getLogger("FFD Render Layer Bridge");
    private enum Binding { UNSUPPORTED, LIVING, CHAINED, COSMIC }

    // Optional mods may be absent. Classify only the layer classes we actually encounter.
    private static final ClassValue<Binding> BINDINGS = new ClassValue<Binding>() {
        @Override
        protected Binding computeValue(Class<?> type) {
            switch (type.getName()) {
                case "sillyarmorrender.client.LayerCosmic":
                    return Binding.COSMIC;
                case "com.github.alexthe666.iceandfire.client.render.entity.layer.LayerChainedEntity":
                    return Binding.CHAINED;
                case "com.github.alexthe666.iceandfire.client.render.entity.layer.LayerStoneEntity":
                case "com.github.alexthe666.iceandfire.client.render.entity.layer.LayerStoneEntityCrack":
                case "electroblob.wizardry.client.renderer.entity.layers.LayerStone":
                case "electroblob.wizardry.client.renderer.entity.layers.LayerFrost":
                case "electroblob.wizardry.client.renderer.entity.layers.LayerMindControl":
                case "electroblob.wizardry.client.renderer.entity.layers.LayerSummonAnimation":
                case "electroblob.wizardry.client.renderer.entity.layers.LayerDisintegrateAnimation":
                case "electroblob.wizardry.client.renderer.entity.layers.LayerOak":
                case "electroblob.wizardry.client.renderer.entity.layers.LayerIron":
                case "electroblob.wizardry.client.renderer.entity.layers.LayerDiamond":
                    return Binding.LIVING;
                default:
                    return Binding.UNSUPPORTED;
            }
        }
    };

    private final Reference2ObjectOpenHashMap<LayerRenderer<?>, LayerRenderer<T>> copies =
            new Reference2ObjectOpenHashMap<>();
    private final ReferenceOpenHashSet<Class<?>> failed = new ReferenceOpenHashSet<>();
    private final List<LayerRenderer<?>> sources = new ArrayList<>();
    private final List<LayerRenderer<T>> attached = new ArrayList<>();

    static boolean cancelOriginalRender(RenderLivingEvent.Pre<?> event) {
        if (!FFDMoBendsCompat.finishReplacedRender(event)) return false;
        event.setCanceled(true);
        return true;
    }

    static boolean cancelOriginalModernRender(RenderLivingEvent.Pre<?> event) {
        return FFDMoBendsCompat.beginModernRender(event);
    }

    static boolean supports(LayerRenderer<?> layer) {
        return BINDINGS.get(layer.getClass()) != Binding.UNSUPPORTED;
    }

    boolean synchronize(RenderLivingBase<T> renderer, List<? extends LayerRenderer<?>> original,
                        List<LayerRenderer<T>> destination) {
        int count = 0;
        boolean changed = false;
        for (LayerRenderer<?> layer : original) {
            if (!supports(layer)) continue;
            if (count >= sources.size() || sources.get(count) != layer) changed = true;
            count++;
        }
        if (!changed && count == sources.size()) return true;
        List<LayerRenderer<?>> nextSources = new ArrayList<>();
        List<LayerRenderer<T>> nextLayers = new ArrayList<>();
        for (LayerRenderer<?> layer : original) {
            if (!supports(layer)) continue;
            LayerRenderer<T> copy = copies.get(layer);
            if (copy == null) {
                if (failed.contains(layer.getClass())) return false;
                try {
                    copy = bind(layer, renderer, destination);
                    copies.put(layer, copy);
                } catch (ReflectiveOperationException | LinkageError exception) {
                    failed.add(layer.getClass());
                    LOGGER.warn("Could not bind render layer {} to modern renderer; retaining original renderer",
                            layer.getClass().getName(), exception);
                    return false;
                }
            }
            nextSources.add(layer);
            nextLayers.add(copy);
        }
        destination.removeAll(attached);
        destination.addAll(nextLayers);
        sources.clear();
        sources.addAll(nextSources);
        attached.clear();
        attached.addAll(nextLayers);
        return true;
    }

    @SuppressWarnings("unchecked")
    public LayerRenderer<T> bind(LayerRenderer<?> layer, RenderLivingBase<T> renderer,
                                  List<LayerRenderer<T>> destination)
            throws ReflectiveOperationException {
        Binding binding = BINDINGS.get(layer.getClass());
        if (binding == Binding.COSMIC) {
            LayerArmorBase<?> armor = null;
            for (LayerRenderer<T> candidate : destination) {
                if (candidate instanceof LayerArmorBase) {
                    armor = (LayerArmorBase<?>) candidate;
                    break;
                }
            }
            return (LayerRenderer<T>) layer.getClass()
                    .getConstructor(RenderLivingBase.class, LayerArmorBase.class).newInstance(renderer, armor);
        }
        Class<?> parameter = binding == Binding.CHAINED ? Render.class : RenderLivingBase.class;
        return (LayerRenderer<T>) layer.getClass().getConstructor(parameter).newInstance(renderer);
    }
}
