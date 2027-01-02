package xy177.farmersfuturedelight.client.model;

import com.google.common.collect.ImmutableMap;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.BlockPart;
import net.minecraft.client.renderer.block.model.BlockPartFace;
import net.minecraft.client.renderer.block.model.FaceBakery;
import net.minecraft.client.renderer.block.model.IBakedModel;
import net.minecraft.client.renderer.block.model.ItemOverrideList;
import net.minecraft.client.renderer.block.model.ModelBlock;
import net.minecraft.client.renderer.block.model.ModelBlockDefinition;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.client.renderer.block.model.SimpleBakedModel;
import net.minecraft.client.renderer.block.model.Variant;
import net.minecraft.client.renderer.block.model.VariantList;
import net.minecraft.client.renderer.block.model.multipart.Selector;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.renderer.vertex.VertexFormat;
import net.minecraft.client.resources.IResource;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.client.resources.IResourcePack;
import net.minecraft.client.resources.data.AnimationFrame;
import net.minecraft.client.resources.data.AnimationMetadataSection;
import net.minecraft.client.resources.data.AnimationMetadataSectionSerializer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.model.IModel;
import net.minecraftforge.client.model.ModelLoaderRegistry;
import net.minecraftforge.client.model.ModelStateComposition;
import net.minecraftforge.common.model.IModelState;
import net.minecraftforge.common.model.TRSRTransformation;
import net.minecraftforge.fml.client.FMLClientHandler;
import org.apache.commons.io.IOUtils;

import javax.annotation.Nonnull;
import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageInputStream;
import java.awt.image.BufferedImage;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

/**
 * One resource view per stitch. The original view never resolves a parent through the active pack.
 */
final class OreResources {
    private final IResourceManager active;
    private final Function<String, IResourcePack> originals;
    private final Map<ResourceLocation, OreAppearance.Strip> images = new Object2ObjectOpenHashMap<>();

    OreResources(IResourceManager active) {
        this.active = active;
        originals = null;
    }

    OreResources(Function<String, IResourcePack> originals) {
        this.originals = originals;
        active = null;
    }

    static OreResources original() {
        return new OreResources(domain -> "minecraft".equals(domain) ? Minecraft.getMinecraft().mcDefaultResourcePack
            : FMLClientHandler.instance().getResourcePackFor(domain));
    }

    private static Reader reader(InputStream input) {
        return new InputStreamReader(input, StandardCharsets.UTF_8);
    }

    static OreAppearance.Strip read(InputStream input, AnimationMetadataSection meta) throws IOException {
        BufferedImage image = ImageIO.read(new MemoryCacheImageInputStream(input));
        if (image == null) throw new IOException("Invalid ore PNG");
        int size = image.getWidth(), height = image.getHeight();
        if (height % size != 0 || (meta == null && height != size)) throw new IOException("Invalid ore frame size");
        int count = height / size;
        // Compact sparse indices in playback order. Minecraft uploads texture frame zero initially.
        int[] remap = new int[count];
        Arrays.fill(remap, -1);
        ObjectArrayList<int[]> frames = new ObjectArrayList<>();
        List<AnimationFrame> timeline = new ObjectArrayList<>();
        boolean explicit = meta != null && meta.getFrameCount() != 0;
        for (int i = 0; i < (explicit ? meta.getFrameCount() : count); i++) {
            int f = explicit ? meta.getFrameIndex(i) : i;
            if (f < 0 || f >= count) throw new IOException("Invalid ore animation index");
            if (remap[f] < 0) {
                remap[f] = frames.size();
                frames.add(image.getRGB(0, f * size, size, size, null, 0, size));
            }
            timeline.add(new AnimationFrame(remap[f], explicit && meta.frameHasTime(i) ? meta.getFrameTimeSingle(i) : -1));
        }
        return new OreAppearance.Strip(size, frames.toArray(new int[frames.size()][]), meta == null ? null
            : new AnimationMetadataSection(timeline, size, size, meta.getFrameTime(), meta.isInterpolate()));
    }

    private IResourcePack pack(ResourceLocation file) throws IOException {
        IResourcePack pack = originals.apply(file.getResourceDomain());
        if (pack == null || !pack.resourceExists(file)) throw new FileNotFoundException(file.toString());
        return pack;
    }

    OreAppearance.Strip image(ResourceLocation sprite) throws IOException {
        if (images.containsKey(sprite)) return images.get(sprite);
        ResourceLocation file = new ResourceLocation(sprite.getResourceDomain(), "textures/" + sprite.getResourcePath() + ".png");
        OreAppearance.Strip image;
        try {
            if (active != null) {
                try (IResource res = active.getResource(file)) {
                    image = read(res.getInputStream(), res.getMetadata("animation"));
                }
            } else {
                IResourcePack pack = pack(file);
                ResourceLocation meta = new ResourceLocation(file + ".mcmeta");
                AnimationMetadataSection animation = null;
                if (pack.resourceExists(meta)) {
                    try (Reader in = reader(pack.getInputStream(meta))) {
                        JsonElement section = new JsonParser().parse(in).getAsJsonObject().get("animation");
                        if (section != null)
                            animation = new AnimationMetadataSectionSerializer().deserialize(section, null, null);
                    }
                }
                try (InputStream in = pack.getInputStream(file)) {
                    image = read(in, animation);
                }
            }
        } catch (FileNotFoundException absent) {
            image = null;
        }
        images.put(sprite, image);
        return image;
    }

