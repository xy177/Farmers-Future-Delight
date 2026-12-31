package xy177.farmersfuturedelight.api;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.util.ResourceLocation;
import xy177.farmersfuturedelight.common.registry.FFDCampingContent;

public final class VibrationBlocks {
    private static final Set<ResourceLocation> DAMPENERS = ConcurrentHashMap.newKeySet();
    private static final Set<ResourceLocation> OCCLUDERS = ConcurrentHashMap.newKeySet();

    private VibrationBlocks() {
    }

    public static void registerDampener(ResourceLocation blockId) {
        DAMPENERS.add(blockId);
    }

    public static void registerOccluder(ResourceLocation blockId) {
        OCCLUDERS.add(blockId);
    }

    public static boolean dampens(Block block) {
        return block == Blocks.CARPET || isWool(block) || registered(DAMPENERS, block);
    }

    public static boolean occludes(Block block) {
        return isWool(block) || registered(OCCLUDERS, block);
    }

    private static boolean isWool(Block block) {
        return block == Blocks.WOOL || FFDCampingContent.isWoolShape(block);
    }

    private static boolean registered(Set<ResourceLocation> ids, Block block) {
        if (ids.isEmpty()) return false;
        ResourceLocation id = block.getRegistryName();
        return id != null && ids.contains(id);
    }
}
