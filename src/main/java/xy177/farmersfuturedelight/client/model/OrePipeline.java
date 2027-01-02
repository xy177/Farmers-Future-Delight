package xy177.farmersfuturedelight.client.model;

import it.unimi.dsi.fastutil.ints.IntIterator;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ItemModelMesher;
import net.minecraft.client.renderer.block.model.IBakedModel;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.resources.IResourcePack;
import net.minecraft.client.resources.ResourcePackRepository;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.ItemModelMesherForge;
import net.minecraftforge.client.event.ModelBakeEvent;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.registry.FFDCustomDeepslateOres.Entry;
import xy177.farmersfuturedelight.common.registry.FFDDeepslateOreCompat;
import xy177.farmersfuturedelight.common.registry.FFDDeepslateOreCompat.EntryView;

import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

/**
 * The texture and model events bracket a single generation. Nothing here runs on a chunk render thread.
 */
final class OrePipeline {
    private static final Logger LOG = LogManager.getLogger("FFD Custom Deepslate Ores");
    private final CustomDeepslateOreModelLoader loader;
    private final Map<String, OreAppearance> session = new Object2ObjectOpenHashMap<>();
    private final ObjectArrayList<Pending> pending = new ObjectArrayList<>();
    private volatile Map<String, OreAppearance> colors = new Object2ObjectOpenHashMap<>();
    private String[] packNames;
    private IResourcePack serverPack;
    private OreDiskCache disk;

    OrePipeline(CustomDeepslateOreModelLoader loader) {
        this.loader = loader;
    }

    int color(String material, int index) {
        OreAppearance appearance = colors.get(material);
        return appearance == null ? -1 : appearance.color(index);
    }

    boolean switchPacks(String[] names, IResourcePack server) {
        boolean changed = packNames != null && (!Arrays.equals(packNames, names) || serverPack != server);
        packNames = names;
        serverPack = server;
        if (changed) session.clear();
        return changed;
    }

    void stitch(TextureMap atlas) {
        Minecraft mc = Minecraft.getMinecraft();
        if (atlas != mc.getTextureMapBlocks()) return;
        pending.clear();
        ResourcePackRepository repository = mc.getResourcePackRepository();
        List<ResourcePackRepository.Entry> selected = repository.getRepositoryEntries();
        String[] names = new String[selected.size()];
        for (int i = 0; i < names.length; i++) names[i] = selected.get(i).getResourcePackName();
        boolean changed = switchPacks(names, repository.getServerResourcePack());
        if (disk == null) disk = new OreDiskCache(mc.mcDataDir.toPath().resolve("cache")
                                                              .resolve(FarmerFutureDelight.MODID).resolve("custom_deepslate_ores"));
        OreRestorer restorer = null;
        for (EntryView entry : FFDDeepslateOreCompat.clientEntries()) {
            if (!entry.modelPath().startsWith(FFDDeepslateOreCompat.GENERATED_MODEL_PREFIX)) continue;
            Pending job = new Pending(entry);
            pending.add(job);
            String material = entry.material();
            if (loader.hasSpecificTexture(material)) {
                job.supplied = true;
                continue;
            }
            OreAppearance appearance = session.get(material);
            if (appearance == null && !changed) {
                try {
                    byte[] data = disk.read(material);
                    if (data != null) appearance = OreAppearance.decode(data);
                } catch (IOException | RuntimeException error) {
                    LOG.warn("Cannot read cached deepslate ore {}, rebuilding", material, error);
                }
            }
            if (appearance == null) {
                // The first ModelManager reload precedes BlockRendererDispatcher construction.
                if (restorer == null) restorer = new OreRestorer(new OreResources(mc.getResourceManager()),
                    OreResources.original(), mc.modelManager.getBlockModelShapes().getBlockStateMapper(),
                    names.length != 0 || serverPack != null);
                try {
                    appearance = restorer.restore(job.state);
                    job.generated = appearance != null;
                    job.persist = !restorer.transientFailure;
                } catch (RuntimeException error) {
                    LOG.warn("Unable to resolve custom ore model {}", material, error);
                }
            }
            if (appearance != null) {
                session.put(material, appearance);
                appearance.stitch(atlas, material);
            }
            job.appearance = appearance;
        }
    }

