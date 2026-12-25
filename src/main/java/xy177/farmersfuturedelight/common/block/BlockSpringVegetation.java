package xy177.farmersfuturedelight.common.block;

import xy177.farmersfuturedelight.common.FFDConfig;
import java.util.Collections;
import java.util.List;
import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.block.BlockBush;
import net.minecraft.block.IGrowable;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.SoundCategory;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import xy177.farmersfuturedelight.client.particle.ParticleFirefly;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.common.IShearable;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.FFDCreativeTab;
import xy177.farmersfuturedelight.common.registry.FFDBlocks;
import xy177.farmersfuturedelight.common.registry.FFDSounds;
import xy177.farmersfuturedelight.common.worldgen.FFDLushCaveBlockProvider;

public class BlockSpringVegetation extends BlockBush implements IShearable {
    private final boolean needsTool;
    private final AxisAlignedBB shape;
    private final Soil soil;
    private final MapColor mapColor;

    private BlockSpringVegetation(String name, SoundType sound, MapColor color, Soil soil,
                                  boolean needsTool, int width, int height) {
        super(Material.PLANTS, color);
        setRegistryName(FarmerFutureDelight.MODID, name);
        setUnlocalizedName(FarmerFutureDelight.MODID + "." + name);
        setCreativeTab(FFDCreativeTab.INSTANCE);
        setSoundType(sound);
        setHardness(0.0F);
        setTickRandomly(false);
        this.needsTool = needsTool;
        this.soil = soil;
        this.mapColor = color;
        double edge = (16 - width) / 32.0D;
        shape = new AxisAlignedBB(edge, 0, edge, 1 - edge, height / 16.0D, 1 - edge);
    }

    public static Growing bush() {
        return new Growing("bush", SoundType.PLANT, MapColor.FOLIAGE, Soil.DIRT, true, 16, 13);
    }

    public static Growing redShrub() {
        return new Growing("red_shrub", SoundType.PLANT, MapColor.RED, Soil.DIRT, false, 12, 12);
    }

    public static FireflyBush fireflyBush() {
        return new FireflyBush();
    }

    public static Growing dryGrass(boolean tall) {
        return new Growing(tall ? "tall_dry_grass" : "short_dry_grass", SoundType.PLANT,
                MapColor.YELLOW, Soil.DRY, true, tall ? 14 : 12, tall ? 16 : 10);
    }

    public static BlockSpringVegetation cactusFlower() {
        return new BlockSpringVegetation("cactus_flower", FFDSounds.CACTUS_FLOWER, MapColor.PINK,
                Soil.CACTUS, false, 14, 12);
    }

