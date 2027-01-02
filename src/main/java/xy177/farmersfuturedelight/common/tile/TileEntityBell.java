package xy177.farmersfuturedelight.common.tile;

import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.passive.EntityVillager;
import net.minecraft.init.MobEffects;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.potion.PotionEffect;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.ITickable;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import xy177.farmersfuturedelight.common.FFDConfig;
import xy177.farmersfuturedelight.common.block.BlockBell;
import xy177.farmersfuturedelight.common.raid.FFDRaidCaptains;
import xy177.farmersfuturedelight.common.raid.FFDRaidVillagers;
import xy177.farmersfuturedelight.common.registry.FFDRaidContent;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Supplier;

public class TileEntityBell extends TileEntity implements ITickable {
    private static final ThreadLocal<Scope> OBSERVERS = new ThreadLocal<>();
    private static final String MANAGED_RING = "FFDManagedRing";
    private int ticks;
    private boolean shaking;
    private boolean powered;
    private EnumFacing direction = EnumFacing.NORTH;
    private long lastRingTimestamp;
    private List<EntityLivingBase> nearbyEntities;
    @Nullable
    private List<UUID> restoredCache;
    private boolean resonating;
    private int resonationTicks;
    private boolean managedRing;

    public static <T> T withObserver(WorldServer world, Observer observer, Supplier<T> action) {
        requireOwner(world);
        Scope parent = OBSERVERS.get();
        OBSERVERS.set(new Scope(world, Objects.requireNonNull(observer), parent));
        try {
            return action.get();
        } finally {
            if (parent == null) OBSERVERS.remove();
            else OBSERVERS.set(parent);
        }
    }

    public static boolean hasObserver(World world) {
        return observer(world) != null;
    }

    @Nullable
    private static Observer observer(World world) {
        for (Scope scope = OBSERVERS.get(); scope != null; scope = scope.parent) {
            if (scope.world == world) return scope.observer;
        }
        return null;
    }

    private static void requireOwner(World world) {
        if (!(world instanceof WorldServer) || !((WorldServer) world).isCallingFromMinecraftThread()) {
            throw new IllegalStateException("Bell capture and recovery require the world thread");
        }
    }

    private static NBTTagCompound writeRingState(EnumFacing direction, int ticks, boolean shaking, long lastRing,
                                                 boolean hasCache, List<UUID> ids, boolean resonating,
                                                 int resonationTicks, boolean powered) {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setInteger("Direction", direction.getIndex());
        tag.setInteger("Ticks", ticks);
        tag.setBoolean("Shaking", shaking);
        tag.setLong("LastRingTimestamp", lastRing);
        tag.setBoolean("HasCache", hasCache);
        if (hasCache) {
            NBTTagList cache = new NBTTagList();
            for (UUID id : ids) {
                NBTTagCompound entry = new NBTTagCompound();
                entry.setUniqueId("UUID", id);
                cache.appendTag(entry);
            }
            tag.setTag("Cache", cache);
        }
        tag.setBoolean("Resonating", resonating);
        tag.setInteger("ResonationTicks", resonationTicks);
        tag.setBoolean("Powered", powered);
        return tag;
    }

    private static List<UUID> entityIds(List<EntityLivingBase> entities) {
        List<UUID> ids = new ArrayList<>(entities.size());
        for (EntityLivingBase entity : entities) ids.add(entity.getUniqueID());
        return ids;
    }

    private static void glow(EntityLivingBase entity) {
        entity.addPotionEffect(new PotionEffect(MobEffects.GLOWING, 60));
    }

    @Override
    public boolean shouldRefresh(@Nonnull World world, @Nonnull BlockPos pos, IBlockState oldState, IBlockState newState) {
        return oldState.getBlock() != newState.getBlock();
    }

    public void ring(EnumFacing hitDirection) {
        direction = hitDirection;
        ticks = 0;
        shaking = true;
        world.addBlockEvent(pos, world.getBlockState(pos).getBlock(), 1,
            hitDirection.getIndex());
        if (managedRing && !world.isRemote) world.markChunkDirty(pos, this);
    }

    public boolean isPowered() {
        return powered;
    }

    public void setPowered(boolean value) {
        powered = value;
        markDirty();
    }

