package xy177.farmersfuturedelight.common.worldgen;

import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.WorldType;
import xy177.farmersfuturedelight.common.world.modern.ModernGenerationBridge.Height;
import xy177.farmersfuturedelight.common.world.modern.ModernTerrainPipeline;

import java.util.Objects;

final class FFDFeatureBuffer implements FFDFeature.Editor {
    private final FFDFeature.View source;
    final FFDJigsawFeatures.Settings features;
    private final Long2ObjectLinkedOpenHashMap<IBlockState> writes = new Long2ObjectLinkedOpenHashMap<>();
    private final ObjectArrayList<Effect> effects = new ObjectArrayList<>();
    private Long2IntOpenHashMap columnTop;
    private LongLinkedOpenHashSet reserved;
    private Long2ObjectOpenHashMap<Effect> hostEffects;
    private BlockPos.MutableBlockPos observerCursor;
    private Reference2ObjectOpenHashMap<Block, NBTTagCompound[]> notifications;

    FFDFeatureBuffer(FFDFeature.View source) { this(source, null); }

    FFDFeatureBuffer(FFDFeature.View source, FFDJigsawFeatures.Settings features) {
        this.source = source;
        this.features = features;
    }

    @Override public long seed() { return source.seed(); }
    @Override public int chunkX() { return source.chunkX(); }
    @Override public int chunkZ() { return source.chunkZ(); }
    @Override public boolean containsColumn(int x, int z) { return source.containsColumn(x, z); }
    @Override public int minY() { return source.minY(); }
    @Override public int maxYExclusive() { return source.maxYExclusive(); }
    @Override public int surfaceBiomeId(int x, int z) { return source.surfaceBiomeId(x, z); }
    @Override public int verticalBiomeId(int x, int y, int z) { return source.verticalBiomeId(x, y, z); }

    private static Effect newEffect(int x, int y, int z, byte code, String type, NBTTagCompound data) {
        return code == 0 ? new ExtensionEffect(x, y, z, type, data) : new Effect(x, y, z, code, data);
    }
    @Override public int height(Height kind, int x, int z) {
        int base = source.height(kind, x, z);
        if (kind == Height.WORLD_SURFACE_WG || kind == Height.OCEAN_FLOOR_WG || writes.isEmpty()) return base;
        int topWrite = highestWrite(x, z);
        if (topWrite < base - 1) return base;
        for (int y = topWrite, min = minY(); y >= min; y--) {
            if (FFDFeature.heightMatch(kind, get(x, y, z))) return y + 1;
        }
        return minY();
    }

    @Override public int legacyHeight(int x, int z) {
        return writes.isEmpty() ? source.legacyHeight(x, z) : FFDFeature.Editor.super.legacyHeight(x, z);
    }

    @Override
    public boolean planPlantGrowth(FFDFeature.Editor area, BlockPos ground, BlockPos origin) {
        return source.planPlantGrowth(area, ground, origin);
    }

    private int highestWrite(int x, int z) {
        if (columnTop == null) {
            columnTop = new Long2IntOpenHashMap();
            columnTop.defaultReturnValue(Integer.MIN_VALUE);
            for (ObjectIterator<Long2ObjectMap.Entry<IBlockState>> it = writes.long2ObjectEntrySet().fastIterator();
                 it.hasNext(); ) {
                long key = it.next().getLongKey();
                recordHeight((int) (key >> 38), (int) (key << 52 >> 52), (int) (key << 26 >> 38));
            }
        }
        return columnTop.get(ChunkPos.asLong(x, z));
    }

    private void recordHeight(int x, int y, int z) {
        long column = ChunkPos.asLong(x, z);
        if (y > columnTop.get(column)) columnTop.put(column, y);
    }

    @Override public int waterBaseY(int x, int z) { return source.waterBaseY(x, z); }
    @Override public int waterTopY(int x, int z) { return source.waterTopY(x, z); }

