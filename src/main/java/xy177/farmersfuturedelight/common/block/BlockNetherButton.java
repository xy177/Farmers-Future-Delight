package xy177.farmersfuturedelight.common.block;

import net.minecraft.block.BlockButtonWood;
import net.minecraft.block.SoundType;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import javax.annotation.Nullable;

import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.FFDCreativeTab;
import xy177.farmersfuturedelight.common.registry.FFDSounds;

public class BlockNetherButton extends BlockButtonWood {
    private final SoundEvent clickOn;
    private final SoundEvent clickOff;

    public BlockNetherButton(String name) {
        this(name, FFDSounds.NETHER_WOOD, FFDSounds.NETHER_WOOD_BUTTON_CLICK_ON,
                FFDSounds.NETHER_WOOD_BUTTON_CLICK_OFF);
    }

    public BlockNetherButton(String name, SoundType sound, SoundEvent clickOn, SoundEvent clickOff) {
        super();
        this.clickOn = clickOn;
        this.clickOff = clickOff;
        setRegistryName(FarmerFutureDelight.MODID, name);
        setUnlocalizedName(FarmerFutureDelight.MODID + "." + name);
        setCreativeTab(FFDCreativeTab.INSTANCE);
        setHardness(0.5F);
        setSoundType(sound);
    }

    @Override
    protected void playClickSound(@Nullable EntityPlayer player, World world, BlockPos pos) {
        world.playSound(player, pos, clickOn,
                SoundCategory.BLOCKS, 1.0F, 1.0F);
    }

    @Override
    protected void playReleaseSound(World world, BlockPos pos) {
        world.playSound(null, pos, clickOff,
                SoundCategory.BLOCKS, 1.0F, 1.0F);
    }
}
