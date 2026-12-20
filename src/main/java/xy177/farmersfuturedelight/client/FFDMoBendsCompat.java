package xy177.farmersfuturedelight.client;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Map;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderLivingBase;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.EnumAction;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumHandSide;
import net.minecraft.util.math.MathHelper;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.eventhandler.EventBus;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import xy177.farmersfuturedelight.common.FFDRiptide;
import xy177.farmersfuturedelight.common.item.ItemCrossbow;
import xy177.farmersfuturedelight.common.item.ItemSpyglass;
import xy177.farmersfuturedelight.common.item.ItemTrident;
import xy177.farmersfuturedelight.core.FFDGameplayHooks;

public final class FFDMoBendsCompat {
    private static final Logger LOGGER = LogManager.getLogger("FFD Mo' Bends Compat");
    private static PoseBridge bridge;
    private static boolean failed;
    private static RenderBridge renderBridge;
    private static boolean renderBridgeInitialized;
    private static ModernRender modernRender;
    private static boolean renderingModern;

    private FFDMoBendsCompat() {
    }

    public static boolean finishReplacedRender(RenderLivingEvent.Pre<?> event) {
        if (!Loader.isModLoaded("mobends")) return true;
        RenderBridge compat = getRenderBridge();
        if (compat == null) return false;
        try {
            compat.finish(event);
            return true;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError exception) {
            LOGGER.warn("Unable to complete Mo' Bends entity rendering", exception);
            return false;
        }
    }

    public static boolean beginModernRender(RenderLivingEvent.Pre<?> event) {
        if (!Loader.isModLoaded("mobends")) {
            event.setCanceled(true);
            return true;
        }
        RenderBridge compat = getRenderBridge();
        if (compat == null) return false;
        try {
            if (compat.renderStack != null && !compat.hasPendingRender(event.getEntity())) {
                compat.beforeRender.invoke(compat.handler, event);
            }
            Object bender = compat.getForEntity.invoke(compat.registry, event.getEntity());
            MoBendsModelRig.Pose pose = null;
            if (bender != null && Boolean.TRUE.equals(compat.isAnimated.invoke(bender))) {
                pose = compat.capture(event.getRenderer().getMainModel(), event.getEntity());
            }
            modernRender = new ModernRender(event, compat, pose);
            event.setCanceled(true);
            return true;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError exception) {
            try {
                compat.finish(event);
            } catch (ReflectiveOperationException cleanup) {
                exception.addSuppressed(cleanup);
            }
            LOGGER.warn("Unable to prepare Mo' Bends animation for the modern model", exception);
            return false;
        }
    }

    public static boolean isRenderingModern(EntityLivingBase entity) {
        return renderingModern && modernRender != null && modernRender.event.getEntity() == entity;
    }

    public static void renderModernModel(EntityLivingBase entity, Runnable render) {
        ModernRender context = modernRender;
        renderingModern = context != null;
        try {
            render.run();
        } finally {
            renderingModern = false;
            modernRender = null;
            if (context != null) {
                try {
                    context.compat.finish(context.event);
                } catch (ReflectiveOperationException exception) {
                    throw new IllegalStateException("Unable to finish Mo' Bends entity rendering", exception);
                }
            }
        }
    }

    public static void prepareMobModel(ModelBase model, boolean baby) {
        if (Loader.isModLoaded("mobends")) MoBendsModelRig.install(model, baby, false);
    }

    public static void prepareMobArmorModel(ModelBase model, boolean baby) {
        if (Loader.isModLoaded("mobends")) MoBendsModelRig.install(model, baby, true);
    }

    public static ModelRenderer prepareMobOverlay(ModelBase model, ModelRenderer part, int bone) {
        return MoBendsModelRig.overlay(model, part, bone);
    }

    public static void applyMobBendsPose(ModelBase target, Entity entity) {
        MoBendsModelRig.Pose pose = isRenderingModern((EntityLivingBase) entity) ? modernRender.pose : null;
        MoBendsModelRig.apply(target, pose);
    }

    static MoBendsModelRig.Pose currentMobPose() {
        return renderingModern && modernRender != null ? modernRender.pose : null;
    }

    private static final class ModernRender {
        private final RenderLivingEvent.Pre<?> event;
        private final RenderBridge compat;
        private final MoBendsModelRig.Pose pose;

