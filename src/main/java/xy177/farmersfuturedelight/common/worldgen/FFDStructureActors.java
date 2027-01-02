package xy177.farmersfuturedelight.common.worldgen;

import com.google.common.base.Predicate;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityList;
import net.minecraft.entity.EntityLiving;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagDouble;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.profiler.Profiler;
import net.minecraft.util.Mirror;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.Rotation;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.DimensionType;
import net.minecraft.world.World;
import net.minecraft.world.WorldProvider;
import net.minecraft.world.WorldServer;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraft.world.storage.WorldInfo;
import net.minecraftforge.event.ForgeEventFactory;
import xy177.farmersfuturedelight.common.entity.EntityDrowned;
import xy177.farmersfuturedelight.common.world.biome.FFDChunkBiomes;
import xy177.farmersfuturedelight.common.world.biome.FFDVerticalBiome;
import xy177.farmersfuturedelight.common.world.biome.FFDVerticalBiomeIds;
import xy177.farmersfuturedelight.common.world.biome.FFDVerticalBiomeManager;
import xy177.farmersfuturedelight.core.FFDHeightHooks;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

public final class FFDStructureActors {
    private static final String BIOME = "v", LEGACY_BIOME = "VerticalBiome";
    private FFDStructureActors() {}

    public interface Habitat {
        FFDVerticalBiome verticalBiome(BlockPos pos);
        boolean insideTemple(BlockPos pos);
    }

    public interface ActorTerrain {
        int chunkX();
        int chunkZ();
        int minY();
        int maxYExclusive();
        IBlockState get(int x, int y, int z);
        int surfaceBiomeId(int x, int z);
        long inhabitedTime();
        boolean isEmpty();
    }

    private static final class ChunkTerrain implements ActorTerrain {
        private final WorldServer world;
        private final Chunk chunk;

        ChunkTerrain(WorldServer world, Chunk chunk) {
            if (chunk.getWorld() != world) throw new IllegalArgumentException("Foreign actor world");
            this.world = world;
            this.chunk = chunk;
        }

        @Override public int chunkX() { return chunk.x; }
        @Override public int chunkZ() { return chunk.z; }
        @Override public int minY() { return FFDHeightHooks.minY(world); }
        @Override public int maxYExclusive() { return FFDHeightHooks.maxYExclusive(world); }
        @Override public IBlockState get(int x, int y, int z) { return chunk.getBlockState(new BlockPos(x, y, z)); }
        @Override public int surfaceBiomeId(int x, int z) {
            return Biome.getIdForBiome(FFDChunkBiomes.read(world, chunk, new BlockPos(x, 0, z)));
        }
        @Override public long inhabitedTime() { return chunk.getInhabitedTime(); }
        @Override public boolean isEmpty() { return chunk.isEmpty(); }
    }

    public static void constructing(Entity entity) {
        if (entity.world instanceof ActorWorld) ((ActorWorld) entity.world).constructing(entity);
    }

    public static boolean canMountEntity(Entity rider, Entity vehicle, boolean mounting) {
        if (!(rider.world instanceof ActorWorld) && !(vehicle.world instanceof ActorWorld)) {
            return ForgeEventFactory.canMountEntity(rider, vehicle, mounting);
        }
        if (rider.world != vehicle.world) throw new IllegalArgumentException("Cross-world actor mount");
        ActorWorld context = (ActorWorld) rider.world;
        context.identity(rider);
        context.identity(vehicle);
        return true;
    }

    public static NBTTagCompound prepareEntity(WorldServer world, NBTTagCompound payload, UUID stableId) {
        return prepareEntity(world, (ActorTerrain) null, payload, stableId);
    }

    public static NBTTagCompound prepareEntity(WorldServer world, @Nullable Chunk target, NBTTagCompound payload,
                                               UUID stableId) {
        return prepareEntity(world, target == null ? null : new ChunkTerrain(world, target), payload, stableId);
    }

