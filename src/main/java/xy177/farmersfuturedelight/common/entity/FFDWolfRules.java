package xy177.farmersfuturedelight.common.entity;

import net.minecraft.block.Block;
import net.minecraft.block.BlockDirt;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.passive.EntityAnimal;
import net.minecraft.entity.passive.EntityWolf;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.EnumSkyBlock;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;

public final class FFDWolfRules {
    private FFDWolfRules() {
    }

    public static double tameMaxHealth(EntityWolf wolf) {
        return wolf.getClass() == EntityWolf.class ? 40.0D : 20.0D;
    }

    public static float feedingMaxHealth(EntityWolf wolf) {
        return wolf.getClass() == EntityWolf.class ? wolf.getMaxHealth() : 20.0F;
    }

    public static float feedingAmount(float amount, EntityWolf wolf) {
        return wolf.getClass() == EntityWolf.class ? amount * 2.0F : amount;
    }

    public static float tailHealthScale(EntityWolf wolf) {
        return wolf.getClass() == EntityWolf.class ? 0.4F / wolf.getMaxHealth() : 0.02F;
    }

    public static float mobDamage(float amount, EntityWolf wolf) {
        return wolf.getClass() == EntityWolf.class ? amount : (amount + 1.0F) / 2.0F;
    }

    public static boolean spawnSurface(Block found, Block usual, EntityAnimal animal, BlockPos pos) {
        return animal.getClass() == EntityWolf.class ? spawnSurface(animal.world, pos) : found == usual;
    }

    public static boolean spawnSurface(World world, BlockPos pos) {
        IBlockState state = world.getBlockState(pos.down());
        Block block = state.getBlock();
        return block == Blocks.GRASS || block == Blocks.SNOW_LAYER || block == Blocks.SNOW
                || block == Blocks.DIRT && state.getValue(BlockDirt.VARIANT) != BlockDirt.DirtType.DIRT;
    }

    public static int spawnLight(World world, BlockPos pos, EntityAnimal animal) {
        return animal.getClass() == EntityWolf.class ? spawnLight(world, pos) : world.getLight(pos);
    }

    public static int spawnLight(World world, BlockPos pos) {
        return Math.max(world.getLightFor(EnumSkyBlock.SKY, pos), world.getLightFor(EnumSkyBlock.BLOCK, pos));
    }

    public static boolean worldgenPlacement(boolean valid, Biome.SpawnListEntry spawn, World world, BlockPos pos) {
        if (!valid) return false;
        if (spawn.entityClass == EntityArmadillo.class) return EntityArmadillo.canSpawnAt(world, pos);
        return spawn.entityClass != EntityWolf.class || spawnSurface(world, pos) && spawnLight(world, pos) > 8;
    }
}
