package xy177.farmersfuturedelight.client;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.resources.I18n;
import net.minecraftforge.common.config.ConfigCategory;
import net.minecraftforge.common.config.ConfigElement;
import net.minecraftforge.common.config.Property;
import net.minecraftforge.fml.client.IModGuiFactory;
import net.minecraftforge.fml.client.config.GuiConfig;
import net.minecraftforge.fml.client.config.GuiConfigEntries;
import net.minecraftforge.fml.client.config.IConfigElement;
import net.minecraftforge.fml.client.event.ConfigChangedEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;

import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.FFDConfig;
import xy177.farmersfuturedelight.common.FFDConfiguration;

@Mod.EventBusSubscriber(modid = FarmerFutureDelight.MODID, value = Side.CLIENT)
public final class FFDConfigGui implements IModGuiFactory {
    private static final String TEXT = "ffd.config.";
    private static final int MAX_OPTION_LABEL_WIDTH = 128;

    @Override
    public void initialize(Minecraft minecraft) {
    }

    @Override
    public boolean hasConfigGui() {
        return FFDConfig.configuration() != null;
    }

    @Override
    public GuiScreen createConfigGui(GuiScreen parent) {
        FFDConfiguration config = FFDConfig.configuration();
        ConfigCategory rules = config.getCategory(FFDConfiguration.AUTO_COMPATIBILITY);
        List<IConfigElement> themes = new ArrayList<>();
        for (String theme : FFDConfiguration.themes()) {
            List<IConfigElement> entries = themeEntries(config, theme);
            if (!entries.isEmpty()) themes.add(page(config.getCategory(theme), "theme." + theme, entries));
        }
        String rulesKey = FFDConfiguration.AUTO_COMPATIBILITY_RULES;
        List<IConfigElement> compatibility = Collections.singletonList(option(rulesKey, rules.get(rulesKey)));
        themes.add(page(rules, "theme.automatic_compatibility", compatibility));
        return new GuiConfig(parent, themes, FarmerFutureDelight.MODID, false, true, I18n.format(TEXT + "title"));
    }

    @Override
    public Set<RuntimeOptionCategoryElement> runtimeGuiCategories() {
        return null;
    }

    @SubscribeEvent
    public static void save(ConfigChangedEvent.OnConfigChangedEvent event) {
        if (FarmerFutureDelight.MODID.equals(event.getModID()) && FFDConfig.configuration() != null) {
            FFDConfig.configuration().save();
        }
    }

    private static List<IConfigElement> themeEntries(FFDConfiguration config, String theme) {
        ConfigCategory category = config.getCategory(theme);
        List<IConfigElement> entries = new ArrayList<>();
        List<IConfigElement> switches = new ArrayList<>();
        List<IConfigElement> settings = new ArrayList<>();
        if (category.containsKey("enabled")) entries.add(option("enabled", category.get("enabled")));
        for (String group : FFDConfiguration.groups(theme)) {
            ConfigCategory child = config.getCategory(theme + "." + group);
            List<IConfigElement> small = new ArrayList<>();
            boolean contentGroup = "mobs".equals(group) || "plants".equals(group)
                    || "blocks".equals(group) || "items".equals(group);
            for (Map.Entry<String, Property> property : child.entrySet()) {
                String key = property.getKey();
                if (!property.getValue().showInGui()) continue;
                if ("general".equals(theme) || key.startsWith("enable_") || "shipwreckMode".equals(key)
                        || contentGroup && key.endsWith("Mode")) {
                    small.add(option(key, property.getValue()));
                } else {
                    settings.add(option(key, property.getValue()));
                }
            }
            if (child.isEmpty()) continue;
            Property toggle = category.get("enable_" + group);
            if (toggle != null) switches.add(option("enable_" + group, toggle));
            if (!small.isEmpty()) entries.add(page(child, "group." + group, small));
        }
        entries.addAll(switches);
        category.forEach((key, property) -> {
            if (property.showInGui() && !"enabled".equals(key) && !key.startsWith("enable_")) {
                entries.add(option(key, property));
            }
        });
        entries.addAll(settings);
        return entries;
    }

