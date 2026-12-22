package xy177.farmersfuturedelight.common.worldgen;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import it.unimi.dsi.fastutil.objects.Reference2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.Reference2ObjectMap;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.gen.structure.StructureBoundingBox;

import javax.annotation.Nullable;
import java.util.Arrays;
import java.util.List;

public final class FFDStructureBeard {
    public static final FFDStructureBeard EMPTY = new FFDStructureBeard(0, 0, 0, 0, new float[0], false);
    private static final float[] KERNEL = new float[24 * 24 * 24];

    static {
        for (int localZ = 0; localZ < 24; localZ++) {
            for (int localX = 0; localX < 24; localX++) {
                for (int localY = 0; localY < 24; localY++) {
                    double deltaY = localY - 12 + 0.5D;
                    double distance = (localX - 12) * (localX - 12) + deltaY * deltaY
                            + (localZ - 12) * (localZ - 12);
                    KERNEL[localZ * 24 * 24 + localX * 24 + localY] = (float) Math.pow(Math.E, -distance / 16.0D);
                }
            }
        }
    }

    private final int startX;
    private final int startZ;
    private final int minY;
    private final int height;
    private final float[] values;
    private final boolean trialChamber;

    private FFDStructureBeard(int startX, int startZ, int minY, int height, float[] values, boolean trialChamber) {
        this.startX = startX;
        this.startZ = startZ;
        this.minY = minY;
        this.height = height;
        this.values = values;
        this.trialChamber = trialChamber;
    }

    public boolean isEmpty() {
        return values.length == 0;
    }

    public boolean hasTrialChamber() {
        return trialChamber;
    }

    public boolean matches(@Nullable FFDStructureBeard other) {
        return this == other || other != null && trialChamber == other.trialChamber
            && startX == other.startX && startZ == other.startZ && minY == other.minY
            && height == other.height && Arrays.equals(values, other.values);
    }

    public static final class Previews {
        private final Reference2ObjectLinkedOpenHashMap<FFDJigsawStructureStart, Adjustment> recent =
            new Reference2ObjectLinkedOpenHashMap<>(16);

        private void observe(FFDJigsawStructureStart start, Adjustment adjustment) {
            recent.putAndMoveToLast(start, adjustment);
            if (recent.size() > 16) recent.removeFirst();
        }

        public FFDStructureBeard preview(int chunkX, int chunkZ, int minY, int maxY) {
            if (recent.isEmpty()) return EMPTY;
            int x = chunkX << 4;
            int z = chunkZ << 4;
            Builder builder = null;
            for (ObjectIterator<Reference2ObjectMap.Entry<FFDJigsawStructureStart, Adjustment>> it =
                    recent.reference2ObjectEntrySet().fastIterator(); it.hasNext(); ) {
                Reference2ObjectMap.Entry<FFDJigsawStructureStart, Adjustment> entry = it.next();
                FFDJigsawStructureStart start = entry.getKey();
                StructureBoundingBox bounds = start.getBoundingBox();
                if (bounds == null || !bounds.intersectsWith(x - 11, z - 11, x + 26, z + 26)) continue;
                if (builder == null) builder = new Builder(chunkX, chunkZ, minY, maxY);
                start.addTerrain(builder, entry.getValue());
            }
            return builder == null ? EMPTY : builder.build();
        }
    }

    public static FFDStructureBeard thin(int chunkX, int chunkZ, int minY, int maxY,
                                         List<StructureBoundingBox> bounds) {
        if (bounds.isEmpty()) return EMPTY;
        Builder builder = new Builder(chunkX, chunkZ, minY, maxY);
        Object[] boxArray = bounds instanceof ObjectArrayList ? ((ObjectArrayList<?>) bounds).elements() : null;
        int boxCount = bounds.size();
        for (int boxIndex = 0; boxIndex < boxCount; boxIndex++) {
            StructureBoundingBox box = boxArray == null ? bounds.get(boxIndex) : (StructureBoundingBox) boxArray[boxIndex];
            builder.piece(box, 0);
        }
        return builder.build();
    }

