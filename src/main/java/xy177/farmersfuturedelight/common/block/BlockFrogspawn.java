package xy177.farmersfuturedelight.common.block;

import xy177.farmersfuturedelight.common.FFDConfig;
import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityFallingBlock;
import net.minecraft.item.Item;
import net.minecraft.init.Items;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.api.WaterloggedBlockApi;
import xy177.farmersfuturedelight.common.FFDCreativeTab;
import xy177.farmersfuturedelight.common.entity.EntityTadpole;
import xy177.farmersfuturedelight.common.registry.FFDSounds;

public final class BlockFrogspawn extends Block {
    private static final AxisAlignedBB SHAPE = new AxisAlignedBB(0, 0, 0, 1, 1.5D / 16.0D, 1);

    public BlockFrogspawn() {
        super(Material.PLANTS);
        setRegistryName(FarmerFutureDelight.MODID, "frogspawn");
        setUnlocalizedName(FarmerFutureDelight.MODID + ".frogspawn");
        setCreativeTab(FFDCreativeTab.INSTANCE);
        setHardness(0.0F);
        setLightOpacity(0);
        setSoundType(FFDSounds.FROGSPAWN);
    }

    public boolean canStay(World world, BlockPos pos) {
        return WaterloggedBlockApi.isWaterSource(world, pos.down());
    }

    @Override
    public boolean canPlaceBlockAt(World world, BlockPos pos) {
        return world.isAirBlock(pos) && canStay(world, pos);
    }

    @Override
    public void onBlockAdded(World world, BlockPos pos, IBlockState state) {
        if (!world.isRemote) {
            world.scheduleUpdate(pos, this, 3600 + world.rand.nextInt(8400));
        }
    }

    @Override
    public void neighborChanged(IBlockState state, World world, BlockPos pos, Block block, BlockPos from) {
        if (!world.isRemote && !canStay(world, pos)) {
            world.destroyBlock(pos, false);
        }
    }

    @Override
    public void updateTick(World world, BlockPos pos, IBlockState state, Random random) {
        if (FFDConfig.tadpoleMode == FFDConfig.FeatureMode.DISABLED) return;
        boolean hatch = canStay(world, pos);
        world.destroyBlock(pos, false);
        if (!hatch) {
            return;
        }
        world.playSound(null, pos, FFDSounds.FROGSPAWN_HATCH, SoundCategory.BLOCKS, 1.0F, 1.0F);
        int count = 2 + random.nextInt(4);
        for (int index = 0; index < count; index++) {
            EntityTadpole tadpole = new EntityTadpole(world);
            double spawnX = pos.getX() + MathHelper.clamp(random.nextDouble(), 0.2F, 1.0D - 0.2F);
            double spawnZ = pos.getZ() + MathHelper.clamp(random.nextDouble(), 0.2F, 1.0D - 0.2F);
            tadpole.setLocationAndAngles(spawnX, pos.getY() - 0.5D, spawnZ, 1 + random.nextInt(360), 0.0F);
            tadpole.enablePersistence();
            world.spawnEntity(tadpole);
        }
    }

    @Override
    public void onEntityCollidedWithBlock(World world, BlockPos pos, IBlockState state, Entity entity) {
        if (!world.isRemote && entity instanceof EntityFallingBlock) {
            world.destroyBlock(pos, false);
        }
    }

    @Override
    public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
        return SHAPE;
    }

    @Override
    public AxisAlignedBB getCollisionBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
        return NULL_AABB;
    }

    @Override
    public boolean isOpaqueCube(IBlockState state) {
        return false;
    }

    @Override
    public boolean isFullCube(IBlockState state) {
        return false;
    }

    @Override
    public boolean isPassable(IBlockAccess world, BlockPos pos) {
        return true;
    }

    @Override
    public BlockRenderLayer getBlockLayer() {
        return BlockRenderLayer.CUTOUT;
    }

    @Override
    public Item getItemDropped(IBlockState state, Random random, int fortune) {
        return Items.AIR;
    }

    @Override
    protected boolean canSilkHarvest() {
        return false;
    }
}
