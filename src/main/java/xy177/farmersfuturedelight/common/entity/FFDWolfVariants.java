package xy177.farmersfuturedelight.common.entity;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.entity.EnumCreatureType;
import net.minecraft.entity.IEntityLivingData;
import net.minecraft.entity.passive.EntityWolf;
import net.minecraft.init.Biomes;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.WeightedRandom;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.BiomeProvider;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.world.biome.FFDBiomeCompatibility;
import xy177.farmersfuturedelight.common.world.biome.FFDModernBiomeProvider;

@Mod.EventBusSubscriber(modid = FarmerFutureDelight.MODID)
public enum FFDWolfVariants implements IEntityLivingData {
    PALE(""), WOODS("_woods"), ASHEN("_ashen"), BLACK("_black"), CHESTNUT("_chestnut"),
    SNOWY("_snowy"), RUSTY("_rusty"), SPOTTED("_spotted"), STRIPED("_striped");

    private static final String APPEARANCE = "FFDWolfAppearance";
    private static final ResourceLocation COLLAR = new ResourceLocation(FarmerFutureDelight.MODID,
            "textures/entity/wolf/wolf_collar.png");
    private static final FFDWolfVariants[] VARIANTS = values();
    private static final Biome.SpawnListEntry FOREST = new Biome.SpawnListEntry(EntityWolf.class, 5, 4, 4);
    private static final Biome.SpawnListEntry GROVE = new Biome.SpawnListEntry(EntityWolf.class, 1, 1, 1);
    private static final Biome.SpawnListEntry TAIGA = new Biome.SpawnListEntry(EntityWolf.class, 8, 4, 4);
    private static final Biome.SpawnListEntry SPARSE_JUNGLE = new Biome.SpawnListEntry(EntityWolf.class, 8, 2, 4);
    private static final Biome.SpawnListEntry SAVANNA_PLATEAU = new Biome.SpawnListEntry(EntityWolf.class, 8, 4, 8);
    private static final Biome.SpawnListEntry WOODED_BADLANDS = new Biome.SpawnListEntry(EntityWolf.class, 2, 4, 8);
    private final ResourceLocation[][] textures = new ResourceLocation[2][3];

    FFDWolfVariants(String suffix) {
        String[] states = {"", "_tame", "_angry"};
        for (int state = 0; state < states.length; state++) {
            String path = "textures/entity/wolf/wolf" + suffix + states[state];
            textures[0][state] = new ResourceLocation(FarmerFutureDelight.MODID, path + ".png");
            textures[1][state] = new ResourceLocation(FarmerFutureDelight.MODID, path + "_baby.png");
        }
    }

    public static FFDWolfVariants get(EntityWolf wolf) {
        int id = Byte.toUnsignedInt(wolf.getEntityData().getByte(APPEARANCE));
        return id < VARIANTS.length ? VARIANTS[id] : PALE;
    }

    public static void set(EntityWolf wolf, int id) {
        if (id >= 0 && id < VARIANTS.length) VARIANTS[id].apply(wolf);
    }

    public void apply(EntityWolf wolf) {
        wolf.getEntityData().setByte(APPEARANCE, (byte) ordinal());
    }

    static IEntityLivingData initialize(EntityWolf wolf, IEntityLivingData data) {
        if (data instanceof FFDWolfVariants) {
            ((FFDWolfVariants) data).apply(wolf);
            return data;
        }
        if (!wolf.getEntityData().hasKey(APPEARANCE)) {
            BlockPos pos = new BlockPos(wolf);
            forBiome(biomePath(wolf.world, pos, wolf.world.getBiome(pos))).apply(wolf);
        }
        return data == null ? get(wolf) : data;
    }

    public static ResourceLocation texture(EntityWolf wolf, boolean baby) {
        return get(wolf).textures[baby ? 1 : 0][wolf.isTamed() ? 1 : wolf.isAngry() ? 2 : 0];
    }

    public static ResourceLocation adultTexture(EntityWolf wolf) {
        return wolf.getClass() == EntityWolf.class ? texture(wolf, false) : null;
    }

    public static ResourceLocation collarTexture(ResourceLocation original, EntityWolf wolf) {
        return wolf.getClass() == EntityWolf.class ? COLLAR : original;
    }

    public static FFDWolfVariants forBiome(String biome) {
        switch (biome) {
            case "forest": case "forest_hills": return WOODS;
            case "snowy_taiga": case "taiga_cold": case "taiga_cold_hills": case "mutated_taiga_cold": return ASHEN;
            case "old_growth_pine_taiga": case "redwood_taiga": case "redwood_taiga_hills": return BLACK;
            case "old_growth_spruce_taiga": case "mutated_redwood_taiga": case "mutated_redwood_taiga_hills": return CHESTNUT;
            case "grove": return SNOWY;
            case "jungle": case "jungle_hills": case "jungle_edge": case "mutated_jungle":
            case "mutated_jungle_edge": case "sparse_jungle": case "bamboo_jungle": return RUSTY;
            case "savanna": case "savanna_plateau": case "savanna_rock": case "mutated_savanna":
            case "mutated_savanna_rock": case "windswept_savanna": return SPOTTED;
            case "badlands": case "eroded_badlands": case "wooded_badlands": case "mesa":
            case "mesa_rock": case "mesa_clear_rock": case "mutated_mesa":
            case "mutated_mesa_rock": case "mutated_mesa_clear_rock": return STRIPED;
            default: return PALE;
        }
    }