    private static IConfigElement page(ConfigCategory category, String name, List<IConfigElement> children) {
        return new ConfigElement(category) {
            @Override
            public String getLanguageKey() {
                return TEXT + name;
            }

            @Override
            public List<IConfigElement> getChildElements() {
                return children;
            }
        };
    }

    private static IConfigElement option(String key, Property property) {
        String languageKey = optionLanguageKey(key);
        String description = optionDescription(property);
        String label = I18n.hasKey(languageKey) ? I18n.format(languageKey) : optionLabel(key, description);
        FontRenderer font = Minecraft.getMinecraft().fontRenderer;
        boolean shortened = font.getStringWidth(label) > MAX_OPTION_LABEL_WIDTH;
        String display = shortened ? font.trimStringToWidth(label, MAX_OPTION_LABEL_WIDTH - font.getStringWidth("…")) + "…" : label;
        return new ConfigElement(property) {
            @Override
            public boolean requiresMcRestart() {
                return true;
            }

            @Override
            public String getLanguageKey() {
                return shortened ? languageKey + ".short" : languageKey;
            }

            @Override
            public String getName() {
                return display;
            }

            @Override
            public String getComment() {
                if (description.isEmpty()) return label;
                return shortened ? label + "\n" + description : description;
            }

            @Override
            public String[] getValidValuesDisplay() {
                String[] configuredLabels = super.getValidValuesDisplay();
                String[] values = getValidValues();
                if (values == null || configuredLabels != null && configuredLabels.length > 0) return configuredLabels;
                String[] labels = new String[values.length];
                for (int i = 0; i < values.length; i++) {
                    String local = TEXT + "value." + key + "." + values[i];
                    String shared = TEXT + "value." + values[i];
                    labels[i] = I18n.hasKey(local) ? local : I18n.hasKey(shared) ? shared : values[i];
                }
                return labels;
            }

            @Override
            public Class<? extends GuiConfigEntries.IConfigEntry> getConfigEntryClass() {
                return isList() && FFDConfiguration.AUTO_COMPATIBILITY_RULES.equals(key)
                        ? CompatibilityRulesEntry.class : super.getConfigEntryClass();
            }
        };
    }

    private static String optionLanguageKey(String key) {
        String name = TEXT + "option." + key;
        if (!key.startsWith("enable_") || I18n.hasKey(name)) return name;
        String id = key.substring("enable_".length());
        String group = TEXT + "enable." + id;
        if (I18n.hasKey(group)) return group;
        for (String type : new String[]{"entity", "tile", "item"}) {
            String local = type + "." + FarmerFutureDelight.MODID + "." + id + ".name";
            if (I18n.hasKey(local)) return local;
            String vanilla = type + "." + id + ".name";
            if (I18n.hasKey(vanilla)) return vanilla;
        }
        return name;
    }

    private static String optionDescription(Property property) {
        String comment = property.getComment();
        if (comment == null) return "";
        String[] languages = comment.split("\n\\[English] ", 2);
        boolean chinese = "zh_cn".equals(Minecraft.getMinecraft().getLanguageManager().getCurrentLanguage().getLanguageCode());
        String description = languages[chinese || languages.length == 1 ? 0 : 1];
        return description.replaceFirst("\\s*\\[default:.*$", "").trim();
    }

    private static String optionLabel(String key, String description) {
        if (!description.startsWith("配置项：")
                && description.codePoints().anyMatch(point -> Character.UnicodeScript.of(point) == Character.UnicodeScript.HAN)) {
            return description.replaceFirst("^(?:是否(?:启用|使用|显示)?|ffd_cac\\s+)", "")
                    .split("[。；，\\n]", 2)[0];
        }
        return key.replace('_', ' ').replaceAll("([a-z0-9])([A-Z])", "$1 $2");
    }

    public static final class CompatibilityRulesEntry extends GuiConfigEntries.ArrayEntry {
        public CompatibilityRulesEntry(GuiConfig screen, GuiConfigEntries list, IConfigElement element) {
            super(screen, list, element);
        }

        @Override
        public void updateValueButtonText() {
            btnValue.displayString = I18n.format(TEXT + "rules.edit", currentValues.length);
        }
    }
}

