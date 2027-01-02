package xy177.farmersfuturedelight.common.worldgen;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import net.minecraft.world.storage.MapData;
import net.minecraft.world.storage.MapDecoration;

import javax.annotation.Nullable;
import java.util.Arrays;
import java.util.function.IntUnaryOperator;

public final class FFDOceanLoot {
    private static final int SLOT_COUNT = 27;
    private static final String MAP_TOKEN = "FFDPrivateOceanMap";
    private static final int TABLE_MASK = 7, EAGER = 8;
    // Persisted private table IDs. Existing entries must keep their positions.
    private static final ResourceLocation[] TABLES = {
        FFDOceanStructures.SHIPWRECK_MAP_LOOT,
        FFDOceanStructures.SHIPWRECK_SUPPLY_LOOT,
        FFDOceanStructures.SHIPWRECK_TREASURE_LOOT,
        FFDOceanStructures.OCEAN_RUIN_SMALL_LOOT,
        FFDOceanStructures.OCEAN_RUIN_BIG_LOOT,
        FFDOceanStructures.BURIED_TREASURE_LOOT
    };

    private FFDOceanLoot() {}

    @FunctionalInterface
    public interface MapLocator {
        @Nullable BlockPos locate(BlockPos origin, int radius);
    }

    public static NBTTagCompound payload(ResourceLocation table, long seed, boolean eager, @Nullable NBTTagCompound template) {
        NBTTagCompound result = new NBTTagCompound();
        result.setByte("L", (byte) (tableId(table) | (eager ? EAGER : 0)));
        result.setLong("S", seed);
        if (template != null) result.setTag("T", template.copy());
        return result;
    }

    public static boolean eager(NBTTagCompound payload) {
        return eager(code(payload));
    }

    public static long seed(NBTTagCompound payload) {
        String key = payload.hasKey("L") ? "S" : "Seed";
        if (!payload.hasKey(key, 4)) throw new IllegalArgumentException("Invalid ocean chest seed");
        return payload.getLong(key);
    }

    public static ResourceLocation table(NBTTagCompound payload) {
        return table(code(payload));
    }

    /**
     * Validates the compact or historical envelope once for a complete owner-side installation.
     */
    public static int code(NBTTagCompound payload) {
        if (payload.hasKey("L")) return compactCode(payload);
        checkLegacy(payload);
        return tableId(new ResourceLocation(payload.getString("Table"))) | (payload.getBoolean("Eager") ? EAGER : 0);
    }

    public static ResourceLocation table(int code) {
        return TABLES[checkedCode(code) & TABLE_MASK];
    }

    public static boolean eager(int code) {
        return (checkedCode(code) & EAGER) != 0;
    }

    @Nullable
    static NBTTagCompound template(NBTTagCompound payload) {
        String key = payload.hasKey("L") ? "T" : "Template";
        return payload.hasKey(key, 10) ? payload.getCompoundTag(key).copy() : null;
    }

    private static int tableId(ResourceLocation table) {
        for (int i = 0; i < TABLES.length; i++) if (TABLES[i].equals(table)) return i;
        throw new IllegalArgumentException("Unknown ocean loot table " + table);
    }

    private static int compactCode(NBTTagCompound payload) {
        if (!payload.hasKey("L", 1) || !payload.hasKey("S", 4)
            || payload.hasKey("Table") || payload.hasKey("Seed") || payload.hasKey("Eager") || payload.hasKey("Template")
            || payload.hasKey("T") && !payload.hasKey("T", 10)) {
            throw new IllegalArgumentException("Invalid ocean chest loot");
        }
        return checkedCode(payload.getByte("L") & 255);
    }

    private static int checkedCode(int code) {
        if ((code & ~(TABLE_MASK | EAGER)) != 0 || (code & TABLE_MASK) >= TABLES.length) {
            throw new IllegalArgumentException("Unknown ocean loot table code " + code);
        }
        return code;
    }

    private static void checkLegacy(NBTTagCompound payload) {
        if (!payload.hasKey("Table", 8) || !payload.hasKey("Seed", 4) || !payload.hasKey("Eager", 1)
            || payload.hasKey("S") || payload.hasKey("T")
            || payload.hasKey("Template") && !payload.hasKey("Template", 10)) {
            throw new IllegalArgumentException("Invalid ocean chest loot");
        }
    }

    public static ChestLoot prepare(WorldServer world, BlockPos pos, NBTTagCompound payload, MapLocator locator) {
        if (!world.isCallingFromMinecraftThread()) {
            throw new IllegalStateException("Eager ocean loot requires the world thread");
        }
        int code = code(payload);
        if (!eager(code)) {
            throw new IllegalStateException("Eager ocean loot requires the world thread");
        }
        ResourceLocation table = table(code);
        TileEntityChest chest = new TileEntityChest() {
            @Override public void markDirty() {}
        };
        chest.setWorld(world);
        NBTTagCompound template = template(payload);
        if (template != null) chest.readFromNBT(template);
        chest.setPos(pos.toImmutable());
        chest.setLootTable(table, seed(payload));
        ObjectArrayList<BlockPos> targets = new ObjectArrayList<>();
        FFDBuriedTreasureMapFunction.prepare(pos, origin -> {
            BlockPos target = locator.locate(origin, 100);
            if (target == null) return ItemStack.EMPTY;
            ItemStack map = new ItemStack(Items.FILLED_MAP);
            MapData.addTargetDecoration(map, target, "+", MapDecoration.Type.TARGET_X);
            map.setTranslatableName("filled_map.buried_treasure");
            map.getTagCompound().setInteger(MAP_TOKEN, targets.size());
            targets.add(target.toImmutable());
            return map;
        }, () -> chest.fillWithLoot(null));
        return freeze(chest, targets);
    }

