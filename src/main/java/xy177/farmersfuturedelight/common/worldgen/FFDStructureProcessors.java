package xy177.farmersfuturedelight.common.worldgen;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Random;
import java.util.function.BiPredicate;
import java.util.function.Predicate;
import net.minecraft.block.BlockDoor;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.state.IBlockState;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.gen.structure.template.PlacementSettings;
import net.minecraft.world.gen.structure.template.Template;

final class FFDStructureProcessors {
    private static final BiPredicate<IBlockState, Random> ALWAYS_TRUE = (state, random) -> true;

    private FFDStructureProcessors() {
    }

    interface Processor {
        Template.BlockInfo apply(World world, BlockPos position, Template.BlockInfo block);

        default boolean readsTerrain() {
            return false;
        }
    }

    private interface TerrainProcessor extends Processor {
        @Override
        default boolean readsTerrain() {
            return true;
        }
    }

    static List<Processor> read(WorldServer world, JsonElement definition) {
        List<Processor> result = new ArrayList<>();
        if (definition == null) return result;
        JsonArray processors;
        if (definition.isJsonArray()) processors = definition.getAsJsonArray();
        else {
            JsonObject object;
            if (definition.isJsonPrimitive()) {
                ResourceLocation id = new ResourceLocation(definition.getAsString());
                if ("minecraft:empty".equals(id.toString())) return result;
                String path = id.getResourcePath();
                if (path.startsWith("/") || path.contains("..") || path.contains("\\")
                        || ".".equals(id.getResourceDomain()) || "..".equals(id.getResourceDomain())) {
                    throw new IllegalArgumentException("Invalid processor list " + id);
                }
                File root = new File(world.getSaveHandler().getWorldDirectory(), "data/ffd_processor_lists");
                File file = new File(root, id.getResourceDomain() + "/" + path + ".json");
                try (InputStream input = file.isFile() ? new FileInputStream(file)
                        : FFDStructureProcessors.class.getResourceAsStream("/assets/" + id.getResourceDomain()
                                + "/processor_lists/" + path + ".json")) {
                    if (input == null) throw new IllegalArgumentException("Unknown processor list " + id);
                    object = FFDStructureResources.readJson(input, "Oversized processor list " + id);
                } catch (IOException exception) {
                    throw new IllegalArgumentException("Cannot load processor list " + id, exception);
                }
            } else object = definition.getAsJsonObject();
            processors = object.getAsJsonArray("processors");
        }
        if (processors == null || processors.size() > 128) throw new IllegalArgumentException("Invalid processor count");
        for (JsonElement entry : processors) result.add(readProcessor(entry.getAsJsonObject()));
        if (hasCapped(result) && result.stream().anyMatch(Processor::readsTerrain)) {
            throw new IllegalArgumentException("Capped structure processor requires terrain-independent rules");
        }
        return result;
    }

    static boolean hasCapped(List<Processor> processors) {
        return processors.stream().anyMatch(CappedProcessor.class::isInstance);
    }

    static void finalizeBlocks(List<Processor> processors, World world, BlockPos origin,
                               PlacementSettings settings, List<Template.BlockInfo> blocks) {
        long seed = new Random(world.getSeed()).nextLong() ^ positionSeed(origin);
        for (Processor processor : processors) {
            if (processor instanceof CappedProcessor) {
                ((CappedProcessor) processor).finalizeBlocks(world, origin, settings, blocks, seed);
            }
        }
    }

