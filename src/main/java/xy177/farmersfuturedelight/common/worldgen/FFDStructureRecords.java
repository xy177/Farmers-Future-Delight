package xy177.farmersfuturedelight.common.worldgen;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.math.ChunkPos;

import java.util.Arrays;

/**
 * Private generation-record codec. Accessors borrow the persisted NBT without opening templates.
 */
public final class FFDStructureRecords {
    private static final byte VERSION = 2;
    private static final String[] TYPES = {
        FFDStructureQueries.VILLAGE, FFDStructureQueries.ANCIENT_CITY, FFDStructureQueries.TRIAL_CHAMBERS,
        FFDStructureQueries.TRAIL_RUINS, FFDStructureQueries.CAMP, FFDStructureQueries.OUTPOST,
        FFDStructureQueries.BASTION, FFDStructureQueries.PORTAL, FFDStructureQueries.SHIPWRECK,
        FFDStructureQueries.OCEAN_RUIN, FFDStructureQueries.TREASURE
    };
    // The fixed types and variants use their established pipeline IDs.
    private static final int TYPE_BASE = 9;
    private static final String[] VARIANTS = {
        "", "desert", "jungle", "plains", "savanna", "snow", "swamp", "taiga",
        "bamboo_jungle", "birch_forest", "cherry_grove", "dappled_forest", "flower_forest",
        "forest", "meadow", "old_growth_birch_forest", "old_growth_pine_taiga", "old_growth_spruce_taiga",
        "pale_garden", "snowy_taiga", "sparse_jungle", "windswept_forest", "wooded_badlands", "warm", "cold"
    };
    private static final String[] SHIPWRECK_TEMPLATES = {
        "with_mast", "upsidedown_full", "upsidedown_fronthalf", "upsidedown_backhalf",
        "sideways_full", "sideways_fronthalf", "sideways_backhalf", "rightsideup_full",
        "rightsideup_fronthalf", "rightsideup_backhalf", "with_mast_degraded",
        "upsidedown_full_degraded", "upsidedown_fronthalf_degraded", "upsidedown_backhalf_degraded",
        "sideways_full_degraded", "sideways_fronthalf_degraded", "sideways_backhalf_degraded",
        "rightsideup_full_degraded", "rightsideup_fronthalf_degraded", "rightsideup_backhalf_degraded"
    };
    private static final String[] RUIN_TEMPLATES = ruinTemplates();
    private static final String[] PORTAL_TEMPLATES = {
        "portal_1", "portal_2", "portal_3", "portal_4", "portal_5", "portal_6",
        "portal_7", "portal_8", "portal_9", "portal_10", "giant_portal_1", "giant_portal_2", "giant_portal_3"
    };
    private static final String[] PORTAL_SITES = {
        "LAND", "UNDERGROUND", "MOUNTAIN", "DESERT", "JUNGLE", "OCEAN", "SWAMP", "NETHER"
    };

    private FFDStructureRecords() {
    }

    private static String[] ruinTemplates() {
        String[] templates = new String[48];
        int next = 0;
        for (int i = 1; i <= 8; i++) templates[next++] = "warm_" + i;
        for (int i = 4; i <= 7; i++) templates[next++] = "big_warm_" + i;
        for (String family : new String[]{"brick_", "cracked_", "mossy_"}) {
            for (int i = 1; i <= 8; i++) templates[next++] = family + i;
        }
        for (String family : new String[]{"big_brick_", "big_cracked_", "big_mossy_"}) {
            for (int i : new int[]{1, 2, 3, 8}) templates[next++] = family + i;
        }
        return templates;
    }

    static boolean compact(NBTTagCompound record) {
        if (!record.hasKey("V")) return false;
        if (!record.hasKey("V", 1) || record.getByte("V") != VERSION) {
            throw new IllegalArgumentException("Invalid FFD structure record version");
        }
        return true;
    }

    static NBTTagCompound header(long seed, int x, int z) {
        NBTTagCompound result = new NBTTagCompound();
        result.setByte("V", VERSION);
        result.setLong("S", seed);
        result.setLong("C", ChunkPos.asLong(x, z));
        return result;
    }

