package xy177.farmersfuturedelight.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.model.ModelZombie;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumHandSide;
import net.minecraft.util.math.MathHelper;
import net.minecraftforge.client.event.RenderSpecificHandEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.entity.EntityCamelHusk;
import xy177.farmersfuturedelight.common.item.ItemSpear;

@Mod.EventBusSubscriber(modid = FarmerFutureDelight.MODID, value = Side.CLIENT)
public final class SpearClientEffects {
    private static EntityPlayer jabPlayer;
    private static Item jabItem;
    private static int jabSlot;

    private SpearClientEffects() {
    }

    public static boolean isSlowedByItemUse(EntityPlayerSP player) {
        return isSlowedByItemUse(player.isHandActive(), player);
    }

    public static boolean isSlowedByItemUse(boolean active, EntityPlayerSP player) {
        return active && !(player.getActiveItemStack().getItem() instanceof ItemSpear);
    }

    public static void startJabCooldown(EntityPlayerSP player) {
        jabPlayer = player;
        jabItem = player.getHeldItemMainhand().getItem();
        jabSlot = player.inventory.currentItem;
        player.resetCooldown();
    }

    public static float equipStrength(EntityPlayer player, float partialTicks) {
        float strength = player.getCooledAttackStrength(partialTicks);
        if (jabPlayer == player && jabSlot == player.inventory.currentItem
                && jabItem == player.getHeldItemMainhand().getItem() && strength < 1.0F) {
            return 1.0F;
        }
        jabPlayer = null;
        jabItem = null;
        return strength;
    }

    @SubscribeEvent
    public static void renderHand(RenderSpecificHandEvent event) {
        Minecraft minecraft = Minecraft.getMinecraft();
        EntityPlayerSP player = minecraft.player;
        ItemStack stack = event.getItemStack();
        if (player == null || !(stack.getItem() instanceof ItemSpear)) return;
        boolean using = player.isHandActive() && player.getActiveHand() == event.getHand();
        boolean stabbing = event.getHand() == EnumHand.MAIN_HAND && event.getSwingProgress() > 0.0F;
        if (!using && !stabbing) return;
        EnumHandSide side = event.getHand() == EnumHand.MAIN_HAND ? player.getPrimaryHand() : player.getPrimaryHand().opposite();
        int direction = side == EnumHandSide.RIGHT ? 1 : -1;
        GlStateManager.pushMatrix();
        try {
            GlStateManager.translate(direction * 0.56F, -0.52F - 0.6F * event.getEquipProgress(), -0.72F);
            if (using) {
                charge(new ChargePose((ItemSpear) stack.getItem(), useTicks(player, event.getPartialTicks())), direction);
            } else {
                jab(event.getSwingProgress(), direction);
            }
            minecraft.getItemRenderer().renderItemSide(player, stack,
                    direction == 1 ? ItemCameraTransforms.TransformType.FIRST_PERSON_RIGHT_HAND
                            : ItemCameraTransforms.TransformType.FIRST_PERSON_LEFT_HAND, direction == -1);
        } finally {
            GlStateManager.popMatrix();
        }
        event.setCanceled(true);
    }

    public static void applyThirdPersonItemPose(EntityLivingBase living, ItemStack stack,
            ItemCameraTransforms.TransformType transformType, EnumHandSide side) {
        if (!(stack.getItem() instanceof ItemSpear)
                || transformType != ItemCameraTransforms.TransformType.THIRD_PERSON_LEFT_HAND
                        && transformType != ItemCameraTransforms.TransformType.THIRD_PERSON_RIGHT_HAND) return;

        EnumHand hand = side == living.getPrimaryHand() ? EnumHand.MAIN_HAND : EnumHand.OFF_HAND;
        ItemSpear spear = (ItemSpear) stack.getItem();
        float partialTicks = Minecraft.getMinecraft().getRenderPartialTicks();
        int direction = side == EnumHandSide.RIGHT ? 1 : -1;
        float swing = living.getSwingProgress(partialTicks);
        if (living.swingingHand == hand && swing > 0.0F) {
            animateThirdPersonAttack(swing);
        }
        if (living.isHandActive() && living.getActiveHand() == hand) {
            ChargePose pose = new ChargePose(spear, useTicks(living, partialTicks));
            animateThirdPersonUse(pose, swing, direction);
        }
    }

