package xy177.farmersfuturedelight.common.item;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.stats.StatList;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.world.World;
import xy177.farmersfuturedelight.common.entity.EntitySulfurCube;
import xy177.farmersfuturedelight.common.registry.FFDSounds;

public final class ItemSulfurCubeBucket extends Item {
    public ItemSulfurCubeBucket() {
        setMaxStackSize(1);
        setContainerItem(Items.BUCKET);
    }

    @Override
    public ActionResult<ItemStack> onItemRightClick(World world, EntityPlayer player, EnumHand hand) {
        ItemStack bucket = player.getHeldItem(hand);
        RayTraceResult hit = rayTrace(world, player, false);
        if (hit == null || hit.typeOfHit != RayTraceResult.Type.BLOCK) {
            return new ActionResult<>(EnumActionResult.PASS, bucket);
        }
        BlockPos target = hit.getBlockPos().offset(hit.sideHit);
        if (!world.isBlockModifiable(player, hit.getBlockPos()) || !player.canPlayerEdit(target, hit.sideHit, bucket)
                || !world.isRemote && !release(world, target, bucket)) {
            return new ActionResult<>(EnumActionResult.FAIL, bucket);
        }
        player.addStat(StatList.getObjectUseStats(this));
        return new ActionResult<>(EnumActionResult.SUCCESS,
                player.capabilities.isCreativeMode ? bucket : new ItemStack(Items.BUCKET));
    }

    public static boolean release(World world, BlockPos pos, ItemStack bucket) {
        EntitySulfurCube cube = new EntitySulfurCube(world);
        cube.readBucket(bucket);
        cube.setLocationAndAngles(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D,
                world.rand.nextFloat() * 360.0F, 0.0F);
        if (!world.spawnEntity(cube)) return false;
        world.playSound(null, pos, FFDSounds.BUCKET_EMPTY_SULFUR_CUBE, SoundCategory.NEUTRAL, 1.0F, 1.0F);
        return true;
    }
}