    public float sample(int blockX, int blockY, int blockZ) {
        int localX = blockX - startX;
        int localZ = blockZ - startZ;
        int localY = blockY - minY;
        if (localX < 0 || localX >= 16 || localZ < 0 || localZ >= 16 || localY < 0 || localY >= height) return 0.0F;
        return values[(localZ * 16 + localX) * height + localY];
    }

    public static float contribution(int deltaX, int deltaY, int deltaZ) {
        return contribution(deltaX, deltaY, deltaZ, deltaY);
    }

    public static float contribution(int deltaX, int deltaY, int deltaZ, int heightFromGround) {
        int kernelX = deltaX + 12;
        int kernelY = deltaY + 12;
        int kernelZ = deltaZ + 12;
        if (kernelX < 0 || kernelX >= 24 || kernelY < 0 || kernelY >= 24 || kernelZ < 0 || kernelZ >= 24) return 0.0F;
        float offsetY = heightFromGround + 0.5F;
        float distance = deltaX * deltaX + offsetY * offsetY + deltaZ * deltaZ;
        float value = -offsetY * (float) MathHelper.fastInvSqrt(distance / 2.0F) / 2.0F;
        return value * KERNEL[kernelZ * 24 * 24 + kernelX * 24 + kernelY];
    }

    enum Adjustment {
        THIN, BOX, BURY, ENCAPSULATE
    }

    private static final class Piece {
        private final StructureBoundingBox bounds;
        private final int ground;
        private final int top;
        private final Adjustment adjustment;

        private Piece(StructureBoundingBox bounds, int groundDelta, Adjustment adjustment) {
            this.bounds = bounds;
            this.ground = bounds.minY + (adjustment == Adjustment.ENCAPSULATE ? 0 : groundDelta);
            this.top = adjustment == Adjustment.BOX || adjustment == Adjustment.ENCAPSULATE
                    ? Math.max(ground, bounds.maxY) : ground;
            this.adjustment = adjustment;
        }
    }

    static final class Builder {
        private final int startX;
        private final int startZ;
        private final int worldMinY;
        private final int worldMaxY;
        private final ObjectArrayList<Piece> pieces = new ObjectArrayList<>();
        private final ObjectArrayList<BlockPos> junctions = new ObjectArrayList<>();
        private final Previews previews;
        private int minY = Integer.MAX_VALUE;
        private int maxY = Integer.MIN_VALUE;
        private boolean trialChamber;

        Builder(int chunkX, int chunkZ, int worldMinY, int worldMaxY) {
            this(chunkX, chunkZ, worldMinY, worldMaxY, null);
        }

        Builder(int chunkX, int chunkZ, int worldMinY, int worldMaxY, @Nullable Previews previews) {
            this.startX = chunkX * 16;
            this.startZ = chunkZ * 16;
            this.worldMinY = worldMinY;
            this.worldMaxY = worldMaxY;
            this.previews = previews;
        }

        void observe(FFDJigsawStructureStart start, Adjustment adjustment) {
            if (previews != null) previews.observe(start, adjustment);
        }

        void piece(StructureBoundingBox bounds, int groundDelta) {
            piece(bounds, groundDelta, Adjustment.THIN);
        }

        void piece(StructureBoundingBox bounds, int groundDelta, Adjustment adjustment) {
            int padding = adjustment == Adjustment.BURY ? 5 : 11;
            if (!bounds.intersectsWith(startX - padding, startZ - padding,
                    startX + 15 + padding, startZ + 15 + padding)) return;
            trialChamber |= adjustment == Adjustment.ENCAPSULATE
                    && bounds.intersectsWith(startX, startZ, startX + 15, startZ + 15);
            Piece piece = new Piece(bounds, groundDelta, adjustment);
            pieces.add(piece);
            include(piece.ground, piece.top);
        }

