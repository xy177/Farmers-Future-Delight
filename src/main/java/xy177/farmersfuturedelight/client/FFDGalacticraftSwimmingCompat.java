package xy177.farmersfuturedelight.client;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.apache.logging.log4j.LogManager;
import xy177.farmersfuturedelight.core.FFDGameplayHooks;

public final class FFDGalacticraftSwimmingCompat {
    private final Class<?> playerType;
    private final Class<?> spaceProvider;
    private final Class<?> zeroGravityProvider;
    private EntityPlayerSP eyePlayer;
    private float originalEyeHeight;
    private float appliedEyeHeight;

    private FFDGalacticraftSwimmingCompat(Class<?> playerType, Class<?> spaceProvider, Class<?> zeroGravityProvider) {
        this.playerType = playerType;
        this.spaceProvider = spaceProvider;
        this.zeroGravityProvider = zeroGravityProvider;
    }

    public static void install() {
        if (!Loader.isModLoaded("galacticraftcore")) return;

        try {
            Class<?> proxy = Class.forName("micdoodle8.mods.galacticraft.core.proxy.ClientProxyCore");
            Field handler = proxy.getField("playerClientHandler");
            Field heightConflict = Class.forName("micdoodle8.mods.galacticraft.core.GalacticraftCore")
                    .getField("isHeightConflictingModInstalled");
            Class<?> playerType = Class.forName(
                    "micdoodle8.mods.galacticraft.core.entities.player.GCEntityClientPlayerMP");
            Class<?> spaceProvider = Class.forName("micdoodle8.mods.galacticraft.api.world.IGalacticraftWorldProvider");
            Class<?> zeroGravityProvider = Class.forName("micdoodle8.mods.galacticraft.api.world.IZeroGDimension");
            FFDGalacticraftSwimmingCompat compat =
                    new FFDGalacticraftSwimmingCompat(playerType, spaceProvider, zeroGravityProvider);
            Class<?> handlerType = handler.getType();
            Method postUpdate = handlerType.getMethod("onLivingUpdatePost", EntityPlayerSP.class);
            Object delegate = handler.get(null);
            Object wrapper = Proxy.newProxyInstance(handlerType.getClassLoader(), new Class<?>[] {handlerType},
                    (self, method, args) -> {
                        if (!postUpdate.equals(method)) return invoke(delegate, method, args);
                        EntityPlayerSP player = (EntityPlayerSP) args[0];
                        if (!compat.appliesTo(player) || player.isElytraFlying()
                                || heightConflict.getBoolean(null) || !FFDGameplayHooks.useSwimmingSize(player)) {
                            return invoke(delegate, method, args);
                        }
                        heightConflict.setBoolean(null, true);
                        try {
                            return invoke(delegate, method, args);
                        } finally {
                            heightConflict.setBoolean(null, false);
                        }
                    });
            handler.set(null, wrapper);
            MinecraftForge.EVENT_BUS.register(compat);
        } catch (ReflectiveOperationException | LinkageError error) {
            LogManager.getLogger("FFD Galacticraft").warn("Could not install Galacticraft swimming compatibility", error);
        }
    }

    private static Object invoke(Object delegate, Method method, Object[] args) throws Throwable {
        try {
            return method.invoke(delegate, args);
        } catch (InvocationTargetException error) {
            throw error.getCause();
        }
    }

    private boolean appliesTo(EntityPlayerSP player) {
        return playerType.isInstance(player) && !spaceProvider.isInstance(player.world.provider)
                && !zeroGravityProvider.isInstance(player.world.provider)
                && !player.isRiding() && !player.isSpectator() && FFDGameplayHooks.isSwimmingSystemEnabled();
    }

    @SubscribeEvent
    public void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !event.player.world.isRemote
                || event.player != Minecraft.getMinecraft().player) return;

        EntityPlayerSP player = (EntityPlayerSP) event.player;
        boolean swimmingPose = appliesTo(player) && FFDGameplayHooks.hasSwimmingPose(player);
        if (eyePlayer != player || !swimmingPose) restoreEyeHeight();
        if (!swimmingPose) return;

        if (eyePlayer == null || player.eyeHeight != appliedEyeHeight) originalEyeHeight = player.eyeHeight;
        eyePlayer = player;
        appliedEyeHeight = FFDGameplayHooks.playerEyeHeight(originalEyeHeight, player)
                + (player.eyeHeight - player.getEyeHeight());
        player.eyeHeight = appliedEyeHeight;
    }

    @SubscribeEvent
    public void onWorldUnload(WorldEvent.Unload event) {
        if (event.getWorld().isRemote && eyePlayer != null && eyePlayer.world == event.getWorld()) restoreEyeHeight();
    }

    private void restoreEyeHeight() {
        if (eyePlayer != null && eyePlayer.eyeHeight == appliedEyeHeight) eyePlayer.eyeHeight = originalEyeHeight;
        eyePlayer = null;
    }
}
