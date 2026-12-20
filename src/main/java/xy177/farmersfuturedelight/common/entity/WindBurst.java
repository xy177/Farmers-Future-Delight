package xy177.farmersfuturedelight.common.entity;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.block.Block;
import net.minecraft.block.BlockButton;
import net.minecraft.block.BlockDoor;
import net.minecraft.block.BlockFenceGate;
import net.minecraft.block.BlockLever;
import net.minecraft.block.BlockTrapDoor;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityTNTPrimed;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.network.play.server.SPacketEntityVelocity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EntitySelectors;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Explosion;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.block.BlockAbstractCandle;
import xy177.farmersfuturedelight.common.block.BlockBell;
import xy177.farmersfuturedelight.common.block.BlockCopperDoor;
import xy177.farmersfuturedelight.common.block.BlockCopperTrapDoor;
import xy177.farmersfuturedelight.common.network.FFDNetwork;
import xy177.farmersfuturedelight.common.registry.FFDSounds;

@Mod.EventBusSubscriber(modid = FarmerFutureDelight.MODID)
public final class WindBurst {
    private static final Map<EntityPlayer, Double> PLAYER_IMPULSE_HEIGHTS = new WeakHashMap<>();

    private WindBurst() {
    }

    public static void explode(World world, Entity source, Vec3d center, float radius, boolean breeze) {
        Entity owner = source instanceof EntityWindCharge ? ((EntityWindCharge) source).getOwner() : source;
        explode(world, source, owner, center, radius, breeze ? 1.0F : 1.22F, breeze, false,
                !breeze || ForgeEventFactory.getMobGriefingEvent(world, owner));
    }

    public static void deathBurst(Entity source, Vec3d center, float radius) {
        explode(source.world, source, source, center, radius, 1.0F, true, false, true);
    }

    public static void smashBurst(Entity attacker, int level) {
        float multiplier = level == 1 ? 1.2F : level == 2 ? 1.75F : 1.5F + 0.35F * (level - 1);
        explode(attacker.world, null, attacker, attacker.getPositionVector(), 3.5F, multiplier, false, true, true);
    }

    public static void explode(World world, Entity source, Entity owner, Vec3d center, float radius,
                                float multiplier, boolean breeze, boolean smash, boolean triggerBlocks) {
        if (world.isRemote) return;
        double reach = radius * 2.0D;
        Explosion explosion = new Explosion(world, source, center.x, center.y, center.z, radius, false, false);
        if (ForgeEventFactory.onExplosionStart(world, explosion)) return;
        List<Entity> entities = world.getEntitiesWithinAABBExcludingEntity(source,
                new AxisAlignedBB(center.x - reach - 1.0D, center.y - reach - 1.0D, center.z - reach - 1.0D,
                        center.x + reach + 1.0D, center.y + reach + 1.0D, center.z + reach + 1.0D));
        List<BlockPos> affected = explosion.getAffectedBlockPositions();
        if (triggerBlocks) affected.addAll(triggerPositions(world, center, radius));
        ForgeEventFactory.onExplosionDetonate(world, explosion, entities, reach);
        for (Entity entity : entities) {
            double distance = entity.getDistance(center.x, center.y, center.z) / reach;
            if (distance > 1.0D || entity.isImmuneToExplosions() || !EntitySelectors.NOT_SPECTATING.apply(entity)) continue;
            if (entity instanceof EntityPlayer) {
                EntityPlayer player = (EntityPlayer) entity;
                if (player.capabilities.isFlying) continue;
                if (!smash) {
                    if (breeze) PLAYER_IMPULSE_HEIGHTS.remove(player);
                    else PLAYER_IMPULSE_HEIGHTS.put(player, player.posY);
                }
            }
            double y = entity instanceof EntityTNTPrimed ? entity.posY : entity.posY + entity.getEyeHeight();
            Vec3d direction = new Vec3d(entity.posX - center.x, y - center.y, entity.posZ - center.z).normalize();
            double strength = (1.0D - distance) * world.getBlockDensity(center, entity.getEntityBoundingBox())
                    * multiplier;
            if (!(entity instanceof EntityWindCharge) && !entity.isRiding() && strength > 0.0D) {
                Vec3d impulse = direction.scale(strength);
                entity.addVelocity(impulse.x, impulse.y, impulse.z);
                syncVelocity(entity);
            }
        }
        if (triggerBlocks) {
            Set<BlockPos> doors = new HashSet<>();
            for (BlockPos pos : affected) {
                if (!(owner instanceof EntityPlayer) || world.isBlockModifiable((EntityPlayer) owner, pos)) {
                    trigger(world, pos, doors);
                }
            }
        }
        world.playSound(null, center.x, center.y, center.z, breeze ? FFDSounds.BREEZE_WIND_BURST
                : FFDSounds.WIND_CHARGE_BURST, SoundCategory.BLOCKS, 4.0F, 1.0F);
        FFDNetwork.sendWindGust(world, center, radius >= 2.0F);
    }

