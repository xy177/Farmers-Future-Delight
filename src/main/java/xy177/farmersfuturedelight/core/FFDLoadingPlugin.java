package xy177.farmersfuturedelight.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.launchwrapper.IClassTransformer;
import net.minecraft.launchwrapper.Launch;
import net.minecraftforge.fml.relauncher.IFMLLoadingPlugin;

@IFMLLoadingPlugin.Name("Farmer's Future Delight Height Core")
@IFMLLoadingPlugin.MCVersion("1.12.2")
@IFMLLoadingPlugin.SortingIndex(1001)
@IFMLLoadingPlugin.TransformerExclusions("xy177.farmersfuturedelight.core")
public final class FFDLoadingPlugin implements IFMLLoadingPlugin {
    @Override
    public String[] getASMTransformerClass() {
        if (Boolean.TRUE.equals(Launch.blackboard.get("ffd.cleanMixActive"))) {
            return missingTransformers(new String[] {
                    FFDSoulFireTransformer.class.getName(),
                    FFDMansionAllayTransformer.class.getName(),
                    FFDRabbitJumpTransformer.class.getName(),
                    FFDWallTransformer.class.getName(),
                    FFDCreativeInventoryTransformer.class.getName(),
                    FFDMenuTransformer.class.getName(),
                    FFDArmorTrimTransformer.class.getName(),
                    FFDFunctionPermissionTransformer.class.getName(),
                    FFDCommandPermissionTransformer.class.getName(),
                    FFDVanillaAdvancementTransformer.class.getName(),
                    FFDToroQuestSpawnTransformer.class.getName()
            });
        }
        return missingTransformers(new String[] {
                FFDSoulFireTransformer.class.getName(),
                FFDHeightTransformer.class.getName(),
                FFDMansionAllayTransformer.class.getName(),
                FFDRabbitJumpTransformer.class.getName(),
                FFDWallTransformer.class.getName(),
                FFDCreativeInventoryTransformer.class.getName(),
                FFDMenuTransformer.class.getName(),
                FFDArmorTrimTransformer.class.getName(),
                FFDFunctionPermissionTransformer.class.getName(),
                FFDCommandPermissionTransformer.class.getName(),
                FFDVanillaAdvancementTransformer.class.getName(),
                FFDToroQuestSpawnTransformer.class.getName()
        });
    }

    private static String[] missingTransformers(String[] names) {
        List<String> missing = new ArrayList<>();
        for (String name : names) {
            boolean registered = false;
            for (IClassTransformer transformer : Launch.classLoader.getTransformers()) {
                String registeredName = transformer.getClass().getName();
                if (name.equals(registeredName) || ("$wrapper." + name).equals(registeredName)) {
                    registered = true;
                    break;
                }
            }
            if (!registered) {
                missing.add(name);
            }
        }
        return missing.toArray(new String[0]);
    }

    @Override
    public String getModContainerClass() {
        return null;
    }

    @Override
    public String getSetupClass() {
        return null;
    }

    @Override
    public void injectData(Map<String, Object> data) {
    }

    @Override
    public String getAccessTransformerClass() {
        return null;
    }
}
