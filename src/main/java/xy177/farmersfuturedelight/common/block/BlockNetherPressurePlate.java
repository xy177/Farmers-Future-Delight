package xy177.farmersfuturedelight.common.block;

import net.minecraft.block.BlockPressurePlate;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.FFDCreativeTab;
import xy177.farmersfuturedelight.common.registry.FFDSounds;

public class BlockNetherPressurePlate extends BlockPressurePlate {
    private final SoundEvent clickOn;
    private final SoundEvent clickOff;

    public BlockNetherPressurePlate(String name) {
        this(name, FFDSounds.NETHER_WOOD, FFDSounds.NETHER_WOOD_PRESSURE_PLATE_CLICK_ON,
                FFDSounds.NETHER_WOOD_PRESSURE_PLATE_CLICK_OFF);
    }

    public BlockNetherPressurePlate(String name, SoundType sound, SoundEvent clickOn, SoundEvent clickOff) {
        super(Material.WOOD, Sensitivity.EVERYTHING);
        this.clickOn = clickOn;
        this.clickOff = clickOff;
        setRegistryName(FarmerFutureDelight.MODID, name);
        setUnlocalizedName(FarmerFutureDelight.MODID + "." + name);
        setCreativeTab(FFDCreativeTab.INSTANCE);
        setHardness(0.5F);
        setSoundType(sound);
    }

    @Override
    protected void playClickOnSound(World world, BlockPos pos) {
        world.playSound(null, pos, clickOn,
                SoundCategory.BLOCKS, 1.0F, 1.0F);
    }

    @Override
    protected void playClickOffSound(World world, BlockPos pos) {
        world.playSound(null, pos, clickOff,
                SoundCategory.BLOCKS, 1.0F, 1.0F);
    }
}
