package xy177.farmersfuturedelight.common.block;

import java.util.Random;

import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.init.MobEffects;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.World;
import xy177.farmersfuturedelight.common.entity.EntityBee;
import xy177.farmersfuturedelight.common.network.FFDNetwork;
import xy177.farmersfuturedelight.common.registry.FFDBlocks;
import xy177.farmersfuturedelight.common.registry.FFDSounds;
import xy177.farmersfuturedelight.common.vibration.FFDVibrations;

public final class BlockEyeblossom extends BlockFutureFlower {
    private final boolean open;

    public BlockEyeblossom(boolean open) {
        super(open ? "open_eyeblossom" : "closed_eyeblossom", false);
        this.open = open;
        setTickRandomly(true);
    }

    @Override
    public boolean canBlockStay(World world, BlockPos pos, IBlockState state) {
        return world.getBlockState(pos.down()).getBlock() == FFDBlocks.PALE_MOSS_BLOCK
                || super.canBlockStay(world, pos, state);
    }

    @Override
    public void randomTick(World world, BlockPos pos, IBlockState state, Random random) {
        changeState(world, pos, state, random, true);
    }

    @Override
    public void updateTick(World world, BlockPos pos, IBlockState state, Random random) {
        if (canBlockStay(world, pos, state)) {
            changeState(world, pos, state, random, false);
        } else {
            super.updateTick(world, pos, state, random);
        }
    }

    public void changeState(World world, BlockPos pos, IBlockState state, Random random, boolean randomTick) {
        long time = Math.floorMod(world.getWorldTime(), 24000L);
        boolean shouldOpen = time >= 12600L && time < 23401L;
        if (world.isRemote || !world.provider.isSurfaceWorld() || open == shouldOpen) {
            return;
        }
        BlockEyeblossom other = open ? FFDBlocks.CLOSED_EYEBLOSSOM : FFDBlocks.OPEN_EYEBLOSSOM;
        if (!world.setBlockState(pos, other.getDefaultState(), 3)) {
            return;
        }
        FFDVibrations.emit(world, FFDVibrations.Event.BLOCK_CHANGE, pos, null, state);
        SoundEvent sound = open
                ? (randomTick ? FFDSounds.EYEBLOSSOM_CLOSE_LONG : FFDSounds.EYEBLOSSOM_CLOSE)
                : (randomTick ? FFDSounds.EYEBLOSSOM_OPEN_LONG : FFDSounds.EYEBLOSSOM_OPEN);
        world.playSound(null, pos, sound, SoundCategory.BLOCKS, 1.0F, 1.0F);
        Vec3d origin = FFDVibrations.center(pos);
        double distanceScale = 0.5D + random.nextDouble();
        Vec3d target = origin.addVector((random.nextDouble() - 0.5D) * distanceScale,
                (random.nextDouble() + 1.0D) * distanceScale, (random.nextDouble() - 0.5D) * distanceScale);
        FFDNetwork.sendPaleTrail(world, origin, target, open ? 6250335 : 16545810, (int) (20 * distanceScale));
        for (BlockPos nearby : BlockPos.getAllInBoxMutable(pos.add(-3, -2, -3), pos.add(3, 2, 3))) {
            if (world.isBlockLoaded(nearby) && world.getBlockState(nearby).getBlock() == this) {
                double distance = Math.sqrt(pos.distanceSq(nearby));
                int delay = MathHelper.getInt(random, (int) (distance * 5), (int) (distance * 10));
                world.scheduleUpdate(nearby.toImmutable(), this, delay);
            }
        }
    }

    @Override
    public void randomDisplayTick(IBlockState state, World world, BlockPos pos, Random random) {
        if (open && random.nextInt(700) == 0
                && world.getBlockState(pos.down()).getBlock() == FFDBlocks.PALE_MOSS_BLOCK) {
            world.playSound(pos.getX(), pos.getY(), pos.getZ(), FFDSounds.EYEBLOSSOM_IDLE,
                    SoundCategory.BLOCKS, 1.0F, 1.0F, false);
        }
    }

    @Override
    public void onEntityCollidedWithBlock(World world, BlockPos pos, IBlockState state, Entity entity) {
        if (open && !world.isRemote && world.getDifficulty() != EnumDifficulty.PEACEFUL
                && entity instanceof EntityBee) {
            EntityBee bee = (EntityBee) entity;
            if (!bee.isPotionActive(MobEffects.POISON)) {
                bee.addPotionEffect(new PotionEffect(MobEffects.POISON, 25));
            }
        }
    }
}
