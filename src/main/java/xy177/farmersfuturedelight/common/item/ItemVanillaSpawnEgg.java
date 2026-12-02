package xy177.farmersfuturedelight.common.item;

import javax.annotation.Nullable;
import net.minecraft.block.Block;
import net.minecraft.block.BlockLiquid;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityList;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemMonsterPlacer;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityMobSpawner;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.NonNullList;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.text.translation.I18n;
import net.minecraft.world.World;
import net.minecraftforge.event.ForgeEventFactory;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.FFDCreativeTab;

public final class ItemVanillaSpawnEgg extends ItemMonsterPlacer {
    private final ResourceLocation entityType;

    public ItemVanillaSpawnEgg(String name, String legacyEntity, boolean inCreativeInventory) {
        entityType = new ResourceLocation("minecraft", legacyEntity);
        String path = name + "_spawn_egg";
        setRegistryName(FarmerFutureDelight.MODID, path);
        setUnlocalizedName(FarmerFutureDelight.MODID + "." + path);
        setCreativeTab(inCreativeInventory ? FFDCreativeTab.INSTANCE : null);
    }

    @Override
    public void getSubItems(CreativeTabs tab, NonNullList<ItemStack> items) {
        if (isInCreativeTab(tab)) items.add(new ItemStack(this));
    }

    @Override
    public String getItemStackDisplayName(ItemStack stack) {
        return I18n.translateToLocal(getUnlocalizedNameInefficiently(stack) + ".name");
    }

    @Override
    public EnumActionResult onItemUse(EntityPlayer player, World world, BlockPos pos, EnumHand hand,
                                      EnumFacing face, float hitX, float hitY, float hitZ) {
        ItemStack stack = player.getHeldItem(hand);
        IBlockState state = world.getBlockState(pos);
        boolean offset = state.getCollisionBoundingBox(world, pos) != Block.NULL_AABB;
        BlockPos target = offset ? pos.offset(face) : pos;
        if (!world.isBlockModifiable(player, pos) || !player.canPlayerEdit(target, face, stack)) {
            return EnumActionResult.FAIL;
        }
        if (world.isRemote) return EnumActionResult.SUCCESS;
        TileEntity tile = world.getTileEntity(pos);
        if (tile instanceof TileEntityMobSpawner) {
            ((TileEntityMobSpawner) tile).getSpawnerBaseLogic().setEntityId(entityType);
            tile.markDirty();
            world.notifyBlockUpdate(pos, state, state, 3);
        } else if (!spawn(world, player, stack, target, offset && face == EnumFacing.UP)) {
            return EnumActionResult.FAIL;
        }
        if (!player.capabilities.isCreativeMode) stack.shrink(1);
        return EnumActionResult.SUCCESS;
    }

    @Override
    public ActionResult<ItemStack> onItemRightClick(World world, EntityPlayer player, EnumHand hand) {
        ItemStack stack = player.getHeldItem(hand);
        RayTraceResult hit = rayTrace(world, player, true);
        if (hit == null || hit.typeOfHit != RayTraceResult.Type.BLOCK
                || !(world.getBlockState(hit.getBlockPos()).getBlock() instanceof BlockLiquid)) {
            return new ActionResult<>(EnumActionResult.PASS, stack);
        }
        BlockPos pos = hit.getBlockPos();
        if (!world.isBlockModifiable(player, pos) || !player.canPlayerEdit(pos, hit.sideHit, stack)) {
            return new ActionResult<>(EnumActionResult.FAIL, stack);
        }
        if (!world.isRemote) {
            if (!spawn(world, player, stack, pos, false)) return new ActionResult<>(EnumActionResult.FAIL, stack);
            if (!player.capabilities.isCreativeMode) stack.shrink(1);
            player.addStat(net.minecraft.stats.StatList.getObjectUseStats(this));
        }
        return new ActionResult<>(EnumActionResult.SUCCESS, stack);
    }

    public boolean spawn(World world, @Nullable EntityPlayer player, ItemStack stack, BlockPos pos, boolean adjustHeight) {
        Entity created = EntityList.createEntityByIDFromName(entityType, world);
        if (!(created instanceof EntityLiving)) return false;
        EntityLiving entity = (EntityLiving) created;
        double x = pos.getX() + 0.5D;
        double y = pos.getY() + (adjustHeight ? getYOffset(world, pos) : 0.0D);
        double z = pos.getZ() + 0.5D;
        float yaw = MathHelper.wrapDegrees(world.rand.nextFloat() * 360.0F);
        entity.setLocationAndAngles(x, y, z, yaw, 0.0F);
        entity.rotationYawHead = yaw;
        entity.renderYawOffset = yaw;
        if (ForgeEventFactory.doSpecialSpawn(entity, world, (float) x, (float) y, (float) z, null)) return false;
        entity.onInitialSpawn(world.getDifficultyForLocation(pos), null);
        if (stack.hasDisplayName()) entity.setCustomNameTag(stack.getDisplayName());
        applyItemEntityDataToEntity(world, player, stack, entity);
        if (!world.spawnEntity(entity)) return false;
        entity.playLivingSound();
        return true;
    }
}
