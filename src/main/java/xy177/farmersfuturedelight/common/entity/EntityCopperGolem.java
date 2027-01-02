package xy177.farmersfuturedelight.common.entity;

import xy177.farmersfuturedelight.common.FFDConfig;
import net.minecraft.block.Block;
import net.minecraft.block.BlockPumpkin;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIOpenDoor;
import net.minecraft.entity.ai.EntityAIPanic;
import net.minecraft.entity.ai.EntityAISwimming;
import net.minecraft.entity.ai.EntityAIWanderAvoidWater;
import net.minecraft.entity.ai.EntityAIWatchClosest;
import net.minecraft.entity.effect.EntityLightningBolt;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.monster.EntityGolem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemAxe;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.pathfinding.PathFinder;
import net.minecraft.pathfinding.PathNavigate;
import net.minecraft.pathfinding.PathNavigateGround;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import xy177.farmersfuturedelight.api.WaterloggedBlockApi;
import xy177.farmersfuturedelight.common.FFDCompat;
import xy177.farmersfuturedelight.common.block.BlockCopperChest;
import xy177.farmersfuturedelight.common.block.BlockCopperGolemStatue;
import xy177.farmersfuturedelight.common.block.BlockWeatheringCopper;
import xy177.farmersfuturedelight.common.block.CopperWeathering;
import xy177.farmersfuturedelight.common.block.CopperWeathering.WeatherState;
import xy177.farmersfuturedelight.common.entity.ai.EntityAICopperGolemTransport;
import xy177.farmersfuturedelight.common.registry.FFDBlocks;
import xy177.farmersfuturedelight.common.registry.FFDCopperDecor;
import xy177.farmersfuturedelight.common.registry.FFDItems;
import xy177.farmersfuturedelight.common.registry.FFDSounds;
import xy177.farmersfuturedelight.common.tile.TileEntityCopperGolemStatue;

public final class EntityCopperGolem extends EntityGolem {
    public static final byte IDLE = 0;
    public static final byte GET_ITEM = 1;
    public static final byte GET_NO_ITEM = 2;
    public static final byte DROP_ITEM = 3;
    public static final byte DROP_NO_ITEM = 4;
    private static final DataParameter<Byte> WEATHER = EntityDataManager.createKey(EntityCopperGolem.class, DataSerializers.BYTE);
    private static final DataParameter<Boolean> WAXED = EntityDataManager.createKey(EntityCopperGolem.class, DataSerializers.BOOLEAN);
    private static final DataParameter<Byte> ACTION = EntityDataManager.createKey(EntityCopperGolem.class, DataSerializers.BYTE);
    private static final DataParameter<Integer> ACTION_TICK = EntityDataManager.createKey(EntityCopperGolem.class, DataSerializers.VARINT);
    private static final DataParameter<Integer> SPIN_TICK = EntityDataManager.createKey(EntityCopperGolem.class, DataSerializers.VARINT);
    private final EntityAICopperGolemTransport transport;
    private long nextWeatheringTick = -1L;
    private int nextSpinTick;
    private int clientActionTick;
    private int clientSpinTick = -200;
    private java.util.UUID lastLightning;

    public EntityCopperGolem(World world) {
        super(world);
        setSize(0.49F, 0.98F);
        stepHeight = 1.0F;
        enablePersistence();
        setCanPickUpLoot(false);
        setDropChance(EntityEquipmentSlot.MAINHAND, 2.0F);
        setDropChance(EntityEquipmentSlot.HEAD, 2.0F);
        ((PathNavigateGround) getNavigator()).setEnterDoors(true);
        transport = new EntityAICopperGolemTransport(this);
        tasks.addTask(0, new EntityAISwimming(this));
        tasks.addTask(1, new EntityAIPanic(this, 1.5D));
        tasks.addTask(2, new EntityAIOpenDoor(this, true));
        tasks.addTask(3, transport);
        tasks.addTask(4, new EntityAIWatchClosest(this, EntityPlayer.class, 6.0F));
        tasks.addTask(5, new EntityAIWanderAvoidWater(this, 1.0D, 0.0F));
    }

    @Override
    protected PathNavigate createNavigator(World world) {
        return new PathNavigateGround(this, world) {
            @Override
            protected PathFinder getPathFinder() {
                nodeProcessor = new ModernWalkNodes();
                nodeProcessor.setCanEnterDoors(true);
                return new ModernNodePathFinder(nodeProcessor, 8);
            }
        };
    }

    @Override
    public void travel(float strafe, float vertical, float forward) {
        if (!world.isRemote && transport.isWalkingToChest()) {
            forward /= 0.98F;
        }
        super.travel(strafe, vertical, forward);
    }

