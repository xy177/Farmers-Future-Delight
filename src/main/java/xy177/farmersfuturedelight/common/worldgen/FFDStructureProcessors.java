package xy177.farmersfuturedelight.common.worldgen;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.block.Block;
import net.minecraft.block.BlockDoor;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.JsonToNBT;
import net.minecraft.nbt.NBTException;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTUtil;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.gen.structure.template.PlacementSettings;
import net.minecraft.world.gen.structure.template.Template;

import javax.annotation.Nullable;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.function.BiPredicate;
import java.util.function.Predicate;

final class FFDStructureProcessors {
    private static final BiPredicate<IBlockState, Random> ALWAYS_TRUE = (state, random) -> true;

    private FFDStructureProcessors() {
    }

    interface Processor {
        Template.BlockInfo apply(IBlockAccess world, BlockPos position, Template.BlockInfo block);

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

    private static final Processor[] EMPTY = new Processor[0];

    static Processor[] read(WorldServer world, JsonElement definition,
                                @Nullable Map<ResourceLocation, Processor[]> bundled) {
        if (definition == null) return EMPTY;
        if (!definition.isJsonPrimitive()) {
            return parse(definition.isJsonArray() ? definition.getAsJsonArray()
                : definition.getAsJsonObject().getAsJsonArray("processors"));
        }
        ResourceLocation id = new ResourceLocation(definition.getAsString());
        if ("minecraft:empty".equals(id.toString())) return EMPTY;
        File root = new File(world.getSaveHandler().getWorldDirectory(), "data/ffd_processor_lists");
        return readNamed(root, id, definition.getAsJsonPrimitive().isString() ? bundled : null);
    }

    static Processor[] readNamed(File root, ResourceLocation id,
                                     @Nullable Map<ResourceLocation, Processor[]> bundled) {
        String path = id.getResourcePath();
        if (path.startsWith("/") || path.contains("..") || path.contains("\\")
            || ".".equals(id.getResourceDomain()) || "..".equals(id.getResourceDomain())) {
            throw new IllegalArgumentException("Invalid processor list " + id);
        }
        boolean cacheable = bundled != null && !root.isDirectory();
        if (cacheable) {
            Processor[] cached = bundled.get(id);
            if (cached != null) return cached;
        }
        File file = new File(root, id.getResourceDomain() + "/" + path + ".json");
        boolean custom = file.isFile();
        JsonObject object;
        try (InputStream input = custom ? Files.newInputStream(file.toPath())
            : FFDStructureProcessors.class.getResourceAsStream("/assets/" + id.getResourceDomain()
            + "/processor_lists/" + path + ".json")) {
            if (input == null) throw new IllegalArgumentException("Unknown processor list " + id);
            object = FFDStructureResources.readJson(input, "Oversized processor list " + id);
        } catch (IOException exception) {
            throw new IllegalArgumentException("Cannot load processor list " + id, exception);
        }
        Processor[] result = parse(object.getAsJsonArray("processors"));
        if (cacheable && !custom && !root.isDirectory()) {
            bundled.put(id, result);
        }
        return result;
    }

    private static Processor[] parse(JsonArray processors) {
        int count = processors == null ? -1 : processors.size();
        if (count < 0 || count > 128) throw new IllegalArgumentException("Invalid processor count");
        Processor[] result = new Processor[count];
        boolean capped = false;
        boolean terrain = false;
        for (int i = 0; i < count; i++) {
            Processor processor = readProcessor(processors.get(i).getAsJsonObject());
            result[i] = processor;
            capped |= processor instanceof CappedProcessor;
            terrain |= processor.readsTerrain();
        }
        if (capped && terrain) {
            throw new IllegalArgumentException("Capped structure processor requires terrain-independent rules");
        }
        return result;
    }

    static boolean hasCapped(Processor[] processors) {
        for (Processor processor : processors) if (processor instanceof CappedProcessor) return true;
        return false;
    }

