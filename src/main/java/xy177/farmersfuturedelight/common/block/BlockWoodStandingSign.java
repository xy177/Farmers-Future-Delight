package xy177.farmersfuturedelight.common.block;

import net.minecraft.block.BlockStandingSign;
import net.minecraft.block.SoundType;
import net.minecraft.block.state.IBlockState;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import java.util.Random;
import xy177.farmersfuturedelight.FarmerFutureDelight;

public class BlockWoodStandingSign extends BlockStandingSign implements IBlockWoodSign {
    private final ResourceLocation wood;

    public BlockWoodStandingSign(String woodName) {
        this(woodName, null);
    }

    public BlockWoodStandingSign(String woodName, SoundType sound) {
        this(new ResourceLocation(FarmerFutureDelight.MODID, woodName), sound);
    }

    public BlockWoodStandingSign(ResourceLocation wood, SoundType sound) {
        this.wood = wood;
        String name = wood.getResourcePath() + "_sign";
        setRegistryName(wood.getResourceDomain(), name);
        setUnlocalizedName(wood.getResourceDomain() + "." + name);
        setHardness(1.0F);
        setSoundType(sound != null ? sound : isNetherWood()
                ? xy177.farmersfuturedelight.common.registry.FFDSounds.NETHER_WOOD : SoundType.WOOD);
    }

    @Override
    public net.minecraft.util.EnumBlockRenderType getRenderType(IBlockState state) {
        return usesBlockModel() ? net.minecraft.util.EnumBlockRenderType.MODEL : super.getRenderType(state);
    }

    @Override
    public String getWoodName() {
        return wood.getResourcePath();
    }

    @Override
    public String getWoodNamespace() {
        return wood.getResourceDomain();
    }

    @Override
    public boolean canPlaceBlockAt(World world, BlockPos pos) {
        return world.getBlockState(pos.down()).getMaterial().isSolid()
                && super.canPlaceBlockAt(world, pos);
    }

    @Override
    public Item getItemDropped(IBlockState state, Random random, int fortune) {
        return Item.REGISTRY.getObject(new ResourceLocation(wood.getResourceDomain(), wood.getResourcePath() + "_sign"));
    }

    @Override
    public ItemStack getItem(World world, BlockPos position, IBlockState state) {
        return new ItemStack(getItemDropped(state, world.rand, 0));
    }
}