    public static void installLazy(TileEntityChest chest, NBTTagCompound payload) {
        int code = code(payload);
        if (eager(code)) throw new IllegalArgumentException("Expected a deferred loot table");
        requireOwner(chest);
        chest.setLootTable(table(code), seed(payload));
        chest.markDirty();
    }

    private static void requireOwner(TileEntityChest chest) {
        if (!(chest.getWorld() instanceof WorldServer)
                || !((WorldServer) chest.getWorld()).isCallingFromMinecraftThread()) {
            throw new IllegalStateException("Ocean chest installation requires the world thread");
        }
    }

    private static ChestLoot freeze(TileEntityChest chest, ObjectArrayList<BlockPos> rawTargets) {
        NBTTagCompound[] stacks = new NBTTagCompound[SLOT_COUNT];
        int[] maps = new int[SLOT_COUNT];
        Arrays.fill(maps, -1);
        int[] mapped = new int[rawTargets.size()];
        Arrays.fill(mapped, -1);
        ObjectArrayList<BlockPos> targets = new ObjectArrayList<>(mapped.length);
        for (int slot = 0; slot < SLOT_COUNT; slot++) {
            ItemStack stack = chest.getStackInSlot(slot);
            if (stack.isEmpty()) continue;
            NBTTagCompound data = stack.writeToNBT(new NBTTagCompound());
            NBTTagCompound tag = data.getCompoundTag("tag");
            if (stack.getItem() == Items.FILLED_MAP && tag.hasKey(MAP_TOKEN, 3)) {
                int token = tag.getInteger(MAP_TOKEN);
                if (token < 0 || token >= mapped.length) throw new IllegalStateException("Unknown private map");
                if (mapped[token] < 0) {
                    mapped[token] = targets.size();
                    targets.add(rawTargets.get(token));
                }
                maps[slot] = mapped[token];
                tag.removeTag(MAP_TOKEN);
            }
            stacks[slot] = data;
        }
        return new ChestLoot(stacks, maps, targets.toArray(new BlockPos[0]));
    }

    public static final class ChestLoot {
        private final NBTTagCompound[] stacks;
        private final int[] maps;
        private final BlockPos[] targets;

        private ChestLoot(NBTTagCompound[] stacks, int[] maps, BlockPos[] targets) {
            this.stacks = stacks;
            this.maps = maps;
            this.targets = targets;
        }

        public int mapCount() { return targets.length; }
        public BlockPos mapTarget(int index) { return targets[index]; }
        public int mapAtSlot(int slot) { return maps[slot]; }

        public static ChestLoot restore(NBTTagCompound tag) {
            NBTTagList targetList = readTargets(tag);
            BlockPos[] targets = new BlockPos[targetList.tagCount()];
            for (int i = 0, count = targets.length; i < count; i++) {
                targets[i] = BlockPos.fromLong(targetList.getCompoundTagAt(i).getLong("Position"));
            }
            NBTTagCompound[] stacks = new NBTTagCompound[SLOT_COUNT];
            int[] maps = new int[SLOT_COUNT];
            Arrays.fill(maps, -1);
            readSlots(tag, targets.length, (slot, stack, map) -> {
                stacks[slot] = stack.copy();
                maps[slot] = map;
            });
            return new ChestLoot(stacks, maps, targets);
        }

        /**
         * Validated map index and representative slot without restoring ItemStack tags.
         */
        public static MapBindings mapBindings(NBTTagCompound tag) {
            NBTTagList targets = readTargets(tag);
            int[] slots = unassigned(targets.tagCount());
            readSlots(tag, slots.length, (slot, stack, map) -> {
                if (map >= 0) recordMapSlot(slots, slot, stack, map);
            });
            requireAssigned(slots);
            return new MapBindings(slots, targets);
        }

        private static NBTTagList readTargets(NBTTagCompound tag) {
            if (tag.getInteger("Version") != 1) throw new IllegalArgumentException("Invalid ocean inventory");
            NBTTagList targets = compoundList(tag, "Targets");
            if (targets.tagCount() > SLOT_COUNT) throw new IllegalArgumentException("Too many ocean maps");
            for (int i = 0; i < targets.tagCount(); i++)
                if (!targets.getCompoundTagAt(i).hasKey("Position", 4))
                    throw new IllegalArgumentException("Invalid ocean map target");
            return targets;
        }