        private ModernRender(RenderLivingEvent.Pre<?> event, RenderBridge compat, MoBendsModelRig.Pose pose) {
            this.event = event;
            this.compat = compat;
            this.pose = pose;
        }
    }

    public static RenderBridge getRenderBridge() {
        if (!renderBridgeInitialized) {
            renderBridgeInitialized = true;
            try {
                renderBridge = new RenderBridge();
            } catch (ReflectiveOperationException | RuntimeException | LinkageError exception) {
                LOGGER.warn("Unable to initialize Mo' Bends render completion; retaining original renderer", exception);
            }
        }
        return renderBridge;
    }

    public static boolean hasCustomPose(Object data, EntityLivingBase entity) {
        if (!(entity instanceof EntityPlayer)) {
            return false;
        }
        EntityPlayer player = (EntityPlayer) entity;
        return (hasBodyPose(player) || hasItemPose(player)) && getBridge(data) != null;
    }

    public static boolean hasBodyPose(EntityPlayer player) {
        return FFDRiptide.isActive(player)
                || FFDGameplayHooks.hasSwimmingPose(player) && !player.isInWater();
    }

    public static boolean hasItemPose(EntityPlayer player) {
        if (player.isHandActive() && player.getItemInUseCount() > 0) {
            Item active = player.getActiveItemStack().getItem();
            return active instanceof ItemTrident || active instanceof ItemCrossbow
                    || active instanceof ItemSpyglass;
        }
        return isChargedCrossbow(player.getHeldItemMainhand())
                || isChargedCrossbow(player.getHeldItemOffhand());
    }

    public static EnumAction getItemUseAction(ItemStack stack) {
        Item item = stack.getItem();
        return item instanceof ItemTrident || item instanceof ItemCrossbow || item instanceof ItemSpyglass
                ? EnumAction.NONE : stack.getItemUseAction();
    }

    public static void applyPose(Object data, EntityLivingBase entity, float partialTicks) {
        if (!hasCustomPose(data, entity)) {
            return;
        }
        EntityPlayer player = (EntityPlayer) entity;
        try {
            bridge.apply(data, player, partialTicks);
        } catch (ReflectiveOperationException | RuntimeException exception) {
            failed = true;
            LOGGER.warn("Unable to apply Mo' Bends player pose compatibility", exception);
        }
    }

    public static PoseBridge getBridge(Object data) {
        if (failed) {
            return null;
        }
        if (bridge == null) {
            try {
                bridge = new PoseBridge(data.getClass());
            } catch (ReflectiveOperationException | RuntimeException exception) {
                failed = true;
                LOGGER.warn("Unable to initialize Mo' Bends player pose compatibility", exception);
            }
        }
        return bridge;
    }

    public static EnumHandSide poseHand(EntityPlayer player) {
        if (player.isHandActive() && player.getItemInUseCount() > 0) {
            return player.getActiveHand() == EnumHand.MAIN_HAND
                    ? player.getPrimaryHand() : player.getPrimaryHand().opposite();
        }
        return isChargedCrossbow(player.getHeldItemMainhand())
                ? player.getPrimaryHand() : player.getPrimaryHand().opposite();
    }

    public static int getElytraFlyingTicks(EntityLivingBase entity) {
        return FFDGameplayHooks.shouldUseElytraPose(entity) ? entity.getTicksElytraFlying() : 0;
    }

    public static boolean hasMutatedModel(ModelBiped model) {
        return isBendsPart(model.bipedBody);
    }

    public static boolean isBendsPart(ModelRenderer part) {
        for (Class<?> type = part == null ? null : part.getClass();
                type != null && type != ModelRenderer.class; type = type.getSuperclass()) {
            if ("goblinbob.mobends.core.client.model.ModelPart".equals(type.getName())) {
                return true;
            }
        }
        return false;
    }

    public static boolean hasMutatedPlayerModel(AbstractClientPlayer player) {
        Render<?> renderer = Minecraft.getMinecraft().getRenderManager().getEntityRenderObject(player);
        if (!(renderer instanceof RenderLivingBase)) {
            return false;
        }
        Object model = ((RenderLivingBase<?>) renderer).getMainModel();
        return model instanceof ModelBiped && hasMutatedModel((ModelBiped) model);
    }

    public static boolean isChargedCrossbow(ItemStack stack) {
        return !stack.isEmpty() && stack.getItem() instanceof ItemCrossbow
                && ItemCrossbow.isCharged(stack);
    }

