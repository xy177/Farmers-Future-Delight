package xy177.farmersfuturedelight.client.model;

import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.IBakedModel;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.client.renderer.block.model.Variant;
import net.minecraft.client.renderer.block.model.VariantList;
import net.minecraft.client.renderer.block.statemap.BlockStateMapper;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import org.apache.logging.log4j.LogManager;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.client.model.OreAppearance.Strip;

import java.io.FileNotFoundException;
import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

/**
 * Cold path only. Shared by all materials in one stitch, never retained by the renderer.
 */
final class OreRestorer {
    private static final String[] ROCKS = {"stone", "netherrack", "end_stone"};
    private final OreResources active, original;
    private final BlockStateMapper mapper;
    private final boolean packs;
    private final Strip[] bases = new Strip[6];
    private final boolean[] resolved = new boolean[6];
    private final Map<int[], Int2ObjectOpenHashMap<OreBackdrop.Base>> scaled = new Reference2ObjectOpenHashMap<>();
    private final Int2ObjectOpenHashMap<int[]> deepScales = new Int2ObjectOpenHashMap<>();
    boolean transientFailure;
    private Strip deep;

    OreRestorer(OreResources active, OreResources original, BlockStateMapper mapper, boolean packs) {
        this.active = active;
        this.original = original;
        this.mapper = mapper;
        this.packs = packs;
    }

    OreAppearance restore(IBlockState state) {
        transientFailure = false;
        ModelResourceLocation location = mapper.getVariants(state.getBlock()).get(state);
        if (location == null) return null;
        for (int attempt = 0; attempt < (packs ? 2 : 1); attempt++) {
            try {
                if (deep == null)
                    deep = active.image(new ResourceLocation(FarmerFutureDelight.MODID, "block/deepslate"));
                if (deep == null) return null;
                OreAppearance result = new Source(state, attempt == 0 ? active : original).restore(location);
                if (result != null) return result;
            } catch (Exception failure) {
                recordFailure(location, failure);
            }
        }
        return null;
    }

    private void recordFailure(ResourceLocation location, Exception failure) {
        for (Throwable cause = failure; cause != null; cause = cause.getCause()) {
            if (cause instanceof IOException && !(cause instanceof FileNotFoundException)) transientFailure = true;
        }
        LogManager.getLogger("FFD Custom Deepslate Ores").debug("Cannot reconstruct ore asset {}", location, failure);
    }

    private Strip base(int index) throws IOException {
        if (resolved[index]) return bases[index];
        int kind = index / 2;
        ResourceLocation name = new ResourceLocation("minecraft", "blocks/" + ROCKS[kind]);
        boolean vanilla = (index & 1) != 0;
        if (!vanilla) {
            // Resource packs may redirect the texture in the block model, not just override the PNG.
            IBlockState state = (kind == 0 ? Blocks.STONE : kind == 1 ? Blocks.NETHERRACK : Blocks.END_STONE).getDefaultState();
            ModelResourceLocation location = mapper.getVariants(state.getBlock()).get(state);
            try {
                if (location != null) {
                    List<VariantList> parts = active.parts(location, state);
                    if (!parts.isEmpty()) {
                        IBakedModel model = active.bake(parts.get(0).getVariantList().get(0));
                        List<BakedQuad> faces = model.getQuads(state, EnumFacing.NORTH, 0L);
                        if (!faces.isEmpty()) name = new ResourceLocation(faces.get(0).getSprite().getIconName());
                    }
                }
            } catch (Exception failure) {
                recordFailure(name, failure);
            }
        }
        Strip strip = (vanilla ? original : active).image(name);
        if (vanilla && strip != null && bases[index - 1] != null
            && Arrays.deepEquals(strip.pixels, bases[index - 1].pixels)) strip = bases[index - 1];
        resolved[index] = true;
        return bases[index] = strip;
    }

    private OreBackdrop.Base scaledBase(Strip rock, int frame, int size) {
        int[] pixels = rock.pixels[frame];
        Int2ObjectOpenHashMap<OreBackdrop.Base> sizes = scaled.computeIfAbsent(pixels, key -> new Int2ObjectOpenHashMap<>());
        OreBackdrop.Base base = sizes.get(size);
        if (base == null) {
            base = new OreBackdrop.Base(OreBackdrop.resize(pixels, rock.size, size), size, size, rock.size);
            sizes.put(size, base);
        }
        return base;
    }

