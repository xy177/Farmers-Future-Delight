package xy177.farmersfuturedelight.common.worldgen;

import com.google.common.base.Optional;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import it.unimi.dsi.fastutil.objects.ReferenceOpenHashSet;
import net.minecraft.block.Block;
import net.minecraft.block.BlockBush;
import net.minecraft.block.BlockFlower;
import net.minecraft.block.BlockLeaves;
import net.minecraft.block.BlockLog;
import net.minecraft.block.BlockSapling;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraft.world.gen.feature.WorldGenBigTree;
import net.minecraft.world.gen.feature.WorldGenBirchTree;
import net.minecraft.world.gen.feature.WorldGenMegaJungle;
import net.minecraft.world.gen.feature.WorldGenMegaPineTree;
import net.minecraft.world.gen.feature.WorldGenTrees;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;
import xy177.farmersfuturedelight.common.FFDConfig;
import xy177.farmersfuturedelight.common.FFDEnumValues;
import xy177.farmersfuturedelight.common.block.BlockFutureFlower;
import xy177.farmersfuturedelight.common.block.BlockSculkShrieker;
import xy177.farmersfuturedelight.common.registry.FFDBlocks;
import xy177.farmersfuturedelight.common.registry.FFDItems;
import xy177.farmersfuturedelight.common.vibration.SculkSpread;
import xy177.farmersfuturedelight.common.world.noise.FFDFlowerNoise;
import xy177.farmersfuturedelight.core.FFDHeightHooks;

import java.util.Arrays;
import java.util.Random;
import java.util.Set;

final class FFDJigsawFeatures {
    private static final Set<String> FEATURES = new ObjectOpenHashSet<>(Arrays.asList("acacia", "oak", "pine", "spruce",
            "flower_plain", "patch_berry_bush", "patch_cactus", "patch_taiga_grass", "pile_hay", "pile_ice",
            "pile_melon", "pile_pumpkin", "pile_snow", "sculk_patch_ancient_city",
            "acacia_checked", "bamboo_in_structure", "birch_bees_002", "birch_checked", "cherry_bees_005",
            "cherry_checked", "fancy_oak_bees_002", "fancy_oak_checked", "jungle_tree", "mega_jungle_tree_checked",
            "mega_pine_checked", "mega_spruce_checked", "oak_checked", "orange_poplar", "pale_oak_checked",
            "pine_checked", "red_poplar", "spruce_checked", "spruce_on_snow", "super_birch_bees_0002", "yellow_poplar"));
    private static final FFDFlowerNoise FLOWER_NOISE = new FFDFlowerNoise(2345L);
    private static final String[] LOW_FLOWERS = {"orange_tulip", "red_tulip", "pink_tulip", "white_tulip"};
    private static final String[] HIGH_FLOWERS = {"poppy", "houstonia", "oxeye_daisy", "cornflower"};
    private static final EnumFacing[] HORIZONTAL = {EnumFacing.NORTH, EnumFacing.EAST, EnumFacing.SOUTH, EnumFacing.WEST};

    private FFDJigsawFeatures() {
    }

    static Settings capture() {
        synchronized (FFDConfig.class) {
            return new Settings();
        }
    }

    static final class Settings {
        final FFDCanopyFeatures.Settings canopy = FFDCanopyFeatures.capture();
        final IBlockState berry = FFDItems.effectiveBlockState(FFDBlocks.SWEET_BERRY_BUSH);
        final IBlockState cornflower = FFDItems.effectiveBlockState(FFDBlocks.CORNFLOWER);
        final IBlockState pumpkin = FFDItems.effectiveBlockState(FFDBlocks.PUMPKIN);
        final IBlockState blueIce = FFDItems.effectiveBlockState(FFDBlocks.BLUE_ICE);
        final WorldGenModernBamboo.Palette bamboo;
        final ReferenceOpenHashSet<Fluid> fluids = new ReferenceOpenHashSet<>();
        final ObjectOpenHashSet<String> additional = new ObjectOpenHashSet<>();

        private Settings() {
            Block block = FFDItems.effectiveBlock(FFDBlocks.BAMBOO);
            bamboo = block == null ? null : new WorldGenModernBamboo.Palette(block);
            for (Fluid fluid : FluidRegistry.getRegisteredFluids().values()) {
                if (FFDConfig.isFluidAllowed(fluid)) fluids.add(fluid);
            }
            for (String id : FFDConfig.waterloggingAdditionalBlocks) {
                if (id != null) additional.add(id.trim());
            }
        }

