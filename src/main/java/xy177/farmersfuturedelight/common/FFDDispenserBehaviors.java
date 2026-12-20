package xy177.farmersfuturedelight.common;

import net.minecraft.block.Block;
import net.minecraft.block.BlockDispenser;
import net.minecraft.block.material.Material;
import net.minecraft.dispenser.BehaviorDefaultDispenseItem;
import net.minecraft.dispenser.BehaviorProjectileDispense;
import net.minecraft.dispenser.IBehaviorDispenseItem;
import net.minecraft.dispenser.IBlockSource;
import net.minecraft.dispenser.IPosition;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.IProjectile;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityDispenser;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EntitySelectors;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import xy177.farmersfuturedelight.api.WaterloggedBlockApi;
import xy177.farmersfuturedelight.common.registry.FFDBlocks;
import xy177.farmersfuturedelight.common.registry.FFDItems;
import xy177.farmersfuturedelight.common.registry.FFDSounds;
import xy177.farmersfuturedelight.common.block.BlockPowderSnow;
import xy177.farmersfuturedelight.common.block.BlockBeehive;
import xy177.farmersfuturedelight.common.block.BlockCampfire;
import xy177.farmersfuturedelight.common.block.BlockMud;
import xy177.farmersfuturedelight.common.entity.EntityColoredEgg;
import xy177.farmersfuturedelight.common.entity.EntityWindCharge;
import xy177.farmersfuturedelight.common.entity.EntityArmadillo;
import xy177.farmersfuturedelight.common.entity.EntitySulfurCube;
import xy177.farmersfuturedelight.common.entity.FFDLeashes;
import xy177.farmersfuturedelight.common.entity.SulfurCubeArchetype;
import xy177.farmersfuturedelight.common.item.ItemAxolotlBucket;
import xy177.farmersfuturedelight.common.item.ItemSulfurCubeBucket;
import xy177.farmersfuturedelight.common.registry.FFDSulfurContent;
import xy177.farmersfuturedelight.common.item.ItemColoredEgg;
import xy177.farmersfuturedelight.common.item.ItemFishBucket;
import xy177.farmersfuturedelight.common.item.ItemFutureBoat;
import xy177.farmersfuturedelight.common.tile.TileEntityBeehive;

public final class FFDDispenserBehaviors {
    private FFDDispenserBehaviors() {
    }

    public static void registerEgg(ItemColoredEgg item) {
        BlockDispenser.DISPENSE_BEHAVIOR_REGISTRY.putObject(item, new BehaviorProjectileDispense() {
            @Override
            protected IProjectile getProjectileEntity(World world, IPosition pos, ItemStack stack) {
                return new EntityColoredEgg(world, pos.getX(), pos.getY(), pos.getZ(), item.variant());
            }
        });
    }

    public static void registerBoats() {
        for (Item item : FFDItems.FUTURE_BOATS) {
            if (!FFDItems.isItemRegistered(item)) continue;
            ItemFutureBoat boat = (ItemFutureBoat) item;
            BlockDispenser.DISPENSE_BEHAVIOR_REGISTRY.putObject(item, new BehaviorDefaultDispenseItem() {
                @Override
                protected ItemStack dispenseStack(IBlockSource source, ItemStack stack) {
                    EnumFacing facing = source.getBlockState().getValue(BlockDispenser.FACING);
                    BlockPos target = source.getBlockPos().offset(facing);
                    World world = source.getWorld();
                    double lift;
                    if (WaterloggedBlockApi.getFluidState(world, target).getMaterial() == Material.WATER) {
                        lift = 1.0D;
                    } else if (world.isAirBlock(target)
                            && WaterloggedBlockApi.getFluidState(world, target.down()).getMaterial() == Material.WATER) {
                        lift = 0.0D;
                    } else {
                        return super.dispenseStack(source, stack);
                    }
                    double x = source.getX() + facing.getFrontOffsetX() * 1.25D;
                    double y = source.getY() + facing.getFrontOffsetY() * 1.125D + lift;
                    double z = source.getZ() + facing.getFrontOffsetZ() * 1.25D;
                    if (world.spawnEntity(boat.createBoat(world, stack, x, y, z, facing.getHorizontalAngle()))) {
                        stack.shrink(1);
                    }
                    return stack;
                }
            });
        }
    }

