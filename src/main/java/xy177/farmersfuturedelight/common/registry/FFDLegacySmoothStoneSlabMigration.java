package xy177.farmersfuturedelight.common.registry;

import net.minecraft.block.Block;
import net.minecraft.block.BlockAir;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.NibbleArray;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.event.world.ChunkDataEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.api.WaterloggedBlockApi;

@Mod.EventBusSubscriber(modid = FarmerFutureDelight.MODID)
public final class FFDLegacySmoothStoneSlabMigration {
    private static final String OLD_ITEM_ID = FarmerFutureDelight.MODID + ":smooth_stone_slab";
    private static final ResourceLocation HALF = new ResourceLocation(OLD_ITEM_ID);
    private static final ResourceLocation DOUBLE = new ResourceLocation(FarmerFutureDelight.MODID, "smooth_stone_double_slab");

    private FFDLegacySmoothStoneSlabMigration() {
    }

    @SubscribeEvent
    public static void retireBlocks(RegistryEvent.MissingMappings<Block> event) {
        for (RegistryEvent.MissingMappings.Mapping<Block> mapping : event.getAllMappings()) {
            if (HALF.equals(mapping.key) || DOUBLE.equals(mapping.key)) {
                mapping.ignore();
            }
        }
    }

    @SubscribeEvent
    public static void retireItems(RegistryEvent.MissingMappings<Item> event) {
        for (RegistryEvent.MissingMappings.Mapping<Item> mapping : event.getAllMappings()) {
            if (HALF.equals(mapping.key)) {
                mapping.ignore();
            }
        }
    }

    public static String normalizeItemId(String id) {
        return OLD_ITEM_ID.equals(id) ? "minecraft:stone_slab" : id;
    }

    @SubscribeEvent
    public static void loadChunk(ChunkDataEvent.Load event) {
        if (event.getWorld().isRemote) {
            return;
        }
        int halfId = legacyPlaceholderId(HALF);
        int doubleId = legacyPlaceholderId(DOUBLE);
        if (halfId < 0 && doubleId < 0) {
            return;
        }
        Chunk chunk = event.getChunk();
        NBTTagList sections = event.getData().getCompoundTag("Level").getTagList("Sections", 10);
        ExtendedBlockStorage[] storages = chunk.getBlockStorageArray();
        for (int index = 0; index < sections.tagCount(); index++) {
            NBTTagCompound section = sections.getCompoundTagAt(index);
            int sectionY = section.getByte("Y") * 16;
            for (ExtendedBlockStorage storage : storages) {
                if (storage != null && storage.getYLocation() == sectionY) {
                    if (migrateSection(section, storage, halfId, doubleId)) {
                        chunk.markDirty();
                    }
                    break;
                }
            }
        }
    }

    private static int legacyPlaceholderId(ResourceLocation name) {
        Block placeholder = ForgeRegistries.BLOCKS.getValue(name);
        return placeholder instanceof BlockAir && name.equals(placeholder.getRegistryName())
                ? Block.getIdFromBlock(placeholder) : -1;
    }

    private static boolean migrateSection(NBTTagCompound section, ExtendedBlockStorage storage,
                                          int halfId, int doubleId) {
        byte[] blocks = section.getByteArray("Blocks");
        if (blocks.length != 4096) {
            return false;
        }
        NibbleArray meta = new NibbleArray(section.getByteArray("Data"));
        NibbleArray add = section.hasKey("Add", 7) ? new NibbleArray(section.getByteArray("Add")) : null;
        boolean migrated = false;
        for (int index = 0; index < blocks.length; index++) {
            int id = blocks[index] & 255;
            if (add != null) {
                id |= add.getFromIndex(index) << 8;
            }
            IBlockState state;
            if (id == halfId) {
                int oldMeta = meta.getFromIndex(index);
                state = Blocks.STONE_SLAB.getStateFromMeta(oldMeta & 8);
                if ((oldMeta & 1) != 0) {
                    IBlockState wetState = WaterloggedBlockApi.withWaterlogged(state, true);
                    if (wetState != null) {
                        state = wetState;
                    }
                }
            } else if (id == doubleId) {
                state = Blocks.DOUBLE_STONE_SLAB.getStateFromMeta(0);
            } else {
                continue;
            }
            storage.set(index & 15, index >> 8, index >> 4 & 15, state);
            migrated = true;
        }
        return migrated;
    }
}
