package xy177.farmersfuturedelight.common.vibration;

import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.entity.projectile.EntityThrowable;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.WorldServer;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.entity.EntityWarden;

@Mod.EventBusSubscriber(modid = FarmerFutureDelight.MODID)
public final class FFDWardenWarning {
    private static final String KEY = "FFDWardenWarning";
    private static final int WARNING_RANGE = 16;
    public static final int MAX_LEVEL = 4;
    private static final int COOLDOWN = 200;
    private static final int DECAY = 12000;

    private FFDWardenWarning() {
    }

    @Nullable
    public static EntityPlayerMP player(@Nullable Entity source) {
        if (source instanceof EntityPlayerMP) return (EntityPlayerMP) source;
        if (source == null) return null;
        if (source.getControllingPassenger() instanceof EntityPlayerMP) {
            return (EntityPlayerMP) source.getControllingPassenger();
        }
        if (source instanceof EntityArrow && ((EntityArrow) source).shootingEntity instanceof EntityPlayerMP) {
            return (EntityPlayerMP) ((EntityArrow) source).shootingEntity;
        }
        if (source instanceof EntityThrowable && ((EntityThrowable) source).getThrower() instanceof EntityPlayerMP) {
            return (EntityPlayerMP) ((EntityThrowable) source).getThrower();
        }
        if (source instanceof EntityItem && ((EntityItem) source).getOwner() != null && source.world instanceof WorldServer) {
            EntityPlayer owner = source.world.getPlayerEntityByName(((EntityItem) source).getOwner());
            return owner instanceof EntityPlayerMP ? (EntityPlayerMP) owner : null;
        }
        return null;
    }

    public static boolean eligible(@Nullable EntityPlayerMP player) {
        return player != null && player.isEntityAlive() && !player.isSpectator();
    }

    public static int warn(WorldServer world, BlockPos pos, EntityPlayerMP source) {
        if (EntityWarden.hasNearbyWarden(world, pos)) return 0;
        Vec3d center = FFDVibrations.center(pos);
        List<EntityPlayerMP> players = world.getEntitiesWithinAABB(EntityPlayerMP.class,
                new AxisAlignedBB(pos).grow(WARNING_RANGE), player -> eligible(player)
                        && player.getDistanceSq(center.x, center.y, center.z) < WARNING_RANGE * WARNING_RANGE);
        if (!players.contains(source)) players.add(source);
        int highest = 0;
        for (EntityPlayerMP player : players) {
            NBTTagCompound warning = persistent(player).getCompoundTag(KEY);
            if (warning.getInteger("Cooldown") > 0) return 0;
            highest = Math.max(highest, warning.getInteger("Level"));
        }
        int level = Math.min(MAX_LEVEL, highest + 1);
        for (EntityPlayerMP player : players) {
            NBTTagCompound warning = new NBTTagCompound();
            warning.setInteger("Level", level);
            warning.setInteger("Cooldown", COOLDOWN);
            warning.setInteger("UntilDecay", DECAY);
            NBTTagCompound persisted = persistent(player);
            persisted.setTag(KEY, warning);
            player.getEntityData().setTag(EntityPlayer.PERSISTED_NBT_TAG, persisted);
        }
        return level;
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof EntityPlayerMP)) return;
        NBTTagCompound persisted = persistent(event.player);
        if (!persisted.hasKey(KEY, 10)) return;
        NBTTagCompound warning = persisted.getCompoundTag(KEY);
        int cooldown = warning.getInteger("Cooldown");
        if (cooldown > 0) warning.setInteger("Cooldown", cooldown - 1);
        int untilDecay = warning.getInteger("UntilDecay") - 1;
        if (untilDecay <= 0) {
            int level = warning.getInteger("Level") - 1;
            if (level <= 0) {
                persisted.removeTag(KEY);
                return;
            }
            warning.setInteger("Level", level);
            untilDecay = DECAY;
        }
        warning.setInteger("UntilDecay", untilDecay);
    }

    private static NBTTagCompound persistent(EntityPlayer player) {
        return player.getEntityData().getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG);
    }
}
