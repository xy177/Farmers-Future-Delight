package xy177.farmersfuturedelight.client.render;

import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLeashKnot;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityBoat;
import net.minecraft.entity.passive.EntityVillager;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.EnumHandSide;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.EnumSkyBlock;
import org.lwjgl.opengl.GL11;
import xy177.farmersfuturedelight.common.FFDConfig;
import xy177.farmersfuturedelight.common.FFDRiptide;
import xy177.farmersfuturedelight.common.entity.EntityHappyGhast;
import xy177.farmersfuturedelight.common.entity.EntityWanderingTrader;
import xy177.farmersfuturedelight.common.entity.FFDBoatLeashes;
import xy177.farmersfuturedelight.common.entity.FFDLeashes;
import xy177.farmersfuturedelight.core.FFDGameplayHooks;

import javax.annotation.Nullable;
import java.util.function.BooleanSupplier;

public final class RenderFFDLeash {
    private static final float RADIANS = 0.017453292F;
    private static final float WIDTH = 0.05F;
    private static final int STEPS = 24;
    private static volatile BooleanSupplier batchCompatibility;

    private RenderFFDLeash() {
    }

    public static void setBatchCompatibility(@Nullable BooleanSupplier compatible) {
        batchCompatibility = compatible;
    }

    public static void renderBoat(EntityBoat boat, double x, double y, double z, float yaw, float partial,
                                  boolean outlines) {
        Entity holder = FFDBoatLeashes.getHolder(boat);
        if (!outlines && holder != null) render(boat, holder, x, y, z, yaw, partial);
    }

    public static boolean renderLiving(EntityLiving mob, double x, double y, double z, float yaw, float partial) {
        if (!FFDConfig.modernLeashRendering) return false;
        Entity holder = mob.getLeashHolder();
        if (holder != null) render(mob, holder, x, y, z, yaw, partial);
        return true;
    }

    static void render(Entity source, Entity holder, double x, double y, double z, float yaw, float partial) {
        boolean quad = FFDLeashes.usesQuadLeash(source, holder);
        Vec3d sourcePosition = position(source, partial);
        Vec3d holderPosition = position(holder, partial);
        int startLight = light(source, partial);
        int endLight = light(holder, partial);
        BooleanSupplier compatible = batchCompatibility;
        boolean batch = compatible == null || compatible.getAsBoolean();
        Tessellator tessellator = Tessellator.getInstance();
        BufferBuilder owned = null;
        GlStateManager.disableTexture2D();
        RenderHelper.disableStandardItemLighting();
        GlStateManager.disableCull();
        try {
            if (quad) {
                for (int point = 0; point < 4; point++) {
                    Vec3d start = FFDLeashes.rotateAttachment(FFDLeashes.boatLeashOffset((EntityBoat) source, point),
                            -yaw * RADIANS);
                    Vec3d end = FFDLeashes.rotateAttachment(FFDLeashes.ghastLeashOffset((EntityHappyGhast) holder, point),
                            -bodyYaw(holder, partial) * RADIANS);
                    Vec3d delta = holderPosition.add(end).subtract(sourcePosition).subtract(start);
                    if (batch && point == 0) owned = begin(tessellator);
                    drawStrips(tessellator, owned, point == 3, x, y, z, start, delta, startLight, endLight, false);
                }
            } else {
                Vec3d start = sourceOffset(source, yaw, partial);
                Vec3d delta = holderPosition.add(holdOffset(holder, partial)).subtract(sourcePosition).subtract(start);
                if (batch) owned = begin(tessellator);
                drawStrips(tessellator, owned, true, x, y, z, start, delta, startLight, endLight, true);
            }
            if (owned != null) {
                tessellator.draw();
                owned = null;
            }
        } finally {
            try {
                if (owned != null) discard(owned);
            } finally {
                GlStateManager.enableCull();
                RenderHelper.enableStandardItemLighting();
                GlStateManager.enableTexture2D();
            }
        }
    }

