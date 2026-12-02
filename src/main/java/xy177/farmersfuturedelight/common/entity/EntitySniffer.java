package xy177.farmersfuturedelight.common.entity;

import java.util.ArrayDeque;
import java.util.Comparator;
import java.util.Deque;
import javax.annotation.Nullable;
import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityAgeable;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.entity.ai.EntityAILookIdle;
import net.minecraft.entity.ai.EntityAIPanic;
import net.minecraft.entity.ai.EntityAISwimming;
import net.minecraft.entity.ai.EntityAITempt;
import net.minecraft.entity.ai.EntityAIWanderAvoidWater;
import net.minecraft.entity.ai.EntityAIWatchClosest;
import net.minecraft.entity.ai.RandomPositionGenerator;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.item.EntityXPOrb;
import net.minecraft.entity.passive.EntityAnimal;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.pathfinding.Path;
import net.minecraft.pathfinding.PathPoint;
import net.minecraft.stats.StatList;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.storage.loot.LootContext;
import net.minecraftforge.common.util.Constants;
import xy177.farmersfuturedelight.common.FFDEntityLootTables;
import xy177.farmersfuturedelight.common.advancement.FFDAdvancements;
import xy177.farmersfuturedelight.common.registry.FFDBlocks;
import xy177.farmersfuturedelight.common.registry.FFDItems;
import xy177.farmersfuturedelight.common.registry.FFDSounds;
import xy177.farmersfuturedelight.common.vibration.FFDVibrations;
import xy177.farmersfuturedelight.common.worldgen.FFDLushCaveBlockProvider;

public final class EntitySniffer extends EntityAnimal {
    public static final int BABY_AGE = -48000;
    private static final int DIG_COOLDOWN = 9600;
    private static final int EXPLORED_LIMIT = 21;
    private static final DataParameter<Byte> ACTION = EntityDataManager.createKey(EntitySniffer.class, DataSerializers.BYTE);
    private final Deque<DigSite> explored = new ArrayDeque<>();
    private EntityAITempt temptation;
    private int animationStart;
    private int digCooldown;

    public EntitySniffer(World world) {
        super(world);
        setScaleForAge(false);
        stepHeight = 1.0F;
    }

