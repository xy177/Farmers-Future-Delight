package xy177.farmersfuturedelight.core;

import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.ItemSkull;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntitySkull;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.world.NoteBlockEvent;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.registry.FFDBlocks;
import xy177.farmersfuturedelight.common.registry.FFDItems;
import xy177.farmersfuturedelight.common.registry.FFDSounds;

public final class FFDNoteBlockHooks {
    private FFDNoteBlockHooks() {
    }

    public static Material topMaterial(IBlockState state) {
        return isHead(state.getBlock()) ? Material.AIR : state.getMaterial();
    }

    public static boolean placeHead(EntityPlayer player, EnumHand hand, EnumFacing face) {
        if (face != EnumFacing.UP) return false;
        net.minecraft.item.Item item = player.getHeldItem(hand).getItem();
        return item instanceof ItemSkull || item == FFDItems.PIGLIN_HEAD;
    }

    public static int playHead(IBlockState state, World world, BlockPos pos, int instrument, int note) {
        BlockPos headPos = pos.up();
        Block block = world.getBlockState(headPos).getBlock();
        if (!isHead(block)) return -1;
        NoteBlockEvent.Play event = new NoteBlockEvent.Play(world, pos, state, note, instrument);
        if (MinecraftForge.EVENT_BUS.post(event)) return 0;
        SoundEvent sound = headSound(block, world.getTileEntity(headPos));
        if (sound == null) return 0;
        world.playSound(null, pos, sound, SoundCategory.RECORDS, 3.0F, 1.0F);
        return 1;
    }

    public static boolean isHead(Block block) {
        return block == Blocks.SKULL || block == FFDBlocks.PIGLIN_HEAD;
    }

    public static SoundEvent headSound(Block block, TileEntity tile) {
        if (block == FFDBlocks.PIGLIN_HEAD) return FFDSounds.NOTE_IMITATE_PIGLIN;
        if (!(tile instanceof TileEntitySkull)) return null;
        switch (((TileEntitySkull) tile).getSkullType()) {
            case 0: return FFDSounds.NOTE_IMITATE_SKELETON;
            case 1: return FFDSounds.NOTE_IMITATE_WITHER_SKELETON;
            case 2: return FFDSounds.NOTE_IMITATE_ZOMBIE;
            case 3:
                String sound = tile.getTileData().getString("note_block_sound");
                return sound.isEmpty() ? null : SoundEvent.REGISTRY.getObject(new ResourceLocation(sound));
            case 4: return FFDSounds.NOTE_IMITATE_CREEPER;
            case 5: return FFDSounds.NOTE_IMITATE_DRAGON;
            default: return null;
        }
    }

    public static SoundEvent instrument(SoundEvent original, World world, BlockPos pos, int instrument) {
        BlockPos basePos = pos.down();
        IBlockState baseState = world.getBlockState(basePos);
        Block base = baseState.getBlock();
        if (instrument == 1 && base.getRegistryName() != null
                && base.getRegistryName().getResourceDomain().equals(FarmerFutureDelight.MODID)) {
            SoundType sound = base.getSoundType(baseState, world, basePos, null);
            if (sound == FFDSounds.PACKED_ICE) return SoundEvents.BLOCK_NOTE_CHIME;
            if (sound == SoundType.SNOW) return SoundEvents.BLOCK_NOTE_HARP;
        }
        if (base == Blocks.IRON_BLOCK && instrument == 0) {
            return FFDSounds.NOTE_IRON_XYLOPHONE;
        }
        if (base == Blocks.SOUL_SAND && instrument == 2) {
            return FFDSounds.NOTE_COW_BELL;
        }
        if (base == FFDBlocks.PUMPKIN && instrument == 0) {
            return FFDSounds.NOTE_DIDGERIDOO;
        }
        if (base == Blocks.EMERALD_BLOCK && instrument == 0) {
            return FFDSounds.NOTE_BIT;
        }
        if (base == Blocks.HAY_BLOCK && instrument == 0) {
            return FFDSounds.NOTE_BANJO;
        }
        if (base == Blocks.GLOWSTONE && instrument == 3) {
            return FFDSounds.NOTE_PLING;
        }
        return original;
    }
}