    private static final class RenderBridge {
        private final Object handler;
        private final Method afterRender;
        private final Method beforeRender;
        private final Field renderStack;
        private final Field renderEntity;
        private final Object registry;
        private final Method getForEntity;
        private final Method isAnimated;
        private final MoBendsModelRig.Api modelApi;

        private RenderBridge() throws ReflectiveOperationException {
            Class<?> type = Class.forName("goblinbob.mobends.core.client.event.EntityRenderHandler");
            Field listeners = EventBus.class.getDeclaredField("listeners");
            listeners.setAccessible(true);
            Map<?, ?> registered = (Map<?, ?>) listeners.get(MinecraftForge.EVENT_BUS);
            handler = registered.keySet().stream().filter(type::isInstance).findFirst()
                    .orElseThrow(() -> new IllegalStateException("Mo' Bends render listener is not registered"));
            beforeRender = type.getMethod("beforeLivingRender", RenderLivingEvent.Pre.class);
            afterRender = type.getMethod("afterLivingRender", RenderLivingEvent.Post.class);
            Field stack;
            Field renderedEntity;
            try {
                stack = type.getDeclaredField("renders");
                stack.setAccessible(true);
                renderedEntity = Class.forName(type.getName() + "$Render").getDeclaredField("entity");
                renderedEntity.setAccessible(true);
            } catch (NoSuchFieldException legacyVersion) {
                stack = null;
                renderedEntity = null;
            }
            renderStack = stack;
            renderEntity = renderedEntity;
            Class<?> registryType = Class.forName("goblinbob.mobends.core.bender.EntityBenderRegistry");
            registry = registryType.getField("instance").get(null);
            getForEntity = registryType.getMethod("getForEntity", EntityLivingBase.class);
            isAnimated = Class.forName("goblinbob.mobends.core.bender.EntityBender").getMethod("isAnimated");
            modelApi = new MoBendsModelRig.Api(renderStack != null);
        }

        public MoBendsModelRig.Pose capture(ModelBase model, EntityLivingBase entity)
                throws ReflectiveOperationException {
            return modelApi.capture(model, entity);
        }

        public void finish(RenderLivingEvent.Pre<?> event) throws ReflectiveOperationException {
            if (renderStack != null && !hasPendingRender(event.getEntity())) return;
            afterRender.invoke(handler, new RenderLivingEvent.Post<>(event.getEntity(), event.getRenderer(),
                    event.getPartialRenderTick(), event.getX(), event.getY(), event.getZ()));
        }

        public boolean hasPendingRender(EntityLivingBase entity) throws IllegalAccessException {
            for (Object render : (Iterable<?>) renderStack.get(handler)) {
                if (renderEntity.get(render) == entity) return true;
            }
            return false;
        }
    }

    private static final class PoseBridge {
        private final ModelBiped pose = new ModelBiped(0.0F);
        private final Field[] parts;
        private final Field rotation;
        private final Field rightItem;
        private final Field leftItem;
        private final Field[] offsets;
        private final Field[] orientations;
        private final Method identity;
        private final Method orientX;
        private final Method rotateY;
        private final Method rotateZ;
        private final Method setSmoothness;
        private final Method smoothOrientX;
        private final Method smoothRotateY;
        private final Method smoothRotateZ;
        private final Method orientZero;
        private final Method zeroOffset;

        private PoseBridge(Class<?> dataType) throws ReflectiveOperationException {
            String[] names = {"head", "body", "rightArm", "leftArm", "rightLeg", "leftLeg",
                    "rightForeArm", "leftForeArm", "rightForeLeg", "leftForeLeg"};
            parts = new Field[names.length];
            for (int index = 0; index < names.length; index++) {
                parts[index] = dataType.getField(names[index]);
            }
            rotation = parts[0].getType().getField("rotation");
            Class<?> orientationType = rotation.getType();
            identity = orientationType.getMethod("identity");
            orientX = orientationType.getMethod("orientInstantX", float.class);
            rotateY = orientationType.getMethod("rotateInstantY", float.class);
            rotateZ = orientationType.getMethod("rotateInstantZ", float.class);
            setSmoothness = orientationType.getMethod("setSmoothness", float.class);
            smoothOrientX = orientationType.getMethod("orientX", float.class);
            smoothRotateY = orientationType.getMethod("rotateY", float.class);
            smoothRotateZ = orientationType.getMethod("rotateZ", float.class);
            orientZero = orientationType.getMethod("orientZero");
            rightItem = dataType.getField("renderRightItemRotation");
            leftItem = dataType.getField("renderLeftItemRotation");
            offsets = new Field[] {dataType.getField("globalOffset"), dataType.getField("localOffset")};
            orientations = new Field[] {dataType.getField("renderRotation"), dataType.getField("centerRotation")};
            zeroOffset = offsets[0].getType().getMethod("set", float.class, float.class, float.class);
        }