    public static Processor readProcessor(JsonObject processor) {
        String type = processor.get("processor_type").getAsString();
        if ("minecraft:block_rot".equals(type)) {
            float integrity = processor.get("integrity").getAsFloat();
            if (!Float.isFinite(integrity) || integrity < 0.0F || integrity > 1.0F) {
                throw new IllegalArgumentException("Invalid block rot integrity");
            }
            Predicate<IBlockState> rottable = processor.has("rottable_blocks")
                    ? blockSet(processor.get("rottable_blocks")) : state -> true;
            return (level, position, block) -> {
                if (rottable.test(block.blockState) && random(position).nextFloat() > integrity) return null;
                return block;
            };
        }
        if ("minecraft:protected_blocks".equals(type)) {
            Predicate<IBlockState> protectedBlocks = blockSet(processor.get("value"));
            return (TerrainProcessor) (level, position, block) ->
                    protectedBlocks.test(level.getBlockState(position)) ? null : block;
        }
        if ("minecraft:capped".equals(type)) {
            int limit = processor.get("limit").getAsInt();
            JsonObject delegate = processor.getAsJsonObject("delegate");
            if (limit < 0 || limit > 4096 || delegate == null
                    || !"minecraft:rule".equals(delegate.get("processor_type").getAsString())) {
                throw new IllegalArgumentException("Invalid capped structure processor");
            }
            return new CappedProcessor(new RuleProcessor(delegate), limit);
        }
        if ("minecraft:rule".equals(type)) return new RuleProcessor(processor);
        throw new IllegalArgumentException("Unsupported structure processor " + type);
    }

    private static final class RuleProcessor implements Processor {
        private final List<Rule> rules = new ArrayList<>();
        private final boolean readsTerrain;

        private RuleProcessor(JsonObject definition) {
            JsonArray entries = definition.getAsJsonArray("rules");
            if (entries == null || entries.size() > 1024) throw new IllegalArgumentException("Invalid structure rules");
            for (JsonElement entry : entries) rules.add(new Rule(entry.getAsJsonObject()));
            readsTerrain = rules.stream().anyMatch(rule -> rule.location != ALWAYS_TRUE);
        }

        @Override
        public boolean readsTerrain() {
            return readsTerrain;
        }

        @Override
        public Template.BlockInfo apply(World world, BlockPos position, Template.BlockInfo block) {
            Random random = random(position);
            IBlockState location = readsTerrain ? world.getBlockState(position) : null;
            for (Rule rule : rules) {
                if (!rule.input.test(block.blockState, random) || !rule.location.test(location, random)
                        || !rule.position.test(block.pos, random)) continue;
                NBTTagCompound data = block.tileentityData;
                if (rule.appendLoot != null) {
                    data = data == null ? new NBTTagCompound() : data.copy();
                    data.setString("LootTable", rule.appendLoot.toString());
                    data.setLong("LootTableSeed", random.nextLong());
                    data = FFDStructureBlockStates.tileData(world, rule.output, data);
                    if (data == null) throw new IllegalArgumentException(
                            "Loot processor output has no tile entity " + rule.output.getBlock());
                } else if (rule.output.getBlock() != block.blockState.getBlock()) {
                    data = FFDStructureBlockStates.tileData(world, rule.output, data);
                }
                if (rule.output.equals(block.blockState) && Objects.equals(data, block.tileentityData)) return block;
                return new Template.BlockInfo(block.pos, rule.output, data);
            }
            return block;
        }
    }

    private static final class CappedProcessor implements Processor {
        private final Processor delegate;
        private final int limit;

        private CappedProcessor(Processor delegate, int limit) {
            this.delegate = delegate;
            this.limit = limit;
        }

        @Override
        public Template.BlockInfo apply(World world, BlockPos position, Template.BlockInfo block) {
            return block;
        }

        @Override
        public boolean readsTerrain() {
            return delegate.readsTerrain();
        }

        public void finalizeBlocks(World world, BlockPos origin, PlacementSettings settings,
                                    List<Template.BlockInfo> blocks, long seed) {
            if (limit == 0 || blocks.isEmpty()) return;
            Random random = new Random(seed);
            int[] order = new int[blocks.size()];
            for (int index = 0; index < order.length; index++) order[index] = index;
            for (int index = order.length - 1; index > 0; index--) {
                int other = random.nextInt(index + 1);
                int entry = order[index];
                order[index] = order[other];
                order[other] = entry;
            }
            int remaining = limit;
            for (int index : order) {
                Template.BlockInfo block = blocks.get(index);
                if (block == null) continue;
                BlockPos position = origin.add(Template.transformedBlockPos(settings, block.pos));
                Template.BlockInfo result = delegate.apply(world, position, block);
                if (result == null || result == block) continue;
                blocks.set(index, result);
                if (--remaining == 0) break;
            }
        }
    }

