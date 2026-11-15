package xy177.farmersfuturedelight.bootstrap;

import java.io.File;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.net.JarURLConnection;
import java.net.URISyntaxException;
import java.net.URL;
import java.net.URLClassLoader;
import java.util.Collection;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;

import net.minecraft.launchwrapper.IClassTransformer;
import net.minecraft.launchwrapper.ITweaker;
import net.minecraft.launchwrapper.Launch;
import net.minecraft.launchwrapper.LaunchClassLoader;
import net.minecraftforge.fml.relauncher.CoreModManager;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

public final class FFDEarlyTweaker implements ITweaker {
    private static final Logger LOGGER = LogManager.getLogger("FFD Height Core");
    private static final String ALFHEIM_TRANSFORMER =
            "xy177.farmersfuturedelight.core.FFDAlfheimCompatTransformer";
    private static final String[] ALFHEIM_MIXINS = {
            "dev.redstudio.alfheim.mixin.WorldMixin",
            "dev.redstudio.alfheim.mixin.ChunkMixin",
            "dev.redstudio.alfheim.mixin.ChunkCacheMixin"
    };
    private static final String[] COLLISION_MIXINS = {
            "github.kasuminova.stellarcore.mixin.minecraft.world_pos_judgement.MixinWorld",
            "org.embeddedt.vintagefix.mixin.chunk_access.ChunkMixin"
    };
    private static final String LATE_TWEAKER =
            "xy177.farmersfuturedelight.bootstrap.FFDLateTweaker";

    @Override
    public void acceptOptions(List<String> args, File gameDir, File assetsDir, String profile) {
    }

    @Override
    @SuppressWarnings("unchecked")
    public void injectIntoClassLoader(LaunchClassLoader classLoader) {
        ensureModDiscovery();
        boolean cleanMix = isCleanMix(classLoader);
        if (!cleanMix) {
            preloadLateTweaker();
            if (FFDEarlyTweaker.class.getClassLoader() != classLoader) {
                detachSourceFromParent(classLoader);
                attachSourceToLaunchClassLoader(classLoader);
            }
        }
        Launch.blackboard.put("ffd.cleanMixActive", Boolean.valueOf(cleanMix));
        classLoader.addTransformerExclusion("xy177.farmersfuturedelight.core");
        if (!cleanMix) {
            classLoader.registerTransformer(ALFHEIM_TRANSFORMER);
        }
        List<String> tweakClasses = (List<String>) Launch.blackboard.get("TweakClasses");
        if (!tweakClasses.contains(LATE_TWEAKER)) {
            tweakClasses.add(LATE_TWEAKER);
        }
    }

    private static void ensureModDiscovery() {
        File source = findSourceJar();
        if (source == null || !source.isFile()) {
            return;
        }
        String fileName = source.getName();
        while (CoreModManager.getIgnoredMods().remove(fileName)) {
        }
        List<String> candidates = CoreModManager.getReparseableCoremods();
        if (!candidates.contains(fileName)) {
            candidates.add(fileName);
        }
    }

    private static void preloadLateTweaker() {
        try {
            Class.forName(LATE_TWEAKER, true, FFDEarlyTweaker.class.getClassLoader());
        } catch (ClassNotFoundException exception) {
            throw new IllegalStateException("Unable to preload Farmer's Future Delight late tweaker",
                    exception);
        }
    }

    private static File findSourceJar() {
        try {
            URL resource = FFDEarlyTweaker.class.getResource("FFDEarlyTweaker.class");
            if (resource != null && "jar".equalsIgnoreCase(resource.getProtocol())) {
                URL jarLocation = ((JarURLConnection) resource.openConnection()).getJarFileURL();
                return new File(jarLocation.toURI());
            }
            URL location = FFDEarlyTweaker.class.getProtectionDomain().getCodeSource().getLocation();
            if (location != null && "file".equalsIgnoreCase(location.getProtocol())) {
                return new File(location.toURI());
            }
            return null;
        } catch (IOException | URISyntaxException exception) {
            throw new IllegalStateException("Unable to locate Farmer's Future Delight jar", exception);
        }
    }