    public static NBTTagCompound prepareEntity(WorldServer world, @Nullable ActorTerrain target,
                                               NBTTagCompound payload, UUID stableId) {
        Vec3d pos = new Vec3d(payload.getDouble("X"), payload.getDouble("Y"), payload.getDouble("Z"));
        if (!Double.isFinite(pos.x) || !Double.isFinite(pos.y) || !Double.isFinite(pos.z)) {
            throw new IllegalArgumentException("Invalid template entity position");
        }
        ActorWorld context = context(world, target, new BlockPos(pos), stableId, verticalBiome(payload));
        NBTTagCompound data = payload.getCompoundTag("Data").copy();
        Mirror mirror = payload.hasKey("Mirror") ? FFDTransformIds.mirror(payload, "Mirror") : Mirror.NONE;
        Rotation rotation = FFDTransformIds.rotation(payload, "Rotation");
        Entity main = payload.getBoolean("VanillaTemplate")
                ? vanilla(context, data, pos, mirror, rotation, stableId)
                : FFDJigsawEntities.createEntity(context, data, pos, mirror, rotation);
        return context.finish(main, data);
    }

    public static NBTTagCompound prepareDrowned(WorldServer world, BlockPos pos, UUID riderId, UUID mountId) {
        return prepareDrowned(world, null, pos, riderId, mountId, null);
    }

    public static NBTTagCompound prepareDrowned(WorldServer world, @Nullable Chunk target, BlockPos pos,
                                                UUID riderId, UUID mountId) {
        return prepareDrowned(world, target == null ? null : new ChunkTerrain(world, target), pos, riderId, mountId, null);
    }

    public static NBTTagCompound prepareDrowned(WorldServer world, ActorTerrain target, BlockPos pos,
                                                NBTTagCompound payload, UUID riderId, UUID mountId) {
        return prepareDrowned(world, target, pos, riderId, mountId, verticalBiome(payload));
    }

    private static NBTTagCompound prepareDrowned(WorldServer world, @Nullable ActorTerrain target, BlockPos pos,
                                                 UUID riderId, UUID mountId, @Nullable FFDVerticalBiome vertical) {
        if (Objects.requireNonNull(mountId).equals(riderId)) throw new IllegalArgumentException("Duplicate actor ID");
        ActorWorld context = context(world, target, pos, riderId, vertical);
        EntityLiving drowned = FFDOceanStructures.createDrowned(context);
        if (drowned != null) {
            context.requireId(drowned, riderId);
            drowned.enablePersistence();
            drowned.setLocationAndAngles(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D, 0, 0);
            drowned.onInitialSpawn(context.getDifficultyForLocation(pos), null);
            if (drowned instanceof EntityDrowned && !drowned.isRiding()) {
                context.begin(mountId);
                Entity mount = ((EntityDrowned) drowned).createNautilusMount(true, context.rand);
                if (mount != null) {
                    context.requireId(mount, mountId);
                    drowned.startRiding(mount);
                }
            }
        }
        return context.finish(drowned, null);
    }

    static void storeVerticalBiome(NBTTagCompound payload, FFDVerticalBiome biome) {
        byte code = FFDVerticalBiomeIds.code(biome);
        if (code == FFDVerticalBiomeIds.CUSTOM) payload.setString(BIOME, biome.registryName().toString());
        else payload.setByte(BIOME, code);
    }

    public static boolean hasVerticalBiome(NBTTagCompound payload) {
        return payload.hasKey(BIOME) || payload.hasKey(LEGACY_BIOME);
    }

    @Nullable
    static FFDVerticalBiome verticalBiome(NBTTagCompound payload) {
        boolean compact = payload.hasKey(BIOME);
        if (compact && payload.hasKey(LEGACY_BIOME)) throw new IllegalArgumentException("Duplicate actor biome");
        if (compact && payload.hasKey(BIOME, 1)) return FFDVerticalBiomeIds.byCode(payload.getByte(BIOME));
        String key = compact ? BIOME : LEGACY_BIOME;
        if (!payload.hasKey(key)) return null;
        if (!payload.hasKey(key, 8)) throw new IllegalArgumentException("Invalid actor biome");
        String name = payload.getString(key);
        if (name.isEmpty()) return FFDVerticalBiome.NONE;
        FFDVerticalBiome biome = FFDVerticalBiome.byRegistryName(new ResourceLocation(name));
        if (biome == FFDVerticalBiome.NONE) throw new IllegalArgumentException("Unknown actor biome " + name);
        return biome;
    }

    private static ActorWorld context(WorldServer world, @Nullable ActorTerrain target, BlockPos pos, UUID id,
                                      @Nullable FFDVerticalBiome vertical) {
        if (!world.isCallingFromMinecraftThread()) throw new IllegalStateException("Actors require the world thread");
        if (target != null && (target.chunkX() != pos.getX() >> 4 || target.chunkZ() != pos.getZ() >> 4
                || pos.getY() < target.minY() || pos.getY() >= target.maxYExclusive())) {
            throw new IllegalArgumentException("Foreign actor column");
        }
        return new StructureWorld(world, target, Objects.requireNonNull(id), vertical);
    }