    public static void syncVelocity(Entity entity) {
        ((WorldServer) entity.world).getEntityTracker()
                .sendToTrackingAndSelf(entity, new SPacketEntityVelocity(entity));
    }

    public static void protectSmashLanding(EntityPlayer player) {
        PLAYER_IMPULSE_HEIGHTS.merge(player, player.posY, Math::min);
    }

    public static List<BlockPos> triggerPositions(World world, Vec3d center, float radius) {
        Set<BlockPos> positions = new HashSet<>();
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int x = 0; x < 16; x++) {
            for (int y = 0; y < 16; y++) {
                for (int z = 0; z < 16; z++) {
                    if (x != 0 && x != 15 && y != 0 && y != 15 && z != 0 && z != 15) continue;
                    Vec3d step = new Vec3d(x / 15.0D * 2.0D - 1.0D, y / 15.0D * 2.0D - 1.0D,
                            z / 15.0D * 2.0D - 1.0D).normalize().scale(0.3D);
                    double rayX = center.x;
                    double rayY = center.y;
                    double rayZ = center.z;
                    float strength = radius * (0.7F + world.rand.nextFloat() * 0.6F);
                    while (strength > 0.0F) {
                        cursor.setPos(rayX, rayY, rayZ);
                        if (!world.isBlockLoaded(cursor)) break;
                        Block block = world.getBlockState(cursor).getBlock();
                        if (block == Blocks.BARRIER || block == Blocks.BEDROCK) break;
                        if (block != Blocks.AIR) positions.add(cursor.toImmutable());
                        rayX += step.x;
                        rayY += step.y;
                        rayZ += step.z;
                        strength -= 0.22500001F;
                    }
                }
            }
        }
        return new ArrayList<>(positions);
    }

    public static void trigger(World world, BlockPos pos, Set<BlockPos> doors) {
        IBlockState state = world.getBlockState(pos);
        Block block = state.getBlock();
        if (block instanceof BlockBell) {
            ((BlockBell) block).ring(world, pos, null);
        } else if (block instanceof BlockAbstractCandle) {
            BlockAbstractCandle candle = (BlockAbstractCandle) block;
            if (candle.isLit(state)) candle.extinguish(world, pos, state);
        } else if (block instanceof BlockDoor && (state.getMaterial() == Material.WOOD || block instanceof BlockCopperDoor)) {
            BlockPos lower = state.getValue(BlockDoor.HALF) == BlockDoor.EnumDoorHalf.UPPER ? pos.down() : pos;
            IBlockState upper = world.getBlockState(lower.up());
            if (upper.getBlock() == block && !upper.getValue(BlockDoor.POWERED) && doors.add(lower)
                    && world.getBlockState(lower).getBlock() == block) {
                ((BlockDoor) block).toggleDoor(world, lower, !BlockDoor.isOpen(world, lower));
            }
        } else if (block instanceof BlockFenceGate && !state.getValue(BlockFenceGate.POWERED)) {
            boolean open = !state.getValue(BlockFenceGate.OPEN);
            world.setBlockState(pos, state.withProperty(BlockFenceGate.OPEN, open), 2);
            world.playEvent(null, open ? 1008 : 1014, pos, 0);
        } else if ((block instanceof BlockButton && !state.getValue(BlockButton.POWERED))
                || block instanceof BlockLever
                || block instanceof BlockTrapDoor && (block != Blocks.IRON_TRAPDOOR)
                && (state.getMaterial() != Material.IRON || block instanceof BlockCopperTrapDoor)
                && !world.isBlockPowered(pos)) {
            block.onBlockActivated(world, pos, state, null, EnumHand.MAIN_HAND, EnumFacing.UP, 0.5F, 0.5F, 0.5F);
        }
    }

    @SubscribeEvent
    public static void onFall(LivingFallEvent event) {
        if (event.getEntityLiving() instanceof EntityPlayer) {
            EntityPlayer player = (EntityPlayer) event.getEntityLiving();
            Double origin = PLAYER_IMPULSE_HEIGHTS.remove(player);
            if (origin != null) event.setDistance(Math.min(event.getDistance(), (float) Math.max(0.0D, origin - player.posY)));
        }
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        EntityPlayer player = event.player;
        if (event.phase == TickEvent.Phase.END && !player.world.isRemote
                && (player.onGround && player.motionY <= 0.0D || player.isInWater() || player.capabilities.isFlying)) {
            PLAYER_IMPULSE_HEIGHTS.remove(player);
        }
    }
}
