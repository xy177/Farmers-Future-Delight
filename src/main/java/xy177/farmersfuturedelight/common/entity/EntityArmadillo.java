package xy177.farmersfuturedelight.common.entity;

import net.minecraft.block.Block;
import net.minecraft.block.BlockDirt;
import net.minecraft.block.BlockSand;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityAgeable;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.EnumCreatureAttribute;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.entity.ai.EntityAIFollowParent;
import net.minecraft.entity.ai.EntityAILookIdle;
import net.minecraft.entity.ai.EntityAIMate;
import net.minecraft.entity.ai.EntityAIPanic;
import net.minecraft.entity.ai.EntityAISwimming;
import net.minecraft.entity.ai.EntityAITempt;
import net.minecraft.entity.ai.EntityAIWanderAvoidWater;
import net.minecraft.entity.ai.EntityAIWatchClosest;
import net.minecraft.entity.passive.EntityAnimal;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.EnumDyeColor;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumHand;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.EnumSkyBlock;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.storage.loot.LootContext;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.advancement.FFDAdvancements;
import xy177.farmersfuturedelight.common.registry.FFDItems;
import xy177.farmersfuturedelight.common.registry.FFDSounds;
import xy177.farmersfuturedelight.common.vibration.FFDVibrations;

public final class EntityArmadillo extends EntityAnimal {
    public static final int IDLE = 0;
    public static final int ROLLING = 1;
    public static final int SCARED = 2;
    public static final int UNROLLING = 3;
    private static final DataParameter<Byte> STATE = EntityDataManager.createKey(EntityArmadillo.class, DataSerializers.BYTE);
    private static final ResourceLocation BRUSH_LOOT = new ResourceLocation(FarmerFutureDelight.MODID, "brush/armadillo");
    private static final ResourceLocation SHED_LOOT = new ResourceLocation(FarmerFutureDelight.MODID, "gameplay/armadillo_shed");
    private int stateStart;
    private int peekStart;
    private int dangerTicks;
    private int panicTicks;
    private int peekTimer;
    private int scuteTime;

    public EntityArmadillo(World world) {
        super(world);
        setSize(0.7F, 0.65F);
        scuteTime = nextScuteTime();
    }