        boolean additional(Block block) {
            return !additional.isEmpty() && block.getRegistryName() != null
                    && additional.contains(block.getRegistryName().toString());
        }

        boolean requiresExtension(ResourceLocation feature) {
            switch (feature.getResourcePath()) {
                case "bamboo_in_structure": return bamboo != null && bamboo.block != FFDBlocks.BAMBOO;
                case "patch_berry_bush": return berry != null && berry.getBlock() != FFDBlocks.SWEET_BERRY_BUSH;
                case "flower_plain": return cornflower != null && cornflower.getBlock() != FFDBlocks.CORNFLOWER;
                default: return false;
            }
        }
    }

    static Settings settings(IBlockAccess area) {
        return area instanceof FFDFeatureBuffer ? ((FFDFeatureBuffer) area).features : null;
    }

    static void requireSupported(ResourceLocation feature) {
        if (!"minecraft".equals(feature.getResourceDomain()) || !FEATURES.contains(feature.getResourcePath())) {
            throw new IllegalArgumentException("Unsupported jigsaw feature " + feature);
        }
    }

    static int radius(ResourceLocation feature) {
        return "sculk_patch_ancient_city".equals(feature.getResourcePath()) ? 14 : 8;
    }

    static int readRadius(ResourceLocation feature) {
        return "sculk_patch_ancient_city".equals(feature.getResourcePath()) ? 16 : writeRadius(feature) + 1;
    }

    static int maximumReadRadius() {
        int radius = 0;
        for (String feature : FEATURES)
            radius = Math.max(radius, readRadius(new ResourceLocation("minecraft", feature)));
        return radius;
    }

    static int writeRadius(ResourceLocation feature) {
        String path = feature.getResourcePath();
        if (path.startsWith("pile_")) return 3;
        if (path.startsWith("patch_")) return 7;
        switch (path) {
            case "sculk_patch_ancient_city": return 15;
            case "bamboo_in_structure": return 0;
            case "oak": case "oak_checked": case "jungle_tree":
            case "birch_checked": case "birch_bees_002": case "super_birch_bees_0002": return 2;
            case "spruce": case "spruce_on_snow": case "spruce_checked": return 3;
            case "pine": case "pine_checked": return 4;
            case "mega_pine_checked": case "mega_spruce_checked": return 5;
            case "acacia": case "acacia_checked": case "flower_plain": case "pale_oak_checked": return 6;
            case "red_poplar": case "yellow_poplar": case "orange_poplar":
            case "fancy_oak_checked": case "fancy_oak_bees_002": return 7;
            case "mega_jungle_tree_checked": case "cherry_checked": case "cherry_bees_005": return 8;
            default: throw new IllegalArgumentException("Unsupported jigsaw feature " + feature);
        }
    }

    static boolean isAreaLoaded(World world, ResourceLocation feature, BlockPos position) {
        int radius = radius(feature);
        return world.isAreaLoaded(new BlockPos(position.getX() - radius, FFDHeightHooks.minY(world), position.getZ() - radius),
                new BlockPos(position.getX() + radius, FFDHeightHooks.maxYExclusive(world) - 1, position.getZ() + radius));
    }