        private static NBTTagList compoundList(NBTTagCompound tag, String key) {
            if (!tag.hasKey(key, 9)) throw new IllegalArgumentException("Missing ocean inventory " + key);
            NBTTagList list = (NBTTagList) tag.getTag(key);
            if (list.tagCount() != 0 && list.getTagType() != 10)
                throw new IllegalArgumentException("Invalid ocean inventory " + key);
            return list;
        }

        private static void readSlots(NBTTagCompound tag, int targetCount, SlotConsumer consume) {
            NBTTagList items = compoundList(tag, "Items");
            int occupied = 0;
            for (int i = 0, count = items.tagCount(); i < count; i++) {
                NBTTagCompound entry = items.getCompoundTagAt(i);
                int slot = entry.getInteger("Slot");
                if (!entry.hasKey("Slot", 3) || slot < 0 || slot >= SLOT_COUNT || (occupied & (1 << slot)) != 0
                        || !entry.hasKey("Stack", 10)) throw new IllegalArgumentException("Invalid ocean inventory slot");
                occupied |= 1 << slot;
                int map = -1;
                if (entry.hasKey("Map")) {
                    if (!entry.hasKey("Map", 3)) throw new IllegalArgumentException("Invalid ocean inventory map");
                    map = entry.getInteger("Map");
                    if (map < 0 || map >= targetCount)
                        throw new IllegalArgumentException("Invalid ocean inventory map");
                }
                consume.accept(slot, entry.getCompoundTag("Stack"), map);
            }
        }

        private static int[] unassigned(int count) {
            int[] slots = new int[count];
            Arrays.fill(slots, -1);
            return slots;
        }

        private static void recordMapSlot(int[] slots, int slot, NBTTagCompound stack, int map) {
            if (!"minecraft:filled_map".equals(stack.getString("id")) || stack.getByte("Count") <= 0)
                throw new IllegalArgumentException("Invalid ocean map item at " + slot);
            if (slots[map] < 0 || slot < slots[map]) slots[map] = slot;
        }

        private static void requireAssigned(int[] slots) {
            for (int slot : slots)
                if (slot < 0) throw new IllegalArgumentException("Unassigned ocean map");
        }

        public NBTTagCompound save() {
            NBTTagCompound tag = new NBTTagCompound();
            tag.setInteger("Version", 1);
            NBTTagList items = new NBTTagList();
            NBTTagList targetsList = new NBTTagList();
            for (BlockPos blockPos : targets) {
                NBTTagCompound target = new NBTTagCompound();
                target.setLong("Position", blockPos.toLong());
                targetsList.appendTag(target);
            }
            for (int slot = 0; slot < SLOT_COUNT; slot++) {
                if (stacks[slot] == null) continue;
                NBTTagCompound entry = new NBTTagCompound();
                entry.setInteger("Slot", slot);
                entry.setTag("Stack", stacks[slot].copy());
                if (maps[slot] >= 0) entry.setInteger("Map", maps[slot]);
                items.appendTag(entry);
            }
            tag.setTag("Items", items);
            tag.setTag("Targets", targetsList);
            return tag;
        }

        public int[] mapSlots() {
            int[] slots = unassigned(targets.length);
            for (int slot = 0; slot < SLOT_COUNT; slot++) {
                int map = maps[slot];
                if (map >= 0) recordMapSlot(slots, slot, stacks[slot], map);
            }
            requireAssigned(slots);
            return slots;
        }

        @FunctionalInterface
        private interface SlotConsumer {
            void accept(int slot, NBTTagCompound stack, int map);
        }

        public void install(TileEntityChest chest, IntUnaryOperator mapIdAt) {
            requireOwner(chest);
            int[] ids = new int[targets.length];
            for (int i = 0, count = ids.length; i < count; i++) {
                ids[i] = mapIdAt.applyAsInt(i);
                if (ids[i] < 0) throw new IllegalArgumentException("Invalid ocean map ID");
            }
            ItemStack[] inventory = new ItemStack[SLOT_COUNT];
            for (int slot = 0; slot < SLOT_COUNT; slot++) {
                ItemStack stack = stacks[slot] == null ? ItemStack.EMPTY : new ItemStack(stacks[slot].copy());
                if (maps[slot] >= 0) {
                    if (stack.getItem() != Items.FILLED_MAP) throw new IllegalStateException("Invalid ocean map item");
                    stack.setItemDamage(ids[maps[slot]]);
                }
                inventory[slot] = stack;
            }
            chest.setLootTable(null, 0);
            for (int slot = 0; slot < SLOT_COUNT; slot++) chest.setInventorySlotContents(slot, inventory[slot]);
            chest.markDirty();
        }
    }

    /**
     * A read-only view over the target rows. The caller must keep the inventory unchanged while reading it.
     */
    public static final class MapBindings {
        private final int[] slots;
        private final NBTTagList targets;

        private MapBindings(int[] slots, NBTTagList targets) {
            this.slots = slots;
            this.targets = targets;
        }

        public int count() {
            return slots.length;
        }

        public int slot(int index) {
            return slots[index];
        }

        public long target(int index) {
            return targets.getCompoundTagAt(index).getLong("Position"); }
    }
}
