package xy177.farmersfuturedelight.common.world;

import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;
import net.minecraftforge.event.world.ChunkEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.registry.FFDBlocks;
import xy177.farmersfuturedelight.common.world.deep.DeepCaves;
import xy177.farmersfuturedelight.common.world.modern.ModernSectionContents;
import xy177.farmersfuturedelight.core.FFDHeightHooks;

@Mod.EventBusSubscriber(modid = FarmerFutureDelight.MODID)
public final class FFDGeneratedSculkTiles {
    private FFDGeneratedSculkTiles() {
    }

    @SubscribeEvent
    public static void onChunkLoad(ChunkEvent.Load event) {
        World world = event.getWorld();
        if (world.isRemote || !(world.provider.getDimension() == 0 && FFDHeightHooks.isExtended(world))
                && !DeepCaves.isDeepCaves(world)) return;

        Chunk chunk = event.getChunk();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        boolean repaired = false;
        for (ExtendedBlockStorage section : chunk.getBlockStorageArray()) {
            if (section == null || section.isEmpty() || !ModernSectionContents.mayContain(section, FFDGeneratedSculkTiles::hasSculkTile)) {
                continue;
            }
            for (int localY = 0; localY < 16; localY++) {
                for (int localZ = 0; localZ < 16; localZ++) {
                    for (int localX = 0; localX < 16; localX++) {
                        IBlockState state = section.get(localX, localY, localZ);
                        if (!hasSculkTile(state)) continue;
                        pos.setPos((chunk.x << 4) + localX, section.getYLocation() + localY, (chunk.z << 4) + localZ);
                        if (chunk.getTileEntity(pos, Chunk.EnumCreateEntityType.CHECK) != null) continue;
                        TileEntity tile = state.getBlock().createTileEntity(world, state);
                        if (tile == null) continue;
                        tile.setPos(pos.toImmutable());
                        chunk.addTileEntity(tile);
                        repaired = true;
                    }
                }
            }
        }
        if (repaired) chunk.markDirty();
    }

    private static boolean hasSculkTile(IBlockState state) {
        Block block = state.getBlock();
        return block == FFDBlocks.SCULK_SENSOR || block == FFDBlocks.SCULK_SHRIEKER || block == FFDBlocks.SCULK_CATALYST;
    }
}
