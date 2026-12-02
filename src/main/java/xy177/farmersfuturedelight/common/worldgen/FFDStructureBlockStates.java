package xy177.farmersfuturedelight.common.worldgen;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import net.minecraft.block.Block;
import net.minecraft.block.BlockAnvil;
import net.minecraft.block.BlockCarpet;
import net.minecraft.block.BlockColored;
import net.minecraft.block.BlockDirt;
import net.minecraft.block.BlockNewLog;
import net.minecraft.block.BlockPlanks;
import net.minecraft.block.BlockRedSandstone;
import net.minecraft.block.BlockSandStone;
import net.minecraft.block.BlockSkull;
import net.minecraft.block.BlockStainedGlass;
import net.minecraft.block.BlockStoneBrick;
import net.minecraft.block.BlockStoneSlab;
import net.minecraft.block.BlockTorch;
import net.minecraft.block.BlockTrapDoor;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.EnumDyeColor;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;
import net.minecraftforge.items.CapabilityItemHandler;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.IItemHandlerModifiable;
import xy177.farmersfuturedelight.common.block.BlockFutureSlab;
import xy177.farmersfuturedelight.common.block.BlockFutureWall;
import xy177.farmersfuturedelight.common.block.BlockSculkSensor;
import xy177.farmersfuturedelight.common.registry.FFDBlocks;
import xy177.farmersfuturedelight.common.registry.FFDItems;
import xy177.farmersfuturedelight.common.registry.FFDStoneDecor;

final class FFDStructureBlockStates {
    private FFDStructureBlockStates() {
    }

    static IBlockState parse(String encoded) {
        int opening = encoded.indexOf('[');
        ResourceLocation input = new ResourceLocation(opening < 0 ? encoded : encoded.substring(0, opening));
        Map<String, String> assignments = new LinkedHashMap<>();
        if (opening >= 0) {
            if (!encoded.endsWith("]")) throw new IllegalArgumentException("Invalid final state " + encoded);
            String contents = encoded.substring(opening + 1, encoded.length() - 1);
            if (!contents.isEmpty()) for (String assignment : contents.split(",", -1)) {
                String[] pair = assignment.split("=", -1);
                if (pair.length != 2 || assignments.put(pair[0], pair[1]) != null) throw new IllegalArgumentException(encoded);
            }
        }
        IBlockState legacy = legacyState(input, assignments);
        ResourceLocation id = legacy == null ? materialId(input) : legacy.getBlock().getRegistryName();
        Block local = legacy == null ? FFDItems.localBlock(id) : null;
        if (local instanceof BlockFutureSlab.Half && assignments.containsKey("type")) {
            String half = assignments.remove("type");
            if ("double".equals(half)) {
                String path = id.getResourcePath();
                id = new ResourceLocation(id.getResourceDomain(), path.substring(0, path.length() - 5) + "_double_slab");
                local = FFDItems.localBlock(id);
            } else {
                assignments.put("half", half);
            }
        }
        boolean registered = Block.REGISTRY.containsKey(id);
        Block source = registered ? Block.REGISTRY.getObject(id) : local;
        if (source == null) throw new IllegalArgumentException("Unknown final block " + id);
        IBlockState result = legacy != null ? legacy : registered ? source.getDefaultState() : FFDItems.effectiveBlockState(source);
        if (result == null) result = fallback(source, assignments);
        if (result == null) throw new IllegalArgumentException("No structure material for " + id);
        for (Map.Entry<String, String> assignment : assignments.entrySet()) {
            String key = assignment.getKey();
            String inputValue = assignment.getValue();
            IProperty<?> original = property(source.getDefaultState(), key);
            if (original == null && (source instanceof BlockTrapDoor && "powered".equals(key) && isBoolean(inputValue)
                    || source instanceof BlockSculkSensor && "power".equals(key) && "0".equals(inputValue)
                    || "waterlogged".equals(key) && "false".equals(inputValue))) continue;
            if (original == null) throw new IllegalArgumentException("Unknown property " + assignment + " for " + input);
            String value = propertyValue(source.getDefaultState(), key, inputValue);
            withProperty(source.getDefaultState(), original, value);
            if (source != result.getBlock() && "axis".equals(key)
                    && source.getRegistryName().getResourcePath().endsWith("_wood")
                    && (result.getBlock() == Blocks.LOG || result.getBlock() == Blocks.LOG2)) continue;
            IProperty<?> target = property(result, key);
            if (target == null && source == FFDBlocks.SEA_PICKLE) {
                if ("pickles".equals(key)) target = property(result, "amount");
                else if ("waterlogged".equals(key)) target = property(result, "in_water");
            }
            if (target != null && !(source != result.getBlock() && "variant".equals(key) && "default".equals(inputValue))) {
                value = propertyValue(result, key, inputValue);
                if (target.parseValue(value).isPresent()) result = withProperty(result, target, value);
                else if (registered) throw new IllegalArgumentException("Invalid property " + assignment);
            }
        }
        return result;
    }

