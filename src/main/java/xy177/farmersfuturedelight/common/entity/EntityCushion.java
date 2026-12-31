package xy177.farmersfuturedelight.common.entity;

import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.EnumDyeColor;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.world.World;
import xy177.farmersfuturedelight.common.registry.FFDCampingContent;
import xy177.farmersfuturedelight.common.registry.FFDItems;
import xy177.farmersfuturedelight.common.registry.FFDSounds;

public final class EntityCushion extends Entity {
    private static final DataParameter<Integer> COLOR =
            EntityDataManager.createKey(EntityCushion.class, DataSerializers.VARINT);
    private static final double SUPPORT_DEPTH = 1.0D / 64.0D;

    public EntityCushion(World world) {
        super(world);
        setSize(1.0F, 0.25F);
    }

    @Override
    protected void entityInit() {
        dataManager.register(COLOR, EnumDyeColor.WHITE.getMetadata());
    }

    public void setColor(EnumDyeColor color) {
        dataManager.set(COLOR, color.getMetadata());
    }

    public EnumDyeColor getColor() {
        return EnumDyeColor.byMetadata(dataManager.get(COLOR));
    }

    public boolean hasSupport() {
        AxisAlignedBB bounds = getEntityBoundingBox();
        AxisAlignedBB below = new AxisAlignedBB(bounds.minX, bounds.minY - SUPPORT_DEPTH, bounds.minZ,
                bounds.maxX, bounds.minY, bounds.maxZ);
        for (BlockPos pos : BlockPos.getAllInBoxMutable(new BlockPos(below.minX, below.minY - 0.125D, below.minZ),
                new BlockPos(Math.nextDown(below.maxX), Math.nextDown(below.maxY), Math.nextDown(below.maxZ)))) {
            net.minecraft.block.state.IBlockState state = world.getBlockState(pos);
            if (!state.getBlock().isAir(state, world, pos) && !state.getMaterial().isLiquid()
                    && state.getBoundingBox(world, pos).offset(pos).intersects(below)) return true;
        }
        return false;
    }

    public boolean hasRoom() {
        AxisAlignedBB bounds = getEntityBoundingBox();
        for (BlockPos pos : BlockPos.getAllInBoxMutable(new BlockPos(bounds.minX, bounds.minY, bounds.minZ),
                new BlockPos(Math.nextDown(bounds.maxX), Math.nextDown(bounds.maxY), Math.nextDown(bounds.maxZ)))) {
            if (world.getBlockState(pos).causesSuffocation()) return false;
        }
        return true;
    }

    @Override
    public void onUpdate() {
        super.onUpdate();
        if (world.isRemote) return;
        if (isBurning() || isInLava()) {
            destroy(false);
        } else if (ticksExisted % 20 == 0 && (!hasSupport() || !hasRoom())) {
            destroy(true);
        }
    }

    @Override
    public boolean canBeCollidedWith() {
        return !isDead;
    }

    @Override
    public boolean processInitialInteract(EntityPlayer player, EnumHand hand) {
        if (isBeingRidden() || player.isSneaking()) return false;
        if (!world.isRemote && player.startRiding(this)) {
            playSeatSound(FFDSounds.CUSHION_SIT);
        }
        return true;
    }

    @Override
    protected void removePassenger(Entity passenger) {
        super.removePassenger(passenger);
        if (!world.isRemote && !isDead) playSeatSound(FFDSounds.CUSHION_GET_UP);
    }

    @Override
    public double getMountedYOffset() {
        return !getPassengers().isEmpty() && getPassengers().get(0) instanceof EntityPlayer ? 0.0D : 0.25D;
    }

    @Override
    public boolean attackEntityFrom(DamageSource source, float amount) {
        if (isDead || isEntityInvulnerable(source)
                || source.getImmediateSource() == null && !source.isExplosion() && !source.isFireDamage()) {
            return false;
        }
        if (!world.isRemote) {
            Entity attacker = source.getTrueSource();
            boolean drop = !source.isFireDamage() && !(attacker instanceof EntityPlayer
                    && ((EntityPlayer) attacker).capabilities.isCreativeMode);
            destroy(drop);
        }
        return true;
    }

    public void destroy(boolean drop) {
        if (isDead) return;
        setDead();
        removePassengers();
        playSeatSound(FFDSounds.CUSHION_BREAK);
        if (drop && world.getGameRules().getBoolean("doEntityDrops")) {
            entityDropItem(getPickedResult(null), 0.0F);
        }
    }

    public void playSeatSound(net.minecraft.util.SoundEvent sound) {
        world.playSound(null, posX, posY, posZ, sound, SoundCategory.BLOCKS, 1.0F, 1.0F);
    }

    @Override
    public ItemStack getPickedResult(RayTraceResult target) {
        ItemStack stack = FFDItems.effectiveStack(FFDCampingContent.cushion(getColor()));
        if (stack.isEmpty()) return ItemStack.EMPTY;
        if (hasCustomName()) stack.setStackDisplayName(getCustomNameTag());
        return stack;
    }

    @Override
    protected void readEntityFromNBT(NBTTagCompound tag) {
        setColor(EnumDyeColor.byMetadata(tag.getInteger("Color")));
    }

    @Override
    protected void writeEntityToNBT(NBTTagCompound tag) {
        tag.setInteger("Color", getColor().getMetadata());
    }
}

