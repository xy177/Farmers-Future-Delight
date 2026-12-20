package xy177.farmersfuturedelight.common;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraftforge.fml.common.ObfuscationReflectionHelper;
import xy177.farmersfuturedelight.common.registry.FFDBlocks;
import xy177.farmersfuturedelight.common.registry.FFDSounds;
import xy177.farmersfuturedelight.core.FFDGameplayHooks;

public final class SpringBlockSounds {
    private SpringBlockSounds() {
    }

    public static void initialize() {
        ObfuscationReflectionHelper.setPrivateValue(Block.class, Blocks.IRON_BLOCK,
                FFDSounds.IRON, "field_149762_H");
        ObfuscationReflectionHelper.setPrivateValue(Block.class, Blocks.IRON_BARS,
                FFDSounds.IRON, "field_149762_H");
        FFDGameplayHooks.modernSound(Blocks.ICE, FFDSounds.ICE);
        FFDGameplayHooks.modernSound(Blocks.PACKED_ICE, FFDSounds.VANILLA_PACKED_ICE);
        FFDGameplayHooks.modernSound(Blocks.FROSTED_ICE, FFDSounds.FROSTED_ICE);
        FFDGameplayHooks.modernSound(FFDBlocks.BLUE_ICE, FFDSounds.BLUE_ICE);
        FFDGameplayHooks.modernSound(Blocks.WEB, FFDSounds.VANILLA_COBWEB);
        FFDGameplayHooks.modernSound(Blocks.SPONGE, FFDSounds.SPONGE);
        FFDGameplayHooks.modernSound(Blocks.VINE, FFDSounds.VINE);
        FFDGameplayHooks.modernSound(Blocks.WATERLILY, FFDSounds.LILY_PAD);
        FFDGameplayHooks.modernSound(Blocks.BONE_BLOCK, FFDSounds.BONE_BLOCK);
        FFDGameplayHooks.modernSound(Blocks.JUKEBOX, FFDSounds.JUKEBOX);
        FFDGameplayHooks.modernSound(Blocks.LEVER, FFDSounds.LEVER);
        FFDGameplayHooks.modernSound(Blocks.FIRE, FFDSounds.FIRE);
    }
}
