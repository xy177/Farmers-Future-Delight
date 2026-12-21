package xy177.farmersfuturedelight.client.model;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.block.state.IBlockState;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.IBakedModel;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.MathHelper;
import net.minecraftforge.client.model.BakedModelWrapper;
import xy177.farmersfuturedelight.common.block.BlockStrawBed;

public final class StrawBedDamageModel extends BakedModelWrapper<IBakedModel> {
    private final TextureAtlasSprite crack;

    private StrawBedDamageModel(IBakedModel model, TextureAtlasSprite crack) {
        super(model);
        this.crack = crack;
    }

    public static IBakedModel project(IBakedModel model, IBlockState state, TextureAtlasSprite crack) {
        return state.getBlock() instanceof BlockStrawBed ? new StrawBedDamageModel(model, crack) : model;
    }

    @Override
    public List<BakedQuad> getQuads(IBlockState state, EnumFacing side, long seed) {
        List<BakedQuad> quads = originalModel.getQuads(state, side, seed);
        if (quads.isEmpty()) return quads;
        float insetU = 8F / crack.getIconWidth();
        float insetV = 8F / crack.getIconHeight();
        List<BakedQuad> projected = new ArrayList<>(quads.size());
        for (BakedQuad quad : quads) {
            int[] vertices = quad.getVertexData().clone();
            int stride = vertices.length / 4;
            int uv = quad.getFormat().getUvOffsetById(0) / Integer.BYTES;
            EnumFacing face = quad.getFace();
            for (int i = 0; i < vertices.length; i += stride) {
                float x = Float.intBitsToFloat(vertices[i]);
                float y = Float.intBitsToFloat(vertices[i + 1]);
                float z = Float.intBitsToFloat(vertices[i + 2]);
                float u;
                float v;
                switch (face) {
                    case UP:    u = x;     v = z;     break;
                    case DOWN:  u = x;     v = 1 - z; break;
                    case NORTH: u = 1 - x; v = 1 - y; break;
                    case WEST:  u = 1 - z; v = 1 - y; break;
                    case EAST:  u = z;     v = 1 - y; break;
                    default:    u = x;     v = 1 - y; break;
                }
                vertices[i + uv] = Float.floatToRawIntBits(crack.getInterpolatedU(MathHelper.clamp(16 * u, insetU, 16 - insetU)));
                vertices[i + uv + 1] = Float.floatToRawIntBits(crack.getInterpolatedV(MathHelper.clamp(16 * v, insetV, 16 - insetV)));
            }
            projected.add(new BakedQuad(vertices, quad.getTintIndex(), face, crack,
                    quad.shouldApplyDiffuseLighting(), quad.getFormat()));
        }
        return projected;
    }
}
