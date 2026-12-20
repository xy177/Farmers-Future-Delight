package xy177.farmersfuturedelight.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.block.BlockOldLeaf;
import net.minecraft.block.BlockPlanks;
import net.minecraft.block.BlockSand;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.ISound;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.client.audio.SoundEventAccessor;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.BiomeDesert;
import net.minecraftforge.common.BiomeDictionary;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import xy177.farmersfuturedelight.client.particle.ParticleTintedLeaf;
import xy177.farmersfuturedelight.common.registry.FFDBlocks;
import xy177.farmersfuturedelight.common.registry.FFDSounds;

@SideOnly(Side.CLIENT)
public final class SpringEnvironmentEffects {
    private SpringEnvironmentEffects() {
    }

    public static void displayTick(Block block, IBlockState state, World world, BlockPos pos, Random random) {
        block.randomDisplayTick(state, world, pos, random);
        afterDisplayTick(block, state, world, pos, random);
    }

    public static void afterDisplayTick(Block block, IBlockState state, World world, BlockPos pos, Random random) {
        boolean azaleaLeaves = block == FFDBlocks.AZALEA_LEAVES || block == FFDBlocks.FLOWERING_AZALEA_LEAVES;
        boolean legacyLeaves = block == Blocks.LEAVES2 || block == Blocks.LEAVES
                && state.getValue(BlockOldLeaf.VARIANT) != BlockPlanks.EnumType.SPRUCE;
        if (legacyLeaves || block == FFDBlocks.MANGROVE_LEAVES || azaleaLeaves) {
            if (shouldSpawnLeaf(world, pos, random, 0.01F)) {
                int color = azaleaLeaves ? 0x70922D
                        : Minecraft.getMinecraft().getBlockColors().colorMultiplier(state, world, pos, 0);
                ParticleTintedLeaf.spawn(world, pos.getX() + random.nextDouble(), pos.getY() - 0.05D,
                        pos.getZ() + random.nextDouble(), random, color);
            }
        } else if (block == Blocks.ICE && random.nextInt(10000) == 0) {
            playIceSound(world, pos);
        } else if (isSandSoundBlock(block) && world.isAirBlock(pos.up())) {
            playSandSounds(world, pos, random);
        } else if ((block == Blocks.DEADBUSH || block == FFDBlocks.SHORT_DRY_GRASS
                || block == FFDBlocks.TALL_DRY_GRASS) && random.nextInt(150) == 0) {
            playDryPlantSound(world, pos, random);
        }
    }

    private static void playIceSound(World world, BlockPos pos) {
        SoundEventAccessor sound = Minecraft.getMinecraft().getSoundHandler()
                .getAccessor(FFDSounds.ICE_AMBIENT.getSoundName());
        if (sound == null || sound.getWeight() == 0 || !world.isAirBlock(pos.up())) return;
        Block below = world.getBlockState(pos.down()).getBlock();
        if (below != Blocks.WATER && below != Blocks.FLOWING_WATER) return;
        for (EnumFacing direction : EnumFacing.Plane.HORIZONTAL) {
            for (int distance = 1; distance <= 8; distance++) {
                BlockPos neighbor = pos.offset(direction, distance);
                if (!world.isBlockLoaded(neighbor) || world.getBlockState(neighbor).getBlock() != Blocks.ICE) return;
            }
        }
        world.playSound(pos.getX(), pos.getY(), pos.getZ(), FFDSounds.ICE_AMBIENT,
                SoundCategory.AMBIENT, 1.0F, 1.0F, false);
    }

    public static boolean shouldSpawnLeaf(World world, BlockPos pos, Random random, float chance) {
        return random.nextFloat() < chance && !hasFullCollisionTop(world, pos.down());
    }

    public static boolean hasFullCollisionTop(World world, BlockPos pos) {
        AxisAlignedBB block = new AxisAlignedBB(pos);
        List<AxisAlignedBB> boxes = new ArrayList<>();
        world.getBlockState(pos).addCollisionBoxToList(world, pos, block, boxes, null, false);
        for (double z = block.minZ; z < block.maxZ;) {
            double nextZ = block.maxZ;
            for (AxisAlignedBB box : boxes) {
                if (box.minY < block.maxY && box.maxY >= block.maxY) {
                    if (box.minZ > z) nextZ = Math.min(nextZ, box.minZ);
                    if (box.maxZ > z) nextZ = Math.min(nextZ, box.maxZ);
                }
            }
            for (double x = block.minX; x < block.maxX;) {
                double nextX = x;
                for (AxisAlignedBB box : boxes) {
                    if (box.minY < block.maxY && box.maxY >= block.maxY
                            && box.minZ <= z && box.maxZ >= nextZ && box.minX <= x) {
                        nextX = Math.max(nextX, box.maxX);
                    }
                }
                if (nextX == x) return false;
                x = nextX;
            }
            z = nextZ;
        }
        return true;
    }

    public static boolean isSandSoundBlock(Block block) {
        return block == Blocks.SAND || block == Blocks.HARDENED_CLAY || block == Blocks.STAINED_HARDENED_CLAY;
    }

    public static void playSandSounds(World world, BlockPos pos, Random random) {
        if (random.nextInt(1600) == 0 && isOpenSand(world, pos)) {
            world.playSound(pos.getX(), pos.getY(), pos.getZ(), FFDSounds.SAND_IDLE,
                    SoundCategory.AMBIENT, 1.0F, 1.0F, false);
        }
        if (random.nextInt(10000) == 0) {
            Biome biome = world.getBiome(pos);
            if ((biome instanceof BiomeDesert || BiomeDictionary.hasType(biome, BiomeDictionary.Type.MESA))
                    && isOpenSand(world, pos)) {
                Minecraft.getMinecraft().getSoundHandler().playSound(new PositionedSoundRecord(
                        FFDSounds.SAND_WIND.getSoundName(), SoundCategory.AMBIENT, 1.0F, 1.0F,
                        false, 0, ISound.AttenuationType.NONE, 0.0F, 0.0F, 0.0F));
            }
        }
    }

    public static void playDryPlantSound(World world, BlockPos pos, Random random) {
        IBlockState below = world.getBlockState(pos.down());
        Block surface = below.getBlock();
        if (isSandSoundBlock(surface)
                && (surface == Blocks.SAND && below.getValue(BlockSand.VARIANT) == BlockSand.EnumType.SAND
                        || random.nextInt(5) != 0)
                && isSandSoundBlock(world.getBlockState(pos.up(2)).getBlock())) {
            world.playSound(pos.getX(), pos.getY(), pos.getZ(), FFDSounds.DEAD_BUSH_IDLE,
                    SoundCategory.AMBIENT, 1.0F, 1.0F, false);
        }
    }

    public static boolean isOpenSand(World world, BlockPos pos) {
        int surfaces = 0;
        for (EnumFacing side : EnumFacing.Plane.HORIZONTAL) {
            BlockPos sample = pos.offset(side, 8);
            if (world.isBlockLoaded(sample) && isSandSoundBlock(world.getBlockState(world.getHeight(sample).down()).getBlock())
                    && ++surfaces >= 3) {
                return true;
            }
        }
        return false;
    }
}