    public static float legacySwingProgress(ModelBiped model, Entity entity) {
        return legacySwingProgress(model.swingProgress, entity);
    }

    public static float legacySwingProgress(float swingProgress, Entity entity) {
        if (swingProgress <= 0.0F || !(entity instanceof EntityLivingBase)) return swingProgress;
        EntityLivingBase living = (EntityLivingBase) entity;
        EnumHand hand = living.swingingHand;
        return hand != null && living.getHeldItem(hand).getItem() instanceof ItemSpear ? 0.0F : swingProgress;
    }

    public static void poseArms(ModelBiped model, float age, Entity entity) {
        if (model instanceof ModelZombie || !(entity instanceof EntityLivingBase)) return;
        EntityLivingBase living = (EntityLivingBase) entity;
        poseHeldSpearArms(model, age, living);
    }

    public static boolean poseZombieArms(ModelBiped model, float age, Entity entity) {
        if (!(entity instanceof EntityLivingBase)) return false;
        EntityLivingBase living = (EntityLivingBase) entity;
        if (model.isRiding && living.getRidingEntity() instanceof EntityCamelHusk) {
            model.bipedRightLeg.rotateAngleZ = 0.07853982F;
            model.bipedLeftLeg.rotateAngleZ = -0.07853982F;
        }
        return poseHeldSpearArms(model, age, living);
    }

    public static boolean poseHeldSpearArms(ModelBiped model, float age, EntityLivingBase living) {
        ItemStack main = living.getHeldItemMainhand();
        ItemStack off = living.getHeldItemOffhand();
        if (main.getItem() instanceof ItemSpear) poseSpearArm(model, age, living, EnumHand.MAIN_HAND, (ItemSpear) main.getItem());
        if (off.getItem() instanceof ItemSpear) poseSpearArm(model, age, living, EnumHand.OFF_HAND, (ItemSpear) off.getItem());
        EnumHand hand = living.swingingHand;
        if (model.swingProgress > 0.0F && hand != null && living.getHeldItem(hand).getItem() instanceof ItemSpear) {
            poseSpearAttack(model, living, hand, model.swingProgress);
        }
        return main.getItem() instanceof ItemSpear || off.getItem() instanceof ItemSpear;
    }

    public static void poseSpearAttack(ModelBiped model, EntityLivingBase living, EnumHand hand, float swing) {
        EnumHandSide side = hand == EnumHand.MAIN_HAND
                ? living.getPrimaryHand() : living.getPrimaryHand().opposite();
        float bodyYaw = MathHelper.sin(MathHelper.sqrt(swing) * (2.0F * (float) Math.PI)) * 0.2F;
        if (side == EnumHandSide.LEFT) bodyYaw = -bodyYaw;
        model.bipedBody.rotateAngleY = bodyYaw;
        model.bipedRightArm.rotationPointX = -5.0F * MathHelper.cos(bodyYaw);
        model.bipedLeftArm.rotationPointX = -model.bipedRightArm.rotationPointX;
        model.bipedRightArm.rotationPointZ = 5.0F * MathHelper.sin(bodyYaw);
        model.bipedLeftArm.rotationPointZ = -model.bipedRightArm.rotationPointZ;
        ModelRenderer arm = side == EnumHandSide.RIGHT ? model.bipedRightArm : model.bipedLeftArm;
        float pull = easeInOutSine(progress(swing, 0.0F, 0.05F));
        float push = progress(swing, 0.05F, 0.2F);
        push *= push;
        float retract = inOutExpo(progress(swing, 0.4F, 1.0F));
        arm.rotateAngleX += radians(90.0F * pull - 120.0F * push + 30.0F * retract);
    }

