package xy177.farmersfuturedelight.client;

import java.lang.reflect.Method;
import java.util.Map;
import java.util.WeakHashMap;

import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.RenderPlayer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.MobEffects;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumHandSide;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.MovementInput;
import net.minecraftforge.client.event.InputUpdateEvent;

import xy177.farmersfuturedelight.common.FFDRiptide;
import xy177.farmersfuturedelight.common.compat.FFDWingsCompat;
import xy177.farmersfuturedelight.common.enchantment.EnchantmentSwiftSneak;
import xy177.farmersfuturedelight.common.item.ItemCrossbow;
import xy177.farmersfuturedelight.common.registry.FFDItems;
import xy177.farmersfuturedelight.core.FFDGameplayHooks;

public final class FFDClientSwimmingHooks {
    private static final Map<EntityPlayer, AnimationState> ANIMATIONS = new WeakHashMap<>();
    private static final Map<EntityPlayer, CameraState> CAMERAS = new WeakHashMap<>();
    private static final Map<EntityPlayerSP, InputState> INPUTS = new WeakHashMap<>();
    private static final ThreadLocal<Integer> SUPPRESSED_MODELS =
            ThreadLocal.withInitial(() -> Integer.valueOf(0));

    private FFDClientSwimmingHooks() {
    }