    public static void register() {
        registerStriderSaddle();
        registerMountEquipment();
        for (Item harness : FFDItems.HARNESSES) registerGhastHarness(harness);
        registerUnderwaterBonemeal();
        registerWaterBottles();
        registerMudConversion();
        registerShearing();
        registerArmadilloBrush();
        if (FFDItems.isCopperEnabled()) {
            registerCopperGolemPumpkin(Blocks.PUMPKIN);
            registerCopperGolemPumpkin(Blocks.LIT_PUMPKIN);
        }
        registerFireworks();
        registerCampfireIgnition();
        registerRespawnAnchorCharge();
        registerBoats();
        registerEgg(FFDItems.BLUE_EGG);
        registerEgg(FFDItems.BROWN_EGG);
        BlockDispenser.DISPENSE_BEHAVIOR_REGISTRY.putObject(FFDItems.WIND_CHARGE, new IBehaviorDispenseItem() {
            @Override
            public ItemStack dispense(IBlockSource source, ItemStack stack) {
                EnumFacing facing = source.getBlockState().getValue(BlockDispenser.FACING);
                IPosition pos = BlockDispenser.getDispensePosition(source);
                World world = source.getWorld();
                EntityWindCharge charge = new EntityWindCharge(world);
                charge.setPosition(pos.getX(), pos.getY(), pos.getZ());
                charge.dispense(facing);
                if (world.spawnEntity(charge)) stack.shrink(1);
                world.playSound(null, source.getBlockPos(), FFDSounds.WIND_CHARGE_THROW, SoundCategory.BLOCKS,
                        0.5F, 0.33333334F + world.rand.nextFloat() / 6.0F);
                world.playEvent(2000, source.getBlockPos(), facing.getFrontOffsetX() + 1 + (facing.getFrontOffsetZ() + 1) * 3);
                return stack;
            }
        });
        BlockDispenser.DISPENSE_BEHAVIOR_REGISTRY.putObject(FFDItems.ICE_BALL, new BehaviorProjectileDispense() {
            @Override
            protected IProjectile getProjectileEntity(World world, IPosition pos, ItemStack stack) {
                return new xy177.farmersfuturedelight.common.entity.EntityIceBall(
                        world, pos.getX(), pos.getY(), pos.getZ());
            }
        });
        registerSulfurCube();
        for (Item item : ForgeRegistries.ITEMS) {
            if (item instanceof ItemFishBucket) {
                registerFishBucket((ItemFishBucket) item);
            }
        }
        if (FFDItems.isBlockRegistered(FFDBlocks.BEE_NEST)
                || FFDItems.isBlockRegistered(FFDBlocks.BEEHIVE)) {
            registerBeehiveHarvest(Items.SHEARS, true);
            registerBeehiveHarvest(Items.GLASS_BOTTLE, false);
        }
        if (FFDItems.isItemRegistered(FFDItems.AXOLOTL_BUCKET)) {
            BlockDispenser.DISPENSE_BEHAVIOR_REGISTRY.putObject(FFDItems.AXOLOTL_BUCKET,
                    new BehaviorDefaultDispenseItem() {
                        @Override
                        protected ItemStack dispenseStack(IBlockSource source, ItemStack stack) {
                            EnumFacing facing = source.getBlockState().getValue(BlockDispenser.FACING);
                            BlockPos target = source.getBlockPos().offset(facing);
                            World world = source.getWorld();
                            ItemStack entityData = stack.copy();
                            if (!((ItemAxolotlBucket) FFDItems.AXOLOTL_BUCKET)
                                    .tryPlaceContainedLiquid(null, world, target)) {
                                return super.dispenseStack(source, stack);
                            }
                            if (!world.isRemote) {
                                ItemAxolotlBucket.spawnAxolotl(world, target, entityData);
                            }
                            stack.shrink(1);
                            return stack.isEmpty() ? new ItemStack(Items.BUCKET) : stack;
                        }
                    });
        }

        final Block powderSnow = FFDItems.effectiveBlock(FFDBlocks.POWDER_SNOW);
        final ItemStack powderSnowBucket = FFDItems.effectiveStack(FFDItems.POWDER_SNOW_BUCKET);
        if (powderSnow == null || powderSnowBucket.isEmpty()) {
            return;
        }
        if (FFDItems.isItemRegistered(FFDItems.POWDER_SNOW_BUCKET)) {
            BlockDispenser.DISPENSE_BEHAVIOR_REGISTRY.putObject(FFDItems.POWDER_SNOW_BUCKET,
                    new BehaviorDefaultDispenseItem() {
                        @Override
                        protected ItemStack dispenseStack(IBlockSource source, ItemStack stack) {
                            EnumFacing facing = source.getBlockState().getValue(BlockDispenser.FACING);
                            BlockPos target = source.getBlockPos().offset(facing);
                            World world = source.getWorld();
                            if (!world.mayPlace(powderSnow, target, true, facing, null)) {
                                return super.dispenseStack(source, stack);
                            }
                            world.setBlockState(target, powderSnow.getDefaultState(), 3);
                            world.playSound(null, target, FFDSounds.BUCKET_EMPTY_POWDER_SNOW,
                                    SoundCategory.BLOCKS, 1.0F, 1.0F);
                            stack.shrink(1);
                            return stack.isEmpty() ? new ItemStack(Items.BUCKET) : stack;
                        }
                    });
        }

        final IBehaviorDispenseItem previousBucketBehavior =
                BlockDispenser.DISPENSE_BEHAVIOR_REGISTRY.getObject(Items.BUCKET);
        BlockDispenser.DISPENSE_BEHAVIOR_REGISTRY.putObject(Items.BUCKET,
                new IBehaviorDispenseItem() {
                    private final BehaviorDefaultDispenseItem fallback =
                            new BehaviorDefaultDispenseItem();

                    @Override
                    public ItemStack dispense(IBlockSource source, ItemStack stack) {
                        EnumFacing facing = source.getBlockState().getValue(BlockDispenser.FACING);
                        BlockPos target = source.getBlockPos().offset(facing);
                        World world = source.getWorld();
                        if (world.getBlockState(target).getBlock() != powderSnow) {
                            return previousBucketBehavior.dispense(source, stack);
                        }

                        if (!BlockPowderSnow.destroyPowderSnow(world, target, powderSnow)) {
                            return previousBucketBehavior.dispense(source, stack);
                        }
                        world.playSound(null, target, FFDSounds.BUCKET_FILL_POWDER_SNOW,
                                SoundCategory.BLOCKS, 1.0F, 1.0F);
                        world.playEvent(1000, source.getBlockPos(), 0);
                        world.playEvent(2000, source.getBlockPos(), particleData(facing));
                        stack.shrink(1);
                        ItemStack filled = powderSnowBucket.copy();
                        if (stack.isEmpty()) {
                            return filled;
                        }
                        if (((TileEntityDispenser) source.getBlockTileEntity())
                                .addItemStack(filled) < 0) {
                            fallback.dispense(source, filled);
                        }
                        return stack;
                    }
                });
    }

