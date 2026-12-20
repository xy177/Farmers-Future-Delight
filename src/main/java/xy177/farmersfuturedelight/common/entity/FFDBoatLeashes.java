package xy177.farmersfuturedelight.common.entity;

import javax.annotation.Nullable;
import net.minecraft.block.BlockFence;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLeashKnot;
import net.minecraft.entity.item.EntityBoat;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import xy177.farmersfuturedelight.common.registry.FFDSounds;
import xy177.farmersfuturedelight.common.vibration.FFDVibrations;

public final class FFDBoatLeashes {
    private static final String SAVED_HOLDER = "FFDLeash";
    private static final int NO_HOLDER = -1;
    private static DataParameter<Integer> holderId;

    private FFDBoatLeashes() {
    }

    public static void registerParameter() {
        holderId = EntityDataManager.createKey(EntityBoat.class, DataSerializers.VARINT);
    }

    public static void initBoat(EntityBoat boat) {
        boat.getDataManager().register(holderId, NO_HOLDER);
    }

    @Nullable
    public static Entity getHolder(EntityBoat boat) {
        int id = boat.getDataManager().get(holderId);
        return id == NO_HOLDER ? null : boat.world.getEntityByID(id);
    }

    static boolean interact(EntityBoat boat, EntityPlayer player, ItemStack item) {
        Entity holder = getHolder(boat);
        if (holder == player) {
            if (!boat.world.isRemote) {
                clear(boat, !player.capabilities.isCreativeMode);
                boat.playSound(FFDSounds.LEAD_UNTIED, 1.0F, 1.0F);
                FFDVibrations.emit(boat.world, FFDVibrations.Event.ENTITY_INTERACT, boat.getPosition(), player, null);
            }
        } else if (item.getItem() == Items.LEAD && !(holder instanceof EntityPlayer) && FFDLeashes.canAttach(boat, player)) {
            if (!boat.world.isRemote) {
                if (holder != null) FFDLeashes.detach(boat);
                setHolder(boat, player);
                boat.playSound(FFDSounds.LEAD_TIED, 1.0F, 1.0F);
                if (!player.capabilities.isCreativeMode) item.shrink(1);
            }
        } else {
            return false;
        }
        return true;
    }

    static void setHolder(EntityBoat boat, Entity holder) {
        NBTTagCompound tag = new NBTTagCompound();
        if (holder instanceof EntityLeashKnot) {
            tag.setLong("Knot", ((EntityLeashKnot) holder).getHangingPosition().toLong());
        } else {
            tag.setUniqueId("UUID", holder.getUniqueID());
        }
        boat.getEntityData().setTag(SAVED_HOLDER, tag);
        boat.getDataManager().set(holderId, holder.getEntityId());
        FFDLeashes.resetMotion(boat);
        if (boat.isRiding()) boat.dismountRidingEntity();
    }

    static void clear(EntityBoat boat, boolean drop) {
        boat.getEntityData().removeTag(SAVED_HOLDER);
        boat.getDataManager().set(holderId, NO_HOLDER);
        FFDLeashes.resetMotion(boat);
        if (drop) boat.entityDropItem(new ItemStack(Items.LEAD), 0.0F);
    }

    public static void tick(EntityBoat boat) {
        Entity holder = getHolder(boat);
        if (boat.world.isRemote) {
            if (holder == null) FFDLeashes.resetMotion(boat);
            else if (boat.canPassengerSteer()) FFDLeashes.pull(boat, holder);
            return;
        }
        if (holder == null && boat.getEntityData().hasKey(SAVED_HOLDER, 10)) {
            holder = restore(boat);
        }
        if (holder == null) return;
        if (holder instanceof EntityHappyGhast && holder.isEntityAlive() && holder.world == boat.world) {
            ((EntityHappyGhast) holder).refreshCarrying();
        }
        if (!holder.isEntityAlive() || holder.world != boat.world) {
            clear(boat, boat.world.getGameRules().getBoolean("doEntityDrops"));
        } else if (FFDLeashes.centerDistance(boat, holder) > 12.0D) {
            holder.playSound(FFDSounds.LEAD_BREAK, 1.0F, 1.0F);
            clear(boat, true);
        } else if (boat.canPassengerSteer()) {
            FFDLeashes.pull(boat, holder);
        }
    }

    @Nullable
    public static Entity restore(EntityBoat boat) {
        NBTTagCompound saved = boat.getEntityData().getCompoundTag(SAVED_HOLDER);
        Entity holder = null;
        if (saved.hasUniqueId("UUID")) {
            holder = ((WorldServer) boat.world).getEntityFromUuid(saved.getUniqueId("UUID"));
        } else if (saved.hasKey("Knot", 99)) {
            BlockPos fence = BlockPos.fromLong(saved.getLong("Knot"));
            if (boat.world.isBlockLoaded(fence) && boat.world.getBlockState(fence).getBlock() instanceof BlockFence) {
                holder = EntityLeashKnot.getKnotForPosition(boat.world, fence);
                if (holder == null) holder = EntityLeashKnot.createKnot(boat.world, fence);
            }
        }
        if (holder != null) setHolder(boat, holder);
        else if (boat.ticksExisted > 100) clear(boat, true);
        return holder;
    }

    public static void onDeath(EntityBoat boat) {
        if (!boat.world.isRemote && boat.getEntityData().hasKey(SAVED_HOLDER, 10)) {
            clear(boat, true);
        }
    }
}
