package xy177.farmersfuturedelight.common.registry;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.item.Item;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.FFDCreativeTab;
import xy177.farmersfuturedelight.common.block.BlockFutureSlab;
import xy177.farmersfuturedelight.common.block.BlockFutureStairs;
import xy177.farmersfuturedelight.common.block.BlockFutureStone;
import xy177.farmersfuturedelight.common.block.BlockModernWall;
import xy177.farmersfuturedelight.common.block.BlockPotentSulfur;
import xy177.farmersfuturedelight.common.block.BlockSulfurSpike;
import xy177.farmersfuturedelight.common.item.ItemMusicDisc;
import xy177.farmersfuturedelight.common.item.ItemSulfurCubeBucket;

public final class FFDSulfurContent {
    private static final List<Block> BLOCKS = new ArrayList<>();
    private static final Map<Block, BlockFutureSlab.Double> DOUBLE_SLABS = new IdentityHashMap<>();
    private static final float HARDNESS = 1.5F;
    private static final float RESISTANCE = 6.0F;

    public static final Block SULFUR = stone("sulfur", MapColor.YELLOW, FFDSounds.SULFUR);
    public static final Block CINNABAR = stone("cinnabar", MapColor.RED, FFDSounds.CINNABAR);
    public static final BlockPotentSulfur POTENT_SULFUR = new BlockPotentSulfur();
    public static final BlockSulfurSpike SULFUR_SPIKE = new BlockSulfurSpike();
    public static final Item MUSIC_DISC_BOUNCE = new ItemMusicDisc("bounce", FFDSounds.MUSIC_DISC_BOUNCE);

    public static final Item SULFUR_CUBE_BUCKET = new ItemSulfurCubeBucket()
            .setRegistryName(FarmerFutureDelight.MODID, "sulfur_cube_bucket")
            .setUnlocalizedName(FarmerFutureDelight.MODID + ".sulfur_cube_bucket")
            .setCreativeTab(FFDCreativeTab.INSTANCE);

    static {
        BLOCKS.add(POTENT_SULFUR);
        BLOCKS.add(SULFUR_SPIKE);
        shapes("sulfur", SULFUR, MapColor.YELLOW, FFDSounds.SULFUR);
        shapes("cinnabar", CINNABAR, MapColor.RED, FFDSounds.CINNABAR);
        family("sulfur", MapColor.YELLOW, FFDSounds.SULFUR);
        family("cinnabar", MapColor.RED, FFDSounds.CINNABAR);
    }

    private FFDSulfurContent() {
    }

    public static Block stone(String name, MapColor color, SoundType sound) {
        Block block = new BlockFutureStone(name, HARDNESS, RESISTANCE, sound).setMapColor(color);
        BLOCKS.add(block);
        return block;
    }

    public static void family(String name, MapColor color, SoundType sound) {
        String polished = "polished_" + name;
        shapes(polished, stone(polished, color, sound), color, sound);
        shapes(name + "_brick", stone(name + "_bricks", color, sound), color, sound);
        stone("chiseled_" + name, color, sound);
    }

    public static void shapes(String name, Block base, MapColor color, SoundType sound) {
        IBlockState model = base.getDefaultState();
        BlockFutureSlab.Half slab = new BlockFutureSlab.Half(name + "_slab", sound, Material.ROCK, color);
        BlockFutureSlab.Double doubleSlab = new BlockFutureSlab.Double(
                name + "_double_slab", sound, slab, Material.ROCK, color);
        for (Block block : new Block[] {slab, doubleSlab}) {
            block.setHardness(HARDNESS).setResistance(RESISTANCE / 3.0F);
        }
        DOUBLE_SLABS.put(slab, doubleSlab);
        Collections.addAll(BLOCKS, slab, doubleSlab,
                new BlockFutureStairs(name + "_stairs", model, sound, HARDNESS, RESISTANCE / 3.0F, "pickaxe"),
                new BlockModernWall(name + "_wall", model, HARDNESS, RESISTANCE, sound));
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
            Collections.addAll(items, MUSIC_DISC_BOUNCE, SULFUR_CUBE_BUCKET);
            return Collections.unmodifiableList(items);
        }
    }
}
