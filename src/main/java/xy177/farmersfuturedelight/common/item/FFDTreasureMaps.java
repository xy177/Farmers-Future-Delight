package xy177.farmersfuturedelight.common.item;

import com.google.common.hash.Hashing;
import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.init.Items;
import net.minecraft.item.ItemMap;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.BiomeProvider;
import net.minecraft.world.storage.MapData;
import net.minecraft.world.storage.MapDecoration;
import net.minecraft.world.storage.WorldSavedData;
import net.minecraftforge.common.BiomeDictionary;
import xy177.farmersfuturedelight.api.IntIntFunction;
import xy177.farmersfuturedelight.common.world.biome.FFDModernBiomeProvider;
import xy177.farmersfuturedelight.common.world.modern.ModernGenerationLifecycle;
import xy177.farmersfuturedelight.common.world.modern.ModernMapPreview;
import xy177.farmersfuturedelight.common.worldgen.MapGenFFDBuriedTreasure;

import java.util.Objects;
import java.util.Random;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

public final class FFDTreasureMaps {
    private static volatile boolean nativePreview = Boolean.parseBoolean(System.getProperty("ffd.worldgen.mapPreview", "true"));

    public static boolean nativePreviewEnabled(World world) {
        return previewProvider(world) != null;
    }

    private static FFDModernBiomeProvider previewProvider(World world) {
        if (!nativePreview || !(world instanceof WorldServer) || !((WorldServer) world).isCallingFromMinecraftThread()) {
            return null;
        }
        BiomeProvider provider = world.getBiomeProvider();
        return provider instanceof FFDModernBiomeProvider && ((FFDModernBiomeProvider) provider).resolver().hasStableTies()
                ? (FFDModernBiomeProvider) provider : null;
    }

    public static void setNativePreviewEnabled(boolean enabled) { nativePreview = enabled; }

    private FFDTreasureMaps() {
    }

    public static Sampler capture(WorldServer world) {
        FFDModernBiomeProvider provider = previewProvider(world);
        if (provider == null) throw new IllegalStateException("FFD map sampling requires a stable modern biome source on owner");
        return new Sampler(world.getSeed(), world.provider.getDimension(), provider.frozenSurface());
    }

    public static int center(int coordinate) {
        return Math.floorDiv(coordinate + 64, 512) * 512 + 192;
    }

    public static final class Sampler implements AutoCloseable {
        private final long seed;
        private final int dimension;
        private final IntIntFunction<Biome> surface;
        private final Long2ObjectLinkedOpenHashMap<byte[]> recent = new Long2ObjectLinkedOpenHashMap<>(4);
        private final Long2ObjectOpenHashMap<CompletableFuture<byte[]>> active = new Long2ObjectOpenHashMap<>();
        private volatile boolean closed;

        public Sampler(long seed, int dimension, IntIntFunction<Biome> surface) {
            this.seed = seed;
            this.dimension = dimension;
            this.surface = Objects.requireNonNull(surface);
        }

        public BlockPos locate(BlockPos origin, int radius) {
            if (radius < 0 || radius > 1875000) throw new IllegalArgumentException("Invalid treasure search radius");
            int cx = origin.getX() >> 4, cz = origin.getZ() >> 4;
            Random random = new Random(0);
            for (int ring = 0; ring <= radius; ring++) {
                check();
                for (int dx = -ring; dx <= ring; dx++) {
                    int step = Math.abs(dx) == ring ? 1 : ring * 2;
                    for (int dz = -ring; dz <= ring; dz += step) {
                        int x = cx + dx, z = cz + dz;
                        if (!MapGenFFDBuriedTreasure.candidate(seed, x, z, random)) continue;
                        int blockX = (x << 4) + 9, blockZ = (z << 4) + 9;
                        if (BiomeDictionary.hasType(surface.apply(blockX, blockZ), BiomeDictionary.Type.BEACH)) {
                            return new BlockPos(blockX, 0, blockZ);
                        }
                    }
                }
            }
            return null;
        }