    public static void registerCopperGolemPumpkin(net.minecraft.block.Block block) {
        Item item = Item.getItemFromBlock(block);
        IBehaviorDispenseItem original = BlockDispenser.DISPENSE_BEHAVIOR_REGISTRY.getObject(item);
        BlockDispenser.DISPENSE_BEHAVIOR_REGISTRY.putObject(item, (source, stack) -> {
            World world = source.getWorld();
            EnumFacing facing = source.getBlockState().getValue(BlockDispenser.FACING);
            BlockPos pos = source.getBlockPos().offset(facing);
            EnumFacing horizontal = facing.getAxis().isHorizontal() ? facing.getOpposite() : EnumFacing.NORTH;
            if (world.isAirBlock(pos)
                    && xy177.farmersfuturedelight.common.entity.EntityCopperGolem.trySummon(world, pos,
                    block.getDefaultState().withProperty(net.minecraft.block.BlockPumpkin.FACING, horizontal))) {
                stack.shrink(1);
                world.playEvent(1000, source.getBlockPos(), 0);
                return stack;
            }
            return original.dispense(source, stack);
        });
    }

    public static void registerArmadilloBrush() {
        BlockDispenser.DISPENSE_BEHAVIOR_REGISTRY.putObject(FFDItems.BRUSH, new BehaviorDefaultDispenseItem() {
            @Override
            protected ItemStack dispenseStack(IBlockSource source, ItemStack stack) {
                BlockPos pos = source.getBlockPos().offset(source.getBlockState().getValue(BlockDispenser.FACING));
                for (EntityArmadillo armadillo : source.getWorld().getEntitiesWithinAABB(EntityArmadillo.class,
                        new net.minecraft.util.math.AxisAlignedBB(pos))) {
                    if (armadillo.isEntityAlive() && armadillo.brush(null)) {
                        if (stack.attemptDamageItem(16, source.getWorld().rand, null)) stack.shrink(1);
                        break;
                    }
                }
                return stack;
            }
        });
    }

