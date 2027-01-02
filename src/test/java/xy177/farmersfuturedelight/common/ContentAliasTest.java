package xy177.farmersfuturedelight.common;

import it.unimi.dsi.fastutil.objects.Object2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectMap;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import net.minecraft.init.Bootstrap;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import net.minecraftforge.fml.relauncher.FMLInjectionData;

import java.io.File;
import java.lang.reflect.Field;
import java.lang.reflect.Method;

public final class ContentAliasTest {
    public static void main(String[] args) throws Exception {
        Field home = FMLInjectionData.class.getDeclaredField("minecraftHome");
        home.setAccessible(true);
        home.set(null, new File(".").getAbsoluteFile());
        Bootstrap.register();
        Object2ObjectLinkedOpenHashMap<String, String> content = table("CONTENT");
        Object2ObjectLinkedOpenHashMap<String, String> aliases = table("CONTENT_ALIASES");
        ObjectOpenHashSet<String> paths = new ObjectOpenHashSet<>(content.keySet());
        paths.addAll(aliases.keySet());
        for (ResourceLocation id : ForgeRegistries.ITEMS.getKeys()) paths.add(id.getResourcePath());
        for (String pattern : aliases.keySet()) {
            paths.add(pattern.replace("*", ""));
            paths.add(pattern.replace("*", "oxidized"));
        }
        for (int i = 0; i < 5000; i++) paths.add("unknown_" + i);
        paths.add("");
        paths.add("TEST_HARNESS");
        paths.add("resin_clump_blue_harness");
        FFDConfiguration config = new FFDConfiguration(new File("aliases.cfg"));
        for (boolean enabled : new boolean[]{true, false, true}) {
            for (String id : content.keySet()) config.get(content.get(id), "enable_" + id, true).set(enabled);
            config.prepare();
            for (String path : paths) {
                String key = original(content, aliases, path);
                if (!key.equals(FFDConfiguration.contentKey(path))
                        || config.contentEnabled(path) != config.contentStates().getBoolean(key)) {
                    throw new AssertionError(path);
                }
            }
            if (config.contentEnabled("cod") != enabled || config.contentEnabled("red_harness") != enabled)
                throw new AssertionError("Content state was cached");
        }
        Object2ObjectLinkedOpenHashMap<String, String> synthetic = new Object2ObjectLinkedOpenHashMap<>();
        for (String pattern : new String[]{"a*a", "ab*bc", "b*b*", "a*", "*a", "*"}) synthetic.put(pattern, pattern);
        Method compile = FFDConfiguration.class.getDeclaredMethod("compileWildcards", Object2ObjectLinkedOpenHashMap.class);
        compile.setAccessible(true);
        Object[] rules = (Object[]) compile.invoke(null, synthetic);
        Method matches = rules[0].getClass().getDeclaredMethod("matches", String.class);
        matches.setAccessible(true);
        int i = 0;
        for (String pattern : synthetic.keySet()) {
            int star = pattern.indexOf('*');
            for (String s : new String[]{"", "a", "abc", "ab", "abbc", "bb*", "bbb", "b*", "A"}) {
                boolean expected = s.startsWith(pattern.substring(0, star)) && s.endsWith(pattern.substring(star + 1));
                if (expected != (Boolean) matches.invoke(rules[i], s)) throw new AssertionError(pattern + " " + s);
            }
            i++;
        }
        System.out.println("Content alias paths per configuration: " + paths.size());
    }

    @SuppressWarnings("unchecked")
    private static Object2ObjectLinkedOpenHashMap<String, String> table(String name) throws Exception {
        Field field = FFDConfiguration.class.getDeclaredField(name);
        field.setAccessible(true);
        return (Object2ObjectLinkedOpenHashMap<String, String>) field.get(null);
    }

    private static String original(Object2ObjectLinkedOpenHashMap<String, String> content,
                                   Object2ObjectLinkedOpenHashMap<String, String> aliases, String path) {
        if (content.containsKey(path)) return path;
        String exact = aliases.get(path);
        if (exact != null) return exact;
        for (ObjectIterator<Object2ObjectMap.Entry<String, String>> it = aliases.object2ObjectEntrySet().fastIterator();
             it.hasNext(); ) {
            Object2ObjectMap.Entry<String, String> alias = it.next();
            String pattern = alias.getKey();
            int star = pattern.indexOf('*');
            if (star >= 0 && path.startsWith(pattern.substring(0, star))
                    && path.endsWith(pattern.substring(star + 1))) return alias.getValue();
        }
        return path;
    }
}