        public CompletableFuture<Preview> request(BlockPos target, Executor executor) {
            BlockPos frozen = target.toImmutable();
            int cx = center(frozen.getX()), cz = center(frozen.getZ());
            long key = ChunkPos.asLong(cx, cz);
            CompletableFuture<byte[]> work;
            synchronized (this) {
                check();
                byte[] colors = recent.getAndMoveToLast(key);
                if (colors != null) return CompletableFuture.completedFuture(new Preview(seed, dimension, frozen, colors));
                work = active.get(key);
                if (work != null) return work.thenApply(bytes -> new Preview(seed, dimension, frozen, bytes));
                work = new CompletableFuture<>();
                active.put(key, work);
            }
            CompletableFuture<byte[]> pending = work;
            try {
                executor.execute(() -> {
                    try {
                        byte[] bytes = sample(cx, cz);
                        synchronized (this) {
                            check();
                            recent.putAndMoveToLast(key, bytes);
                            if (recent.size() > 4) recent.removeFirst();
                        }
                        pending.complete(bytes);
                    } catch (Throwable failure) {
                        pending.completeExceptionally(failure);
                        if (failure instanceof Error) throw (Error) failure;
                    } finally {
                        synchronized (this) { active.remove(key); }
                    }
                });
            } catch (RuntimeException | Error failure) {
                synchronized (this) { active.remove(key); }
                pending.completeExceptionally(failure);
                if (failure instanceof Error) throw (Error) failure;
            }
            return work.thenApply(bytes -> new Preview(seed, dimension, frozen, bytes));
        }

        private byte[] sample(int cx, int cz) {
            byte[] signs = new byte[128 * 128];
            for (int dz = 0; dz < 128; dz++) {
                check();
                for (int dx = 0; dx < 128; dx++) {
                    Biome biome = surface.apply(cx + (dx - 64) * 4, cz + (dz - 64) * 4);
                    float height = biome.getBaseHeight();
                    signs[(dz << 7) + dx] = (byte) (height < 0 ? -1 : height >= 0 ? 0 : 1);
                }
            }
            return ModernMapPreview.render(signs);
        }

        private void check() {
            if (closed || Thread.currentThread().isInterrupted()) throw new CancellationException("Map sampler closed");
        }

        @Override public void close() {
            Object[] cancelled;
            synchronized (this) {
                if (closed) return;
                closed = true;
                cancelled = active.values().toArray();
                recent.clear();
                active.clear();
            }
            for (Object value : cancelled) ((CompletableFuture<?>) value).cancel(false);
        }
    }

    public static final class Preview {
        private final long seed;
        private final int dimension;
        private final BlockPos target;
        private final byte[] colors;

        private Preview(long seed, int dimension, BlockPos target, byte[] colors) {
            this.seed = seed;
            this.dimension = dimension;
            this.target = target;
            this.colors = colors;
        }

        public BlockPos target() { return target; }
        public int dimension() { return dimension; }
        public long seed() { return seed; }
        public int centerX() { return center(target.getX()); }
        public int centerZ() { return center(target.getZ()); }
        public byte[] colors() { return colors.clone(); }

        public static Preview restore(NBTTagCompound tag) {
            byte[] colors = checkedColors(tag);
            return new Preview(tag.getLong("Seed"), tag.getInteger("Dimension"),
                BlockPos.fromLong(tag.getLong("Target")), colors.clone());
        }

        public NBTTagCompound save() {
            NBTTagCompound result = new NBTTagCompound();
            result.setInteger("Version", 1);
            result.setLong("Seed", seed);
            result.setInteger("Dimension", dimension);
            result.setLong("Target", target.toLong());
            result.setByteArray("Colors", colors.clone());
            return result;
        }

        public static void validate(NBTTagCompound tag) {
            checkedColors(tag);
        }

        public static String colorDigest(NBTTagCompound tag) {
            return digest(checkedColors(tag));
        }

        private static byte[] checkedColors(NBTTagCompound tag) {
            byte[] colors = tag.getByteArray("Colors");
            if (tag.getInteger("Version") != 1 || !tag.hasKey("Seed", 4) || !tag.hasKey("Dimension", 3)
                || !tag.hasKey("Target", 4) || colors.length != 128 * 128) {
                throw new IllegalArgumentException("Invalid map preview");
            }
            return colors;
        }

        private static String digest(byte[] colors) {
            return Hashing.sha256().hashBytes(colors).toString();
        }

        public String colorDigest() {
            return digest(colors);
        }