    @Nullable
    private static Entity vanilla(ActorWorld world, NBTTagCompound data, Vec3d pos, Mirror mirror,
                                  Rotation rotation, UUID id) {
        data.removeTag("UUID");
        data.setUniqueId("UUID", id);
        data.removeTag("Passengers");
        NBTTagList coordinates = new NBTTagList();
        coordinates.appendTag(new NBTTagDouble(pos.x));
        coordinates.appendTag(new NBTTagDouble(pos.y));
        coordinates.appendTag(new NBTTagDouble(pos.z));
        data.setTag("Pos", coordinates);
        Entity entity = EntityList.createEntityFromNBT(data, world);
        if (entity == null) return null;
        world.requireId(entity, id);
        float yaw = entity.getMirroredYaw(mirror) + (entity.rotationYaw - entity.getRotatedYaw(rotation));
        entity.setLocationAndAngles(pos.x, pos.y, pos.z, yaw, entity.rotationPitch);
        return entity;
    }

    private static UUID derived(UUID parent, String key) {
        return UUID.nameUUIDFromBytes((parent + "/ffd/" + key).getBytes(StandardCharsets.UTF_8));
    }

    private static long seed(UUID id) {
        long bits = id.getMostSignificantBits() ^ Long.rotateLeft(id.getLeastSignificantBits(), 31);
        bits = (bits ^ bits >>> 30) * 0xbf58476d1ce4e5b9L;
        bits = (bits ^ bits >>> 27) * 0x94d049bb133111ebL;
        return bits ^ bits >>> 31;
    }

    private static void stableModifiers(NBTTagCompound tag, @Nullable NBTTagCompound template, UUID id) {
        NBTTagList attributes = tag.getTagList("Attributes", 10);
        for (int i = 0, size = attributes.tagCount(); i < size; i++) {
            NBTTagCompound attribute = attributes.getCompoundTagAt(i);
            NBTTagList modifiers = attribute.getTagList("Modifiers", 10);
            int count = modifiers.tagCount();
            boolean changed = false;
            for (int j = 0; j < count; j++) {
                NBTTagCompound modifier = modifiers.getCompoundTagAt(j);
                String name = modifier.getString("Name");
                if (!"Random spawn bonus".equals(name) && !"Random zombie-spawn bonus".equals(name)
                        && !"Leader zombie bonus".equals(name)) continue;
                if (template != null && suppliedModifier(template, modifier.getUniqueId("UUID"))) continue;
                modifier.setUniqueId("UUID", derived(id, attribute.getString("Name") + "/" + name));
                changed = true;
            }
            if (changed) for (int j = 1; j < count; j++) {
                NBTTagCompound current = modifiers.getCompoundTagAt(j);
                int at = j;
                while (at > 0) {
                    NBTTagCompound previous = modifiers.getCompoundTagAt(at - 1);
                    int order = Integer.compare(previous.getInteger("Operation"), current.getInteger("Operation"));
                    if (order < 0 || order == 0 && previous.getUniqueId("UUID").compareTo(current.getUniqueId("UUID")) <= 0) break;
                    modifiers.set(at--, previous);
                }
                if (at != j) modifiers.set(at, current);
            }
        }
    }

    private static boolean suppliedModifier(NBTTagCompound template, UUID id) {
        NBTTagList attributes = template.getTagList("Attributes", 10);
        for (int i = 0, size = attributes.tagCount(); i < size; i++) {
            NBTTagList modifiers = attributes.getCompoundTagAt(i).getTagList("Modifiers", 10);
            for (int j = 0, count = modifiers.tagCount(); j < count; j++) {
                if (id.equals(modifiers.getCompoundTagAt(j).getUniqueId("UUID"))) return true;
            }
        }
        return false;
    }

    private static final class Identity {
        final Entity entity;
        final UUID id;
        boolean spawned;
        Identity vehicle;
        List<Entity> passengers;
        NBTTagCompound data;

        Identity(Entity entity, UUID id) {
            this.entity = entity;
            this.id = id;
        }
    }

