package xy177.farmersfuturedelight.client.particle;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Collections;
import java.util.Random;
import java.util.function.Function;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.renderer.texture.TextureUtil;
import net.minecraft.client.resources.IResource;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import xy177.farmersfuturedelight.FarmerFutureDelight;

@SideOnly(Side.CLIENT)
public final class ParticleCherryLeaf extends ParticleFallingLeaf {
    private static final int SPRITE_COUNT = 12;

    private ParticleCherryLeaf(World world, double x, double y, double z, Random random, String wood, int first, int count) {
        super(world, x, y, z, random, "cherry".equals(wood));
        ResourceLocation texture = spriteId(wood, first + random.nextInt(count));
        setParticleTexture(Minecraft.getMinecraft().getTextureMapBlocks().getAtlasSprite(texture.toString()));
    }

    public static void stitchSprites(TextureMap atlas) {
        int alignment = 1 << atlas.getMipmapLevels();
        for (int index = 0; index < SPRITE_COUNT; index++) {
            atlas.setTextureEntry(new LeafSprite(spriteId("cherry", index), alignment));
            atlas.setTextureEntry(new LeafSprite(spriteId("pale_oak", index), alignment));
        }
        for (String color : POPLAR_COLORS) {
            for (int index = 1; index <= 4; index++) {
                atlas.setTextureEntry(new LeafSprite(spriteId(color + "_poplar", index), alignment));
            }
        }
    }

    private static final String[] POPLAR_COLORS = {"red", "orange", "yellow"};

    public static ResourceLocation spriteId(String wood, int index) {
        return new ResourceLocation(FarmerFutureDelight.MODID, "particle/" + wood + "_" + index);
    }

    public static void spawn(World world, double x, double y, double z, Random random) {
        spawn(world, x, y, z, random, "cherry", 0, SPRITE_COUNT);
    }

    public static void spawnPaleOak(World world, double x, double y, double z, Random random) {
        spawn(world, x, y, z, random, "pale_oak", 0, SPRITE_COUNT);
    }

    public static void spawnPoplar(World world, double x, double y, double z, Random random, String color) {
        spawn(world, x, y, z, random, color + "_poplar", 1, 4);
    }

    public static void spawn(World world, double x, double y, double z, Random random, String wood, int first, int count) {
        if (canSpawn(world, x, y, z)) {
            Minecraft.getMinecraft().effectRenderer.addEffect(
                    new ParticleCherryLeaf(world, x, y, z, random, wood, first, count));
        }
    }

    static final class LeafSprite extends TextureAtlasSprite {
        private final int alignment;

        LeafSprite(ResourceLocation name, int alignment) {
            super(name.toString());
            this.alignment = alignment;
        }

        @Override
        public boolean hasCustomLoader(IResourceManager manager, ResourceLocation location) {
            return true;
        }

        @Override
        public boolean load(IResourceManager manager, ResourceLocation location,
                            Function<ResourceLocation, TextureAtlasSprite> textureGetter) {
            try (IResource resource = manager.getResource(location)) {
                BufferedImage image = TextureUtil.readBufferedImage(resource.getInputStream());
                int width = image.getWidth();
                int height = image.getHeight();
                int divisor = Math.min(Integer.lowestOneBit(width), Integer.lowestOneBit(height));
                int scale = Math.max(1, alignment / divisor);
                int scaledWidth = width * scale;
                int scaledHeight = height * scale;
                int[] pixels = new int[scaledWidth * scaledHeight];
                for (int row = 0; row < scaledHeight; row++) {
                    for (int column = 0; column < scaledWidth; column++) {
                        pixels[row * scaledWidth + column] = image.getRGB(column / scale, row / scale);
                    }
                }
                setIconWidth(scaledWidth);
                setIconHeight(scaledHeight);
                int[][] levels = new int[Integer.numberOfTrailingZeros(alignment) + 1][];
                levels[0] = pixels;
                setFramesTextureData(Collections.singletonList(levels));
                return false;
            } catch (IOException error) {
                throw new UncheckedIOException(error);
            }
        }
    }
}