    static boolean place(World world, ResourceLocation feature, BlockPos origin, Random random) {
        requireSupported(feature);
        if (!isAreaLoaded(world, feature, origin)) throw new IllegalArgumentException("Jigsaw feature requires loaded chunks");
        String name = feature.getResourcePath();
        if ("sculk_patch_ancient_city".equals(name)) return ancientCitySculkPatch(world, origin, random);
        if (name.startsWith("pile_")) return pile(world, origin, random, name);
        if (name.equals("oak") || name.equals("acacia") || name.equals("spruce") || name.equals("pine")) {
            return tree(world, origin, random, name);
        }
        switch (name) {
            case "acacia_checked": return tree(world, origin, random, "acacia");
            case "oak_checked": return tree(world, origin, random, "oak");
            case "pine_checked": return tree(world, origin, random, "pine");
            case "spruce_checked":
            case "spruce_on_snow": return tree(world, origin, random, "spruce");
            case "bamboo_in_structure": return WorldGenModernBamboo.generateForStructure(world, origin, random);
            case "birch_checked":
            case "birch_bees_002":
            case "super_birch_bees_0002":
                return BeeNestTreeGeneration.generate(new WorldGenBirchTree(false,
                        name.startsWith("super_")), world, random, origin, name.equals("birch_checked") ? 0.0F
                        : name.startsWith("super_") ? 0.002F : 0.02F);
            case "fancy_oak_checked":
            case "fancy_oak_bees_002":
                return BeeNestTreeGeneration.generate(new WorldGenBigTree(false),
                        world, random, origin, name.equals("fancy_oak_checked") ? 0.0F : 0.02F);
            case "cherry_checked":
            case "cherry_bees_005": return BeeNestTreeGeneration.generate(WorldGenCherryTree.INSTANCE,
                    world, random, origin, name.equals("cherry_checked") ? 0.0F : 0.05F);
            case "pale_oak_checked": return WorldGenPaleOak.generate(world, origin, random, false);
            case "red_poplar": return WorldGenPoplar.generateForStructure(world, random, origin, 0);
            case "orange_poplar": return WorldGenPoplar.generateForStructure(world, random, origin, 1);
            case "yellow_poplar": return WorldGenPoplar.generateForStructure(world, random, origin, 2);
            case "jungle_tree":
                return new WorldGenTrees(false, 4 + random.nextInt(7),
                        Blocks.LOG.getStateFromMeta(3), Blocks.LEAVES.getStateFromMeta(3), false)
                        .generate(world, random, origin);
            case "mega_jungle_tree_checked":
                return new WorldGenMegaJungle(false, 10, 20,
                        Blocks.LOG.getStateFromMeta(3), Blocks.LEAVES.getStateFromMeta(3))
                        .generate(world, random, origin);
            case "mega_pine_checked":
            case "mega_spruce_checked":
                return new WorldGenMegaPineTree(false,
                        name.equals("mega_spruce_checked")).generate(world, random, origin);
            default: break;
        }
        return patch(world, origin, random, name, null, null);
    }

    static void placePrivate(FFDFeatureBuffer area, ResourceLocation feature, BlockPos origin, long seed,
                             FFDFeature.Extensions extensions) {
        requireSupported(feature);
        String name = feature.getResourcePath();
        Settings settings = area.features;
        Random random = new Random(seed);
        if (name.startsWith("pile_")) {
            pile(area, origin, random, name);
        } else if (name.startsWith("patch_") || "flower_plain".equals(name)) {
            patch(area, origin, random, name, settings, extensions);
        } else {
            switch (name) {
                case "oak": case "oak_checked": tree(area, origin, random, "oak"); break;
                case "acacia": case "acacia_checked": tree(area, origin, random, "acacia"); break;
                case "pine": case "pine_checked": tree(area, origin, random, "pine"); break;
                case "spruce": case "spruce_checked": case "spruce_on_snow": tree(area, origin, random, "spruce"); break;
                case "sculk_patch_ancient_city":
                    ancientCitySculkPatch(area, origin, random);
                    break;
                case "bamboo_in_structure":
                    if (settings.bamboo != null) {
                        SurfacePlantAccess plants = new SurfacePlantAccess(area, (view, block, pos) ->
                                canPlaceExternal(extensions, area, pos, block.getDefaultState()));
                        WorldGenModernBamboo.generateForStructure(plants, origin, random, settings.bamboo);
                    }
                    break;
                case "birch_checked": case "birch_bees_002":
                    BeeNestTreeGeneration.generatePrivate(MountainTrees::shortBirch, area, random, origin,
                            "birch_checked".equals(name) ? 0.0F : 0.02F);
                    break;
                case "super_birch_bees_0002":
                    BeeNestTreeGeneration.generatePrivate(MountainTrees::birch, area, random, origin, 0.002F);
                    break;
                case "fancy_oak_checked": case "fancy_oak_bees_002":
                    BeeNestTreeGeneration.generatePrivate(MountainTrees::largeOak, area, random, origin,
                            "fancy_oak_checked".equals(name) ? 0.0F : 0.02F);
                    break;
                case "cherry_checked": case "cherry_bees_005":
                    BeeNestTreeGeneration.generatePrivate(WorldGenCherryTree.INSTANCE::generate, area, random, origin,
                            "cherry_checked".equals(name) ? 0.0F : 0.05F);
                    break;
                case "pale_oak_checked": WorldGenPaleOak.generate(area, origin, random, false); break;
                case "red_poplar": WorldGenPoplar.generateForStructure(area, random, origin, 0); break;
                case "orange_poplar": WorldGenPoplar.generateForStructure(area, random, origin, 1); break;
                case "yellow_poplar": WorldGenPoplar.generateForStructure(area, random, origin, 2); break;
                case "jungle_tree": MountainTrees.jungle(area, random, origin); break;
                case "mega_jungle_tree_checked": MountainTrees.giant(area, random, origin, true, false); break;
                case "mega_spruce_checked": case "mega_pine_checked":
                    MountainTrees.giant(area, random, origin, false, "mega_spruce_checked".equals(name));
                    break;
                default: throw new IllegalArgumentException("Unsupported jigsaw feature " + feature);
            }
        }
    }