    static abstract class ActorWorld extends World implements Habitat {
        final UUID primary;
        private final String namespace;
        private final Reference2ObjectOpenHashMap<Entity, Identity> identities = new Reference2ObjectOpenHashMap<>(2);
        private UUID next;
        private int sequence;

        ActorWorld(WorldInfo info, WorldProvider provider, UUID id, String namespace) {
            super(null, info, provider, new Profiler(), false);
            primary = id;
            this.namespace = namespace;
        }

        void begin(UUID id) {
            next = id;
            rand.setSeed(seed(id) ^ 0x9e3779b97f4a7c15L);
        }

        void constructing(Entity entity) {
            UUID id = next == null ? derived(primary, namespace + sequence++) : next;
            next = null;
            identities.put(entity, new Identity(entity, id));
            entity.setUniqueId(id);
            entity.rand.setSeed(seed(id));
        }

        private Identity identity(Entity entity) {
            Identity identity = identities.get(entity);
            if (identity == null) throw new IllegalArgumentException("Foreign companion");
            if (entity.world != this || !identity.id.equals(entity.getUniqueID())) {
                throw new IllegalStateException("Invalid actor identity " + identity.id);
            }
            return identity;
        }

        void requireId(Entity entity, UUID id) {
            if (!id.equals(identity(entity).id)) throw new IllegalStateException("Invalid actor identity " + id);
        }

        @Override
        public boolean spawnEntity(@Nonnull Entity entity) {
            if (entity == null || entity.isDead) return false;
            Identity identity = identity(entity);
            if (identity.spawned) return false;
            identity.spawned = true;
            loadedEntityList.add(entity);
            entitiesById.addKey(entity.getEntityId(), entity);
            return true;
        }

        @Override public void loadEntities(Collection<Entity> entities) {
            for (Entity entity : entities) spawnEntity(entity);
        }

        @Override
        public boolean addWeatherEffect(@Nonnull Entity entity) {
            throw new IllegalStateException("Weather effects cannot be stored as structure actors");
        }

        NBTTagCompound finish(@Nullable Entity main, @Nullable NBTTagCompound template) {
            if (main != null) requireId(main, primary);
            return serialize(main, template, main != null);
        }

        final NBTTagCompound finishSpawns() {
            return serialize(null, null, true);
        }

        private NBTTagCompound serialize(@Nullable Entity main, @Nullable NBTTagCompound template, boolean includeSpawns) {
            NBTTagCompound result = new NBTTagCompound();
            NBTTagList actors = new NBTTagList();
            result.setTag("Actors", actors);
            if (!includeSpawns || main == null && loadedEntityList.isEmpty()) return result;
            ObjectArrayList<Identity> ordered = new ObjectArrayList<>(identities.size());
            if (main != null) collect(main, ordered);
            for (int i = 0, count = loadedEntityList.size(); i < count; i++) {
                Entity actor = loadedEntityList.get(i);
                if (!actor.isDead) collect(actor, ordered);
            }
            int count = ordered.size();
            ObjectOpenHashSet<UUID> unique = count > 1 ? new ObjectOpenHashSet<>(count) : null;
            Object[] all = ordered.elements();
            for (int i = 0; i < count; i++) {
                Identity actor = (Identity) all[i];
                if (unique != null && !unique.add(actor.id)) throw new IllegalStateException("Duplicate actor " + actor.id);
                if (actor.vehicle == null) {
                    NBTTagCompound data = new NBTTagCompound();
                    if (!actor.entity.writeToNBTAtomically(data)) throw new IllegalStateException("Unsaveable actor " + actor.id);
                    split(actor, data);
                }
            }
            for (int i = 0; i < count; i++) {
                Identity actor = (Identity) all[i];
                if (actor.data == null) throw new IllegalStateException("Unresolved actor vehicle " + actor.id);
                stableModifiers(actor.data, actor.entity == main ? template : null, actor.id);
                NBTTagCompound entry = new NBTTagCompound();
                entry.setTag("Data", actor.data);
                if (actor.vehicle != null) entry.setUniqueId("Vehicle", actor.vehicle.id);
                actors.appendTag(entry);
            }
            return result;
        }