    @Override public boolean hasFluid(int x, int y, int z) {
        if (y < minY() || y >= maxYExclusive()) return false;
        long key = ModernTerrainPipeline.blockKey(x, y, z);
        IBlockState state = writes.get(key);
        Effect fluid = fluidAt(key);
        if (state == null && fluid == null) return source.hasFluid(x, y, z);
        return FFDFeatureFluids.has(source, x, y, z, state == null ? source.get(x, y, z) : state,
            fluid == null ? null : fluid.data);
    }
    @Override public WorldType getWorldType() { return source.getWorldType(); }
    @Override public IBlockState get(int x, int y, int z) {
        IBlockState state = writes.get(ModernTerrainPipeline.blockKey(x, y, z));
        return state == null ? source.get(x, y, z) : state;
    }

    @Override public IBlockState fluidReplacement(int x, int y, int z, IBlockState host) {
        long key = ModernTerrainPipeline.blockKey(x, y, z);
        Effect fluid = fluidAt(key);
        if (fluid == null && !writes.containsKey(key)) return source.fluidReplacement(x, y, z, host);
        return FFDFeatureFluids.replacement(source, x, y, z, host, fluid == null ? null : fluid.data);
    }

    @Override public void set(int x, int y, int z, IBlockState state) {
        write(x, y, z, state, false);
    }

    void reserve(BlockPos pos) {
        long key = ModernTerrainPipeline.blockKey(pos.getX(), pos.getY(), pos.getZ());
        if (writes.containsKey(key)) return;
        if (reserved == null) reserved = new LongLinkedOpenHashSet();
        reserved.add(key);
    }

    private void write(int x, int y, int z, IBlockState state, boolean updateHost) {
        if (y < minY() || y >= maxYExclusive()) throw new IndexOutOfBoundsException("Block outside terrain");
        long key = ModernTerrainPipeline.blockKey(x, y, z);
        IBlockState previous = writes.put(key, state);
        if (columnTop != null) recordHeight(x, y, z);
        Effect head = hostEffects == null ? null : hostEffects.get(key);
        boolean keptFluid = false;
        if (head != null) {
            IBlockState before = previous == null ? source.get(x, y, z) : previous;
            boolean keepOthers = updateHost && before.getBlock() == state.getBlock();
            for (Effect effect = head; effect != null; effect = effect.previous) {
                if (effect.revoked) continue;
                if (effect.type == FFDEffectIds.FLUID) {
                    keptFluid = FFDFeatureFluids.retains(before, state);
                    effect.revoked = !keptFluid;
                } else if (!keepOthers) effect.revoked = true;
            }
            if (!keptFluid && !keepOthers) hostEffects.remove(key);
        }
        if (previous != null && previous != state && !keptFluid) {
            FFDFeatureFluids.clearOnReturn(this, source, x, y, z, previous, state);
        }
    }

    BlockPos.MutableBlockPos observerCursor() {
        if (observerCursor == null) observerCursor = new BlockPos.MutableBlockPos();
        return observerCursor;
    }

    private Effect fluidAt(long key) {
        if (hostEffects != null) {
            for (Effect effect = hostEffects.get(key); effect != null; effect = effect.previous) {
                if (!effect.revoked && effect.type == FFDEffectIds.FLUID) return effect;
            }
        }
        return null;
    }

    void updateHost(BlockPos pos, IBlockState state) {
        write(pos.getX(), pos.getY(), pos.getZ(), state, true);
    }

    void notifyTemplate(int x, int y, int z, Block original, boolean dirty) {
        notifyTemplate(FFDFeature.NOTIFY, x, y, z, original, dirty, false);
    }

    @Override public void effect(String type, BlockPos pos, NBTTagCompound data) {
        int x = pos.getX(), y = pos.getY(), z = pos.getZ();
        byte code = FFDEffectIds.code(type);
        Effect effect = newEffect(x, y, z, code, type, data);
        if (code != FFDEffectIds.ENTITY && code != FFDEffectIds.DROWNED) {
            long key = ModernTerrainPipeline.blockKey(x, y, z);
            if (hostEffects == null) hostEffects = new Long2ObjectOpenHashMap<>();
            Effect previous = hostEffects.get(key);
            if (code == FFDEffectIds.TILE || code == FFDEffectIds.BEES
                || code == FFDEffectIds.FLUID || code == FFDEffectIds.TICK) {
                for (Effect old = previous; old != null; old = old.previous) {
                    if (old.revoked) continue;
                    if (code == FFDEffectIds.TICK && old.type == FFDEffectIds.FLUID
                        && !FFDFeatureFluids.clears(old.data)) return;
                    if (code == old.type || code == FFDEffectIds.FLUID && old.type == FFDEffectIds.TICK
                        && !FFDFeatureFluids.clears(data)) {
                        old.revoked = true;
                    }
                }
            }
            effect.previous = previous;
            hostEffects.put(key, effect);
        }
        effects.add(effect);
    }