    private static void require(NBTTagCompound tag, String key, int type) {
        if (!tag.hasKey(key, type)) throw new IllegalArgumentException("Missing or invalid FFD structure field " + key);
    }

    static long seed(NBTTagCompound record) {
        String key = compact(record) ? "S" : "Seed";
        require(record, key, 4);
        return record.getLong(key);
    }

    public static int chunkX(NBTTagCompound record) {
        if (compact(record)) {
            require(record, "C", 4);
            return (int) record.getLong("C");
        }
        require(record, "ChunkX", 3);
        return record.getInteger("ChunkX");
    }

    public static int chunkZ(NBTTagCompound record) {
        if (compact(record)) {
            require(record, "C", 4);
            return (int) (record.getLong("C") >> 32);
        }
        require(record, "ChunkZ", 3);
        return record.getInteger("ChunkZ");
    }

    static int dimension(NBTTagCompound record) {
        String key = compact(record) ? "D" : "Dimension";
        require(record, key, 3);
        return record.getInteger(key);
    }

    static void writeType(NBTTagCompound record, String type) {
        writeName(record, "T", type, TYPES, TYPE_BASE);
    }

    static String type(NBTTagCompound record) {
        if (compact(record)) return readName(record, "T", TYPES, TYPE_BASE);
        require(record, "Type", 8);
        return record.getString("Type");
    }

    static void writeVariant(NBTTagCompound record, String variant) {
        if (!variant.isEmpty()) writeName(record, "A", variant, VARIANTS, 1);
    }

    static String variant(NBTTagCompound record) {
        String key = compact(record) ? "A" : "Variant";
        if (!record.hasKey(key)) return null;
        if (compact(record)) return readName(record, key, VARIANTS, 1);
        require(record, key, 8);
        return record.getString(key);
    }

    private static void writeName(NBTTagCompound tag, String key, String name, String[] names, int base) {
        for (int i = 0; i < names.length; i++) {
            if (names[i].equals(name)) {
                tag.setByte(key, (byte) (base + i));
                return;
            }
        }
        tag.setString(key, name);
    }

    private static String readName(NBTTagCompound tag, String key, String[] names, int base) {
        if (tag.hasKey(key, 1)) {
            int index = (tag.getByte(key) & 255) - base;
            if (index < 0 || index >= names.length)
                throw new IllegalArgumentException("Unknown FFD structure code " + key);
            return names[index];
        }
        require(tag, key, 8);
        return tag.getString(key);
    }

    static void writePieces(NBTTagCompound record, NBTTagList pieces) {
        if (pieces.tagCount() == 0) record.setByte("P", (byte) 0);
        else record.setTag("P", pieces);
    }

    /**
     * Number of actual template/structure pieces, with buried treasure represented by zero.
     */
    public static int pieceCount(NBTTagCompound record) {
        if (compact(record)) {
            if (record.hasKey("P", 1)) {
                if (record.getByte("P") != 0) throw new IllegalArgumentException("Invalid empty FFD structure");
                return 0;
            }
            if (record.hasKey("P", 10)) return 1;
            return list(record, "P").tagCount();
        }
        if (record.hasKey("Piece", 10)) return 1;
        return list(record, "Pieces").tagCount();
    }

    static int templateCount(NBTTagCompound record) {
        if (compact(record) ? record.hasKey("P", 10) : !record.hasKey("Pieces", 9)) {
            throw new IllegalArgumentException("Invalid FFD template piece list");
        }
        return pieceCount(record);
    }

    static NBTTagCompound portalPiece(NBTTagCompound record) {
        String key = compact(record) ? "P" : "Piece";
        require(record, key, 10);
        return record.getCompoundTag(key);
    }

    private static NBTTagList list(NBTTagCompound record, String key) {
        require(record, key, 9);
        NBTTagList list = (NBTTagList) record.getTag(key);
        if (list.tagCount() != 0 && list.getTagType() != 10) {
            throw new IllegalArgumentException("Invalid FFD structure pieces");
        }
        return list;
    }