    @Override
    public void onLoad() {
        if (!world.isRemote && getBlockType()
            instanceof BlockBell) {
            ((BlockBell) getBlockType()).updatePower(
                    world, pos, world.getBlockState(pos));
        }
    }

    @Override
    public NBTTagCompound writeToNBT(@Nonnull NBTTagCompound tag) {
        super.writeToNBT(tag);
        tag.setBoolean("Powered", powered);
        if (managedRing) tag.setTag(MANAGED_RING, saveRingState());
        return tag;
    }

    @Override
    public void readFromNBT(@Nonnull NBTTagCompound tag) {
        super.readFromNBT(tag);
        powered = tag.getBoolean("Powered");
        managedRing = tag.hasKey(MANAGED_RING, 10);
        if (managedRing) readRingState(tag.getCompoundTag(MANAGED_RING));
    }

    public boolean hasManagedRing() { return managedRing; }

    @Override
    public boolean receiveClientEvent(int eventId, int parameter) {
        if (eventId != 1) {
            return super.receiveClientEvent(eventId, parameter);
        }
        Observer observer = observer(world);
        if (observer != null) {
            PreparedRing ring = prepareRing(parameter);
            observer.beforeRing(this, ring);
            applyRing(ring);
            return true;
        }
        direction = EnumFacing.getFront(parameter);
        updateEntities();
        resonationTicks = 0;
        ticks = 0;
        shaking = true;
        if (managedRing && !world.isRemote) world.markChunkDirty(pos, this);
        return true;
    }

    /**
     * Prepare event 1 on the owner thread. Results are valid for immediate, same-tick delivery.
     */
    public PreparedRing prepareRing(int parameter) {
        requireOwner(world);
        long now = world.getTotalWorldTime();
        EnumFacing hit = EnumFacing.getFront(parameter);
        boolean refresh = needsCache(now);
        List<EntityLivingBase> cache = refresh ? queryEntities() : cachedEntities();
        List<EntityVillager> villagers = new ArrayList<>();
        for (EntityLivingBase entity : cache) {
            if (entity instanceof EntityVillager && withinRange(entity, 32.0D)) {
                villagers.add((EntityVillager) entity);
            }
        }
        NBTTagCompound after = writeRingState(hit, 0, true, refresh ? now : lastRingTimestamp,
            true, refresh ? entityIds(cache) : cacheIds(), resonating, 0, powered);
        return new PreparedRing(this, now, hit, refresh, cache, villagers, after);
    }

    public void applyRing(PreparedRing ring) {
        requireOwner(world);
        if (ring.bell != this || ring.applied || ring.now != world.getTotalWorldTime()) {
            throw new IllegalStateException("Bell preparation is stale or already applied");
        }
        ring.applied = true;
        direction = ring.direction;
        if (ring.refreshCache) {
            lastRingTimestamp = ring.now;
            nearbyEntities = ring.cache;
            restoredCache = null;
        }
        for (EntityVillager villager : ring.villagers) FFDRaidVillagers.heardBell(villager, ring.now);
        resonationTicks = 0;
        ticks = 0;
        shaking = true;
        managedRing = true;
        world.markChunkDirty(pos, this);
    }

    public NBTTagCompound ringState() {
        requireOwner(world);
        return saveRingState();
    }

    private NBTTagCompound saveRingState() {
        return writeRingState(direction, ticks, shaking, lastRingTimestamp, hasCache(), cacheIds(),
            resonating, resonationTicks, powered);
    }

    /**
     * Reinstall the owner's saved state. Cache members resolve from loaded entities by UUID.
     */
    public void restoreRingState(NBTTagCompound tag) {
        if (world != null) requireOwner(world);
        readRingState(tag);
        managedRing = true;
    }