    private static boolean canPlaceExternal(FFDFeature.Extensions extensions, FFDFeature.Editor area,
                                            BlockPos pos, IBlockState state) {
        if (extensions == null) throw new IllegalStateException("Missing placement handler for " + state.getBlock().getRegistryName());
        return extensions.canPlace(area, pos, state);
    }

    private static boolean patch(IBlockAccess world, BlockPos origin, Random random, String name,
                                 Settings settings, FFDFeature.Extensions extensions) {
        int count = "flower_plain".equals(name) ? 64 : "patch_berry_bush".equals(name) ? 96
                : "patch_cactus".equals(name) ? 10 : 32;
        int horizontal = "flower_plain".equals(name) ? 6 : 7;
        int vertical = "flower_plain".equals(name) ? 2 : 3;
        boolean placed = false;
        for (int attempt = 0; attempt < count; attempt++) {
            BlockPos position = origin.add(offset(random, horizontal), offset(random, vertical), offset(random, horizontal));
            if (!withinHeight(world, position) || !world.isAirBlock(position)) continue;
            if ("patch_cactus".equals(name)) {
                if (!FFDFeatureAccess.cactus(world, position)) continue;
                int height = 1 + random.nextInt(random.nextInt(3) + 1);
                random.nextInt(4);
                for (int level = 0; level < height; level++) {
                    BlockPos next = position.up(level);
                    if (!withinHeight(world, next) || !world.isAirBlock(next)) break;
                    FFDFeatureAccess.set(world, next, Blocks.CACTUS.getDefaultState(), 2);
                    placed = true;
                }
                continue;
            }
            IBlockState state;
            boolean external = false;
            if ("patch_berry_bush".equals(name)) {
                if (world.getBlockState(position.down()).getBlock() != Blocks.GRASS) continue;
                state = settings == null ? FFDItems.effectiveBlockState(FFDBlocks.SWEET_BERRY_BUSH) : settings.berry;
                state = property(state, "age", "3");
                external = state != null && state.getBlock() != FFDBlocks.SWEET_BERRY_BUSH;
            } else if ("patch_taiga_grass".equals(name)) {
                state = Blocks.TALLGRASS.getStateFromMeta(random.nextInt(5) == 0 ? 1 : 2);
            } else {
                String type = flowerType(position, random);
                state = flower(type, settings);
                external = "cornflower".equals(type) && state != null && state.getBlock() != FFDBlocks.CORNFLOWER;
            }
            if (state == null || !(state.getBlock() instanceof BlockBush)) continue;
            BlockBush plant = (BlockBush) state.getBlock();
            if (world instanceof World) {
                if (!plant.canBlockStay((World) world, position, state)) continue;
            } else if (external) {
                if (!canPlaceExternal(extensions, (FFDFeature.Editor) world, position, state)) continue;
            } else if (plant instanceof BlockFutureFlower) {
                if (!((BlockFutureFlower) plant).canStayForGeneration(world, position)) continue;
            } else if (!FFDFeatureAccess.supports(world, position, state)) continue;
            FFDFeatureAccess.set(world, position, state, 2);
            placed = true;
        }
        return placed;
    }

