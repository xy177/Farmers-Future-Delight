package xy177.farmersfuturedelight.client;

import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.IBakedModel;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.client.renderer.color.BlockColors;
import net.minecraft.client.renderer.texture.TextureUtil;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.renderer.vertex.VertexFormat;
import net.minecraft.client.renderer.vertex.VertexFormatElement;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.ColorizerGrass;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.BiomeColorHelper;
import net.minecraftforge.client.event.ModelBakeEvent;
import net.minecraftforge.client.model.BakedModelWrapper;
import net.minecraftforge.client.model.pipeline.LightUtil;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import org.apache.logging.log4j.LogManager;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.registry.FFDBlocks;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

@Mod.EventBusSubscriber(modid = FarmerFutureDelight.MODID, value = Side.CLIENT)
public final class SpringPlantModels {
    private static final ResourceLocation DRY_FOLIAGE = new ResourceLocation(
            FarmerFutureDelight.MODID, "textures/colormap/dry_foliage.png");
    private static final int DEFAULT_DRY_FOLIAGE = -10732494;
    private static int[] dryFoliage;

    private SpringPlantModels() {
    }

    static void registerColors(BlockColors colors) {
        colors.registerBlockColorHandler((state, world, pos, tint) ->
                tint == 1 ? grass(world, pos) : -1, FFDBlocks.WILDFLOWERS, FFDBlocks.PINK_PETALS);
        colors.registerBlockColorHandler((state, world, pos, tint) ->
                tint == 0 || tint == 1 ? grass(world, pos) : -1, FFDBlocks.BUSH);
        colors.registerBlockColorHandler((state, world, pos, tint) ->
                tint == 0 || tint == 1 ? dryFoliage(world, pos) : -1, FFDBlocks.LEAF_LITTER);
    }

    public static int grass(IBlockAccess world, BlockPos pos) {
        return world == null || pos == null ? ColorizerGrass.getGrassColor(0.5D, 1.0D)
                : BiomeColorHelper.getGrassColorAtPos(world, pos);
    }

    public static int dryFoliage(IBlockAccess world, BlockPos pos) {
        int[] colors = dryFoliage;
        if (world == null || pos == null || colors == null) {
            return DEFAULT_DRY_FOLIAGE;
        }
        int red = 0;
        int green = 0;
        int blue = 0;
        int x = pos.getX();
        int y = pos.getY();
        int z = pos.getZ();
        int minX = Math.min(x - 1, x + 1);
        int maxX = Math.max(x - 1, x + 1);
        int minZ = Math.min(z - 1, z + 1);
        int maxZ = Math.max(z - 1, z + 1);
        BlockPos.MutableBlockPos sample = new BlockPos.MutableBlockPos();
        // Match the inclusive, normalized box even when an endpoint overflows.
        for (int sampleZ = minZ; ; ++sampleZ) {
            for (int sampleX = minX; ; ++sampleX) {
                Biome biome = world.getBiome(sample.setPos(sampleX, y, sampleZ));
                float temperature = MathHelper.clamp(biome.getDefaultTemperature(), 0.0F, 1.0F);
                float moisture = MathHelper.clamp(biome.getRainfall(), 0.0F, 1.0F) * temperature;
                int color = colors[(int) ((1 - moisture) * 255) * 256 + (int) ((1 - temperature) * 255)];
                red += color >> 16 & 255;
                green += color >> 8 & 255;
                blue += color & 255;
                if (sampleX == maxX) {
                    break;
                }
            }
            if (sampleZ == maxZ) {
                break;
            }
        }
        return (red / 9) << 16 | (green / 9) << 8 | blue / 9;
    }

    @SubscribeEvent
    public static void bake(ModelBakeEvent event) {
        try {
            dryFoliage = TextureUtil.readImageData(Minecraft.getMinecraft().getResourceManager(), DRY_FOLIAGE);
            if (dryFoliage.length != 256 * 256) {
                throw new IOException("Expected a 256 by 256 colormap");
            }
        } catch (IOException exception) {
            dryFoliage = null;
            LogManager.getLogger(FarmerFutureDelight.MODID).warn("Could not load {}", DRY_FOLIAGE, exception);
        }

        applyFullLight(event, FFDBlocks.FIREFLY_BUSH, "block/firefly_bush_emissive");
        applyFullLight(event, FFDBlocks.OPEN_EYEBLOSSOM, "blocks/open_eyeblossom_emissive");
        applyFullLight(event, FFDBlocks.POTTED_OPEN_EYEBLOSSOM, "blocks/open_eyeblossom_emissive");
    }

    public static void applyFullLight(ModelBakeEvent event, Block block, String sprite) {
        ModelResourceLocation key = new ModelResourceLocation(block.getRegistryName(), "normal");
        IBakedModel model = event.getModelRegistry().getObject(key);
        if (model == null) {
            return;
        }
        List<BakedQuad> original = model.getQuads(block.getDefaultState(), null, 0L);
        List<BakedQuad> quads = new ArrayList<>(original.size());
        boolean changed = false;
        for (BakedQuad quad : original) {
            if ((FarmerFutureDelight.MODID + ":" + sprite).equals(quad.getSprite().getIconName())) {
                quads.add(withFullLight(quad));
                changed = true;
            } else {
                quads.add(quad);
            }
        }
        if (changed) {
            event.getModelRegistry().putObject(key, new BakedModelWrapper<IBakedModel>(model) {
                @Override
                public List<BakedQuad> getQuads(IBlockState state, EnumFacing side, long seed) {
                    return side == null ? quads : super.getQuads(state, side, seed);
                }
            });
        }
    }

    public static BakedQuad withFullLight(BakedQuad quad) {
        VertexFormat source = quad.getFormat();
        VertexFormat target = DefaultVertexFormats.BLOCK;
        int[] original = quad.getVertexData();
        if (original.length != 4 * source.getIntegerSize() || source.getIntegerSize() != target.getIntegerSize()) {
            return quad;
        }
        int[] data = new int[4 * target.getIntegerSize()];
        float[] element = new float[4];
        for (int index = 0; index < target.getElementCount(); index++) {
            VertexFormatElement format = target.getElement(index);
            int sourceIndex = source.getElements().indexOf(format);
            for (int vertex = 0; vertex < 4; vertex++) {
                if (format.getUsage() == VertexFormatElement.EnumUsage.UV && format.getIndex() == 1) {
                    element[0] = 15.0F * 32.0F / 65535.0F;
                    element[1] = 0.0F;
                } else if (sourceIndex >= 0) {
                    LightUtil.unpack(original, element, source, vertex, sourceIndex);
                } else {
                    continue;
                }
                LightUtil.pack(element, data, target, vertex, index);
            }
        }
        return new BakedQuad(data, quad.getTintIndex(), quad.getFace(), quad.getSprite(), false, target);
    }
}
