package xy177.farmersfuturedelight.common.entity;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityEnderPearl;
import net.minecraft.entity.monster.EntityEndermite;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.SoundEvents;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.ForgeChunkManager;
import net.minecraftforge.common.ForgeHooks;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;
import net.minecraftforge.event.entity.living.EnderTeleportEvent;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.PlayerEvent;
import xy177.farmersfuturedelight.FarmerFutureDelight;

@Mod.EventBusSubscriber(modid = FarmerFutureDelight.MODID)
public final class FFDEnderPearls {
    private static final String OWNER = "FFDThrower";
    private static final String PEARLS = "FFDEnderPearls";
    private static final Map<EntityEnderPearl, Flight> ACTIVE = new HashMap<>();

    private FFDEnderPearls() { }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void join(EntityJoinWorldEvent event) {
        if (event.getEntity().getClass() == EntityEnderPearl.class && event.getWorld() instanceof WorldServer) {
            EntityEnderPearl pearl = (EntityEnderPearl) event.getEntity();
            EntityLivingBase thrower = pearl.getThrower();
            if (thrower instanceof EntityPlayerMP) pearl.getEntityData().setUniqueId(OWNER, thrower.getUniqueID());
            UUID id = ownerId(pearl);
            if (id != null) {
                WorldServer world = (WorldServer) event.getWorld();
                EntityPlayerMP online = world.getMinecraftServer().getPlayerList().getPlayerByUUID(id);
                if (online != null) track(pearl, world, id);
            }
        }
    }

    private static void track(EntityEnderPearl pearl, WorldServer world, UUID id) {
        if (ACTIVE.containsKey(pearl)) return;
        ForgeChunkManager.Ticket ticket = ForgeChunkManager.requestTicket(FarmerFutureDelight.instance, world,
                ForgeChunkManager.Type.NORMAL);
        if (ticket == null) return;
        if (ticket.getChunkListDepth() < 1) {
            ForgeChunkManager.releaseTicket(ticket);
            return;
        }
        Flight flight = new Flight(world, ticket, id);
        ACTIVE.put(pearl, flight);
        moveTicket(pearl, flight);
    }

    private static void moveTicket(EntityEnderPearl pearl, Flight flight) {
        ChunkPos chunk = new ChunkPos(MathHelper.floor(pearl.posX) >> 4, MathHelper.floor(pearl.posZ) >> 4);
        if (chunk.equals(flight.chunk)) return;
        if (flight.chunk != null) ForgeChunkManager.unforceChunk(flight.ticket, flight.chunk);
        ForgeChunkManager.forceChunk(flight.ticket, chunk);
        flight.world.getChunkProvider().provideChunk(chunk.x, chunk.z);
        flight.chunk = chunk;
    }

    public static void afterTick(EntityEnderPearl pearl) {
        if (pearl.world.isRemote) return;
        Flight flight = ACTIVE.get(pearl);
        if (flight == null) return;
        if (pearl.isDead) release(pearl);
        else moveTicket(pearl, flight);
    }

    public static void release(EntityEnderPearl pearl) {
        if (pearl.world.isRemote) return;
        Flight flight = ACTIVE.remove(pearl);
        if (flight != null) ForgeChunkManager.releaseTicket(flight.ticket);
    }

    public static boolean saveWithOwner(EntityEnderPearl pearl) {
        return !pearl.world.isRemote && ACTIVE.containsKey(pearl);
    }

    @Nullable
    private static UUID ownerId(EntityEnderPearl pearl) {
        NBTTagCompound data = pearl.getEntityData();
        return data.hasUniqueId(OWNER) ? data.getUniqueId(OWNER) : null;
    }

    @Nullable
    public static EntityPlayerMP findOwner(EntityEnderPearl pearl) {
        if (!(pearl.world instanceof WorldServer)) return null;
        UUID id = ownerId(pearl);
        return id == null ? null
                : pearl.getServer().getPlayerList().getPlayerByUUID(id);
    }

    public static int throwerDimension(@Nullable EntityLivingBase thrower, int destination) {
        return thrower == null ? destination : thrower.dimension;
    }

    @Nullable
    public static EntityLivingBase resolveThrower(@Nullable EntityLivingBase original, EntityEnderPearl pearl) {
        EntityPlayerMP player = findOwner(pearl);
        return player != null ? player : original;
    }

    public static void writePlayer(EntityPlayerMP player, NBTTagCompound tag) {
        NBTTagList snapshot = snapshot(player);
        if (snapshot.tagCount() == 0) return;
        NBTTagCompound forgeData = tag.getCompoundTag("ForgeData").copy();
        forgeData.setTag(PEARLS, snapshot);
        tag.setTag("ForgeData", forgeData);
    }

    private static NBTTagList snapshot(EntityPlayerMP player) {
        NBTTagList snapshot = player.getEntityData().getTagList(PEARLS, 10).copy();
        for (Map.Entry<EntityEnderPearl, Flight> entry : ACTIVE.entrySet()) {
            EntityEnderPearl pearl = entry.getKey();
            if (!pearl.isDead && entry.getValue().owner.equals(player.getUniqueID())) {
                NBTTagCompound record = pearl.writeToNBT(new NBTTagCompound());
                record.setInteger("Dimension", entry.getValue().world.provider.getDimension());
                snapshot.appendTag(record);
            }
        }
        return snapshot;
    }