    public static boolean ancientCitySculkPatch(IBlockAccess world, BlockPos origin, Random random) {
        if (!SculkSpread.generatePatch(world, origin, random)) return false;
        if (random.nextFloat() < 0.5F && hasSturdyTop(world, origin.down())) {
            FFDFeatureAccess.set(world, origin, FFDBlocks.SCULK_CATALYST.getDefaultState(), 2);
        }
        int shriekers = random.nextInt(3) + 1;
        for (int index = 0; index < shriekers; index++) {
            BlockPos position = origin.add(random.nextInt(5) - 2, random.nextInt(5) - 2, random.nextInt(5) - 2);
            if (!withinHeight(world, position) || !world.isAirBlock(position) || !hasSturdyTop(world, position.down())) continue;
            IBlockState state = FFDBlocks.SCULK_SHRIEKER.getDefaultState()
                    .withProperty(BlockSculkShrieker.CAN_SUMMON, true);
            FFDFeatureAccess.set(world, position, state, 2);
        }
        return true;
    }

    public static boolean hasSturdyTop(IBlockAccess world, BlockPos position) {
        IBlockState state = world.getBlockState(position);
        return state.isSideSolid(world, position, EnumFacing.UP);
    }

    public static int offset(Random random, int spread) {
        return random.nextInt(spread + 1) + random.nextInt(spread + 1) - spread;
    }

    public static IBlockState property(IBlockState state, String name, String value) {
        if (state == null) return null;
        IProperty<?> property = state.getBlock().getBlockState().getProperty(name);
        if (property == null) return state;
        return assign(state, property, value);
    }

    public static <Value extends Comparable<Value>> IBlockState assign(IBlockState state, IProperty<Value> property, String value) {
        Optional<Value> parsed = property.parseValue(value);
        return parsed.isPresent() ? state.withProperty(property, parsed.get()) : state;
    }

    public static IBlockState flower(BlockPos position, Random random) {
        return flower(flowerType(position, random), null);
    }

    private static String flowerType(BlockPos position, Random random) {
        if (FLOWER_NOISE.sample(position.getX() * 0.005F, position.getY() * 0.005F,
                position.getZ() * 0.005F) < -0.8F) return LOW_FLOWERS[random.nextInt(LOW_FLOWERS.length)];
        return random.nextFloat() < 0.33333334F ? HIGH_FLOWERS[random.nextInt(HIGH_FLOWERS.length)] : "dandelion";
    }

    private static IBlockState flower(String name, Settings settings) {
        if ("dandelion".equals(name)) return Blocks.YELLOW_FLOWER.getDefaultState();
        if ("cornflower".equals(name)) return settings == null ? FFDItems.effectiveBlockState(FFDBlocks.CORNFLOWER) : settings.cornflower;
        return property(Blocks.RED_FLOWER.getDefaultState(), "type", name);
    }

    public static boolean pile(IBlockAccess world, BlockPos origin, Random random, String name) {
        Settings settings = settings(world);
        if (origin.getY() < FFDFeatureAccess.minY(world) + 5) return false;
        int radiusX = 2 + random.nextInt(2);
        int radiusZ = 2 + random.nextInt(2);
        for (BlockPos position : BlockPos.getAllInBox(origin.add(-radiusX, 0, -radiusZ), origin.add(radiusX, 1, radiusZ))) {
            int deltaX = origin.getX() - position.getX();
            int deltaZ = origin.getZ() - position.getZ();
            if (deltaX * deltaX + deltaZ * deltaZ > random.nextFloat() * 10.0F - random.nextFloat() * 6.0F
                    && random.nextFloat() >= 0.031D) continue;
            if (!withinHeight(world, position) || !world.isAirBlock(position)) continue;
            BlockPos below = position.down();
            IBlockState support = world.getBlockState(below);
            boolean supported = support.getBlock() == Blocks.GRASS_PATH ? random.nextBoolean()
                    : support.isSideSolid(world, below, EnumFacing.UP);
            if (!supported) continue;
            IBlockState state;
            switch (name) {
                case "pile_hay":
                    state = property(Blocks.HAY_BLOCK.getDefaultState(), "axis", FFDEnumValues.axis(random.nextInt(3)).getName());
                    break;
                case "pile_ice":
                    state = random.nextInt(6) != 0 ? null
                            : settings == null ? FFDItems.effectiveBlockState(FFDBlocks.BLUE_ICE) : settings.blueIce;
                    if (state == null) state = Blocks.PACKED_ICE.getDefaultState();
                    break;
                case "pile_melon": state = Blocks.MELON_BLOCK.getDefaultState(); break;
                case "pile_pumpkin":
                    state = random.nextInt(20) == 19 ? Blocks.LIT_PUMPKIN.getDefaultState()
                            : settings == null ? FFDItems.effectiveBlockState(FFDBlocks.PUMPKIN) : settings.pumpkin;
                    if (state == null) state = Blocks.PUMPKIN.getDefaultState();
                    break;
                default: state = Blocks.SNOW_LAYER.getDefaultState();
            }
            FFDFeatureAccess.set(world, position, state, 2);
        }
        return true;
    }