    List<VariantList> parts(ModelResourceLocation location, IBlockState state) throws IOException {
        ResourceLocation file = new ResourceLocation(location.getResourceDomain(), "blockstates/" + location.getResourcePath() + ".json");
        ModelBlockDefinition definition;
        if (active == null) {
            try (Reader in = reader(pack(file).getInputStream(file))) {
                definition = ModelBlockDefinition.parseFromReader(in, location);
            }
        } else {
            List<ModelBlockDefinition> definitions = new ObjectArrayList<>();
            List<IResource> resources = active.getAllResources(file);
            try {
                for (IResource resource : resources) {
                    definitions.add(ModelBlockDefinition.parseFromReader(reader(resource.getInputStream()), location));
                }
            } finally {
                for (IResource resource : resources) IOUtils.closeQuietly(resource);
            }
            definition = new ModelBlockDefinition(definitions);
        }
        List<VariantList> parts = new ObjectArrayList<>();
        if (definition.hasVariant(location.getVariant())) parts.add(definition.getVariant(location.getVariant()));
        else if (definition.hasMultipartData()) {
            for (Selector selector : definition.getMultipartData().getSelectors()) {
                if (selector.getPredicate(state.getBlock().getBlockState()).apply(state))
                    parts.add(selector.getVariantList());
            }
        }
        return parts;
    }

    IBakedModel bake(Variant variant) throws Exception {
        IModel model = active == null ? new OriginalModel(model(variant.getModelLocation(), 0))
            : ModelLoaderRegistry.getModel(variant.getModelLocation());
        model = variant.process(model);
        model.getTextures(); // Forge resolves inherited texture references here.
        return model.bake(new ModelStateComposition(variant.getState(), model.getDefaultState()),
            DefaultVertexFormats.ITEM, Probe::new);
    }

    private ModelBlock model(ResourceLocation location, int depth) throws IOException {
        if (depth > 64) throw new IOException("Cyclic ore model parent");
        ResourceLocation file = new ResourceLocation(location.getResourceDomain(), "models/" + location.getResourcePath() + ".json");
        try (Reader in = reader(pack(file).getInputStream(file))) {
            ModelBlock model = ModelBlock.deserialize(in);
            if (model.getParentLocation() != null) model.parent = model(model.getParentLocation(), depth + 1);
            return model;
        }
    }

    // Bake against a private unit atlas. UVs are stored in local space until the real atlas is stitched.
    private static final class Probe extends TextureAtlasSprite {
        Probe(ResourceLocation name) {
            super(name.toString());
            setIconWidth(16);
            setIconHeight(16);
            initSprite(16, 16, 0, 0, false);
        }
    }

    /**
     * Vanilla JSON from the owning mod and vanilla parents, with Forge variant texture overrides.
     */
    private static final class OriginalModel implements IModel {
        private final ModelBlock model;
        private boolean uvlock;

        OriginalModel(ModelBlock model) {
            this.model = model;
        }

        @Override
        public IModel retexture(@Nonnull ImmutableMap<String, String> textures) {
            model.textures.putAll(textures);
            return this;
        }

        @Override
        public IModel uvlock(boolean value) {
            uvlock = value;
            return this;
        }

        @Override
        public IBakedModel bake(IModelState state, @Nonnull VertexFormat format, @Nonnull Function<ResourceLocation, TextureAtlasSprite> sprites) {
            TRSRTransformation transform = state.apply(Optional.empty()).orElse(TRSRTransformation.identity());
            SimpleBakedModel.Builder builder = new SimpleBakedModel.Builder(model, ItemOverrideList.NONE);
            FaceBakery bakery = new FaceBakery();
            boolean first = true;
            for (BlockPart part : model.getElements()) {
                for (EnumFacing side : EnumFacing.VALUES) {
                    BlockPartFace face = part.mapFaces.get(side);
                    if (face == null) continue;
                    String name = face.texture.startsWith("#") ? model.resolveTextureName(face.texture) : face.texture;
                    TextureAtlasSprite sprite = sprites.apply(new ResourceLocation(name));
                    if (first) {
                        builder.setTexture(sprite);
                        first = false;
                    }
                    BakedQuad quad = bakery.makeBakedQuad(part.positionFrom, part.positionTo, face,
                        sprite, side, transform, part.partRotation, uvlock, part.shade);
                    if (face.cullFace == null) builder.addGeneralQuad(quad);
                    else builder.addFaceQuad(transform.rotate(face.cullFace), quad);
                }
            }
            return builder.makeBakedModel();
        }
    }
}
