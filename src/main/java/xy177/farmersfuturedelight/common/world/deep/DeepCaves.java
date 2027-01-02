package xy177.farmersfuturedelight.common.world.deep;

import it.unimi.dsi.fastutil.objects.ObjectIterator;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.NetHandlerPlayServer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.DimensionType;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.gen.IChunkGenerator;
import net.minecraftforge.common.DimensionManager;
import net.minecraftforge.common.util.ITeleporter;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.Event;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.PlayerEvent;
import org.apache.logging.log4j.LogManager;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.FFDConfig;
import xy177.farmersfuturedelight.common.FFDConfiguration;
import xy177.farmersfuturedelight.common.world.modern.ModernProtoChunk;
import xy177.farmersfuturedelight.core.FFDHeightHooks;

import javax.annotation.Nullable;
import java.io.File;
import java.util.Objects;

@Mod.EventBusSubscriber(modid = FarmerFutureDelight.MODID)
public final class DeepCaves {
    public static final int OFFSET = ModernProtoChunk.DEEP_CAVES_OFFSET;
    public static final int ROOF = ModernProtoChunk.DEEP_CAVES_ROOF + OFFSET;
    public static final int TOP = ModernProtoChunk.DEEP_CAVES_TOP + OFFSET;
    public static final BlockPos ENTRANCE = new BlockPos(8, ROOF - 2, 8);
    private static final String RETURN_POS = "FFDDeepCavesReturn";
    private static final String NON_CAVES_AND_CLIFFS = "NON_CAVES_AND_CLIFFS";
    private static final String ALL_WORLD_TYPES = "ALL";
    private static final Reference2ObjectOpenHashMap<WorldServer, Binding> BINDINGS = new Reference2ObjectOpenHashMap<>();
    private static final Reference2ObjectOpenHashMap<EntityPlayerMP, Transfer> TRANSFERS = new Reference2ObjectOpenHashMap<>();
    private static DimensionType dimensionType;
    private static boolean bedrockEntryEnabled;
    private static boolean allowAllWorldTypes;

    private DeepCaves() { }

    public static void register(File configDirectory) {
        FFDConfiguration config = FFDConfig.configuration();
        String category = FFDConfiguration.DEEP_CAVES;
        boolean enabled = config.getBoolean("deepCavesEnabled", category, true,
                "启用深洞维度。客户端和服务端使用相同值，重启后生效。");
        bedrockEntryEnabled = config.getBoolean("deepCavesBedrockEntry", category, true,
                "潜行右击主世界底层基岩可进入深洞。重启后生效。");
        String scope = config.getString("deepCavesEntryScope", category, NON_CAVES_AND_CLIFFS,
                "深洞入口适用的主世界类型。", new String[]{NON_CAVES_AND_CLIFFS, ALL_WORLD_TYPES});
        allowAllWorldTypes = ALL_WORLD_TYPES.equals(scope);
        if (config.hasChanged()) config.save();

        if (!enabled) return;
        int id = FFDConfig.deepCavesDimensionId;
        if (DimensionManager.isDimensionRegistered(id)) {
            LogManager.getLogger("FFD Deep Caves").error(
                    "Dimension ID {} is occupied. Set deepCavesDimensionId to a free ID and restart.", id);
            return;
        }
        dimensionType = DimensionType.register(FarmerFutureDelight.MODID + ":deep_caves",
                "_ffd_deep_caves", id, WorldProviderDeepCaves.class, false);
        DimensionManager.registerDimension(id, dimensionType);
    }

    static DimensionType type() {
        return dimensionType;
    }

    public static boolean isDeepCaves(World world) {
        return world != null && world.provider instanceof WorldProviderDeepCaves;
    }

    public static boolean isNativeGenerator(IChunkGenerator generator) {
        return generator instanceof ChunkGeneratorDeepCaves;
    }

    @FunctionalInterface
    public interface Transfers {
        boolean begin(Transfer transfer);
    }

    @FunctionalInterface
    public interface Change {
        void change(int dimension, ITeleporter teleporter);
    }