    public static boolean tree(IBlockAccess world, BlockPos origin, Random random, String type) {
        boolean acacia = "acacia".equals(type);
        boolean spruce = "spruce".equals(type);
        boolean pine = "pine".equals(type);
        int height = (acacia || spruce ? 5 : pine ? 6 : 4) + random.nextInt(pine ? 5 : 3)
                + random.nextInt(acacia ? 3 : spruce ? 2 : 1);
        int foliageHeight = acacia ? 0 : spruce ? Math.max(4, height - 1 - random.nextInt(2))
                : pine ? 3 + random.nextInt(2) : 3;
        int radius = spruce ? 2 + random.nextInt(2) : pine ? 1 + random.nextInt(Math.max(height - foliageHeight + 1, 1)) : 2;
        if (origin.getY() < FFDFeatureAccess.minY(world) + 1 || origin.getY() + height + 1 > FFDFeatureAccess.maxY(world)) return false;
        IBlockState sapling = Blocks.SAPLING.getStateFromMeta(acacia ? 4 : spruce || pine ? 1 : 0);
        if (!(world instanceof World ? ((BlockSapling) Blocks.SAPLING).canBlockStay((World) world, origin, sapling)
                : FFDFeatureAccess.supports(world, origin, sapling))) return false;
        for (int vertical = 0; vertical <= height + 1; vertical++) {
            int scan = vertical < (spruce || pine ? 2 : 1) ? 0 : acacia || spruce || pine ? 2 : 1;
            for (int deltaX = -scan; deltaX <= scan; deltaX++) {
                for (int deltaZ = -scan; deltaZ <= scan; deltaZ++) {
                    BlockPos position = origin.add(deltaX, vertical, deltaZ);
                    if (!replaceable(world, position) && !(world.getBlockState(position).getBlock() instanceof BlockLog)) return false;
                }
            }
        }
        IBlockState soil = world.getBlockState(origin.down());
        if (soil.getBlock() != Blocks.DIRT && soil.getBlock() != Blocks.GRASS && soil.getBlock() != Blocks.MYCELIUM) {
            FFDFeatureAccess.set(world, origin.down(), Blocks.DIRT.getDefaultState(), 2);
        }
        IBlockState log = (acacia ? Blocks.LOG2 : Blocks.LOG).getStateFromMeta(acacia ? 0 : spruce || pine ? 1 : 0);
        IBlockState leaves = (acacia ? Blocks.LEAVES2 : Blocks.LEAVES).getStateFromMeta(acacia ? 0 : spruce || pine ? 1 : 0)
                .withProperty(BlockLeaves.CHECK_DECAY, false);
        if (acacia) {
            EnumFacing lean = HORIZONTAL[random.nextInt(4)];
            int leanHeight = height - random.nextInt(4) - 1;
            int leanSteps = 3 - random.nextInt(3);
            BlockPos last = null;
            int offsetX = 0;
            int offsetZ = 0;
            for (int vertical = 0; vertical < height; vertical++) {
                if (vertical >= leanHeight && leanSteps > 0) {
                    offsetX += lean.getFrontOffsetX();
                    offsetZ += lean.getFrontOffsetZ();
                    leanSteps--;
                }
                BlockPos position = origin.add(offsetX, vertical, offsetZ);
                if (putLog(world, position, log)) last = position.up();
            }
            BlockPos firstFoliage = last;
            EnumFacing branch = HORIZONTAL[random.nextInt(4)];
            last = null;
            if (branch != lean) {
                int start = leanHeight - random.nextInt(2) - 1;
                int steps = 1 + random.nextInt(3);
                offsetX = 0;
                offsetZ = 0;
                for (int vertical = start; vertical < height && steps > 0; vertical++, steps--) {
                    if (vertical < 1) continue;
                    offsetX += branch.getFrontOffsetX();
                    offsetZ += branch.getFrontOffsetZ();
                    BlockPos position = origin.add(offsetX, vertical, offsetZ);
                    if (putLog(world, position, log)) last = position.up();
                }
            }
            if (firstFoliage != null) acaciaLeaves(world, firstFoliage, 1, leaves, random);
            if (last != null) acaciaLeaves(world, last, 0, leaves, random);
            return true;
        }
        for (int vertical = 0; vertical < height; vertical++) putLog(world, origin.up(vertical), log);
        BlockPos attachment = origin.up(height);
        if (spruce) {
            int offset = random.nextInt(3);
            int currentRadius = random.nextInt(2);
            int maxRadius = 1;
            int minRadius = 0;
            for (int vertical = offset; vertical >= -foliageHeight; vertical--) {
                leavesRow(world, attachment, currentRadius, vertical, leaves, random, 1);
                if (currentRadius >= maxRadius) {
                    currentRadius = minRadius;
                    minRadius = 1;
                    maxRadius = Math.min(maxRadius + 1, radius);
                } else currentRadius++;
            }
        } else if (pine) {
            int currentRadius = 0;
            for (int vertical = 1; vertical >= 1 - foliageHeight; vertical--) {
                leavesRow(world, attachment, currentRadius, vertical, leaves, random, 1);
                if (currentRadius >= 1 && vertical == 2 - foliageHeight) currentRadius--;
                else if (currentRadius < radius) currentRadius++;
            }
        } else {
            for (int vertical = 0; vertical >= -foliageHeight; vertical--) {
                leavesRow(world, attachment, Math.max(radius - 1 - vertical / 2, 0), vertical, leaves, random, 0);
            }
        }
        return true;
    }

