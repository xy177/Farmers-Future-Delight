package xy177.farmersfuturedelight.client.model;

import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.MathHelper;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import xy177.farmersfuturedelight.common.entity.EntityAllay;

@SideOnly(Side.CLIENT)
public class ModelAllay extends ModelBase {
    private final ModelRenderer root;
    private final ModelRenderer body;
    private final ModelRenderer head;
    private final ModelRenderer leftArm;
    private final ModelRenderer rightArm;
    final ModelRenderer leftWing;
    final ModelRenderer rightWing;

    public ModelAllay() {
        textureWidth = 32;
        textureHeight = 32;
        root = new ModelRenderer(this, "root");
        root.setRotationPoint(0.0F, 23.5F, 0.0F);
        head = new ModelRenderer(this, "head");
        head.setTextureOffset(0, 0);
        head.setRotationPoint(0.0F, -3.99F, 0.0F);
        head.addBox(-2.5F, -5.0F, -2.5F, 5, 5, 5);
        body = new ModelRenderer(this, "body");
        body.setRotationPoint(0.0F, -4.0F, 0.0F);
        body.setTextureOffset(0, 10);
        body.addBox(-1.5F, 0.0F, -1.0F, 3, 4, 2);
        body.setTextureOffset(0, 16);
        body.addBox(-1.5F, 0.0F, -1.0F, 3, 5, 2, -0.2F);
        rightArm = new ModelRenderer(this, "right_arm");
        rightArm.setTextureOffset(23, 0);
        rightArm.setRotationPoint(-1.75F, 0.5F, 0.0F);
        rightArm.addBox(-0.75F, -0.5F, -1.0F, 1, 4, 2, -0.01F);
        leftArm = new ModelRenderer(this, "left_arm");
        leftArm.setTextureOffset(23, 6);
        leftArm.setRotationPoint(1.75F, 0.5F, 0.0F);
        leftArm.addBox(-0.25F, -0.5F, -1.0F, 1, 4, 2, -0.01F);
        rightWing = new ModelRenderer(this, "right_wing");
        rightWing.setTextureOffset(16, 14);
        rightWing.setRotationPoint(-0.5F, 0.0F, 0.6F);
        rightWing.addBox(0.0F, 1.0F, 0.0F, 0, 5, 8);
        leftWing = new ModelRenderer(this, "left_wing");
        leftWing.setTextureOffset(16, 14);
        leftWing.setRotationPoint(0.5F, 0.0F, 0.6F);
        leftWing.addBox(0.0F, 1.0F, 0.0F, 0, 5, 8);
        body.addChild(rightArm);
        body.addChild(leftArm);
        body.addChild(rightWing);
        body.addChild(leftWing);
        root.addChild(head);
        root.addChild(body);
    }

    @Override
    public void render(Entity entity, float limbSwing, float limbSwingAmount, float ageInTicks,
                       float netHeadYaw, float headPitch, float scale) {
        setRotationAngles(limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch, scale, entity);
        root.render(scale);
    }

    @Override
    public void setRotationAngles(float limbSwing, float limbSwingAmount, float ageInTicks,
                                  float netHeadYaw, float headPitch, float scale, Entity entity) {
        EntityAllay allay = (EntityAllay) entity;
        float animationSpeed = limbSwingAmount;
        float animationPos = limbSwing;
        float flapSpeed = ageInTicks * 0.34906584F + animationPos;
        float flapAmount = MathHelper.cos(flapSpeed) * 0.4712389F + animationSpeed;
        float idleBobSpeed = ageInTicks * 0.15707964F;
        float flyingFactor = MathHelper.clamp(animationSpeed / 0.3F, 0.0F, 1.0F);
        float idleBobFactor = 1.0F - flyingFactor;
        float holding = allay.getHoldingItemAnimation(ageInTicks - allay.ticksExisted);
        float spinning = allay.getSpinningProgress(ageInTicks - allay.ticksExisted);
        root.rotationPointY = 23.5F + MathHelper.cos(idleBobSpeed) * 0.25F * idleBobFactor;
        root.rotateAngleX = 0.0F;
        root.rotateAngleY = 0.0F;
        root.rotateAngleZ = 0.0F;
        head.rotateAngleX = 0.0F;
        head.rotateAngleY = 0.0F;
        head.rotateAngleZ = 0.0F;
        if (allay.isDancing()) {
            float danceSpeed = ageInTicks * 0.13962634F + animationSpeed;
            float danceFrequency = MathHelper.cos(danceSpeed) * 0.27925268F;
            float headTiltZ = MathHelper.cos(danceSpeed) * 0.2443461F;
            float headTiltY = MathHelper.cos(danceSpeed) * 0.5235988F;
            root.rotateAngleY = allay.isSpinning() ? (float) (Math.PI * 4.0D) * spinning : 0.0F;
            root.rotateAngleZ = danceFrequency * (1.0F - spinning);
            head.rotateAngleY = headTiltY * (1.0F - spinning);
            head.rotateAngleZ = headTiltZ * (1.0F - spinning);
        } else {
            head.rotateAngleY = netHeadYaw * 0.017453292F;
            head.rotateAngleX = headPitch * 0.017453292F;
        }
        body.rotateAngleX = flyingFactor * 0.7853982F;
        body.rotateAngleY = 0.0F;
        body.rotateAngleZ = 0.0F;
        rightWing.rotateAngleX = 0.43633232F * (1.0F - flyingFactor);
        rightWing.rotateAngleY = -0.7853982F + flapAmount;
        leftWing.rotateAngleX = 0.43633232F * (1.0F - flyingFactor);
        leftWing.rotateAngleY = 0.7853982F - flapAmount;
        float armPitch = holding * (-1.0471976F
                + (-1.134464F + 1.0471976F) * flyingFactor);
        rightArm.rotateAngleX = armPitch;
        leftArm.rotateAngleX = armPitch;
        float armIdleBobFactor = idleBobFactor * (1.0F - holding);
        float armIdleBobAmount = 0.43633232F
                - MathHelper.cos(idleBobSpeed + 4.712389F) * 0.23561945F * armIdleBobFactor;
        rightArm.rotateAngleZ = armIdleBobAmount;
        leftArm.rotateAngleZ = -armIdleBobAmount;
        rightArm.rotateAngleY = holding * 0.27925268F;
        leftArm.rotateAngleY = -holding * 0.27925268F;
    }

    public void postRenderHoldingArm(float scale) {
        root.postRender(scale);
        body.postRender(scale);
    }

    public float getRightArmRotateAngleX() {
        return rightArm.rotateAngleX;
    }
}
