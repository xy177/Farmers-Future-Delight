package xy177.farmersfuturedelight.common.registry;

import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;
import net.minecraftforge.event.world.ChunkDataEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.api.WaterloggedBlockApi;
import xy177.farmersfuturedelight.common.world.modern.ModernSectionContents;

@Mod.EventBusSubscriber(modid = FarmerFutureDelight.MODID)
public final class FFDLegacyOakMigration {
    private static final ResourceLocation OAK_CARRIER = new ResourceLocation(FarmerFutureDelight.MODID,
            "waterlogged_state/" + FarmerFutureDelight.MODID + "/oak_trapdoor");

    private FFDLegacyOakMigration() {
    }

    @SubscribeEvent
    public static void load(ChunkDataEvent.Load event) {
        if (event.getWorld().isRemote) {
            return;
        }
        int buttonId = Block.getIdFromBlock(FFDBlocks.OVERWORLD_BUTTONS[0]);
        int plateId = Block.getIdFromBlock(FFDBlocks.OVERWORLD_PRESSURE_PLATES[0]);
        int doorId = Block.getIdFromBlock(FFDBlocks.OVERWORLD_TRAPDOORS[0]);
        int carrierId = net.minecraftforge.fml.common.registry.ForgeRegistries.BLOCKS.containsKey(OAK_CARRIER)
                ? Block.getIdFromBlock(net.minecraftforge.fml.common.registry.ForgeRegistries.BLOCKS
                        .getValue(OAK_CARRIER)) : -1;
        // The legacy comparison below decodes at most 8 bits of Blocks and 4 of Add.
        // Registry IDs can change between saves. A Palette tag alone says nothing
        // about whether this comparison can succeed on a particular installation.
        int minimumId = Math.min(Math.min(unsignedId(buttonId), unsignedId(plateId)),
                Math.min(unsignedId(doorId), unsignedId(carrierId)));
        if (minimumId > 0xFFF) return;

        Chunk chunk = event.getChunk();
        NBTTagList sections = event.getData().getCompoundTag("Level").getTagList("Sections", 10);
        for (int sectionIndex = 0; sectionIndex < sections.tagCount(); sectionIndex++) {
            NBTTagCompound section = sections.getCompoundTagAt(sectionIndex);
            if (!section.hasKey("Blocks", 7)) continue;
            byte[] ids = section.getByteArray("Blocks");
            if (ids.length == 0) continue;
            byte[] high = section.getByteArray("Add");
            if (high.length == 0 && minimumId > 0xFF) continue;
            int sectionY = section.getByte("Y");
            ExtendedBlockStorage storage = null;
            for (ExtendedBlockStorage candidate : chunk.getBlockStorageArray()) {
                if (candidate != null && candidate.getYLocation() == sectionY * 16) {
                    storage = candidate;
                    break;
                }
            }
            if (storage == null || !ModernSectionContents.mayContain(storage, FFDLegacyOakMigration::legacyOak)) {
                continue;
            }
            for (int index = 0; index < Math.min(4096, ids.length); index++) {
                int blockId = ids[index] & 255;
                if (high.length > index / 2) {
                    blockId |= ((high[index / 2] >> ((index & 1) * 4)) & 15) << 8;
                }
                if (blockId != buttonId && blockId != plateId && blockId != doorId && blockId != carrierId) {
                    continue;
                }
                int localX = index & 15;
                int localY = index >> 8;
                int localZ = index >> 4 & 15;
                IBlockState previous = storage.get(localX, localY, localZ);
                Block target = previous.getBlock() == FFDBlocks.OVERWORLD_BUTTONS[0]
                        ? Blocks.WOODEN_BUTTON : previous.getBlock() == FFDBlocks.OVERWORLD_PRESSURE_PLATES[0]
                        ? Blocks.WOODEN_PRESSURE_PLATE : previous.getBlock() == FFDBlocks.OVERWORLD_TRAPDOORS[0]
                        ? Blocks.TRAPDOOR : null;
                if (target == null) {
                    continue;
                }
                IBlockState replacement = target.getStateFromMeta(previous.getBlock().getMetaFromState(previous));
                if (previous.getPropertyKeys().contains(WaterloggedBlockApi.UNIVERSAL_WATERLOGGED)
                        && previous.getValue(WaterloggedBlockApi.UNIVERSAL_WATERLOGGED)
                        && replacement.getPropertyKeys().contains(WaterloggedBlockApi.UNIVERSAL_WATERLOGGED)) {
                    replacement = replacement.withProperty(WaterloggedBlockApi.UNIVERSAL_WATERLOGGED, true);
                }
                storage.set(localX, localY, localZ, replacement);
                chunk.markDirty();
            }
        }
    }

    private static int unsignedId(int id) {
        return id < 0 ? Integer.MAX_VALUE : id;
    }

    private static boolean legacyOak(IBlockState state) {
        Block block = state.getBlock();
        return block == FFDBlocks.OVERWORLD_BUTTONS[0] || block == FFDBlocks.OVERWORLD_PRESSURE_PLATES[0]
                || block == FFDBlocks.OVERWORLD_TRAPDOORS[0];
    }
}
