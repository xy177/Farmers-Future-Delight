package xy177.farmersfuturedelight.common.vibration;

import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.entity.projectile.EntityFireball;
import net.minecraft.entity.projectile.EntityThrowable;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.EnumAction;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.world.World;
import net.minecraftforge.common.util.BlockSnapshot;
import net.minecraftforge.event.entity.EntityMountEvent;
import net.minecraftforge.event.entity.ProjectileImpactEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingEntityUseItemEvent;
import net.minecraftforge.event.entity.living.LivingEquipmentChangeEvent;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.event.world.BlockEvent;
import net.minecraftforge.event.world.ExplosionEvent;
import net.minecraftforge.event.world.NoteBlockEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.vibration.FFDVibrations.Event;

@Mod.EventBusSubscriber(modid = FarmerFutureDelight.MODID)
public final class FFDVibrationEvents {
    private FFDVibrationEvents() {
    }

    public static void onStep(Entity entity, BlockPos ground) {
        World world = entity.world;
        if (!FFDVibrations.handlesEmissions(world) || entity.isSneaking()) return;
        IBlockState state = world.getBlockState(ground);
        if (!FFDVibrations.dampens(world.getBlockState(ground.up()))) {
            FFDVibrations.emit(world, Event.STEP, entity.getPositionVector(), entity, state);
        }
    }

    public static void onSneakingMovementStep(Entity entity, boolean grounded, double verticalMovement) {
        if (grounded || !(entity instanceof EntityPlayerMP) || !entity.isSneaking()
            || !FFDVibrations.handlesEmissions(entity.world)) return;
        EntityPlayerMP player = (EntityPlayerMP) entity;
        if (player.capabilities.isFlying || player.isSpectator()) return;
        if (verticalMovement == 0.0D || player.isOnLadder()) {
            FFDVibrations.emit(player.world, Event.STEP, player.getPositionVector(), player, null);
        } else if (player.isInWater()) {
            FFDVibrations.emit(player.world, Event.SWIM, player.getPositionVector(), player, null);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onPlace(BlockEvent.EntityPlaceEvent event) {
        World world = event.getWorld();
        if (!FFDVibrations.handlesEmissions(world)) return;
        if (event instanceof BlockEvent.EntityMultiPlaceEvent) {
            for (BlockSnapshot snapshot : ((BlockEvent.EntityMultiPlaceEvent) event).getReplacedBlockSnapshots()) {
                FFDVibrations.emit(world, Event.BLOCK_PLACE, snapshot.getPos(), event.getEntity(), snapshot.getCurrentBlock());
            }
        } else {
            FFDVibrations.emit(world, Event.BLOCK_PLACE, event.getPos(), event.getEntity(), event.getPlacedBlock());
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onBreak(BlockEvent.BreakEvent event) {
        FFDVibrations.emit(event.getWorld(), Event.BLOCK_DESTROY, event.getPos(), event.getPlayer(), event.getState());
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onNote(NoteBlockEvent.Play event) {
        FFDVibrations.emit(event.getWorld(), Event.NOTE_BLOCK_PLAY, event.getPos(), null, event.getState());
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onProjectileLand(ProjectileImpactEvent event) {
        Entity projectile = event.getEntity();
        if (!FFDVibrations.handlesEmissions(projectile.world)) return;
        RayTraceResult hit = event.getRayTraceResult();
        if (hit == null || hit.typeOfHit == RayTraceResult.Type.MISS) return;
        Entity source = projectile instanceof EntityArrow ? ((EntityArrow) projectile).shootingEntity
                : projectile instanceof EntityThrowable ? ((EntityThrowable) projectile).getThrower()
                : projectile instanceof EntityFireball ? ((EntityFireball) projectile).shootingEntity : projectile;
        if (hit.typeOfHit == RayTraceResult.Type.BLOCK) {
            FFDVibrations.emit(projectile.world, Event.PROJECTILE_LAND, hit.getBlockPos(), source,
                    projectile.world.getBlockState(hit.getBlockPos()));
        } else if (hit.entityHit != null) {
            FFDVibrations.emit(projectile.world, Event.PROJECTILE_LAND, hit.entityHit.getPositionVector(), source, null);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onFall(LivingFallEvent event) {
        Entity entity = event.getEntityLiving();
        if (!FFDVibrations.handlesEmissions(entity.world) || event.getDistance() <= 0.0F) return;
        BlockPos ground = new BlockPos(entity.posX, entity.posY - 0.2D, entity.posZ);
        if (entity.isSneaking() || !FFDVibrations.dampens(entity.world.getBlockState(ground.up()))) {
            FFDVibrations.emit(entity.world, Event.HIT_GROUND, entity.getPositionVector(), entity,
                    entity.world.getBlockState(ground));
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDamage(LivingDamageEvent event) {
        if (event.getAmount() > 0.0F) emit(event.getEntityLiving(), Event.ENTITY_DAMAGE);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDeath(LivingDeathEvent event) {
        emit(event.getEntityLiving(), Event.ENTITY_DIE);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onConsumption(LivingEntityUseItemEvent.Finish event) {
        EnumAction action = event.getItem().getItemUseAction();
        if (action == EnumAction.EAT || action == EnumAction.DRINK) {
            emit(event.getEntityLiving(), action == EnumAction.EAT ? Event.EAT : Event.DRINK);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onEquipment(LivingEquipmentChangeEvent event) {
        if (event.getSlot().getSlotType() == EntityEquipmentSlot.Type.ARMOR) {
            emit(event.getEntityLiving(), event.getTo().isEmpty() ? Event.UNEQUIP : Event.EQUIP);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onMount(EntityMountEvent event) {
        emit(event.getEntityMounting(), event.isMounting() ? Event.ENTITY_MOUNT : Event.ENTITY_DISMOUNT);
    }

    @SubscribeEvent
    public static void onExplosion(ExplosionEvent.Detonate event) {
        World world = event.getWorld();
        if (FFDVibrations.handlesEmissions(world)) {
            FFDVibrations.emit(world, Event.EXPLODE, event.getExplosion().getPosition(),
                    event.getExplosion().getExplosivePlacedBy(), null);
        }
    }

    public static void emit(Entity source, Event event) {
        if (FFDVibrations.handlesEmissions(source.world)) {
            FFDVibrations.emit(source.world, event, source.getPositionVector(), source, null);
        }
    }
}
