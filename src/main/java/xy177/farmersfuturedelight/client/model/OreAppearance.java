package xy177.farmersfuturedelight.client.model;

import it.unimi.dsi.fastutil.ints.Int2IntMap;
import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.IBakedModel;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms;
import net.minecraft.client.renderer.block.model.ItemOverrideList;
import net.minecraft.client.renderer.block.model.SimpleBakedModel;
import net.minecraft.client.renderer.block.model.WeightedBakedModel;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.client.resources.data.AnimationFrame;
import net.minecraft.client.resources.data.AnimationMetadataSection;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.model.BakedModelWrapper;
import xy177.farmersfuturedelight.FarmerFutureDelight;

import javax.annotation.Nonnull;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.EnumMap;
import java.util.List;
import java.util.function.Function;

/**
 * Atlas-independent quads and unique frame strips. No source assets are needed to bake a cache hit.
 */
final class OreAppearance {
    final ObjectArrayList<Strip> strips = new ObjectArrayList<>();
    final ObjectArrayList<Variant[]> parts = new ObjectArrayList<>();
    final int tint;
    // Only the extracted mineral layer receives the original block's tint. Its colour handlers
    // are registered after the first atlas stitch, so keep indices until client initialization.
    final Int2IntOpenHashMap mineralTints = new Int2IntOpenHashMap(0);

    OreAppearance(int tint) {
        this.tint = tint;
        mineralTints.defaultReturnValue(0xffffff);
    }

    private static String spriteName(String material, int i) {
        return FarmerFutureDelight.MODID + ":generated/deepslate/" + material + "/" + i;
    }

    static OreAppearance decode(byte[] bytes) throws IOException {
        DataInputStream in = new DataInputStream(new ByteArrayInputStream(bytes));
        OreAppearance model = new OreAppearance(range(in.readInt(), 0, 0xffffff));
        int tints = range(in.readInt(), 0, Math.min(in.available() / 8, 65536));
        for (int i = 0; i < tints; i++) {
            model.mineralTints.put(range(in.readInt(), 0, Integer.MAX_VALUE), range(in.readInt(), 0, 0xffffff));
        }
        int count = range(in.readInt(), 0, 65536);
        for (int i = 0; i < count; i++) {
            int size = range(in.readInt(), 1, 4096);
            int frames = range(in.readInt(), 1, Math.min(65536, in.available() / 4 / size / size));
            int[][] pixels = new int[frames][size * size];
            for (int[] frame : pixels) for (int j = 0; j < frame.length; j++) frame[j] = in.readInt();
            int n = range(in.readInt(), 0, Math.min(1048576, in.available() / 8));
            AnimationMetadataSection animation = null;
            if (n > 0) {
                boolean interpolate = in.readBoolean();
                int time = range(in.readInt(), 1, Integer.MAX_VALUE);
                List<AnimationFrame> timeline = new ObjectArrayList<>(n);
                for (int f = 0; f < n; f++) {
                    int index = range(in.readInt(), 0, frames - 1);
                    int duration = in.readInt();
                    if (duration != -1) range(duration, 1, Integer.MAX_VALUE);
                    timeline.add(new AnimationFrame(index, duration));
                }
                animation = new AnimationMetadataSection(timeline, size, size, time, interpolate);
            }
            model.strips.add(new Strip(size, pixels, animation));
        }
        int parts = range(in.readInt(), count == 0 ? 0 : 1, count == 0 ? 0 : 65536);
        for (int p = 0; p < parts; p++) {
            Variant[] variants = new Variant[range(in.readInt(), 1, Math.min(65536, in.available() / 8))];
            int remainingWeight = Integer.MAX_VALUE;
            for (int v = 0; v < variants.length; v++) {
                Variant variant = variants[v] = new Variant(range(in.readInt(), 1, remainingWeight));
                remainingWeight -= variant.weight;
                int faces = range(in.readInt(), 1, in.available() / 123);
                for (int j = 0; j < faces; j++) {
                    Face face = new Face(range(in.readInt(), 0, count - 1), range(in.readByte(), 0, 5),
                        range(in.readByte(), -1, 5), range(in.readInt(), -1, Integer.MAX_VALUE), in.readBoolean(), new int[28]);
                    for (int k = 0; k < 28; k++) face.data[k] = in.readInt();
                    variant.faces.add(face);
                }
            }
            model.parts.add(variants);
        }
        if (in.available() != 0) throw new IOException("Trailing ore model data");
        return model;
    }

    private static int range(int value, int min, int max) throws IOException {
        if (value < min || value > max) throw new IOException("Invalid ore model data");
        return value;
    }

    int color(int index) {
        return parts.isEmpty() ? (index == 0 ? tint : 0xffffff) : mineralTints.get(index);
    }

    void stitch(TextureMap atlas, String material) {
        for (int i = 0; i < strips.size(); i++) {
            atlas.setTextureEntry(new GeneratedSprite(spriteName(material, i), strips.get(i), atlas.getMipmapLevels()));
        }
    }

