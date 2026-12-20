package xy177.farmersfuturedelight.common.block;

import java.util.List;
import java.util.Random;
import net.minecraft.block.BlockBed;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.stats.StatBase;
import net.minecraft.stats.StatBasic;
import net.minecraft.util.EnumBlockRenderType;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.FFDCreativeTab;
import xy177.farmersfuturedelight.common.registry.FFDSounds;

public final class BlockStrawBed extends BlockBed {
    private static final AxisAlignedBB BASE = new AxisAlignedBB(0, 0, 0, 1, 0.25D, 1);
    private static final AxisAlignedBB[] HEAD = {
            new AxisAlignedBB(0, 0, 0.5D, 1, 0.3125D, 1),
            new AxisAlignedBB(0, 0, 0, 0.5D, 0.3125D, 1),
            new AxisAlignedBB(0, 0, 0, 1, 0.3125D, 0.5D),
            new AxisAlignedBB(0.5D, 0, 0, 1, 0.3125D, 1)
    };

    private static final StatBase TIMES_SLEPT = new StatBasic("stat.farmers_future_delight.sleep_in_straw_bed",
            new TextComponentTranslation("stat.farmers_future_delight.sleep_in_straw_bed")).registerStat();

    public BlockStrawBed() {
        setRegistryName(FarmerFutureDelight.MODID, "straw_bed");
        setUnlocalizedName(FarmerFutureDelight.MODID + ".straw_bed");
        setCreativeTab(FFDCreativeTab.INSTANCE);
        setHardness(0.2F);
        setSoundType(FFDSounds.STRAW_BED);
    }

    @Override
    public boolean isBed(IBlockState state, IBlockAccess world, BlockPos pos, Entity sleeper) {
        return true;
    }

    @Override
    public boolean hasTileEntity(IBlockState state) {
        return false;
    }

    @Override
    public EnumBlockRenderType getRenderType(IBlockState state) {
        return EnumBlockRenderType.MODEL;
    }

    @Override
    public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
        return state.getValue(PART) == EnumPartType.HEAD ? BASE.union(pillow(state)) : BASE;
    }

    @Override
    public void addCollisionBoxToList(IBlockState state, World world, BlockPos pos,
            AxisAlignedBB bounds, List<AxisAlignedBB> collisions, Entity entity, boolean actual) {
        addCollisionBoxToList(pos, bounds, collisions, BASE);
        if (state.getValue(PART) == EnumPartType.HEAD) {
            addCollisionBoxToList(pos, bounds, collisions, pillow(state));
        }
    }

    public static AxisAlignedBB pillow(IBlockState state) {
        return HEAD[state.getValue(FACING).getHorizontalIndex()];
    }

    @Override
    public boolean onBlockActivated(World world, BlockPos pos, IBlockState state, EntityPlayer player,
            EnumHand hand, EnumFacing side, float x, float y, float z) {
        if (world.isRemote) return true;
        EnumFacing facing = state.getValue(FACING);
        boolean head = state.getValue(PART) == EnumPartType.HEAD;
        BlockPos other = pos.offset(head ? facing.getOpposite() : facing);
        IBlockState otherState = world.getBlockState(other);
        if (otherState.getBlock() != this || otherState.getValue(PART) == state.getValue(PART)) {
            return true;
        }
        BlockPos headPos = head ? pos : other;
        IBlockState headState = head ? state : otherState;
        if (!world.provider.isSurfaceWorld()) {
            destroy(world, headPos, headState);
            return true;
        }
        if (headState.getValue(OCCUPIED)) {
            player.sendStatusMessage(new TextComponentTranslation("tile.bed.occupied"), true);
            return true;
        }
        EntityPlayer.SleepResult result = player.trySleep(headPos);
        if (result == EntityPlayer.SleepResult.OK) {
            world.setBlockState(headPos, headState.withProperty(OCCUPIED, true), 3);
            player.addStat(TIMES_SLEPT);
        } else if (result == EntityPlayer.SleepResult.NOT_POSSIBLE_NOW) {
            player.sendStatusMessage(new TextComponentTranslation("tile.bed.noSleep"), true);
        } else if (result == EntityPlayer.SleepResult.NOT_SAFE) {
            player.sendStatusMessage(new TextComponentTranslation("tile.bed.notSafe"), true);
        } else if (result == EntityPlayer.SleepResult.TOO_FAR_AWAY) {
            player.sendStatusMessage(new TextComponentTranslation("tile.bed.tooFarAway"), true);
        }
        return true;
    }

    public void destroy(World world, BlockPos pos, IBlockState state) {
        BlockPos foot = state.getValue(PART) == EnumPartType.HEAD
                ? pos.offset(state.getValue(FACING).getOpposite()) : pos;
        BlockPos head = foot.offset(state.getValue(FACING));
        world.playSound(null, head, FFDSounds.STRAW_BED_BREAK_LEAVE, SoundCategory.BLOCKS, 1.0F, 1.0F);
        if (world.getBlockState(head).getBlock() == this) world.setBlockState(head,
                net.minecraft.init.Blocks.AIR.getDefaultState(), 2);
        if (world.getBlockState(foot).getBlock() == this) world.setBlockToAir(foot);
        world.notifyNeighborsOfStateChange(head, this, false);
    }

    @Override
    public Item getItemDropped(IBlockState state, Random random, int fortune) {
        return state.getValue(PART) == EnumPartType.HEAD ? Item.getItemFromBlock(this) : Items.AIR;
    }

    @Override
    public ItemStack getItem(World world, BlockPos pos, IBlockState state) {
        return new ItemStack(this);
    }

    @Override
    public void dropBlockAsItemWithChance(World world, BlockPos pos, IBlockState state, float chance, int fortune) {
        if (!world.isRemote && state.getValue(PART) == EnumPartType.HEAD && world.rand.nextFloat() <= chance) {
            spawnAsEntity(world, pos, new ItemStack(this));
        }
    }

    @Override
    public void onFallenUpon(World world, BlockPos pos, Entity entity, float distance) {
        entity.fall(distance, 1.0F);
    }

    @Override
    public void onLanded(World world, Entity entity) {
        entity.motionY = 0.0D;
    }
}