    @SuppressWarnings("unchecked")
    private static void detachSourceFromParent(LaunchClassLoader classLoader) {
        ClassLoader parent = FFDEarlyTweaker.class.getClassLoader();
        File source = findSourceJar();
        if (!(parent instanceof URLClassLoader) || source == null || !source.isFile()) {
            return;
        }
        try {
            URL sourceUrl = source.toURI().toURL();
            Field ucpField = URLClassLoader.class.getDeclaredField("ucp");
            ucpField.setAccessible(true);
            Object ucp = ucpField.get(parent);
            try {
                Method disableCaches = ucp.getClass().getDeclaredMethod("disableAllLookupCaches");
                disableCaches.setAccessible(true);
                disableCaches.invoke(null);
            } catch (NoSuchMethodException ignored) {
            }
            removeUrl((Collection<URL>) field(ucp, "path").get(ucp), sourceUrl);
            try {
                removeUrl((Collection<URL>) field(ucp, "urls").get(ucp), sourceUrl);
            } catch (NoSuchFieldException exception) {
                removeUrl((Collection<URL>) field(ucp, "unopenedUrls").get(ucp), sourceUrl);
            }
            Set<Object> removed = Collections.newSetFromMap(
                    new IdentityHashMap<Object, Boolean>());
            List<Object> loaders = (List<Object>) field(ucp, "loaders").get(ucp);
            for (Iterator<Object> iterator = loaders.iterator(); iterator.hasNext();) {
                Object loader = iterator.next();
                URL location = loaderLocation(loader);
                if (location != null && location.sameFile(sourceUrl)) {
                    removed.add(loader);
                    iterator.remove();
                }
            }
            Map<String, Object> loaderMap =
                    (Map<String, Object>) field(ucp, "lmap").get(ucp);
            for (Iterator<Map.Entry<String, Object>> iterator =
                    loaderMap.entrySet().iterator(); iterator.hasNext();) {
                if (removed.contains(iterator.next().getValue())) {
                    iterator.remove();
                }
            }
        } catch (ReflectiveOperationException | IOException exception) {
            throw new IllegalStateException("Unable to detach Farmer's Future Delight jar", exception);
        }
    }

    private static void attachSourceToLaunchClassLoader(LaunchClassLoader classLoader) {
        File source = findSourceJar();
        if (source == null || !source.isFile()) {
            return;
        }
        try {
            classLoader.addURL(source.toURI().toURL());
        } catch (IOException exception) {
            throw new IllegalStateException("Unable to attach Farmer's Future Delight jar", exception);
        }
    }

    private static Field field(Object target, String name) throws NoSuchFieldException {
        Field field = target.getClass().getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }

    private static void removeUrl(Collection<URL> urls, URL source) {
        for (Iterator<URL> iterator = urls.iterator(); iterator.hasNext();) {
            if (iterator.next().sameFile(source)) {
                iterator.remove();
            }
        }
    }

    private static URL loaderLocation(Object loader) throws IllegalAccessException {
        for (String name : new String[] {"csu", "base"}) {
            for (Class<?> type = loader.getClass(); type != null; type = type.getSuperclass()) {
                try {
                    Field field = type.getDeclaredField(name);
                    field.setAccessible(true);
                    return (URL) field.get(loader);
                } catch (NoSuchFieldException ignored) {
                }
            }
        }
        return null;
    }

    @Override
    public String getLaunchTarget() {
        return "";
    }

    @Override
    public String[] getLaunchArguments() {
        return new String[0];
    }

    private static boolean isCleanMix(LaunchClassLoader classLoader) {
        try {
            Class.forName("com.cleanroommc.cleanmix.service.CleanMixService", false,
                    classLoader);
            return true;
        } catch (ClassNotFoundException | LinkageError exception) {
            return false;
        }
    }

    static void reloadCleanMixAlfheimMixins(LaunchClassLoader classLoader) {
        reloadCleanMixMixins(classLoader, ALFHEIM_TRANSFORMER, ALFHEIM_MIXINS, false);
    }

    static void reloadCleanMixCollisionMixins(LaunchClassLoader classLoader) {
        reloadCleanMixMixins(classLoader,
                "xy177.farmersfuturedelight.core.FFDHeightTransformer",
                COLLISION_MIXINS, true);
    }

