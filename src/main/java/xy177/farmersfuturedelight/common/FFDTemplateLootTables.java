package xy177.farmersfuturedelight.common;

import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.storage.loot.LootContext;
import net.minecraft.world.storage.loot.LootEntry;
import net.minecraft.world.storage.loot.LootEntryEmpty;
import net.minecraft.world.storage.loot.LootEntryItem;
import net.minecraft.world.storage.loot.LootEntryTable;
import net.minecraft.world.storage.loot.LootPool;
import net.minecraft.world.storage.loot.LootTable;
import net.minecraft.world.storage.loot.LootTableManager;
import net.minecraft.world.storage.loot.RandomValueRange;
import net.minecraft.world.storage.loot.conditions.KilledByPlayer;
import net.minecraft.world.storage.loot.conditions.LootCondition;
import net.minecraft.world.storage.loot.conditions.RandomChance;
import net.minecraft.world.storage.loot.functions.LootFunction;
import net.minecraft.world.storage.loot.functions.SetCount;
import net.minecraft.world.storage.loot.functions.SetDamage;
import net.minecraft.world.storage.loot.functions.SetMetadata;
import net.minecraft.world.storage.loot.functions.SetNBT;
import net.minecraft.world.storage.loot.functions.Smelt;

import javax.annotation.Nonnull;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/**
 * Copies owner-resolved tables and executes the copies with the native loot engine.
 */
final class FFDTemplateLootTables {
    private static final Table ABSENT = emptyTable();
    private static final Table OWNER_ONLY = new Table(null, Collections.emptyList());

    private final Set<ResourceLocation> present;
    private final Set<ResourceLocation> ownerOnly;
    private final FrozenManager manager;

    FFDTemplateLootTables(Set<ResourceLocation> roots, Function<ResourceLocation, LootTable> load) {
        Map<ResourceLocation, Table> graph = new HashMap<>();
        Map<LootTable, Table> copies = new IdentityHashMap<>();
        Deque<ResourceLocation> pending = new ArrayDeque<>(roots);
        while (!pending.isEmpty()) {
            ResourceLocation id = pending.removeFirst();
            if (graph.containsKey(id)) continue;
            LootTable original = load.apply(id);
            Table table = copies.computeIfAbsent(original, FFDTemplateLootTables::copyTable);
            graph.put(id, table);
            pending.addAll(table.references);
        }

        Set<ResourceLocation> existing = new HashSet<>();
        Set<ResourceLocation> deferred = new HashSet<>();
        for (ResourceLocation root : roots) {
            if (graph.get(root) == ABSENT) continue;
            existing.add(root);
            if (needsOwner(root, graph)) deferred.add(root);
        }
        Map<ResourceLocation, LootTable> tables = new HashMap<>();
        graph.forEach((id, table) -> {
            if (table != OWNER_ONLY) tables.put(id, table.loot);
        });
        present = Collections.unmodifiableSet(existing);
        ownerOnly = Collections.unmodifiableSet(deferred);
        manager = new FrozenManager(Collections.unmodifiableMap(tables));
    }

    private static Table emptyTable() {
        LootTable loot = new LootTable(new LootPool[0]);
        loot.freeze();
        return new Table(loot, Collections.emptyList());
    }

    private static boolean needsOwner(ResourceLocation root, Map<ResourceLocation, Table> graph) {
        Set<ResourceLocation> seen = new HashSet<>();
        Deque<ResourceLocation> pending = new ArrayDeque<>();
        pending.add(root);
        while (!pending.isEmpty()) {
            ResourceLocation id = pending.removeFirst();
            if (!seen.add(id)) continue;
            Table table = graph.get(id);
            if (table == OWNER_ONLY) return true;
            pending.addAll(table.references);
        }
        return false;
    }

    private static Table copyTable(LootTable original) {
        if (original == LootTable.EMPTY_LOOT_TABLE) return ABSENT;
        if (original == null || original.getClass() != LootTable.class) return OWNER_ONLY;
        List<ResourceLocation> references = new ArrayList<>();
        LootPool[] pools = new LootPool[original.pools.size()];
        for (int i = 0; i < pools.length; i++) {
            LootPool pool = original.pools.get(i);
            if (pool == null || pool.getClass() != LootPool.class
                || !safeRange(pool.getRolls()) || !safeRange(pool.getBonusRolls())) {
                return OWNER_ONLY;
            }
            LootCondition[] conditions = pool.poolConditions.toArray(new LootCondition[0]);
            if (!safeConditions(conditions)) return OWNER_ONLY;
            LootEntry[] entries = new LootEntry[pool.lootEntries.size()];
            for (int j = 0; j < entries.length; j++) {
                entries[j] = copyEntry(pool.lootEntries.get(j), references);
                if (entries[j] == null) return OWNER_ONLY;
            }
            pools[i] = new LootPool(entries, conditions, pool.getRolls(), pool.getBonusRolls(), pool.getName());
        }
        LootTable loot = new LootTable(pools);
        loot.freeze();
        return new Table(loot, references);
    }