    static void finalizeBlocks(Processor[] processors, IBlockAccess world, long worldSeed, BlockPos origin,
                               PlacementSettings settings, Template.BlockInfo[] blocks) {
        long seed = new Random(worldSeed).nextLong() ^ positionSeed(origin);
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

    public static Predicate<IBlockState> blockSet(JsonElement selector) {
        if (selector == null) throw new IllegalArgumentException("Missing structure block set");
        if (!selector.isJsonArray()) return blockSet(selector.getAsString());
        JsonArray entries = selector.getAsJsonArray();
        int count = entries.size();
        if (count > 1024) throw new IllegalArgumentException("Oversized structure block set");
        List<Predicate<IBlockState>> matches = new ObjectArrayList<>(count);
        for (JsonElement entry : entries) matches.add(blockSet(entry.getAsString()));
        return anyBlock(matches);
    }

    private static final class CappedProcessor implements Processor {
        private final Processor delegate;
        private final int limit;

        private CappedProcessor(Processor delegate, int limit) {
            this.delegate = delegate;
            this.limit = limit;
        }

        @Override
        public Template.BlockInfo apply(IBlockAccess world, BlockPos position, Template.BlockInfo block) {
            return block;
        }

        @Override
        public boolean readsTerrain() {
            return delegate.readsTerrain();
        }

        public void finalizeBlocks(IBlockAccess world, BlockPos origin, PlacementSettings settings,
                                    Template.BlockInfo[] blocks, long seed) {
            if (limit == 0 || blocks.length == 0) return;
            Random random = new Random(seed);
            int[] order = new int[blocks.length];
            for (int index = 0; index < order.length; index++) order[index] = index;
            for (int index = order.length - 1; index > 0; index--) {
                int other = random.nextInt(index + 1);
                int entry = order[index];
                order[index] = order[other];
                order[other] = entry;
            }
            int remaining = limit;
            for (int index : order) {
                Template.BlockInfo block = blocks[index];
                if (block == null) continue;
                BlockPos position = origin.add(Template.transformedBlockPos(settings, block.pos));
                Template.BlockInfo result = delegate.apply(world, position, block);
                if (result == null || result == block) continue;
                blocks[index] = result;
                if (--remaining == 0) break;
            }
        }
    }

    public static Predicate<IBlockState> blockSet(String... selectors) {
        List<Predicate<IBlockState>> matches = new ObjectArrayList<>(selectors.length);
        for (String selector : selectors) matches.add(blockMatch(selector));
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

    private static final class RuleProcessor implements Processor {
        private final Rule[] rules;
        private final boolean readsTerrain;
        private final Block commonInput;

        private RuleProcessor(JsonObject definition) {
            JsonArray entries = definition.getAsJsonArray("rules");
            int count = entries == null ? -1 : entries.size();
            if (count < 0 || count > 1024) throw new IllegalArgumentException("Invalid structure rules");
            rules = new Rule[count];
            boolean needsTerrain = false;
            Block shared = null;
            for (int i = 0; i < rules.length; i++) {
                Rule rule = new Rule(entries.get(i).getAsJsonObject());
                rules[i] = rule;
                needsTerrain |= rule.location != ALWAYS_TRUE;
                Block input = rule.input instanceof BlockTest ? ((BlockTest) rule.input).expected.getBlock() : null;
                if (i == 0) shared = input;
                else if (shared != input) shared = null;
            }
            readsTerrain = needsTerrain;
            commonInput = shared;
        }

        @Override
        public boolean readsTerrain() {
            return readsTerrain;
        }

        @Override
        public Template.BlockInfo apply(IBlockAccess world, BlockPos position, Template.BlockInfo block) {
            IBlockState location = readsTerrain ? world.getBlockState(position) : null;
            if (commonInput != null && !matchesBlock(block.blockState.getBlock(), commonInput)) return block;
            Random random = random(position);
            for (Rule rule : rules) {
                if (!rule.input.test(block.blockState, random) || !rule.location.test(location, random)
                    || !rule.position.test(block.pos, random)) continue;
                NBTTagCompound data = block.tileentityData;
                boolean convert = rule.appendLoot != null || rule.output.getBlock() != block.blockState.getBlock();
                if (rule.appendLoot != null) {
                    data = data == null ? new NBTTagCompound() : data.copy();
                    data.setString("LootTable", rule.appendLoot.toString());
                    data.setLong("LootTableSeed", random.nextLong());
                    data = tileData(world, rule.output, data);
                    if (data == null) throw new IllegalArgumentException(
                        "Loot processor output has no tile entity " + rule.output.getBlock());
                } else if (rule.output.getBlock() != block.blockState.getBlock()) {
                    data = tileData(world, rule.output, data);
                }
                if (rule.output.equals(block.blockState) && Objects.equals(data, block.tileentityData)) return block;
                if (!(world instanceof World) && data != null && (convert || block instanceof PlannedTile)) {
                    PlannedTile tile = new PlannedTile(block.pos, rule.output, data, block);
                    if (convert) tile.append(rule);
                    return tile;
                }
                return new Template.BlockInfo(block.pos, rule.output, data);
            }
            return block;
        }
    }

    private static NBTTagCompound tileData(IBlockAccess level, IBlockState state, NBTTagCompound data) {
        if (level instanceof World) return FFDStructureBlockStates.tileData((World) level, state, data);
        return state.getBlock().hasTileEntity(state) ? data : null;
    }

    private static final class PlannedTile extends Template.BlockInfo {
        private final NBTTagCompound input;
        private final NBTTagList steps;

        private PlannedTile(BlockPos pos, IBlockState state, NBTTagCompound data, Template.BlockInfo previous) {
            super(pos, state, data);
            if (previous instanceof PlannedTile) {
                PlannedTile prior = (PlannedTile) previous;
                input = prior.input;
                steps = prior.steps;
            } else {
                input = previous.tileentityData;
                steps = new NBTTagList();
            }
        }

        private void append(Rule rule) {
            NBTTagCompound step = new NBTTagCompound();
            step.setTag("State", rule.tileState);
            if (rule.appendLoot != null) {
                step.setString("LootTable", rule.appendLoot.toString());
                step.setLong("LootTableSeed", tileentityData.getLong("LootTableSeed"));
            }
            steps.appendTag(step);
        }
    }

    static Template.BlockInfo at(Template.BlockInfo block, BlockPos pos, IBlockState state) {
        return block instanceof PlannedTile ? new PlannedTile(pos, state, block.tileentityData, block)
                : new Template.BlockInfo(pos, state, block.tileentityData);
    }

    static void writeTile(Template.BlockInfo block, NBTTagCompound payload) {
        if (block instanceof PlannedTile) {
            PlannedTile tile = (PlannedTile) block;
            payload.setTag("Data", tile.input == null ? new NBTTagCompound() : tile.input.copy());
            payload.setTag("TileSteps", tile.steps);
        } else payload.setTag("Data", block.tileentityData.copy());
    }

    static NBTTagCompound applyTileSteps(World world, NBTTagCompound tag, NBTTagList steps) {
        for (int i = 0, count = steps.tagCount(); i < count; i++) {
            NBTTagCompound step = steps.getCompoundTagAt(i);
            IBlockState state = NBTUtil.readBlockState(step.getCompoundTag("State"));
            if (step.hasKey("LootTable", 8)) {
                tag.setString("LootTable", step.getString("LootTable"));
                if (step.hasKey("LootTableSeed", 99)) tag.setLong("LootTableSeed", step.getLong("LootTableSeed"));
                else tag.removeTag("LootTableSeed");
            }
            tag = FFDStructureBlockStates.tileData(world, state, tag);
            if (tag == null) throw new IllegalStateException("Unsupported processor tile " + state);
        }
        return tag;
    }

    public static Predicate<IBlockState> anyBlock(List<Predicate<IBlockState>> matches) {
        return state -> {
            Object[] matchArray = matches instanceof ObjectArrayList ? ((ObjectArrayList<?>) matches).elements() : null;
            int matchCount = matches.size();
            for (int matchIndex = 0; matchIndex < matchCount; matchIndex++) {
                Predicate<IBlockState> match = matchArray == null ? matches.get(matchIndex) : (Predicate<IBlockState>) matchArray[matchIndex];
                if (match.test(state)) return true;
            }
            return false;
        };
    }

    public static Random random(BlockPos position) {
        return new Random(positionSeed(position));
    }

    public static long positionSeed(BlockPos position) {
        long seed = (position.getX() * 3129871L) ^ (long) position.getZ() * 116129781L ^ position.getY();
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
        return new BlockTest(encoded, randomized, chance);
    }

    public static Predicate<IBlockState> blockMatch(String encoded) {
        return new BlockTest(encoded, false, 1.0F)::matches;
    }

    private static boolean matchesBlock(Block actual, Block expected) {
        return actual == expected || actual == Blocks.FLOWING_WATER && expected == Blocks.WATER;
    }

    private static final class BlockTest implements BiPredicate<IBlockState, Random> {
        private final IBlockState expected;
        private final IProperty<?>[] properties;
        private final boolean randomized;
        private final float chance;

        BlockTest(String encoded, boolean randomized, float chance) {
            expected = FFDJigsawPlacement.parseFinalState(encoded);
            properties = FFDStructureBlockStates.matchedProperties(encoded, expected).toArray(new IProperty<?>[0]);
            this.randomized = randomized;
            this.chance = chance;
        }

        private boolean matches(IBlockState state) {
            if (!matchesBlock(state.getBlock(), expected.getBlock())) return false;
            for (IProperty<?> property : properties) {
                if (!state.getValue(property).equals(expected.getValue(property))) return false;
            }
            return true;
        }

        @Override
        public boolean test(IBlockState state, Random random) {
            return matches(state) && (!randomized || random.nextFloat() < chance);
        }
    }

    public static String stateString(JsonElement definition) {
        if (definition.isJsonPrimitive()) return definition.getAsString();
        try {
            return FFDJigsawPlacement.stateString(JsonToNBT.getTagFromJson(definition.toString()));
        } catch (NBTException exception) {
            throw new IllegalArgumentException("Invalid structure processor block state " + definition, exception);
        }
    }

    private static final class Rule {
        private final BiPredicate<IBlockState, Random> input;
        private final BiPredicate<IBlockState, Random> location;
        private final BiPredicate<BlockPos, Random> position;
        private final IBlockState output;
        private final NBTTagCompound tileState;
        private final ResourceLocation appendLoot;

        private Rule(JsonObject definition) {
            input = predicate(definition.getAsJsonObject("input_predicate"));
            location = predicate(definition.getAsJsonObject("location_predicate"));
            position = positionPredicate(definition.getAsJsonObject("position_predicate"));
            output = FFDJigsawPlacement.parseFinalState(stateString(definition.get("output_state")));
            tileState = output.getBlock().hasTileEntity(output) ? NBTUtil.writeBlockState(new NBTTagCompound(), output) : null;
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
        EnumFacing.Axis axis = definition.has("axis")
                ? EnumFacing.Axis.byName(definition.get("axis").getAsString()) : EnumFacing.Axis.Y;
        int minimum = definition.has("min_dist") ? definition.get("min_dist").getAsInt() : 0;
        int maximum = definition.has("max_dist") ? definition.get("max_dist").getAsInt() : 0;
        float low = definition.has("min_chance") ? definition.get("min_chance").getAsFloat() : 0.0F;
        float high = definition.has("max_chance") ? definition.get("max_chance").getAsFloat() : 0.0F;
        if (axis == null || minimum >= maximum || !Float.isFinite(low) || !Float.isFinite(high)
                || low < 0 || high < 0 || low > 1 || high > 1) {
            throw new IllegalArgumentException("Invalid structure position predicate");
        }
        return (position, random) -> {
            int distance = Math.abs(axis == EnumFacing.Axis.X ? position.getX()
                    : axis == EnumFacing.Axis.Z ? position.getZ() : position.getY());
            float progress = Math.max(0.0F, Math.min(1.0F, (float) (distance - minimum) / (maximum - minimum)));
            return random.nextFloat() <= low + (high - low) * progress;
        };
    }
}