    public enum Status { MORE, READY, FAILED, CANCELLED }

    public static Binding bind(WorldServer target, Transfers handler) {
        if (!target.isCallingFromMinecraftThread()) throw new IllegalStateException("Off-thread cave transfer binding");
        synchronized (BINDINGS) {
            if (BINDINGS.containsKey(target)) throw new IllegalStateException("Cave transfers already bound");
            Binding binding = new Binding(target, Objects.requireNonNull(handler));
            BINDINGS.put(target, binding);
            return binding;
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void unload(WorldEvent.Unload event) {
        if (event.getWorld() instanceof WorldServer) unbind((WorldServer) event.getWorld());
    }

    private static void unbind(WorldServer world) {
        synchronized (BINDINGS) {
            Binding binding = BINDINGS.remove(world);
            if (binding != null) binding.handler = null;
            for (ObjectIterator<Transfer> it = TRANSFERS.values().iterator(); it.hasNext();) {
                Transfer transfer = it.next();
                if (transfer.source == world || transfer.target == world) {
                    it.remove();
                    transfer.retire(Status.CANCELLED);
                }
            }
        }
    }

    @SubscribeEvent
    public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        invalidate(event.player);
    }

    @SubscribeEvent
    public static void changedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        invalidate(event.player);
    }

    @SubscribeEvent
    public static void replaced(net.minecraftforge.event.entity.player.PlayerEvent.Clone event) {
        invalidate(event.getOriginal());
    }

    private static void invalidate(EntityPlayer player) {
        synchronized (BINDINGS) {
            Transfer transfer = TRANSFERS.remove(player);
            if (transfer != null) transfer.retire(Status.CANCELLED);
        }
    }

    public static final class Binding implements AutoCloseable {
        private final Thread owner = Thread.currentThread();
        private final WorldServer target;
        private Transfers handler;

        private Binding(WorldServer target, Transfers handler) {
            this.target = target;
            this.handler = handler;
        }

        private void checkOwner() {
            if (Thread.currentThread() != owner) throw new IllegalStateException("Cave transfers require the world thread");
        }

        @Override public void close() {
            checkOwner();
            if (handler != null) unbind(target);
        }
    }

    public static final class Search {
        private final BlockPos center;
        private final boolean surface;
        private final int radius, below, above, count;
        private final long[] columns = new long[9];

        private Search(BlockPos center, int radius, int below, int above, boolean surface) {
            this.center = center.toImmutable();
            this.radius = radius;
            this.below = below;
            this.above = above;
            this.surface = surface;
            int x = center.getX(), z = center.getZ();
            int cx = x >> 4, cz = z >> 4;
            columns[0] = ChunkPos.asLong(cx, cz);
            int n = 1;
            for (int j = (z - radius) >> 4; j <= (z + radius) >> 4; j++) {
                for (int i = (x - radius) >> 4; i <= (x + radius) >> 4; i++) {
                    if (i == cx && j == cz || i < -1875000 || i >= 1875000 || j < -1875000 || j >= 1875000) continue;
                    int dx = Math.max(0, Math.max((i << 4) - x, x - ((i << 4) + 15)));
                    int dz = Math.max(0, Math.max((j << 4) - z, z - ((j << 4) + 15)));
                    if (dx * dx + dz * dz <= radius * radius) columns[n++] = ChunkPos.asLong(i, j);
                }
            }
            count = n;
        }

        public BlockPos center() { return center; }
        public int radius() { return radius; }
        public boolean surface() { return surface; }
        public int bottom(int originY) { return originY - below; }
        public int top(int originY) { return originY + above; }
        public int columnCount() { return count; }
        public int chunkX(int i) { return (int) column(i); }
        public int chunkZ(int i) { return (int) (column(i) >> 32); }

        private long column(int index) {
            if (index < 0 || index >= count) throw new IndexOutOfBoundsException("Cave search column " + index);
            return columns[index];
        }

        private int slot(int x, int z) {
            return (z - (center.getZ() >> 4) + 1) * 3 + x - (center.getX() >> 4) + 1;
        }
    }

