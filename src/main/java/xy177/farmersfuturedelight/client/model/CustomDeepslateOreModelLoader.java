package xy177.farmersfuturedelight.client.model;

import com.google.common.collect.ImmutableMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.IBakedModel;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.resources.IResource;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.event.ModelBakeEvent;
import net.minecraftforge.client.model.ICustomModelLoader;
import net.minecraftforge.client.model.IModel;
import net.minecraftforge.client.model.ModelLoaderRegistry;
import org.apache.commons.io.IOUtils;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.registry.FFDCustomDeepslateOres;
import xy177.farmersfuturedelight.common.registry.FFDDeepslateOreCompat;

import javax.annotation.Nonnull;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.IntUnaryOperator;

public final class CustomDeepslateOreModelLoader implements ICustomModelLoader {
    public static final CustomDeepslateOreModelLoader INSTANCE =
            new CustomDeepslateOreModelLoader();
    private static final String PREFIX = FFDDeepslateOreCompat.GENERATED_MODEL_PREFIX;
    private final OrePipeline pipeline = new OrePipeline(this);
    private volatile Textures textures;

    private CustomDeepslateOreModelLoader() {
    }

    private static int representative(Map<Integer, Bucket> colors) {
        if (colors.isEmpty()) {
            return 0xFFFFFF;
        }
        List<Bucket> buckets = new ObjectArrayList<>(colors.values());
        buckets.sort(Comparator.comparingInt(Bucket::count).reversed());
        Bucket background = buckets.get(0);
        List<Bucket> oreColors = new ObjectArrayList<>();
        for (int i = 0; i < buckets.size(); i++) {
            Bucket bucket = buckets.get(i);
            if (bucket.distance(background) >= 24) {
                oreColors.add(bucket);
            }
        }
        if (oreColors.isEmpty()) {
            oreColors = buckets;
        }
        int representatives = Math.min(4, oreColors.size());
        int red = 0;
        int green = 0;
        int blue = 0;
        for (int index = 0; index < representatives; index++) {
            red += oreColors.get(index).red();
            green += oreColors.get(index).green();
            blue += oreColors.get(index).blue();
        }
        return red / representatives << 16
                | green / representatives << 8
                | blue / representatives;
    }

    private static void accumulate(Map<Integer, Bucket> colors, int[] pixels, int tint) {
        for (int pixel : pixels) {
            if ((pixel >>> 24) == 0) continue;
            int red = (pixel >> 16 & 255) * (tint >> 16 & 255) / 255;
            int green = (pixel >> 8 & 255) * (tint >> 8 & 255) / 255;
            int blue = (pixel & 255) * (tint & 255) / 255;
            int key = red >> 3 << 10 | green >> 3 << 5 | blue >> 3;
            colors.computeIfAbsent(key, ignored -> new Bucket()).add(red, green, blue);
        }
    }

    public void stitch(TextureMap atlas) {
        pipeline.stitch(atlas);
    }

    public void bake(ModelBakeEvent event) {
        pipeline.bake(event);
    }

    @Override
    public boolean accepts(ResourceLocation modelLocation) {
        return FarmerFutureDelight.MODID.equals(modelLocation.getResourceDomain())
                && modelLocation.getResourcePath().startsWith(PREFIX);
    }

    @Override
    public IModel loadModel(ResourceLocation modelLocation) throws Exception {
        String material = modelLocation.getResourcePath().substring(PREFIX.length());
        if (FFDDeepslateOreCompat.findByMaterial(material) == null && FFDCustomDeepslateOres.get(material) == null) {
            throw new IOException("Unknown custom deepslate ore model " + modelLocation);
        }
        if (hasSpecificTexture(material)) {
            IModel model = ModelLoaderRegistry.getModel(
                    new ResourceLocation("minecraft", "block/cube_all"));
            return model.retexture(ImmutableMap.of("all", texture(material).toString()));
        }
        // Register fallback sprites before stitching. A successful restoration replaces both baked models.
        return ModelLoaderRegistry.getModel(new ResourceLocation(
                FarmerFutureDelight.MODID, "block/deepslate_compat_ore"));
    }

    public void finishColors() {
        pipeline.finishColors();
    }

    @Override
    public synchronized void onResourceManagerReload(@Nonnull IResourceManager resourceManager) {
        FFDCustomDeepslateOres.resetDerivedColors();
        // A reload can reuse the manager. A late worker must only fill its old index.
        textures = new Textures(resourceManager);
    }

    public int color(FFDCustomDeepslateOres.Entry entry, int tintIndex) {
        return color(entry.material(), tintIndex, entry.tintColor());
    }

    public int color(FFDDeepslateOreCompat.EntryView entry, int tintIndex) {
        return color(entry.material(), tintIndex, entry.fallbackTint());
    }

    private int color(String material, int tintIndex, int fallback) {
        int prepared = pipeline.color(material, tintIndex);
        if (prepared >= 0) return prepared;
        if (tintIndex != 0) return 0xFFFFFF;
        Textures current = textures;
        return current != null && Boolean.TRUE.equals(current.byOre.get(material)) ? 0xFFFFFF : fallback;
    }

    public boolean hasSpecificTexture(FFDCustomDeepslateOres.Entry entry) {
        return hasSpecificTexture(entry.material());
    }

    boolean hasSpecificTexture(String material) {
        Textures current = textures;
        if (current == null)
            return Boolean.TRUE.equals(findTexture(Minecraft.getMinecraft().getResourceManager(), material));
        Boolean found = current.byOre.get(material);
        if (found == null) {
            found = current.byOre.computeIfAbsent(material, key -> findTexture(current.manager, key));
        }
        return Boolean.TRUE.equals(found);
    }