        void junction(BlockPos position) {
            if (position.getX() < startX - 11 || position.getX() > startX + 26
                    || position.getZ() < startZ - 11 || position.getZ() > startZ + 26) return;
            junctions.add(position);
            include(position.getY(), position.getY());
        }

        public void include(int ground, int top) {
            minY = Math.min(minY, Math.max(worldMinY, ground - 12));
            maxY = Math.max(maxY, Math.min(worldMaxY - 1, top + 11));
        }

        FFDStructureBeard build() {
            if (minY > maxY) return EMPTY;
            int height = maxY - minY + 1;
            float[] result = new float[256 * height];
            Object[] pieceArray = pieces.elements();
            int pieceCount = pieces.size();
            for (int pieceIndex = 0; pieceIndex < pieceCount; pieceIndex++) {
                Piece piece = (Piece) pieceArray[pieceIndex];
                StructureBoundingBox bounds = piece.bounds;
                int radius = piece.adjustment == Adjustment.BURY ? 6 : 12;
                for (int localZ = 0; localZ < 16; localZ++) {
                    int blockZ = startZ + localZ;
                    int deltaZ = Math.max(0, Math.max(bounds.minZ - blockZ, blockZ - bounds.maxZ));
                    if (deltaZ >= radius) continue;
                    for (int localX = 0; localX < 16; localX++) {
                        int blockX = startX + localX;
                        int deltaX = Math.max(0, Math.max(bounds.minX - blockX, blockX - bounds.maxX));
                        if (deltaX >= radius) continue;
                        int offset = (localZ * 16 + localX) * height;
                        for (int blockY = Math.max(minY, piece.ground - 12);
                             blockY <= Math.min(maxY, piece.top + 11); blockY++) {
                            int heightFromGround = blockY - piece.ground;
                            if (piece.adjustment == Adjustment.BURY || piece.adjustment == Adjustment.ENCAPSULATE) {
                                boolean encapsulate = piece.adjustment == Adjustment.ENCAPSULATE;
                                int deltaY = encapsulate ? Math.max(0, Math.max(-heightFromGround, blockY - piece.top)) : heightFromGround;
                                float horizontal = deltaX * deltaX + deltaZ * deltaZ;
                                float distanceSquared = (encapsulate ? horizontal * 0.25F : horizontal) + deltaY * deltaY * 0.25F;
                                if (distanceSquared < 36.0F) {
                                    float density = 1.0F - MathHelper.sqrt(distanceSquared) / 6.0F;
                                    result[offset + blockY - minY] += encapsulate ? density * 0.8F : density;
                                }
                            } else {
                                int deltaY = piece.adjustment == Adjustment.BOX
                                        ? Math.max(0, Math.max(-heightFromGround, blockY - piece.top)) : heightFromGround;
                                result[offset + blockY - minY] += contribution(deltaX, deltaY, deltaZ, heightFromGround) * 0.8F;
                            }
                        }
                    }
                }
            }
            Object[] junctionArray = junctions.elements();
            int junctionCount = junctions.size();
            for (int junctionIndex = 0; junctionIndex < junctionCount; junctionIndex++) {
                BlockPos junction = (BlockPos) junctionArray[junctionIndex];
                for (int localZ = Math.max(0, junction.getZ() - 12 - startZ);
                     localZ <= Math.min(15, junction.getZ() + 11 - startZ); localZ++) {
                    for (int localX = Math.max(0, junction.getX() - 12 - startX);
                         localX <= Math.min(15, junction.getX() + 11 - startX); localX++) {
                        int offset = (localZ * 16 + localX) * height;
                        for (int blockY = Math.max(minY, junction.getY() - 12);
                             blockY <= Math.min(maxY, junction.getY() + 11); blockY++) {
                            result[offset + blockY - minY] += contribution(startX + localX - junction.getX(),
                                    blockY - junction.getY(), startZ + localZ - junction.getZ()) * 0.4F;
                        }
                    }
                }
            }
            return new FFDStructureBeard(startX, startZ, minY, height, result, trialChamber);
        }
    }
}
