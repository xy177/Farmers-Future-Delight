package xy177.farmersfuturedelight.common.worldgen;

import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTTagLong;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.gen.structure.StructureBoundingBox;
import net.minecraft.world.gen.structure.StructureComponent;
import net.minecraft.world.gen.structure.StructureStart;
import xy177.farmersfuturedelight.core.FFDHeightHooks;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.Random;
import java.util.function.IntBinaryOperator;

public final class FFDJigsawStructureStart extends StructureStart {
    static final int PROJECTED_MAX_DISTANCE = 80;
    private final LongLinkedOpenHashSet processed = new LongLinkedOpenHashSet();
    private String storage;

    public FFDJigsawStructureStart() {
    }

    FFDJigsawStructureStart(WorldServer world, Random random, int chunkX, int chunkZ,
                           ResourceLocation pool, int depth, String storage, IntBinaryOperator heights,
                           boolean village) {
        this(world, random, chunkX, chunkZ, pool, depth, storage, heights, village, true);
    }

    FFDJigsawStructureStart(WorldServer world, Random random, int chunkX, int chunkZ,
                           ResourceLocation pool, int depth, String storage, IntBinaryOperator heights,
                           boolean village, boolean expandPieces) {
        super(chunkX, chunkZ);
        this.storage = storage;
        BlockPos origin = new BlockPos(chunkX * 16, 0, chunkZ * 16);
        FFDVillageExtensions extensions = village ? new FFDVillageExtensions(world, origin,
                new Random(world.getSeed() ^ (long) chunkX * 341873128712L ^ (long) chunkZ * 132897987541L)) : null;
        FFDJigsawPlacement.Plan plan = FFDJigsawPlacement.plan(world, pool, null, depth, origin,
            random, heights, true, extensions, PROJECTED_MAX_DISTANCE, expandPieces);
        components.addAll(plan.components(random));
        updateBoundingBox();
    }

    @Override
    public boolean isSizeableStructure() {
        return !components.isEmpty();
    }

    FFDJigsawStructureStart(WorldServer world, Random random, int chunkX, int chunkZ,
                           ResourceLocation pool, int depth, String storage, int height, int maxDistance) {
        this(world, random, chunkX, chunkZ, pool, null, depth, storage, height, maxDistance);
    }

    FFDJigsawStructureStart(WorldServer world, Random random, int chunkX, int chunkZ,
                           ResourceLocation pool, @Nullable ResourceLocation anchor, int depth,
                           String storage, int height, int maxDistance) {
        super(chunkX, chunkZ);
        this.storage = storage;
        FFDJigsawPlacement.Plan plan = FFDJigsawPlacement.plan(world, pool, anchor, depth,
                new BlockPos(chunkX * 16, height, chunkZ * 16), random,
                (blockX, blockZ) -> height, false, null, maxDistance);
        components.addAll(plan.components(random));
        updateBoundingBox();
    }

    FFDJigsawStructureStart(int chunkX, int chunkZ, String storage, FFDJigsawPlacement.Plan plan, Random random) {
        super(chunkX, chunkZ);
        this.storage = storage;
        components.addAll(plan.components(random));
        updateBoundingBox();
    }

    @Override
    public void generateStructure(@Nonnull World world, @Nonnull Random random, StructureBoundingBox bounds) {
        try (FFDHeightHooks.WorldgenHeightScope ignored = FFDHeightHooks.enterExtendedWorldgenHeight()) {
            super.generateStructure(world, random, new StructureBoundingBox(bounds.minX, FFDHeightHooks.minY(world),
                    bounds.minZ, bounds.maxX, FFDHeightHooks.maxYExclusive(world) - 1, bounds.maxZ));
        }
        if (hasPending()) FFDModernStructures.defer(world, this);
    }

    @Override
    public boolean isValidForPostProcess(ChunkPos chunk) {
        return !processed.contains(ChunkPos.asLong(chunk.x, chunk.z));
    }

    @Override
    public void notifyPostProcessAt(ChunkPos chunk) {
        processed.add(ChunkPos.asLong(chunk.x, chunk.z));
    }

    static NBTTagList savedCoordinates(LongLinkedOpenHashSet positions) {
        NBTTagList result = new NBTTagList();
        for (LongIterator it = positions.iterator(); it.hasNext(); ) {
            result.appendTag(new NBTTagLong(it.nextLong()));
        }
        return result;
    }

    @Override
    public void writeToNBT(NBTTagCompound tag) {
        tag.setString("Storage", storage);
        tag.setTag("Processed", savedCoordinates(processed));
    }

    @Override
    public void readFromNBT(NBTTagCompound tag) {
        storage = tag.getString("Storage");
        processed.clear();
        NBTTagList chunks = tag.getTagList("Processed", 4);
        for (int index = 0; index < chunks.tagCount(); index++) processed.add(((NBTTagLong) chunks.get(index)).getLong());
    }

    @Override
    public void readStructureComponentsFromNBT(@Nonnull World world, @Nonnull NBTTagCompound tag) {
        super.readStructureComponentsFromNBT(world, tag);
        if (hasPending()) FFDModernStructures.defer(world, this);
    }

    boolean hasPending() {
        for (StructureComponent component : components) {
            if (component instanceof FFDJigsawPlacement.SavedPiece
                    && ((FFDJigsawPlacement.SavedPiece) component).hasPending()) return true;
        }
        return false;
    }

    boolean hasUnplacedSlice(int minX, int minZ, int maxX, int maxZ) {
        if (!getBoundingBox().intersectsWith(minX, minZ, maxX, maxZ)) return false;
        for (StructureComponent component : components) {
            if (component instanceof FFDJigsawPlacement.SavedPiece
                    && ((FFDJigsawPlacement.SavedPiece) component).hasUnplacedSlice(minX, minZ, maxX, maxZ)) return true;
        }
        return false;
    }

    boolean resume(WorldServer world) {
        boolean changed = false;
        for (StructureComponent component : components) {
            if (component instanceof FFDJigsawPlacement.SavedPiece) changed |= ((FFDJigsawPlacement.SavedPiece) component).resume(world);
        }
        return changed;
    }

    String storage() {
        return storage;
    }

    void addTerrain(FFDStructureBeard.Builder builder) {
        addTerrain(builder, false);
    }

    void addTerrain(FFDStructureBeard.Builder builder, boolean box) {
        addTerrain(builder, box ? FFDStructureBeard.Adjustment.BOX : FFDStructureBeard.Adjustment.THIN);
    }

    void addTerrain(FFDStructureBeard.Builder builder, FFDStructureBeard.Adjustment adjustment) {
        builder.observe(this, adjustment);
        for (StructureComponent component : components) {
            if (component instanceof FFDJigsawPlacement.SavedPiece) {
                ((FFDJigsawPlacement.SavedPiece) component).addTerrain(builder, adjustment);
            } else {
                builder.piece(component.getBoundingBox(), 0, adjustment);
            }
        }
    }
}