    private static Search caveSearch(BlockPos pos) {
        return new Search(new BlockPos(pos.getX(), ROOF - 2, pos.getZ()), 12, 38, 0, false);
    }

    private static Search spawnSearch(WorldServer target, boolean surface) {
        BlockPos spawn = target.provider.getSpawnPoint();
        if (!target.getWorldBorder().contains(spawn)) {
            spawn = new BlockPos(target.getWorldBorder().getCenterX(), 0, target.getWorldBorder().getCenterZ());
            if (!surface) {
                int x = spawn.getX(), z = spawn.getZ();
                Chunk chunk = loaded(target, x >> 4, z >> 4);
                int height = chunk == null ? FFDHeightHooks.minY(target) : chunk.getHeightValue(x & 15, z & 15);
                if (FFDHeightHooks.usesLegacyWorldgenHeight()) height = Math.max(0, Math.min(255, height));
                spawn = new BlockPos(x, height, z);
            }
        }
        return new Search(spawn, 8, 4, surface ? 4 : 8, surface);
    }

    public static final class Transfer {
        private final Binding binding;
        private final EntityPlayerMP player;
        private final NetHandlerPlayServer connection;
        private final WorldServer source, target;
        private final int sourceId, targetId;
        private final BlockPos previous;
        private final boolean returning;
        private final BlockPos saved;
        private Search search;
        private boolean fallback, resolving, finished;
        private BlockPos landing;
        private Chunk landingChunk;
        private Status status = Status.MORE;

        private Transfer(Binding binding, EntityPlayerMP player, BlockPos clicked, boolean returning) {
            this.binding = binding;
            this.player = player;
            connection = player.connection;
            source = player.getServerWorld();
            target = binding.target;
            sourceId = source.provider.getDimension();
            targetId = target.provider.getDimension();
            previous = player.getPosition();
            this.returning = returning;
            saved = returning ? returnPoint(player) : null;
            search = !returning ? caveSearch(clicked) : saved == null ? spawnSearch(target, false)
                    : new Search(saved, 8, 4, 8, false);
        }

        public EntityPlayerMP player() { return player; }
        public WorldServer source() { return source; }
        public WorldServer target() { return target; }
        public boolean returning() { return returning; }

        public Search search() {
            binding.checkOwner();
            if (finished || status != Status.MORE) throw new IllegalStateException("No pending cave search");
            return search;
        }

        public BlockPos landing() {
            binding.checkOwner();
            if (status != Status.READY) throw new IllegalStateException("No resolved cave landing");
            return landing;
        }

        private boolean connected() {
            return connection != null && player.connection == connection && connection.player == player
                    && connection.netManager.isChannelOpen() && connection.netManager.getNetHandler() == connection;
        }

        private boolean current() {
            MinecraftServer server = source.getMinecraftServer();
            return binding.handler != null && connected() && player.world == source && player.dimension == sourceId && player.isEntityAlive()
                    && !player.isRiding() && !player.isBeingRidden() && !player.isSpectator() && player.timeUntilPortal <= 0
                    && server != null && server == target.getMinecraftServer() && !server.isServerStopped()
                    && DimensionManager.getWorld(sourceId) == source && DimensionManager.getWorld(targetId) == target
                    && server.getPlayerList().getPlayerByUUID(player.getUniqueID()) == player
                    && (!returning || sameReturnPoint());
        }

        private boolean sameReturnPoint() {
            NBTTagCompound data = player.getEntityData();
            if (!data.hasKey(EntityPlayer.PERSISTED_NBT_TAG, 10)) return saved == null;
            NBTTagCompound persisted = data.getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG);
            return persisted.hasKey(RETURN_POS, 4) ? saved != null && persisted.getLong(RETURN_POS) == saved.toLong()
                    : saved == null;
        }

        public boolean valid() {
            binding.checkOwner();
            if (finished || status == Status.FAILED) return false;
            if (current()) return true;
            cancel();
            return false;
        }

        public Status advance(Search ready) {
            return advance(ready, (1 << ready.columnCount()) - 1);
        }

