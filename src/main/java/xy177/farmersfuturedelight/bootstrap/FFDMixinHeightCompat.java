package xy177.farmersfuturedelight.bootstrap;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.net.URL;
import net.minecraft.launchwrapper.Launch;
import net.minecraft.launchwrapper.LaunchClassLoader;

final class FFDMixinHeightCompat {
    private FFDMixinHeightCompat() {
    }

    static void register(LaunchClassLoader classLoader) {
        if (Boolean.TRUE.equals(Launch.blackboard.get("ffd.mixinHeightExtension"))) return;
        URL stellarCoreMixin = classLoader.getResource("github/kasuminova/stellarcore/mixin/minecraft/"
                + "world_pos_judgement/MixinWorld.class");
        boolean vintageFix = classLoader.getResource(
                "org/embeddedt/vintagefix/mixin/chunk_access/ChunkMixin.class") != null;
        boolean extendedStateIds = classLoader.getResource(
                "org/dimdev/jeid/mixin/core/misc/MixinBlock.class") != null;
        if (stellarCoreMixin == null && !vintageFix && !extendedStateIds) return;
        Class<?> environmentType;
        try {
            environmentType = Class.forName(
                    "org.spongepowered.asm.mixin.MixinEnvironment", false, classLoader);
        } catch (ClassNotFoundException exception) {
            return;
        }
        try {
            Object environment = environmentType.getMethod("getCurrentEnvironment").invoke(null);
            Object transformer = environmentType.getMethod("getActiveTransformer").invoke(environment);
            if (transformer == null) return;
            Class<?> heightTransformer = Class.forName(
                    "xy177.farmersfuturedelight.core.FFDHeightTransformer", false, classLoader);
            if (!vintageFix && !extendedStateIds && !Boolean.TRUE.equals(heightTransformer
                    .getMethod("hasStellarCoreHeightOverwrite", URL.class).invoke(null, stellarCoreMixin))) {
                return;
            }
            Class<?> transformerType = Class.forName(
                    "org.spongepowered.asm.mixin.transformer.IMixinTransformer", false, classLoader);
            Object extensions = transformerType.getMethod("getExtensions").invoke(transformer);
            Class<?> extensionType = Class.forName(
                    "org.spongepowered.asm.mixin.transformer.ext.IExtension", false, classLoader);
            Class<?> contextType = Class.forName(
                    "org.spongepowered.asm.mixin.transformer.ext.ITargetClassContext", false, classLoader);
            Method getClassNode = contextType.getMethod("getClassNode");
            Method repair = heightTransformer.getMethod("repairMixedHeightOverrides", Object.class);
            Object extension = Proxy.newProxyInstance(classLoader, new Class<?>[] {extensionType},
                    (proxy, method, arguments) -> {
                        if ("checkActive".equals(method.getName())) return Boolean.TRUE;
                        if ("postApply".equals(method.getName())) {
                            repair.invoke(null, getClassNode.invoke(arguments[0]));
                        } else if ("toString".equals(method.getName())) {
                            return "FFD extended-height mixin compatibility";
                        } else if ("hashCode".equals(method.getName())) {
                            return Integer.valueOf(System.identityHashCode(proxy));
                        } else if ("equals".equals(method.getName())) {
                            return Boolean.valueOf(proxy == arguments[0]);
                        }
                        return null;
                    });
            extensions.getClass().getMethod("add", extensionType).invoke(extensions, extension);
            extensions.getClass().getMethod("select", environmentType).invoke(extensions, environment);
            Launch.blackboard.put("ffd.mixinHeightExtension", Boolean.TRUE);
        } catch (InvocationTargetException exception) {
            throw new IllegalStateException("Unable to register Mixin height compatibility",
                    exception.getCause());
        } catch (ReflectiveOperationException | LinkageError exception) {
            throw new IllegalStateException("Unable to register Mixin height compatibility", exception);
        }
    }
}
