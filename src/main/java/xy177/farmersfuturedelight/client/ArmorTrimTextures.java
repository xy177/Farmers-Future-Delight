package xy177.farmersfuturedelight.client;

import java.awt.color.ColorSpace;
import java.awt.image.BufferedImage;
import java.awt.image.DataBuffer;
import java.io.IOException;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.metadata.IIOMetadata;
import javax.imageio.metadata.IIOMetadataNode;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.stream.MemoryCacheImageInputStream;
import net.minecraft.client.resources.IResource;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.util.ResourceLocation;
import org.w3c.dom.NodeList;
import xy177.farmersfuturedelight.FarmerFutureDelight;

public final class ArmorTrimTextures {
    private static final ResourceLocation BASE = texture("palettes/trim_base");

    private ArmorTrimTextures() {
    }

    public static ResourceLocation texture(String path) {
        return new ResourceLocation(FarmerFutureDelight.MODID, "textures/" + path + ".png");
    }

    public static BufferedImage colorize(IResourceManager resources, ResourceLocation mask,
                                         ResourceLocation palette) throws IOException {
        BufferedImage source = read(resources, mask);
        BufferedImage base = read(resources, BASE);
        BufferedImage target = read(resources, palette);
        if (base.getWidth() != target.getWidth() || base.getHeight() != target.getHeight()) {
            throw new IOException("Invalid armor trim palette dimensions: " + palette);
        }
        Map<Integer, Integer> colors = new HashMap<>();
        for (int y = 0; y < base.getHeight(); y++) {
            for (int x = 0; x < base.getWidth(); x++) {
                colors.put(pixel(base, x, y) & 0xFFFFFF, pixel(target, x, y));
            }
        }
        BufferedImage result = new BufferedImage(source.getWidth(), source.getHeight(), BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < source.getHeight(); y++) {
            for (int x = 0; x < source.getWidth(); x++) {
                int color = pixel(source, x, y);
                int alpha = color >>> 24;
                if (alpha == 0) continue;
                Integer mapped = colors.get(color & 0xFFFFFF);
                result.setRGB(x, y, mapped == null ? color
                        : (alpha * (mapped >>> 24) / 255 << 24) | (mapped & 0xFFFFFF));
            }
        }
        return result;
    }

    private static int pixel(BufferedImage image, int x, int y) {
        int argb = image.getRGB(x, y);
        if (image.getColorModel().getColorSpace().getType() == ColorSpace.TYPE_GRAY
                && image.getRaster().getTransferType() == DataBuffer.TYPE_BYTE) {
            int gray = image.getRaster().getSample(x, y, 0);
            return (argb & 0xFF000000) | gray * 0x010101;
        }
        return argb;
    }

    private static BufferedImage read(IResourceManager resources, ResourceLocation path) throws IOException {
        try (IResource resource = resources.getResource(path);
             ImageInputStream input = new MemoryCacheImageInputStream(resource.getInputStream())) {
            Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) throw new IOException("Unreadable armor trim texture: " + path);
            ImageReader reader = readers.next();
            try {
                reader.setInput(input);
                BufferedImage source = reader.read(0);
                if (source.getColorModel().getColorSpace().getType() != ColorSpace.TYPE_GRAY
                        || source.getColorModel().hasAlpha()) return source;
                IIOMetadata metadata = reader.getImageMetadata(0);
                String format = "javax_imageio_png_1.0";
                if (metadata == null || !format.equals(metadata.getNativeMetadataFormatName())) return source;
                IIOMetadataNode root = (IIOMetadataNode) metadata.getAsTree(format);
                NodeList transparency = root.getElementsByTagName("tRNS_Grayscale");
                if (transparency.getLength() == 0) return source;
                int gray = Integer.parseInt(transparency.item(0).getAttributes().getNamedItem("gray").getNodeValue());
                BufferedImage result = new BufferedImage(source.getWidth(), source.getHeight(),
                        BufferedImage.TYPE_INT_ARGB);
                for (int y = 0; y < source.getHeight(); y++) {
                    for (int x = 0; x < source.getWidth(); x++) {
                        if (source.getRaster().getSample(x, y, 0) != gray) {
                            result.setRGB(x, y, pixel(source, x, y));
                        }
                    }
                }
                return result;
            } finally {
                reader.dispose();
            }
        }
    }
}
