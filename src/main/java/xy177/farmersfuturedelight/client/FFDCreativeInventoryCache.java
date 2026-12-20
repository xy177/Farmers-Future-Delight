package xy177.farmersfuturedelight.client;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import java.util.zip.GZIPInputStream;

import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBanner;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemEnchantedBook;
import net.minecraft.item.ItemMonsterPlacer;
import net.minecraft.item.ItemPotion;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemTippedArrow;
import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.nbt.NBTSizeTracker;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTTagString;
import net.minecraft.util.NonNullList;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.common.ForgeVersion;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.LoaderState;
import net.minecraftforge.fml.common.ModContainer;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.FFDConfig;

final class FFDCreativeInventoryCache {
    private static final Logger LOGGER = LogManager.getLogger(FarmerFutureDelight.MODID);
    private static final int FORMAT = 2;
    private static final String FILENAME = "ffd-creative-inventory.dat";
    private static final Map<String, Map<ResourceLocation, List<ItemStack>>> decoded = new HashMap<>();
    private static Path file;
    private static NBTTagList environment;
    private static NBTTagCompound sources;
    private static boolean prepared;
    private static boolean dirty;

    private FFDCreativeInventoryCache() {
    }

    static void prepare() {
        if (prepared || FFDConfig.creativeInventoryMode == FFDConfig.CreativeInventoryMode.MOD_TAB
                || !Loader.instance().hasReachedState(LoaderState.AVAILABLE)) return;
        prepared = true;
        Loader loader = Loader.instance();
        Path config = loader.getConfigDir().toPath().toAbsolutePath();
        Path game = config.getParent();
        file = game.resolve("cache").resolve(FILENAME);
        try {
            environment = environment(loader, config, game);
        } catch (IOException | RuntimeException exception) {
            LOGGER.warn("Could not determine the creative inventory cache environment", exception);
            return;
        }
        sources = new NBTTagCompound();
        if (!Files.isRegularFile(file)) return;
        try (InputStream input = Files.newInputStream(file);
             DataInputStream data = new DataInputStream(new BufferedInputStream(new GZIPInputStream(input)))) {
            NBTTagCompound cache = CompressedStreamTools.read(data, new NBTSizeTracker(16 * 1024 * 1024));
            if (cache.getInteger("Format") == FORMAT && environment.equals(cache.getTag("Environment"))
                    && cache.hasKey("Sources", 10)) {
                sources = cache.getCompoundTag("Sources");
                LOGGER.debug("Loaded creative inventory source cache");
            }
        } catch (IOException | RuntimeException exception) {
            LOGGER.warn("Could not load the creative inventory cache; rebuilding it", exception);
        }
    }

    static void append(Item item, CreativeTabs tab, NonNullList<ItemStack> items) {
        ResourceLocation id = item.getRegistryName();
        if (sources == null || id == null || !stable(item, id)) {
            item.getSubItems(tab, items);
            return;
        }

        String tabKey = FFDConfig.creativeInventoryMode.name() + "/" + tab.getTabLabel()
                + "/" + (tab.getTabIndex() >= 0);
        Map<ResourceLocation, List<ItemStack>> tabItems = decoded.computeIfAbsent(tabKey, key -> new HashMap<>());
        List<ItemStack> stacks = tabItems.get(id);
        if (stacks == null) {
            if (!sources.hasKey(tabKey, 10)) sources.setTag(tabKey, new NBTTagCompound());
            NBTTagCompound tabData = sources.getCompoundTag(tabKey);
            String itemKey = id.toString();
            stacks = readStacks(tabData, itemKey);
            if (stacks == null) {
                int first = items.size();
                item.getSubItems(tab, items);
                NBTTagList serialized = new NBTTagList();
                for (int index = first; index < items.size(); index++) {
                    ItemStack stack = items.get(index);
                    if (stack.isEmpty() || stack.getItem() != item) return;
                    NBTTagCompound tag = stack.writeToNBT(new NBTTagCompound());
                    if (tag.hasKey("ForgeCaps")) return;
                    serialized.appendTag(tag.copy());
                }
                tabData.setTag(itemKey, serialized);
                tabItems.put(id, readStacks(tabData, itemKey));
                dirty = true;
                return;
            }
            tabItems.put(id, stacks);
        }
        for (ItemStack stack : stacks) items.add(stack.copy());
    }