    boolean isEmpty() { return writes.isEmpty() && effects.isEmpty() && (reserved == null || reserved.isEmpty()); }

    void emit(FFDFeature.Plan plan, FFDFeature.ObjectPlan object) {
        emit(plan, object, false);
    }

    void emitNet(FFDFeature.Plan plan, FFDFeature.ObjectPlan object) {
        emit(plan, object, true);
    }

    void notifyTemplate(String type, int x, int y, int z, Block original, boolean dirty, boolean trial) {
        if (notifications == null) notifications = new Reference2ObjectOpenHashMap<>();
        NBTTagCompound[] variants = notifications.computeIfAbsent(original, k -> new NBTTagCompound[4]);
        int flags = (dirty ? 1 : 0) | (trial ? 2 : 0);
        NBTTagCompound data = variants[flags];
        if (data == null) {
            data = FFDFeature.notification(original, (dirty ? FFDNotification.MARK_TILE_DIRTY : 0)
                | (trial ? FFDNotification.TRIAL : 0));
            variants[flags] = data;
        }
        effects.add(newEffect(x, y, z, FFDEffectIds.code(type), type, data));
    }

    private void emit(FFDFeature.Plan plan, FFDFeature.ObjectPlan object, boolean dropUnchanged) {
        emitWrites(object, dropUnchanged);
        emitEffects(plan, object);
    }

    void emitWrites(FFDFeature.ObjectPlan object, boolean dropUnchanged) {
        if (reserved != null) {
            for (LongIterator it = reserved.iterator(); it.hasNext(); ) {
                long key = it.nextLong();
                if (!writes.containsKey(key)) object.reserve((int) (key >> 38), (int) (key << 52 >> 52), (int) (key << 26 >> 38));
            }
        }
        for (ObjectIterator<Long2ObjectMap.Entry<IBlockState>> it = writes.long2ObjectEntrySet().fastIterator(); it.hasNext(); ) {
            Long2ObjectMap.Entry<IBlockState> entry = it.next();
            long key = entry.getLongKey();
            int x = (int) (key >> 38), y = (int) (key << 52 >> 52), z = (int) (key << 26 >> 38);
            IBlockState expected = source.get(x, y, z);
            if (!dropUnchanged || expected != entry.getValue()) object.set(x, y, z, expected, entry.getValue());
        }
    }

    void emitEffects(FFDFeature.Plan plan, FFDFeature.ObjectPlan object) {
        Object[] values = effects.elements();
        for (int i = 0, count = effects.size(); i < count; i++) {
            Effect effect = (Effect) values[i];
            if (effect.revoked) continue;
            IBlockState state = get(effect.x, effect.y, effect.z);
            int ordinal = plan.nextEffect();
            if (effect.type == 0) {
                object.effect(ordinal, ((ExtensionEffect) effect).name, effect.x, effect.y, effect.z, state, effect.data);
            } else {
                object.effect(ordinal, effect.type, effect.x, effect.y, effect.z, state, effect.data);
            }
        }
    }

    private static class Effect {
        final int x, y, z;
        final byte type;
        Effect previous;
        final NBTTagCompound data;
        boolean revoked;

        Effect(int x, int y, int z, byte type, NBTTagCompound data) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.type = type;
            this.data = data;
        }
    }

    private static final class ExtensionEffect extends Effect {
        final String name;

        ExtensionEffect(int x, int y, int z, String name, NBTTagCompound data) {
            super(x, y, z, (byte) 0, data);
            this.name = Objects.requireNonNull(name, "type");
        }
    }
}
