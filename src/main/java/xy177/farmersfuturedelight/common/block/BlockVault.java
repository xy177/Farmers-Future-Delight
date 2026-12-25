package xy177.farmersfuturedelight.common.block;

import net.minecraft.block.BlockContainer;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.properties.PropertyDirection;
import net.minecraft.block.properties.PropertyEnum;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumBlockRenderType;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.IStringSerializable;
import net.minecraft.util.Mirror;
import net.minecraft.util.Rotation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.FFDCreativeTab;
import xy177.farmersfuturedelight.common.registry.FFDSounds;
import xy177.farmersfuturedelight.common.tile.TileEntityVault;

import javax.annotation.Nonnull;
import java.util.Locale;
import java.util.Random;

public final class BlockVault extends BlockContainer {
    public static final PropertyDirection FACING = PropertyDirection.create("facing", EnumFacing.Plane.HORIZONTAL);
    public static final PropertyBool OMINOUS = PropertyBool.create("ominous");
    public static final PropertyEnum<Stage> STAGE = PropertyEnum.create("vault_state", Stage.class);

    public BlockVault() {
        super(Material.ROCK);
        setRegistryName(FarmerFutureDelight.MODID, "vault");
        setUnlocalizedName(FarmerFutureDelight.MODID + ".vault");
        setCreativeTab(FFDCreativeTab.INSTANCE);
        setHardness(50.0F);
        setResistance(50.0F / 0.6F);
        setSoundType(FFDSounds.VAULT);
        setLightOpacity(0);
        setDefaultState(blockState.getBaseState().withProperty(FACING, EnumFacing.NORTH)
                .withProperty(OMINOUS, false).withProperty(STAGE, Stage.INACTIVE));
    }

    @Override protected BlockStateContainer createBlockState() { return new BlockStateContainer(this, FACING, OMINOUS, STAGE); }
    @Override public IBlockState getStateFromMeta(int meta) {
        return getDefaultState().withProperty(FACING, EnumFacing.getHorizontal(meta & 3)).withProperty(OMINOUS, (meta & 4) != 0);
    }
    @Override public int getMetaFromState(IBlockState state) {
        return state.getValue(FACING).getHorizontalIndex() | (state.getValue(OMINOUS) ? 4 : 0);
    }

    @Override
    public IBlockState getActualState(@Nonnull IBlockState state, IBlockAccess world, @Nonnull BlockPos pos) {
        TileEntity tile = world.getTileEntity(pos);
        return tile instanceof TileEntityVault ? state.withProperty(STAGE, ((TileEntityVault)tile).getStage()) : state;
    }

    @Override
    public IBlockState getStateForPlacement(@Nonnull World world, @Nonnull BlockPos pos, @Nonnull EnumFacing side, float x, float y,
                                            float z, int meta, EntityLivingBase placer) {
        return getStateFromMeta(meta).withProperty(FACING, placer.getHorizontalFacing().getOpposite());
    }
    @Override public IBlockState withRotation(IBlockState state, Rotation rotation) {
        return state.withProperty(FACING, rotation.rotate(state.getValue(FACING)));
    }
    @Override public IBlockState withMirror(IBlockState state, Mirror mirror) {
        return state.withProperty(FACING, mirror.mirror(state.getValue(FACING)));
    }

    @Override
    public TileEntity createNewTileEntity(@Nonnull World world, int meta) {
        return new TileEntityVault();
    }

    @Override
    public boolean isOpaqueCube(@Nonnull IBlockState state) {
        return false;
    }

    @Override
    public EnumBlockRenderType getRenderType(@Nonnull IBlockState state) {
        return EnumBlockRenderType.MODEL;
    }
    @Override public BlockRenderLayer getBlockLayer() { return BlockRenderLayer.CUTOUT; }

    @Override
    public int getLightValue(IBlockState state) {
        return state.getValue(STAGE) == Stage.INACTIVE ? 6 : 12;
    }

    @Override
    public int getLightValue(@Nonnull IBlockState state, @Nonnull IBlockAccess world, @Nonnull BlockPos pos) {
        return getLightValue(getActualState(state, world, pos));
    }

    @Override
    public Item getItemDropped(@Nonnull IBlockState state, @Nonnull Random random, int fortune) {
        return Items.AIR;
    }
    @Override protected boolean canSilkHarvest() { return false; }

    @Override
    public boolean onBlockActivated(World world, @Nonnull BlockPos pos, @Nonnull IBlockState state, @Nonnull EntityPlayer player,
                                    @Nonnull EnumHand hand, @Nonnull EnumFacing side, float x, float y, float z) {
        TileEntity tile = world.getTileEntity(pos);
        if (!(tile instanceof TileEntityVault)) return false;
        return world.isRemote || ((TileEntityVault)tile).useKey(player, hand);
    }

    public enum Stage implements IStringSerializable {
        INACTIVE, ACTIVE, UNLOCKING, EJECTING;
        @Override public String getName() { return name().toLowerCase(Locale.ROOT); }
    }
}
