package xy177.farmersfuturedelight.common.registry;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.block.Block;
import net.minecraft.block.BlockRotatedPillar;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.item.Item;
import net.minecraft.util.EnumFacing;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.FFDCreativeTab;
import xy177.farmersfuturedelight.common.block.BlockFutureSlab;
import xy177.farmersfuturedelight.common.block.BlockFutureStairs;
import xy177.farmersfuturedelight.common.block.BlockFutureStone;
import xy177.farmersfuturedelight.common.block.BlockModernWall;

public final class FFDDeepFreezeDecor {
    private static final List<Block> BLOCKS = new ArrayList<>();
    private static final Map<Block, BlockFutureSlab.Double> DOUBLE_SLABS = new IdentityHashMap<>();

    static {
        Block snowBricks = cube("snow_bricks", SoundType.SNOW, MapColor.SNOW, 0.6F, "shovel");
        shapes("snow_brick", snowBricks.getDefaultState(), SoundType.SNOW, MapColor.SNOW, 0.6F, "shovel");

        Block iceBricks = cube("packed_ice_bricks", FFDSounds.PACKED_ICE, MapColor.ICE, 0.5F, "pickaxe");
        shapes("packed_ice_brick", iceBricks.getDefaultState(), FFDSounds.PACKED_ICE, MapColor.ICE, 0.5F, "pickaxe");
        cube("chiseled_packed_ice", FFDSounds.PACKED_ICE, MapColor.ICE, 0.5F, "pickaxe");

        MapColor calciteColor = MapColor.WHITE_STAINED_HARDENED_CLAY;
        BlockRotatedPillar pillar = new BlockRotatedPillar(Material.ROCK, calciteColor) {
            {
                setDefaultState(blockState.getBaseState().withProperty(AXIS, EnumFacing.Axis.Y));
                setSoundType(FFDSounds.CALCITE);
            }
        };
        pillar.setRegistryName(FarmerFutureDelight.MODID, "calcite_pillar");
        pillar.setUnlocalizedName(FarmerFutureDelight.MODID + ".calcite_pillar");
        pillar.setCreativeTab(FFDCreativeTab.INSTANCE);
        pillar.setHardness(0.75F).setResistance(0.25F);
        pillar.setHarvestLevel("pickaxe", 0);
        BLOCKS.add(pillar);

        Block polished = cube("polished_calcite", FFDSounds.CALCITE, calciteColor, 0.75F, "pickaxe");
        Block bricks = cube("polished_calcite_bricks", FFDSounds.CALCITE, calciteColor, 0.75F, "pickaxe");
        shapes("calcite", FFDBlocks.CALCITE.getDefaultState(), FFDSounds.CALCITE, calciteColor, 0.75F, "pickaxe");
        shapes("polished_calcite", polished.getDefaultState(), FFDSounds.CALCITE, calciteColor, 0.75F, "pickaxe");
        shapes("polished_calcite_brick", bricks.getDefaultState(), FFDSounds.CALCITE, calciteColor, 0.75F, "pickaxe");
    }

    private FFDDeepFreezeDecor() {
    }

    public static Block cube(String name, SoundType sound, MapColor color, float strength, String tool) {
        Block block = new BlockFutureStone(name, strength, strength, sound).setMapColor(color);
        block.setHarvestLevel(tool, 0);
        BLOCKS.add(block);
        return block;
    }

    public static void shapes(String name, IBlockState base, SoundType sound, MapColor color,
                               float strength, String tool) {
        BlockFutureSlab.Half slab = new BlockFutureSlab.Half(name + "_slab", sound, Material.ROCK, color);
        BlockFutureSlab.Double doubleSlab = new BlockFutureSlab.Double(
                name + "_double_slab", sound, slab, Material.ROCK, color);
        for (Block block : new Block[] {slab, doubleSlab}) {
            block.setHardness(strength).setResistance(strength / 3.0F);
            block.setHarvestLevel(tool, 0);
        }
        Block stairs = new BlockFutureStairs(name + "_stairs", base, sound, strength, strength / 3.0F, tool);
        BlockModernWall wall = new BlockModernWall(name + "_wall", base, strength, strength, sound);
        wall.setMapColor(color);
        wall.setHarvestLevel(tool, 0);
        DOUBLE_SLABS.put(slab, doubleSlab);
        Collections.addAll(BLOCKS, slab, doubleSlab, stairs, wall);
    }

    public static List<Block> blocks() {
        return Collections.unmodifiableList(BLOCKS);
    }

    public static List<Item> items() {
        return RegisteredItems.ITEMS;
    }

    private static final class RegisteredItems {
        private static final List<Item> ITEMS = createItems();

        public static List<Item> createItems() {
            List<Item> items = new ArrayList<>();
            for (Block block : BLOCKS) {
                if (block instanceof BlockFutureSlab.Half) {
                    items.add(FFDItems.slabItem((BlockFutureSlab.Half) block, DOUBLE_SLABS.get(block)));
                } else if (!(block instanceof BlockFutureSlab.Double)) {
                    items.add(FFDItems.blockItem(block));
                }
            }
            return Collections.unmodifiableList(items);
        }
    }
}
