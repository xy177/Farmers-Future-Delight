package xy177.farmersfuturedelight.common.command;

import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.List;
import java.util.function.Predicate;

import javax.annotation.Nullable;

import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.CommandResultStats;
import net.minecraft.command.ICommandSender;
import net.minecraft.command.WrongUsageException;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Biomes;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.BiomeProvider;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.storage.AnvilChunkLoader;
import net.minecraft.world.gen.ChunkProviderServer;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import net.minecraftforge.common.DimensionManager;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.PlayerEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.apache.logging.log4j.LogManager;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.api.biome.EndBiomes;
import xy177.farmersfuturedelight.api.biome.VerticalBiomeDefinition;
import xy177.farmersfuturedelight.common.registry.FFDBiomes;
import xy177.farmersfuturedelight.common.world.biome.FFDModernBiomeProvider;
import xy177.farmersfuturedelight.common.world.biome.FFDVerticalBiome;
import xy177.farmersfuturedelight.common.world.biome.FFDVerticalBiomeData;
import xy177.farmersfuturedelight.common.world.biome.FFDVerticalBiomeZoomer;
import xy177.farmersfuturedelight.common.world.biome.FFDVerticalBiomeManager;
import xy177.farmersfuturedelight.common.world.nether.NetherApiCompat;
import xy177.farmersfuturedelight.common.world.nether.NetherGeneration;
import xy177.farmersfuturedelight.common.world.terrain.FFDEndBiomeProvider;
import xy177.farmersfuturedelight.common.world.terrain.FFDModernWorldgenData;
import xy177.farmersfuturedelight.core.FFDHeightHooks;
import xy177.farmersfuturedelight.common.world.deep.DeepCaves;

@Mod.EventBusSubscriber(modid = FarmerFutureDelight.MODID)
public final class CommandLocateBiome extends CommandBase {
    private static final int MAX_RADIUS = 6400;
    private static final int HORIZONTAL_STEP = 32;
    private static final int VERTICAL_STEP = 16;
    private static final long TICK_BUDGET_NANOS = 4_000_000L;
    private static final ArrayDeque<PendingSearch> SEARCHES = new ArrayDeque<>();

    @Override
    public String getName() {
        return "locatebiome";
    }

    @Override
    public String getUsage(ICommandSender sender) {
        return "commands.farmers_future_delight.locatebiome.usage";
    }

    @Override
    public int getRequiredPermissionLevel() {
        return 2;
    }

