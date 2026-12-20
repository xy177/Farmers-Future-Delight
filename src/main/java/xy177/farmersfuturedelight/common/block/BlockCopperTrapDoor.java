package xy177.farmersfuturedelight.common.block;

import java.util.Random;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import xy177.farmersfuturedelight.api.WaterloggedBlockApi;
import xy177.farmersfuturedelight.common.block.CopperWeathering.WeatherState;
import xy177.farmersfuturedelight.common.registry.FFDCopperDecor;
import xy177.farmersfuturedelight.common.registry.FFDSounds;

public final class BlockCopperTrapDoor extends BlockNetherTrapDoor implements IWeatheringCopper {
    private final String name;
    private final WeatherState age;
    private final boolean waxed;
    private final boolean powered;

    public BlockCopperTrapDoor(String name, WeatherState age, boolean waxed, boolean powered, boolean wet) {
        super(powered ? name + "_powered" : name, wet,
                water -> FFDCopperDecor.copperTrapdoor(age, waxed, powered, water),
                Material.IRON, FFDSounds.COPPER, FFDSounds.COPPER_TRAPDOOR_OPEN, FFDSounds.COPPER_TRAPDOOR_CLOSE);
        this.name = name;
        this.age = age;
        this.waxed = waxed;
        this.powered = powered;
        setUnlocalizedName(getRegistryName().getResourceDomain() + "." + name);
        if (powered) setCreativeTab(null);
        setResistance(6.0F / 3.0F);
        setHarvestLevel("pickaxe", 0);
        setTickRandomly(!waxed && age != WeatherState.OXIDIZED);
    }

    public ResourceLocation modelName() {
        return new ResourceLocation(getRegistryName().getResourceDomain(), name);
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
        CopperWeathering.tryWeather(world, pos, state, random);
    }

    @Override
    public IBlockState getStateForPlacement(World world, BlockPos pos, EnumFacing facing, float hitX,
            float hitY, float hitZ, int meta, EntityLivingBase placer, EnumHand hand) {
        IBlockState state = super.getStateForPlacement(world, pos, facing, hitX, hitY, hitZ, meta, placer, hand);
        boolean signal = world.isBlockPowered(pos);
        return withPower(state, signal).withProperty(OPEN, signal);
    }

    @Override
    public Item getItemDropped(IBlockState state, Random random, int fortune) {
        return Item.getItemFromBlock(FFDCopperDecor.copperTrapdoor(age, waxed, false, false));
    }

    @Override
    public boolean onBlockActivated(World world, BlockPos pos, IBlockState state, EntityPlayer player,
            EnumHand hand, EnumFacing facing, float hitX, float hitY, float hitZ) {
        IBlockState toggled = state.cycleProperty(OPEN);
        world.setBlockState(pos, toggled, 2);
        playSound(player, world, pos, toggled.getValue(OPEN));
        WaterloggedBlockApi.onNeighborChanged(world, pos, this);
        return true;
    }

    @Override
    public void neighborChanged(IBlockState state, World world, BlockPos pos, Block block, BlockPos source) {
        if (!world.isRemote) {
            boolean signal = world.isBlockPowered(pos);
            if (signal != powered) {
                if (signal != state.getValue(OPEN)) playSound(null, world, pos, signal);
                IBlockState changed = withPower(state, signal).withProperty(OPEN, signal);
                world.setBlockState(pos, changed, 2);
            }
        }
        WaterloggedBlockApi.onNeighborChanged(world, pos, world.getBlockState(pos).getBlock());
    }

    public IBlockState withPower(IBlockState state, boolean signal) {
        BlockCopperTrapDoor current = (BlockCopperTrapDoor) state.getBlock();
        BlockCopperTrapDoor target = FFDCopperDecor.copperTrapdoor(age, waxed, signal, current.isWaterloggedState(state));
        return target.getStateFromMeta(current.getMetaFromState(state));
    }
}