    public static boolean managed(Biome biome) {
        ResourceLocation name = biome.getRegistryName();
        return name != null && ("minecraft".equals(name.getResourceDomain())
                || FarmerFutureDelight.MODID.equals(name.getResourceDomain()));
    }

    public static String biomePath(World world, BlockPos pos, Biome recorded) {
        Biome biome = FFDBiomeCompatibility.getBiomeForSurfaceVariant(world, pos, recorded);
        if (!managed(biome)) return "";
        BiomeProvider provider = world.getBiomeProvider();
        if (biome == recorded && provider instanceof FFDModernBiomeProvider && !provider.isFixedBiome()
                && provider.getBiome(pos) == recorded) {
            return ((FFDModernBiomeProvider) provider).resolver().sampleFuzzy(pos.getX(), pos.getZ()).biome
                    .id().substring("minecraft:".length());
        }
        return biome.getRegistryName().getResourcePath();
    }

    public static Biome.SpawnListEntry spawnEntry(String biome) {
        switch (biome) {
            case "forest": case "forest_hills": return FOREST;
            case "grove": return GROVE;
            case "taiga": case "taiga_hills": case "mutated_taiga": return TAIGA;
            case "sparse_jungle": case "jungle_edge": case "mutated_jungle_edge": return SPARSE_JUNGLE;
            case "savanna_plateau": case "savanna_rock": return SAVANNA_PLATEAU;
            case "wooded_badlands": case "mesa_rock": case "mutated_mesa_rock": return WOODED_BADLANDS;
            default:
                FFDWolfVariants variant = forBiome(biome);
                return variant == ASHEN || variant == BLACK || variant == CHESTNUT ? TAIGA : null;
        }
    }

    public static void updateSpawns(List<Biome.SpawnListEntry> spawns, String biome) {
        if (spawns instanceof ObjectArrayList) {
            ObjectArrayList<?> list = (ObjectArrayList<?>) spawns;
            Object[] entries = list.elements();
            int size = list.size(), kept = 0;
            for (int i = 0; i < size; i++) {
                if (((Biome.SpawnListEntry) entries[i]).entityClass != EntityWolf.class) entries[kept++] = entries[i];
            }
            if (kept < size) list.removeElements(kept, size);
        } else {
            spawns.removeIf(entry -> entry.entityClass == EntityWolf.class);
        }
        Biome.SpawnListEntry entry = spawnEntry(biome);
        if (entry != null) spawns.add(entry);
    }

    @SubscribeEvent
    public static void onPotentialSpawns(WorldEvent.PotentialSpawns event) {
        if (event.getType() != EnumCreatureType.CREATURE) return;
        World world = event.getWorld();
        BlockPos pos = event.getPos();
        Biome biome = world.getBiome(pos);
        if (managed(biome)) updateSpawns(event.getList(), biomePath(world, pos, biome));
    }

    public static List<Biome.SpawnListEntry> worldgenSpawns(Biome biome, EnumCreatureType type, World world,
            int x, int z, int width, int depth) {
        List<Biome.SpawnListEntry> original = biome.getSpawnableList(type);
        if (!managed(biome)) return original;
        BlockPos center = new BlockPos(x + width / 2, 0, z + depth / 2);
        ObjectArrayList<Biome.SpawnListEntry> spawns = new ObjectArrayList<>(original);
        updateSpawns(spawns, biomePath(world, world.getTopSolidOrLiquidBlock(center), biome));
        return spawns;
    }

    public static Biome.SpawnListEntry selectWorldgenSpawn(Random worldRandom, List<Biome.SpawnListEntry> spawns,
            Random chunkRandom) {
        Object[] entries = spawns instanceof ObjectArrayList ? ((ObjectArrayList<?>) spawns).elements() : null;
        for (int i = 0, size = spawns.size(); i < size; i++) {
            Biome.SpawnListEntry entry = entries == null ? spawns.get(i) : (Biome.SpawnListEntry) entries[i];
            if (entry.entityClass == EntityArmadillo.class) return WeightedRandom.getRandomItem(chunkRandom, spawns);
        }
        return WeightedRandom.getRandomItem(worldRandom, spawns);
    }

    public static float worldgenSpawnChance(Biome biome, World world, int x, int z, int width, int depth) {
        if (biome != Biomes.MESA && biome != Biomes.MESA_ROCK && biome != Biomes.MESA_CLEAR_ROCK
                && biome != Biomes.MUTATED_MESA && biome != Biomes.MUTATED_MESA_ROCK
                && biome != Biomes.MUTATED_MESA_CLEAR_ROCK) {
            return biome.getSpawningChance();
        }
        BiomeProvider provider = world.getBiomeProvider();
        if (provider instanceof FFDModernBiomeProvider && !provider.isFixedBiome()) {
            int centerX = x + width / 2;
            int centerZ = z + depth / 2;
            switch (((FFDModernBiomeProvider) provider).resolver().sampleFuzzy(centerX, centerZ).biome) {
                case WOODED_BADLANDS: return 0.04F;
                case BADLANDS:
                case ERODED_BADLANDS: return 0.03F;
                default: break;
            }
        }
        return biome == Biomes.MESA_ROCK || biome == Biomes.MUTATED_MESA_ROCK ? 0.04F : 0.03F;
    }
}