        public Status advance(Search ready, int admittedColumns) {
            binding.checkOwner();
            if (resolving || ready != search || status != Status.MORE || !valid()) return Status.CANCELLED;
            if ((admittedColumns & 1) == 0 || admittedColumns >>> ready.count != 0) {
                throw new IllegalArgumentException("Invalid cave search column mask");
            }
            resolving = true;
            try {
                return resolve(ready, admittedColumns);
            } catch (RuntimeException | Error failure) {
                cancel();
                throw failure;
            } finally {
                resolving = false;
            }
        }

        private Status resolve(Search ready, int admittedColumns) {
            Chunk[] columns = new Chunk[9];
            for (int i = 0; i < ready.count; i++) {
                if ((admittedColumns & (1 << i)) == 0) continue;
                int x = ready.chunkX(i), z = ready.chunkZ(i);
                columns[ready.slot(x, z)] = loaded(target, x, z);
            }
            Chunk center = columns[4];
            if (center == null) return fail();
            BlockPos origin = ready.surface ? FFDHeightHooks.getTopSolidOrLiquidBlock(center, ready.center) : ready.center;
            BlockPos found = findLanding(target, origin, ready.radius, ready.bottom(origin.getY()),
                    ready.top(origin.getY()), columns);
            if (!valid()) return Status.CANCELLED;
            if (found != null) {
                landing = found;
                landingChunk = columns[ready.slot(found.getX() >> 4, found.getZ() >> 4)];
                status = Status.READY;
                return status;
            }
            if (fallback) return fail();
            fallback = true;
            search = returning ? spawnSearch(target, true) : caveSearch(ENTRANCE);
            return valid() ? Status.MORE : Status.CANCELLED;
        }

        public boolean canCommit() {
            binding.checkOwner();
            if (resolving || status != Status.READY || !valid()) return false;
            resolving = true;
            try {
                Chunk chunk = landingChunk;
                if (loaded(target, chunk.x, chunk.z) == chunk && safeLanding(target, chunk, landing)
                        && valid() && loaded(target, chunk.x, chunk.z) == chunk) return true;
                if (!finished) fail();
                return false;
            } catch (RuntimeException | Error failure) {
                cancel();
                throw failure;
            } finally {
                resolving = false;
            }
        }

        public boolean commit() {
            return commit(player::changeDimension);
        }

        public boolean commit(Change change) {
            Objects.requireNonNull(change);
            if (!canCommit()) return false;
            finish(Status.READY);
            return move(player, target, returning, previous, landing, change);
        }

        private Status fail() {
            status = Status.FAILED;
            landingChunk = null;
            release();
            return status;
        }

        private void release() {
            synchronized (BINDINGS) {
                if (TRANSFERS.get(player) == this) TRANSFERS.remove(player);
            }
        }

        private void retire(Status result) {
            finished = true;
            status = result;
            landingChunk = null;
        }

        private void finish(Status result) {
            retire(result);
            release();
        }

        public void cancel() {
            binding.checkOwner();
            if (finished) return;
            finish(Status.CANCELLED);
        }