    public static boolean isHeadspaceFree(EntityPlayerSP player, BlockPos column) {
        AxisAlignedBB bounds = player.getEntityBoundingBox();
        AxisAlignedBB space = new AxisAlignedBB(column.getX(), bounds.minY, column.getZ(),
                column.getX() + 1, bounds.maxY, column.getZ() + 1).shrink(1.0E-7D);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int y = MathHelper.floor(space.minY); y <= MathHelper.floor(space.maxY); y++) {
            pos.setPos(column.getX(), y, column.getZ());
            IBlockState state = player.world.getBlockState(pos);
            if (state.causesSuffocation()) {
                AxisAlignedBB collision = state.getCollisionBoundingBox(player.world, pos);
                if (collision != null && collision.offset(pos).intersects(space)) return false;
            }
        }
        return true;
    }

    public static void updateSwimmingInput(InputUpdateEvent event) {
        if (!(event.getEntityPlayer() instanceof EntityPlayerSP)) return;
        EntityPlayerSP player = (EntityPlayerSP) event.getEntityPlayer();
        MovementInput input = event.getMovementInput();
        boolean modernMovement = FFDGameplayHooks.isSwimmingSystemEnabled();
        if (modernMovement && FFDGameplayHooks.isSwimming(player)) {
            if (input.sneak) {
                input.moveStrafe /= 0.3F;
                input.moveForward /= 0.3F;
            }
            return;
        }
        if (player.capabilities.isFlying) return;
        boolean forcedLowPose = modernMovement && (player.height == 1.5F
                || FFDGameplayHooks.hasSwimmingPose(player) && !player.isInWater());
        if (!input.sneak && !forcedLowPose) return;
        float multiplier = EnchantmentSwiftSneak.sneakingSpeed(player);
        if (input.sneak) multiplier /= 0.3F;
        input.moveStrafe *= multiplier;
        input.moveForward *= multiplier;
    }

    public static void updateLocalPlayer(EntityPlayerSP player) {
        if (!FFDGameplayHooks.isSwimmingSystemEnabled() || player == null) {
            return;
        }
        InputState state = INPUTS.computeIfAbsent(player, key -> new InputState());
        if (state.sprintTimer > 0) {
            state.sprintTimer--;
        }
        boolean movingForward = player.movementInput.moveForward >= 0.8F;
        boolean canSwim = player.isInWater()
                && player.isInsideOfMaterial(net.minecraft.block.material.Material.WATER)
                && !player.capabilities.isFlying && !player.isRiding();
        boolean canSprint = player.getFoodStats().getFoodLevel() > 6
                || player.capabilities.allowFlying;
        canSprint = canSprint && !SpearClientEffects.isSlowedByItemUse(player)
                && !player.isPotionActive(MobEffects.BLINDNESS)
                && !player.movementInput.sneak;
        boolean startedMoving = movingForward && !state.wasMovingForward;

        if (canSwim && canSprint && startedMoving) {
            if (state.sprintTimer > 0) {
                state.swimSprinting = true;
            } else {
                state.sprintTimer = 7;
            }
        }
        if (canSwim && canSprint && movingForward
                && FFDClientOptions.effectiveKeyState(Minecraft.getMinecraft().gameSettings.keyBindSprint)) {
            state.swimSprinting = true;
        }
        if (canSwim && player.isSprinting() && movingForward) {
            state.swimSprinting = true;
        }
        if (!player.isInWater() || !movingForward || !canSprint) {
            state.swimSprinting = false;
        }
        if (state.swimSprinting) {
            player.setSprinting(true);
        }
        FFDGameplayHooks.updateSwimmingState(player);
        if (FFDGameplayHooks.isSwimming(player) && player.movementInput.sneak
                && !player.capabilities.isFlying) {
            player.motionY -= 0.04D * player.getEntityAttribute(
                    EntityLivingBase.SWIM_SPEED).getAttributeValue();
        }
        if (FFDGameplayHooks.isSwimming(player)) {
            player.cameraYaw += (0.0F - player.cameraYaw) * 0.4F;
        }
        state.wasMovingForward = movingForward;
    }

    public static void applyModelPose(ModelBiped model, float limbSwing, float limbSwingAmount,
                                      float ageInTicks, Entity entity) {
        if (!(entity instanceof EntityPlayer) || SUPPRESSED_MODELS.get().intValue() > 0
                || FFDMoBendsCompat.hasMutatedModel(model)) {
            return;
        }
        EntityPlayer player = (EntityPlayer) entity;
        applyTridentPose(model, limbSwing, limbSwingAmount, ageInTicks, player);
        if (FFDGameplayHooks.isSwimmingSystemEnabled()) {
            float partialTicks = MathHelper.clamp(ageInTicks - player.ticksExisted, 0.0F, 1.0F);
            float animation = getSwimAnimation(player, partialTicks);
            if (animation > 0.0F) {
                model.bipedHead.rotateAngleX = rotLerp(animation, model.bipedHead.rotateAngleX,
                        -(float) Math.PI / 4.0F);
                if (!player.isHandActive()) {
                    applySwimmingArms(model, player, limbSwing, animation);
                }

                model.bipedLeftLeg.rotateAngleX = lerp(animation, model.bipedLeftLeg.rotateAngleX,
                        0.3F * MathHelper.cos(limbSwing * 0.33333334F + (float) Math.PI));
                model.bipedRightLeg.rotateAngleX = lerp(animation, model.bipedRightLeg.rotateAngleX,
                        0.3F * MathHelper.cos(limbSwing * 0.33333334F));
                ModelBiped.copyModelAngles(model.bipedHead, model.bipedHeadwear);
            }
        }
        applyCrossbowPose(model, player);
        applySpyglassPose(model, player);
    }

    public static void updateQuarkEmotes(Entity entity, ModelBiped model) {
        AnimationState animation = ANIMATIONS.get(entity);
        try {
            boolean preserveArmRoll = entity instanceof AbstractClientPlayer && animation != null
                    && (animation.previous > 0.0F || animation.current > 0.0F)
                    && FFDGameplayHooks.isSwimmingSystemEnabled() && SUPPRESSED_MODELS.get().intValue() == 0
                    && !FFDMoBendsCompat.hasMutatedModel(model)
                    && QuarkEmotes.GET_EMOTE.invoke(null, entity) == null;
            ModelBiped playerModel = null;
            if (preserveArmRoll) {
                RenderPlayer renderer = Minecraft.getMinecraft().getRenderManager().getSkinMap()
                        .get(((AbstractClientPlayer) entity).getSkinType());
                if (renderer != null && renderer.getMainModel() != model
                        && !FFDMoBendsCompat.hasMutatedModel(renderer.getMainModel())) {
                    playerModel = renderer.getMainModel();
                }
            }
            float leftRoll = model.bipedLeftArm.rotateAngleZ;
            float rightRoll = model.bipedRightArm.rotateAngleZ;
            float playerLeftRoll = playerModel == null ? 0.0F : playerModel.bipedLeftArm.rotateAngleZ;
            float playerRightRoll = playerModel == null ? 0.0F : playerModel.bipedRightArm.rotateAngleZ;
            QuarkEmotes.UPDATE.invoke(null, entity);
            if (preserveArmRoll) {
                model.bipedLeftArm.rotateAngleZ = leftRoll;
                model.bipedRightArm.rotateAngleZ = rightRoll;
            }
            if (playerModel != null) {
                playerModel.bipedLeftArm.rotateAngleZ = playerLeftRoll;
                playerModel.bipedRightArm.rotateAngleZ = playerRightRoll;
            }
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException("Unable to update Quark player emotes", exception);
        }
    }

    public static void applySwimmingArms(ModelBiped model, EntityPlayer player, float limbSwing,
                                           float animation) {
        float cycle = limbSwing % 26.0F;
        if (cycle < 0.0F) {
            cycle += 26.0F;
        }
        EnumHandSide activeSide = activeSwingingSide(player);
        float rightAnimation = activeSide == EnumHandSide.RIGHT && model.swingProgress > 0.0F
                ? 0.0F : animation;
        float leftAnimation = activeSide == EnumHandSide.LEFT && model.swingProgress > 0.0F
                ? 0.0F : animation;
        float pitch = 0.0F;
        float roll = 0.0F;
        if (cycle < 14.0F) {
            roll = 1.8707964F * armAngle(cycle) / armAngle(14.0F);
        } else if (cycle < 22.0F) {
            float progress = (cycle - 14.0F) / 8.0F;
            pitch = (float) Math.PI / 2.0F * progress;
            roll = 1.8707964F * (1.0F - progress);
        } else {
            pitch = (float) Math.PI / 2.0F * (1.0F - (cycle - 22.0F) / 4.0F);
        }
        ModelRenderer left = model.bipedLeftArm;
        left.rotateAngleX = rotLerp(leftAnimation, left.rotateAngleX, pitch);
        left.rotateAngleY = rotLerp(leftAnimation, left.rotateAngleY, (float) Math.PI);
        left.rotateAngleZ = rotLerp(leftAnimation, left.rotateAngleZ, (float) Math.PI + roll);
        ModelRenderer right = model.bipedRightArm;
        right.rotateAngleX = lerp(rightAnimation, right.rotateAngleX, pitch);
        right.rotateAngleY = lerp(rightAnimation, right.rotateAngleY, (float) Math.PI);
        right.rotateAngleZ = lerp(rightAnimation, right.rotateAngleZ, (float) Math.PI - roll);
    }

    public static void applyCrossbowPose(ModelBiped model, EntityPlayer player) {
        ItemStack activeStack = player.isHandActive() ? player.getActiveItemStack() : ItemStack.EMPTY;
        if (!activeStack.isEmpty() && activeStack.getItem() != FFDItems.CROSSBOW) {
            return;
        }
        if (!activeStack.isEmpty() && activeStack.getItem() == FFDItems.CROSSBOW) {
            boolean holdingRight = activeHandSide(player) == EnumHandSide.RIGHT;
            if (ItemCrossbow.isCharged(activeStack)) {
                applyCrossbowHold(model, holdingRight);
            } else {
                applyCrossbowCharge(model, holdingRight,
                        ItemCrossbow.getChargeDuration(activeStack),
                        FFDItems.CROSSBOW.getMaxItemUseDuration(activeStack)
                                - player.getItemInUseCount());
            }
            return;
        }
        ItemStack mainHand = player.getHeldItem(EnumHand.MAIN_HAND);
        if (!mainHand.isEmpty() && mainHand.getItem() == FFDItems.CROSSBOW
                && ItemCrossbow.isCharged(mainHand)) {
            applyCrossbowHold(model, player.getPrimaryHand() == EnumHandSide.RIGHT);
            return;
        }
        ItemStack offHand = player.getHeldItem(EnumHand.OFF_HAND);
        if (!offHand.isEmpty() && offHand.getItem() == FFDItems.CROSSBOW
                && ItemCrossbow.isCharged(offHand)) {
            applyCrossbowHold(model, player.getPrimaryHand() != EnumHandSide.RIGHT);
        }
    }

    public static void applyCrossbowHold(ModelBiped model, boolean holdingRight) {
        ModelRenderer holdingArm = holdingRight ? model.bipedRightArm : model.bipedLeftArm;
        ModelRenderer shootingArm = holdingRight ? model.bipedLeftArm : model.bipedRightArm;
        holdingArm.rotateAngleY = (holdingRight ? -0.3F : 0.3F) + model.bipedHead.rotateAngleY;
        shootingArm.rotateAngleY = (holdingRight ? 0.6F : -0.6F)
                + model.bipedHead.rotateAngleY;
        holdingArm.rotateAngleX = -(float) Math.PI / 2.0F
                + model.bipedHead.rotateAngleX + 0.1F;
        shootingArm.rotateAngleX = -1.5F + model.bipedHead.rotateAngleX;
    }

    public static void applyCrossbowCharge(ModelBiped model, boolean holdingRight,
                                            int chargeDuration, int elapsed) {
        ModelRenderer holdingArm = holdingRight ? model.bipedRightArm : model.bipedLeftArm;
        ModelRenderer pullingArm = holdingRight ? model.bipedLeftArm : model.bipedRightArm;
        holdingArm.rotateAngleY = holdingRight ? -0.8F : 0.8F;
        pullingArm.rotateAngleX = -0.97079635F;
        holdingArm.rotateAngleX = -0.97079635F;
        float progress = MathHelper.clamp((float) elapsed / chargeDuration, 0.0F, 1.0F);
        pullingArm.rotateAngleY = MathHelper.clamp(0.4F + 0.45F * progress, 0.4F, 0.85F)
                * (holdingRight ? 1.0F : -1.0F);
        pullingArm.rotateAngleX += (-1.5707964F - pullingArm.rotateAngleX) * progress;
    }

    public static EnumHandSide activeHandSide(EntityPlayer player) {
        return player.getActiveHand() == EnumHand.MAIN_HAND
                ? player.getPrimaryHand() : player.getPrimaryHand().opposite();
    }

    public static void applySpyglassPose(ModelBiped model, EntityPlayer player) {
        if (!player.isHandActive() || player.getItemInUseCount() <= 0
                || player.getActiveItemStack().isEmpty()
                || player.getActiveItemStack().getItem() != FFDItems.SPYGLASS) {
            return;
        }
        EnumHandSide activeSide = player.getActiveHand() == EnumHand.MAIN_HAND
                ? player.getPrimaryHand() : player.getPrimaryHand().opposite();
        ModelRenderer arm = activeSide == EnumHandSide.RIGHT
                ? model.bipedRightArm : model.bipedLeftArm;
        float crouch = player.isSneaking() ? 0.2617994F : 0.0F;
        arm.rotateAngleX = MathHelper.clamp(model.bipedHead.rotateAngleX - 1.9198622F - crouch,
                -2.4F, 3.3F);
        if (model.isSneak) {
            arm.rotateAngleX += 0.4F;
        }
        arm.rotateAngleY = model.bipedHead.rotateAngleY
                + (activeSide == EnumHandSide.RIGHT ? -0.2617994F : 0.2617994F);
        arm.rotateAngleZ = 0.0F;
    }

    public static void applyTridentPose(ModelBiped model, float limbSwing,
                                         float limbSwingAmount, float ageInTicks,
                                         EntityPlayer player) {
        if (!player.isHandActive() || player.getItemInUseCount() <= 0
                || player.getActiveItemStack().isEmpty()
                || player.getActiveItemStack().getItem() != FFDItems.TRIDENT) {
            return;
        }
        float speed = 1.0F;
        if (player.getTicksElytraFlying() > 4) {
            speed = (float) (player.motionX * player.motionX + player.motionY * player.motionY
                    + player.motionZ * player.motionZ) / 0.2F;
            speed = speed * speed * speed;
            speed = Math.max(speed, 1.0F);
        }
        float rightX = MathHelper.cos(limbSwing * 0.6662F + (float) Math.PI)
                * limbSwingAmount / speed;
        float leftX = MathHelper.cos(limbSwing * 0.6662F) * limbSwingAmount / speed;
        if (model.isRiding) {
            rightX -= 0.62831855F;
            leftX -= 0.62831855F;
        }
        EnumHandSide activeSide = player.getActiveHand() == EnumHand.MAIN_HAND
                ? player.getPrimaryHand() : player.getPrimaryHand().opposite();
        if (activeSide == EnumHandSide.RIGHT) {
            rightX = rightX * 0.5F - (float) Math.PI;
        } else {
            leftX = leftX * 0.5F - (float) Math.PI;
        }
        if (model.isSneak) {
            rightX += 0.4F;
            leftX += 0.4F;
        }
        float idleX = MathHelper.sin(ageInTicks * 0.067F) * 0.05F;
        float idleZ = MathHelper.cos(ageInTicks * 0.09F) * 0.05F + 0.05F;
        model.bipedRightArm.rotateAngleX = rightX + idleX;
        model.bipedRightArm.rotateAngleY = 0.0F;
        model.bipedRightArm.rotateAngleZ = idleZ;
        model.bipedLeftArm.rotateAngleX = leftX - idleX;
        model.bipedLeftArm.rotateAngleY = 0.0F;
        model.bipedLeftArm.rotateAngleZ = -idleZ;
    }

    public static void applyPlayerRotations(AbstractClientPlayer player, float partialTicks) {
        if (player == null
                || FFDGameplayHooks.shouldUseElytraPose(player)
                || FFDMoBendsCompat.hasMutatedPlayerModel(player)
                && !FFDMoBendsCompat.hasBodyPose(player)) {
            return;
        }
        if (FFDRiptide.isActive(player)) {
            GlStateManager.rotate(-90.0F - player.rotationPitch, 1.0F, 0.0F, 0.0F);
            GlStateManager.rotate((player.ticksExisted + partialTicks) * -75.0F,
                    0.0F, 1.0F, 0.0F);
            return;
        }
        if (!FFDGameplayHooks.isSwimmingSystemEnabled()) {
            return;
        }
        float animation = getSwimAnimation(player, partialTicks);
        if (animation <= 0.0F) {
            return;
        }
        float pitch = lerp(partialTicks, player.prevRotationPitch, player.rotationPitch);
        float target = player.isInWater() ? -90.0F - pitch : -90.0F;
        GlStateManager.rotate(lerp(animation, 0.0F, target), 1.0F, 0.0F, 0.0F);
        if (FFDGameplayHooks.hasSwimmingPose(player)) {
            GlStateManager.translate(0.0F, -1.0F, 0.3F);
        }
    }

    public static float smoothCameraEyeHeight(Entity entity, float eyeHeight, float partialTicks) {
        if (!FFDGameplayHooks.isSwimmingSystemEnabled() || !(entity instanceof EntityPlayer)) {
            return eyeHeight;
        }
        EntityPlayer player = (EntityPlayer) entity;
        if (FFDWingsCompat.hasFlightPose(player)) {
            CAMERAS.remove(player);
            return eyeHeight;
        }
        CameraState state = CAMERAS.computeIfAbsent(player,
                key -> new CameraState(player.ticksExisted, eyeHeight));
        int elapsed = Math.max(0, player.ticksExisted - state.lastTick);
        if (elapsed > 20) {
            state.previous = eyeHeight;
            state.current = eyeHeight;
        } else {
            for (int tick = 0; tick < elapsed; tick++) {
                state.previous = state.current;
                state.current += (eyeHeight - state.current) * 0.5F;
            }
        }
        state.lastTick = player.ticksExisted;
        return lerp(MathHelper.clamp(partialTicks, 0.0F, 1.0F),
                state.previous, state.current);
    }

    public static void beginFirstPersonArm() {
        SUPPRESSED_MODELS.set(Integer.valueOf(SUPPRESSED_MODELS.get().intValue() + 1));
    }

    public static void endFirstPersonArm() {
        SUPPRESSED_MODELS.set(Integer.valueOf(Math.max(0,
                SUPPRESSED_MODELS.get().intValue() - 1)));
    }

    public static float getSwimAnimation(EntityPlayer player, float partialTicks) {
        if (FFDWingsCompat.hasFlightPose(player)) {
            ANIMATIONS.remove(player);
            return 0.0F;
        }
        AnimationState state = ANIMATIONS.computeIfAbsent(player,
                key -> new AnimationState(player.ticksExisted));
        int elapsed = Math.max(0, player.ticksExisted - state.lastTick);
        if (elapsed > 0) {
            boolean swimming = FFDGameplayHooks.hasSwimmingPose(player);
            for (int tick = 0; tick < Math.min(elapsed, 20); tick++) {
                state.previous = state.current;
                state.current = swimming ? Math.min(1.0F, state.current + 0.09F)
                        : Math.max(0.0F, state.current - 0.09F);
            }
            if (elapsed > 20) {
                state.previous = swimming ? 1.0F : 0.0F;
                state.current = state.previous;
            }
            state.lastTick = player.ticksExisted;
        }
        return lerp(partialTicks, state.previous, state.current);
    }

    public static EnumHandSide activeSwingingSide(EntityPlayer player) {
        EnumHandSide side = player.getPrimaryHand();
        return player.swingingHand == EnumHand.MAIN_HAND ? side : side.opposite();
    }

    public static float armAngle(float value) {
        return -65.0F * value + value * value;
    }

    public static float rotLerp(float amount, float current, float target) {
        float delta = (target - current) % ((float) Math.PI * 2.0F);
        if (delta < -(float) Math.PI) {
            delta += (float) Math.PI * 2.0F;
        }
        if (delta >= (float) Math.PI) {
            delta -= (float) Math.PI * 2.0F;
        }
        return current + amount * delta;
    }

    public static float lerp(float amount, float start, float end) {
        return start + amount * (end - start);
    }

    private static final class AnimationState {
        private int lastTick;
        private float previous;
        private float current;

        private AnimationState(int lastTick) {
            this.lastTick = lastTick;
        }
    }

    private static final class QuarkEmotes {
        private static final Method UPDATE = find("vazkii.quark.base.asm.ASMHooks", "updateEmotes", Entity.class);
        private static final Method GET_EMOTE = find("vazkii.quark.vanity.client.emotes.EmoteHandler",
                "getPlayerEmote", EntityPlayer.class);

        public static Method find(String owner, String method, Class<?> parameter) {
            try {
                return Class.forName(owner).getMethod(method, parameter);
            } catch (ReflectiveOperationException exception) {
                throw new IllegalStateException("Missing Quark emote method " + method, exception);
            }
        }
    }

    private static final class InputState {
        private int sprintTimer;
        private boolean wasMovingForward;
        private boolean swimSprinting;
    }

    private static final class CameraState {
        private int lastTick;
        private float previous;
        private float current;

        private CameraState(int lastTick, float eyeHeight) {
            this.lastTick = lastTick;
            this.previous = eyeHeight;
            this.current = eyeHeight;
        }
    }
}
