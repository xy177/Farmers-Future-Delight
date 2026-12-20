package xy177.farmersfuturedelight.bootstrap;

import java.io.File;
import java.lang.reflect.Field;
import java.util.List;

import net.minecraft.launchwrapper.IClassTransformer;
import net.minecraft.launchwrapper.ITweaker;
import net.minecraft.launchwrapper.Launch;
import net.minecraft.launchwrapper.LaunchClassLoader;

public final class FFDLateTweaker implements ITweaker {
    private static final String HEIGHT_TRANSFORMER =
            "xy177.farmersfuturedelight.core.FFDHeightTransformer";

    @Override
    public void acceptOptions(List<String> args, File gameDir, File assetsDir, String profile) {
    }

    @Override
    public void injectIntoClassLoader(LaunchClassLoader classLoader) {
        if (Boolean.TRUE.equals(Launch.blackboard.get("ffd.cleanMixActive"))) {
            FFDEarlyTweaker.reloadCleanMixAlfheimMixins(classLoader);
        }
        registerTransformerIfMissing(classLoader, HEIGHT_TRANSFORMER);
        FFDMixinHeightCompat.register(classLoader);
        registerTransformerIfMissing(classLoader,
                "xy177.farmersfuturedelight.core.FFDSoulFireTransformer");
        registerTransformerIfMissing(classLoader,
                "xy177.farmersfuturedelight.core.FFDMansionAllayTransformer");
        registerTransformerIfMissing(classLoader,
                "xy177.farmersfuturedelight.core.FFDCreativeInventoryTransformer");
        registerTransformerIfMissing(classLoader,
                "xy177.farmersfuturedelight.core.FFDMenuTransformer");
        registerTransformerIfMissing(classLoader,
                "xy177.farmersfuturedelight.core.FFDArmorTrimTransformer");
        registerTransformerIfMissing(classLoader,
                "xy177.farmersfuturedelight.core.FFDRabbitJumpTransformer");
        registerTransformerIfMissing(classLoader,
                "xy177.farmersfuturedelight.core.FFDWallTransformer");
        registerTransformerIfMissing(classLoader,
                "xy177.farmersfuturedelight.core.FFDFunctionPermissionTransformer");
        registerTransformerIfMissing(classLoader,
                "xy177.farmersfuturedelight.core.FFDCommandPermissionTransformer");
        registerTransformerIfMissing(classLoader,
                "xy177.farmersfuturedelight.core.FFDVanillaAdvancementTransformer");
        registerTransformerIfMissing(classLoader,
                "xy177.farmersfuturedelight.core.FFDToroQuestSpawnTransformer");
        if (classLoader.getResource("vazkii/quark/vanity/client/emotes/EmoteHandler.class") != null) {
            registerTransformerIfMissing(classLoader,
                    "xy177.farmersfuturedelight.core.FFDQuarkEmoteTransformer");
        }
        if (!Boolean.TRUE.equals(Launch.blackboard.get("ffd.cleanMixActive"))) {
            moveAfterDeobfuscation(classLoader);
            FFDEarlyTweaker.refreshMixinTransformerDelegation(classLoader);
        }
    }

    public static void registerTransformerIfMissing(LaunchClassLoader classLoader, String name) {
        for (IClassTransformer transformer : classLoader.getTransformers()) {
            if (isTransformer(transformer, name)) {
                return;
            }
        }
        classLoader.registerTransformer(name);
    }

    public static boolean isTransformer(IClassTransformer transformer, String name) {
        String registeredName = transformer.getClass().getName();
        return name.equals(registeredName) || ("$wrapper." + name).equals(registeredName);
    }

    @Override
    public String getLaunchTarget() {
        return "";
    }

    @Override
    public String[] getLaunchArguments() {
        return new String[0];
    }

    public static void moveAfterDeobfuscation(LaunchClassLoader classLoader) {
        List<IClassTransformer> transformers = classLoader.getTransformers();
        IClassTransformer heightTransformer = null;
        int heightIndex = -1;
        int deobfuscationIndex = -1;
        for (int index = 0; index < transformers.size(); index++) {
            IClassTransformer transformer = transformers.get(index);
            if (isTransformer(transformer, HEIGHT_TRANSFORMER)) {
                heightTransformer = transformer;
                heightIndex = index;
            }
            if ("net.minecraftforge.fml.common.asm.transformers.DeobfuscationTransformer"
                    .equals(transformer.getClass().getName())) {
                deobfuscationIndex = index;
            }
        }
        if (heightTransformer == null) {
            throw new IllegalStateException("FFD height transformer was not registered");
        }
        if (deobfuscationIndex < 0) {
            throw new IllegalStateException("FML deobfuscation transformer was not registered");
        }
        if (heightIndex == deobfuscationIndex + 1) {
            return;
        }
        moveAfterDeobfuscation(mutableTransformers(classLoader), heightTransformer);
    }

    @SuppressWarnings("unchecked")
    public static List<IClassTransformer> mutableTransformers(LaunchClassLoader classLoader) {
        List<IClassTransformer> exposed = classLoader.getTransformers();
        if (!exposed.isEmpty()) {
            try {
                exposed.set(0, exposed.get(0));
                return exposed;
            } catch (UnsupportedOperationException ignored) {
            }
        }
        try {
            Field field = LaunchClassLoader.class.getDeclaredField("transformers");
            field.setAccessible(true);
            return (List<IClassTransformer>) field.get(classLoader);
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException("Unable to access LaunchWrapper transformers", exception);
        }
    }

    public static void moveAfterDeobfuscation(List<IClassTransformer> transformers,
            IClassTransformer heightTransformer) {
        for (IClassTransformer transformer : transformers) {
            if (transformer != heightTransformer
                    && isTransformer(transformer, HEIGHT_TRANSFORMER)) {
                throw new IllegalStateException("FFD height transformer was registered twice");
            }
        }
        transformers.remove(heightTransformer);
        for (int index = 0; index < transformers.size(); index++) {
            if ("net.minecraftforge.fml.common.asm.transformers.DeobfuscationTransformer"
                    .equals(transformers.get(index).getClass().getName())) {
                transformers.add(index + 1, heightTransformer);
                return;
            }
        }
        throw new IllegalStateException("FML deobfuscation transformer was not registered");
    }
}