    @Override
    public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
        return shape;
    }

    @Override
    public MapColor getMapColor(IBlockState state, IBlockAccess world, BlockPos pos) {
        return mapColor;
    }

    @Override
    public Block.EnumOffsetType getOffsetType() {
        return soil == Soil.CACTUS ? EnumOffsetType.NONE : EnumOffsetType.XZ;
    }

    @Override
    public boolean isReplaceable(IBlockAccess world, BlockPos pos) {
        return soil != Soil.CACTUS;
    }

    @Override
    public boolean canPlaceBlockAt(World world, BlockPos pos) {
        return canPlaceForGeneration(world, pos);
    }

    @Override
    public boolean canBlockStay(World world, BlockPos pos, IBlockState state) {
        return canStay(world, pos, state.getBlock() == this);
    }

    public boolean canPlaceForGeneration(IBlockAccess area, BlockPos pos) {
        return area.getBlockState(pos).getBlock().isReplaceable(area, pos)
                && (area instanceof World ? canBlockStay((World) area, pos, getDefaultState()) : canStayForGeneration(area, pos));
    }

    public boolean canStayForGeneration(IBlockAccess area, BlockPos pos) {
        return canStay(area, pos, true);
    }

    private boolean canStay(IBlockAccess area, BlockPos pos, boolean forgePlant) {
        BlockPos below = pos.down();
        IBlockState ground = area.getBlockState(below);
        Block block = ground.getBlock();
        if (soil == Soil.CACTUS) {
            if (block == Blocks.CACTUS || block == Blocks.FARMLAND || ground.isSideSolid(area, below, EnumFacing.UP)) {
                return true;
            }
            AxisAlignedBB box = ground.getCollisionBoundingBox(area, below);
            return box != null && box.maxY >= 1.0D && box.minX <= 7.0D / 16.0D && box.maxX >= 9.0D / 16.0D
                    && box.minZ <= 7.0D / 16.0D && box.maxZ >= 9.0D / 16.0D;
        }
        return block == FFDBlocks.MUD || block == FFDBlocks.MUDDY_MANGROVE_ROOTS
                || FFDLushCaveBlockProvider.get().isMossBlock(ground)
                || FFDLushCaveBlockProvider.get().isRootedDirt(ground)
                || block == Blocks.MYCELIUM
                || soil == Soil.DRY && (block == Blocks.SAND || block == Blocks.HARDENED_CLAY
                || block == Blocks.STAINED_HARDENED_CLAY || block == FFDBlocks.SUSPICIOUS_SAND)
                || (forgePlant ? block.canSustainPlant(ground, area, below, EnumFacing.UP, this) : canSustainBush(ground));
    }

    @Override
    public Item getItemDropped(IBlockState state, Random random, int fortune) {
        return needsTool ? Items.AIR : super.getItemDropped(state, random, fortune);
    }

    @Override
    public boolean canSilkHarvest(World world, BlockPos pos, IBlockState state, EntityPlayer player) {
        return needsTool;
    }

    @Override
    public boolean isShearable(ItemStack item, IBlockAccess world, BlockPos pos) {
        return needsTool;
    }

    @Override
    public List<ItemStack> onSheared(ItemStack item, IBlockAccess world, BlockPos pos, int fortune) {
        return Collections.singletonList(new ItemStack(this));
    }

    private enum Soil {
        DIRT, DRY, CACTUS
    }

    public static class Growing extends BlockSpringVegetation implements IGrowable {
        private Growing(String name, SoundType sound, MapColor color, Soil soil,
                        boolean needsTool, int width, int height) {
            super(name, sound, color, soil, needsTool, width, height);
        }

        @Override
        public boolean canGrow(World world, BlockPos pos, IBlockState state, boolean client) {
            return this == FFDBlocks.SHORT_DRY_GRASS
                    ? FFDConfig.isContentEnabled("tall_dry_grass")
                    : spreadPosition(world, pos, growingBlock(), false) != null;
        }

        @Override
        public boolean canUseBonemeal(World world, Random random, BlockPos pos, IBlockState state) {
            return true;
        }

        @Override
        public void grow(World world, Random random, BlockPos pos, IBlockState state) {
            if (this == FFDBlocks.SHORT_DRY_GRASS) {
                if (!FFDConfig.isContentEnabled("tall_dry_grass")) return;
                world.setBlockState(pos, FFDBlocks.TALL_DRY_GRASS.getDefaultState(), 3);
                return;
            }
            BlockSpringVegetation plant = growingBlock();
            BlockPos target = spreadPosition(world, pos, plant, true);
            if (target != null) {
                world.setBlockState(target, plant.getDefaultState(), 3);
            }
        }

        public BlockSpringVegetation growingBlock() {
            return this == FFDBlocks.TALL_DRY_GRASS ? FFDBlocks.SHORT_DRY_GRASS : this;
        }

        public static BlockPos spreadPosition(World world, BlockPos pos, BlockSpringVegetation plant,
                                               boolean randomize) {
            int start = randomize ? world.rand.nextInt(4) : 0;
            int step = randomize && world.rand.nextBoolean() ? -1 : 1;
            for (int index = 0; index < 4; index++) {
                BlockPos target = pos.offset(EnumFacing.getHorizontal((start + index * step) & 3));
                if (world.isAirBlock(target) && plant.canBlockStay(world, target, plant.getDefaultState())) {
                    return target;
                }
            }
            return null;
        }

    }

    public static final class FireflyBush extends Growing {
        private FireflyBush() {
            super("firefly_bush", FFDSounds.SWEET_BERRY_BUSH, MapColor.FOLIAGE, Soil.DIRT, false, 16, 16);
            setLightLevel(2.0F / 15.0F);
        }

        @Override
        public boolean isReplaceable(IBlockAccess world, BlockPos pos) {
            return false;
        }

        @net.minecraftforge.fml.relauncher.SideOnly(net.minecraftforge.fml.relauncher.Side.CLIENT)
        @Override
        public void randomDisplayTick(IBlockState state, World world, BlockPos pos, Random random) {
            if (random.nextInt(30) == 0 && !world.isDaytime() && world.canSeeSky(pos)) {
                world.playSound(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D,
                        FFDSounds.FIREFLY_BUSH_IDLE, net.minecraft.util.SoundCategory.AMBIENT, 1.0F, 1.0F, false);
            }
            if (world.getLightFromNeighbors(pos) <= 13 && random.nextDouble() <= 0.7D) {
                xy177.farmersfuturedelight.client.particle.ParticleFirefly.spawn(world,
                        pos.getX() + random.nextDouble() * 10.0D - 5.0D,
                        pos.getY() + random.nextDouble() * 5.0D,
                        pos.getZ() + random.nextDouble() * 10.0D - 5.0D, random);
            }
        }
    }
}