    private static IBlockState legacyState(ResourceLocation id, Map<String, String> properties) {
        String path = id.getResourcePath();
        String namespace = id.getResourceDomain();
        if ("farmers_future_delight".equals(namespace)
                && ("smooth_stone_slab".equals(path) || "smooth_stone_double_slab".equals(path))) {
            String variant = properties.remove("variant");
            if (variant != null && !"default".equals(variant)) {
                throw new IllegalArgumentException("Invalid property variant=" + variant + " for " + id);
            }
            return "smooth_stone_double_slab".equals(path) ? Blocks.DOUBLE_STONE_SLAB.getStateFromMeta(0)
                    : legacySlabState(properties, BlockStoneSlab.EnumType.STONE);
        }
        if (!"minecraft".equals(namespace)) return null;
        switch (path) {
            case "coarse_dirt":
                return Blocks.DIRT.getDefaultState().withProperty(BlockDirt.VARIANT, BlockDirt.DirtType.COARSE_DIRT);
            case "stone_bricks":
                return Blocks.STONEBRICK.getDefaultState();
            case "cracked_stone_bricks":
                return Blocks.STONEBRICK.getDefaultState().withProperty(BlockStoneBrick.VARIANT, BlockStoneBrick.EnumType.CRACKED);
            case "bricks":
                return Blocks.BRICK_BLOCK.getDefaultState();
            case "smooth_stone_slab":
                return legacySlabState(properties, BlockStoneSlab.EnumType.STONE);
            case "brick_slab":
                return legacySlabState(properties, BlockStoneSlab.EnumType.BRICK);
            case "damaged_anvil":
                return Blocks.ANVIL.getDefaultState().withProperty(BlockAnvil.DAMAGE, 2);
            case "terracotta":
                return Blocks.HARDENED_CLAY.getDefaultState();
            case "furnace":
                return (takeBoolean(properties, "lit") ? Blocks.LIT_FURNACE : Blocks.FURNACE).getDefaultState();
            case "redstone_lamp":
                return (takeBoolean(properties, "lit") ? Blocks.LIT_REDSTONE_LAMP : Blocks.REDSTONE_LAMP).getDefaultState();
            case "redstone_torch":
            case "redstone_wall_torch":
                boolean lit = !properties.containsKey("lit") || takeBoolean(properties, "lit");
                IBlockState torch = (lit ? Blocks.REDSTONE_TORCH : Blocks.UNLIT_REDSTONE_TORCH).getDefaultState();
                return torch.withProperty(BlockTorch.FACING, EnumFacing.UP);
            case "repeater":
                return (takeBoolean(properties, "powered") ? Blocks.POWERED_REPEATER : Blocks.UNPOWERED_REPEATER).getDefaultState();
            case "comparator":
                return Blocks.UNPOWERED_COMPARATOR.getDefaultState();
            case "lever":
                String face = properties.remove("face");
                if ("floor".equals(face) || "ceiling".equals(face)) {
                    EnumFacing facing = EnumFacing.byName(properties.get("facing"));
                    if (facing == null || !facing.getAxis().isHorizontal()) throw new IllegalArgumentException("Invalid lever facing");
                    properties.put("facing", ("floor".equals(face) ? "up_" : "down_") + facing.getAxis().getName());
                } else if (face != null && !"wall".equals(face)) {
                    throw new IllegalArgumentException("Invalid lever face " + face);
                }
                return Blocks.LEVER.getDefaultState();
            case "chest":
                if ("single".equals(properties.get("type"))) properties.remove("type");
                return null;
            case "note_block":
                properties.remove("instrument");
                properties.remove("note");
                properties.remove("powered");
                return Blocks.NOTEBLOCK.getDefaultState();
            case "skeleton_skull":
                properties.remove("rotation");
                properties.remove("powered");
                return Blocks.SKULL.getDefaultState().withProperty(BlockSkull.FACING, EnumFacing.UP);
            case "snow":
                return properties.containsKey("layers") ? Blocks.SNOW_LAYER.getDefaultState() : null;
            case "dark_oak_log":
                return Blocks.LOG2.getDefaultState().withProperty(BlockNewLog.VARIANT, BlockPlanks.EnumType.DARK_OAK);
            case "dark_oak_planks":
                return Blocks.PLANKS.getDefaultState().withProperty(BlockPlanks.VARIANT, BlockPlanks.EnumType.DARK_OAK);
            default:
                EnumDyeColor color = dyeColor(path, "_wool");
                if (color != null) return Blocks.WOOL.getDefaultState().withProperty(BlockColored.COLOR, color);
                color = dyeColor(path, "_carpet");
                if (color != null) return Blocks.CARPET.getDefaultState().withProperty(BlockCarpet.COLOR, color);
                color = dyeColor(path, "_terracotta");
                if (color != null) return Blocks.STAINED_HARDENED_CLAY.getDefaultState().withProperty(BlockColored.COLOR, color);
                color = dyeColor(path, "_stained_glass");
                return color == null ? null : Blocks.STAINED_GLASS.getDefaultState().withProperty(BlockStainedGlass.COLOR, color);
        }
    }