    static NBTTagCompound piece(NBTTagCompound record, int index) {
        if (index < 0 || index >= pieceCount(record))
            throw new IndexOutOfBoundsException("FFD structure piece " + index);
        if (compact(record)) {
            if (record.hasKey("P", 10)) return record.getCompoundTag("P");
            return list(record, "P").getCompoundTagAt(index);
        }
        if (record.hasKey("Piece", 10)) return record.getCompoundTag("Piece");
        return list(record, "Pieces").getCompoundTagAt(index);
    }

    /**
     * Borrowed absolute bounds: minX/minY/minZ/maxX/maxY/maxZ. The caller must not modify the array.
     */
    public static int[] pieceBounds(NBTTagCompound record, int index) {
        NBTTagCompound piece = piece(record, index);
        if (!compact(record)) return bounds(piece, "BB");
        if (!piece.hasKey("B") && piece.hasKey("E", 10)) return bounds(piece.getCompoundTag("E"), "BB");
        return bounds(piece, "B");
    }

    private static int[] bounds(NBTTagCompound tag, String key) {
        require(tag, key, 11);
        int[] box = tag.getIntArray(key);
        if (box.length != 6 || box[0] > box[3] || box[1] > box[4] || box[2] > box[5]) {
            throw new IllegalArgumentException("Invalid FFD structure bounds");
        }
        return box;
    }

    public static boolean oceanResolved(NBTTagCompound record) {
        String key = compact(record) ? "Y" : "ResolvedY";
        if (!record.hasKey(key)) return false;
        require(record, key, 11);
        if (record.getIntArray(key).length != pieceCount(record))
            throw new IllegalArgumentException("Invalid ocean heights");
        return true;
    }

    static int[] oceanHeights(NBTTagCompound record) {
        return oceanResolved(record) ? record.getIntArray(compact(record) ? "Y" : "ResolvedY") : null;
    }

    public static boolean oceanWarm(NBTTagCompound record) {
        NBTTagCompound piece = piece(record, 0);
        return compact(record) ? (flags(piece) & 1) != 0 : piece.getBoolean("Warm");
    }

    public static int oceanHeightOffset(NBTTagCompound record, int index) {
        int[] heights = oceanHeights(record);
        if (heights == null) throw new IllegalArgumentException("Unresolved ocean structure");
        NBTTagCompound piece = piece(record, index);
        int y = compact(record) ? origin(piece)[1] : piece.getInteger("TPY");
        return heights[index] - y;
    }

    public static boolean portalRequiresTerrain(NBTTagCompound record) {
        String key = compact(record) ? "U" : "UnresolvedNetherHeight";
        return optionalBoolean(record, key);
    }

    private static boolean optionalBoolean(NBTTagCompound tag, String key) {
        if (!tag.hasKey(key)) return false;
        require(tag, key, 1);
        byte value = tag.getByte(key);
        if (value != 0 && value != 1) throw new IllegalArgumentException("Invalid FFD structure flag " + key);
        return value == 1;
    }

    private static int optionalInt(NBTTagCompound tag, String key, int fallback) {
        if (!tag.hasKey(key)) return fallback;
        require(tag, key, 3);
        return tag.getInteger(key);
    }

    private static int flags(NBTTagCompound tag) {
        if (!tag.hasKey("F")) return 0;
        require(tag, "F", 1);
        return tag.getByte("F") & 255;
    }

    private static void writeFlags(NBTTagCompound tag, int flags) {
        if (flags != 0) tag.setByte("F", (byte) flags);
    }

    private static void copyTag(NBTTagCompound from, String source, NBTTagCompound to, String target, int type) {
        require(from, source, type);
        to.setTag(target, from.getTag(source));
    }

