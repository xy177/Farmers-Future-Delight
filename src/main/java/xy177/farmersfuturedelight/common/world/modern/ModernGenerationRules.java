package xy177.farmersfuturedelight.common.world.modern;

import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntArrays;
import net.minecraft.block.BlockDoublePlant;
import net.minecraft.block.state.IBlockState;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTUtil;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.biome.Biome;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import xy177.farmersfuturedelight.api.biome.VerticalBiomeDefinition;
import xy177.farmersfuturedelight.api.biome.VerticalBiomeRegistry;
import xy177.farmersfuturedelight.common.FFDCompat;
import xy177.farmersfuturedelight.common.FFDConfig;
import xy177.farmersfuturedelight.common.registry.FFDBlocks;
import xy177.farmersfuturedelight.common.registry.FFDDeepslateOreCompat;
import xy177.farmersfuturedelight.common.registry.FFDItems;
import xy177.farmersfuturedelight.common.world.biome.FFDVerticalBiome;
import xy177.farmersfuturedelight.common.worldgen.FFDLushCaveBlockProvider;
import xy177.farmersfuturedelight.common.worldgen.FFDModernStoneProvider;
import xy177.farmersfuturedelight.common.worldgen.WorldGenAmethystGeodes;

import javax.annotation.Nonnull;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.security.DigestOutputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

final class ModernGenerationRules {
    private static final VerticalBiomeDefinition.Stage[] STAGES = VerticalBiomeDefinition.Stage.values();
    private static final String[] CONTENT = {"sulfur_caves", "sulfur", "sulfur_spike", "cinnabar", "ice_caves",
            "ice_crystal", "icicle", "ice_crevasse", "sculk", "mud"};
    private static final OutputStream DISCARD = new OutputStream() {
        @Override
        public void write(int value) {
        }

        @Override
        public void write(@Nonnull byte[] data, int offset, int length) {
        }
    };

    private ModernGenerationRules() {}

