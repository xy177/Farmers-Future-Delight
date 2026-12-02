package xy177.farmersfuturedelight.client.model;

import net.minecraft.client.model.IMultipassModel;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityBoat;
import net.minecraft.util.math.MathHelper;

public final class ModelFutureBoat extends ModelBase implements IMultipassModel {
    private static final float HALF_PI = (float) Math.PI / 2.0F;
    private final ModelRenderer[] hull;
    private final ModelRenderer[] paddles = new ModelRenderer[2];
    private final ModelRenderer waterPatch;

    public ModelFutureBoat(boolean raft, boolean chest) {
        textureWidth = 128;
        textureHeight = chest ? 128 : 64;
        hull = new ModelRenderer[(raft ? 1 : 5) + (chest ? 3 : 0)];
        if (raft) {
            hull[0] = box(0, 0, -14, -11, -4, 28, 20, 4, 0, -2.1F, 1, HALF_PI, 0);
            hull[0].addBox(-14, -9, -8, 28, 16, 4);
            waterPatch = null;
        } else {
            hull[0] = box(0, 0, -14, -9, -3, 28, 16, 3, 0, 3, 1, HALF_PI, 0);
            hull[1] = box(0, 19, -13, -7, -1, 18, 6, 2, -15, 4, 4, 0, 3 * HALF_PI);
            hull[2] = box(0, 27, -8, -7, -1, 16, 6, 2, 15, 4, 0, 0, HALF_PI);
            hull[3] = box(0, 35, -14, -7, -1, 28, 6, 2, 0, 4, -9, 0, 2 * HALF_PI);
            hull[4] = box(0, 43, -14, -7, -1, 28, 6, 2, 0, 4, 9, 0, 0);
            waterPatch = box(0, 0, -14, -9, -3, 28, 16, 3, 0, -3, 1, HALF_PI, 0);
        }
        if (chest) {
            int first = raft ? 1 : 5;
            float base = raft ? -10.1F : -5.0F;
            hull[first] = box(0, 76, 0, 0, 0, 12, 8, 12, -2, base, -6, 0, -HALF_PI);
            hull[first + 1] = box(0, 59, 0, 0, 0, 12, 4, 12, -2, base - 4, -6, 0, -HALF_PI);
            hull[first + 2] = box(0, 59, 0, 0, 0, 2, 4, 1, -1, base - 1, -1, 0, -HALF_PI);
        }
        for (int paddle = 0; paddle < paddles.length; paddle++) {
            boolean left = paddle == 0;
            paddles[paddle] = box(raft ? 40 : 62, raft ? (left ? 0 : 24) : paddle * 20,
                    -1, 0, -5, 2, 2, 18, raft ? 0 : 3, raft ? -4 : -5, left ? 9 : -9, 0, 0);
            paddles[paddle].addBox(left ? -1.001F : 0.001F, -3, 8, 1, 6, 7);
            paddles[paddle].rotateAngleZ = 0.19634955F;
        }
    }

    private ModelRenderer box(int textureX, int textureY, float x, float y, float z,
                              int width, int height, int depth, float pivotX, float pivotY, float pivotZ,
                              float rotationX, float rotationY) {
        ModelRenderer renderer = new ModelRenderer(this, textureX, textureY);
        renderer.addBox(x, y, z, width, height, depth);
        renderer.setRotationPoint(pivotX, pivotY, pivotZ);
        renderer.rotateAngleX = rotationX;
        renderer.rotateAngleY = rotationY;
        return renderer;
    }

    @Override
    public void render(Entity entity, float partialTicks, float limbAmount, float age, float yaw, float pitch, float scale) {
        GlStateManager.rotate(90.0F, 0.0F, 1.0F, 0.0F);
        for (ModelRenderer part : hull) part.render(scale);
        EntityBoat boat = (EntityBoat) entity;
        for (int index = 0; index < paddles.length; index++) {
            float phase = boat.getRowingTime(index, partialTicks);
            ModelRenderer paddle = paddles[index];
            paddle.rotateAngleX = (float) MathHelper.clampedLerp(-Math.PI / 3, -Math.PI / 12,
                    (MathHelper.sin(-phase) + 1.0F) * 0.5F);
            float turn = (float) MathHelper.clampedLerp(-Math.PI / 4, Math.PI / 4,
                    (MathHelper.sin(-phase + 1.0F) + 1.0F) * 0.5F);
            paddle.rotateAngleY = index == 0 ? turn : 2 * HALF_PI - turn;
            paddle.render(scale);
        }
    }

    @Override
    public void renderMultipass(Entity entity, float partialTicks, float limbAmount, float age,
                                float yaw, float pitch, float scale) {
        if (waterPatch == null) return;
        GlStateManager.rotate(90.0F, 0.0F, 1.0F, 0.0F);
        GlStateManager.colorMask(false, false, false, false);
        waterPatch.render(scale);
        GlStateManager.colorMask(true, true, true, true);
    }
}
