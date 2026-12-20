package xy177.farmersfuturedelight.common.block;

import java.util.Random;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import xy177.farmersfuturedelight.common.block.CopperWeathering.WeatherState;

public final class BlockCopperChain extends BlockIronChain implements IWeatheringCopper {
    private final WeatherState age;
    private final boolean waxed;

    public BlockCopperChain(String name, WeatherState age, boolean waxed) {
        super(name);
        this.age = age;
        this.waxed = waxed;
        setResistance(6.0F / 0.6F);
        setTickRandomly(!waxed && age != WeatherState.OXIDIZED);
    }

    @Override
    public void randomTick(World world, BlockPos pos, IBlockState state, Random random) {
        CopperWeathering.tryWeather(world, pos, state, random);
    }

    @Override
    public WeatherState getWeatherState() {
        return age;
    }

    @Override
    public boolean isWaxed() {
        return waxed;
    }
}