    public static void registerCampfireIgnition() {
        final IBehaviorDispenseItem previous =
                BlockDispenser.DISPENSE_BEHAVIOR_REGISTRY.getObject(Items.FLINT_AND_STEEL);
        BlockDispenser.DISPENSE_BEHAVIOR_REGISTRY.putObject(Items.FLINT_AND_STEEL, (source, stack) -> {
            EnumFacing facing = source.getBlockState().getValue(BlockDispenser.FACING);
            BlockPos target = source.getBlockPos().offset(facing);
            World world = source.getWorld();
            net.minecraft.block.state.IBlockState state = world.getBlockState(target);
            if (!(state.getBlock() instanceof BlockCampfire) || state.getValue(BlockCampfire.LIT)
                    || BlockCampfire.hasContainedFluid(world, target)) return previous.dispense(source, stack);
            world.setBlockState(target, state.withProperty(BlockCampfire.LIT, true), 11);
            if (stack.attemptDamageItem(1, world.rand, null)) stack.setCount(0);
            world.playEvent(1000, source.getBlockPos(), 0);
            world.playEvent(2000, source.getBlockPos(), particleData(facing));
            return stack;
        });
    }

    public static void registerRespawnAnchorCharge() {
        final Item glowstone = Item.getItemFromBlock(net.minecraft.init.Blocks.GLOWSTONE);
        final IBehaviorDispenseItem previous =
                BlockDispenser.DISPENSE_BEHAVIOR_REGISTRY.getObject(glowstone);
        BlockDispenser.DISPENSE_BEHAVIOR_REGISTRY.putObject(glowstone, (source, stack) -> {
            EnumFacing facing = source.getBlockState().getValue(BlockDispenser.FACING);
            BlockPos target = source.getBlockPos().offset(facing);
            World world = source.getWorld();
            if (!FFDItems.isBlockRegistered(FFDBlocks.RESPAWN_ANCHOR)
                    || world.getBlockState(target).getBlock() != FFDBlocks.RESPAWN_ANCHOR) {
                return previous.dispense(source, stack);
            }
            net.minecraft.block.state.IBlockState state = world.getBlockState(target);
            int charge = state.getValue(
                    xy177.farmersfuturedelight.common.block.BlockRespawnAnchor.CHARGE);
            if (charge >= 4) {
                world.playEvent(1001, source.getBlockPos(), 0);
                world.playEvent(2000, source.getBlockPos(), particleData(facing));
                return stack;
            }
            world.setBlockState(target, state.withProperty(
                    xy177.farmersfuturedelight.common.block.BlockRespawnAnchor.CHARGE,
                    charge + 1), 3);
            stack.shrink(1);
            world.playSound(null, target, FFDSounds.RESPAWN_ANCHOR_CHARGE,
                    SoundCategory.BLOCKS, 1.0F, 1.0F);
            world.playEvent(1000, source.getBlockPos(), 0);
            world.playEvent(2000, source.getBlockPos(), particleData(facing));
            return stack;
        });
    }

    public static void registerFireworks() {
        BlockDispenser.DISPENSE_BEHAVIOR_REGISTRY.putObject(Items.FIREWORKS,
                new BehaviorDefaultDispenseItem() {
                    @Override
                    protected ItemStack dispenseStack(IBlockSource source, ItemStack stack) {
                        EnumFacing facing = source.getBlockState().getValue(BlockDispenser.FACING);
                        World world = source.getWorld();
                        ItemStack projectile = stack.copy();
                        projectile.setCount(1);
                        net.minecraft.entity.item.EntityFireworkRocket rocket =
                                new net.minecraft.entity.item.EntityFireworkRocket(world,
                                        source.getX() + facing.getFrontOffsetX() * 0.5000099999997474D,
                                        source.getY() + facing.getFrontOffsetY() * 0.5000099999997474D,
                                        source.getZ() + facing.getFrontOffsetZ() * 0.5000099999997474D,
                                        projectile);
                        xy177.farmersfuturedelight.core.FFDFireworkHooks.setShotAtAngle(rocket, true);
                        double spread = 0.0172275D;
                        rocket.motionX = (facing.getFrontOffsetX()
                                + (world.rand.nextDouble() - world.rand.nextDouble()) * spread) * 0.5D;
                        rocket.motionY = (facing.getFrontOffsetY()
                                + (world.rand.nextDouble() - world.rand.nextDouble()) * spread) * 0.5D;
                        rocket.motionZ = (facing.getFrontOffsetZ()
                                + (world.rand.nextDouble() - world.rand.nextDouble()) * spread) * 0.5D;
                        world.spawnEntity(rocket);
                        stack.shrink(1);
                        return stack;
                    }

                    @Override
                    protected void playDispenseSound(IBlockSource source) {
                        source.getWorld().playEvent(1004, source.getBlockPos(), 0);
                    }
                });
    }