    static MessageDigest digest() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException failure) {
            throw new IllegalStateException(failure);
        }
    }

    static byte[] snapshot(ModernGenerationBridge.Kernel kernel) {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (DataOutputStream out = new DataOutputStream(bytes)) {
            out.writeInt(kernel.minimum);
            out.writeInt(kernel.maximum);
            out.writeInt(kernel.oreScale);
            out.writeInt(kernel.radius);
            out.writeInt(kernel.climateRadius);
            for (String id : CONTENT) {
                out.writeUTF(id);
                out.writeBoolean(FFDConfig.isContentEnabled(id));
            }
            out.writeBoolean(FFDConfig.isWaterloggingEnabled());
            out.writeUTF(kernel.fluidScope == null ? "WATER" : kernel.fluidScope.name());
            names(out, kernel.fluidHosts);
            names(out, kernel.fluidList);
            names(out, VerticalBiomeRegistry.terrainBindings());
            biomes(out);
            ores(out, kernel.stones);
            geodes(out);
            caves(out);
        } catch (IOException failure) {
            throw new IllegalStateException("Cannot describe FFD generation rules", failure);
        }
        return digest().digest(bytes.toByteArray());
    }

    /**
     * The Forge biome assignment is fixed for an open generation binding.
     */
    static Checkpoint checkpointRules(byte[] rules) {
        Int2ObjectOpenHashMap<ResourceLocation> entries = new Int2ObjectOpenHashMap<>();
        for (Biome biome : ForgeRegistries.BIOMES) {
            int id = Biome.getIdForBiome(biome);
            ResourceLocation name = biome.getRegistryName();
            if (id < 0 || name == null || Biome.getBiome(id) != biome
                || ForgeRegistries.BIOMES.getValue(name) != biome || entries.put(id, name) != null) {
                throw new IllegalStateException("Invalid surface biome registry binding at ID " + id);
            }
        }
        if (entries.isEmpty()) throw new IllegalStateException("Empty surface biome registry binding");
        int[] ids = entries.keySet().toIntArray();
        IntArrays.quickSort(ids);
        MessageDigest fingerprint = digest();
        TerrainStateCodec states;
        try (DataOutputStream out = new DataOutputStream(new DigestOutputStream(DISCARD, fingerprint))) {
            out.write(rules);
            out.writeInt(ids.length);
            for (int id : ids) {
                out.writeInt(id);
                out.writeUTF(entries.get(id).toString());
            }
            states = new TerrainStateCodec(out);
        } catch (IOException failure) {
            throw new IllegalStateException("Cannot describe terrain registry bindings", failure);
        }
        return new Checkpoint(fingerprint.digest(), states);
    }

    static final class Checkpoint {
        final byte[] digest;
        final TerrainStateCodec states;

        Checkpoint(byte[] digest, TerrainStateCodec states) {
            this.digest = digest;
            this.states = states;
        }
    }

    private static void names(DataOutputStream out, String[] values) throws IOException {
        if (values == null || values.length == 0) {
            out.writeInt(0);
            return;
        }
        String[] sorted = values.clone();
        Arrays.sort(sorted, Comparator.nullsFirst(Comparator.naturalOrder()));
        out.writeInt(sorted.length);
        for (String value : sorted) out.writeUTF(value == null ? "" : value);
    }

    private static void biomes(DataOutputStream out) throws IOException {
        VerticalBiomeDefinition[] entries = FFDVerticalBiome.definitions().toArray(new VerticalBiomeDefinition[0]);
        Arrays.sort(entries, Comparator.comparing(entry -> entry.getRegistryName().toString()));
        out.writeInt(entries.length);
        for (VerticalBiomeDefinition entry : entries) {
            FFDVerticalBiome biome = FFDVerticalBiome.byRegistryName(entry.getRegistryName());
            out.writeUTF(entry.getRegistryName().toString());
            out.writeUTF(entry.getCategory().name());
            out.writeInt(entry.getPriority());
            out.writeInt(biome.caveGeneration());
            out.writeBoolean(biome.isEnabledForNaturalGeneration());
            out.writeBoolean(entry.allowsDefaultGlowLichenGeneration());
            out.writeBoolean(entry.getSelectionRule() != null);
            for (VerticalBiomeDefinition.Stage stage : STAGES) out.writeBoolean(entry.getFeature(stage) != null);
        }
    }

    private static void state(DataOutputStream out, IBlockState value) throws IOException {
        out.writeBoolean(value != null);
        if (value == null) return;
        NBTTagCompound tag = NBTUtil.writeBlockState(new NBTTagCompound(), value);
        out.writeUTF(tag.getString("Name"));
        NBTTagCompound properties = tag.getCompoundTag("Properties");
        String[] keys = properties.getKeySet().toArray(new String[0]);
        Arrays.sort(keys);
        out.writeInt(keys.length);
        for (String key : keys) {
            out.writeUTF(key);
            out.writeUTF(properties.getString(key));
        }
    }

    private static void ores(DataOutputStream out, FFDModernStoneProvider stones) throws IOException {
        int[] counts = {
                FFDConfig.modernDirtCount, FFDConfig.modernGravelCount, FFDConfig.modernGraniteLowerCount,
                FFDConfig.modernGraniteUpperRarity, FFDConfig.modernDioriteLowerCount, FFDConfig.modernDioriteUpperRarity,
                FFDConfig.modernAndesiteLowerCount, FFDConfig.modernAndesiteUpperRarity, FFDConfig.modernTuffCount,
                FFDConfig.modernCoalUpperCount, FFDConfig.modernCoalLowerCount, FFDConfig.modernIronUpperCount,
                FFDConfig.modernIronMiddleCount, FFDConfig.modernIronSmallCount, FFDConfig.modernGoldCount,
                FFDConfig.modernGoldLowerMaxCount, FFDConfig.modernGoldExtraCount, FFDConfig.modernRedstoneCount,
                FFDConfig.modernRedstoneLowerCount, FFDConfig.modernDiamondCount, FFDConfig.modernDiamondBuriedCount,
                FFDConfig.modernDiamondLargeRarity, FFDConfig.modernLapisCount, FFDConfig.modernLapisBuriedCount,
                FFDConfig.modernCopperCount, FFDConfig.modernEmeraldCount, FFDConfig.modernInfestedCount
        };
        for (int count : counts) out.writeInt(count);
        state(out, stones.deepslate());
        state(out, stones.tuff());
        state(out, stones.coalOre());
        state(out, stones.ironOre());
        state(out, stones.copperOre());
        state(out, stones.goldOre());
        state(out, stones.redstoneOre());
        state(out, stones.lapisOre());
        state(out, stones.diamondOre());
        state(out, stones.emeraldOre());
        state(out, stones.infestedDeepslate());
        state(out, stones.rawIronBlock());
        state(out, stones.rawCopperBlock());
        state(out, stones.normalCopperOre());
        state(out, stones.dripstoneBlock());
        state(out, stones.pointedDripstone(EnumFacing.UP, "tip"));
        if (!stones.hasDeepBase()) {
            out.writeInt(0);
            return;
        }
        List<FFDDeepslateOreCompat.Generation> extra = FFDDeepslateOreCompat.generations();
        out.writeInt(extra.size());
        for (FFDDeepslateOreCompat.Generation ore : extra) {
            state(out, ore.state());
            out.writeLong(ore.salt());
            out.writeInt(ore.count());
            out.writeInt(ore.size());
            out.writeInt(ore.minY());
            out.writeInt(ore.maxY());
            out.writeBoolean(ore.trapezoid());
            out.writeInt(ore.plateau());
            out.writeFloat(ore.discardChance());
        }
    }

    private static void geodes(DataOutputStream out) throws IOException {
        out.writeInt(FFDConfig.amethystGeodeRarity);
        out.writeInt(FFDConfig.amethystGeodeMinY);
        out.writeInt(FFDConfig.amethystGeodeMaxY);
        out.writeInt(FFDConfig.amethystGeodeOuterWallMin);
        out.writeInt(FFDConfig.amethystGeodeOuterWallMax);
        out.writeInt(FFDConfig.amethystGeodeDistributionMin);
        out.writeInt(FFDConfig.amethystGeodeDistributionMax);
        out.writeInt(FFDConfig.amethystGeodePointOffsetMin);
        out.writeInt(FFDConfig.amethystGeodePointOffsetMax);
        out.writeFloat(FFDConfig.amethystGeodeCrackChance);
        out.writeFloat(FFDConfig.amethystGeodeBuddingChance);
        out.writeFloat(FFDConfig.amethystGeodeBudPlacementChance);
        state(out, WorldGenAmethystGeodes.resolve(FFDBlocks.AMETHYST_BLOCK, "amethyst_block"));
        state(out, WorldGenAmethystGeodes.resolve(FFDBlocks.BUDDING_AMETHYST, "budding_amethyst"));
        state(out, WorldGenAmethystGeodes.resolve(FFDBlocks.CALCITE, "calcite"));
        state(out, WorldGenAmethystGeodes.resolve(FFDBlocks.SMOOTH_BASALT, "smooth_basalt"));
        state(out, WorldGenAmethystGeodes.resolve(FFDBlocks.SMALL_AMETHYST_BUD, "small_amethyst_bud"));
        state(out, WorldGenAmethystGeodes.resolve(FFDBlocks.MEDIUM_AMETHYST_BUD, "medium_amethyst_bud"));
        state(out, WorldGenAmethystGeodes.resolve(FFDBlocks.LARGE_AMETHYST_BUD, "large_amethyst_bud"));
        state(out, WorldGenAmethystGeodes.resolve(FFDBlocks.AMETHYST_CLUSTER, "amethyst_cluster"));
        state(out, FFDItems.isBlockRegistered(FFDBlocks.CALCITE) ? FFDBlocks.CALCITE.getDefaultState()
                : FFDCompat.getExternalBlockState(FFDCompat.Feature.AMETHYST, "calcite"));
        state(out, FFDItems.isBlockRegistered(FFDBlocks.POWDER_SNOW) ? FFDBlocks.POWDER_SNOW.getDefaultState()
                : FFDCompat.getExternalBlockState(FFDCompat.Feature.POWDER_SNOW, "powder_snow"));
    }

    private static void caves(DataOutputStream out) throws IOException {
        int[] parameters = {
                FFDConfig.dripstoneLargeMinAttempts, FFDConfig.dripstoneLargeMaxAttempts,
                FFDConfig.dripstoneClusterMinAttempts, FFDConfig.dripstoneClusterMaxAttempts,
                FFDConfig.dripstonePointedMinAttempts, FFDConfig.dripstonePointedMaxAttempts,
                FFDConfig.glowLichenSurfaceOffset, FFDConfig.lushCaveWaterPoolChance,
                FFDConfig.lushCaveMossFloorAttempts, FFDConfig.lushCaveMossCeilingAttempts,
                FFDConfig.lushCaveTallGrassAboveNoiseCount, FFDConfig.lushCaveTallGrassRarity,
                FFDConfig.lushCaveTallGrassPatchAttempts, FFDConfig.lushCaveTallGrassHorizontalOffset,
                FFDConfig.lushCaveTallGrassVerticalOffset, FFDConfig.lushCaveMossPatchMinRadius,
                FFDConfig.lushCaveMossPatchMaxRadius, FFDConfig.lushCaveMossPatchVerticalRange,
                FFDConfig.lushCaveMossCeilingMinDepth, FFDConfig.lushCaveMossCeilingMaxDepth,
                FFDConfig.lushCaveClayAttempts, FFDConfig.lushCaveVineAttempts, FFDConfig.lushCaveSporeBlossomAttempts,
                FFDConfig.lushCaveGlowLichenMinAttempts, FFDConfig.lushCaveGlowLichenMaxAttempts,
                FFDConfig.lushCaveGlowLichenSearchRange, FFDConfig.lushCaveClassicVineAttempts,
                FFDConfig.lushCaveAzaleaTreeMin, FFDConfig.lushCaveAzaleaTreeMax, FFDConfig.lushCaveRootColumnMaxHeight,
                FFDConfig.lushCaveRootPlacementAttempts, FFDConfig.lushCaveRootRadius,
                FFDConfig.lushCaveHangingRootPlacementAttempts, FFDConfig.lushCaveHangingRootRadius,
                FFDConfig.lushCaveHangingRootsVerticalSpan, FFDConfig.lushCaveRequiredVerticalSpaceForTree,
                FFDConfig.lushCaveAllowedVerticalWaterForTree, FFDConfig.lushCaveClayPatchMinRadius,
                FFDConfig.lushCaveClayPatchMaxRadius, FFDConfig.lushCaveClayPatchDepth,
                FFDConfig.lushCaveDryClayVerticalRange, FFDConfig.lushCaveWaterClayVerticalRange,
                FFDConfig.lushCaveDryDripleafChance, FFDConfig.lushCaveWaterDripleafChance
        };
        for (int parameter : parameters) out.writeInt(parameter);
        out.writeFloat(FFDConfig.lushCaveTallGrassNoiseThreshold);
        out.writeFloat(FFDConfig.lushCaveMossEdgeColumnChance);
        out.writeFloat(FFDConfig.lushCaveMossFloorVegetationChance);
        out.writeFloat(FFDConfig.lushCaveMossCeilingVineChance);
        out.writeFloat(FFDConfig.lushCaveGlowLichenSpreadChance);
        out.writeFloat(FFDConfig.lushCaveClayExtraBottomChance);
        out.writeFloat(FFDConfig.lushCaveClayEdgeColumnChance);
        FFDLushCaveBlockProvider lush = FFDLushCaveBlockProvider.get();
        state(out, lush.mossBlock());
        state(out, lush.mossCarpet());
        state(out, lush.azalea(false));
        state(out, lush.azalea(true));
        state(out, lush.azaleaLeaves(false));
        state(out, lush.azaleaLeaves(true));
        state(out, lush.rootedDirt());
        state(out, lush.hangingRoots());
        state(out, lush.sporeBlossom());
        state(out, lush.caveVines(false, false));
        state(out, lush.caveVines(true, false));
        state(out, lush.smallDripleaf(EnumFacing.NORTH, BlockDoublePlant.EnumBlockHalf.LOWER, false));
        state(out, lush.bigDripleafStem(EnumFacing.NORTH, false));
        state(out, lush.bigDripleaf(EnumFacing.NORTH, false));
        state(out, lush.bigDripleaf(EnumFacing.NORTH, true));
    }
}
