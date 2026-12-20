package xy177.farmersfuturedelight.core;

import java.util.Random;
import net.minecraft.block.Block;
import net.minecraft.block.BlockDoublePlant;
import net.minecraft.block.SoundType;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.item.EntityMinecart;
import net.minecraft.entity.item.EntityMinecartChest;
import net.minecraft.entity.item.EntityMinecartFurnace;
import net.minecraft.entity.item.EntityMinecartHopper;
import net.minecraft.entity.item.EntityMinecartTNT;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.common.ForgeHooks;
import xy177.farmersfuturedelight.api.WaterloggedBlockApi;
import xy177.farmersfuturedelight.common.block.BlockGlowLichen;
import xy177.farmersfuturedelight.common.block.BlockSculkVein;
import xy177.farmersfuturedelight.common.block.BlockSegmentedPlant;
import xy177.farmersfuturedelight.common.registry.FFDBlocks;

public final class FFDTrailsRules {
    private FFDTrailsRules() {
    }

    public static Item combinedMinecart(EntityMinecart cart) {
        Class<?> type = cart.getClass();
        if (type == EntityMinecartChest.class) return Items.CHEST_MINECART;
        if (type == EntityMinecartFurnace.class) return Items.FURNACE_MINECART;
        if (type == EntityMinecartHopper.class) return Items.HOPPER_MINECART;
        if (type == EntityMinecartTNT.class) return Items.TNT_MINECART;
        return null;
    }

    public static Item minecartDrop(Item original, EntityMinecart cart) {
        Item combined = combinedMinecart(cart);
        return combined == null ? original : combined;
    }

    public static EntityItem dropMinecartBlock(EntityMinecart cart, ItemStack stack, float offset) {
        return combinedMinecart(cart) == null ? cart.entityDropItem(stack, offset) : null;
    }

    public static EntityItem dropMinecartBlock(EntityMinecart cart, Item item, int count, float offset) {
        return combinedMinecart(cart) == null ? cart.dropItemWithOffset(item, count, offset) : null;
    }

    public static void playMuffledWadingStep(Entity entity, BlockPos support) {
        if (!(entity instanceof EntityPlayer) || !entity.onGround || FFDGameplayHooks.isSwimming((EntityPlayer) entity)) {
            return;
        }
        IBlockState floor = entity.world.getBlockState(support);
        if (!floor.getBlock().isAir(floor, entity.world, support)
                && (!floor.getMaterial().isLiquid() || WaterloggedBlockApi.isWaterlogged(entity.world, support))) {
            playBlockStep(entity, support, floor, 0.05F, 0.8F);
        }
    }

    public static boolean playLayeredStep(Entity entity, BlockPos support) {
        if (!(entity instanceof EntityPlayer)) return false;
        BlockPos surfacePos = support.up();
        IBlockState surface = entity.world.getBlockState(surfacePos);
        Block block = surface.getBlock();
        boolean combination = block == Blocks.CARPET || block == Blocks.SNOW_LAYER || block == FFDBlocks.MOSS_CARPET
                || block == FFDBlocks.NETHER_SPROUTS || block == FFDBlocks.WARPED_ROOTS || block == FFDBlocks.CRIMSON_ROOTS;
        if (!combination && block != Blocks.WATERLILY && block != FFDBlocks.POWDER_SNOW
                && !(block instanceof BlockSculkVein) && !(block instanceof BlockGlowLichen)
                && block != FFDBlocks.SMALL_AMETHYST_BUD && !(block instanceof BlockSegmentedPlant)) {
            return false;
        }
        playBlockStep(entity, surfacePos, surface, 0.15F, 1.0F);
        if (combination) {
            playBlockStep(entity, support, entity.world.getBlockState(support), 0.05F, 0.8F);
        }
        return true;
    }

    public static void playBlockStep(Entity entity, BlockPos pos, IBlockState state, float volume, float pitch) {
        SoundType sound = state.getBlock().getSoundType(state, entity.world, pos, entity);
        entity.playSound(sound.getStepSound(), sound.getVolume() * volume, sound.getPitch() * pitch);
    }

    public static float getEnchantPower(World world, BlockPos bookshelf, BlockPos table) {
        BlockPos gap = new BlockPos(table.getX() + (bookshelf.getX() - table.getX()) / 2,
                bookshelf.getY(), table.getZ() + (bookshelf.getZ() - table.getZ()) / 2);
        return isEnchantingGap(world, gap) ? ForgeHooks.getEnchantPower(world, bookshelf) : 0.0F;
    }

    public static boolean isEnchantingGap(World world, BlockPos pos) {
        IBlockState state = world.getBlockState(pos);
        Block block = state.getBlock();
        if (block == Blocks.DOUBLE_PLANT) {
            BlockDoublePlant.EnumPlantType type = state.getActualState(world, pos).getValue(BlockDoublePlant.VARIANT);
            return type == BlockDoublePlant.EnumPlantType.GRASS || type == BlockDoublePlant.EnumPlantType.FERN;
        }
        return block.isAir(state, world, pos) || block == Blocks.WATER || block == Blocks.FLOWING_WATER
                || block == Blocks.LAVA || block == Blocks.FLOWING_LAVA || block == Blocks.TALLGRASS
                || block == Blocks.DEADBUSH || block == Blocks.FIRE || block == Blocks.SNOW_LAYER
                || block == Blocks.VINE || block == Blocks.STRUCTURE_VOID || block == FFDBlocks.LIGHT
                || block == FFDBlocks.SEAGRASS || block == FFDBlocks.TALL_SEAGRASS || block == FFDBlocks.SOUL_FIRE
                || block instanceof BlockGlowLichen || block == FFDBlocks.BUBBLE_COLUMN
                || block == FFDBlocks.WARPED_ROOTS || block == FFDBlocks.NETHER_SPROUTS
                || block == FFDBlocks.CRIMSON_ROOTS || block == FFDBlocks.HANGING_ROOTS;
    }

    public static void enchantingParticles(World world, BlockPos table, Random random) {
        for (int x = -2; x <= 2; x++) {
            for (int z = -2; z <= 2; z++) {
                if (Math.abs(x) != 2 && Math.abs(z) != 2) continue;
                for (int y = 0; y <= 1; y++) {
                    if (random.nextInt(16) == 0 && getEnchantPower(world, table.add(x, y, z), table) > 0) {
                        world.spawnParticle(EnumParticleTypes.ENCHANTMENT_TABLE,
                                table.getX() + 0.5D, table.getY() + 2.0D, table.getZ() + 0.5D,
                                x + random.nextFloat() - 0.5D, y - random.nextFloat() - 1.0F,
                                z + random.nextFloat() - 0.5D);
                    }
                }
            }
        }
    }
}