    public static void registerWaterBottles() {
        final IBehaviorDispenseItem previous =
                BlockDispenser.DISPENSE_BEHAVIOR_REGISTRY.getObject(Items.GLASS_BOTTLE);
        BlockDispenser.DISPENSE_BEHAVIOR_REGISTRY.putObject(Items.GLASS_BOTTLE, (source, stack) -> {
            EnumFacing facing = source.getBlockState().getValue(BlockDispenser.FACING);
            BlockPos target = source.getBlockPos().offset(facing);
            net.minecraft.block.state.IBlockState fluid =
                    xy177.farmersfuturedelight.api.WaterloggedBlockApi
                            .getFluidState(source.getWorld(), target);
            if (fluid.getMaterial() != net.minecraft.block.material.Material.WATER) {
                if (previous.getClass() == BehaviorDefaultDispenseItem.class) {
                    BehaviorDefaultDispenseItem.doDispense(source.getWorld(), stack.splitStack(1),
                            6, facing, BlockDispenser.getDispensePosition(source));
                    source.getWorld().playEvent(1001, source.getBlockPos(), 0);
                    source.getWorld().playEvent(2000, source.getBlockPos(), particleData(facing));
                    return stack;
                }
                return previous.dispense(source, stack);
            }
            ItemStack filled = net.minecraft.potion.PotionUtils.addPotionToItemStack(
                    new ItemStack(Items.POTIONITEM), net.minecraft.init.PotionTypes.WATER);
            source.getWorld().playEvent(1000, source.getBlockPos(), 0);
            source.getWorld().playEvent(2000, source.getBlockPos(), particleData(facing));
            return consumeWithRemainder(source, stack, filled);
        });
    }

    public static void registerMudConversion() {
        final IBehaviorDispenseItem previous = BlockDispenser.DISPENSE_BEHAVIOR_REGISTRY.getObject(Items.POTIONITEM);
        BlockDispenser.DISPENSE_BEHAVIOR_REGISTRY.putObject(Items.POTIONITEM, (source, stack) -> {
            EnumFacing facing = source.getBlockState().getValue(BlockDispenser.FACING);
            if (!BlockMud.moisten(source.getWorld(), source.getBlockPos().offset(facing), stack)) {
                return previous.dispense(source, stack);
            }
            source.getWorld().playEvent(1000, source.getBlockPos(), 0);
            source.getWorld().playEvent(2000, source.getBlockPos(), particleData(facing));
            return consumeWithRemainder(source, stack, new ItemStack(Items.GLASS_BOTTLE));
        });
    }

    public static void registerSulfurCube() {
        BlockDispenser.DISPENSE_BEHAVIOR_REGISTRY.putObject(FFDSulfurContent.SULFUR_CUBE_BUCKET,
                new BehaviorDefaultDispenseItem() {
                    @Override
                    protected ItemStack dispenseStack(IBlockSource source, ItemStack stack) {
                        EnumFacing facing = source.getBlockState().getValue(BlockDispenser.FACING);
                        BlockPos target = source.getBlockPos().offset(facing);
                        if (ItemSulfurCubeBucket.release(source.getWorld(), target, stack)) {
                            return consumeWithRemainder(source, stack, new ItemStack(Items.BUCKET));
                        }
                        return super.dispenseStack(source, stack);
                    }
                });
        for (Item item : SulfurCubeArchetype.dispenserItems()) {
            IBehaviorDispenseItem previous = BlockDispenser.DISPENSE_BEHAVIOR_REGISTRY.getObject(item);
            BlockDispenser.DISPENSE_BEHAVIOR_REGISTRY.putObject(item, (source, stack) -> {
                EnumFacing facing = source.getBlockState().getValue(BlockDispenser.FACING);
                BlockPos target = source.getBlockPos().offset(facing);
                World world = source.getWorld();
                for (EntitySulfurCube cube : world.getEntitiesWithinAABB(EntitySulfurCube.class,
                        new net.minecraft.util.math.AxisAlignedBB(target))) {
                    if (!cube.hasContent() && cube.absorb(stack)) {
                        stack.shrink(1);
                        world.playEvent(1000, source.getBlockPos(), 0);
                        world.playEvent(2000, source.getBlockPos(), particleData(facing));
                        return stack;
                    }
                }
                return previous.dispense(source, stack);
            });
        }
    }