        private void split(Identity actor, NBTTagCompound data) {
            if (actor.data != null || !actor.id.equals(data.getUniqueId("UUID"))) {
                throw new IllegalStateException("Invalid actor serialization " + actor.id);
            }
            actor.data = data;
            int count = actor.passengers.size();
            if (count == 0 && !data.hasKey("Passengers")) return;
            NBTTagList children = data.getTagList("Passengers", 10);
            if (count != children.tagCount()) throw new IllegalStateException("Missing actor passenger");
            data.removeTag("Passengers");
            for (int i = 0; i < count; i++) {
                Identity passenger = identities.get(actor.passengers.get(i));
                if (passenger.vehicle != actor) throw new IllegalStateException("Inconsistent actor vehicle " + passenger.id);
                split(passenger, children.getCompoundTagAt(i));
            }
        }

        private Identity collect(Entity entity, ObjectArrayList<Identity> ordered) {
            Identity actor = identity(entity);
            if (actor.passengers != null) return actor;
            actor.passengers = entity.getPassengers();
            ordered.add(actor);
            Entity vehicle = entity.getRidingEntity();
            if (vehicle != null) actor.vehicle = collect(vehicle, ordered);
            for (Entity passenger : actor.passengers) collect(passenger, ordered);
            return actor;
        }

        @Override
        public <T extends Entity> List<T> getEntitiesWithinAABB(@Nonnull Class<? extends T> type, @Nonnull AxisAlignedBB box,
                                                                          @Nullable Predicate<? super T> filter) {
            ObjectArrayList<T> result = new ObjectArrayList<>();
            for (int i = 0, size = loadedEntityList.size(); i < size; i++) {
                Entity actor = loadedEntityList.get(i);
                if (!type.isInstance(actor) || !actor.getEntityBoundingBox().intersects(box)) continue;
                result.add(type.cast(actor));
            }
            int count = result.size();
            Object[] actors = result.elements();
            if (count > 1) Arrays.sort(actors, 0, count, ActorWorld::compareSections);
            if (filter != null) {
                int accepted = 0;
                for (int i = 0; i < count; i++) {
                    if (filter.apply(type.cast(actors[i]))) actors[accepted++] = actors[i];
                }
                if (accepted < count) result.removeElements(accepted, count);
            }
            return result;
        }

        private static int compareSections(Object left, Object right) {
            Entity a = (Entity) left, b = (Entity) right;
            int order = Integer.compare(MathHelper.floor(a.posX) >> 4, MathHelper.floor(b.posX) >> 4);
            if (order == 0) order = Integer.compare(MathHelper.floor(a.posZ) >> 4, MathHelper.floor(b.posZ) >> 4);
            return order == 0 ? Integer.compare(MathHelper.floor(a.posY) >> 4, MathHelper.floor(b.posY) >> 4) : order;
        }

        @Override
        public List<Entity> getEntitiesInAABBexcluding(@Nullable Entity ignored, @Nonnull AxisAlignedBB box,
                                                                 @Nullable Predicate<? super Entity> filter) {
            return getEntitiesWithinAABB(Entity.class, box, entity -> entity != ignored && (filter == null || filter.apply(entity)));
        }

        @Override protected IChunkProvider createChunkProvider() {
            throw new UnsupportedOperationException("No actor chunk generator");
        }

        @Override public Chunk getChunkFromChunkCoords(int x, int z) {
            throw new UnsupportedOperationException("Live chunks are unavailable during actor preparation");
        }

        @Override
        public boolean setBlockState(@Nonnull BlockPos pos, @Nonnull IBlockState state, int flags) {
            throw new UnsupportedOperationException("Actors cannot edit terrain during preparation");
        }

        @Override
        public Biome getBiomeForCoordsBody(@Nonnull BlockPos pos) {
            return getBiome(pos);
        }
    }

    private static final class StructureWorld extends ActorWorld {
        private final WorldServer source;
        @Nullable private final ActorTerrain target;
        @Nullable private final FFDVerticalBiome vertical;
        private final Calendar date;
        private final float moonPhase;

        StructureWorld(WorldServer source, @Nullable ActorTerrain target, UUID id, @Nullable FFDVerticalBiome vertical) {
            super(new WorldInfo(new WorldSettings(source.getWorldInfo())
                    .setGeneratorOptions(source.getWorldInfo().getGeneratorOptions()), source.getWorldInfo().getWorldName()),
                    new Provider(source.provider), id, "companion/");
            this.source = source;
            this.target = target;
            this.vertical = vertical;
            date = (Calendar) source.getCurrentDate().clone();
            moonPhase = source.getCurrentMoonPhaseFactor();
            worldInfo.setWorldTime(source.getWorldTime());
            worldInfo.setWorldTotalTime(source.getTotalWorldTime());
            worldInfo.setDifficulty(source.getDifficulty());
            worldInfo.setRaining(source.getWorldInfo().isRaining());
            worldInfo.setThundering(source.getWorldInfo().isThundering());
            getGameRules().readFromNBT(source.getGameRules().writeToNBT());
            setSeaLevel(source.getSeaLevel());
            provider.setWorld(this);
            begin(id);
        }

