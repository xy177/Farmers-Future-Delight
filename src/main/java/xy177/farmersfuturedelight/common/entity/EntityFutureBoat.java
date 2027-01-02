package xy177.farmersfuturedelight.common.entity;

import net.minecraft.block.state.IBlockState;
import net.minecraft.block.material.Material;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.MathHelper;
import xy177.farmersfuturedelight.api.WaterloggedBlockApi;
import net.minecraft.entity.item.EntityBoat;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;
import xy177.farmersfuturedelight.FarmerFutureDelight;

public class EntityFutureBoat extends EntityBoat {
    private static final DataParameter<Integer> WOOD = EntityDataManager.createKey(EntityFutureBoat.class, DataSerializers.VARINT);

    public EntityFutureBoat(World world) {
        super(world);
    }

    @Override
    protected void entityInit() {
        super.entityInit();
        dataManager.register(WOOD, defaultWood().ordinal());
    }

    protected Wood defaultWood() {
        return Wood.MANGROVE;
    }

    public Wood getWood() {
        int index = dataManager.get(WOOD);
        return index >= 0 && index < Wood.COUNT ? Wood.byOrdinal(index) : defaultWood();
    }

    public void setWood(Wood wood) {
        dataManager.set(WOOD, wood.ordinal());
        setBoatType(Type.getTypeFromString(wood.name));
    }

    public boolean hasChest() {
        return false;
    }

    @Override
    public Item getItemBoat() {
        Item item = getWood().item(hasChest());
        return item == null ? super.getItemBoat() : item;
    }

    @Override
    public ITextComponent getDisplayName() {
        return hasCustomName() ? super.getDisplayName()
                : new TextComponentTranslation(new ItemStack(getItemBoat()).getUnlocalizedName() + ".name");
    }

    @Override
    public ItemStack getPickedResult(RayTraceResult target) {
        return new ItemStack(getItemBoat());
    }

    @Override
    public double getMountedYOffset() {
        return getWood() == Wood.BAMBOO ? height * (8.0D / 9.0D) : height / 3.0D;
    }

    @Override
    public void updatePassenger(Entity passenger) {
        super.updatePassenger(passenger);
        if (isPassenger(passenger) && !isDead) {
            Vec3d offset = hasChest() ? new Vec3d(0.0D, 0.0D, 0.15D).rotateYaw(-rotationYaw * 0.017453292F)
                    : Vec3d.ZERO;
            passenger.setPosition(passenger.posX + offset.x, posY + getMountedYOffset()
                    + FFDRidingAttachments.riderOffset(passenger), passenger.posZ + offset.z);
        }
    }

    public static void updateVanillaPassenger(EntityBoat boat, Entity passenger) {
        if (boat.getClass() == EntityBoat.class && boat.isPassenger(passenger) && !boat.isDead) {
            passenger.setPosition(passenger.posX, boat.posY + boat.height / 3.0F
                    + FFDRidingAttachments.riderOffset(passenger), passenger.posZ);
        }
    }

    public static boolean dismount(EntityLivingBase passenger, Entity vehicle) {
        if (!(vehicle instanceof EntityFutureBoat) && vehicle.getClass() != EntityBoat.class) return false;
        double top = vehicle.getEntityBoundingBox().maxY;
        float yaw = passenger.rotationYaw * 0.017453292F;
        float xDir = -MathHelper.sin(yaw);
        float zDir = MathHelper.cos(yaw);
        double distance = (Math.sqrt(2.0D) * vehicle.width + passenger.width + 1.0E-5D) / 2.0D;
        double scale = distance / Math.max(Math.abs(xDir), Math.abs(zDir));
        double x = vehicle.posX + xDir * scale;
        double z = vehicle.posZ + zDir * scale;
        World world = vehicle.world;
        BlockPos upper = new BlockPos(x, top, z);
        if (WaterloggedBlockApi.getFluidState(world, upper.down()).getMaterial() != Material.WATER) {
            for (BlockPos pos : new BlockPos[]{upper, upper.down()}) {
                AxisAlignedBB floor = world.getBlockState(pos).getCollisionBoundingBox(world, pos);
                double y;
                if (floor != null) {
                    if (floor.maxY >= 1.0D) continue;
                    y = pos.getY() + floor.maxY;
                } else {
                    BlockPos below = pos.down();
                    AxisAlignedBB support = world.getBlockState(below).getCollisionBoundingBox(world, below);
                    if (support == null) continue;
                    y = below.getY() + support.maxY;
                }
                AxisAlignedBB box = passenger.getEntityBoundingBox()
                        .offset(x - passenger.posX, y - passenger.posY, z - passenger.posZ);
                if (world.getCollisionBoxes(passenger, box).isEmpty()) {
                    passenger.setPositionAndUpdate(x, y, z);
                    return true;
                }
            }
        }
        passenger.setPositionAndUpdate(vehicle.posX, top, vehicle.posZ);
        return true;
    }

    @Override
    protected void updateFallState(double height, boolean grounded, IBlockState state, BlockPos pos) {
        fallDistance = 0.0F;
        super.updateFallState(height, grounded, state, pos);
        fallDistance = 0.0F;
    }

    @Override
    protected void writeEntityToNBT(NBTTagCompound compound) {
        super.writeEntityToNBT(compound);
        compound.setString("Wood", getWood().name);
    }

    @Override
    protected void readEntityFromNBT(NBTTagCompound compound) {
        super.readEntityFromNBT(compound);
        String name = compound.getString("Wood");
        for (Wood wood : Wood.VALUES) {
            if (wood.name.equals(name)) {
                setWood(wood);
                return;
            }
        }
        setWood(defaultWood());
    }

    public enum Wood {
        OAK("oak", Items.BOAT), SPRUCE("spruce", Items.SPRUCE_BOAT), BIRCH("birch", Items.BIRCH_BOAT),
        JUNGLE("jungle", Items.JUNGLE_BOAT), ACACIA("acacia", Items.ACACIA_BOAT), DARK_OAK("dark_oak", Items.DARK_OAK_BOAT),
        MANGROVE("mangrove", null), CHERRY("cherry", null), BAMBOO("bamboo", null), PALE_OAK("pale_oak", null), POPLAR("poplar", null);

        private static final Wood[] VALUES = values();
        public static final int COUNT = VALUES.length;
        public final String name;
        public final Item legacyBoat;
        private final ResourceLocation texture;
        private final ResourceLocation chestTexture;

        public static Wood byOrdinal(int ordinal) {
            return VALUES[ordinal];
        }

        Wood(String name, Item legacyBoat) {
            this.name = name;
            this.legacyBoat = legacyBoat;
            this.texture = new ResourceLocation(FarmerFutureDelight.MODID, "textures/entity/boat/" + name + ".png");
            this.chestTexture = new ResourceLocation(FarmerFutureDelight.MODID, "textures/entity/chest_boat/" + name + ".png");
        }

        public ResourceLocation texture(boolean chest) {
            return chest ? chestTexture : texture;
        }

        public String path(boolean chest) {
            return name + (chest ? "_chest" : "") + (this == BAMBOO ? "_raft" : "_boat");
        }

        public Item item(boolean chest) {
            return !chest && legacyBoat != null ? legacyBoat : Item.getByNameOrId(FarmerFutureDelight.MODID + ":" + path(chest));
        }
    }
}