    private static IBlockState legacySlabState(Map<String, String> properties, BlockStoneSlab.EnumType variant) {
        String type = properties.remove("type");
        if (type != null && !"double".equals(type)) properties.put("half", type);
        return ("double".equals(type) ? Blocks.DOUBLE_STONE_SLAB : Blocks.STONE_SLAB).getDefaultState()
                .withProperty(BlockStoneSlab.VARIANT, variant);
    }

    private static EnumDyeColor dyeColor(String path, String suffix) {
        if (!path.endsWith(suffix)) return null;
        String name = path.substring(0, path.length() - suffix.length());
        return "light_gray".equals(name) ? EnumDyeColor.SILVER : BlockColored.COLOR.parseValue(name).orNull();
    }

    private static boolean isBoolean(String value) {
        return "false".equals(value) || "true".equals(value);
    }

    private static boolean takeBoolean(Map<String, String> properties, String key) {
        String value = properties.remove(key);
        if (value != null && !isBoolean(value)) throw new IllegalArgumentException("Invalid property " + key + "=" + value);
        return "true".equals(value);
    }

    static IProperty<?> property(IBlockState state, String name) {
        IProperty<?> property = state.getBlock().getBlockState().getProperty(name);
        if (property == null && "signal_fire".equals(name)) property = state.getBlock().getBlockState().getProperty("signal");
        if (property == null && "variant".equals(name)
                && (state.getBlock() instanceof BlockSandStone || state.getBlock() instanceof BlockRedSandstone)) {
            property = state.getBlock().getBlockState().getProperty("type");
        }
        return property;
    }

    private static String propertyValue(IBlockState state, String property, String value) {
        if (state.getBlock() instanceof BlockFutureWall && ("north".equals(property) || "east".equals(property)
                || "south".equals(property) || "west".equals(property))) {
            if ("none".equals(value)) return "false";
            if ("low".equals(value) || "tall".equals(value)) return "true";
        }
        if ("variant".equals(property)
                && (state.getBlock() instanceof BlockSandStone || state.getBlock() instanceof BlockRedSandstone)) {
            String material = state.getBlock() instanceof BlockRedSandstone ? "red_sandstone" : "sandstone";
            if ("smooth".equals(value) || "chiseled".equals(value)) return value + "_" + material;
            if ("default".equals(value)) return material;
        }
        return value;
    }

