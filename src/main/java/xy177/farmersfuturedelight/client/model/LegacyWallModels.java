package xy177.farmersfuturedelight.client.model;

import com.google.common.collect.ImmutableMap;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.block.Block;
import net.minecraft.block.BlockWall;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderGlobal;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.IBakedModel;
import net.minecraft.client.renderer.block.model.ModelRotation;
import net.minecraft.client.renderer.block.model.SimpleBakedModel;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.client.event.ModelBakeEvent;
import net.minecraftforge.client.model.IModel;
import net.minecraftforge.client.model.ModelLoaderRegistry;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.block.BlockModernWall;
import xy177.farmersfuturedelight.common.block.FFDLegacyWall;
import xy177.farmersfuturedelight.common.registry.FFDBlocks;
import xy177.farmersfuturedelight.core.FFDHeightHooks;

@Mod.EventBusSubscriber(modid = FarmerFutureDelight.MODID, value = Side.CLIENT)
public final class LegacyWallModels {
    private static final String MODID = FarmerFutureDelight.MODID;
    private static volatile Map<String, Parts> textures = ImmutableMap.of();

    private LegacyWallModels() {
    }

    @SubscribeEvent
    public static void bake(ModelBakeEvent event) {
        Map<String, Parts> baked = new HashMap<>();
        TextureMap atlas = Minecraft.getMinecraft().getTextureMapBlocks();
        for (String texture : new String[] {"minecraft:blocks/cobblestone", "minecraft:blocks/cobblestone_mossy"}) {
            baked.put(texture, new Parts(atlas, texture));
        }
        for (Block wall : new Block[] {FFDBlocks.COBBLED_DEEPSLATE_WALL, FFDBlocks.POLISHED_DEEPSLATE_WALL,
                FFDBlocks.DEEPSLATE_BRICK_WALL, FFDBlocks.DEEPSLATE_TILE_WALL}) {
            if (Block.REGISTRY.containsKey(wall.getRegistryName())) {
                String texture = texture(wall.getDefaultState());
                baked.put(texture, new Parts(atlas, texture));
            }
        }
        textures = ImmutableMap.copyOf(baked);
    }

    public static String texture(IBlockState state) {
        Block block = state.getBlock();
        if (block == Blocks.COBBLESTONE_WALL) {
            return state.getValue(BlockWall.VARIANT) == BlockWall.EnumType.MOSSY
                    ? "minecraft:blocks/cobblestone_mossy" : "minecraft:blocks/cobblestone";
        }
        if (block == FFDBlocks.DEEPSLATE_BRICK_WALL) return MODID + ":block/deepslate_bricks";
        if (block == FFDBlocks.DEEPSLATE_TILE_WALL) return MODID + ":block/deepslate_tiles";
        String name = block.getRegistryName().getResourcePath();
        return MODID + ":block/" + name.substring(0, name.length() - "_wall".length());
    }

    public static IBakedModel select(IBakedModel original, IBlockState state, IBlockAccess world, BlockPos pos) {
        if (!FFDLegacyWall.isLegacyWall(state.getBlock())) return original;
        Parts parts = textures.get(texture(state));
        return parts == null ? original : parts.models.computeIfAbsent(FFDLegacyWall.layout(state, world, pos),
                parts::assemble);
    }

    public static void refreshStackedWalls(RenderGlobal renderer, World world, BlockPos changed) {
        if (world == null) return;
        refreshColumn(renderer, world, changed.down());
        for (EnumFacing side : EnumFacing.HORIZONTALS) {
            refreshColumn(renderer, world, changed.offset(side).down());
        }
    }

    public static void refreshColumn(RenderGlobal renderer, World world, BlockPos top) {
        if (!world.isBlockLoaded(top)) return;
        int minY = FFDHeightHooks.minY(world);
        boolean containsLegacy = false;
        BlockPos bottom = top;
        for (; bottom.getY() >= minY; bottom = bottom.down()) {
            Block block = world.getBlockState(bottom).getBlock();
            boolean legacy = FFDLegacyWall.isLegacyWall(block);
            if (!legacy && !(block instanceof BlockModernWall)) break;
            containsLegacy |= legacy;
        }
        bottom = bottom.up();
        if (containsLegacy && (bottom.getY() >> 4) < (top.getY() >> 4)) {
            renderer.markBlockRangeForRenderUpdate(top.getX(), bottom.getY(), top.getZ(),
                    top.getX(), top.getY(), top.getZ());
        }
    }

    private static final class Parts {
        private final IBakedModel post;
        private final IBakedModel[][] sides = new IBakedModel[4][2];
        private final Map<Integer, IBakedModel> models = new ConcurrentHashMap<>();

        private Parts(TextureMap atlas, String texture) {
            post = bakePart(atlas, texture, "post", 0);
            for (EnumFacing side : EnumFacing.HORIZONTALS) {
                int index = side.getHorizontalIndex();
                int rotation = (index + 2) % 4 * 90;
                sides[index][0] = bakePart(atlas, texture, "side", rotation);
                sides[index][1] = bakePart(atlas, texture, "side_tall", rotation);
            }
        }

        public IBakedModel assemble(int layout) {
            List<IBakedModel> parts = new ArrayList<>(5);
            if (FFDLegacyWall.hasPost(layout)) parts.add(post);
            for (EnumFacing side : EnumFacing.HORIZONTALS) {
                int height = FFDLegacyWall.armHeight(layout, side);
                if (height > 0) parts.add(sides[side.getHorizontalIndex()][height - 1]);
            }
            List<BakedQuad> general = new ArrayList<>();
            Map<EnumFacing, List<BakedQuad>> faces = new EnumMap<>(EnumFacing.class);
            for (EnumFacing side : EnumFacing.VALUES) faces.put(side, new ArrayList<>());
            for (IBakedModel part : parts) {
                general.addAll(part.getQuads(null, null, 0));
                for (EnumFacing side : EnumFacing.VALUES) faces.get(side).addAll(part.getQuads(null, side, 0));
            }
            return new SimpleBakedModel(general, faces, post.isAmbientOcclusion(), post.isGui3d(),
                    post.getParticleTexture(), post.getItemCameraTransforms(), post.getOverrides());
        }

        public static IBakedModel bakePart(TextureMap atlas, String texture, String part, int rotation) {
            ResourceLocation location = new ResourceLocation(MODID, "block/stone_decor_wall_" + part);
            IModel model = ModelLoaderRegistry.getModelOrLogError(location, "Could not load wall part " + location);
            return model.retexture(ImmutableMap.of("wall", texture)).uvlock(rotation != 0)
                    .bake(ModelRotation.getModelRotation(0, rotation), DefaultVertexFormats.BLOCK,
                            sprite -> atlas.getAtlasSprite(sprite.toString()));
        }
    }
}