    static NBTTagCompound compactJigsawPiece(NBTTagCompound legacy) {
        NBTTagCompound result = new NBTTagCompound();
        if (legacy.hasKey("External", 10)) {
            NBTTagCompound external = legacy.getCompoundTag("External");
            if (!external.hasKey("BB", 11) || !Arrays.equals(bounds(legacy, "BB"), external.getIntArray("BB"))) {
                copyTag(legacy, "BB", result, "B", 11);
            }
            copyTag(legacy, "External", result, "E", 10);
            return result;
        }
        copyTag(legacy, "BB", result, "B", 11);
        if (legacy.hasKey("Element", 2)) copyTag(legacy, "Element", result, "I", 2);
        else copyTag(legacy, "Element", result, "I", 8);
        copyTag(legacy, "Origin", result, "O", 4);
        byte rotation = FFDTransformIds.rotationCode(legacy, "Rotation");
        if (rotation != FFDTransformIds.ROTATE_NONE) result.setByte("R", rotation);
        copyTag(legacy, "Seed", result, "S", 4);
        int ground = legacy.getInteger("GroundDelta");
        if (ground != 1) result.setInteger("G", ground);
        if (legacy.getBoolean("Rigid")) result.setBoolean("F", true);
        NBTTagList junctions = legacy.getTagList("Junctions", 4);
        if (junctions.tagCount() != 0) result.setTag("J", junctions);
        return result;
    }

    static NBTTagCompound legacyJigsawPiece(NBTTagCompound compact) {
        NBTTagCompound result = new NBTTagCompound();
        if (compact.hasKey("E")) {
            copyTag(compact, "E", result, "External", 10);
            if (compact.hasKey("B")) copyTag(compact, "B", result, "BB", 11);
            else copyTag(compact.getCompoundTag("E"), "BB", result, "BB", 11);
            return result;
        }
        copyTag(compact, "B", result, "BB", 11);
        if (compact.hasKey("I", 2)) copyTag(compact, "I", result, "Element", 2);
        else copyTag(compact, "I", result, "Element", 8);
        copyTag(compact, "O", result, "Origin", 4);
        result.setByte("Rotation", rotation(compact));
        copyTag(compact, "S", result, "Seed", 4);
        result.setInteger("GroundDelta", optionalInt(compact, "G", 1));
        result.setBoolean("Rigid", optionalBoolean(compact, "F"));
        if (compact.hasKey("J")) {
            require(compact, "J", 9);
            NBTTagList junctions = (NBTTagList) compact.getTag("J");
            if (junctions.tagCount() != 0 && junctions.getTagType() != 4) {
                throw new IllegalArgumentException("Invalid FFD structure junctions");
            }
            result.setTag("Junctions", junctions);
        } else result.setTag("Junctions", new NBTTagList());
        return result;
    }

    private static byte rotation(NBTTagCompound tag) {
        return tag.hasKey("R") ? FFDTransformIds.rotationCode(tag, "R") : FFDTransformIds.ROTATE_NONE;
    }

    private static String[] oceanTemplates(FFDOceanPlans.Kind kind) {
        return kind == FFDOceanPlans.Kind.SHIPWRECK ? SHIPWRECK_TEMPLATES : RUIN_TEMPLATES;
    }

    private static int[] origin(NBTTagCompound piece) {
        require(piece, "O", 11);
        int[] origin = piece.getIntArray("O");
        if (origin.length != 3) throw new IllegalArgumentException("Invalid ocean piece origin");
        return origin;
    }

    static NBTTagCompound compactOceanPiece(FFDOceanPlans.Kind kind, NBTTagCompound legacy) {
        NBTTagCompound result = new NBTTagCompound();
        copyTag(legacy, "BB", result, "B", 11);
        result.setIntArray("O", new int[]{legacy.getInteger("TPX"), legacy.getInteger("TPY"), legacy.getInteger("TPZ")});
        writeName(result, "T", legacy.getString("Template"), oceanTemplates(kind), 1);
        byte rotation = FFDTransformIds.rotationCode(legacy, "Rot");
        if (rotation != FFDTransformIds.ROTATE_NONE) result.setByte("R", rotation);
        if (kind == FFDOceanPlans.Kind.SHIPWRECK) {
            int palette = legacy.getInteger("Palette");
            if (palette != 0) result.setInteger("A", palette);
            int offset = legacy.getInteger("YOffset");
            if (offset != 0) result.setInteger("Y", offset);
            writeFlags(result, (legacy.getBoolean("Beached") ? 1 : 0) | (legacy.getBoolean("HeightResolved") ? 8 : 0));
            NBTTagList pending = legacy.getTagList("PendingPlacements", 10);
            if (pending.tagCount() != 0) result.setTag("Q", pending);
        } else {
            boolean warm = legacy.getBoolean("Warm");
            int flags = (warm ? 1 : 0) | (legacy.getBoolean("Large") ? 2 : 0)
                | (legacy.getBoolean("Primary") ? 4 : 0) | (legacy.getBoolean("HeightResolved") ? 8 : 0)
                | (legacy.getBoolean(warm ? "WarmArchaeology" : "ColdArchaeology") ? 16 : 0);
            writeFlags(result, flags);
            result.setFloat("I", legacy.getFloat("Integrity"));
            int variant = legacy.getInteger("Variant");
            if (variant != -1) result.setInteger("A", variant);
        }
        return result;
    }