    public ResourceLocation texture(FFDCustomDeepslateOres.Entry entry) {
        return texture(entry.material());
    }

    private ResourceLocation texture(String material) {
        return new ResourceLocation(FarmerFutureDelight.MODID,
                "block/custom_deepslate_ores/" + material);
    }

    public ResourceLocation textureFile(FFDCustomDeepslateOres.Entry entry) {
        return textureFile(entry.material());
    }

    private ResourceLocation textureFile(String material) {
        return new ResourceLocation(FarmerFutureDelight.MODID,
                "textures/block/custom_deepslate_ores/" + material + ".png");
    }

    private Boolean findTexture(IResourceManager manager, String material) {
        IResource resource = null;
        try {
            resource = manager.getResource(textureFile(material));
            return resource != null;
        } catch (FileNotFoundException absent) {
            return false;
        } catch (IOException transientFailure) {
            return null;
        } finally {
            IOUtils.closeQuietly(resource);
        }
    }

    public int deriveColor(FFDCustomDeepslateOres.Entry entry) {
        ItemStack source = entry.colorSource();
        if (source.isEmpty()) {
            return 0xFFFFFF;
        }
        Minecraft minecraft = Minecraft.getMinecraft();
        IBakedModel model = minecraft.getRenderItem().getItemModelWithOverrides(
                source, null, null);
        return deriveColor(source, model, minecraft);
    }

    int deriveColor(ItemStack source, IBakedModel model, Minecraft minecraft) {
        Map<Integer, Bucket> colors = new Int2ObjectOpenHashMap<>();
        collect(colors, model.getQuads(null, null, 0L), source, minecraft);
        for (EnumFacing face : EnumFacing.VALUES) {
            collect(colors, model.getQuads(null, face, 0L), source, minecraft);
        }
        return representative(colors);
    }

    public void collect(Map<Integer, Bucket> colors, List<BakedQuad> quads,
                         ItemStack stack, Minecraft minecraft) {
        for (BakedQuad quad : quads) {
            TextureAtlasSprite sprite = quad.getSprite();
            if (sprite == null || "missingno".equals(sprite.getIconName())
                    || sprite.getFrameCount() == 0) {
                continue;
            }
            int tint = quad.hasTintIndex()
                    ? minecraft.getItemColors().colorMultiplier(stack, quad.getTintIndex())
                    : 0xFFFFFF;
            int[][] frame = sprite.getFrameTextureData(0);
            if (frame != null && frame.length > 0 && frame[0] != null) accumulate(colors, frame[0], tint);
        }
    }

    private static final class Textures {
        final IResourceManager manager;
        final ConcurrentHashMap<String, Boolean> byOre = new ConcurrentHashMap<>();

        Textures(IResourceManager manager) {
            this.manager = manager;
        }
    }

    /**
     * Static atlas frames may be released immediately after ModelBakeEvent. Capture only the
     * first visible face and its overlays, then apply registered colours once during init.
     */
    static final class TintSample {
        private final ObjectArrayList<int[]> pixels = new ObjectArrayList<>();
        private final IntArrayList indices = new IntArrayList();

        static TintSample capture(IBakedModel model, IBlockState state) {
            TintSample sample = new TintSample();
            sample.read(model.getQuads(state, EnumFacing.NORTH, 0L));
            List<BakedQuad> general = model.getQuads(state, null, 0L);
            for (BakedQuad quad : general) if (quad.getFace() == EnumFacing.NORTH) sample.read(quad);
            if (sample.pixels.isEmpty()) sample.read(general);
            for (EnumFacing side : EnumFacing.VALUES) {
                if (!sample.pixels.isEmpty()) break;
                if (side != EnumFacing.NORTH) sample.read(model.getQuads(state, side, 0L));
            }
            return sample.pixels.isEmpty() ? null : sample;
        }

        private void read(List<BakedQuad> quads) {
            for (BakedQuad quad : quads) read(quad);
        }

        private void read(BakedQuad quad) {
            TextureAtlasSprite sprite = quad.getSprite();
            if (sprite == null || "missingno".equals(sprite.getIconName()) || sprite.getFrameCount() == 0) return;
            int[][] frame = sprite.getFrameTextureData(0);
            if (frame == null || frame.length == 0 || frame[0] == null) return;
            pixels.add(frame[0].clone());
            indices.add(quad.getTintIndex());
        }

        int resolve(IntUnaryOperator tint) {
            Map<Integer, Bucket> colors = new Int2ObjectOpenHashMap<>();
            Object[] frames = pixels.elements();
            int[] tints = indices.elements();
            for (int i = 0, size = pixels.size(); i < size; i++) {
                accumulate(colors, (int[]) frames[i], tints[i] < 0 ? 0xffffff : tint.applyAsInt(tints[i]));
            }
            return representative(colors);
        }
    }

    private static final class Bucket {
        private int count;
        private long red;
        private long green;
        private long blue;

        public void add(int red, int green, int blue) {
            count++;
            this.red += red;
            this.green += green;
            this.blue += blue;
        }

        public int count() {
            return count;
        }

        public int red() {
            return (int) (red / count);
        }

        public int green() {
            return (int) (green / count);
        }

        public int blue() {
            return (int) (blue / count);
        }

        public int distance(Bucket other) {
            int dr = red() - other.red();
            int dg = green() - other.green();
            int db = blue() - other.blue();
            return (int) Math.sqrt(dr * dr + dg * dg + db * db);
        }
    }
}