    private Layer extract(Strip ore, boolean raw, int tint) throws IOException {
        boolean cutout = false, visible = false;
        for (int[] frame : ore.pixels) {
            for (int pixel : frame) {
                cutout |= (pixel >>> 24) == 0;
                visible |= (pixel >>> 24) != 0;
            }
        }
        if (!visible) return null;
        if (cutout) return new Layer(ore, true, tint);
        Strip previous = null;
        for (int b = raw ? 1 : 0; b < bases.length; b += raw ? 2 : 1) {
            Strip rock;
            try {
                rock = base(b);
            } catch (IOException failure) {
                transientFailure = true;
                continue;
            }
            if (rock == null || previous == rock) continue;
            previous = rock;
            int size = Math.max(ore.size, rock.size);
            int[][] masks = new int[ore.pixels.length][];
            boolean ok = true, foreground = false;
            for (int i = 0; i < masks.length; i++) {
                int[] pixels = OreBackdrop.resize(ore.pixels[i], ore.size, size);
                for (int j = 0; j < rock.pixels.length; j++) {
                    OreBackdrop.Base candidate = scaledBase(rock, (i + j) % rock.pixels.length, size);
                    if (Arrays.equals(pixels, candidate.pixels)) masks[i] = new int[pixels.length];
                    else masks[i] = OreBackdrop.extract(pixels, candidate);
                    if (masks[i] != null) break;
                }
                if (masks[i] == null) {
                    ok = false;
                    break;
                }
                for (int value : masks[i])
                    if (value != 0) {
                        foreground = true;
                        break;
                    }
            }
            if (!ok) continue;
            if (!foreground) return new Layer(deep, false, -1);
            return compose(ore, masks, size, tint);
        }
        // A hand-drawn stone may have no spatial correspondence with any known base.
        // Try the selected pack's own contours before considering the mod's original assets.
        int[][] masks = new int[ore.pixels.length][];
        for (int i = 0; i < masks.length; i++) {
            masks[i] = OreBackdrop.neutralVeins(ore.pixels[i], ore.size, ore.size, null);
            if (masks[i] == null) return null;
        }
        return compose(ore, masks, ore.size, tint);
    }

    private Layer compose(Strip ore, int[][] masks, int size, int tint) {
        if (deep.animation != null || tint >= 0)
            return new Layer(new Strip(size, masks, ore.animation), true, tint);
        int target = Math.max(size, deep.size);
        int[] background = deepScales.get(target);
        if (background == null) {
            background = OreBackdrop.resize(deep.pixels[0], deep.size, target);
            deepScales.put(target, background);
        }
        for (int i = 0; i < masks.length; i++) {
            masks[i] = OreBackdrop.compose(OreBackdrop.resize(masks[i], size, target), background);
        }
        return new Layer(new Strip(target, masks, ore.animation), false, -1);
    }

    private static final class Layer {
        final Strip strip;
        final boolean transparent;
        final int tint;

        Layer(Strip strip, boolean transparent, int tint) {
            this.strip = strip;
            this.transparent = transparent;
            this.tint = tint;
        }
    }

    private static final class Surface {
        final BakedQuad quad;
        final EnumFacing cull;
        final OreAppearance.Variant output;
        final Layer layer;

        Surface(BakedQuad quad, EnumFacing cull, OreAppearance.Variant output, Layer layer) {
            this.quad = quad;
            this.cull = cull;
            this.output = output;
            this.layer = layer;
        }
    }

    private final class Source {
        final IBlockState state;
        final OreResources resources;
        final OreAppearance result = new OreAppearance(0xffffff);
        final Map<String, Layer> layers = new Object2ObjectOpenHashMap<>();
        final ObjectArrayList<Surface> surfaces = new ObjectArrayList<>();

        Source(IBlockState state, OreResources resources) {
            this.state = state;
            this.resources = resources;
        }