    public static void registerShearing() {
        final IBehaviorDispenseItem previous =
                BlockDispenser.DISPENSE_BEHAVIOR_REGISTRY.getObject(Items.SHEARS);
        BlockDispenser.DISPENSE_BEHAVIOR_REGISTRY.putObject(Items.SHEARS, (source, stack) -> {
            EnumFacing facing = source.getBlockState().getValue(BlockDispenser.FACING);
            BlockPos target = source.getBlockPos().offset(facing);
            World world = source.getWorld();
            for (Entity entity : world.getEntitiesWithinAABB(Entity.class,
                    new net.minecraft.util.math.AxisAlignedBB(target), EntitySelectors.NOT_SPECTATING)) {
                if (!FFDLeashes.cutConnections(entity, SoundCategory.BLOCKS)) {
                    if (!(entity instanceof EntityLivingBase) || !entity.isEntityAlive()
                            || !(entity instanceof net.minecraftforge.common.IShearable)) continue;
                    net.minecraftforge.common.IShearable shearable = (net.minecraftforge.common.IShearable) entity;
                    if (!shearable.isShearable(stack, world, target)) continue;
                    for (ItemStack drop : shearable.onSheared(stack, world, target,
                            net.minecraft.enchantment.EnchantmentHelper.getEnchantmentLevel(
                                    net.minecraft.init.Enchantments.FORTUNE, stack))) {
                        entity.entityDropItem(drop, 1.0F);
                    }
                }
                damageDispensedShears(stack, world);
                world.playEvent(1000, source.getBlockPos(), 0);
                world.playEvent(2000, source.getBlockPos(), particleData(facing));
                return stack;
            }
            if (previous.getClass() != BehaviorDefaultDispenseItem.class) {
                return previous.dispense(source, stack);
            }
            world.playEvent(1001, source.getBlockPos(), 0);
            world.playEvent(2000, source.getBlockPos(), particleData(facing));
            return stack;
        });
    }

    public static void registerUnderwaterBonemeal() {
        IBehaviorDispenseItem previous = BlockDispenser.DISPENSE_BEHAVIOR_REGISTRY.getObject(Items.DYE);
        BlockDispenser.DISPENSE_BEHAVIOR_REGISTRY.putObject(Items.DYE, (source, stack) -> {
            EnumFacing facing = source.getBlockState().getValue(BlockDispenser.FACING);
            BlockPos target = source.getBlockPos().offset(facing);
            World world = source.getWorld();
            if (stack.getMetadata() != 15 || !FFDUnderwaterBonemeal.grow(stack, world, target, null)) {
                return previous.dispense(source, stack);
            }
            world.playEvent(2005, target, 0);
            world.playSound(null, target, FFDSounds.BONE_MEAL_USE,
                    SoundCategory.BLOCKS, 1.0F, 1.0F);
            world.playEvent(1000, source.getBlockPos(), 0);
            world.playEvent(2000, source.getBlockPos(), particleData(facing));
            return stack;
        });
    }

    public static void registerFishBucket(final ItemFishBucket bucket) {
        BlockDispenser.DISPENSE_BEHAVIOR_REGISTRY.putObject(bucket,
                new BehaviorDefaultDispenseItem() {
                    @Override
                    protected ItemStack dispenseStack(IBlockSource source, ItemStack stack) {
                        EnumFacing facing = source.getBlockState().getValue(BlockDispenser.FACING);
                        BlockPos target = source.getBlockPos().offset(facing);
                        World world = source.getWorld();
                        ItemStack entityData = stack.copy();
                        if (!bucket.tryPlaceContainedLiquid(null, world, target)) {
                            return super.dispenseStack(source, stack);
                        }
                        if (!world.isRemote) {
                            bucket.spawnFish(world, target, entityData);
                        }
                        return consumeWithRemainder(source, stack, new ItemStack(Items.BUCKET));
                    }
                });
    }