    private static ResourceLocation materialId(ResourceLocation id) {
        if (!"minecraft".equals(id.getResourceDomain()) || Block.REGISTRY.containsKey(id)) return id;
        switch (id.getResourcePath()) {
            case "cave_air": return new ResourceLocation("minecraft:air");
            case "grass_block": return new ResourceLocation("minecraft:grass");
            case "oak_trapdoor": return new ResourceLocation("minecraft:trapdoor");
            case "oak_door": return new ResourceLocation("minecraft:wooden_door");
            case "oak_fence": return new ResourceLocation("minecraft:fence");
            case "magma_block": return new ResourceLocation("minecraft:magma");
            case "piston_head": return new ResourceLocation("minecraft:piston_extension");
            case "light_gray_glazed_terracotta": return new ResourceLocation("minecraft:silver_glazed_terracotta");
            default:
                ResourceLocation local = new ResourceLocation("farmers_future_delight", id.getResourcePath());
                return FFDItems.localBlock(local) == null ? id : local;
        }
    }

    static NBTTagCompound tileData(World world, IBlockState state, NBTTagCompound data) {
        if (data == null) return null;
        TileEntity tile = state.getBlock().createTileEntity(world, state);
        if (tile == null) return null;
        NBTTagCompound result = data.copy();
        result.setString("id", tile.writeToNBT(new NBTTagCompound()).getString("id"));
        normalizeItems(result);
        tile.readFromNBT(result);
        if (result.hasKey("Items", 9)) {
            NBTTagList items = result.getTagList("Items", 10);
            IItemHandler handler = tile.getCapability(CapabilityItemHandler.ITEM_HANDLER_CAPABILITY, null);
            for (int index = 0; index < items.tagCount(); index++) {
                NBTTagCompound entry = items.getCompoundTagAt(index);
                int slot = entry.getByte("Slot") & 255;
                ItemStack stack = new ItemStack(entry);
                if (tile instanceof IInventory && slot < ((IInventory) tile).getSizeInventory()) {
                    ((IInventory) tile).setInventorySlotContents(slot, stack);
                } else if (handler instanceof IItemHandlerModifiable && slot < handler.getSlots()) {
                    ((IItemHandlerModifiable) handler).setStackInSlot(slot, stack);
                }
            }
        }
        return tile.writeToNBT(result);
    }

    static NBTTagCompound templateTileData(World world, IBlockState state, NBTTagCompound palette,
                                           NBTTagCompound data, boolean replaced) {
        String name = paletteName(palette);
        NBTTagCompound properties = paletteProperties(palette);
        if ("minecraft:note_block".equals(name)) {
            NBTTagCompound result = data == null ? new NBTTagCompound() : data.copy();
            result.setByte("note", (byte) (properties.hasKey("note", 8) ? Integer.parseInt(properties.getString("note")) : 0));
            result.setBoolean("powered", "true".equals(properties.getString("powered")));
            return tileData(world, state, result);
        }
        if ("minecraft:skeleton_skull".equals(name)) {
            NBTTagCompound result = data == null ? new NBTTagCompound() : data.copy();
            result.setByte("SkullType", (byte) 0);
            result.setByte("Rot", (byte) (properties.hasKey("rotation", 8) ? Integer.parseInt(properties.getString("rotation")) : 0));
            return tileData(world, state, result);
        }
        if (data != null && "minecraft:furnace".equals(name) && properties.hasKey("lit", 8)) {
            NBTTagCompound result = data.copy();
            result.setShort("BurnTime", data.getShort("lit_time_remaining"));
            result.setShort("CookTime", data.getShort("cooking_time_spent"));
            result.setShort("CookTimeTotal", data.getShort("cooking_total_time"));
            return tileData(world, state, result);
        }
        return replaced ? tileData(world, state, data) : data;
    }

    static String paletteName(NBTTagCompound palette) {
        return palette.hasKey("Name", 8) ? palette.getString("Name") : palette.getString("id");
    }

    static NBTTagCompound paletteProperties(NBTTagCompound palette) {
        return palette.hasKey("Properties", 10) ? palette.getCompoundTag("Properties") : palette.getCompoundTag("properties");
    }