    private static BufferBuilder begin(Tessellator tessellator) {
        BufferBuilder buffer = tessellator.getBuffer();
        buffer.begin(GL11.GL_TRIANGLE_STRIP, DefaultVertexFormats.PARTICLE_POSITION_TEX_COLOR_LMAP);
        return buffer;
    }

    private static void discard(BufferBuilder buffer) {
        try {
            buffer.finishDrawing();
        } catch (IllegalStateException alreadyFinished) {
        }
        buffer.reset();
    }

    public static Vec3d sourceOffset(Entity source, float yaw, float partial) {
        if (source instanceof EntityBoat) {
            return FFDLeashes.rotateAttachment(new Vec3d(0.0D, 0.88F * source.height, 0.64F * source.width),
                    -yaw * RADIANS);
        }
        if (source instanceof EntityHappyGhast) return Vec3d.ZERO;
        return FFDLeashAttachments.mobOffset((EntityLiving) source, partial).rotateYaw(-bodyYaw(source, partial) * RADIANS);
    }

    public static void draw(double x, double y, double z, Vec3d start, Vec3d delta, int startLight, int endLight,
                             boolean slack) {
        drawStrips(Tessellator.getInstance(), null, true, x, y, z, start, delta, startLight, endLight, slack);
    }

    private static void drawStrips(Tessellator tessellator, @Nullable BufferBuilder batch, boolean last,
                                   double x, double y, double z, Vec3d start, Vec3d delta,
                                   int startLight, int endLight, boolean slack) {
        double horizontal = Math.sqrt(delta.x * delta.x + delta.z * delta.z);
        double edgeX = horizontal < 1.0E-6D ? WIDTH / 2 : delta.z * WIDTH / (2 * horizontal);
        double edgeZ = horizontal < 1.0E-6D ? 0.0D : delta.x * WIDTH / (2 * horizontal);
        for (int strip = 0; strip < 2; strip++) {
            BufferBuilder buffer = batch == null ? begin(tessellator) : batch;
            for (int step = 0; step <= STEPS; step++) {
                int index = strip == 0 ? step : STEPS - step;
                float t = (float) index / STEPS;
                double height = delta.y * t;
                if (slack) height = delta.y > 0.0D ? delta.y * t * t : delta.y * (1 - (1 - t) * (1 - t));
                double px = x + start.x + delta.x * t;
                double py = y + start.y + height;
                double pz = z + start.z + delta.z * t;
                float shade = index % 2 == strip ? 0.7F : 1.0F;
                int sky = interpolateLight(16, t, startLight, endLight);
                int block = interpolateLight(0, t, startLight, endLight);
                double leftY = py + (strip == 0 ? WIDTH : 0);
                double rightY = py + (strip == 0 ? 0 : WIDTH);
                if (step == 0 && batch != null && buffer.getVertexCount() != 0) {
                    vertex(buffer, px - edgeX, leftY, pz + edgeZ, shade, sky, block);
                }
                vertex(buffer, px - edgeX, leftY, pz + edgeZ, shade, sky, block);
                vertex(buffer, px + edgeX, rightY, pz - edgeZ, shade, sky, block);
                if (step == STEPS && batch != null && (strip == 0 || !last)) {
                    vertex(buffer, px + edgeX, rightY, pz - edgeZ, shade, sky, block);
                }
            }
            if (batch == null) tessellator.draw();
        }
    }

    private static void vertex(BufferBuilder buffer, double x, double y, double z, float shade, int sky, int block) {
        buffer.pos(x, y, z).tex(0, 0)
              .color(0.5F * shade, 0.4F * shade, 0.3F * shade, 1.0F).lightmap(sky, block).endVertex();
    }

    public static int interpolateLight(int shift, float partial, int first, int second) {
        int a = first >> shift & 15;
        int b = second >> shift & 15;
        return (int) (a + (b - a) * partial) * 16;
    }