        @Nullable
        private Chunk loaded(int x, int z) {
            return source.getChunkProvider().id2ChunkMap.get(ChunkPos.asLong(x, z));
        }

        private void requireTarget(BlockPos pos) {
            if (target.chunkX() != pos.getX() >> 4 || target.chunkZ() != pos.getZ() >> 4) {
                throw new IllegalStateException("Actor read outside frozen terrain at " + pos);
            }
        }

        @Override protected boolean isChunkLoaded(int x, int z, boolean allowEmpty) {
            if (target != null) return target.chunkX() == x && target.chunkZ() == z && (allowEmpty || !target.isEmpty());
            Chunk chunk = loaded(x, z);
            return chunk != null && (allowEmpty || !chunk.isEmpty());
        }

        @Override
        public IBlockState getBlockState(@Nonnull BlockPos pos) {
            if (target != null) {
                requireTarget(pos);
                int y = pos.getY();
                return y < target.minY() || y >= target.maxYExclusive() ? Blocks.AIR.getDefaultState()
                        : target.get(pos.getX(), y, pos.getZ());
            }
            if (pos.getY() < FFDHeightHooks.minY(source) || pos.getY() >= FFDHeightHooks.maxYExclusive(source)) {
                return Blocks.AIR.getDefaultState();
            }
            Chunk chunk = loaded(pos.getX() >> 4, pos.getZ() >> 4);
            if (chunk == null) throw new IllegalStateException("Unavailable actor terrain at " + pos);
            return chunk.getBlockState(pos);
        }

        @Override
        public Biome getBiome(@Nonnull BlockPos pos) {
            if (target == null) return FFDChunkBiomes.read(source, pos);
            requireTarget(pos);
            int id = target.surfaceBiomeId(pos.getX(), pos.getZ());
            Biome biome = Biome.getBiome(id);
            if (biome == null) throw new IllegalStateException("Unknown actor surface biome " + id);
            return biome;
        }

        @Override public FFDVerticalBiome verticalBiome(BlockPos pos) {
            if (target != null) requireTarget(pos);
            if (vertical != null) return vertical;
            if (target != null && !(target instanceof ChunkTerrain)) {
                throw new IllegalStateException("Missing frozen actor vertical biome at " + pos);
            }
            return FFDVerticalBiomeManager.getBiome(source, pos);
        }

        @Override public boolean insideTemple(BlockPos pos) {
            FFDStructureQueries.Binding binding = FFDStructureQueries.binding(source, "Temple");
            return binding != null && binding.inside("Temple", "", pos, false);
        }

        @Override public Calendar getCurrentDate() { return date; }
        @Override public float getCurrentMoonPhaseFactor() { return moonPhase; }

        @Override
        public DifficultyInstance getDifficultyForLocation(@Nonnull BlockPos pos) {
            if (target != null) {
                requireTarget(pos);
                return new DifficultyInstance(getDifficulty(), getWorldTime(), target.inhabitedTime(), moonPhase);
            }
            Chunk chunk = loaded(pos.getX() >> 4, pos.getZ() >> 4);
            return new DifficultyInstance(getDifficulty(), getWorldTime(), chunk == null ? 0 : chunk.getInhabitedTime(),
                    chunk == null ? 0.0F : getCurrentMoonPhaseFactor());
        }
    }

    private static final class Provider extends WorldProvider {
        private final WorldProvider source;

        Provider(WorldProvider source) {
            this.source = source;
            setDimension(source.getDimension());
        }

        @Override protected void init() {
            nether = source.isNether();
            hasSkyLight = source.hasSkyLight();
            doesWaterVaporize = source.doesWaterVaporize();
            biomeProvider = source.getBiomeProvider();
        }

        @Override public boolean isSurfaceWorld() { return source.isSurfaceWorld(); }
        @Override public DimensionType getDimensionType() { return source.getDimensionType(); }
        @Override public int getHeight() { return source.getHeight(); }
        @Override public int getActualHeight() { return source.getActualHeight(); }
    }
}