        public MapData mapData(int mapId) {
            if (mapId < 0) throw new IllegalArgumentException("Invalid map ID");
            MapData data = new MapData("map_" + mapId);
            data.dimension = dimension;
            data.scale = 2;
            data.xCenter = centerX();
            data.zCenter = centerZ();
            data.trackingPosition = true;
            data.unlimitedTracking = true;
            System.arraycopy(colors, 0, data.colors, 0, colors.length);
            data.markDirty();
            return data;
        }

        public ItemStack item(int mapId) {
            if (mapId < 0) throw new IllegalArgumentException("Invalid map ID");
            ItemStack map = new ItemStack(Items.FILLED_MAP, 1, mapId);
            MapData.addTargetDecoration(map, target, "+", MapDecoration.Type.TARGET_X);
            map.setTranslatableName("filled_map.buried_treasure");
            return map;
        }
    }

    public static ItemStack install(WorldServer world, int mapId, String effectId, Preview preview) {
        if (!world.isCallingFromMinecraftThread()) throw new IllegalStateException("Map install requires the world thread");
        return installReserved(world, mapId, effectId, preview);
    }

    static ItemStack installReserved(World world, int mapId, String effectId, Preview preview) {
        if (mapId < 0 || effectId == null || effectId.isEmpty() || world.isRemote || preview.seed != world.getSeed()
                || preview.dimension != world.provider.getDimension()) throw new IllegalArgumentException("Invalid map reservation");
        String receiptName = "ffd_treasure_" + mapId;
        String mapName = "map_" + mapId;
        Receipt receipt = (Receipt) world.loadData(Receipt.class, receiptName);
        MapData existing = (MapData) world.loadData(MapData.class, mapName);
        if (receipt == null) {
            if (existing != null) throw new IllegalStateException("Map ID already owned");
            receipt = new Receipt(receiptName);
            receipt.effect = effectId;
            receipt.target = preview.target.toLong();
            receipt.seed = preview.seed;
            receipt.dimension = preview.dimension;
            receipt.markDirty();
            world.setData(receiptName, receipt);
        } else if (!effectId.equals(receipt.effect) || receipt.target != preview.target.toLong()
                || receipt.seed != preview.seed || receipt.dimension != preview.dimension) {
            throw new IllegalStateException("Map reservation mismatch");
        }
        if (existing == null) {
            world.setData(mapName, preview.mapData(mapId));
        } else if (existing.scale != 2 || existing.dimension != preview.dimension
                || existing.xCenter != preview.centerX() || existing.zCenter != preview.centerZ()) {
            throw new IllegalStateException("Map identity mismatch");
        }
        return preview.item(mapId);
    }

    public static final class Receipt extends WorldSavedData {
        private String effect;
        private long target, seed;
        private int dimension;

        public Receipt(String name) { super(name); }

        @Override public void readFromNBT(NBTTagCompound tag) {
            if (!tag.hasKey("Effect", 8) || !tag.hasKey("Target", 4) || !tag.hasKey("Seed", 4)
                    || !tag.hasKey("Dimension", 3)) throw new IllegalArgumentException("Invalid map receipt");
            effect = tag.getString("Effect");
            target = tag.getLong("Target");
            seed = tag.getLong("Seed");
            dimension = tag.getInteger("Dimension");
        }

        @Override public NBTTagCompound writeToNBT(NBTTagCompound tag) {
            tag.setString("Effect", effect);
            tag.setLong("Target", target);
            tag.setLong("Seed", seed);
            tag.setInteger("Dimension", dimension);
            return tag;
        }
    }

    public static ItemStack create(World world, BlockPos target) {
        ItemStack map = ItemMap.setupNewMap(world, target.getX(), target.getZ(),
                (byte) 2, true, true);
        FFDModernBiomeProvider provider = previewProvider(world);
        if (provider != null && map.getItem() instanceof ItemMap) {
            MapData data = ((ItemMap) map.getItem()).getMapData(map, world);
            if (data != null && data.dimension == world.provider.getDimension()) {
                if (data.scale == 2 && data.colors.length == 128 * 128) {
                    provider.drawMapPreview(data, ModernGenerationLifecycle.schedulerFor(world));
                } else {
                    ItemMap.renderBiomePreviewMap(world, map);
                }
            }
        } else {
            ItemMap.renderBiomePreviewMap(world, map);
        }
        MapData.addTargetDecoration(map, target, "+", MapDecoration.Type.TARGET_X);
        map.setTranslatableName("filled_map.buried_treasure");
        return map;
    }
}