        OreAppearance restore(ModelResourceLocation location) throws Exception {
            List<VariantList> parts = resources.parts(location, state);
            for (int p = 0; p < parts.size(); p++) {
                List<Variant> variants = parts.get(p).getVariantList();
                OreAppearance.Variant[] group = new OreAppearance.Variant[variants.size()];
                if (group.length == 0) return null;
                result.parts.add(group);
                for (int v = 0; v < group.length; v++) {
                    Variant variant = variants.get(v);
                    IBakedModel model = resources.bake(variant);
                    if (model.isBuiltInRenderer()) return null;
                    OreAppearance.Variant output = group[v] = new OreAppearance.Variant(variant.getWeight());
                    int first = surfaces.size();
                    for (EnumFacing side : EnumFacing.VALUES) collect(model, side, output);
                    collect(model, null, output);
                    if (surfaces.size() == first) return null;
                }
            }
            Layer substitute = null;
            for (int i = 0; i < surfaces.size(); i++) {
                Layer layer = surfaces.get(i).layer;
                if (layer != null && layer.strip != deep) {
                    substitute = layer;
                    break;
                }
            }
            if (substitute == null) return null;
            for (int i = 0; i < surfaces.size(); i++) {
                Surface surface = surfaces.get(i);
                if (surface.layer == null && hasLayer(surface, true)) {
                    add(surface, deep, false, -1);
                    continue;
                }
                Layer layer = surface.layer == null ? substitute : surface.layer;
                if (layer.transparent && !hasLayer(surface, false)) add(surface, deep, false, -1);
                add(surface, layer.strip, layer.transparent, layer.tint);
            }
            return result;
        }

        private boolean hasLayer(Surface surface, boolean overlay) {
            for (int i = 0; i < surfaces.size(); i++) {
                Surface other = surfaces.get(i);
                if (other == surface || other.quad.getFace() != surface.quad.getFace()) continue;
                if ((other.layer != null && other.layer.transparent) != overlay) continue;
                if (other.output == surface.output) return true;
                // A separate always-present multipart stone layer can back this overlay as well.
                for (int p = 0; p < result.parts.size(); p++) {
                    OreAppearance.Variant[] part = result.parts.get(p);
                    if (part.length == 1 && part[0] == other.output) return true;
                }
            }
            return false;
        }

        private void collect(IBakedModel model, EnumFacing cull, OreAppearance.Variant output) throws IOException {
            List<BakedQuad> quads = model.getQuads(state, cull, 0L);
            for (int i = 0; i < quads.size(); i++) {
                BakedQuad quad = quads.get(i);
                if (quad.getVertexData().length != 28 || quad.getFormat().getUvOffsetById(0) != 16) {
                    throw new IllegalArgumentException("Unsupported ore vertex format");
                }
                String name = quad.getSprite().getIconName();
                int tint = quad.getTintIndex();
                String key = name + '#' + tint;
                if (!layers.containsKey(key)) {
                    Layer layer = null;
                    try {
                        Strip strip = resources.image(new ResourceLocation(name));
                        if (strip != null) layer = extract(strip, resources == original, tint);
                    } catch (IOException | RuntimeException failure) {
                        recordFailure(new ResourceLocation(name), failure);
                    }
                    layers.put(key, layer);
                }
                surfaces.add(new Surface(quad, cull, output, layers.get(key)));
            }
        }

        private void add(Surface surface, Strip strip, boolean lift, int tint) {
            if (tint >= 0) result.mineralTints.put(tint, 0xffffff);
            int index = result.strips.indexOf(strip);
            if (index < 0) {
                index = result.strips.size();
                result.strips.add(strip);
            }
            BakedQuad quad = surface.quad;
            int[] data = quad.getVertexData().clone();
            TextureAtlasSprite sprite = quad.getSprite();
            EnumFacing normal = quad.getFace();
            for (int v = 0; v < data.length; v += 7) {
                data[v + 4] = Float.floatToRawIntBits(sprite.getUnInterpolatedU(Float.intBitsToFloat(data[v + 4])));
                data[v + 5] = Float.floatToRawIntBits(sprite.getUnInterpolatedV(Float.intBitsToFloat(data[v + 5])));
                if (lift) {
                    int axis = v + normal.getAxis().ordinal();
                    data[axis] = Float.floatToRawIntBits(Float.intBitsToFloat(data[axis]) + normal.getAxisDirection().getOffset() / 2048f);
                }
            }
            surface.output.faces.add(new OreAppearance.Face(index, normal.ordinal(), surface.cull == null ? -1 : surface.cull.ordinal(),
                tint, quad.shouldApplyDiffuseLighting(), data));
        }
    }

}
