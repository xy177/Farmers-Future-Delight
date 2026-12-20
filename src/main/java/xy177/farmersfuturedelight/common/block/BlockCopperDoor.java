package xy177.farmersfuturedelight.common.block;

import java.util.Random;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import xy177.farmersfuturedelight.common.block.CopperWeathering.WeatherState;
import xy177.farmersfuturedelight.common.registry.FFDSounds;

public final class BlockCopperDoor extends BlockNetherDoor implements IWeatheringCopper {
    private final WeatherState age;
    private final boolean waxed;

    public BlockCopperDoor(String name, WeatherState age, boolean waxed) {
        super(name, Material.IRON, FFDSounds.COPPER, FFDSounds.COPPER_DOOR_OPEN, FFDSounds.COPPER_DOOR_CLOSE);
        this.age = age;
        this.waxed = waxed;
        setResistance(6.0F / 3.0F);
        setHarvestLevel("pickaxe", 0);
        setTickRandomly(!waxed && age != WeatherState.OXIDIZED);
    }

    @Override
    public WeatherState getWeatherState() {
        return age;
    }

    @Override
    public boolean isWaxed() {
        return waxed;
    }

    @Override
    public void randomTick(World world, BlockPos pos, IBlockState state, Random random) {
        if (state.getValue(HALF) == EnumDoorHalf.LOWER) {
            CopperWeathering.tryWeather(world, pos, state, random);
        }
    }
}