    @Override
    protected void entityInit() {
        super.entityInit();
        dataManager.register(ACTION, (byte) Action.IDLE.ordinal());
    }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(14.0D);
        getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.1D);
    }

    @Override
    protected void initEntityAI() {
        temptation = new EntityAITempt(this, 1.25D, FFDItems.TORCHFLOWER_SEEDS, false);
        tasks.addTask(0, new EntityAISwimming(this));
        tasks.addTask(1, new EntityAIPanic(this, 2.0D));
        tasks.addTask(2, new MateGoal());
        tasks.addTask(3, temptation);
        tasks.addTask(4, new ForageGoal());
        tasks.addTask(5, new EntityAIWanderAvoidWater(this, 1.0D));
        tasks.addTask(6, new EntityAIWatchClosest(this, EntityPlayer.class, 6.0F));
        tasks.addTask(7, new EntityAILookIdle(this));
    }

    @Override
    public void setScaleForAge(boolean child) {
        setSize(1.9F, getAction() == Action.DIGGING ? 1.35F : 1.75F);
        super.setScaleForAge(child);
    }

    @Override
    public float getEyeHeight() {
        float eyeHeight = getAction() == Action.DIGGING ? 0.81F : 1.05F;
        return isChild() ? eyeHeight * 0.5F : eyeHeight;
    }

    @Override
    public boolean isBreedingItem(ItemStack stack) {
        return stack.getItem() == FFDItems.TORCHFLOWER_SEEDS;
    }

    @Override
    public EntitySniffer createChild(EntityAgeable mate) {
        EntitySniffer child = new EntitySniffer(world);
        child.setGrowingAge(BABY_AGE);
        return child;
    }

    @Override
    public boolean processInteract(EntityPlayer player, EnumHand hand) {
        boolean feeding = isBreedingItem(player.getHeldItem(hand)) && (isChild() || getGrowingAge() == 0 && !isInLove());
        boolean interacted = super.processInteract(player, hand);
        if (interacted && feeding && !world.isRemote) {
            playSound(FFDSounds.SNIFFER_EAT, 1.0F, getSoundPitch());
            if (isChild() && player instanceof EntityPlayerMP) {
                FFDAdvancements.FEED_SNIFFLET.trigger((EntityPlayerMP) player);
            }
        }
        return interacted;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return getAction() == Action.IDLE ? FFDSounds.SNIFFER_IDLE : null;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return FFDSounds.SNIFFER_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return FFDSounds.SNIFFER_DEATH;
    }

    @Override
    protected void playStepSound(BlockPos pos, Block block) {
        playSound(FFDSounds.SNIFFER_STEP, 0.15F, 1.0F);
    }

    public Action getAction() {
        return Action.VALUES[dataManager.get(ACTION)];
    }

    public float getActionTicks(float partialTicks) {
        return ticksExisted - animationStart + partialTicks;
    }

    @Override
    public void notifyDataManagerChange(DataParameter<?> parameter) {
        super.notifyDataManagerChange(parameter);
        if (ACTION.equals(parameter)) {
            animationStart = ticksExisted;
            setScaleForAge(isChild());
        }
    }

    @Override
    public void onLivingUpdate() {
        if (!world.isRemote && digCooldown > 0) --digCooldown;
        super.onLivingUpdate();
        if (world.isRemote && getAction() == Action.DIGGING) showDiggingParticles();
    }

    private void showDiggingParticles() {
        float elapsed = getActionTicks(0.0F);
        if (elapsed <= 34 || elapsed >= 120) return;
        BlockPos ground = headGround();
        IBlockState state = world.getBlockState(ground);
        int stateId = Block.getStateId(state);
        for (int count = 0; count < 30; ++count) {
            world.spawnParticle(EnumParticleTypes.BLOCK_CRACK, ground.getX() + 0.5D, ground.getY() + 0.85D,
                    ground.getZ() + 0.5D, (rand.nextDouble() - 0.5D) * 0.2D, 0.0D,
                    (rand.nextDouble() - 0.5D) * 0.2D, stateId);
        }
    }

    private BlockPos headGround() {
        float radians = renderYawOffset * (float) Math.PI / 180.0F;
        return new BlockPos(posX - MathHelper.sin(radians) * 2.25D, posY + 0.2D,
                posZ + MathHelper.cos(radians) * 2.25D).down();
    }

    private boolean canDig(BlockPos pos) {
        if (!world.isBlockLoaded(pos) || !world.getWorldBorder().contains(pos)) return false;
        IBlockState state = world.getBlockState(pos);
        Block block = state.getBlock();
        if (block != Blocks.GRASS && block != Blocks.DIRT
                && block != FFDBlocks.MUD && block != FFDBlocks.MUDDY_MANGROVE_ROOTS
                && !FFDLushCaveBlockProvider.get().isRootedDirt(state)
                && !FFDLushCaveBlockProvider.get().isMossBlock(state)) return false;
        for (DigSite site : explored) {
            if (site.dimension == dimension && site.pos.equals(pos)) return false;
        }
        return true;
    }

    private void uncoverSeeds(BlockPos pos) {
        WorldServer server = (WorldServer) world;
        LootContext context = new LootContext.Builder(server).withLootedEntity(this).build();
        for (ItemStack loot : server.getLootTableManager().getLootTableFromLocation(FFDEntityLootTables.SNIFFER_DIGGING)
                .generateLootForPools(rand, context)) {
            EntityItem item = new EntityItem(world, pos.getX(), pos.getY() + 1.0D, pos.getZ(), loot);
            item.setDefaultPickupDelay();
            world.spawnEntity(item);
        }
        playSound(FFDSounds.SNIFFER_DROP_SEED, 1.0F, 1.0F);
    }

    private void rememberDigSite(BlockPos pos) {
        explored.addFirst(new DigSite(dimension, pos));
        if (explored.size() > EXPLORED_LIMIT) explored.removeLast();
    }

    @Override
    public void writeEntityToNBT(NBTTagCompound data) {
        super.writeEntityToNBT(data);
        data.setInteger("DigCooldown", digCooldown);
        NBTTagList sites = new NBTTagList();
        for (DigSite site : explored) {
            NBTTagCompound entry = new NBTTagCompound();
            entry.setInteger("Dimension", site.dimension);
            entry.setLong("Position", site.pos.toLong());
            sites.appendTag(entry);
        }
        data.setTag("ExploredSites", sites);
    }

    @Override
    public void readEntityFromNBT(NBTTagCompound data) {
        super.readEntityFromNBT(data);
        digCooldown = MathHelper.clamp(data.getInteger("DigCooldown"), 0, DIG_COOLDOWN);
        explored.clear();
        NBTTagList sites = data.getTagList("ExploredSites", Constants.NBT.TAG_COMPOUND);
        for (int index = 0; index < Math.min(sites.tagCount(), EXPLORED_LIMIT); ++index) {
            NBTTagCompound entry = sites.getCompoundTagAt(index);
            explored.addLast(new DigSite(entry.getInteger("Dimension"), BlockPos.fromLong(entry.getLong("Position"))));
        }
    }

    public enum Action {
        IDLE, SCENTING, SNIFFING, SEARCHING, DIGGING, RISING, HAPPY;

        private static final Action[] VALUES = values();
    }

    private static final class DigSite {
        private final int dimension;
        private final BlockPos pos;

        private DigSite(int dimension, BlockPos pos) {
            this.dimension = dimension;
            this.pos = pos;
        }
    }

    private final class MateGoal extends EntityAIBase {
        private EntitySniffer mate;
        private int courtship;

        private MateGoal() {
            setMutexBits(3);
        }

        @Override
        public boolean shouldExecute() {
            if (!isInLove()) return false;
            mate = world.getEntitiesWithinAABB(EntitySniffer.class, getEntityBoundingBox().grow(8.0D),
                    EntitySniffer.this::canMateWith).stream().min(Comparator.comparingDouble(EntitySniffer.this::getDistanceSq))
                    .orElse(null);
            return mate != null;
        }

        @Override
        public boolean shouldContinueExecuting() {
            return mate.isEntityAlive() && canMateWith(mate) && courtship < 60;
        }

        @Override
        public void updateTask() {
            getLookHelper().setLookPositionWithEntity(mate, 10.0F, getVerticalFaceSpeed());
            getNavigator().tryMoveToEntityLiving(mate, 1.0D);
            if (++courtship != 60 || getDistanceSq(mate) >= 9.0D) return;
            EntityPlayerMP player = getLoveCause() != null ? getLoveCause() : mate.getLoveCause();
            if (player != null) {
                player.addStat(StatList.ANIMALS_BRED);
                CriteriaTriggers.BRED_ANIMALS.trigger(player, EntitySniffer.this, mate, null);
            }
            setGrowingAge(6000);
            mate.setGrowingAge(6000);
            resetInLove();
            mate.resetInLove();
            entityDropItem(new ItemStack(FFDItems.SNIFFER_EGG), 0.0F);
            playSound(FFDSounds.SNIFFER_EGG_PLOP, 1.0F, 0.5F + (rand.nextFloat() - rand.nextFloat()) * 0.2F);
            world.setEntityState(EntitySniffer.this, (byte) 18);
            if (world.getGameRules().getBoolean("doMobLoot")) {
                world.spawnEntity(new EntityXPOrb(world, posX, posY, posZ, 1 + rand.nextInt(7)));
            }
        }

        @Override
        public void resetTask() {
            mate = null;
            courtship = 0;
        }
    }

    private final class ForageGoal extends EntityAIBase {
        private int nextAttempt;
        private int phaseTicks;
        private int duration;
        private BlockPos digGround;

        private ForageGoal() {
            setMutexBits(3);
        }

        private boolean canForage() {
            return !isInWater() && !isInLove() && !isRiding() && !isBeingRidden() && !getLeashed()
                    && !temptation.isRunning() && !isBurning() && hurtTime == 0;
        }

        @Override
        public boolean shouldExecute() {
            return ticksExisted >= nextAttempt && onGround && canForage() && rand.nextInt(20) == 0;
        }

        @Override
        public boolean shouldContinueExecuting() {
            return getAction() != Action.IDLE && canForage();
        }

        @Override
        public void startExecuting() {
            getNavigator().clearPath();
            if (!isChild() && digCooldown == 0 && rand.nextBoolean()) {
                transition(Action.SNIFFING, 40 + rand.nextInt(41), FFDSounds.SNIFFER_SNIFFING);
            } else {
                transition(Action.SCENTING, 40 + rand.nextInt(41), FFDSounds.SNIFFER_SCENTING);
            }
        }

        @Override
        public void updateTask() {
            ++phaseTicks;
            switch (getAction()) {
                case SNIFFING:
                    if (phaseTicks >= duration) beginSearch();
                    break;
                case SEARCHING:
                    if (phaseTicks % 40 == 1) playSound(FFDSounds.SNIFFER_SEARCHING, 1.0F, 1.0F);
                    if (getNavigator().noPath() && onGround) {
                        digGround = headGround();
                        if (canDig(digGround)) transition(Action.DIGGING, 160 + rand.nextInt(21), FFDSounds.SNIFFER_DIGGING);
                        else transition(Action.IDLE, 0, null);
                    } else if (phaseTicks >= duration) transition(Action.IDLE, 0, null);
                    break;
                case DIGGING:
                    if (!onGround || !digGround.equals(headGround()) || !canDig(digGround)) {
                        transition(Action.IDLE, 0, null);
                    } else if (phaseTicks == 120) {
                        uncoverSeeds(digGround);
                    } else if (phaseTicks >= duration) {
                        digCooldown = DIG_COOLDOWN;
                        transition(Action.RISING, 40, FFDSounds.SNIFFER_DIGGING_STOP);
                    } else if (phaseTicks > 34 && phaseTicks < 120 && phaseTicks % 10 == 0) {
                        IBlockState ground = world.getBlockState(digGround);
                        playSound(ground.getBlock().getSoundType(ground, world, digGround, EntitySniffer.this).getHitSound(),
                                0.5F, 0.5F);
                    }
                    if (getAction() == Action.DIGGING && phaseTicks % 10 == 0) {
                        FFDVibrations.emit(world, FFDVibrations.Event.ENTITY_ACTION, digGround.up(), EntitySniffer.this, null);
                    }
                    break;
                case RISING:
                    if (phaseTicks >= duration) {
                        rememberDigSite(new BlockPos(posX, posY - 0.2D, posZ));
                        transition(Action.HAPPY, 40 + rand.nextInt(61), FFDSounds.SNIFFER_HAPPY);
                    }
                    break;
                case SCENTING:
                case HAPPY:
                    if (phaseTicks >= duration) transition(Action.IDLE, 0, null);
                    break;
                default:
                    break;
            }
        }

        private void beginSearch() {
            for (int attempt = 0; attempt < 5; ++attempt) {
                Vec3d target = RandomPositionGenerator.findRandomTarget(EntitySniffer.this, 10 + 2 * attempt, 3);
                if (target == null) continue;
                BlockPos pos = new BlockPos(target);
                if (!canDig(pos.down())) continue;
                Path path = getNavigator().getPathToPos(pos);
                if (path == null) continue;
                PathPoint end = path.getFinalPathPoint();
                if (end == null || !pos.equals(new BlockPos(end.x, end.y, end.z))) continue;
                if (getNavigator().setPath(path, 1.25D)) {
                    transition(Action.SEARCHING, 600, null);
                    return;
                }
            }
            transition(Action.IDLE, 0, null);
        }

        private void transition(Action action, int length, @Nullable SoundEvent sound) {
            dataManager.set(ACTION, (byte) action.ordinal());
            phaseTicks = 0;
            duration = length;
            if (sound != null) playSound(sound, 1.0F, isChild() ? 1.3F : 1.0F);
        }

        @Override
        public void resetTask() {
            getNavigator().clearPath();
            digGround = null;
            nextAttempt = ticksExisted + 40 + rand.nextInt(61);
            transition(Action.IDLE, 0, null);
        }
    }
}