    private static LootEntry copyEntry(LootEntry entry, List<ResourceLocation> references) {
        if (entry == null) return null;
        Class<?> type = entry.getClass();
        if (type != LootEntryEmpty.class && type != LootEntryTable.class && type != LootEntryItem.class) return null;
        LootCondition[] conditions = copyConditions(entry.conditions);
        if (!safeConditions(conditions)) return null;
        String name = entry.getEntryName();
        if (type == LootEntryEmpty.class) {
            return new LootEntryEmpty(entry.weight, entry.quality, conditions, name);
        }
        if (type == LootEntryTable.class) {
            ResourceLocation reference = ((LootEntryTable) entry).table;
            if (reference == null) return null;
            references.add(reference);
            return new LootEntryTable(reference, entry.weight, entry.quality, conditions, name);
        }
        LootEntryItem item = (LootEntryItem) entry;
        if (item.item == null || item.functions == null) return null;
        LootFunction[] functions = new LootFunction[item.functions.length];
        for (int i = 0; i < functions.length; i++) {
            functions[i] = copyFunction(item.functions[i]);
            if (functions[i] == null) return null;
        }
        return new LootEntryItem(item.item, entry.weight, entry.quality, functions, conditions, name);
    }

    private static LootFunction copyFunction(LootFunction function) {
        if (function == null) return null;
        Class<?> type = function.getClass();
        if (type != SetCount.class && type != SetDamage.class && type != SetMetadata.class
            && type != SetNBT.class && type != Smelt.class) return null;
        LootCondition[] conditions = copyConditions(function.getConditions());
        if (!safeConditions(conditions)) return null;
        if (type == SetCount.class && safeRange(((SetCount) function).countRange)) {
            return new SetCount(conditions, ((SetCount) function).countRange);
        }
        if (type == SetDamage.class && safeRange(((SetDamage) function).damageRange)) {
            return new SetDamage(conditions, ((SetDamage) function).damageRange);
        }
        if (type == SetMetadata.class && safeRange(((SetMetadata) function).metaRange)) {
            return new SetMetadata(conditions, ((SetMetadata) function).metaRange);
        }
        if (type == SetNBT.class && ((SetNBT) function).tag != null) {
            return new SetNBT(conditions, ((SetNBT) function).tag.copy());
        }
        if (type == Smelt.class) return new Smelt(conditions);
        return null;
    }

    private static boolean safeConditions(LootCondition[] conditions) {
        for (LootCondition condition : conditions) {
            if (condition == null) return false;
            Class<?> type = condition.getClass();
            if (type != RandomChance.class && type != KilledByPlayer.class
                && !FFDBlockLootTables.privateCondition(condition)) return false;
        }
        return true;
    }

    private static LootCondition[] copyConditions(LootCondition[] conditions) {
        return conditions == null ? new LootCondition[0] : conditions.clone();
    }

    private static boolean safeRange(RandomValueRange range) {
        return range != null && range.getClass() == RandomValueRange.class;
    }

    boolean has(ResourceLocation id) {
        return present.contains(id);
    }

    boolean canApply(ResourceLocation id) {
        return !ownerOnly.contains(id);
    }

    List<ItemStack> generate(ResourceLocation id, World overlay) {
        LootContext context = new LootContext(0.0F, overlay instanceof WorldServer ? (WorldServer) overlay : null,
            manager, null, null, null);
        return manager.getLootTableFromLocation(id).generateLootForPools(overlay.rand, context);
    }

    private static final class Table {
        final LootTable loot;
        final List<ResourceLocation> references;

        Table(LootTable loot, List<ResourceLocation> references) {
            this.loot = loot;
            this.references = references;
        }
    }

    private static final class FrozenManager extends LootTableManager {
        private final Map<ResourceLocation, LootTable> tables;

        FrozenManager(Map<ResourceLocation, LootTable> tables) {
            super(null);
            this.tables = tables;
        }

        @Override
        public void reloadLootTables() {
            // The superclass constructor calls this. All data is supplied by the owner snapshot.
        }

        @Override
        public LootTable getLootTableFromLocation(@Nonnull ResourceLocation id) {
            LootTable table = tables.get(id);
            if (table == null) throw new IllegalStateException("Loot table was not captured: " + id);
            return table;
        }
    }
}