    public static Predicate<IBlockState> blockSet(JsonElement selector) {
        if (selector == null) throw new IllegalArgumentException("Missing structure block set");
        if (!selector.isJsonArray()) return blockSet(selector.getAsString());
        JsonArray entries = selector.getAsJsonArray();
        if (entries.size() > 1024) throw new IllegalArgumentException("Oversized structure block set");
        List<Predicate<IBlockState>> matches = new ArrayList<>();
        for (JsonElement entry : entries) matches.add(blockSet(entry.getAsString()));
        return anyBlock(matches);
    }

    public static Predicate<IBlockState> blockSet(String selector) {
        if ("#minecraft:doors".equals(selector)) return state -> state.getBlock() instanceof BlockDoor;
        if ("#minecraft:features_cannot_replace".equals(selector)) {
            return blockSet("minecraft:bedrock", "minecraft:mob_spawner", "minecraft:chest",
                    "minecraft:end_portal_frame", "minecraft:reinforced_deepslate");
        }
        if ("#minecraft:ancient_city_replaceable".equals(selector)) {
            return blockSet("minecraft:deepslate", "minecraft:deepslate_bricks", "minecraft:deepslate_tiles",
                    "minecraft:deepslate_brick_slab", "minecraft:deepslate_tile_slab", "minecraft:deepslate_brick_stairs",
                    "minecraft:deepslate_brick_wall", "minecraft:deepslate_tile_wall", "minecraft:cobbled_deepslate",
                    "minecraft:cracked_deepslate_bricks", "minecraft:cracked_deepslate_tiles", "minecraft:gray_wool");
        }
        if ("#minecraft:trail_ruins_replaceable".equals(selector)) {
            return blockSet("minecraft:gravel");
        }
        if (selector.startsWith("#")) throw new IllegalArgumentException("Unsupported structure block tag " + selector);
        return blockMatch(selector);
    }

    public static Predicate<IBlockState> blockSet(String... selectors) {
        List<Predicate<IBlockState>> matches = new ArrayList<>();
        for (String selector : selectors) matches.add(blockMatch(selector));
        return anyBlock(matches);
    }

    public static Predicate<IBlockState> anyBlock(List<Predicate<IBlockState>> matches) {
        return state -> {
            for (Predicate<IBlockState> match : matches) if (match.test(state)) return true;
            return false;
        };
    }

    public static Random random(BlockPos position) {
        return new Random(positionSeed(position));
    }

    public static long positionSeed(BlockPos position) {
        long seed = (long) (position.getX() * 3129871) ^ (long) position.getZ() * 116129781L ^ position.getY();
        seed = seed * seed * 42317861L + seed * 11L;
        return seed >> 16;
    }

    public static BiPredicate<IBlockState, Random> predicate(JsonObject definition) {
        String type = definition.get("predicate_type").getAsString();
        if ("minecraft:always_true".equals(type)) return ALWAYS_TRUE;
        if ("minecraft:tag_match".equals(type)) {
            Predicate<IBlockState> tag = blockSet("#" + definition.get("tag").getAsString());
            return (state, random) -> tag.test(state);
        }
        if (!("minecraft:block_match".equals(type) || "minecraft:random_block_match".equals(type)
                || "minecraft:blockstate_match".equals(type))) throw new IllegalArgumentException("Unsupported structure predicate " + type);
        String encoded = stateString(definition.get("minecraft:blockstate_match".equals(type) ? "block_state" : "block"));
        boolean randomized = "minecraft:random_block_match".equals(type);
        float chance = randomized ? definition.get("probability").getAsFloat() : 1.0F;
        if (!Float.isFinite(chance) || chance < 0.0F || chance > 1.0F) throw new IllegalArgumentException("Invalid structure predicate probability");
        Predicate<IBlockState> matches = blockMatch(encoded);
        return (state, random) -> matches.test(state) && (!randomized || random.nextFloat() < chance);
    }

