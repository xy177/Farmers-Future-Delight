package xy177.farmersfuturedelight.common.item;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.stats.StatList;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EntitySelectors;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.api.WaterloggedBlockApi;
import xy177.farmersfuturedelight.common.FFDCreativeTab;
import xy177.farmersfuturedelight.common.entity.EntityChestBoat;
import xy177.farmersfuturedelight.common.entity.EntityFutureBoat;
import xy177.farmersfuturedelight.common.entity.EntityFutureBoat.Wood;

public final class ItemFutureBoat extends Item {
    private final Wood wood;
    private final boolean chest;

    private ItemFutureBoat(Wood wood, boolean chest) {
        this.wood = wood;
        this.chest = chest;
        String path = wood.path(chest);
        setRegistryName(FarmerFutureDelight.MODID, path);
        setUnlocalizedName(FarmerFutureDelight.MODID + "." + path);
        setCreativeTab(FFDCreativeTab.INSTANCE);
        setMaxStackSize(1);
    }

    public static ItemFutureBoat[] createItems() {
        List<ItemFutureBoat> items = new ArrayList<>();
        for (int i = 0; i < Wood.COUNT; i++) {
            Wood wood = Wood.byOrdinal(i);
            if (wood.legacyBoat == null) items.add(new ItemFutureBoat(wood, false));
            items.add(new ItemFutureBoat(wood, true));
        }
        return items.toArray(new ItemFutureBoat[0]);
    }

    @Override
    public ActionResult<ItemStack> onItemRightClick(World world, EntityPlayer player, EnumHand hand) {
        ItemStack stack = player.getHeldItem(hand);
        RayTraceResult hit = rayTrace(world, player, true);
        if (hit == null || hit.typeOfHit != RayTraceResult.Type.BLOCK) {
            return new ActionResult<>(EnumActionResult.PASS, stack);
        }
        Vec3d look = player.getLookVec().scale(5.0D);
        Vec3d eyes = player.getPositionEyes(1.0F);
        for (Entity entity : world.getEntitiesInAABBexcluding(player,
                player.getEntityBoundingBox().expand(look.x, look.y, look.z).grow(1.0D),
                other -> EntitySelectors.NOT_SPECTATING.apply(other) && other.canBeCollidedWith())) {
            if (entity.getEntityBoundingBox().grow(entity.getCollisionBorderSize()).contains(eyes)) {
                return new ActionResult<>(EnumActionResult.PASS, stack);
            }
        }

        EntityFutureBoat boat = createBoat(world, stack, hit.hitVec.x, hit.hitVec.y, hit.hitVec.z, player.rotationYaw);
        if (!world.getCollisionBoxes(boat, boat.getEntityBoundingBox().grow(-0.1D)).isEmpty()
                || !world.isRemote && !world.spawnEntity(boat)) {
            return new ActionResult<>(EnumActionResult.FAIL, stack);
        }
        if (!world.isRemote && !player.capabilities.isCreativeMode) stack.shrink(1);
        player.addStat(StatList.getObjectUseStats(this));
        return new ActionResult<>(EnumActionResult.SUCCESS, stack);
    }

    public EntityFutureBoat createBoat(World world, ItemStack stack, double x, double y, double z, float yaw) {
        EntityFutureBoat boat = chest ? new EntityChestBoat(world) : new EntityFutureBoat(world);
        boat.setWood(wood);
        boat.setLocationAndAngles(x, y, z, yaw, 0.0F);
        if (stack.hasDisplayName()) boat.setCustomNameTag(stack.getDisplayName());
        return boat;
    }
}