    IBakedModel bake(String material, TextureMap atlas, ItemCameraTransforms transforms) {
        TextureAtlasSprite[] sprites = new TextureAtlasSprite[strips.size()];
        for (int i = 0; i < sprites.length; i++) sprites[i] = atlas.getAtlasSprite(spriteName(material, i));
        IBakedModel[] models = new IBakedModel[parts.size()];
        for (int p = 0; p < models.length; p++) {
            Variant[] variants = parts.get(p);
            WeightedBakedModel.Builder weighted = new WeightedBakedModel.Builder();
            for (Variant variant : variants) {
                EnumMap<EnumFacing, List<BakedQuad>> sides = new EnumMap<>(EnumFacing.class);
                for (EnumFacing side : EnumFacing.VALUES) sides.put(side, new ObjectArrayList<>());
                List<BakedQuad> general = new ObjectArrayList<>();
                for (int i = 0; i < variant.faces.size(); i++) {
                    Face face = variant.faces.get(i);
                    TextureAtlasSprite sprite = sprites[face.strip];
                    int[] data = face.data.clone();
                    for (int v = 0; v < data.length; v += 7) {
                        data[v + 4] = Float.floatToRawIntBits(sprite.getInterpolatedU(Float.intBitsToFloat(data[v + 4])));
                        data[v + 5] = Float.floatToRawIntBits(sprite.getInterpolatedV(Float.intBitsToFloat(data[v + 5])));
                    }
                    BakedQuad quad = new BakedQuad(data, face.tintIndex, EnumFacing.VALUES[face.side], sprite,
                        face.diffuse, DefaultVertexFormats.ITEM);
                    (face.cull < 0 ? general : sides.get(EnumFacing.VALUES[face.cull])).add(quad);
                }
                weighted.add(new SimpleBakedModel(general, sides, true, true,
                    sprites[variant.faces.get(0).strip], transforms, ItemOverrideList.NONE), variant.weight);
            }
            models[p] = variants.length == 1 ? weighted.first() : weighted.build();
        }
        if (models.length == 1) return models[0];
        // Multipart selectors have already been evaluated against the original ore state. As in
        // MultipartBakedModel, advance the position seed exactly once for each matching selector.
        return new BakedModelWrapper<IBakedModel>(models[0]) {
            @Override
            public List<BakedQuad> getQuads(IBlockState state, EnumFacing side, long seed) {
                List<BakedQuad> result = new ObjectArrayList<>();
                for (IBakedModel model : models) result.addAll(model.getQuads(state, side, seed++));
                return result;
            }
        };
    }

    byte[] encode() throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        DataOutputStream out = new DataOutputStream(bytes);
        out.writeInt(tint);
        out.writeInt(mineralTints.size());
        ObjectIterator<Int2IntMap.Entry> tints = mineralTints.int2IntEntrySet().fastIterator();
        while (tints.hasNext()) {
            Int2IntMap.Entry entry = tints.next();
            out.writeInt(entry.getIntKey());
            out.writeInt(entry.getIntValue());
        }
        out.writeInt(strips.size());
        for (int i = 0; i < strips.size(); i++) {
            Strip strip = strips.get(i);
            out.writeInt(strip.size);
            out.writeInt(strip.pixels.length);
            for (int[] frame : strip.pixels) for (int pixel : frame) out.writeInt(pixel);
            AnimationMetadataSection a = strip.animation;
            out.writeInt(a == null ? 0 : a.getFrameCount());
            if (a != null) {
                out.writeBoolean(a.isInterpolate());
                out.writeInt(a.getFrameTime());
                for (int f = 0; f < a.getFrameCount(); f++) {
                    out.writeInt(a.getFrameIndex(f));
                    out.writeInt(a.frameHasTime(f) ? a.getFrameTimeSingle(f) : -1);
                }
            }
        }
        out.writeInt(parts.size());
        for (int p = 0; p < parts.size(); p++) {
            Variant[] variants = parts.get(p);
            out.writeInt(variants.length);
            for (Variant variant : variants) {
                out.writeInt(variant.weight);
                out.writeInt(variant.faces.size());
                for (int i = 0; i < variant.faces.size(); i++) {
                    Face face = variant.faces.get(i);
                    out.writeInt(face.strip);
                    out.writeByte(face.side);
                    out.writeByte(face.cull);
                    out.writeInt(face.tintIndex);
                    out.writeBoolean(face.diffuse);
                    for (int word : face.data) out.writeInt(word);
                }
            }
        }
        return bytes.toByteArray();
    }

    static final class Strip {
        final int size;
        final int[][] pixels;
        final AnimationMetadataSection animation;

        Strip(int size, int[][] pixels, AnimationMetadataSection animation) {
            this.size = size;
            this.pixels = pixels;
            this.animation = animation;
        }
    }

    static final class Variant {
        final int weight;
        final ObjectArrayList<Face> faces = new ObjectArrayList<>();

        Variant(int weight) {
            this.weight = weight;
        }
    }

    static final class Face {
        final int strip, side, cull, tintIndex;
        final boolean diffuse;
        final int[] data;

        Face(int strip, int side, int cull, int tintIndex, boolean diffuse, int[] data) {
            this.strip = strip;
            this.side = side;
            this.cull = cull;
            this.tintIndex = tintIndex;
            this.diffuse = diffuse;
            this.data = data;
        }
    }

    static final class GeneratedSprite extends TextureAtlasSprite {
        GeneratedSprite(String name, Strip strip, int mipmaps) {
            super(name);
            setIconWidth(strip.size);
            setIconHeight(strip.size);
            animationMetadata = strip.animation;
            ObjectArrayList<int[][]> frames = new ObjectArrayList<>(strip.pixels.length);
            for (int[] frame : strip.pixels) {
                int[][] levels = new int[mipmaps + 1][];
                levels[0] = frame;
                frames.add(levels);
            }
            setFramesTextureData(frames);
        }

        @Override
        public boolean hasCustomLoader(@Nonnull IResourceManager manager, @Nonnull ResourceLocation name) {
            return true;
        }

        @Override
        public boolean load(@Nonnull IResourceManager manager, @Nonnull ResourceLocation name,
                            @Nonnull Function<ResourceLocation, TextureAtlasSprite> getter) {
            return false;
        }
    }
}