    public static List<ItemStack> readStacks(NBTTagCompound tab, String itemKey) {
        if (!tab.hasKey(itemKey, 9)) return null;
        NBTTagList tags = (NBTTagList) tab.getTag(itemKey);
        if (tags.tagCount() == 0) return Collections.emptyList();
        if (tags.getTagType() != 10) return null;
        List<ItemStack> stacks = new ArrayList<>(tags.tagCount());
        for (int index = 0; index < tags.tagCount(); index++) {
            NBTTagCompound tag = tags.getCompoundTagAt(index);
            if (!itemKey.equals(tag.getString("id")) || tag.hasKey("ForgeCaps")) return null;
            ItemStack stack = new ItemStack(tag);
            if (stack.isEmpty() || !itemKey.equals(String.valueOf(stack.getItem().getRegistryName()))) return null;
            stacks.add(stack);
        }
        return stacks;
    }

    public static boolean stable(Item item, ResourceLocation id) {
        String namespace = id.getResourceDomain();
        if (!(namespace.equals("minecraft") || namespace.equals(FarmerFutureDelight.MODID))
                || !ownedClass(item.getClass())) return false;
        // These callbacks consult registries or other entries in the list.
        if (item instanceof ItemMonsterPlacer || item instanceof ItemEnchantedBook
                || item instanceof ItemPotion || item instanceof ItemTippedArrow || item instanceof ItemBanner) return false;
        return !(item instanceof ItemBlock) || ownedClass(((ItemBlock) item).getBlock().getClass());
    }

    public static boolean ownedClass(Class<?> type) {
        String name = type.getName();
        return name.startsWith("net.minecraft.") || name.startsWith("xy177.farmersfuturedelight.");
    }

    static void save() {
        if (!dirty) return;
        dirty = false;
        try {
            Files.createDirectories(file.getParent());
            Path staged = Files.createTempFile(file.getParent(), "ffd-creative-", ".tmp");
            try {
                NBTTagCompound cache = new NBTTagCompound();
                cache.setInteger("Format", FORMAT);
                cache.setTag("Environment", environment);
                cache.setTag("Sources", sources);
                try (OutputStream output = Files.newOutputStream(staged)) {
                    CompressedStreamTools.writeCompressed(cache, output);
                }
                Files.move(staged, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } finally {
                Files.deleteIfExists(staged);
            }
        } catch (IOException | RuntimeException exception) {
            LOGGER.warn("Could not save the creative inventory cache", exception);
        }
    }

    public static NBTTagList environment(Loader loader, Path config, Path game) throws IOException {
        NBTTagList result = new NBTTagList();
        result.appendTag(new NBTTagString(loader.getMCVersionString() + "/" + ForgeVersion.getVersion()));
        for (ModContainer mod : loader.getActiveModList()) {
            File source = mod.getSource();
            result.appendTag(new NBTTagString(mod.getModId() + "/" + mod.getVersion() + "/"
                    + (source == null || !source.exists() ? "" : fileStamp(source.toPath()))));
        }
        appendDirectory(result, game.resolve("mods"), false);
        appendDirectory(result, config, true);
        appendDirectory(result, game.resolve("scripts"), false);
        return result;
    }

    public static void appendDirectory(NBTTagList result, Path directory, boolean configuration) throws IOException {
        if (!Files.isDirectory(directory)) return;
        try (Stream<Path> files = Files.walk(directory)) {
            for (Path entry : files.filter(Files::isRegularFile).sorted().collect(Collectors.toList())) {
                if (configuration && (entry.equals(directory.resolve("splash.properties"))
                        || entry.equals(directory.resolve("neofontrender-ui-chat-history.mv.db")))) continue;
                result.appendTag(new NBTTagString(configuration ? configStamp(entry) : fileStamp(entry)));
            }
        }
    }

    public static String configStamp(Path file) throws IOException {
        MessageDigest digest;
        try {
            digest = MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(exception);
        }
        try (DigestInputStream input = new DigestInputStream(Files.newInputStream(file), digest)) {
            byte[] buffer = new byte[8192];
            while (input.read(buffer) != -1) {
            }
        }
        return file.toAbsolutePath().normalize() + "/" + Base64.getEncoder().encodeToString(digest.digest());
    }

    public static String fileStamp(Path file) throws IOException {
        BasicFileAttributes attributes = Files.readAttributes(file, BasicFileAttributes.class);
        return file.toAbsolutePath().normalize() + "/" + attributes.size() + "/" + attributes.lastModifiedTime();
    }
}