        public void refuse() {
            binding.checkOwner();
            if (finished) return;
            cancel();
            if (current()) unavailable(player);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onBedrockUse(PlayerInteractEvent.RightClickBlock event) {
        if (dimensionType == null || event.getHand() != EnumHand.MAIN_HAND || event.getUseBlock() == Event.Result.DENY
                || !(event.getEntityPlayer() instanceof EntityPlayerMP)) return;
        EntityPlayerMP player = (EntityPlayerMP) event.getEntityPlayer();
        BlockPos block = event.getPos();
        WorldServer source = player.getServerWorld();
        if (!player.isSneaking() || player.isSpectator() || !player.isEntityAlive()
                || player.timeUntilPortal > 0 || player.isRiding() || player.isBeingRidden()
                || !source.isValid(block)) return;
        Chunk clicked = loaded(source, block.getX() >> 4, block.getZ() >> 4);
        if (clicked == null || clicked.getBlockState(block).getBlock() != Blocks.BEDROCK
                || !source.isBlockModifiable(player, block)) return;

        boolean returning = isDeepCaves(source);
        if (returning) {
            if (block.getY() != ROOF || event.getFace() != EnumFacing.DOWN) return;
        } else {
            if (!bedrockEntryEnabled) return;
            int floor = FFDHeightHooks.minY(source);
            if (source.provider.getDimension() != 0 || (!allowAllWorldTypes && FFDHeightHooks.isExtended(source))
                    || block.getY() < floor || block.getY() >= floor + 5) return;
        }

        event.setCancellationResult(EnumActionResult.SUCCESS);
        event.setCanceled(true);
        if (!transfer(player, block, returning)) unavailable(player);
    }

    private static void unavailable(EntityPlayerMP player) {
        player.sendStatusMessage(new TextComponentTranslation("ffd.deep_caves.no_safe_landing"), true);
    }

    @Nullable
    private static BlockPos returnPoint(EntityPlayerMP player) {
        NBTTagCompound persisted = player.getEntityData().getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG);
        return persisted.hasKey(RETURN_POS, 4) ? BlockPos.fromLong(persisted.getLong(RETURN_POS)) : null;
    }

    @Nullable
    private static Chunk loaded(WorldServer world, int chunkX, int chunkZ) {
        Chunk chunk = world.getChunkProvider().id2ChunkMap.get(ChunkPos.asLong(chunkX, chunkZ));
        return chunk != null && chunk.isLoaded() && chunk.getWorld() == world && chunk.x == chunkX && chunk.z == chunkZ
                ? chunk : null;
    }

    public static boolean transfer(EntityPlayerMP player, BlockPos clicked, boolean returning) {
        MinecraftServer server = player.getServerWorld().getMinecraftServer();
        if (!server.isCallingFromMinecraftThread() || !returning && dimensionType == null) return false;
        int targetId = returning ? 0 : dimensionType.getId();
        WorldServer target = server.getWorld(targetId);
        if (target == null || target.provider.getDimension() != targetId) return false;
        Binding binding;
        synchronized (BINDINGS) {
            if (TRANSFERS.containsKey(player)) return false;
            binding = BINDINGS.get(target);
        }
        if (binding != null) {
            binding.checkOwner();
            Transfer transfer = new Transfer(binding, player, clicked, returning);
            if (!transfer.valid()) return false;
            synchronized (BINDINGS) {
                if (TRANSFERS.containsKey(player) || binding.handler == null) return false;
                TRANSFERS.put(player, transfer);
            }
            boolean accepted = false;
            try {
                accepted = binding.handler.begin(transfer);
                return accepted || transfer.finished;
            } finally {
                if (!accepted) transfer.cancel();
            }
        }

        BlockPos previous = player.getPosition();
        BlockPos landing;
        if (returning) {
            BlockPos origin = returnPoint(player);
            if (origin == null) origin = target.getSpawnPoint();
            target.getChunkFromBlockCoords(origin);
            landing = findLanding(target, origin, 8, origin.getY() - 4, origin.getY() + 8);
            if (landing == null) {
                BlockPos spawn = target.getSpawnPoint();
                target.getChunkFromBlockCoords(spawn);
                BlockPos surface = target.getTopSolidOrLiquidBlock(spawn);
                landing = findLanding(target, surface, 8, surface.getY() - 4, surface.getY() + 4);
            }
        } else {
            BlockPos belowRoof = new BlockPos(clicked.getX(), ROOF - 2, clicked.getZ());
            target.getChunkFromBlockCoords(belowRoof);
            landing = findLanding(target, belowRoof, 12, ROOF - 40, ROOF - 2);
            if (landing == null) {
                target.getChunkFromBlockCoords(ENTRANCE);
                landing = findLanding(target, ENTRANCE, 12, ROOF - 40, ROOF - 2);
            }
        }
        return landing != null && move(player, target, returning, previous, landing, player::changeDimension);
    }

