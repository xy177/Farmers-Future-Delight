package xy177.farmersfuturedelight.common;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraftforge.fml.common.ObfuscationReflectionHelper;

import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.List;

public abstract class FFDDeferredCreativeTab extends CreativeTabs {
    private static final Field TAB_INDEX = ObfuscationReflectionHelper.findField(CreativeTabs.class, "field_78033_n");

    protected FFDDeferredCreativeTab(String label) {
        super(label);
        CREATIVE_TAB_ARRAY = Arrays.copyOf(CREATIVE_TAB_ARRAY, CREATIVE_TAB_ARRAY.length - 1);
        setIndex(this, -1);
    }

    public final void setRegistered(boolean registered) {
        List<CreativeTabs> tabs = new ObjectArrayList<>(CREATIVE_TAB_ARRAY);
        boolean present = tabs.contains(this);
        if (present == registered) return;
        if (registered) tabs.add(this);
        else tabs.remove(this);
        CreativeTabs[] updated = tabs.toArray(new CreativeTabs[0]);
        for (int index = 0; index < updated.length; index++) {
            CreativeTabs tab = updated[index];
            if (tab != null && tab.getTabIndex() != index) setIndex(tab, index);
        }
        if (!registered) setIndex(this, -1);
        CREATIVE_TAB_ARRAY = updated;
    }

    public static CreativeTabs[] registeredItemTabs(CreativeTabs[] tabs) {
        CreativeTabs[] result = tabs;
        for (int index = 0; index < tabs.length; index++) {
            CreativeTabs tab = tabs[index];
            if (!(tab instanceof FFDDeferredCreativeTab)) continue;
            int tabIndex = tab.getTabIndex();
            if (tabIndex >= 0 && tabIndex < CREATIVE_TAB_ARRAY.length
                    && CREATIVE_TAB_ARRAY[tabIndex] == tab) continue;
            if (result == tabs) result = tabs.clone();
            result[index] = CreativeTabs.SEARCH;
        }
        return result;
    }

    public static void setIndex(CreativeTabs tab, int index) {
        try {
            TAB_INDEX.setInt(tab, index);
        } catch (IllegalAccessException exception) {
            throw new IllegalStateException("Unable to update creative tab registration", exception);
        }
    }
}
