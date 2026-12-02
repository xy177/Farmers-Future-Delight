package xy177.farmersfuturedelight.common;

import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.ObfuscationReflectionHelper;
import xy177.farmersfuturedelight.common.registry.FFDSounds;

public final class FFDGrowthSounds {
    private FFDGrowthSounds() {
    }

    public static void initialize() {
        for (Block crop : new Block[] {Blocks.WHEAT, Blocks.CARROTS,
                Blocks.POTATOES, Blocks.BEETROOTS}) {
            ObfuscationReflectionHelper.setPrivateValue(Block.class, crop,
                    FFDSounds.CROP, "field_149762_H");
        }
        for (Block stem : new Block[] {Blocks.PUMPKIN_STEM, Blocks.MELON_STEM}) {
            ObfuscationReflectionHelper.setPrivateValue(Block.class, stem,
                    FFDSounds.HARD_CROP, "field_149762_H");
        }
        ObfuscationReflectionHelper.setPrivateValue(Block.class, Blocks.NETHER_WART,
                FFDSounds.NETHER_WART, "field_149762_H");
    }

    public static boolean onPlant(boolean placed, World world, BlockPos soil, EntityPlayer player) {
        if (placed) {
            BlockPos pos = soil.up();
            IBlockState state = world.getBlockState(pos);
            SoundType sound = state.getBlock().getSoundType(state, world, pos, player);
            world.playSound(player, pos, sound.getPlaceSound(), SoundCategory.BLOCKS,
                    (sound.getVolume() + 1.0F) / 2.0F, sound.getPitch() * 0.8F);
        }
        return placed;
    }

    public static boolean onBonemeal(boolean success, World world, BlockPos pos) {
        if (success && !world.isRemote) {
            world.playSound(null, pos, FFDSounds.BONE_MEAL_USE,
                    SoundCategory.BLOCKS, 1.0F, 1.0F);
        }
        return success;
    }
}