    @SuppressWarnings("unchecked")
    private static void reloadCleanMixMixins(LaunchClassLoader classLoader,
            String transformerName, String[] mixinClasses, boolean collisionMixins) {
        try {
            Class<?> transformerClass = Class.forName(transformerName, true, classLoader);
            IClassTransformer transformer =
                    (IClassTransformer) transformerClass.getConstructor().newInstance();
            Class<?> classReaderClass = Class.forName("org.objectweb.asm.ClassReader", false,
                    classLoader);
            Class<?> classVisitorClass = Class.forName("org.objectweb.asm.ClassVisitor", false,
                    classLoader);
            Class<?> classNodeClass = Class.forName("org.objectweb.asm.tree.ClassNode", false,
                    classLoader);
            Object mixinTransformer;
            Method reload = null;
            if (collisionMixins) {
                // Use the active engine, without initializing a second LaunchWrapper proxy.
                Class<?> environmentClass = Class.forName(
                        "org.spongepowered.asm.mixin.MixinEnvironment", false, classLoader);
                Object environment = environmentClass.getMethod("getCurrentEnvironment").invoke(null);
                mixinTransformer = environmentClass.getMethod("getActiveTransformer").invoke(environment);
            } else {
                Field mixinTransformerField = Class.forName(
                        "org.spongepowered.asm.mixin.transformer.Proxy", false, classLoader)
                        .getDeclaredField("transformer");
                mixinTransformerField.setAccessible(true);
                mixinTransformer = mixinTransformerField.get(null);
                reload = mixinTransformer.getClass().getMethod("reload", String.class, classNodeClass);
            }
            Method getClassBytes = classLoader.getClass().getMethod("getClassBytes",
                    String.class);
            Field resourceCache = findField(getClassBytes.getDeclaringClass(), "resourceCache");
            Map<String, byte[]> cache = (Map<String, byte[]>) resourceCache.get(classLoader);
            for (String mixinClass : mixinClasses) {
                // CleanMix can obtain mixin bytes from its parent-loader fallback even when
                // LaunchWrapper cannot see the resource. Repair prepared states independently.
                int states = collisionMixins ? patchCachedCollisionMixin(mixinTransformer,
                        mixinClass, transformer, classLoader) : 0;
                byte[] original = (byte[]) getClassBytes.invoke(classLoader, mixinClass);
                if (original == null) {
                    if (states > 0) {
                        LOGGER.info("Updated CleanMix collision mixin {} ({} cached states; parent resource)",
                                mixinClass, Integer.valueOf(states));
                    }
                    continue;
                }
                byte[] patched = transformer.transform(mixinClass, mixinClass, original);
                if (collisionMixins && patched == original) {
                    throw new IllegalStateException("Unable to patch collision mixin " + mixinClass);
                }
                cache.put(mixinClass, patched);
                if (collisionMixins) {
                    LOGGER.info("Updated CleanMix collision mixin {} ({} cached states)",
                            mixinClass, Integer.valueOf(states));
                    continue;
                }
                Object classNode = classNodeClass.getConstructor().newInstance();
                Object classReader = classReaderClass.getConstructor(byte[].class)
                        .newInstance((Object) patched);
                classReaderClass.getMethod("accept", classVisitorClass, int.class)
                        .invoke(classReader, classNode, Integer.valueOf(0));
                if (!replacePendingMixin(mixinTransformer, mixinClass, classNode)) {
                    reload.invoke(mixinTransformer, mixinClass, classNode);
                }
            }
        } catch (InvocationTargetException exception) {
            Throwable cause = exception.getCause();
            throw new IllegalStateException("Unable to reprocess CleanMix mixins with " + transformerName,
                    cause == null ? exception : cause);
        } catch (ReflectiveOperationException | LinkageError exception) {
            throw new IllegalStateException("Unable to reprocess CleanMix mixins with " + transformerName,
                    exception);
        }
    }

    @SuppressWarnings("unchecked")
    private static int patchCachedCollisionMixin(Object mixinTransformer, String mixinClass,
            IClassTransformer transformer, LaunchClassLoader classLoader)
            throws ReflectiveOperationException {
        if (mixinTransformer == null) {
            return 0; // No engine has prepared mixins yet; the resource/ASM path handles these later.
        }
        Object processor = findField(mixinTransformer.getClass(), "processor")
                .get(mixinTransformer);
        List<Object> configs = (List<Object>) findField(processor.getClass(), "configs")
                .get(processor);
        Set<Object> visited = Collections.newSetFromMap(new IdentityHashMap<Object, Boolean>());
        Class<?> visitorClass = Class.forName("org.objectweb.asm.ClassVisitor", false, classLoader);
        Class<?> writerClass = Class.forName("org.objectweb.asm.ClassWriter", false, classLoader);
        Class<?> readerClass = Class.forName("org.objectweb.asm.ClassReader", false, classLoader);
        Class<?> nodeClass = Class.forName("org.objectweb.asm.tree.ClassNode", false, classLoader);
        int patchedStates = 0;
        for (Object config : configs) {
            List<Object> mixins = (List<Object>) findField(config.getClass(), "mixins").get(config);
            for (Object mixin : mixins) {
                Method getClassName = findMethod(mixin.getClass(), "getClassName");
                if (!mixinClass.equals(getClassName.invoke(mixin))) {
                    continue;
                }
                // CleanMix applies clones of State.classNode, not LaunchWrapper's resource cache.
                // A validated MixinInfo can also ignore reload(), so update the state it really uses.
                for (String stateName : new String[] {"pendingState", "state"}) {
                    Object state = findField(mixin.getClass(), stateName).get(mixin);
                    if (state == null || !visited.add(state)) {
                        continue;
                    }
                    Field nodeField = findField(state.getClass(), "classNode");
                    Object writer = writerClass.getConstructor(int.class).newInstance(Integer.valueOf(0));
                    nodeClass.getMethod("accept", visitorClass).invoke(nodeField.get(state), writer);
                    byte[] original = (byte[]) writerClass.getMethod("toByteArray").invoke(writer);
                    byte[] patched = transformer.transform(mixinClass, mixinClass, original);
                    if (patched == original) {
                        throw new IllegalStateException("Unable to patch cached collision mixin " + mixinClass);
                    }
                    Object node = nodeClass.getConstructor().newInstance();
                    Object reader = readerClass.getConstructor(byte[].class).newInstance((Object) patched);
                    readerClass.getMethod("accept", visitorClass, int.class)
                            .invoke(reader, node, Integer.valueOf(0));
                    nodeField.set(state, node);
                    Field validation = findField(state.getClass(), "validationClassNode");
                    if (validation.get(state) != null) {
                        // These two mixins contain overwrites/shadows only; their metadata is unchanged.
                        validation.set(state, findMethod(state.getClass(), "createClassNode", int.class)
                                .invoke(state, Integer.valueOf(0)));
                    }
                    patchedStates++;
                }
            }
        }
        return patchedStates;
    }