    @Override
    protected void entityInit() {
        super.entityInit();
        dataManager.register(STATE, (byte) IDLE);
    }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(12.0D);
        getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.14D);
    }

    @Override
    protected void initEntityAI() {
        tasks.addTask(0, new EntityAIBase() {
            {
                setMutexBits(7);
            }

            @Override
            public boolean shouldExecute() {
                return state() != IDLE;
            }
        });
        tasks.addTask(0, new EntityAISwimming(this));
        tasks.addTask(1, new EntityAIPanic(this, 2.0D) {
            @Override
            public boolean shouldExecute() {
                return panicTicks > 0 && (isBurning() ? super.shouldExecute() : findRandomPosition());
            }

            @Override
            public boolean shouldContinueExecuting() {
                return panicTicks > 0 && super.shouldContinueExecuting();
            }
        });
        tasks.addTask(2, new EntityAIMate(this, 1.0D));
        tasks.addTask(3, new EntityAITempt(this, 1.25D, Items.SPIDER_EYE, false));
        tasks.addTask(4, new EntityAIFollowParent(this, 1.25D));
        tasks.addTask(5, new EntityAIWanderAvoidWater(this, 1.0D));
        tasks.addTask(6, new EntityAIWatchClosest(this, EntityPlayer.class, 6.0F));
        tasks.addTask(7, new EntityAILookIdle(this));
    }

    @Override
    public void setScaleForAge(boolean child) {
        setScale(child ? 0.6F : 1.0F);
    }

    @Override
    public float getEyeHeight() {
        return isChild() ? 0.26F * 0.6F : 0.26F;
    }

    @Override
    public int getVerticalFaceSpeed() {
        return state() == IDLE ? super.getVerticalFaceSpeed() : 0;
    }

    @Override
    public int getHorizontalFaceSpeed() {
        return state() == IDLE ? 32 : 0;
    }

    public int state() {
        return dataManager.get(STATE);
    }

    public float stateTime(float partial) {
        return ticksExisted - stateStart + partial;
    }

    public float peekTime(float partial) {
        return state() == SCARED ? ticksExisted - peekStart + partial : -1.0F;
    }

    public void setState(int state) {
        dataManager.set(STATE, (byte) state);
    }

    @Override
    public void notifyDataManagerChange(DataParameter<?> parameter) {
        super.notifyDataManagerChange(parameter);
        if (STATE.equals(parameter)) {
            stateStart = ticksExisted;
            peekStart = ticksExisted - 50;
        }
    }

    @Override
    public void onLivingUpdate() {
        if (!world.isRemote && isEntityAlive() && !isAIDisabled()) updateShellAI();
        super.onLivingUpdate();
        if (!world.isRemote && isEntityAlive() && !isAIDisabled()
                && --scuteTime <= 0 && !isChild() && world.getGameRules().getBoolean("doMobLoot")) {
            if (dropScutes(SHED_LOOT, null)) {
                playSound(FFDSounds.ARMADILLO_SCUTE_DROP, 1.0F, (rand.nextFloat() - rand.nextFloat()) * 0.2F + 1.0F);
                FFDVibrations.emit(world, FFDVibrations.Event.ENTITY_PLACE, new BlockPos(this), this, null);
            }
            scuteTime = nextScuteTime();
        }
    }

    public void updateShellAI() {
        if (dangerTicks > 0) dangerTicks--;
        if (panicTicks > 0) panicTicks--;
        if (peekTimer > 0) peekTimer--;
        if (ticksExisted % 5 == 0 && canRoll() && seesThreat()) {
            if (dangerTicks <= 75) resetPeekTimer();
            dangerTicks = 80;
        }
        updateShell();
        if (state() != IDLE) {
            getNavigator().clearPath();
            setMoveForward(0.0F);
            setMoveStrafing(0.0F);
            rotationYawHead = renderYawOffset;
        }
    }

    public boolean canRoll() {
        return panicTicks == 0 && !isInWater() && !isInLava() && !getLeashed() && !isRiding() && !isBeingRidden();
    }

    public boolean seesThreat() {
        return !world.getEntitiesWithinAABB(EntityLivingBase.class, getEntityBoundingBox().grow(7.0D, 2.0D, 7.0D),
                entity -> entity != this && entity.isEntityAlive()
                        && (entity.getCreatureAttribute() == EnumCreatureAttribute.UNDEAD
                        || entity == getRevengeTarget()
                        || entity instanceof EntityPlayer && !((EntityPlayer) entity).isSpectator()
                                && (entity.isSprinting() || entity.isRiding()))).isEmpty();
    }

    public void updateShell() {
        if (!canRoll()) {
            rollOut();
            return;
        }
        switch (state()) {
            case IDLE:
                if (dangerTicks > 0 && onGround) rollUp();
                break;
            case ROLLING:
                if (stateTime(0.0F) > 10.0F) {
                    setState(SCARED);
                    if (onGround) playSound(FFDSounds.ARMADILLO_LAND, 1.0F, getSoundPitch());
                }
                break;
            case SCARED:
                if (dangerTicks < 30) {
                    playSound(FFDSounds.ARMADILLO_UNROLL_START, 1.0F, getSoundPitch());
                    setState(UNROLLING);
                } else if (dangerTicks > 75 && onGround && peekTimer == 0) {
                    world.setEntityState(this, (byte) 64);
                    playSound(FFDSounds.ARMADILLO_PEEK, 1.0F, getSoundPitch());
                    resetPeekTimer();
                }
                break;
            case UNROLLING:
                if (dangerTicks > 30) setState(SCARED);
                else if (dangerTicks == 0) rollOut();
                break;
            default:
                break;
        }
    }

    public void rollUp() {
        if (state() != IDLE) return;
        getNavigator().clearPath();
        resetInLove();
        playSound(FFDSounds.ARMADILLO_ROLL, 1.0F, getSoundPitch());
        FFDVibrations.emit(world, FFDVibrations.Event.ENTITY_ACTION, new BlockPos(this), this, null);
        setState(ROLLING);
    }

    public void rollOut() {
        if (state() == IDLE) return;
        playSound(FFDSounds.ARMADILLO_UNROLL_FINISH, 1.0F, getSoundPitch());
        FFDVibrations.emit(world, FFDVibrations.Event.ENTITY_ACTION, new BlockPos(this), this, null);
        setState(IDLE);
    }

    public int nextScuteTime() {
        return 6000 + rand.nextInt(6000);
    }

    public void resetPeekTimer() {
        peekTimer = 150 + rand.nextInt(301);
    }

    @Override
    public void handleStatusUpdate(byte id) {
        if (id == 64) peekStart = ticksExisted;
        else super.handleStatusUpdate(id);
    }

    @Override
    public boolean attackEntityFrom(DamageSource source, float damage) {
        float amount = state() == IDLE ? damage : Math.max(0.0F, (damage - 1.0F) / 2.0F);
        boolean hurt = super.attackEntityFrom(source, amount);
        if (hurt && !world.isRemote && isEntityAlive() && !isAIDisabled()) {
            if (source.getTrueSource() instanceof EntityLivingBase) {
                dangerTicks = 80;
                if (canRoll()) rollUp();
            } else if (source == DamageSource.IN_FIRE || source == DamageSource.ON_FIRE || source == DamageSource.LAVA
                    || source == DamageSource.HOT_FLOOR || source == DamageSource.CACTUS
                    || source == DamageSource.LIGHTNING_BOLT || "freeze".equals(source.getDamageType())
                    || "sulfurCubeHot".equals(source.getDamageType())) {
                if (panicTicks == 0) panicTicks = 100 + rand.nextInt(21);
                rollOut();
            }
        }
        return hurt;
    }

    @Override
    public boolean isBreedingItem(ItemStack stack) {
        return stack.getItem() == Items.SPIDER_EYE;
    }

    @Override
    public boolean canMateWith(EntityAnimal other) {
        return state() == IDLE && other instanceof EntityArmadillo
                && ((EntityArmadillo) other).state() == IDLE && super.canMateWith(other);
    }

    @Override
    public EntityArmadillo createChild(EntityAgeable mate) {
        return new EntityArmadillo(world);
    }

    @Override
    public boolean processInteract(EntityPlayer player, EnumHand hand) {
        ItemStack held = player.getHeldItem(hand);
        if (held.getItem() == FFDItems.BRUSH && brush(player)) {
            if (!world.isRemote) held.damageItem(16, player);
            return true;
        }
        if (state() != IDLE) return false;
        boolean feeding = isBreedingItem(held) && (isChild() || getGrowingAge() == 0 && !isInLove());
        boolean interacted = super.processInteract(player, hand);
        if (interacted && feeding && !world.isRemote) playSound(FFDSounds.ARMADILLO_EAT, 1.0F, getSoundPitch());
        return interacted;
    }

    public boolean brush(EntityPlayer player) {
        if (isChild()) return false;
        if (!world.isRemote) {
            dropScutes(BRUSH_LOOT, player);
            playSound(FFDSounds.ARMADILLO_BRUSH, 1.0F, getSoundPitch());
            FFDVibrations.emit(world, FFDVibrations.Event.ENTITY_INTERACT, new BlockPos(this), this, null);
            if (player instanceof EntityPlayerMP) FFDAdvancements.BRUSH_ARMADILLO.trigger((EntityPlayerMP) player);
        }
        return true;
    }

    public boolean dropScutes(ResourceLocation table, EntityPlayer player) {
        LootContext.Builder context = new LootContext.Builder((WorldServer) world).withLootedEntity(this);
        if (player != null) context.withPlayer(player).withLuck(player.getLuck());
        boolean dropped = false;
        for (ItemStack stack : world.getLootTableManager().getLootTableFromLocation(table)
                .generateLootForPools(rand, context.build())) {
            dropped |= entityDropItem(stack, 0.0F) != null;
        }
        return dropped;
    }

    @Override
    public boolean getCanSpawnHere() {
        return canSpawnAt(world, new BlockPos(this));
    }

    public static boolean canSpawnAt(World world, BlockPos pos) {
        IBlockState surface = world.getBlockState(pos.down());
        Block block = surface.getBlock();
        boolean suitable = block == Blocks.GRASS || block == Blocks.HARDENED_CLAY
                || block == Blocks.DIRT && surface.getValue(BlockDirt.VARIANT) == BlockDirt.DirtType.COARSE_DIRT
                || block == Blocks.SAND && surface.getValue(BlockSand.VARIANT) == BlockSand.EnumType.RED_SAND;
        if (block == Blocks.STAINED_HARDENED_CLAY) {
            EnumDyeColor color = EnumDyeColor.byMetadata(block.getMetaFromState(surface));
            suitable = color == EnumDyeColor.WHITE || color == EnumDyeColor.YELLOW || color == EnumDyeColor.ORANGE
                    || color == EnumDyeColor.RED || color == EnumDyeColor.BROWN || color == EnumDyeColor.SILVER;
        }
        return suitable && Math.max(world.getLightFor(EnumSkyBlock.SKY, pos), world.getLightFor(EnumSkyBlock.BLOCK, pos)) > 8;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return state() == IDLE ? FFDSounds.ARMADILLO_AMBIENT : null;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return state() == IDLE ? FFDSounds.ARMADILLO_HURT : FFDSounds.ARMADILLO_HURT_REDUCED;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return FFDSounds.ARMADILLO_DEATH;
    }

    @Override
    protected void playStepSound(BlockPos pos, Block block) {
        playSound(FFDSounds.ARMADILLO_STEP, 0.15F, 1.0F);
    }

    @Override
    public void writeEntityToNBT(NBTTagCompound tag) {
        super.writeEntityToNBT(tag);
        tag.setInteger("ScuteTime", scuteTime);
        tag.setByte("ArmadilloState", (byte) state());
        tag.setInteger("DangerTicks", dangerTicks);
    }

    @Override
    public void readEntityFromNBT(NBTTagCompound tag) {
        super.readEntityFromNBT(tag);
        if (tag.hasKey("ScuteTime", 99)) scuteTime = tag.getInteger("ScuteTime");
        int state = tag.getByte("ArmadilloState");
        if (state >= IDLE && state <= UNROLLING) setState(state);
        dangerTicks = Math.max(0, tag.getInteger("DangerTicks"));
    }
}
