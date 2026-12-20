package xy177.farmersfuturedelight.client.model;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.Collections;
import java.util.function.Function;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.resources.IResource;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.util.ResourceLocation;
import org.apache.logging.log4j.LogManager;
import xy177.farmersfuturedelight.client.ArmorTrimTextures;

public final class GrayKeySprite extends TextureAtlasSprite {
    private final TextureMap atlas;

    public GrayKeySprite(ResourceLocation name, TextureMap atlas) {
        super(name.toString());
        this.atlas = atlas;
    }

    @Override
    public boolean hasCustomLoader(IResourceManager resources, ResourceLocation location) {
        try (IResource resource = resources.getResource(location)) {
            return resource.getMetadata("animation") == null;
        } catch (IOException error) {
            return false;
        }
    }

    @Override
    public boolean load(IResourceManager resources, ResourceLocation location,
                        Function<ResourceLocation, TextureAtlasSprite> sprites) {
        try {
            BufferedImage image = ArmorTrimTextures.read(resources, location);
            int width = image.getWidth();
            int height = image.getHeight();
            int[][] levels = new int[atlas.getMipmapLevels() + 1][];
            levels[0] = new int[width * height];
            for (int y = 0; y < height; y++) {
                for (int x = 0; x < width; x++) {
                    levels[0][y * width + x] = ArmorTrimTextures.pixel(image, x, y);
                }
            }
            setIconWidth(width);
            setIconHeight(height);
            setFramesTextureData(Collections.singletonList(levels));
            return false;
        } catch (IOException error) {
            LogManager.getLogger("FFD Client").warn("Cannot stitch grayscale-key texture {}", location, error);
            return true;
        }
    }
}
