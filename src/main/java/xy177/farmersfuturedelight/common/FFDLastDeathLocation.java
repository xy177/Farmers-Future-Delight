package xy177.farmersfuturedelight.common;

import javax.annotation.Nullable;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.common.util.Constants;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.PlayerEvent;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.network.FFDNetwork;

@Mod.EventBusSubscriber(modid = FarmerFutureDelight.MODID)
public final class FFDLastDeathLocation {
    private static final String KEY = "FFDLastDeathLocation";

    private FFDLastDeathLocation() {
    }

    public static void set(EntityPlayer player, int dimension, @Nullable BlockPos pos) {
        if (pos == null) {
            player.getEntityData().removeTag(KEY);
            return;
        }
        NBTTagCompound location = new NBTTagCompound();
        location.setInteger("Dimension", dimension);
        location.setInteger("X", pos.getX());
        location.setInteger("Y", pos.getY());
        location.setInteger("Z", pos.getZ());
        player.getEntityData().setTag(KEY, location);
    }

    @Nullable
    public static BlockPos target(EntityPlayer player) {
        NBTTagCompound data = player.getEntityData();
        if (!data.hasKey(KEY, Constants.NBT.TAG_COMPOUND)) return null;
        NBTTagCompound location = data.getCompoundTag(KEY);
        return location.getInteger("Dimension") == player.world.provider.getDimension() ? position(location) : null;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDeath(LivingDeathEvent event) {
        if (event.getEntityLiving() instanceof EntityPlayerMP) {
            EntityPlayerMP player = (EntityPlayerMP) event.getEntityLiving();
            set(player, player.world.provider.getDimension(), player.getPosition());
        }
    }

    @SubscribeEvent
    public static void onClone(net.minecraftforge.event.entity.player.PlayerEvent.Clone event) {
        NBTTagCompound original = event.getOriginal().getEntityData();
        if (original.hasKey(KEY, Constants.NBT.TAG_COMPOUND)) {
            event.getEntityPlayer().getEntityData().setTag(KEY, original.getCompoundTag(KEY).copy());
        }
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        sync(event.player);
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        sync(event.player);
    }

    @SubscribeEvent
    public static void onChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        sync(event.player);
    }

    private static void sync(EntityPlayer player) {
        if (!(player instanceof EntityPlayerMP)) return;
        NBTTagCompound data = player.getEntityData();
        NBTTagCompound location = data.getCompoundTag(KEY);
        BlockPos pos = data.hasKey(KEY, Constants.NBT.TAG_COMPOUND) ? position(location) : null;
        FFDNetwork.sendLastDeathLocation((EntityPlayerMP) player, location.getInteger("Dimension"), pos);
    }

    private static BlockPos position(NBTTagCompound location) {
        return new BlockPos(location.getInteger("X"), location.getInteger("Y"), location.getInteger("Z"));
    }
}
