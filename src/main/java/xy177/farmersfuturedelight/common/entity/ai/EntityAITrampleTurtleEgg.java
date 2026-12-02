package xy177.farmersfuturedelight.common.entity.ai;

import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.event.ForgeEventFactory;

import xy177.farmersfuturedelight.common.registry.FFDBlocks;
import xy177.farmersfuturedelight.common.registry.FFDItems;
import xy177.farmersfuturedelight.common.registry.FFDSounds;

public class EntityAITrampleTurtleEgg extends EntityAIBase {
    private static final int SEARCH_RANGE = 24;
    private static final int VERTICAL_SEARCH_RANGE = 3;
    private static final int GOAL_EVALUATION_INTERVAL = 3;
    private static final double REACH_DISTANCE_SQ = 1.14D * 1.14D;
    private static final int DESTROY_TICKS = 60;
    private static final EnumFacing[] EGG_CHECK_DIRECTIONS = {
        EnumFacing.DOWN, EnumFacing.WEST, EnumFacing.EAST, EnumFacing.NORTH, EnumFacing.SOUTH
    };

    private final EntityCreature creature;
    private final Block turtleEgg;
    private BlockPos destinationBlock;
    private int runDelay;
    private int pathTimeout;
    private int maxStayTicks;
    private int ticksSinceReachedGoal;

    public EntityAITrampleTurtleEgg(EntityCreature creature) {
        this.creature = creature;
        this.turtleEgg = FFDItems.effectiveBlock(FFDBlocks.TURTLE_EGG);
        setMutexBits(5);
    }

    @Override
    public boolean shouldExecute() {
        if (turtleEgg == null || !ForgeEventFactory.getMobGriefingEvent(creature.world, creature)) {
            return false;
        }
        if (runDelay > 0) {
            runDelay--;
            return false;
        }

        destinationBlock = findEgg(creature.world);
        int delayTicks = destinationBlock == null ? 200 + creature.getRNG().nextInt(200) : 20;
        runDelay = (delayTicks + GOAL_EVALUATION_INTERVAL - 1) / GOAL_EVALUATION_INTERVAL;
        return destinationBlock != null;
    }

    @Override
    public boolean shouldContinueExecuting() {
        return destinationBlock != null && pathTimeout <= 1200 && pathTimeout >= -maxStayTicks
                && ForgeEventFactory.getMobGriefingEvent(creature.world, creature)
                && isValidTarget(creature.world, destinationBlock);
    }

    @Override
    public void startExecuting() {
        moveToEgg();
        pathTimeout = 0;
        maxStayTicks = 1200 + creature.getRNG().nextInt(1200 + creature.getRNG().nextInt(1200));
        ticksSinceReachedGoal = 0;
    }

    @Override
    public void resetTask() {
        creature.fallDistance = 1.0F;
        destinationBlock = null;
    }

    @Override
    public void updateTask() {
        if (creature.getDistanceSqToCenter(destinationBlock.up()) >= REACH_DISTANCE_SQ) {
            if (++pathTimeout % 40 == 0) {
                moveToEgg();
            }
            return;
        }
        pathTimeout--;

        World world = creature.world;
        BlockPos pos = findEggAtFeet(world);
        if (pos == null) {
            return;
        }

        if (ticksSinceReachedGoal > 0) {
            creature.motionY = 0.3D;
            if (world instanceof WorldServer) {
                ((WorldServer) world).spawnParticle(EnumParticleTypes.ITEM_CRACK,
                        pos.getX() + 0.5D, pos.getY() + 0.7D, pos.getZ() + 0.5D, 3,
                        (creature.getRNG().nextFloat() - 0.5D) * 0.08D,
                        (creature.getRNG().nextFloat() - 0.5D) * 0.08D,
                        (creature.getRNG().nextFloat() - 0.5D) * 0.08D, 0.15D,
                        Item.getIdFromItem(Items.EGG), 0);
            }
        }
        if (ticksSinceReachedGoal % 2 == 0) {
            creature.motionY = -0.3D;
            if (ticksSinceReachedGoal % 6 == 0) {
                world.playSound(null, destinationBlock, FFDSounds.ZOMBIE_DESTROY_EGG,
                        SoundCategory.HOSTILE, 0.5F, 0.9F + creature.getRNG().nextFloat() * 0.2F);
            }
        }
        if (ticksSinceReachedGoal++ > DESTROY_TICKS) {
            destroyEgg(world, pos);
            ticksSinceReachedGoal = 0;
        }
    }

    private void moveToEgg() {
        creature.getNavigator().tryMoveToXYZ(destinationBlock.getX() + 0.5D,
                destinationBlock.getY() + 1, destinationBlock.getZ() + 0.5D, 1.0D);
    }

    private BlockPos findEgg(World world) {
        BlockPos origin = new BlockPos(creature);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int vertical = 0; vertical <= VERTICAL_SEARCH_RANGE; vertical = nextSearchOffset(vertical)) {
            for (int radius = 0; radius < SEARCH_RANGE; radius++) {
                for (int offsetX = 0; offsetX <= radius; offsetX = nextSearchOffset(offsetX)) {
                    int firstZ = Math.abs(offsetX) == radius ? 0 : radius;
                    for (int offsetZ = firstZ; offsetZ <= radius; offsetZ = nextSearchOffset(offsetZ)) {
                        pos.setPos(origin.getX() + offsetX, origin.getY() + vertical - 1,
                                origin.getZ() + offsetZ);
                        if (creature.isWithinHomeDistanceFromPosition(pos) && isValidTarget(world, pos)) {
                            return pos.toImmutable();
                        }
                    }
                }
            }
        }
        return null;
    }

    private static int nextSearchOffset(int offset) {
        return offset > 0 ? -offset : 1 - offset;
    }

    private boolean isValidTarget(World world, BlockPos pos) {
        return isEgg(world, pos) && world.isAirBlock(pos.up()) && world.isAirBlock(pos.up(2));
    }

    private boolean isEgg(World world, BlockPos pos) {
        return world.isBlockLoaded(pos) && world.getBlockState(pos).getBlock() == turtleEgg;
    }

    private BlockPos findEggAtFeet(World world) {
        BlockPos feet = new BlockPos(creature);
        if (isEgg(world, feet)) {
            return feet;
        }
        for (EnumFacing direction : EGG_CHECK_DIRECTIONS) {
            BlockPos nearby = feet.offset(direction);
            if (isEgg(world, nearby)) {
                return nearby;
            }
        }
        BlockPos below = feet.down(2);
        return isEgg(world, below) ? below : null;
    }

    private void destroyEgg(World world, BlockPos pos) {
        IBlockState state = world.getBlockState(pos);
        if (state.getBlock() != turtleEgg || !turtleEgg.canEntityDestroy(state, world, pos, creature)
                || !ForgeEventFactory.onEntityDestroyBlock(creature, pos, state)
                || world.getBlockState(pos) != state || !world.setBlockToAir(pos)) {
            return;
        }
        if (world instanceof WorldServer) {
            ((WorldServer) world).spawnParticle(EnumParticleTypes.EXPLOSION_NORMAL,
                    pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D, 20,
                    0.02D, 0.02D, 0.02D, 0.15D);
        }
        world.playSound(null, pos, FFDSounds.TURTLE_EGG_BREAK,
                SoundCategory.BLOCKS, 0.7F, 0.9F + world.rand.nextFloat() * 0.2F);
    }
}
