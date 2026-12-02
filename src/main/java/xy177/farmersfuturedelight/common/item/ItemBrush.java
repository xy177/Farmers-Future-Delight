package xy177.farmersfuturedelight.common.item;

import javax.annotation.Nullable;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EntitySelectors;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumBlockRenderType;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumHandSide;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import xy177.farmersfuturedelight.common.block.BlockSuspiciousSediment;
import xy177.farmersfuturedelight.common.registry.FFDSounds;
import xy177.farmersfuturedelight.common.tile.TileEntityBrushable;

public final class ItemBrush extends Item {
    public static final int CYCLE = 10;
    private static final int USE_DURATION = 200;

    public ItemBrush() {
        setMaxStackSize(1);
        setMaxDamage(64);
        addPropertyOverride(new ResourceLocation("use_cycle"), (stack, world, entity) ->
                entity != null && entity.isHandActive() && entity.getActiveItemStack() == stack
                        ? (USE_DURATION - entity.getItemInUseCount()) % CYCLE / (float) CYCLE : 0.0F);
    }

    @Override
    public int getMaxItemUseDuration(ItemStack stack) {
        return USE_DURATION;
    }

    @Override
    public ActionResult<ItemStack> onItemRightClick(World world, EntityPlayer player, EnumHand hand) {
        return new ActionResult<>(EnumActionResult.PASS, player.getHeldItem(hand));
    }

    @Override
    public EnumActionResult onItemUse(EntityPlayer player, World world, BlockPos pos, EnumHand hand,
                                      EnumFacing side, float hitX, float hitY, float hitZ) {
        RayTraceResult hit = target(player);
        if (hit == null || !pos.equals(hit.getBlockPos())) return EnumActionResult.PASS;
        player.setActiveHand(hand);
        return EnumActionResult.SUCCESS;
    }

    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return slotChanged || oldStack.getItem() != newStack.getItem();
    }

    @Override
    public void onUsingTick(ItemStack stack, EntityLivingBase user, int ticksRemaining) {
        if (!(user instanceof EntityPlayer) || ticksRemaining < 0) {
            user.stopActiveHand();
            return;
        }
        EntityPlayer player = (EntityPlayer) user;
        RayTraceResult hit = target(player);
        if (hit == null) {
            player.resetActiveHand();
            return;
        }
        if ((USE_DURATION - ticksRemaining + 1) % CYCLE != 5) return;
        World world = player.world;
        BlockPos pos = hit.getBlockPos();
        IBlockState state = world.getBlockState(pos);
        Block block = state.getBlock();
        SoundEvent sound = block instanceof BlockSuspiciousSediment
                ? ((BlockSuspiciousSediment) block).brushSound() : FFDSounds.BRUSH_GENERIC;
        world.playSound(player, pos, sound, SoundCategory.BLOCKS, 1.0F, 1.0F);
        if (world.isRemote) {
            if (state.getRenderType() != EnumBlockRenderType.INVISIBLE) dust(player, hit, state);
        } else {
            TileEntity tile = world.getTileEntity(pos);
            if (tile instanceof TileEntityBrushable && ((TileEntityBrushable) tile).brush(player, hit.sideHit)) {
                stack.damageItem(1, player);
            }
        }
    }

    @Nullable
    private static RayTraceResult target(EntityPlayer player) {
        Vec3d eye = player.getPositionEyes(1.0F);
        Vec3d look = player.getLook(1.0F);
        double reach = player.getEntityAttribute(EntityPlayer.REACH_DISTANCE).getAttributeValue();
        Vec3d range = look.scale(player.capabilities.isCreativeMode ? reach : Math.max(0.0D, reach - 0.5D));
        Vec3d end = eye.add(range);
        RayTraceResult block = player.world.rayTraceBlocks(eye, end, false, true, false);
        if (block == null || block.typeOfHit != RayTraceResult.Type.BLOCK) return null;
        for (Entity entity : player.world.getEntitiesInAABBexcluding(player,
                player.getEntityBoundingBox().expand(range.x, range.y, range.z).grow(1.0D),
                candidate -> EntitySelectors.NOT_SPECTATING.apply(candidate) && candidate.canBeCollidedWith())) {
            if (entity == player.getRidingEntity() && !entity.canRiderInteract()) continue;
            AxisAlignedBB bounds = entity.getEntityBoundingBox().grow(entity.getCollisionBorderSize());
            if (bounds.contains(eye) || bounds.calculateIntercept(eye, block.hitVec) != null) return null;
        }
        return block;
    }

    private static void dust(EntityPlayer player, RayTraceResult hit, IBlockState state) {
        Vec3d look = player.getLook(0.0F);
        EnumFacing side = hit.sideHit;
        double spreadX = look.z;
        double spreadZ = -look.x;
        if (side.getAxis() == EnumFacing.Axis.Z) {
            spreadX = -side.getFrontOffsetZ();
            spreadZ = 0.1D * side.getFrontOffsetZ();
        } else if (side.getAxis() == EnumFacing.Axis.X) {
            spreadX = 0.1D * side.getFrontOffsetX();
            spreadZ = side.getFrontOffsetX();
        }
        EnumHandSide arm = player.getActiveHand() == EnumHand.MAIN_HAND
                ? player.getPrimaryHand() : player.getPrimaryHand().opposite();
        int sign = arm == EnumHandSide.RIGHT ? 1 : -1;
        World world = player.world;
        Vec3d location = hit.hitVec;
        int count = 7 + world.rand.nextInt(5);
        for (int particle = 0; particle < count; particle++) {
            world.spawnParticle(EnumParticleTypes.BLOCK_CRACK,
                    location.x - (side == EnumFacing.WEST ? 1.0E-6D : 0.0D), location.y,
                    location.z - (side == EnumFacing.NORTH ? 1.0E-6D : 0.0D),
                    spreadX * sign * 3.0D * world.rand.nextDouble(), 0.0D,
                    spreadZ * sign * 3.0D * world.rand.nextDouble(), Block.getStateId(state));
        }
    }
}
