package xy177.farmersfuturedelight.common.registry;

import net.minecraft.block.Block;
import net.minecraft.block.BlockAir;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.NibbleArray;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.event.world.ChunkDataEvent;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import xy177.farmersfuturedelight.FarmerFutureDelight;

@Mod.EventBusSubscriber(modid = FarmerFutureDelight.MODID)
public final class FFDLegacyRoseGoldMigration {
    private static final String OLD_BLOCK_ID = "jaopca:block.rosegold";
    private static final String OLD_DUST_ID = "jaopca:dust.rosegold";
    private static final ResourceLocation OLD_BLOCK = new ResourceLocation(OLD_BLOCK_ID);
    private static final ResourceLocation OLD_DUST = new ResourceLocation(OLD_DUST_ID);
    private static final ResourceLocation OLD_FLUID = new ResourceLocation("jaopca", "molten.rosegold");
    private static final ResourceLocation BLOCK = new ResourceLocation("mca", "rose_gold_block");
    private static final ResourceLocation DUST = new ResourceLocation("mca", "rose_gold_dust");
    private static final String OLD_FLUID_NAME = "rosegold";
    private static final String FLUID_NAME = "rose_gold";

    private FFDLegacyRoseGoldMigration() {
    }

    @SubscribeEvent
    public static void retireBlocks(RegistryEvent.MissingMappings<Block> event) {
        for (RegistryEvent.MissingMappings.Mapping<Block> mapping : event.getAllMappings()) {
            if ((OLD_BLOCK.equals(mapping.key) && isAvailable(ForgeRegistries.BLOCKS.getValue(BLOCK)))
                    || (OLD_FLUID.equals(mapping.key) && isAvailable(fluidBlock()))) {
                mapping.ignore();
            }
        }
    }

    @SubscribeEvent
    public static void retireItems(RegistryEvent.MissingMappings<Item> event) {
        for (RegistryEvent.MissingMappings.Mapping<Item> mapping : event.getAllMappings()) {
            ResourceLocation replacement = OLD_BLOCK.equals(mapping.key) ? BLOCK : OLD_DUST.equals(mapping.key) ? DUST : null;
            if (replacement != null && isItemAvailable(replacement)) {
                mapping.ignore();
            }
        }
    }

    public static String normalizeItemId(String id) {
        if (OLD_BLOCK_ID.equals(id) && !isItemAvailable(OLD_BLOCK) && isItemAvailable(BLOCK)) {
            return BLOCK.toString();
        }
        if (OLD_DUST_ID.equals(id) && !isItemAvailable(OLD_DUST) && isItemAvailable(DUST)) {
            return DUST.toString();
        }
        return id;
    }

    public static String normalizeFluidName(String name) {
        if (OLD_FLUID_NAME.equals(name) && FluidRegistry.getFluid(name) == null
                && FluidRegistry.getFluid(FLUID_NAME) != null) {
            return FLUID_NAME;
        }
        return name;
    }

    public static boolean isItemAvailable(ResourceLocation name) {
        Item item = ForgeRegistries.ITEMS.getValue(name);
        return item != null && item != Items.AIR;
    }

    @SubscribeEvent
    public static void loadChunk(ChunkDataEvent.Load event) {
        if (event.getWorld().isRemote) {
            return;
        }
        int blockId = placeholderId(OLD_BLOCK);
        int fluidId = placeholderId(OLD_FLUID);
        if (blockId < 0 && fluidId < 0) {
            return;
        }
        Block block = ForgeRegistries.BLOCKS.getValue(BLOCK);
        Block fluid = fluidBlock();
        Chunk chunk = event.getChunk();
        NBTTagList sections = event.getData().getCompoundTag("Level").getTagList("Sections", 10);
        for (int i = 0; i < sections.tagCount(); i++) {
            NBTTagCompound section = sections.getCompoundTagAt(i);
            int y = section.getByte("Y") * 16;
            for (ExtendedBlockStorage storage : chunk.getBlockStorageArray()) {
                if (storage != null && storage.getYLocation() == y) {
                    if (migrateSection(section, storage, blockId, block, fluidId, fluid)) {
                        chunk.markDirty();
                    }
                    break;
                }
            }
        }
    }

    public static int placeholderId(ResourceLocation name) {
        Block block = ForgeRegistries.BLOCKS.getValue(name);
        return block instanceof BlockAir && name.equals(block.getRegistryName()) ? Block.getIdFromBlock(block) : -1;
    }

    public static Block fluidBlock() {
        Fluid fluid = FluidRegistry.getFluid(FLUID_NAME);
        return fluid == null ? null : fluid.getBlock();
    }

    public static boolean isAvailable(Block block) {
        return block != null && !(block instanceof BlockAir);
    }

    public static boolean migrateSection(NBTTagCompound section, ExtendedBlockStorage storage,
                                          int blockId, Block block, int fluidId, Block fluid) {
        byte[] blocks = section.getByteArray("Blocks");
        NibbleArray add = section.hasKey("Add", 7) ? new NibbleArray(section.getByteArray("Add")) : null;
        NibbleArray meta = new NibbleArray(section.getByteArray("Data"));
        boolean migrated = false;
        for (int i = 0; i < blocks.length; i++) {
            int id = blocks[i] & 255;
            if (add != null) {
                id |= add.getFromIndex(i) << 8;
            }
            Block replacement = id == blockId ? block : id == fluidId ? fluid : null;
            if (isAvailable(replacement)) {
                storage.set(i & 15, i >> 8, i >> 4 & 15, replacement.getStateFromMeta(meta.getFromIndex(i)));
                migrated = true;
            }
        }
        return migrated;
    }
}