    private void readRingState(NBTTagCompound tag) {
        direction = EnumFacing.getFront(tag.getInteger("Direction"));
        ticks = tag.getInteger("Ticks");
        shaking = tag.getBoolean("Shaking");
        lastRingTimestamp = tag.getLong("LastRingTimestamp");
        nearbyEntities = null;
        restoredCache = null;
        if (tag.getBoolean("HasCache")) {
            NBTTagList cache = tag.getTagList("Cache", 10);
            restoredCache = new ArrayList<>(cache.tagCount());
            for (int i = 0; i < cache.tagCount(); i++) {
                NBTTagCompound entry = cache.getCompoundTagAt(i);
                if (entry.hasUniqueId("UUID")) restoredCache.add(entry.getUniqueId("UUID"));
            }
        }
        resonating = tag.getBoolean("Resonating");
        resonationTicks = tag.getInteger("ResonationTicks");
        powered = tag.getBoolean("Powered");
    }

    @Override
    public void update() {
        boolean changed = tickPending();
        FFDActiveBlockTicks.Gate gate = changed ? FFDActiveBlockTicks.gate(world) : null;
        if (gate != null && !gate.beforeTick(this)) return;
        tickRing();
        if (changed && managedRing && !world.isRemote) world.markChunkDirty(pos, this);
        if (gate != null) gate.afterTick(this);
    }

    boolean tickPending() {
        return shaking || resonating;
    }

    private void tickRing() {
        if (shaking && ++ticks >= 50) {
            ticks = 0;
            shaking = false;
        }
        if (ticks >= 5 && resonationTicks == 0 && hasNearbyRaider()) {
            resonating = true;
            world.playSound(null, pos, FFDRaidContent.BELL_RESONATE,
                    SoundCategory.BLOCKS, 1.0F, 1.0F);
        }
        if (resonating) {
            if (resonationTicks < 40) resonationTicks++;
            else {
                Observer observer = observer(world);
                if (observer == null) finishResonating();
                else {
                    List<EntityLivingBase> targets = resonationTargets();
                    observer.beforeResonation(this, targets);
                    for (EntityLivingBase entity : targets) glow(entity);
                }
                resonating = false;
                if (observer != null) observer.afterResonation(this, ringState());
            }
        }
    }

    public void updateEntities() {
        long now = world.getTotalWorldTime();
        if (needsCache(now)) {
            lastRingTimestamp = now;
            nearbyEntities = queryEntities();
            restoredCache = null;
        }
        if (!world.isRemote) {
            for (EntityLivingBase entity : cachedEntities()) {
                if (entity instanceof EntityVillager && withinRange(entity, 32.0D)) {
                    FFDRaidVillagers.heardBell((EntityVillager) entity, now);
                }
            }
        }
    }

    private boolean hasCache() {
        return nearbyEntities != null || restoredCache != null;
    }

    private boolean needsCache(long now) {
        return !hasCache() || now > lastRingTimestamp + 60L;
    }

    private List<EntityLivingBase> queryEntities() {
        return world.getEntitiesWithinAABB(EntityLivingBase.class,
            new AxisAlignedBB(pos).grow(Math.max(48.0D, FFDConfig.bellRaidHighlightRange)));
    }

    private List<EntityLivingBase> cachedEntities() {
        if (nearbyEntities != null) return nearbyEntities;
        if (restoredCache == null || !(world instanceof WorldServer)) return Collections.emptyList();
        List<EntityLivingBase> loaded = new ArrayList<>(restoredCache.size());
        WorldServer server = (WorldServer) world;
        for (UUID id : restoredCache) {
            Entity entity = server.getEntityFromUuid(id);
            if (entity instanceof EntityLivingBase) loaded.add((EntityLivingBase) entity);
        }
        return loaded;
    }

    /**
     * Reads the existing selection or resolves its saved UUIDs without a fresh spatial query.
     */
    public List<EntityLivingBase> activityCache() {
        requireOwner(world);
        return Collections.unmodifiableList(new ArrayList<>(cachedEntities()));
    }

    private List<UUID> cacheIds() {
        return restoredCache == null ? entityIds(cachedEntities()) : restoredCache;
    }

    public boolean hasNearbyRaider() {
        for (EntityLivingBase entity : cachedEntities()) {
            if (withinRange(entity, 32.0D) && FFDRaidCaptains.isRaider(entity)) return true;
        }
        return false;
    }