    public static void animateThirdPersonUse(ChargePose pose, float swing, int direction) {
        float pull = progress(swing, 0.05F, 0.2F);
        pull *= pull;
        float push = inOutExpo(progress(swing, 0.4F, 1.0F));
        float forwardProgress = 1.0F - outBack(1.0F - pose.raise);

        GlStateManager.translate(0.0F, 0.0F, -0.38F * (forwardProgress - pose.returning));

        float pitch = 70.0F * (pose.raise - pose.returning) - 40.0F * (pull - push);
        GlStateManager.translate(0.0F, -0.03125F, 0.125F);
        GlStateManager.rotate(-pitch, 1.0F, 0.0F, 0.0F);
        GlStateManager.translate(0.0F, 0.03125F, -0.125F);

        float yaw = direction * 90.0F * (pose.raise - pose.sway + 3.0F * push + pull);
        GlStateManager.translate(0.0F, 0.0F, 0.125F);
        GlStateManager.rotate(yaw, 0.0F, 1.0F, 0.0F);
        GlStateManager.translate(0.0F, 0.0F, -0.125F);
    }

    public static void animateThirdPersonAttack(float swing) {
        float pull = progress(swing, 0.05F, 0.2F);
        pull *= pull;
        float push = inOutExpo(progress(swing, 0.4F, 1.0F));

        GlStateManager.translate(0.0F, -0.125F, 0.125F);
        GlStateManager.rotate(-70.0F * (pull - push), 1.0F, 0.0F, 0.0F);
        GlStateManager.translate(0.0F, 0.125F, -0.125F);
        GlStateManager.translate(0.0F, 0.38F * (pull - push), 0.0F);
    }

    public static void poseSpearArm(ModelBiped model, float age, EntityLivingBase living, EnumHand hand, ItemSpear spear) {
        EnumHandSide side = hand == EnumHand.MAIN_HAND
                ? living.getPrimaryHand() : living.getPrimaryHand().opposite();
        int direction = side == EnumHandSide.RIGHT ? 1 : -1;
        ModelRenderer arm = direction == 1 ? model.bipedRightArm : model.bipedLeftArm;
        float pitch = model.bipedHead.rotateAngleX - (float) Math.PI / 2.0F + 0.8F;
        if (living.isElytraFlying() || living.isInWater()) pitch -= 0.9599311F;
        arm.rotateAngleX = MathHelper.clamp(pitch, radians(-120.0F), radians(30.0F));
        arm.rotateAngleY = MathHelper.clamp(model.bipedHead.rotateAngleY - direction * 0.1F, radians(-60.0F), radians(60.0F));
        if (model.isSneak) arm.rotateAngleX += 0.4F;
        arm.rotateAngleX += direction * MathHelper.sin(age * 0.067F) * 0.05F;
        if (living.isHandActive() && living.getActiveHand() == hand) {
            ChargePose pose = new ChargePose(spear, useTicks(living, age - living.ticksExisted));
            arm.rotateAngleX += radians(-40.0F * pose.start + 30.0F * pose.middle - 20.0F * pose.end
                    + 20.0F * pose.lower + 10.0F * pose.returning + 0.6F * pose.slow);
            arm.rotateAngleY -= direction * radians(pose.fast);
            arm.rotateAngleZ -= direction * radians(pose.slow * 0.5F);
        }
    }

    public static float useTicks(EntityLivingBase entity, float partial) {
        return entity.getActiveItemStack().getMaxItemUseDuration() - entity.getItemInUseCount() + partial;
    }

    public static void charge(ChargePose pose, int direction) {
        GlStateManager.translate(direction * (0.15F * pose.raise - 0.05F * pose.end - 0.1F * pose.sway + 0.005F * pose.slow),
                -0.075F * pose.raise + 0.075F * pose.middle + 0.01F * pose.fast,
                0.05F * pose.start - 0.05F * pose.end + 0.005F * pose.slow);
        GlStateManager.translate(0.0F, 0.1F, 0.0F);
        GlStateManager.rotate(-65.0F * inOutBack(pose.raise) - 35.0F * pose.lower + 100.0F * pose.returning
                - 0.5F * pose.fast, 1.0F, 0.0F, 0.0F);
        GlStateManager.translate(0.0F, -0.1F, 0.0F);
        GlStateManager.translate(direction * 0.15F, 0.0F, 0.0F);
        GlStateManager.rotate(direction * (-90.0F * progress(pose.raise, 0.5F, 0.55F) + 90.0F * pose.sway
                + 2.0F * pose.slow), 0.0F, -1.0F, 0.0F);
        GlStateManager.translate(direction * -0.15F, 0.0F, 0.0F);
    }

