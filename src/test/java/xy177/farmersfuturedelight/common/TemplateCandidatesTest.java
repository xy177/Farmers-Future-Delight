package xy177.farmersfuturedelight.common;

import net.minecraft.block.Block;
import net.minecraft.command.CommandReload;
import net.minecraft.init.Bootstrap;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.event.CommandEvent;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import net.minecraftforge.registries.ForgeRegistry;

import java.lang.reflect.Method;
import java.util.Arrays;

public final class TemplateCandidatesTest {
    public static void main(String[] args) throws Exception {
        Bootstrap.register();
        Method ids = FFDBlockLootTables.class.getDeclaredMethod("templateTableIds");
        ids.setAccessible(true);
        ForgeRegistry<Block> blocks = (ForgeRegistry<Block>) ForgeRegistries.BLOCKS;
        blocks.freeze();
        ResourceLocation[] first = (ResourceLocation[]) ids.invoke(null);
        int i = 0;
        for (Block block : blocks) {
            ResourceLocation id = FFDBlockLootTables.tableId(block);
            if (id != null && !id.equals(first[i++])) throw new AssertionError("Changed registry order");
        }
        if (i == 0 || i != first.length || ids.invoke(null) != first) throw new AssertionError("Missing reuse");
        FFDBlockLootTables.onCommand(new CommandEvent(new CommandReload(), null, new String[0]));
        ResourceLocation[] next = (ResourceLocation[]) ids.invoke(null);
        if (first == next || !Arrays.equals(first, next)) throw new AssertionError("Stale after reload");
        FFDBlockLootTables.invalidateTemplateCandidates();
        Object remapped = ids.invoke(null);
        if (remapped == next) throw new AssertionError("Stale after remapping");
        blocks.unfreeze();
        if (ids.invoke(null) == ids.invoke(null)) throw new AssertionError("Reused mutable registry");
        blocks.freeze();
        if (ids.invoke(null) == remapped) throw new AssertionError("Stale after refreeze");
        System.out.println("Ordered loot candidates: " + i);
    }
}