    /**
     * Read-only recipients at the delayed effect boundary. Contains live owner-thread references.
     */
    public List<EntityLivingBase> resonationTargets() {
        requireOwner(world);
        List<EntityLivingBase> targets = new ArrayList<>();
        for (EntityLivingBase entity : cachedEntities()) {
            if (withinRange(entity, FFDConfig.bellRaidHighlightRange) && FFDRaidCaptains.isRaider(entity)) {
                targets.add(entity);
            }
        }
        return Collections.unmodifiableList(targets);
    }

    public boolean withinRange(EntityLivingBase entity, double range) {
        return entity.isEntityAlive() && !entity.isDead && entity.getDistanceSqToCenter(pos) < range * range;
    }

    public void finishResonating() {
        List<EntityLivingBase> cache = cachedEntities();
        if (cache.isEmpty()) return;
        int nearbyCount = 0;
        for (EntityLivingBase entity : cache) {
            if (entity.getDistanceSqToCenter(pos)
                    < FFDConfig.bellRaidHighlightRange * FFDConfig.bellRaidHighlightRange) nearbyCount++;
        }
        int color = 16700985;
        int particles = Math.max(3, Math.min(15, (nearbyCount - 21) / -2));
        for (EntityLivingBase entity : cache) {
            if (!withinRange(entity, FFDConfig.bellRaidHighlightRange)
                || !FFDRaidCaptains.isRaider(entity)) continue;
            if (!world.isRemote) {
                glow(entity);
                continue;
            }
            double deltaX = entity.posX - pos.getX();
            double deltaZ = entity.posZ - pos.getZ();
            double distance = Math.sqrt(deltaX * deltaX + deltaZ * deltaZ);
            if (distance < 1.0E-7D) continue;
            for (int index = 0; index < particles; index++) {
                color += 5;
                world.spawnParticle(EnumParticleTypes.SPELL_MOB,
                        pos.getX() + 0.5D + deltaX / distance, pos.getY() + 0.5D,
                        pos.getZ() + 0.5D + deltaZ / distance,
                        ((color >> 16) & 255) / 255.0D,
                        ((color >> 8) & 255) / 255.0D, (color & 255) / 255.0D);
            }
        }
    }

    public interface Observer {
        /**
         * Reserve or record the prepared action. The event handler delivers it after this returns.
         */
        void beforeRing(TileEntityBell bell, PreparedRing ring);

        default void beforeResonation(TileEntityBell bell, List<EntityLivingBase> targets) {
        }

        default void afterResonation(TileEntityBell bell, NBTTagCompound after) {
        }
    }

    private static final class Scope {
        final WorldServer world;
        final Observer observer;
        @Nullable
        final Scope parent;

        Scope(WorldServer world, Observer observer, @Nullable Scope parent) {
            this.world = world;
            this.observer = observer;
            this.parent = parent;
        }
    }

    public static final class PreparedRing {
        private final TileEntityBell bell;
        private final long now;
        private final EnumFacing direction;
        private final boolean refreshCache;
        private final List<EntityLivingBase> cache;
        private final List<EntityVillager> villagers;
        private final NBTTagCompound after;
        private boolean applied;

        private PreparedRing(TileEntityBell bell, long now, EnumFacing direction, boolean refreshCache,
                             List<EntityLivingBase> cache, List<EntityVillager> villagers, NBTTagCompound after) {
            this.bell = bell;
            this.now = now;
            this.direction = direction;
            this.refreshCache = refreshCache;
            this.cache = cache;
            this.villagers = villagers;
            this.after = after;
        }

        public long heardBellTime() {
            return now;
        }

        public List<UUID> villagers() {
            List<UUID> ids = new ArrayList<>(villagers.size());
            for (EntityVillager villager : villagers) {
                if (villager.getClass() == EntityVillager.class) ids.add(villager.getUniqueID());
            }
            return Collections.unmodifiableList(ids);
        }

        /**
         * Includes live villager subclasses reached by the native loop.
         */
        public List<EntityVillager> villagerEntities() {
            return Collections.unmodifiableList(villagers);
        }

        public List<EntityLivingBase> cachedEntities() {
            return Collections.unmodifiableList(new ArrayList<>(cache));
        }

        public NBTTagCompound after() {
            return after.copy();
        }
    }

    public float getTicks(float partialTicks) {
        return ticks + partialTicks;
    }

    public EnumFacing getDirection() {
        return shaking ? direction : null;
    }
}