    @SuppressWarnings("unchecked")
    private static boolean replacePendingMixin(Object mixinTransformer, String mixinClass,
            Object classNode)
            throws ReflectiveOperationException {
        Object processor = findField(mixinTransformer.getClass(), "processor")
                .get(mixinTransformer);
        List<Object> configs = (List<Object>) findField(processor.getClass(), "configs")
                .get(processor);
        for (Object config : configs) {
            List<Object> mixins = (List<Object>) findField(config.getClass(), "mixins")
                    .get(config);
            for (Object mixin : mixins) {
                Method getClassName = mixin.getClass().getDeclaredMethod("getClassName");
                getClassName.setAccessible(true);
                String className = (String) getClassName.invoke(mixin);
                if (!mixinClass.equals(className)) {
                    continue;
                }
                Object pendingState = findField(mixin.getClass(), "pendingState").get(mixin);
                if (pendingState == null) {
                    return false;
                }
                findField(pendingState.getClass(), "classNode").set(pendingState, classNode);
                Method createClassNode = findMethod(pendingState.getClass(), "createClassNode",
                        int.class);
                Object validationClassNode = createClassNode.invoke(pendingState,
                        Integer.valueOf(0));
                findField(pendingState.getClass(), "validationClassNode")
                        .set(pendingState, validationClassNode);
                return true;
            }
        }
        return false;
    }

    private static Field findField(Class<?> owner, String name) throws NoSuchFieldException {
        for (Class<?> type = owner; type != null; type = type.getSuperclass()) {
            try {
                Field field = type.getDeclaredField(name);
                field.setAccessible(true);
                return field;
            } catch (NoSuchFieldException ignored) {
            }
        }
        throw new NoSuchFieldException(name);
    }

    private static Method findMethod(Class<?> owner, String name, Class<?>... parameterTypes)
            throws NoSuchMethodException {
        for (Class<?> type = owner; type != null; type = type.getSuperclass()) {
            try {
                Method method = type.getDeclaredMethod(name, parameterTypes);
                method.setAccessible(true);
                return method;
            } catch (NoSuchMethodException ignored) {
            }
        }
        throw new NoSuchMethodException(name);
    }

    static void refreshMixinTransformerDelegation(LaunchClassLoader classLoader) {
        try {
            Class<?> mixinService = Class.forName("org.spongepowered.asm.service.MixinService",
                    false, classLoader);
            Object service = mixinService.getMethod("getService").invoke(null);
            Class<?> serviceInterface = Class.forName("org.spongepowered.asm.service.IMixinService",
                    false, classLoader);
            Method getTransformerProvider = serviceInterface.getMethod("getTransformerProvider");
            Object provider = getTransformerProvider.invoke(service);
            Class<?> providerInterface = Class.forName(
                    "org.spongepowered.asm.service.ITransformerProvider", false, classLoader);
            providerInterface.getMethod("addTransformerExclusion", String.class)
                    .invoke(provider, "ffd.mixin.delegation.refresh");
        } catch (ClassNotFoundException exception) {
            return;
        } catch (ReflectiveOperationException | LinkageError exception) {
            LOGGER.warn("Unable to refresh Mixin transformer delegation", exception);
        }
    }
}