    static NBTTagCompound legacyOceanPiece(FFDOceanPlans.Kind kind, NBTTagCompound compact) {
        NBTTagCompound result = new NBTTagCompound();
        copyTag(compact, "B", result, "BB", 11);
        int[] origin = origin(compact);
        result.setInteger("TPX", origin[0]);
        result.setInteger("TPY", origin[1]);
        result.setInteger("TPZ", origin[2]);
        result.setString("Template", readName(compact, "T", oceanTemplates(kind), 1));
        result.setString("Rot", FFDTransformIds.rotation(rotation(compact)).name());
        int flags = flags(compact);
        result.setBoolean("HeightResolved", (flags & 8) != 0);
        if (kind == FFDOceanPlans.Kind.SHIPWRECK) {
            if ((flags & ~9) != 0) throw new IllegalArgumentException("Invalid shipwreck flags");
            result.setInteger("Palette", optionalInt(compact, "A", 0));
            result.setInteger("YOffset", optionalInt(compact, "Y", 0));
            result.setBoolean("Beached", (flags & 1) != 0);
            if (compact.hasKey("Q")) result.setTag("PendingPlacements", list(compact, "Q"));
        } else {
            if ((flags & ~31) != 0) throw new IllegalArgumentException("Invalid ocean ruin flags");
            boolean warm = (flags & 1) != 0;
            result.setBoolean("Warm", warm);
            result.setBoolean("Large", (flags & 2) != 0);
            result.setBoolean("Primary", (flags & 4) != 0);
            result.setBoolean(warm ? "WarmArchaeology" : "ColdArchaeology", (flags & 16) != 0);
            require(compact, "I", 5);
            result.setFloat("Integrity", compact.getFloat("I"));
            result.setInteger("Variant", optionalInt(compact, "A", -1));
        }
        return result;
    }

    static NBTTagCompound compactPortalPiece(NBTTagCompound legacy) {
        NBTTagCompound result = new NBTTagCompound();
        copyTag(legacy, "BB", result, "B", 11);
        copyTag(legacy, "Origin", result, "O", 4);
        writeName(result, "T", legacy.getString("Template"), PORTAL_TEMPLATES, 1);
        writeName(result, "I", legacy.getString("Site"), PORTAL_SITES, 1);
        byte rotation = FFDTransformIds.rotationCode(legacy, "Rotation");
        if (rotation != FFDTransformIds.ROTATE_NONE) result.setByte("R", rotation);
        byte mirror = FFDTransformIds.mirrorCode(legacy, "Mirror");
        if (mirror != FFDTransformIds.MIRROR_NONE) result.setByte("M", mirror);
        if (legacy.getBoolean("Cold")) result.setBoolean("F", true);
        copyTag(legacy, "Seed", result, "S", 4);
        return result;
    }

    static NBTTagCompound legacyPortalPiece(NBTTagCompound compact) {
        NBTTagCompound result = new NBTTagCompound();
        copyTag(compact, "B", result, "BB", 11);
        copyTag(compact, "O", result, "Origin", 4);
        result.setString("Template", readName(compact, "T", PORTAL_TEMPLATES, 1));
        result.setString("Site", readName(compact, "I", PORTAL_SITES, 1));
        result.setByte("Rotation", rotation(compact));
        result.setByte("Mirror", compact.hasKey("M") ? FFDTransformIds.mirrorCode(compact, "M") : FFDTransformIds.MIRROR_NONE);
        result.setBoolean("Cold", optionalBoolean(compact, "F"));
        copyTag(compact, "S", result, "Seed", 4);
        return result;
    }
}
