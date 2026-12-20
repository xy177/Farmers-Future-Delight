package xy177.farmersfuturedelight.core;

import net.minecraft.block.BlockFire;
import net.minecraft.block.BlockLiquid;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import xy177.farmersfuturedelight.api.WaterloggedBlockApi;

public final class FFDProjectileFire {
    private static final ThreadLocal<Integer> THROWABLE_TRACE_DEPTH = new ThreadLocal<>();

    public static void beginThrowableTrace() {
        Integer depth = THROWABLE_TRACE_DEPTH.get();
        THROWABLE_TRACE_DEPTH.set(depth == null ? 1 : depth + 1);
    }

    public static void endThrowableTrace() {
        int depth = THROWABLE_TRACE_DEPTH.get();
        if (depth == 1) THROWABLE_TRACE_DEPTH.remove();
        else THROWABLE_TRACE_DEPTH.set(depth - 1);
    }

    public static boolean isTracingThrowable() {
        return THROWABLE_TRACE_DEPTH.get() != null;
    }

    private static final double CONTACT_EPSILON = 1.0E-5D;
    private static final double MAX_SWEEP_LENGTH = 16.0D;
    private static final int WATER = 0;
    private static final int FIRE = 1;
    private static final int LAVA = 2;

    private FFDProjectileFire() {
    }

    public static void checkPath(Entity projectile, RayTraceResult hit) {
        if (projectile.world.isRemote || projectile.noClip || projectile.isDead || projectile.isImmuneToFire()) return;

        Vec3d start = projectile.getPositionVector();
        Vec3d end = start.addVector(projectile.motionX, projectile.motionY, projectile.motionZ);
        if (hit != null && hit.typeOfHit == RayTraceResult.Type.BLOCK) {
            end = hit.hitVec;
        } else if (hit != null && hit.entityHit != null) {
            AxisAlignedBB target = hit.entityHit.getEntityBoundingBox().grow(0.30000001192092896D);
            RayTraceResult intercept = target.calculateIntercept(start, end);
            end = target.contains(start) || intercept == null ? start : intercept.hitVec;
        }

        AxisAlignedBB bounds = projectile.getEntityBoundingBox();
        Vec3d from = new Vec3d((bounds.minX + bounds.maxX) * 0.5D,
                (bounds.minY + bounds.maxY) * 0.5D, (bounds.minZ + bounds.maxZ) * 0.5D);
        Vec3d path = end.subtract(start);
        Vec3d to = from.add(path);
        double[] contacts = {-1.0D, -1.0D, -1.0D};
        double length = path.lengthVector();
        if (length == 0.0D) {
            collectContacts(projectile.world, bounds, from, to, 0.0D, contacts);
        } else {
            Vec3d direction = path.scale(1.0D / length);
            for (double offset = 0.0D; offset < length; offset += MAX_SWEEP_LENGTH) {
                double nextOffset = Math.min(offset + MAX_SWEEP_LENGTH, length);
                collectContacts(projectile.world, bounds,
                        from.add(direction.scale(offset)), from.add(direction.scale(nextOffset)),
                        offset, contacts);
            }
        }

        if (contacts[WATER] >= 0.0D) projectile.extinguish();
        if (contacts[LAVA] > contacts[WATER]) {
            projectile.setFire(15);
        } else if (contacts[FIRE] > contacts[WATER]) {
            projectile.setFire(8);
        }
        if (contacts[WATER] >= 0.0D || contacts[FIRE] >= 0.0D || contacts[LAVA] >= 0.0D) {
            FFDGameplayHooks.setEntityFlag(projectile, 1, projectile.isBurning());
        }
    }

    public static void collectContacts(World world, AxisAlignedBB bounds, Vec3d from, Vec3d to,
                                        double distance, double[] contacts) {
        double halfX = (bounds.maxX - bounds.minX) * 0.5D - CONTACT_EPSILON;
        double halfY = (bounds.maxY - bounds.minY) * 0.5D - CONTACT_EPSILON;
        double halfZ = (bounds.maxZ - bounds.minZ) * 0.5D - CONTACT_EPSILON;
        int maxX = MathHelper.floor(Math.max(from.x, to.x) + halfX);
        int maxY = MathHelper.floor(Math.max(from.y, to.y) + halfY);
        int maxZ = MathHelper.floor(Math.max(from.z, to.z) + halfZ);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = MathHelper.floor(Math.min(from.x, to.x) - halfX); x <= maxX; x++) {
            for (int y = MathHelper.floor(Math.min(from.y, to.y) - halfY); y <= maxY; y++) {
                for (int z = MathHelper.floor(Math.min(from.z, to.z) - halfZ); z <= maxZ; z++) {
                    pos.setPos(x, y, z);
                    if (!world.isBlockLoaded(pos)) continue;
                    IBlockState state = world.getBlockState(pos);
                    Material material = state.getMaterial();
                    if (material == Material.AIR) continue;

                    int effect;
                    double height = 1.0D;
                    if (state.getBlock() instanceof BlockFire) {
                        effect = FIRE;
                    } else {
                        IBlockState fluid = WaterloggedBlockApi.getFluidState(world, pos);
                        Material fluidMaterial = fluid.getMaterial();
                        if (fluidMaterial != Material.LAVA && fluidMaterial != Material.WATER) continue;
                        effect = fluidMaterial == Material.LAVA ? LAVA : WATER;
                        if (fluid.getBlock() instanceof BlockLiquid) {
                            height = BlockLiquid.getBlockLiquidHeight(fluid, world, pos);
                        }
                    }
                    AxisAlignedBB contact = new AxisAlignedBB(x, y, z, x + 1.0D, y + height, z + 1.0D)
                            .grow(halfX, halfY, halfZ);
                    if (contact.contains(from)) {
                        contacts[effect] = Math.max(contacts[effect], distance);
                        continue;
                    }
                    RayTraceResult intercept = contact.calculateIntercept(from, to);
                    if (intercept != null) {
                        contacts[effect] = Math.max(contacts[effect], distance + from.distanceTo(intercept.hitVec));
                    }
                }
            }
        }
    }
}
