package xy177.farmersfuturedelight.common.block;

import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.block.material.EnumPushReaction;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyInteger;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityList;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.EntityStray;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.EnumSkyBlock;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.event.ForgeEventFactory;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.FFDCreativeTab;
import xy177.farmersfuturedelight.common.registry.FFDItems;
import xy177.farmersfuturedelight.common.registry.FFDSounds;
import xy177.farmersfuturedelight.common.vibration.FFDVibrations;

public final class BlockBrittleIce extends Block {
    public static final PropertyInteger AGE = PropertyInteger.create("age", 0, 3);
    private static final int CRACK_TICK_DELAY = 24;
    private static final ResourceLocation FROSTBITE = new ResourceLocation(FarmerFutureDelight.MODID, "frostbite");

    public BlockBrittleIce() {
        super(Material.ICE);
        setRegistryName(FarmerFutureDelight.MODID, "brittle_ice");
        setUnlocalizedName(FarmerFutureDelight.MODID + ".brittle_ice");
        setCreativeTab(FFDCreativeTab.INSTANCE);
        setHardness(0.5F);
        setResistance(0.5F);
        setSoundType(FFDSounds.BRITTLE_ICE);
        setLightOpacity(0);
        slipperiness = 0.98F;
        setTickRandomly(true);
        setDefaultState(blockState.getBaseState().withProperty(AGE, 0));
    }

    @Override
    protected BlockStateContainer createBlockState() {
        return new BlockStateContainer(this, AGE);
    }

    @Override
    public int getMetaFromState(IBlockState state) {
        return state.getValue(AGE);
    }

    @Override
    public IBlockState getStateFromMeta(int meta) {
        return getDefaultState().withProperty(AGE, Math.max(0, Math.min(3, meta)));
    }

    @Override
    public void onEntityWalk(World world, BlockPos pos, Entity entity) {
        if (world instanceof WorldServer && shouldCrack(world, pos, entity)
                && !world.isUpdateScheduled(pos, this)) {
            IBlockState state = world.getBlockState(pos);
            if (state.getBlock() == this) {
                WorldServer serverWorld = (WorldServer) world;
                if (slightlyMelt(serverWorld, pos, state)) {
                    propagateMelting(serverWorld, pos);
                }
                world.scheduleUpdate(pos, this, CRACK_TICK_DELAY);
            }
        }
        super.onEntityWalk(world, pos, entity);
    }

    public static boolean shouldCrack(World world, BlockPos pos, Entity entity) {
        if (!(entity instanceof EntityLivingBase)) {
            return false;
        }
        if (entity instanceof EntityStray || FROSTBITE.equals(EntityList.getKey(entity))) {
            return false;
        }
        if (entity instanceof EntityPlayer) {
            return !world.getMinecraftServer().isBlockProtected(world, pos, (EntityPlayer) entity);
        }
        return ForgeEventFactory.getMobGriefingEvent(world, entity);
    }

    public void propagateMelting(WorldServer world, BlockPos pos) {
        for (EnumFacing direction : EnumFacing.values()) {
            BlockPos neighbor = pos.offset(direction);
            IBlockState state = world.getBlockState(neighbor);
            if (state.getBlock() == this && !slightlyMelt(world, neighbor, state)
                    && !world.isUpdateScheduled(neighbor, this)) {
                world.scheduleUpdate(neighbor, this, CRACK_TICK_DELAY);
            }
        }
    }

    public boolean slightlyMelt(WorldServer world, BlockPos pos, IBlockState state) {
        int age = state.getValue(AGE);
        if (age >= 3) {
            world.destroyBlock(pos, false);
            return true;
        }
        world.setBlockState(pos, state.withProperty(AGE, age + 1), 2);
        world.playSound(null, pos, FFDSounds.BRITTLE_ICE_CRACK,
                SoundCategory.BLOCKS, 1.0F, 1.0F);
        if (age == 0) {
            world.spawnParticle(EnumParticleTypes.BLOCK_CRACK,
                    pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D,
                    64, 0.25D, 0.25D, 0.25D, 0.12D, Block.getStateId(state));
        }
        FFDVibrations.emit(world, FFDVibrations.Event.BLOCK_CHANGE, pos, null, state);
        return false;
    }

    @Override
    public void updateTick(World world, BlockPos pos, IBlockState state, Random random) {
    }

    @Override
    public void randomTick(World world, BlockPos pos, IBlockState state, Random random) {
        if (!world.isRemote && world.getLightFor(EnumSkyBlock.BLOCK, pos) > 11 - state.getLightOpacity(world, pos)
                && world.setBlockToAir(pos)) {
            FFDVibrations.emit(world, FFDVibrations.Event.BLOCK_DESTROY, pos, null, state);
        }
    }

    @Override
    public EnumPushReaction getMobilityFlag(IBlockState state) {
        return EnumPushReaction.DESTROY;
    }

    @Override
    public Item getItemDropped(IBlockState state, Random random, int fortune) {
        return Item.getItemFromBlock(net.minecraft.init.Blocks.AIR);
    }

    @Override
    public boolean canSilkHarvest(World world, BlockPos pos, IBlockState state, EntityPlayer player) {
        return true;
    }

    @Override
    protected ItemStack getSilkTouchDrop(IBlockState state) {
        return new ItemStack(FFDItems.BRITTLE_ICE);
    }

    @Override
    public boolean isOpaqueCube(IBlockState state) {
        return false;
    }

    @Override
    public boolean isFullCube(IBlockState state) {
        return true;
    }

    @Override
    public BlockRenderLayer getBlockLayer() {
        return BlockRenderLayer.TRANSLUCENT;
    }

    @Override
    public boolean shouldSideBeRendered(IBlockState state, IBlockAccess world,
                                        BlockPos pos, EnumFacing side) {
        IBlockState neighbor = world.getBlockState(pos.offset(side));
        return neighbor.getBlock() != this && super.shouldSideBeRendered(state, world, pos, side);
    }
}