    private static void normalizeItems(NBTTagCompound data) {
        NBTTagList items = data.getTagList("Items", 10);
        for (int index = 0; index < items.tagCount(); index++) {
            NBTTagCompound entry = items.getCompoundTagAt(index);
            if (!entry.hasKey("Count", 1) && entry.hasKey("count", 3)) {
                entry.setByte("Count", (byte) Math.min(127, Math.max(0, entry.getInteger("count"))));
            }
            ResourceLocation item = new ResourceLocation(entry.getString("id"));
            if ("minecraft".equals(item.getResourceDomain()) && !Item.REGISTRY.containsKey(item)) {
                ResourceLocation local = new ResourceLocation("farmers_future_delight", item.getResourcePath());
                if (Item.REGISTRY.containsKey(local)) entry.setString("id", local.toString());
            }
        }
    }

    static Set<IProperty<?>> matchedProperties(String encoded, IBlockState state) {
        Set<IProperty<?>> properties = new HashSet<>();
        int opening = encoded.indexOf('[');
        ResourceLocation id = new ResourceLocation(opening < 0 ? encoded : encoded.substring(0, opening));
        if (!id.equals(state.getBlock().getRegistryName())) {
            for (String name : new String[] {"variant", "type", "color", "damage"}) {
                IProperty<?> property = property(state, name);
                if (property != null) properties.add(property);
            }
        }
        if (opening >= 0) {
            for (String assignment : encoded.substring(opening + 1, encoded.length() - 1).split(",")) {
                if (assignment.isEmpty()) continue;
                String name = assignment.split("=", 2)[0];
                IProperty<?> property = property(state, "type".equals(name) && state.getBlock() instanceof BlockStoneSlab
                        ? "half" : name);
                if (property != null) properties.add(property);
            }
        }
        return properties;
    }

    private static <Value extends Comparable<Value>> IBlockState withProperty(
            IBlockState state, IProperty<Value> property, String value) {
        com.google.common.base.Optional<Value> parsed = property.parseValue(value);
        if (!parsed.isPresent()) throw new IllegalArgumentException("Invalid property " + property.getName() + "=" + value);
        return state.withProperty(property, parsed.get());
    }