    @SubscribeEvent
    public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (!(event.player instanceof EntityPlayerMP)) return;
        EntityPlayerMP player = (EntityPlayerMP) event.player;
        NBTTagList snapshot = snapshot(player);
        if (snapshot.tagCount() > 0) player.getEntityData().setTag(PEARLS, snapshot);
        discardFlights(player);
    }

    @SubscribeEvent
    public static void login(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.player instanceof EntityPlayerMP)) return;
        EntityPlayerMP player = (EntityPlayerMP) event.player;
        NBTTagList snapshot = player.getEntityData().getTagList(PEARLS, 10);
        NBTTagList pending = new NBTTagList();
        for (int index = 0; index < snapshot.tagCount(); index++) {
            NBTTagCompound record = snapshot.getCompoundTagAt(index);
            WorldServer world = player.getServer().getWorld(record.getInteger("Dimension"));
            if (world == null) {
                pending.appendTag(record.copy());
                continue;
            }
            EntityEnderPearl pearl = new EntityEnderPearl(world);
            pearl.readFromNBT(record);
            pearl.forceSpawn = true;
            if (!world.spawnEntity(pearl)) pending.appendTag(record.copy());
            pearl.forceSpawn = false;
        }
        if (pending.tagCount() == 0) player.getEntityData().removeTag(PEARLS);
        else player.getEntityData().setTag(PEARLS, pending);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void death(net.minecraftforge.event.entity.living.LivingDeathEvent event) {
        if (event.getEntityLiving() instanceof EntityPlayerMP) discardFlights((EntityPlayerMP) event.getEntityLiving());
    }

    private static void discardFlights(EntityPlayerMP player) {
        for (Map.Entry<EntityEnderPearl, Flight> entry : new ArrayList<>(ACTIVE.entrySet())) {
            if (entry.getValue().owner.equals(player.getUniqueID())) {
                entry.getKey().setDead();
            }
        }
    }

    @SubscribeEvent
    public static void unload(WorldEvent.Unload event) {
        for (Map.Entry<EntityEnderPearl, Flight> entry : new ArrayList<>(ACTIVE.entrySet())) {
            if (entry.getValue().world == event.getWorld()) release(entry.getKey());
        }
    }

    public static void playTeleportSound(EntityLivingBase player) {
        player.world.playSound(null, player.posX, player.posY, player.posZ,
                SoundEvents.ENTITY_ENDERMEN_TELEPORT, SoundCategory.PLAYERS, 1.0F, 1.0F);
    }

    public static boolean crossDimensionImpact(EntityEnderPearl pearl, RayTraceResult impact) {
        EntityPlayerMP player = findOwner(pearl);
        if (player == null || player.world == pearl.world) return false;
        WorldServer target = (WorldServer) pearl.world;
        if (impact.entityHit != null) impact.entityHit.attackEntityFrom(DamageSource.causeThrownDamage(pearl, player), 0.0F);
        for (int index = 0; index < 32; index++) {
            target.spawnParticle(EnumParticleTypes.PORTAL, pearl.posX, pearl.posY, pearl.posZ,
                    1, 0, 0.5D, 0, 0.3D);
        }
        int dimension = target.provider.getDimension();
        if (player.isEntityAlive() && !player.isPlayerSleeping() && player.connection != null
                && player.connection.getNetworkManager().isChannelOpen() && ForgeHooks.onTravelToDimension(player, dimension)) {
            EnderTeleportEvent event = new EnderTeleportEvent(player, pearl.posX, pearl.posY, pearl.posZ, 5.0F);
            if (!MinecraftForge.EVENT_BUS.post(event)) {
                if (target.getDifficulty() != EnumDifficulty.PEACEFUL && target.getGameRules().getBoolean("doMobSpawning")
                        && target.rand.nextFloat() < 0.05F) {
                    EntityEndermite mite = new EntityEndermite(target);
                    mite.setSpawnedByPlayer(true);
                    mite.setPosition(pearl.posX, pearl.posY, pearl.posZ);
                    target.spawnEntity(mite);
                }
                if (player.isRiding()) player.dismountRidingEntity();
                player.getServer().getPlayerList().transferPlayerToDimension(player, dimension, (world, entity, yaw) ->
                        entity.setPositionAndRotation(event.getTargetX(), event.getTargetY(), event.getTargetZ(),
                                entity.rotationYaw, entity.rotationPitch));
                player.setPositionAndUpdate(event.getTargetX(), event.getTargetY(), event.getTargetZ());
                player.fallDistance = 0.0F;
                player.attackEntityFrom(DamageSource.FALL, event.getAttackDamage());
                playTeleportSound(player);
            }
        }
        pearl.setDead();
        return true;
    }

    private static final class Flight {
        final WorldServer world;
        final ForgeChunkManager.Ticket ticket;
        final UUID owner;
        ChunkPos chunk;

        Flight(WorldServer world, ForgeChunkManager.Ticket ticket, UUID owner) {
            this.world = world;
            this.ticket = ticket;
            this.owner = owner;
        }
    }
}