    public static void jab(float swing, int direction) {
        float pull = (1.0F - MathHelper.cos(progress(swing, 0.0F, 0.05F) * (float) Math.PI)) * 0.5F;
        float t = progress(swing, 0.05F, 0.2F) - 1.0F;
        float push = 1.0F + 2.70158F * t * t * t + 1.70158F * t * t;
        t = progress(swing, 0.4F, 1.0F);
        float retract = t == 0.0F || t == 1.0F ? t : t < 0.5F
                ? (float) Math.pow(2.0D, 20.0F * t - 10.0F) * 0.5F
                : 1.0F - (float) Math.pow(2.0D, 10.0F - 20.0F * t) * 0.5F;
        GlStateManager.translate(direction * 0.1F * (pull - push), -0.075F * (pull - retract), 0.65F * (pull - push));
        GlStateManager.rotate(-70.0F * (pull - retract), 1.0F, 0.0F, 0.0F);
        GlStateManager.translate(0.0F, 0.0F, -0.25F * (retract - push));
    }

    public static float progress(float value, float start, float end) {
        return MathHelper.clamp((value - start) / (end - start), 0.0F, 1.0F);
    }

    public static float easeInOutSine(float value) {
        return -(MathHelper.cos((float) Math.PI * value) - 1.0F) * 0.5F;
    }

    public static float inOutExpo(float value) {
        if (value == 0.0F || value == 1.0F) return value;
        return value < 0.5F ? (float) Math.pow(2.0D, 20.0F * value - 10.0F) * 0.5F
                : (2.0F - (float) Math.pow(2.0D, 10.0F - 20.0F * value)) * 0.5F;
    }

    public static float outBack(float value) {
        float shifted = value - 1.0F;
        return 1.0F + 2.70158F * shifted * shifted * shifted + 1.70158F * shifted * shifted;
    }

    public static float radians(float degrees) {
        return degrees * ((float) Math.PI / 180.0F);
    }

    public static float inOutBack(float t) {
        float scale = 1.70158F * 1.525F;
        float x = t < 0.5F ? 2.0F * t : 2.0F * t - 2.0F;
        return t < 0.5F ? x * x * ((scale + 1.0F) * x - scale) * 0.5F
                : (x * x * ((scale + 1.0F) * x + scale) + 2.0F) * 0.5F;
    }

    public static float inOutElastic(float t) {
        if (t == 0.0F || t == 1.0F) return t;
        double angle = (20.0F * t - 11.125F) * (2.0D * Math.PI / 4.5D);
        return t < 0.5F ? (float) (-Math.pow(2.0D, 20.0F * t - 10.0F) * Math.sin(angle) * 0.5D)
                : 1.0F + (float) (Math.pow(2.0D, 10.0F - 20.0F * t) * Math.sin(angle) * 0.5D);
    }

    private static final class ChargePose {
        final float raise, start, middle, end, sway, lower, returning, intensity, slow, fast;

        ChargePose(ItemSpear spear, float ticks) {
            raise = progress(ticks, 0, spear.warmupTicks());
            start = progress(raise, 0.0F, 0.5F);
            middle = progress(raise, 0.5F, 0.8F);
            end = progress(raise, 0.8F, 1.0F);
            sway = progress(ticks, spear.dismountUseTicks() - 20, spear.dismountUseTicks());
            float t = 1.0F - inOutElastic(progress(ticks - 20.0F, spear.knockbackUseTicks() - 40, spear.knockbackUseTicks()));
            lower = 1.0F - t * t * t;
            returning = progress(ticks, spear.damageUseTicks() - 5, spear.damageUseTicks());
            intensity = 2.0F * ((float) Math.sqrt(1.0F - (sway - 1.0F) * (sway - 1.0F))
                    - (1.0F - (float) Math.sqrt(1.0F - returning * returning)));
            slow = MathHelper.sin(radians(ticks * 19.0F)) * intensity;
            fast = MathHelper.sin(radians(ticks * 30.0F)) * intensity;
        }
    }
}
