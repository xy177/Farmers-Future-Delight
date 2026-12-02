package xy177.farmersfuturedelight.common.vibration;

import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.lang.reflect.Method;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import javax.annotation.Nullable;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.World;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingExperienceDropEvent;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.ObfuscationReflectionHelper;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.advancement.FFDAdvancements;
import xy177.farmersfuturedelight.common.tile.TileEntitySculkCatalyst;

@Mod.EventBusSubscriber(modid = FarmerFutureDelight.MODID)
public final class FFDSculkEvents {
    private static final int RADIUS = 8;
    private static final String CONSUMED = "FFDSculkExperienceConsumed";
    private static final Map<World, Long2ObjectMap<Set<TileEntitySculkCatalyst>>> CATALYSTS = new WeakHashMap<>();

    private FFDSculkEvents() {
    }

    public static void track(World world, TileEntitySculkCatalyst catalyst) {
        if (world.isRemote) return;
        CATALYSTS.computeIfAbsent(world, ignored -> new Long2ObjectOpenHashMap<>())
                .computeIfAbsent(chunkKey(catalyst.getPos()), ignored -> new LinkedHashSet<>()).add(catalyst);
    }

    public static void untrack(World world, TileEntitySculkCatalyst catalyst) {
        if (world == null || world.isRemote) return;
        Long2ObjectMap<Set<TileEntitySculkCatalyst>> chunks = CATALYSTS.get(world);
        if (chunks == null) return;
        long key = chunkKey(catalyst.getPos());
        Set<TileEntitySculkCatalyst> nearby = chunks.get(key);
        if (nearby == null) return;
        nearby.remove(catalyst);
        if (nearby.isEmpty()) chunks.remove(key);
        if (chunks.isEmpty()) CATALYSTS.remove(world);
    }

    @SubscribeEvent
    public static void onWorldUnload(WorldEvent.Unload event) {
        if (!event.getWorld().isRemote) CATALYSTS.remove(event.getWorld());
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDeath(LivingDeathEvent event) {
        EntityLivingBase entity = event.getEntityLiving();
        if (entity.world.isRemote || entity.getEntityData().getBoolean(CONSUMED)) return;
        TileEntitySculkCatalyst catalyst = nearest(entity);
        if (catalyst == null) return;
        Entity killer = event.getSource().getTrueSource();
        EntityPlayer player = killer instanceof EntityPlayer ? (EntityPlayer) killer : null;
        int charge = entity.isChild() && !(entity instanceof IMob) ? 0 : Experience.reward(entity, player);
        entity.getEntityData().setBoolean(CONSUMED, true);
        catalyst.bloom(new BlockPos(entity.posX, entity.posY + 0.5D, entity.posZ), charge);
        EntityLivingBase lastAttacker = entity.getRevengeTarget();
        if (charge > 0 && lastAttacker instanceof EntityPlayerMP) {
            FFDAdvancements.KILL_MOB_NEAR_SCULK_CATALYST.trigger((EntityPlayerMP) lastAttacker);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    public static void onExperience(LivingExperienceDropEvent event) {
        if (event.getEntityLiving().getEntityData().getBoolean(CONSUMED)) event.setDroppedExperience(0);
    }

    @Nullable
    private static TileEntitySculkCatalyst nearest(EntityLivingBase entity) {
        Long2ObjectMap<Set<TileEntitySculkCatalyst>> chunks = CATALYSTS.get(entity.world);
        if (chunks == null) return null;
        BlockPos origin = entity.getPosition();
        TileEntitySculkCatalyst closest = null;
        double distance = RADIUS * RADIUS;
        for (int chunkX = (origin.getX() - RADIUS) >> 4; chunkX <= (origin.getX() + RADIUS) >> 4; ++chunkX) {
            for (int chunkZ = (origin.getZ() - RADIUS) >> 4; chunkZ <= (origin.getZ() + RADIUS) >> 4; ++chunkZ) {
                Set<TileEntitySculkCatalyst> nearby = chunks.get(ChunkPos.asLong(chunkX, chunkZ));
                if (nearby == null) continue;
                for (TileEntitySculkCatalyst catalyst : nearby) {
                    if (catalyst.isInvalid()) continue;
                    BlockPos pos = catalyst.getPos();
                    double candidate = entity.getDistanceSq(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D);
                    if (candidate <= distance && (candidate < distance || closest == null)) {
                        closest = catalyst;
                        distance = candidate;
                    }
                }
            }
        }
        return closest;
    }

    private static long chunkKey(BlockPos pos) {
        return ChunkPos.asLong(pos.getX() >> 4, pos.getZ() >> 4);
    }

    private static final class Experience {
        private static final Method REWARD = ObfuscationReflectionHelper.findMethod(EntityLivingBase.class,
                "func_70693_a", int.class, EntityPlayer.class);

        private static int reward(EntityLivingBase entity, @Nullable EntityPlayer player) {
            try {
                return (int) REWARD.invoke(entity, player);
            } catch (ReflectiveOperationException exception) {
                throw new IllegalStateException("Cannot read sculk experience reward", exception);
            }
        }
    }
}
