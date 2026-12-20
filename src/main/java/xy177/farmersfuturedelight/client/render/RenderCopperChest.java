package xy177.farmersfuturedelight.client.render;

import net.minecraft.block.Block;
import net.minecraft.block.BlockChest;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.tileentity.TileEntityItemStackRenderer;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.block.BlockCopperChest;
import xy177.farmersfuturedelight.common.tile.TileEntityCopperChest;

public final class RenderCopperChest extends TileEntitySpecialRenderer<TileEntityCopperChest> {
    private static final String[] AGE_SUFFIXES = {"", "_exposed", "_weathered", "_oxidized"};
    private static final String[] HALF_SUFFIXES = {"", "_left", "_right"};
    private static final ResourceLocation[][] TEXTURES = new ResourceLocation[AGE_SUFFIXES.length][HALF_SUFFIXES.length];
    private static final ChestModel[] MODELS = {new ChestModel(1, 14, 7, 2),
            new ChestModel(0, 15, 0, 1), new ChestModel(1, 15, 15, 1)};

    static {
        for (int age = 0; age < AGE_SUFFIXES.length; age++) {
            for (int half = 0; half < HALF_SUFFIXES.length; half++) {
                TEXTURES[age][half] = new ResourceLocation(FarmerFutureDelight.MODID, "textures/entity/chest/copper"
                        + AGE_SUFFIXES[age] + HALF_SUFFIXES[half] + ".png");
            }
        }
    }

    @Override
    public void render(TileEntityCopperChest tile, double x, double y, double z,
                       float partialTicks, int destroyStage, float alpha) {
        IBlockState state = tile.getWorld().getBlockState(tile.getPos());
        if (!(state.getBlock() instanceof BlockCopperChest)) return;
        BlockCopperChest chest = (BlockCopperChest) state.getBlock();
        EnumFacing facing = state.getValue(BlockChest.FACING);
        tile.checkForAdjacentChests();
        TileEntityChest left = adjacent(tile, facing.rotateY());
        TileEntityChest right = adjacent(tile, facing.rotateYCCW());
        int half = left != null ? 1 : right != null ? 2 : 0;
        float openness = lid(tile, partialTicks);
        if (left != null) openness = Math.max(openness, lid(left, partialTicks));
        if (right != null) openness = Math.max(openness, lid(right, partialTicks));
        if (destroyStage >= 0) {
            bindTexture(DESTROY_STAGES[destroyStage]);
            GlStateManager.matrixMode(5890);
            GlStateManager.pushMatrix();
            GlStateManager.scale(4.0F, 4.0F, 1.0F);
            GlStateManager.translate(0.0625F, 0.0625F, 0.0F);
            GlStateManager.matrixMode(5888);
        } else bindTexture(TEXTURES[chest.getWeatherState().ordinal()][half]);
        draw(x, y, z, facing, half, openness, alpha);
        if (destroyStage >= 0) {
            GlStateManager.matrixMode(5890);
            GlStateManager.popMatrix();
            GlStateManager.matrixMode(5888);
        }
    }

    public static TileEntityChest adjacent(TileEntityChest tile, EnumFacing direction) {
        switch (direction) {
            case NORTH: return tile.adjacentChestZNeg;
            case SOUTH: return tile.adjacentChestZPos;
            case WEST: return tile.adjacentChestXNeg;
            case EAST: return tile.adjacentChestXPos;
            default: return null;
        }
    }

    public static float lid(TileEntityChest tile, float partialTicks) {
        return (float) MathHelper.clampedLerp(tile.prevLidAngle, tile.lidAngle, partialTicks);
    }

    public static void draw(double x, double y, double z, EnumFacing facing,
                             int half, float openness, float alpha) {
        GlStateManager.pushMatrix();
        GlStateManager.translate(x + 0.5D, y, z + 0.5D);
        GlStateManager.rotate(-facing.getHorizontalAngle(), 0, 1, 0);
        GlStateManager.translate(-0.5D, 0, -0.5D);
        GlStateManager.enableRescaleNormal();
        GlStateManager.color(1, 1, 1, alpha);
        MODELS[half].render(openness);
        GlStateManager.disableRescaleNormal();
        GlStateManager.popMatrix();
        GlStateManager.color(1, 1, 1, 1);
    }

    private static final class ChestModel extends ModelBase {
        private final ModelRenderer bottom;
        private final ModelRenderer lid;
        private final ModelRenderer lock;

        private ChestModel(int start, int width, int lockStart, int lockWidth) {
            textureWidth = 64;
            textureHeight = 64;
            bottom = new ModelRenderer(this, 0, 19);
            bottom.addBox(start, 0, 1, width, 10, 14);
            lid = new ModelRenderer(this, 0, 0);
            lid.addBox(start, 0, 0, width, 5, 14);
            lid.setRotationPoint(0, 9, 1);
            lock = new ModelRenderer(this, 0, 0);
            lock.addBox(lockStart, -2, 14, lockWidth, 4, 1);
            lock.setRotationPoint(0, 9, 1);
        }

        public void render(float openness) {
            float closed = 1.0F - openness;
            lid.rotateAngleX = lock.rotateAngleX = -(1.0F - closed * closed * closed) * (float) Math.PI * 0.5F;
            bottom.render(0.0625F);
            lid.render(0.0625F);
            lock.render(0.0625F);
        }
    }

    public static final class ItemRenderer extends TileEntityItemStackRenderer {
        @Override
        public void renderByItem(ItemStack stack, float partialTicks) {
            Block block = Block.getBlockFromItem(stack.getItem());
            if (!(block instanceof BlockCopperChest)) return;
            int age = ((BlockCopperChest) block).getWeatherState().ordinal();
            Minecraft.getMinecraft().getTextureManager().bindTexture(TEXTURES[age][0]);
            draw(0, 0, 0, EnumFacing.SOUTH, 0, 0.0F, 1.0F);
        }
    }
}
