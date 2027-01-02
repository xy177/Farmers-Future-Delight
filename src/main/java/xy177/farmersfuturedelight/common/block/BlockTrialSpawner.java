package xy177.farmersfuturedelight.common.block;

import java.util.Locale;
import java.util.Random;
import net.minecraft.block.BlockContainer;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.properties.PropertyEnum;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.item.Item;
import net.minecraft.item.ItemMonsterPlacer;
import net.minecraft.item.ItemStack;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumBlockRenderType;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.IStringSerializable;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.FFDCreativeTab;
import xy177.farmersfuturedelight.common.registry.FFDSounds;
import xy177.farmersfuturedelight.common.tile.TileEntityTrialSpawner;

public final class BlockTrialSpawner extends BlockContainer {
    private static final Stage[] STAGES = Stage.values();
    public static final PropertyBool OMINOUS = PropertyBool.create("ominous");
    public static final PropertyEnum<Stage> STAGE = PropertyEnum.create("trial_spawner_state", Stage.class);

    public BlockTrialSpawner() {
        super(Material.ROCK);
        setRegistryName(FarmerFutureDelight.MODID, "trial_spawner");
        setUnlocalizedName(FarmerFutureDelight.MODID + ".trial_spawner");
        setCreativeTab(FFDCreativeTab.INSTANCE);
        setHardness(50.0F);
        setResistance(50.0F / 0.6F);
        setSoundType(FFDSounds.TRIAL_SPAWNER);
        setLightOpacity(0);
        setDefaultState(blockState.getBaseState().withProperty(OMINOUS, false).withProperty(STAGE, Stage.INACTIVE));
    }

    @Override protected BlockStateContainer createBlockState() { return new BlockStateContainer(this, OMINOUS, STAGE); }
    @Override public IBlockState getStateFromMeta(int meta) {
        return getDefaultState().withProperty(OMINOUS, (meta & 8) != 0)
                .withProperty(STAGE, STAGES[Math.min(meta & 7, STAGES.length - 1)]);
    }
    @Override public int getMetaFromState(IBlockState state) {
        return state.getValue(STAGE).ordinal() | (state.getValue(OMINOUS) ? 8 : 0);
    }
    @Override public TileEntity createNewTileEntity(World world, int meta) { return new TileEntityTrialSpawner(); }
    @Override public boolean isOpaqueCube(IBlockState state) { return false; }
    @Override public EnumBlockRenderType getRenderType(IBlockState state) { return EnumBlockRenderType.MODEL; }
    @Override public BlockRenderLayer getBlockLayer() { return BlockRenderLayer.CUTOUT; }
    @Override public int getLightValue(IBlockState state) { return state.getValue(STAGE).light; }
    @Override public Item getItemDropped(IBlockState state, Random random, int fortune) { return net.minecraft.init.Items.AIR; }
    @Override protected boolean canSilkHarvest() { return false; }
    @Override public boolean canEntityDestroy(IBlockState state, net.minecraft.world.IBlockAccess world,
            net.minecraft.util.math.BlockPos pos, net.minecraft.entity.Entity entity) { return false; }
    @Override public boolean onBlockActivated(World world, BlockPos pos, IBlockState state, EntityPlayer player,
            EnumHand hand, EnumFacing side, float x, float y, float z) {
        ItemStack stack = player.getHeldItem(hand);
        if (!(stack.getItem() instanceof ItemMonsterPlacer)) return false;
        ResourceLocation id = ItemMonsterPlacer.getNamedIdFrom(stack);
        if (id == null || !(world.getTileEntity(pos) instanceof TileEntityTrialSpawner)) return false;
        if (!world.isRemote) {
            ((TileEntityTrialSpawner)world.getTileEntity(pos)).setMob(id);
            if (!player.capabilities.isCreativeMode) stack.shrink(1);
        }
        return true;
    }

    public enum Stage implements IStringSerializable {
        INACTIVE(0), WAITING_FOR_PLAYERS(4), ACTIVE(8), WAITING_FOR_REWARD_EJECTION(8), EJECTING_REWARD(8), COOLDOWN(0);
        final int light;
        Stage(int light) { this.light = light; }
        @Override public String getName() { return name().toLowerCase(Locale.ROOT); }
    }
}
