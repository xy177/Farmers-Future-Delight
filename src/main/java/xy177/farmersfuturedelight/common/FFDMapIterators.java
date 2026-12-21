package xy177.farmersfuturedelight.common;

import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.objects.Object2BooleanMap;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectMap;
import it.unimi.dsi.fastutil.objects.Object2ReferenceMap;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import it.unimi.dsi.fastutil.objects.ObjectSet;
import it.unimi.dsi.fastutil.objects.Reference2ObjectMap;

import it.unimi.dsi.fastutil.objects.Reference2ReferenceMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;

public final class FFDMapIterators {
    private FFDMapIterators() {
    }

    public static <V> ObjectIterator<Long2ObjectMap.Entry<V>> fastIterator(Long2ObjectMap<V> map) {
        ObjectSet<Long2ObjectMap.Entry<V>> entries = map.long2ObjectEntrySet();
        return entries instanceof Long2ObjectMap.FastEntrySet
                ? ((Long2ObjectMap.FastEntrySet<V>) entries).fastIterator() : entries.iterator();
    }

    public static <K> ObjectIterator<Object2IntMap.Entry<K>> fastIterator(Object2IntMap<K> map) {
        ObjectSet<Object2IntMap.Entry<K>> entries = map.object2IntEntrySet();
        return entries instanceof Object2IntMap.FastEntrySet
                ? ((Object2IntMap.FastEntrySet<K>) entries).fastIterator() : entries.iterator();
    }

    public static <K> ObjectIterator<Object2BooleanMap.Entry<K>> fastIterator(Object2BooleanMap<K> map) {
        ObjectSet<Object2BooleanMap.Entry<K>> entries = map.object2BooleanEntrySet();
        return entries instanceof Object2BooleanMap.FastEntrySet
                ? ((Object2BooleanMap.FastEntrySet<K>) entries).fastIterator() : entries.iterator();
    }

    @SuppressWarnings("unchecked")
    public static <K, V> Iterator<? extends Map.Entry<K, V>> fastIterator(Map<K, V> map) {
        Set<? extends Map.Entry<K, V>> entries = map.entrySet();
        if (entries instanceof Object2ObjectMap.FastEntrySet) {
            return ((Object2ObjectMap.FastEntrySet<K, V>) entries).fastIterator();
        }
        if (entries instanceof Reference2ObjectMap.FastEntrySet) {
            return ((Reference2ObjectMap.FastEntrySet<K, V>) entries).fastIterator();
        }
        if (entries instanceof Object2ReferenceMap.FastEntrySet) {
            return ((Object2ReferenceMap.FastEntrySet<K, V>) entries).fastIterator();
        }
        if (entries instanceof Reference2ReferenceMap.FastEntrySet) {
            return ((Reference2ReferenceMap.FastEntrySet<K, V>) entries).fastIterator();
        }
        return entries.iterator();
    }
}