    public static void registerBeehiveHarvest(Item item, final boolean shears) {
        final IBehaviorDispenseItem previous = BlockDispenser.DISPENSE_BEHAVIOR_REGISTRY.getObject(item);
        BlockDispenser.DISPENSE_BEHAVIOR_REGISTRY.putObject(item,
                new IBehaviorDispenseItem() {
                    @Override
                    public ItemStack dispense(IBlockSource source, ItemStack stack) {
                        EnumFacing facing = source.getBlockState().getValue(BlockDispenser.FACING);
                        BlockPos target = source.getBlockPos().offset(facing);
                        World world = source.getWorld();
                        TileEntity tile = world.getTileEntity(target);
                        if (!(world.getBlockState(target).getBlock() instanceof BlockBeehive)
                                || !(tile instanceof TileEntityBeehive)) {
                            return previous.dispense(source, stack);
                        }
                        TileEntityBeehive hive = (TileEntityBeehive) tile;
                        ItemStack harvested = FFDItems.effectiveStack(
                                shears ? FFDItems.HONEYCOMB : FFDItems.HONEY_BOTTLE);
                        boolean success = hive.getHoneyLevel() >= TileEntityBeehive.MAX_HONEY_LEVEL
                                && !harvested.isEmpty();
                        if (!success && !shears) {
                            return previous.dispense(source, stack);
                        }
                        if (success) {
                            hive.setHoneyLevel(0);
                            hive.releaseAll(TileEntityBeehive.ReleaseStatus.BEE_RELEASED, null);
                            if (shears) {
                                world.playSound(null, target, FFDSounds.BEEHIVE_SHEAR,
                                        SoundCategory.BLOCKS, 1.0F, 1.0F);
                                for (int count = 0; count < 3; count++) {
                                    Block.spawnAsEntity(world, target, harvested.copy());
                                }
                                damageDispensedShears(stack, world);
                            } else {
                                stack = consumeWithRemainder(source, stack, harvested);
                            }
                        }
                        world.playEvent(success ? 1000 : 1001, source.getBlockPos(), 0);
                        world.playEvent(2000, source.getBlockPos(), particleData(facing));
                        return stack;
                    }
                });
    }

    public static void damageDispensedShears(ItemStack stack, World world) {
        if (stack.attemptDamageItem(1, world.rand, null)
                || stack.getItemDamage() >= stack.getMaxDamage()) {
            stack.shrink(1);
            stack.setItemDamage(0);
        }
    }

    public static ItemStack consumeWithRemainder(IBlockSource source, ItemStack stack,
                                                   ItemStack remainder) {
        stack.shrink(1);
        if (stack.isEmpty()) {
            return remainder;
        }
        if (((TileEntityDispenser) source.getBlockTileEntity()).addItemStack(remainder) < 0) {
            BehaviorDefaultDispenseItem.doDispense(source.getWorld(), remainder, 6,
                    source.getBlockState().getValue(BlockDispenser.FACING),
                    BlockDispenser.getDispensePosition(source));
        }
        return stack;
    }

    public static void registerStriderSaddle() {
        final IBehaviorDispenseItem previous = BlockDispenser.DISPENSE_BEHAVIOR_REGISTRY.getObject(Items.SADDLE);
        BlockDispenser.DISPENSE_BEHAVIOR_REGISTRY.putObject(Items.SADDLE, (source, stack) -> {
            EnumFacing facing = source.getBlockState().getValue(BlockDispenser.FACING);
            BlockPos target = source.getBlockPos().offset(facing);
            for (xy177.farmersfuturedelight.common.entity.EntityStrider strider : source.getWorld().getEntitiesWithinAABB(
                    xy177.farmersfuturedelight.common.entity.EntityStrider.class,
                    new net.minecraft.util.math.AxisAlignedBB(target),
                    entity -> entity.isEntityAlive() && !entity.isChild() && !entity.isSaddled())) {
                strider.equipSaddle(stack);
                stack.shrink(1);
                source.getWorld().playEvent(1000, source.getBlockPos(), 0);
                source.getWorld().playEvent(2000, source.getBlockPos(), particleData(facing));
                return stack;
            }
            for (net.minecraft.entity.passive.EntityPig pig : source.getWorld().getEntitiesWithinAABB(
                    net.minecraft.entity.passive.EntityPig.class, new net.minecraft.util.math.AxisAlignedBB(target),
                    entity -> entity.isEntityAlive() && !entity.isChild() && !entity.getSaddled())) {
                xy177.farmersfuturedelight.common.entity.FFDSpringAnimals.setPigSaddle(pig, true, stack);
                pig.playSound(net.minecraft.init.SoundEvents.ENTITY_PIG_SADDLE, 0.5F, 1.0F);
                stack.shrink(1);
                dispenseFeedback(source, facing);
                return stack;
            }
            for (net.minecraft.entity.passive.AbstractHorse horse : source.getWorld().getEntitiesWithinAABB(
                    net.minecraft.entity.passive.AbstractHorse.class, new net.minecraft.util.math.AxisAlignedBB(target),
                    entity -> entity.isEntityAlive() && entity.isTame() && !entity.isChild()
                            && entity.canBeSaddled() && !entity.isHorseSaddled())) {
                if (horse.replaceItemInInventory(400, copyOne(stack))) {
                    stack.shrink(1);
                    dispenseFeedback(source, facing);
                    return stack;
                }
            }
            return previous.dispense(source, stack);
        });
    }