    private static boolean move(EntityPlayerMP player, WorldServer target, boolean returning, BlockPos previous,
                                BlockPos destination, Change change) {
        change.change(target.provider.getDimension(), (world, entity, yaw) -> {
            entity.setLocationAndAngles(destination.getX() + 0.5D, destination.getY(),
                    destination.getZ() + 0.5D, yaw, entity.rotationPitch);
            entity.motionX = 0.0D;
            entity.motionY = 0.0D;
            entity.motionZ = 0.0D;
            entity.fallDistance = 0.0F;
        });
        if (player.getServerWorld() != target) return false;
        NBTTagCompound entityData = player.getEntityData();
        NBTTagCompound persisted = entityData.getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG);
        if (returning) {
            persisted.removeTag(RETURN_POS);
        } else {
            persisted.setLong(RETURN_POS, previous.toLong());
            player.sendStatusMessage(new TextComponentTranslation("ffd.deep_caves.name"), true);
        }
        entityData.setTag(EntityPlayer.PERSISTED_NBT_TAG, persisted);
        player.timeUntilPortal = 20;
        return true;
    }

    @Nullable
    public static BlockPos findLanding(WorldServer world, BlockPos origin, int radius, int bottom, int top) {
        return findLanding(world, origin, radius, bottom, top, null);
    }

    @Nullable
    private static BlockPos findLanding(WorldServer world, BlockPos origin, int radius, int bottom, int top,
                                        @Nullable Chunk[] columns) {
        BlockPos best = null;
        int bestDistance = Integer.MAX_VALUE;
        BlockPos.MutableBlockPos feet = new BlockPos.MutableBlockPos();
        for (int offsetZ = -radius; offsetZ <= radius; offsetZ++) {
            for (int offsetX = -radius; offsetX <= radius; offsetX++) {
                int horizontalDistance = offsetX * offsetX + offsetZ * offsetZ;
                if (horizontalDistance > radius * radius || horizontalDistance >= bestDistance) continue;
                int blockX = origin.getX() + offsetX;
                int blockZ = origin.getZ() + offsetZ;
                Chunk chunk = null;
                if (columns == null) {
                    if (!world.isBlockLoaded(feet.setPos(blockX, origin.getY(), blockZ), false)) continue;
                } else {
                    int dx = (blockX >> 4) - (origin.getX() >> 4), dz = (blockZ >> 4) - (origin.getZ() >> 4);
                    chunk = columns[4 + dz * 3 + dx];
                    if (chunk == null) continue;
                }
                for (int height = top; height >= bottom; height--) {
                    int offsetY = height - origin.getY();
                    int distance = horizontalDistance + offsetY * offsetY;
                    if (distance >= bestDistance) continue;
                    feet.setPos(blockX, height, blockZ);
                    if (safeLanding(world, chunk, feet)) {
                        best = feet.toImmutable();
                        bestDistance = distance;
                    }
                }
            }
        }
        return best;
    }

    private static boolean safeLanding(WorldServer world, @Nullable Chunk chunk, BlockPos feet) {
        if (!world.getWorldBorder().contains(feet)) return false;
        BlockPos floor = feet.down();
        if (chunk == null) {
            return safeFloor(world, floor) && world.getBlockState(feet).getBlock() == Blocks.AIR
                    && world.getBlockState(feet.up()).getBlock() == Blocks.AIR;
        }
        return !world.isOutsideBuildHeight(floor) && safeFloor(world, floor, chunk.getBlockState(floor))
                && air(world, chunk, feet) && air(world, chunk, feet.up());
    }

    private static boolean air(WorldServer world, Chunk chunk, BlockPos pos) {
        return world.isOutsideBuildHeight(pos) || chunk.getBlockState(pos).getBlock() == Blocks.AIR;
    }

    public static boolean safeFloor(World world, BlockPos pos) {
        return safeFloor(world, pos, world.getBlockState(pos));
    }

    private static boolean safeFloor(World world, BlockPos pos, IBlockState floor) {
        return floor.isSideSolid(world, pos, EnumFacing.UP) && floor.getBlock() != Blocks.MAGMA
                && floor.getBlock() != Blocks.CACTUS;
    }
}