    public static int light(Entity entity, float partial) {
        BlockPos eye = new BlockPos(entity.getPositionEyes(partial));
        int sky = entity.world.getLightFor(EnumSkyBlock.SKY, eye);
        int block = entity.isBurning() ? 15 : entity.world.getLightFor(EnumSkyBlock.BLOCK, eye);
        return sky << 16 | block;
    }

    public static Vec3d position(Entity entity, float partial) {
        return new Vec3d(entity.lastTickPosX + (entity.posX - entity.lastTickPosX) * partial,
                entity.lastTickPosY + (entity.posY - entity.lastTickPosY) * partial,
                entity.lastTickPosZ + (entity.posZ - entity.lastTickPosZ) * partial);
    }

    public static float bodyYaw(Entity entity, float partial) {
        if (entity instanceof EntityLivingBase) {
            EntityLivingBase living = (EntityLivingBase) entity;
            return living.prevRenderYawOffset + (living.renderYawOffset - living.prevRenderYawOffset) * partial;
        }
        return entity.prevRotationYaw + (entity.rotationYaw - entity.prevRotationYaw) * partial;
    }

    public static Vec3d holdOffset(Entity entity, float partial) {
        if (entity instanceof EntityPlayer) {
            EntityPlayer player = (EntityPlayer) entity;
            double side = player.getPrimaryHand() == EnumHandSide.RIGHT ? -0.22D : 0.22D;
            float yaw = -bodyYaw(player, partial) * RADIANS;
            float pitch = -(player.rotationPitch + (player.prevRotationPitch - player.rotationPitch) * partial * 0.5F)
                    * RADIANS;
            if (player.isElytraFlying() || FFDConfig.modernLeashRendering && FFDRiptide.isActive(player)) {
                Vec3d offset = new Vec3d(side, -0.11D, 0.85D);
                if (FFDConfig.modernLeashRendering) offset = rollFlyingOffset(player, offset, partial);
                return offset.rotatePitch(pitch).rotateYaw(yaw);
            }
            if (FFDGameplayHooks.hasSwimmingPose(player)) {
                return new Vec3d(side, 0.2D, -0.15D).rotatePitch(pitch).rotateYaw(yaw);
            }
            return new Vec3d(side, player.height - 1.0D, player.isSneaking() ? -0.2D : 0.07D).rotateYaw(yaw);
        }
        if (FFDConfig.modernLeashRendering && (entity instanceof EntityVillager || entity instanceof EntityWanderingTrader)) {
            return new Vec3d(0.0D, entity.height - 1.0D, 0.2D).rotateYaw(-bodyYaw(entity, partial) * RADIANS);
        }
        if (entity instanceof EntityLeashKnot) {
            double knotHeight = FFDConfig.modernLeashRendering ? 0.375D + 0.2D - 0.5D : 0.2D;
            return new Vec3d(0.0D, knotHeight, 0.0D);
        }
        return new Vec3d(0.0D, entity.getEyeHeight() * 0.7D, 0.0D);
    }

    public static Vec3d rollFlyingOffset(EntityPlayer player, Vec3d offset, float partial) {
        Vec3d look = player.getLook(partial);
        double speedSq = player.motionX * player.motionX + player.motionZ * player.motionZ;
        double lookSq = look.x * look.x + look.z * look.z;
        if (speedSq == 0.0D || lookSq == 0.0D) return offset;
        double dot = player.motionX * look.x + player.motionZ * look.z;
        double cross = player.motionX * look.z - player.motionZ * look.x;
        float angle = (float) (Math.signum(cross) * Math.acos(MathHelper.clamp(dot / Math.sqrt(speedSq * lookSq), -1.0D, 1.0D)));
        float sin = MathHelper.sin(angle);
        float cos = MathHelper.cos(angle);
        return new Vec3d(offset.x * cos - offset.y * sin, offset.y * cos + offset.x * sin, offset.z);
    }
}