    public static ItemStack copyOne(ItemStack stack) {
        ItemStack copy = stack.copy();
        copy.setCount(1);
        return copy;
    }

    public static void dispenseFeedback(IBlockSource source, EnumFacing facing) {
        source.getWorld().playEvent(1000, source.getBlockPos(), 0);
        source.getWorld().playEvent(2000, source.getBlockPos(), particleData(facing));
    }

    public static void registerMountEquipment() {
        for (Item item : net.minecraftforge.fml.common.registry.ForgeRegistries.ITEMS) {
            if (item == Item.getItemFromBlock(net.minecraft.init.Blocks.CARPET)
                    || item == Item.getItemFromBlock(net.minecraft.init.Blocks.CHEST)
                    || item == Item.getItemFromBlock(net.minecraft.init.Blocks.TRAPPED_CHEST)
                    || item.getHorseArmorType(new ItemStack(item)) != net.minecraft.entity.passive.HorseArmorType.NONE) {
                registerMountItem(item);
            }
        }
    }

    public static void registerGhastHarness(Item item) {
        IBehaviorDispenseItem previous = BlockDispenser.DISPENSE_BEHAVIOR_REGISTRY.getObject(item);
        BlockDispenser.DISPENSE_BEHAVIOR_REGISTRY.putObject(item, (source, stack) -> {
            EnumFacing facing = source.getBlockState().getValue(BlockDispenser.FACING);
            BlockPos target = source.getBlockPos().offset(facing);
            for (xy177.farmersfuturedelight.common.entity.EntityHappyGhast ghast : source.getWorld().getEntitiesWithinAABB(
                    xy177.farmersfuturedelight.common.entity.EntityHappyGhast.class,
                    new net.minecraft.util.math.AxisAlignedBB(target))) {
                if (ghast.tryEquipHarness(stack)) {
                    stack.shrink(1);
                    dispenseFeedback(source, facing);
                    return stack;
                }
            }
            return previous.dispense(source, stack);
        });
    }

    public static void registerMountItem(Item item) {
        IBehaviorDispenseItem previous = BlockDispenser.DISPENSE_BEHAVIOR_REGISTRY.getObject(item);
        BlockDispenser.DISPENSE_BEHAVIOR_REGISTRY.putObject(item, (source, stack) -> {
            EnumFacing facing = source.getBlockState().getValue(BlockDispenser.FACING);
            BlockPos target = source.getBlockPos().offset(facing);
            for (net.minecraft.entity.passive.AbstractHorse horse : source.getWorld().getEntitiesWithinAABB(
                    net.minecraft.entity.passive.AbstractHorse.class, new net.minecraft.util.math.AxisAlignedBB(target),
                    entity -> entity.isEntityAlive() && entity.isTame() && !entity.isChild())) {
                boolean chest = item == Item.getItemFromBlock(net.minecraft.init.Blocks.CHEST)
                        || item == Item.getItemFromBlock(net.minecraft.init.Blocks.TRAPPED_CHEST);
                if (chest) {
                    if (!(horse instanceof net.minecraft.entity.passive.AbstractChestHorse)
                            || ((net.minecraft.entity.passive.AbstractChestHorse) horse).hasChest()) continue;
                    if (!horse.replaceItemInInventory(499, copyOne(stack))) continue;
                    horse.playSound(horse instanceof net.minecraft.entity.passive.EntityLlama
                            ? net.minecraft.init.SoundEvents.ENTITY_LLAMA_CHEST
                            : horse instanceof net.minecraft.entity.passive.EntityMule
                            ? net.minecraft.init.SoundEvents.ENTITY_MULE_CHEST
                            : net.minecraft.init.SoundEvents.ENTITY_DONKEY_CHEST, 1.0F, 1.0F);
                } else {
                    net.minecraft.inventory.IInventory inventory = net.minecraftforge.fml.common.ObfuscationReflectionHelper
                            .getPrivateValue(net.minecraft.entity.passive.AbstractHorse.class, horse, "field_110296_bG");
                    if (inventory.getSizeInventory() < 2 || !inventory.getStackInSlot(1).isEmpty()
                            || !horse.isArmor(stack) || !horse.replaceItemInInventory(401, copyOne(stack))) continue;
                }
                stack.shrink(1);
                dispenseFeedback(source, facing);
                return stack;
            }
            return previous.dispense(source, stack);
        });
    }

    public static int particleData(EnumFacing facing) {
        return facing.getFrontOffsetX() + 1 + (facing.getFrontOffsetZ() + 1) * 3;
    }
}