    public static Predicate<IBlockState> blockMatch(String encoded) {
        IBlockState expected = FFDJigsawPlacement.parseFinalState(encoded);
        java.util.Set<IProperty<?>> properties = FFDStructureBlockStates.matchedProperties(encoded, expected);
        return state -> {
            if (state.getBlock() != expected.getBlock()) {
                if (!(state.getBlock() == net.minecraft.init.Blocks.FLOWING_WATER
                        && expected.getBlock() == net.minecraft.init.Blocks.WATER)) return false;
            }
            for (IProperty<?> property : properties) {
                if (!state.getValue(property).equals(expected.getValue(property))) return false;
            }
            return true;
        };
    }

    public static String stateString(JsonElement definition) {
        if (definition.isJsonPrimitive()) return definition.getAsString();
        try {
            return FFDJigsawPlacement.stateString(net.minecraft.nbt.JsonToNBT.getTagFromJson(definition.toString()));
        } catch (net.minecraft.nbt.NBTException exception) {
            throw new IllegalArgumentException("Invalid structure processor block state " + definition, exception);
        }
    }

    private static final class Rule {
        private final BiPredicate<IBlockState, Random> input;
        private final BiPredicate<IBlockState, Random> location;
        private final BiPredicate<BlockPos, Random> position;
        private final IBlockState output;
        private final ResourceLocation appendLoot;

        private Rule(JsonObject definition) {
            input = predicate(definition.getAsJsonObject("input_predicate"));
            location = predicate(definition.getAsJsonObject("location_predicate"));
            position = positionPredicate(definition.getAsJsonObject("position_predicate"));
            output = FFDJigsawPlacement.parseFinalState(stateString(definition.get("output_state")));
            if (definition.has("block_entity_modifier")) {
                JsonObject modifier = definition.getAsJsonObject("block_entity_modifier");
                if (!"minecraft:append_loot".equals(modifier.get("type").getAsString())) {
                    throw new IllegalArgumentException("Unsupported structure block entity modifier");
                }
                appendLoot = new ResourceLocation(modifier.get("loot_table").getAsString());
            } else appendLoot = null;
        }
    }

    public static BiPredicate<BlockPos, Random> positionPredicate(JsonObject definition) {
        if (definition == null || "minecraft:always_true".equals(definition.get("predicate_type").getAsString())) {
            return (position, random) -> true;
        }
        if (!"minecraft:axis_aligned_linear_pos".equals(definition.get("predicate_type").getAsString())) {
            throw new IllegalArgumentException("Unsupported structure position predicate");
        }
        net.minecraft.util.EnumFacing.Axis axis = definition.has("axis")
                ? net.minecraft.util.EnumFacing.Axis.byName(definition.get("axis").getAsString()) : net.minecraft.util.EnumFacing.Axis.Y;
        int minimum = definition.has("min_dist") ? definition.get("min_dist").getAsInt() : 0;
        int maximum = definition.has("max_dist") ? definition.get("max_dist").getAsInt() : 0;
        float low = definition.has("min_chance") ? definition.get("min_chance").getAsFloat() : 0.0F;
        float high = definition.has("max_chance") ? definition.get("max_chance").getAsFloat() : 0.0F;
        if (axis == null || minimum >= maximum || !Float.isFinite(low) || !Float.isFinite(high)
                || low < 0 || high < 0 || low > 1 || high > 1) {
            throw new IllegalArgumentException("Invalid structure position predicate");
        }
        return (position, random) -> {
            int distance = Math.abs(axis == net.minecraft.util.EnumFacing.Axis.X ? position.getX()
                    : axis == net.minecraft.util.EnumFacing.Axis.Z ? position.getZ() : position.getY());
            float progress = Math.max(0.0F, Math.min(1.0F, (float) (distance - minimum) / (maximum - minimum)));
            return random.nextFloat() <= low + (high - low) * progress;
        };
    }
}