    void bake(ModelBakeEvent event) {
        if (pending.isEmpty()) return;
        Object[] jobs = pending.elements();
        for (int i = 0, size = pending.size(); i < size; i++) {
            Pending job = (Pending) jobs[i];
            if (job.supplied) continue;
            String material = job.entry.material();
            try {
                if (job.appearance == null) {
                    ModelResourceLocation source = event.getModelManager().getBlockModelShapes().getBlockStateMapper()
                                                        .getVariants(job.state.getBlock()).get(job.state);
                    if (source != null) {
                        IBakedModel model = event.getModelManager().getModel(source);
                        if (model != event.getModelManager().getMissingModel()) {
                            job.sample = CustomDeepslateOreModelLoader.TintSample.capture(model, job.state);
                        }
                    }
                    continue;
                }
                if (job.appearance.parts.isEmpty()) continue;
                ModelResourceLocation block = new ModelResourceLocation(job.model, "normal");
                ModelResourceLocation item = new ModelResourceLocation(job.model, "inventory");
                IBakedModel base = event.getModelManager().getModel(item);
                IBakedModel model = job.appearance.bake(material, event.getModelManager().getTextureMap(),
                    base.getItemCameraTransforms());
                event.getModelRegistry().putObject(block, model);
                event.getModelRegistry().putObject(item, model);
            } catch (RuntimeException error) {
                job.appearance = null;
                job.persist = false;
                session.remove(material);
                LOG.warn("Unable to bake custom ore {}", material, error);
            }
        }
        // On first load ClientProxy.init finishes this after both colour registries and the
        // item mesher exist. Later resource reloads can finish immediately.
        if (Minecraft.getMinecraft().getRenderItem() != null) finishColors();
    }

    void finishColors() {
        if (pending.isEmpty()) return;
        Minecraft mc = Minecraft.getMinecraft();
        Map<String, OreAppearance> resolved = new Object2ObjectOpenHashMap<>(pending.size());
        Object[] jobs = pending.elements();
        for (int i = 0, size = pending.size(); i < size; i++) {
            Pending job = (Pending) jobs[i];
            String material = job.entry.material();
            OreAppearance appearance = job.appearance;
            try {
                if (job.supplied) appearance = new OreAppearance(0xffffff);
                else if (appearance == null) {
                    int tint = job.sample == null ? fallbackTint(mc, job.entry)
                        : job.sample.resolve(index -> mc.getBlockColors().colorMultiplier(job.state, null, null, index));
                    appearance = new OreAppearance(tint);
                } else if (job.generated) {
                    IntIterator indices = appearance.mineralTints.keySet().iterator();
                    while (indices.hasNext()) {
                        int index = indices.nextInt();
                        int tint = mc.getBlockColors().colorMultiplier(job.state, null, null, index);
                        appearance.mineralTints.put(index, tint & 0xffffff);
                    }
                }
                if (job.persist) {
                    session.put(material, appearance);
                    publish(material, appearance);
                }
            } catch (RuntimeException error) {
                LOG.warn("Unable to resolve ore colours for {}", material, error);
                if (appearance == null) appearance = new OreAppearance(job.entry.fallbackTint());
            }
            resolved.put(material, appearance);
            Entry custom = job.entry.customEntry();
            if (custom != null) custom.setDerivedColor(appearance.tint);
        }
        colors = resolved;
        pending.clear();
    }

    private int fallbackTint(Minecraft mc, EntryView view) {
        Entry entry = view.customEntry();
        if (entry == null) return view.fallbackTint();
        ItemStack source = entry.colorSource();
        if (source.isEmpty()) return 0xffffff;
        // During a reload the mesher's baked cache still belongs to the previous generation.
        ItemModelMesher mesher = mc.getRenderItem().getItemModelMesher();
        if (!(mesher instanceof ItemModelMesherForge)) return loader.deriveColor(entry);
        ModelResourceLocation location = ((ItemModelMesherForge) mesher).getLocation(source);
        if (location == null) return 0xffffff;
        IBakedModel model = mc.modelManager.getModel(location);
        if (model == mc.modelManager.getMissingModel()) return 0xffffff;
        return loader.deriveColor(source, model.getOverrides().handleItemState(model, source, null, null), mc);
    }

    private void publish(String material, OreAppearance appearance) {
        try {
            disk.write(material, appearance.encode());
        } catch (IOException | RuntimeException error) {
            LOG.warn("Cannot save deepslate ore cache {}", material, error);
        }
    }

    private static final class Pending {
        final EntryView entry;
        final ResourceLocation model;
        final IBlockState state;
        boolean supplied, persist, generated;
        OreAppearance appearance;
        CustomDeepslateOreModelLoader.TintSample sample;

        Pending(EntryView entry) {
            this.entry = entry;
            this.state = entry.sourceState();
            model = new ResourceLocation(FarmerFutureDelight.MODID, entry.modelPath());
        }
    }
}
