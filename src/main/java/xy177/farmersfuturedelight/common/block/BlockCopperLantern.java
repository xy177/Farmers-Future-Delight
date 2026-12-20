package xy177.farmersfuturedelight.common.block;

import java.util.Random;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

public final class BlockCopperLantern extends BlockLantern implements IWeatheringCopper {
    private final CopperWeathering.WeatherState age;
    private final boolean waxed;

    public BlockCopperLantern(String name, CopperWeathering.WeatherState age, boolean waxed) {
        super(name, 15);
        this.age = age;
        this.waxed = waxed;
        setTickRandomly(!waxed && age != CopperWeathering.WeatherState.OXIDIZED);
    }

    @Override
    public void randomTick(World world, BlockPos pos, IBlockState state, Random random) {
        CopperWeathering.tryWeather(world, pos, state, random);
    }

    @Override
    public CopperWeathering.WeatherState getWeatherState() {
        return age;
    }

    @Override
    public boolean isWaxed() {
        return waxed;
    }
}