    private static IBlockState fallback(Block block, Map<String, String> properties) {
        if (block == FFDStoneDecor.SMOOTH_STONE) return Blocks.DOUBLE_STONE_SLAB.getStateFromMeta(8);
        if (block == FFDStoneDecor.SMOOTH_SANDSTONE) return Blocks.SANDSTONE.getStateFromMeta(2);
        if (block == FFDStoneDecor.SMOOTH_RED_SANDSTONE) return Blocks.RED_SANDSTONE.getStateFromMeta(2);
        if (block == FFDStoneDecor.SMOOTH_QUARTZ) return Blocks.QUARTZ_BLOCK.getDefaultState();
        for (FFDStoneDecor.Entry entry : FFDStoneDecor.entries()) {
            if (block != entry.stairs && block != entry.slab && block != entry.doubleSlab) continue;
            Block material = entry.material;
            if (material == FFDStoneDecor.SMOOTH_SANDSTONE) material = Blocks.SANDSTONE;
            if (material == FFDStoneDecor.SMOOTH_RED_SANDSTONE) material = Blocks.RED_SANDSTONE;
            if (material == FFDStoneDecor.SMOOTH_QUARTZ) material = Blocks.QUARTZ_BLOCK;
            if (block == entry.stairs) {
                return (material == Blocks.SANDSTONE ? Blocks.SANDSTONE_STAIRS
                        : material == Blocks.RED_SANDSTONE ? Blocks.RED_SANDSTONE_STAIRS
                        : material == Blocks.QUARTZ_BLOCK ? Blocks.QUARTZ_STAIRS
                        : material == Blocks.RED_NETHER_BRICK ? Blocks.NETHER_BRICK_STAIRS
                        : material == Blocks.MOSSY_COBBLESTONE ? Blocks.STONE_STAIRS
                        : Blocks.STONE_BRICK_STAIRS).getDefaultState();
            }
            boolean doubled = block == entry.doubleSlab;
            if (material == Blocks.RED_SANDSTONE) return (doubled ? Blocks.DOUBLE_STONE_SLAB2 : Blocks.STONE_SLAB2).getDefaultState();
            int metadata = material == Blocks.SANDSTONE ? 1 : material == Blocks.QUARTZ_BLOCK ? 7
                    : material == Blocks.RED_NETHER_BRICK ? 6 : material == Blocks.MOSSY_COBBLESTONE ? 3
                    : material == Blocks.STONEBRICK || material == Blocks.END_BRICKS ? 5 : 0;
            return (doubled ? Blocks.DOUBLE_STONE_SLAB : Blocks.STONE_SLAB).getStateFromMeta(metadata);
        }
        if (FFDStoneDecor.contains(block)) return Blocks.COBBLESTONE_WALL.getDefaultState();
        if (block == FFDBlocks.BARREL) return Blocks.CHEST.getDefaultState();
        if (block == FFDBlocks.SMOKER || block == FFDBlocks.BLAST_FURNACE) return Blocks.FURNACE.getDefaultState();
        if (block == FFDBlocks.LANTERN) return Blocks.GLOWSTONE.getDefaultState();
        if (block == FFDBlocks.CAMPFIRE) return Blocks.LOG.getDefaultState();
        if (block == FFDBlocks.BELL) return Blocks.GOLD_BLOCK.getDefaultState();
        if (block == FFDBlocks.COMPOSTER) return Blocks.CAULDRON.getDefaultState();
        if (block == FFDBlocks.LECTERN) return Blocks.BOOKSHELF.getDefaultState();
        if (block == FFDBlocks.GRINDSTONE) return Blocks.ANVIL.getDefaultState();
        if (block == FFDBlocks.STONECUTTER || block == FFDBlocks.CARTOGRAPHY_TABLE
                || block == FFDBlocks.FLETCHING_TABLE || block == FFDBlocks.SMITHING_TABLE
                || block == FFDBlocks.LOOM) return Blocks.CRAFTING_TABLE.getDefaultState();
        if (block == FFDBlocks.BLUE_ICE) return Blocks.PACKED_ICE.getDefaultState();
        if (block == FFDBlocks.PUMPKIN) return Blocks.PUMPKIN.getDefaultState();
        if (block == FFDBlocks.SEA_PICKLE) {
            return ("false".equals(properties.get("waterlogged")) ? Blocks.AIR : Blocks.WATER).getDefaultState();
        }
        if (block == FFDBlocks.SEAGRASS || block == FFDBlocks.TALL_SEAGRASS || block == FFDBlocks.KELP
                || block == FFDBlocks.KELP_PLANT || block == FFDBlocks.KELP_YOUNG) return Blocks.WATER.getDefaultState();
        if (block == FFDBlocks.CORNFLOWER || block == FFDBlocks.LILY_OF_THE_VALLEY
                || block == FFDBlocks.WITHER_ROSE) return Blocks.RED_FLOWER.getDefaultState();
        for (int index = 0; index < FFDBlocks.WOODS.length; index++) {
            if (block == FFDBlocks.WOODS[index] || block == FFDBlocks.STRIPPED_LOGS[index]
                    || block == FFDBlocks.STRIPPED_WOODS[index]) {
                int metadata = index < 4 ? index : index - 4;
                if (block != FFDBlocks.STRIPPED_LOGS[index]) metadata |= 12;
                return (index < 4 ? Blocks.LOG : Blocks.LOG2).getStateFromMeta(metadata);
            }
        }
        for (Block candidate : FFDBlocks.OVERWORLD_TRAPDOORS) {
            if (block == candidate) return Blocks.TRAPDOOR.getDefaultState();
        }
        for (Block candidate : FFDBlocks.OVERWORLD_BUTTONS) {
            if (block == candidate) return Blocks.WOODEN_BUTTON.getDefaultState();
        }
        for (Block candidate : FFDBlocks.OVERWORLD_PRESSURE_PLATES) {
            if (block == candidate) return Blocks.WOODEN_PRESSURE_PLATE.getDefaultState();
        }
        for (Block candidate : FFDBlocks.WOOD_STANDING_SIGNS) {
            if (block == candidate) return Blocks.STANDING_SIGN.getDefaultState();
        }
        for (Block candidate : FFDBlocks.WOOD_WALL_SIGNS) {
            if (block == candidate) return Blocks.WALL_SIGN.getDefaultState();
        }
        return null;
    }
}
