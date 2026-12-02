package xy177.farmersfuturedelight.common.command;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Predicate;

import javax.annotation.Nullable;

import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.command.WrongUsageException;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.BiomeProvider;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.storage.AnvilChunkLoader;
import net.minecraft.world.gen.ChunkProviderServer;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import org.apache.logging.log4j.LogManager;
import xy177.farmersfuturedelight.api.biome.VerticalBiomeDefinition;
import xy177.farmersfuturedelight.common.world.biome.FFDModernBiomeProvider;
import xy177.farmersfuturedelight.common.world.biome.FFDVerticalBiome;
import xy177.farmersfuturedelight.common.world.biome.FFDVerticalBiomeManager;
import xy177.farmersfuturedelight.common.world.nether.NetherApiCompat;
import xy177.farmersfuturedelight.common.world.nether.NetherGeneration;
import xy177.farmersfuturedelight.common.world.terrain.FFDModernWorldgenData;
import xy177.farmersfuturedelight.core.FFDHeightHooks;
import xy177.farmersfuturedelight.common.world.deep.DeepCaves;

public final class CommandLocateBiome extends CommandBase {
    private static final int MAX_RADIUS = 6400;
    private static final int HORIZONTAL_STEP = 32;
    private static final int VERTICAL_STEP = 16;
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

        String requested = normalize(args[0]);
        FFDVerticalBiome verticalTarget = verticalTarget(requested);
        Biome surfaceTarget = verticalTarget == null
                ? ForgeRegistries.BIOMES.getValue(new ResourceLocation(requested)) : null;
        if (verticalTarget == null && surfaceTarget == null) {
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

        BlockPos origin = sender.getPosition();
        BlockPos found;
        if (verticalTarget == null) {
            found = findSurfaceBiome(world, origin, biome -> biome == surfaceTarget, apiNether);
        } else if (apiNether && netherTarget) {
            found = findSurfaceBiome(world, origin, biome -> NetherApiCompat.verticalBiome(biome) == verticalTarget, true);
        } else {
            found = findVerticalBiome(world, origin, verticalTarget);
        }
        if (found == null) {
            throw new CommandException(
                    "commands.farmers_future_delight.locatebiome.not_found", requested,
                    MAX_RADIUS);
        }

        int distance = (int) Math.round(Math.sqrt(origin.distanceSq(found)));
        notifyCommandListener(sender, this,
                "commands.farmers_future_delight.locatebiome.success",
                requested, found.getX(), found.getY(), found.getZ(), distance);
    }

    @Override
    public List<String> getTabCompletions(MinecraftServer server, ICommandSender sender,
                                           String[] args, @Nullable BlockPos targetPos) {
        if (args.length != 1) {
            return Collections.emptyList();
        }
        List<String> ids = new ArrayList<>();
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
    private static BlockPos findSurfaceBiome(World world, BlockPos origin, Predicate<Biome> target, boolean apiNether) {
        int netherY = apiNether ? Math.max(0, Math.min(origin.getY(), world.provider.getActualHeight() - 1)) : 0;
        int originX = Math.floorDiv(origin.getX(), HORIZONTAL_STEP) * HORIZONTAL_STEP;
        int originZ = Math.floorDiv(origin.getZ(), HORIZONTAL_STEP) * HORIZONTAL_STEP;
        int rings = MAX_RADIUS / HORIZONTAL_STEP;
        for (int ring = 0; ring <= rings; ring++) {
            BlockPos best = null;
            double bestDistance = Double.MAX_VALUE;
            for (int dz = -ring; dz <= ring; dz++) {
                for (int dx = -ring; dx <= ring; dx++) {
                    if (ring != 0 && Math.max(Math.abs(dx), Math.abs(dz)) != ring) {
                        continue;
                    }
                    int x = originX + dx * HORIZONTAL_STEP;
                    int z = originZ + dz * HORIZONTAL_STEP;
                    if (!matchesSurfaceBiome(world, new BlockPos(x, 0, z), target, apiNether)) {
                        continue;
                    }
                    int y = apiNether ? netherY : surfaceY(world, x, z);
                    BlockPos candidate = new BlockPos(x, y, z);
                    double distance = origin.distanceSq(candidate);
                    if (distance < bestDistance) {
                        bestDistance = distance;
                        best = candidate;
                    }
                }
            }
            if (best != null) {
                return best;
            }
        }
        return null;
    }

    private static boolean matchesSurfaceBiome(World world, BlockPos pos, Predicate<Biome> target, boolean apiNether) {
        BiomeProvider biomes = world.getBiomeProvider();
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
    private static BlockPos findVerticalBiome(World world, BlockPos origin,
                                              FFDVerticalBiome target) {
        int minimumY = FFDHeightHooks.minY(world);
        int maximumY = DeepCaves.isDeepCaves(world) ? DeepCaves.ROOF : FFDHeightHooks.maxYExclusive(world);
        int originX = Math.floorDiv(origin.getX(), HORIZONTAL_STEP) * HORIZONTAL_STEP;
        int originZ = Math.floorDiv(origin.getZ(), HORIZONTAL_STEP) * HORIZONTAL_STEP;
        int rings = MAX_RADIUS / HORIZONTAL_STEP;
        for (int ring = 0; ring <= rings; ring++) {
            BlockPos best = null;
            double bestDistance = Double.MAX_VALUE;
            for (int dz = -ring; dz <= ring; dz++) {
                for (int dx = -ring; dx <= ring; dx++) {
                    if (ring != 0 && Math.max(Math.abs(dx), Math.abs(dz)) != ring) {
                        continue;
                    }
                    int x = originX + dx * HORIZONTAL_STEP;
                    int z = originZ + dz * HORIZONTAL_STEP;
                    for (int y = minimumY; y < maximumY; y += VERTICAL_STEP) {
                        BlockPos candidate = new BlockPos(x, y, z);
                        if (FFDVerticalBiomeManager.getBiome(world, candidate) != target) {
                            continue;
                        }
                        double distance = origin.distanceSq(candidate);
                        if (distance < bestDistance) {
                            bestDistance = distance;
                            best = candidate;
                        }
                    }
                }
            }
            if (best != null) {
                return best;
            }
        }
        return null;
    }

    private static int surfaceY(World world, int x, int z) {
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
    private static FFDVerticalBiome verticalTarget(String id) {
        if ("minecraft:deep_dark".equals(id)) {
            return FFDVerticalBiome.byRegistryName(new ResourceLocation("farmers_future_delight:deep_dark"));
        }
        FFDVerticalBiome biome = FFDVerticalBiome.byRegistryName(new ResourceLocation(id));
        return biome != FFDVerticalBiome.NONE
                && (biome.isCave() || biome.definition().getSelectionRule() != null)
                ? biome : null;
    }

    private static String normalize(String id) {
        return id.indexOf(':') < 0 ? "minecraft:" + id : id;
    }
}