    public static void acaciaLeaves(IBlockAccess world, BlockPos origin, int extra, IBlockState state, Random random) {
        leavesRow(world, origin, 2 + extra, -1, state, random, 2);
        leavesRow(world, origin, 1, 0, state, random, 2);
        leavesRow(world, origin, 1 + extra, 0, state, random, 2);
    }

    public static boolean putLog(IBlockAccess world, BlockPos position, IBlockState state) {
        if (!replaceable(world, position)) return false;
        FFDFeatureAccess.set(world, position, state, 2);
        return true;
    }

    public static void leavesRow(IBlockAccess world, BlockPos origin, int radius, int vertical, IBlockState state, Random random, int shape) {
        for (int deltaX = -radius; deltaX <= radius; deltaX++) {
            for (int deltaZ = -radius; deltaZ <= radius; deltaZ++) {
                int absoluteX = Math.abs(deltaX);
                int absoluteZ = Math.abs(deltaZ);
                boolean skip = shape == 2 && vertical == 0
                        ? (absoluteX > 1 || absoluteZ > 1) && absoluteX != 0 && absoluteZ != 0
                        : absoluteX == radius && absoluteZ == radius && (shape == 0
                                ? random.nextInt(2) == 0 || vertical == 0 : radius > 0);
                if (skip) continue;
                BlockPos position = origin.add(deltaX, vertical, deltaZ);
                IBlockState previous = world.getBlockState(position);
                if (!replaceable(world, position) || previous.getBlock() instanceof BlockLeaves
                        && !previous.getValue(BlockLeaves.DECAYABLE)) continue;
                FFDFeatureAccess.leaves(world, position, state, 2);
            }
        }
    }

    public static boolean replaceable(IBlockAccess world, BlockPos position) {
        IBlockState state = world.getBlockState(position);
        Block block = state.getBlock();
        Material material = state.getMaterial();
        return block.isAir(state, world, position) || block.isLeaves(state, world, position)
                || material == Material.WATER || block == Blocks.VINE || block == Blocks.DEADBUSH
                || block instanceof BlockFlower || block == Blocks.TALLGRASS || block == Blocks.DOUBLE_PLANT
                || block == FFDBlocks.CORNFLOWER;
    }

    public static boolean withinHeight(IBlockAccess world, BlockPos position) {
        return position.getY() >= FFDFeatureAccess.minY(world) && position.getY() < FFDFeatureAccess.maxY(world);
    }
}