    @Override
    public void execute(MinecraftServer server, ICommandSender sender, String[] args)
            throws CommandException {
        if (args.length != 1) {
            throw new WrongUsageException(getUsage(sender));
        }

        ResourceLocation input = new ResourceLocation(args[0]);
        String requested = normalize(args[0]);
        boolean paleGarden = "minecraft:pale_garden".equals(requested);
        FFDVerticalBiome verticalTarget = verticalTarget(requested);
        Biome surfaceTarget = verticalTarget == null
                ? ForgeRegistries.BIOMES.getValue(new ResourceLocation(requested)) : null;
        if (verticalTarget == null && surfaceTarget == null && !paleGarden) {
            throw new CommandException(
                    "commands.farmers_future_delight.locatebiome.invalid", requested);
        }

        World world = sender.getEntityWorld();
        boolean netherTarget = verticalTarget != null
                && verticalTarget.definition().getCategory() == VerticalBiomeDefinition.Category.NETHER;
        boolean apiNether = NetherApiCompat.isWorld(world);
        if (netherTarget && !apiNether && !NetherGeneration.isModern(world)) {
            throw new CommandException(
                    "commands.farmers_future_delight.locatebiome.nether_only", requested);
        }
        if (verticalTarget != null && !netherTarget && !FFDHeightHooks.isExtended(world)
                && !DeepCaves.isDeepCaves(world)) {
            throw new CommandException(
                    "commands.farmers_future_delight.locatebiome.extended_only", requested);
        }

        BlockPos origin = sender.getPosition().toImmutable();
        ColumnFinder finder;
        if (input.equals(Biomes.SKY.getRegistryName())) {
            finder = surfaceColumns(world, origin, biome -> EndBiomes.asLegacyBiome(biome) == Biomes.SKY, false);
        } else if (verticalTarget == null) {
            finder = surfaceColumns(world, origin,
                    paleGarden ? FFDBiomes::isPaleGarden : biome -> biome == surfaceTarget, apiNether);
        } else if (apiNether && netherTarget) {
            finder = surfaceColumns(world, origin, biome -> NetherApiCompat.verticalBiome(biome) == verticalTarget, true);
        } else {
            finder = verticalColumns(world, origin, verticalTarget);
        }
        String label = EndBiomes.getBiome(input) == null ? requested : input.toString();
        SEARCHES.addLast(new PendingSearch(server, sender, world, label, new Search(origin, finder), this));
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || SEARCHES.isEmpty()) return;
        long start = System.nanoTime();
        do {
            PendingSearch pending = SEARCHES.removeFirst();
            if (!pending.isCurrent()) continue;
            try {
                if (pending.search.step()) pending.finish();
                else SEARCHES.addLast(pending);
            } catch (RuntimeException failure) {
                LogManager.getLogger("FFD Locate Biome").error("Biome search failed for " + pending.requested, failure);
                pending.fail("commands.generic.exception");
            }
        } while (!SEARCHES.isEmpty() && System.nanoTime() - start < TICK_BUDGET_NANOS);
    }

    public static void clearSearches() {
        SEARCHES.clear();
    }

    @SubscribeEvent
    public static void onPlayerChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        SEARCHES.removeIf(search -> search.sender.getCommandSenderEntity() == event.player);
    }

    @SubscribeEvent
    public static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        SEARCHES.removeIf(search -> search.sender.getCommandSenderEntity() == event.player);
    }

    private static final class PendingSearch {
        private final MinecraftServer server;
        private final ICommandSender sender;
        private final World world;
        private final String requested;
        private final Search search;
        private final CommandLocateBiome command;

        private PendingSearch(MinecraftServer server, ICommandSender sender, World world, String requested,
                              Search search, CommandLocateBiome command) {
            this.server = server;
            this.sender = sender;
            this.world = world;
            this.requested = requested;
            this.search = search;
            this.command = command;
        }

        private boolean isCurrent() {
            if (!server.isServerRunning() || DimensionManager.getWorld(world.provider.getDimension()) != world) return false;
            Entity entity = sender.getCommandSenderEntity();
            if (entity != null && (entity.isDead || entity.world != world)) return false;
            return !(entity instanceof EntityPlayerMP)
                    || server.getPlayerList().getPlayerByUUID(entity.getUniqueID()) == entity;
        }

        private void finish() {
            BlockPos found = search.best;
            if (found == null) {
                fail("commands.farmers_future_delight.locatebiome.not_found", requested, MAX_RADIUS);
                return;
            }

            int distance = (int) Math.round(Math.sqrt(search.origin.distanceSq(found)));
            notifyCommandListener(sender, command, "commands.farmers_future_delight.locatebiome.success",
                    requested, FFDLocateResults.coordinates(found.getX(), Integer.toString(found.getY()), found.getZ()),
                    distance);
        }

        private void fail(String key, Object... args) {
            sender.setCommandStat(CommandResultStats.Type.SUCCESS_COUNT, 0);
            TextComponentTranslation text = new TextComponentTranslation(key, args);
            text.getStyle().setColor(TextFormatting.RED);
            sender.sendMessage(text);
        }
    }

    @FunctionalInterface
    private interface ColumnFinder {
        BlockPos find(int x, int z, double bestDistance);
    }

    private static final class Search {
        private final BlockPos origin;
        private final ColumnFinder finder;
        private final int originX;
        private final int originZ;
        private int ring;
        private int dx;
        private int dz;
        private BlockPos best;
        private double bestDistance = Double.MAX_VALUE;

        private Search(BlockPos origin, ColumnFinder finder) {
            this.origin = origin;
            this.finder = finder;
            originX = Math.floorDiv(origin.getX(), HORIZONTAL_STEP) * HORIZONTAL_STEP;
            originZ = Math.floorDiv(origin.getZ(), HORIZONTAL_STEP) * HORIZONTAL_STEP;
        }

        private boolean step() {
            int x = originX + dx * HORIZONTAL_STEP;
            int z = originZ + dz * HORIZONTAL_STEP;
            BlockPos candidate = finder.find(x, z, bestDistance);
            if (candidate != null) {
                double distance = origin.distanceSq(candidate);
                if (distance < bestDistance) {
                    best = candidate;
                    bestDistance = distance;
                }
            }
            if (dx < ring) {
                dx = Math.abs(dz) == ring ? dx + 1 : ring;
            } else if (dz < ring) {
                dz++;
                dx = -ring;
            } else {
                if (best != null || ring == MAX_RADIUS / HORIZONTAL_STEP) return true;
                ring++;
                dx = -ring;
                dz = -ring;
            }
            return false;
        }

        private BlockPos run() {
            while (!step()) {}
            return best;
        }
    }

    @Override
    public List<String> getTabCompletions(MinecraftServer server, ICommandSender sender,
                                           String[] args, @Nullable BlockPos targetPos) {
        if (args.length != 1) {
            return Collections.emptyList();
        }
        List<String> ids = new ArrayList<>();
        ids.add(EndBiomes.THE_END.toString());
        ids.add(EndBiomes.END_HIGHLANDS.toString());
        ids.add(EndBiomes.END_MIDLANDS.toString());
        ids.add(EndBiomes.SMALL_END_ISLANDS.toString());
        ids.add(EndBiomes.END_BARRENS.toString());
        for (Biome biome : ForgeRegistries.BIOMES.getValuesCollection()) {
            if (biome.getRegistryName() != null) {
                ids.add(biome.getRegistryName().toString());
            }
        }
        for (FFDVerticalBiome biome : FFDVerticalBiome.values()) {
            if (biome != FFDVerticalBiome.NONE
                    && (biome.isCave() || biome.definition().getSelectionRule() != null)
                    && !ids.contains(biome.registryName().toString())) {
                ids.add(biome.registryName().toString());
            }
        }
        if (FFDVerticalBiome.byRegistryName(new ResourceLocation("farmers_future_delight:deep_dark"))
                != FFDVerticalBiome.NONE) {
            ids.add("minecraft:deep_dark");
        }
        Collections.sort(ids);
        return getListOfStringsMatchingLastWord(args, ids);
    }

    @Nullable
    public static BlockPos findSurfaceBiome(World world, BlockPos origin, Predicate<Biome> target, boolean apiNether) {
        return new Search(origin, surfaceColumns(world, origin, target, apiNether)).run();
    }

    private static ColumnFinder surfaceColumns(World world, BlockPos origin, Predicate<Biome> target, boolean apiNether) {
        int netherY = apiNether ? Math.max(0, Math.min(origin.getY(), world.provider.getActualHeight() - 1)) : 0;
        int sampleY = FFDEndBiomeProvider.isVanillaEnd(world) ? world.getSeaLevel() : 0;
        return (x, z, bestDistance) -> {
            if (!matchesSurfaceBiome(world, new BlockPos(x, sampleY, z), target, apiNether)) return null;
            return new BlockPos(x, apiNether ? netherY : surfaceY(world, x, z), z);
        };
    }

    public static boolean matchesSurfaceBiome(World world, BlockPos pos, Predicate<Biome> target, boolean apiNether) {
        BiomeProvider biomes = world.getBiomeProvider();
        if (FFDEndBiomeProvider.isVanillaEnd(world)) {
            Predicate<Biome> requested = target;
            target = surface -> requested.test(FFDEndBiomeProvider.resolve(world, pos, surface));
        }
        if (!(world instanceof WorldServer)) {
            return target.test(biomes.getBiome(pos));
        }
        ChunkProviderServer chunks = ((WorldServer) world).getChunkProvider();
        int x = pos.getX() >> 4;
        int z = pos.getZ() >> 4;
        Chunk loaded = chunks.id2ChunkMap.get(ChunkPos.asLong(x, z));
        if (loaded != null) {
            return target.test(loaded.getBiome(pos, biomes));
        }
        if (!apiNether && !target.test(biomes.getBiome(pos))) {
            return false;
        }
        if (!(chunks.chunkLoader instanceof AnvilChunkLoader) || !chunks.isChunkGeneratedAt(x, z)) {
            return apiNether ? target.test(biomes.getBiome(pos)) : true;
        }
        try {
            Object[] saved = ((AnvilChunkLoader) chunks.chunkLoader).loadChunk__Async(world, x, z);
            return saved != null && target.test(((Chunk) saved[0]).getBiome(pos, biomes));
        } catch (IOException exception) {
            LogManager.getLogger("FFD Locate Biome").warn("Cannot read biome of chunk {}, {}", x, z, exception);
            return false;
        }
    }

    @Nullable
    public static BlockPos findVerticalBiome(World world, BlockPos origin,
                                              FFDVerticalBiome target) {
        return new Search(origin, verticalColumns(world, origin, target)).run();
    }

    private static ColumnFinder verticalColumns(World world, BlockPos origin, FFDVerticalBiome target) {
        Map<Long, Optional<FFDVerticalBiomeData>> savedBiomes = new HashMap<>();
        int minimumY = FFDHeightHooks.minY(world);
        int maximumY = DeepCaves.isDeepCaves(world) ? DeepCaves.ROOF : FFDHeightHooks.maxYExclusive(world);
        WorldServer caveWorld = target.caveGeneration() > 0 && world instanceof WorldServer ? (WorldServer) world : null;
        return (x, z, bestDistance) -> {
            if (origin.distanceSq(x, origin.getY(), z) >= bestDistance) return null;
            savedBiomes.clear();
            Optional<FFDVerticalBiomeData> owner = caveWorld == null ? null
                    : savedBiomeData(caveWorld, x >> 4, z >> 4, savedBiomes);
            FFDVerticalBiomeData stored = owner == null ? null : owner.orElse(null);
            boolean canMatchNaturally = owner == null || stored != null && stored.supports(target);
            if (!canMatchNaturally && (stored == null || !stored.hasOverrides())) return null;

            FFDVerticalBiomeZoomer.Source prediction = null;
            BlockPos best = null;
            for (int y = minimumY; y < maximumY; y += VERTICAL_STEP) {
                double distance = origin.distanceSq(x, y, z);
                if (distance >= bestDistance) continue;
                BlockPos candidate = new BlockPos(x, y, z);
                ResourceLocation override = stored != null && stored.hasOverrides() ? stored.getOverride(candidate)
                        : FFDVerticalBiomeManager.getOverride(world, candidate);
                if (override != null) {
                    if (FFDVerticalBiome.byRegistryName(override) != target) continue;
                } else {
                    if (!canMatchNaturally) continue;
                    if (prediction == null) prediction = FFDVerticalBiomeManager.searchColumn(world, x, z);
                    if (FFDVerticalBiomeManager.getNaturalBiome(world, candidate, prediction) != target
                            || caveWorld != null && !matchesSavedCave(caveWorld, candidate, target, savedBiomes)) continue;
                }
                best = candidate;
                bestDistance = distance;
            }
            return best;
        };
    }

    public static boolean matchesSavedCave(WorldServer world, BlockPos pos, FFDVerticalBiome target,
                                            Map<Long, Optional<FFDVerticalBiomeData>> savedBiomes) {
        Optional<FFDVerticalBiomeData> owner = savedBiomeData(world, pos.getX() >> 4, pos.getZ() >> 4, savedBiomes);
        if (owner != null && (!owner.isPresent() || !owner.get().supports(target))) {
            return false;
        }
        int y = DeepCaves.isDeepCaves(world) ? pos.getY() - DeepCaves.OFFSET : pos.getY();
        return FFDVerticalBiomeZoomer.getBiome(FFDVerticalBiomeZoomer.obfuscateSeed(world.getSeed()),
                pos.getX(), y, pos.getZ(), (quartX, quartY, quartZ) -> {
                    Optional<FFDVerticalBiomeData> neighbor =
                            savedBiomeData(world, quartX >> 2, quartZ >> 2, savedBiomes);
                    return neighbor == null ? target : neighbor.map(data -> data.get(
                            quartX << 2, quartY << 2, quartZ << 2)).orElse(FFDVerticalBiome.NONE);
                }) == target;
    }

    @Nullable
    public static Optional<FFDVerticalBiomeData> savedBiomeData(WorldServer world, int chunkX, int chunkZ,
                                                                  Map<Long, Optional<FFDVerticalBiomeData>> savedBiomes) {
        FFDVerticalBiomeData loaded = FFDVerticalBiomeManager.storedData(world, chunkX, chunkZ);
        if (loaded != null) return Optional.of(loaded);
        ChunkProviderServer chunks = world.getChunkProvider();
        long key = ChunkPos.asLong(chunkX, chunkZ);
        if (savedBiomes.containsKey(key)) return savedBiomes.get(key);
        if (!chunks.isChunkGeneratedAt(chunkX, chunkZ)) {
            savedBiomes.put(key, null);
            return null;
        }
        return savedBiomes.computeIfAbsent(key, ignored -> {
            if (chunks.chunkLoader instanceof AnvilChunkLoader) {
                try {
                    Object[] saved = ((AnvilChunkLoader) chunks.chunkLoader).loadChunk__Async(world, chunkX, chunkZ);
                    if (saved != null) {
                        return Optional.ofNullable(FFDVerticalBiomeManager.readChunkData(
                                (NBTTagCompound) saved[1], chunkX, chunkZ));
                    }
                } catch (IOException exception) {
                    LogManager.getLogger("FFD Locate Biome").warn("Cannot read biome of chunk {}, {}", chunkX, chunkZ, exception);
                }
            }
            return Optional.empty();
        });
    }

    public static int surfaceY(World world, int x, int z) {
        if (world.getBiomeProvider() instanceof FFDModernBiomeProvider) {
            FFDModernWorldgenData data =
                    ((FFDModernBiomeProvider) world.getBiomeProvider()).worldgenData();
            int y = data.preliminarySurfaceLevel(x, z);
            return Math.max(FFDHeightHooks.minY(world),
                    Math.min(FFDHeightHooks.maxYExclusive(world) - 1, y));
        }
        return world.getSeaLevel();
    }

    @Nullable
    public static FFDVerticalBiome verticalTarget(String id) {
        if ("minecraft:deep_dark".equals(id)) {
            return FFDVerticalBiome.byRegistryName(new ResourceLocation("farmers_future_delight:deep_dark"));
        }
        FFDVerticalBiome biome = FFDVerticalBiome.byRegistryName(new ResourceLocation(id));
        return biome != FFDVerticalBiome.NONE
                && (biome.isCave() || biome.definition().getSelectionRule() != null)
                ? biome : null;
    }

    public static String normalize(String id) {
        String qualified = id.indexOf(':') < 0 ? "minecraft:" + id : id;
        Biome end = EndBiomes.getBiome(new ResourceLocation(qualified));
        if (end != null) return end.getRegistryName().toString();
        switch (qualified) {
            case "minecraft:sulfur_caves":
                return "farmers_future_delight:sulfur_caves";
            case "minecraft:ice_caves":
                return "farmers_future_delight:ice_caves";
            case "minecraft:dappled_forest":
                return "farmers_future_delight:dappled_forest";
            default:
                return qualified;
        }
    }
}