        public void apply(Object data, EntityPlayer player, float partialTicks)
                throws ReflectiveOperationException {
            pose.isRiding = player.isRiding() && player.getRidingEntity().shouldRiderSit();
            pose.isSneak = FFDGameplayHooks.shouldUseCrouchingModelPose(player.isSneaking(), player);
            pose.swingProgress = player.getSwingProgress(partialTicks);
            float amount = player.prevLimbSwingAmount
                    + (player.limbSwingAmount - player.prevLimbSwingAmount) * partialTicks;
            float swing = player.limbSwing - player.limbSwingAmount * (1.0F - partialTicks);
            float pitch = player.prevRotationPitch
                    + (player.rotationPitch - player.prevRotationPitch) * partialTicks;
            float yaw = MathHelper.wrapDegrees(player.rotationYawHead - player.renderYawOffset);
            pose.setRotationAngles(swing, amount, player.ticksExisted + partialTicks,
                    yaw, pitch, 0.0625F, player);
            if (hasBodyPose(player)) {
                ModelRenderer[] sources = {pose.bipedHead, pose.bipedBody, pose.bipedRightArm,
                        pose.bipedLeftArm, pose.bipedRightLeg, pose.bipedLeftLeg};
                for (int index = 0; index < sources.length; index++) {
                    copy(data, index, sources[index]);
                }
                for (int index = sources.length; index < parts.length; index++) {
                    identity.invoke(rotation.get(parts[index].get(data)));
                }
                for (Field offset : offsets) {
                    zeroOffset.invoke(offset.get(data), 0.0F, 0.0F, 0.0F);
                }
                for (Field orientation : orientations) {
                    identity.invoke(orientation.get(data));
                }
                identity.invoke(rightItem.get(data));
                identity.invoke(leftItem.get(data));
                return;
            }
            Item active = player.isHandActive() ? player.getActiveItemStack().getItem() : null;
            boolean trident = active instanceof ItemTrident;
            boolean crossbow = active != null ? active instanceof ItemCrossbow
                    : isChargedCrossbow(player.getHeldItemMainhand())
                    || isChargedCrossbow(player.getHeldItemOffhand());
            EnumHandSide side = poseHand(player);
            if (crossbow || side == EnumHandSide.RIGHT) {
                copy(data, 2, pose.bipedRightArm, trident);
                reset(rotation.get(parts[6].get(data)), trident);
                reset(rightItem.get(data), trident);
            }
            if (crossbow || side == EnumHandSide.LEFT) {
                copy(data, 3, pose.bipedLeftArm, trident);
                reset(rotation.get(parts[7].get(data)), trident);
                reset(leftItem.get(data), trident);
            }
        }

        public void copy(Object data, int index, ModelRenderer source)
                throws ReflectiveOperationException {
            copy(data, index, source, false);
        }

        public void copy(Object data, int index, ModelRenderer source, boolean smooth)
                throws ReflectiveOperationException {
            Object target = rotation.get(parts[index].get(data));
            if (smooth) {
                setSmoothness.invoke(target, 0.4F);
            }
            float degrees = 180.0F / (float) Math.PI;
            (smooth ? smoothOrientX : orientX).invoke(target, source.rotateAngleX * degrees);
            (smooth ? smoothRotateY : rotateY).invoke(target, source.rotateAngleY * degrees);
            (smooth ? smoothRotateZ : rotateZ).invoke(target, source.rotateAngleZ * degrees);
        }

        public void reset(Object target, boolean smooth) throws ReflectiveOperationException {
            if (smooth) {
                setSmoothness.invoke(target, 0.4F);
                orientZero.invoke(target);
            } else {
                identity.invoke(target);
            }
        }
    }
}