    @Override
    public void onAddedToWorld() {
        super.onAddedToWorld();
        if (world.isRemote) {
            renderYawOffset = rotationYaw;
            prevRenderYawOffset = rotationYaw;
        }
    }

    @Override
    protected void entityInit() {
        super.entityInit();
        dataManager.register(WEATHER, (byte) 0);
        dataManager.register(WAXED, false);
        dataManager.register(ACTION, IDLE);
        dataManager.register(ACTION_TICK, 0);
        dataManager.register(SPIN_TICK, -200);
    }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(12.0D);
        getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.2D);
        getEntityAttribute(SharedMonsterAttributes.FOLLOW_RANGE).setBaseValue(32.0D);
    }

    @Override
    public float getEyeHeight() {
        return 0.8125F;
    }

    public WeatherState getWeatherState() {
        return WeatherState.byOrdinal(dataManager.get(WEATHER));
    }

    public void setWeatherState(WeatherState state) {
        dataManager.set(WEATHER, (byte) state.ordinal());
    }

    public boolean isWaxed() {
        return dataManager.get(WAXED);
    }

    public byte getAction() {
        return dataManager.get(ACTION);
    }

    public void setAction(byte action) {
        dataManager.set(ACTION_TICK, ticksExisted);
        dataManager.set(ACTION, action);
    }

    public float actionTime(float age) {
        return age - (world.isRemote ? clientActionTick : dataManager.get(ACTION_TICK));
    }

    public float spinTime(float age) {
        return age - (world.isRemote ? clientSpinTick : dataManager.get(SPIN_TICK));
    }

    @Override
    public void notifyDataManagerChange(DataParameter<?> key) {
        super.notifyDataManagerChange(key);
        if (world.isRemote) {
            if (ACTION_TICK.equals(key)) clientActionTick = ticksExisted;
            if (SPIN_TICK.equals(key) && dataManager.get(SPIN_TICK) >= 0) clientSpinTick = ticksExisted;
        }
    }

    @Override
    public void onLivingUpdate() {
        super.onLivingUpdate();
        if (world.isRemote || !isEntityAlive()) return;
        if (nextSpinTick == 0) {
            nextSpinTick = ticksExisted + 200 + rand.nextInt(40);
        } else if (ticksExisted >= nextSpinTick && getAction() == IDLE) {
            dataManager.set(SPIN_TICK, ticksExisted);
            playSound(ageSound(FFDSounds.COPPER_GOLEM_SPIN, FFDSounds.COPPER_GOLEM_WEATHERED_SPIN,
                    FFDSounds.COPPER_GOLEM_OXIDIZED_SPIN), 1.0F, 1.0F);
            nextSpinTick = ticksExisted + 200 + rand.nextInt(40);
        }
        if (isWaxed()) return;
        long tick = world.getTotalWorldTime();
        if (nextWeatheringTick == -1L) {
            nextWeatheringTick = tick + weatheringDelay();
            return;
        }
        WeatherState age = getWeatherState();
        if (age == WeatherState.OXIDIZED) {
            if (world.isAirBlock(getPosition()) && rand.nextFloat() < 0.0058F) becomeStatue();
        } else if (tick >= nextWeatheringTick) {
            setWeatherState(WeatherState.byOrdinal(age.ordinal() + 1));
            nextWeatheringTick = getWeatherState() == WeatherState.OXIDIZED ? 0L : nextWeatheringTick + weatheringDelay();
        }
    }

    public int weatheringDelay() {
        return 504000 + rand.nextInt(48001);
    }

    public void becomeStatue() {
        BlockPos pos = getPosition();
        if (!FFDConfig.isContentEnabled("copper_golem_statue")) return;
        IBlockState statue = FFDCopperDecor.GOLEM_STATUES[WeatherState.OXIDIZED.ordinal()].getDefaultState()
                .withProperty(BlockCopperGolemStatue.FACING, getHorizontalFacing())
                .withProperty(BlockCopperGolemStatue.POSE, BlockCopperGolemStatue.Pose.fromId(rand.nextInt(4)));
        if (!world.setBlockState(pos, statue, 3)) return;
        TileEntity tile = world.getTileEntity(pos);
        if (tile instanceof TileEntityCopperGolemStatue && hasCustomName()) {
            ((TileEntityCopperGolemStatue) tile).setCustomName(getCustomNameTag());
        }
        if (world.getGameRules().getBoolean("doEntityDrops")) {
            dropEquipment(EntityEquipmentSlot.MAINHAND, 0.0F);
            dropEquipment(EntityEquipmentSlot.HEAD, 1.5F);
        }
        clearLeashed(true, world.getGameRules().getBoolean("doEntityDrops"));
        playSound(FFDSounds.COPPER_GOLEM_BECOME_STATUE, 1.0F, 1.0F);
        setDead();
    }

    public void dropEquipment(EntityEquipmentSlot slot, float offset) {
        ItemStack stack = getItemStackFromSlot(slot);
        if (!stack.isEmpty()) {
            setItemStackToSlot(slot, ItemStack.EMPTY);
            entityDropItem(stack, offset);
        }
    }

    @Override
    public void setDead() {
        if (transport != null && !world.isRemote) transport.resetTask();
        super.setDead();
    }

    @Override
    public void onDeath(DamageSource source) {
        if (!world.isRemote) transport.resetTask();
        super.onDeath(source);
    }

    public EntityAICopperGolemTransport getTransportTask() {
        return transport;
    }

    @Override
    protected boolean processInteract(EntityPlayer player, EnumHand hand) {
        ItemStack stack = player.getHeldItem(hand);
        if (stack.isEmpty() && !getHeldItemMainhand().isEmpty()) {
            if (!world.isRemote) {
                EntityItem item = new EntityItem(world, posX, posY + getEyeHeight() - 0.3F, posZ, getHeldItemMainhand());
                Vec3d velocity = player.getPositionVector().subtract(getPositionVector()).normalize().scale(0.3F);
                item.motionX = velocity.x;
                item.motionY = velocity.y;
                item.motionZ = velocity.z;
                item.setThrower(getName());
                item.setDefaultPickupDelay();
                world.spawnEntity(item);
                setItemStackToSlot(EntityEquipmentSlot.MAINHAND, ItemStack.EMPTY);
            }
            return true;
        }
        ItemStack antenna = getItemStackFromSlot(EntityEquipmentSlot.HEAD);
        if (stack.getItem() == Items.SHEARS
                && Block.getBlockFromItem(antenna.getItem()) == Blocks.RED_FLOWER && antenna.getMetadata() == 0) {
            if (!world.isRemote) {
                dropEquipment(EntityEquipmentSlot.HEAD, 1.5F);
                playSound(FFDSounds.COPPER_GOLEM_SHEAR, 1.0F, 1.0F);
                stack.damageItem(1, player);
            }
            return true;
        }
        boolean waxOn = FFDCompat.isCompatibleHoneycomb(stack) && !isWaxed();
        boolean axe = stack.getItem() instanceof ItemAxe;
        if (!waxOn && !(axe && (isWaxed() || getWeatherState() != WeatherState.UNAFFECTED))) {
            return super.processInteract(player, hand);
        }
        if (!world.isRemote) {
            BlockPos pos = getPosition();
            if (waxOn) {
                dataManager.set(WAXED, true);
                nextWeatheringTick = -2L;
                playSound(FFDSounds.HONEYCOMB_WAX_ON, 1.0F, 1.0F);
                world.playEvent(CopperWeathering.WAX_ON_EVENT, pos, 0);
                if (!player.capabilities.isCreativeMode) stack.shrink(1);
            } else {
                boolean waxed = isWaxed();
                if (waxed) {
                    dataManager.set(WAXED, false);
                } else {
                    setWeatherState(WeatherState.byOrdinal(getWeatherState().ordinal() - 1));
                }
                nextWeatheringTick = -1L;
                playSound(FFDSounds.AXE_SCRAPE, 1.0F, 1.0F);
                world.playEvent(waxed ? CopperWeathering.WAX_OFF_EVENT : CopperWeathering.SCRAPE_EVENT, pos, 0);
                stack.damageItem(1, player);
            }
        }
        return true;
    }

    @Override
    public void onStruckByLightning(EntityLightningBolt lightning) {
        super.onStruckByLightning(lightning);
        if (world.isRemote || lightning.getUniqueID().equals(lastLightning)) return;
        lastLightning = lightning.getUniqueID();
        WeatherState age = getWeatherState();
        if (!isWaxed() && age != WeatherState.UNAFFECTED) {
            setWeatherState(WeatherState.byOrdinal(age.ordinal() - 1));
            nextWeatheringTick = -1L;
        }
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return ageSound(FFDSounds.COPPER_GOLEM_HURT, FFDSounds.COPPER_GOLEM_WEATHERED_HURT,
                FFDSounds.COPPER_GOLEM_OXIDIZED_HURT);
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ageSound(FFDSounds.COPPER_GOLEM_DEATH, FFDSounds.COPPER_GOLEM_WEATHERED_DEATH,
                FFDSounds.COPPER_GOLEM_OXIDIZED_DEATH);
    }

    @Override
    protected void playStepSound(BlockPos pos, Block block) {
        playSound(ageSound(FFDSounds.COPPER_GOLEM_STEP, FFDSounds.COPPER_GOLEM_WEATHERED_STEP,
                FFDSounds.COPPER_GOLEM_OXIDIZED_STEP), 0.15F, 1.0F);
    }

    public SoundEvent ageSound(SoundEvent fresh, SoundEvent weathered, SoundEvent oxidized) {
        switch (getWeatherState()) {
            case WEATHERED: return weathered;
            case OXIDIZED: return oxidized;
            default: return fresh;
        }
    }

    @Override
    public void writeEntityToNBT(NBTTagCompound tag) {
        super.writeEntityToNBT(tag);
        tag.setByte("WeatherState", (byte) getWeatherState().ordinal());
        tag.setBoolean("Waxed", isWaxed());
        tag.setLong("NextWeatheringTick", nextWeatheringTick);
    }

    @Override
    public void readEntityFromNBT(NBTTagCompound tag) {
        super.readEntityFromNBT(tag);
        setWeatherState(WeatherState.byOrdinal(MathHelper.clamp(tag.getByte("WeatherState"), 0, 3)));
        dataManager.set(WAXED, tag.getBoolean("Waxed"));
        nextWeatheringTick = tag.hasKey("NextWeatheringTick", 99) ? tag.getLong("NextWeatheringTick") : -1L;
    }

    public static boolean trySummon(World world, BlockPos pos, IBlockState pumpkin) {
        if (world.isRemote || !FFDItems.isCopperEnabled() || !FFDConfig.isContentEnabled("copper_golem")
                || !FFDConfig.isContentEnabled("copper_chest") || !isSummoningPumpkin(pumpkin.getBlock())) return false;
        BlockPos basePos = pos.down();
        IBlockState base = world.getBlockState(basePos);
        BlockWeatheringCopper copper = copperBase(base);
        if (copper == null) return false;
        EnumFacing facing = pumpkin.getValue(BlockPumpkin.FACING);
        EntityCopperGolem golem = at(world, pos, facing);
        golem.setWeatherState(copper.getWeatherState());
        if (!world.spawnEntity(golem)) return false;
        BlockCopperChest chest = (copper.isWaxed() ? FFDCopperDecor.WAXED_CHESTS : FFDCopperDecor.CHESTS)
                [copper.getWeatherState().ordinal()];
        if (world.getBlockState(pos).getBlock() == pumpkin.getBlock()) world.setBlockToAir(pos);
        world.setBlockState(basePos, chest.getDefaultState().withProperty(BlockCopperChest.FACING, facing), 3);
        world.playEvent(2001, pos, Block.getStateId(pumpkin));
        golem.playSound(FFDSounds.COPPER_GOLEM_SPAWN, 1.0F, 1.0F);
        return true;
    }

    public static boolean reviveOnScrape(IBlockState state) {
        return state.getBlock() instanceof BlockCopperGolemStatue
                && state.getBlock() == FFDCopperDecor.GOLEM_STATUES[WeatherState.UNAFFECTED.ordinal()];
    }

    @Override
    protected net.minecraft.util.ResourceLocation getLootTable() {
        return new net.minecraft.util.ResourceLocation("farmers_future_delight", "entities/copper_golem");
    }

    public static boolean isSummoningPumpkin(Block block) {
        return block == Blocks.PUMPKIN || block == Blocks.LIT_PUMPKIN;
    }

    public static BlockWeatheringCopper copperBase(IBlockState state) {
        if (!FFDItems.isCopperEnabled()) return null;
        for (BlockWeatheringCopper block : FFDBlocks.COPPER_BLOCKS) if (state.getBlock() == block) return block;
        for (BlockWeatheringCopper block : FFDBlocks.WAXED_COPPER_BLOCKS) if (state.getBlock() == block) return block;
        return null;
    }

    public static boolean revive(World world, BlockPos pos, IBlockState state) {
        if (!FFDItems.isCopperEnabled() || !FFDConfig.isContentEnabled("copper_golem")) return false;
        TileEntity tile = world.getTileEntity(pos);
        EntityCopperGolem golem = at(world, pos, state.getValue(BlockCopperGolemStatue.FACING));
        if (tile instanceof TileEntityCopperGolemStatue) {
            String name = ((TileEntityCopperGolemStatue) tile).getCustomName();
            if (name != null) golem.setCustomNameTag(name);
        }
        if (!world.spawnEntity(golem)) return false;
        WaterloggedBlockApi.restoreFluid(world, pos, state, 3);
        golem.playSound(FFDSounds.COPPER_GOLEM_SPAWN, 1.0F, 1.0F);
        return true;
    }

    public static EntityCopperGolem at(World world, BlockPos pos, EnumFacing facing) {
        EntityCopperGolem golem = new EntityCopperGolem(world);
        float yaw = facing.getHorizontalAngle();
        golem.setLocationAndAngles(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D, yaw, 0.0F);
        golem.setRotationYawHead(yaw);
        golem.renderYawOffset = yaw;
        return golem;
    }
}
