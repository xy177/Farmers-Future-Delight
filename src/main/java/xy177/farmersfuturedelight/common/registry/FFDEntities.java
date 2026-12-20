package xy177.farmersfuturedelight.common.registry;

import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;

import net.minecraft.block.material.Material;
import net.minecraft.entity.EnumCreatureType;
import net.minecraft.entity.monster.EntitySkeleton;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.entity.passive.EntityChicken;
import net.minecraft.entity.passive.EntityCow;
import net.minecraft.entity.passive.EntityPig;
import net.minecraft.entity.passive.EntitySheep;
import net.minecraft.entity.passive.EntitySquid;
import net.minecraft.entity.passive.EntityZombieHorse;
import net.minecraft.init.Biomes;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.biome.Biome;
import net.minecraftforge.fml.common.registry.EntityRegistry;
import net.minecraftforge.common.BiomeDictionary;
import net.minecraftforge.common.util.EnumHelper;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.FFDCompat;
import xy177.farmersfuturedelight.common.FFDConfig;
import xy177.farmersfuturedelight.common.entity.EntityAbstractFish;
import xy177.farmersfuturedelight.common.entity.EntityArmadillo;
import xy177.farmersfuturedelight.common.entity.EntityBogged;
import xy177.farmersfuturedelight.common.entity.EntityParched;
import xy177.farmersfuturedelight.common.entity.EntityCamel;
import xy177.farmersfuturedelight.common.entity.EntityGoat;
import xy177.farmersfuturedelight.common.entity.EntityGlowSquid;
import xy177.farmersfuturedelight.common.entity.EntityTurtle;
import xy177.farmersfuturedelight.common.entity.EntityCod;
import xy177.farmersfuturedelight.common.entity.EntitySalmon;
import xy177.farmersfuturedelight.common.entity.EntityPufferfish;
import xy177.farmersfuturedelight.common.entity.EntityTropicalFish;
import xy177.farmersfuturedelight.common.entity.EntityDolphin;
import xy177.farmersfuturedelight.common.entity.EntityDrowned;
import xy177.farmersfuturedelight.common.entity.EntityCat;
import xy177.farmersfuturedelight.common.entity.EntityFox;
import xy177.farmersfuturedelight.common.entity.EntityFrostbite;
import xy177.farmersfuturedelight.common.entity.EntityPanda;
import xy177.farmersfuturedelight.common.entity.EntityPillager;
import xy177.farmersfuturedelight.common.entity.EntityRavager;

public final class FFDEntities {
    private static final Logger LOGGER = LogManager.getLogger("FFD Entity Spawns");
    public static final EnumCreatureType UNDERGROUND_WATER_CREATURE =
            EnumHelper.addCreatureType("FFD_UNDERGROUND_WATER_CREATURE",
                    EntityGlowSquid.class, 5, Material.WATER, true, false);
    public static final EnumCreatureType WATER_AMBIENT =
            EnumHelper.addCreatureType("FFD_WATER_AMBIENT",
                    EntityAbstractFish.class, 20, Material.WATER, true, false);
    public static final ResourceLocation GLOW_SQUID_ID =
            new ResourceLocation(FarmerFutureDelight.MODID, "glow_squid");
    public static final ResourceLocation TURTLE_ID =
            new ResourceLocation(FarmerFutureDelight.MODID, "turtle");
    public static final ResourceLocation AXOLOTL_ID =
            new ResourceLocation(FarmerFutureDelight.MODID, "axolotl");
    public static final ResourceLocation GOAT_ID =
            new ResourceLocation(FarmerFutureDelight.MODID, "goat");
    public static final ResourceLocation BEE_ID =
            new ResourceLocation(FarmerFutureDelight.MODID, "bee");
    public static final ResourceLocation PHANTOM_ID =
            new ResourceLocation(FarmerFutureDelight.MODID, "phantom");
    public static final ResourceLocation ALLAY_ID =
            new ResourceLocation(FarmerFutureDelight.MODID, "allay");
    public static final ResourceLocation FROG_ID = new ResourceLocation(FarmerFutureDelight.MODID, "frog");
    public static final ResourceLocation TADPOLE_ID = new ResourceLocation(FarmerFutureDelight.MODID, "tadpole");
    public static final ResourceLocation WARDEN_ID = new ResourceLocation(FarmerFutureDelight.MODID, "warden");
    public static final ResourceLocation SNIFFER_ID = new ResourceLocation(FarmerFutureDelight.MODID, "sniffer");
    public static final ResourceLocation ARMADILLO_ID = new ResourceLocation(FarmerFutureDelight.MODID, "armadillo");
    public static final ResourceLocation CAMEL_HUSK_ID = new ResourceLocation(FarmerFutureDelight.MODID, "camel_husk");
    public static final ResourceLocation PARCHED_ID = new ResourceLocation(FarmerFutureDelight.MODID, "parched");
    public static final ResourceLocation BOGGED_ID = new ResourceLocation(FarmerFutureDelight.MODID, "bogged");
    public static final ResourceLocation BREEZE_ID = new ResourceLocation(FarmerFutureDelight.MODID, "breeze");
    public static final ResourceLocation NAUTILUS_ID = new ResourceLocation(FarmerFutureDelight.MODID, "nautilus");
    public static final ResourceLocation ZOMBIE_NAUTILUS_ID = new ResourceLocation(FarmerFutureDelight.MODID, "zombie_nautilus");
    public static final ResourceLocation CAMEL_ID = new ResourceLocation(FarmerFutureDelight.MODID, "camel");
    public static final ResourceLocation GLOW_ITEM_FRAME_ID =
            new ResourceLocation(FarmerFutureDelight.MODID, "glow_item_frame");
    public static final ResourceLocation COD_ID =
            new ResourceLocation(FarmerFutureDelight.MODID, "cod");
    public static final ResourceLocation SALMON_ID =
            new ResourceLocation(FarmerFutureDelight.MODID, "salmon");
    public static final ResourceLocation PUFFERFISH_ID =
            new ResourceLocation(FarmerFutureDelight.MODID, "pufferfish");
    public static final ResourceLocation TROPICAL_FISH_ID =
            new ResourceLocation(FarmerFutureDelight.MODID, "tropical_fish");
    public static final ResourceLocation DOLPHIN_ID =
            new ResourceLocation(FarmerFutureDelight.MODID, "dolphin");
    public static final ResourceLocation DROWNED_ID =
            new ResourceLocation(FarmerFutureDelight.MODID, "drowned");
    public static final ResourceLocation CAT_ID =
            new ResourceLocation(FarmerFutureDelight.MODID, "cat");
    public static final ResourceLocation FOX_ID =
            new ResourceLocation(FarmerFutureDelight.MODID, "fox");
    public static final ResourceLocation PIGLIN_ID = new ResourceLocation(FarmerFutureDelight.MODID, "piglin");
    public static final ResourceLocation PIGLIN_BRUTE_ID = new ResourceLocation(FarmerFutureDelight.MODID, "piglin_brute");
    public static final ResourceLocation STRIDER_ID =
            new ResourceLocation(FarmerFutureDelight.MODID, "strider");
    public static final ResourceLocation HOGLIN_ID =
            new ResourceLocation(FarmerFutureDelight.MODID, "hoglin");
    public static final ResourceLocation ZOGLIN_ID =
            new ResourceLocation(FarmerFutureDelight.MODID, "zoglin");
    public static final ResourceLocation PANDA_ID =
            new ResourceLocation(FarmerFutureDelight.MODID, "panda");
    public static final ResourceLocation PILLAGER_ID =
            new ResourceLocation(FarmerFutureDelight.MODID, "pillager");
    public static final ResourceLocation RAVAGER_ID =
            new ResourceLocation(FarmerFutureDelight.MODID, "ravager");
    public static final ResourceLocation WANDERING_TRADER_ID =
            new ResourceLocation(FarmerFutureDelight.MODID, "wandering_trader");
    public static final ResourceLocation TRADER_LLAMA_ID =
            new ResourceLocation(FarmerFutureDelight.MODID, "trader_llama");
    public static final ResourceLocation TRIDENT_ID =
            new ResourceLocation(FarmerFutureDelight.MODID, "trident");
    public static final ResourceLocation CROSSBOW_ARROW_ID =
            new ResourceLocation(FarmerFutureDelight.MODID, "crossbow_arrow");
    private FFDEntities() {
    }

    public static void registerSpawns() {
        Biome[] deserts = {Biomes.DESERT, Biomes.DESERT_HILLS, Biomes.MUTATED_DESERT};
        for (Biome biome : deserts) {
            for (Biome.SpawnListEntry spawn : biome.getSpawnableList(EnumCreatureType.MONSTER)) {
                if (FFDConfig.isContentEnabled("parched") && spawn.entityClass == EntitySkeleton.class && spawn.itemWeight == 100) spawn.itemWeight = 50;
            }
        }
        if (FFDConfig.isContentEnabled("parched")) {
            EntityRegistry.addSpawn(EntityParched.class, 50, 4, 4, EnumCreatureType.MONSTER, deserts);
        }
        Biome[] zombieHorseBiomes = {Biomes.PLAINS, Biomes.MUTATED_PLAINS, Biomes.SAVANNA,
                Biomes.SAVANNA_PLATEAU, Biomes.MUTATED_SAVANNA, Biomes.MUTATED_SAVANNA_ROCK};
        for (Biome biome : zombieHorseBiomes) {
            for (Biome.SpawnListEntry spawn : biome.getSpawnableList(EnumCreatureType.MONSTER)) {
                if (spawn.entityClass == EntityZombie.class && spawn.itemWeight == 95) spawn.itemWeight = 90;
            }
        }
        EntityRegistry.addSpawn(EntityZombieHorse.class, 5, 1, 1, EnumCreatureType.MONSTER, zombieHorseBiomes);
        if (FFDConfig.isContentEnabled("bogged")) {
            EntityRegistry.addSpawn(EntityBogged.class, 30, 4, 4, EnumCreatureType.MONSTER,
                    Biomes.SWAMPLAND, Biomes.MUTATED_SWAMPLAND, FFDBiomes.MANGROVE_SWAMP);
        }
        if (FFDConfig.camelMode != FFDConfig.FeatureMode.DISABLED) {
            EntityRegistry.addSpawn(EntityCamel.class, 1, 1, 1, EnumCreatureType.CREATURE,
                    Biomes.DESERT, Biomes.DESERT_HILLS, Biomes.MUTATED_DESERT);
        }
        Biome[] badlands = {Biomes.MESA, Biomes.MESA_ROCK, Biomes.MESA_CLEAR_ROCK,
                Biomes.MUTATED_MESA, Biomes.MUTATED_MESA_ROCK, Biomes.MUTATED_MESA_CLEAR_ROCK};
        if (FFDConfig.isContentEnabled("armadillo")) {
            EntityRegistry.addSpawn(EntityArmadillo.class, 6, 1, 2, EnumCreatureType.CREATURE, badlands);
        }
        if (FFDConfig.isContentEnabled("armadillo")) {
            EntityRegistry.addSpawn(EntityArmadillo.class, 10, 2, 3, EnumCreatureType.CREATURE,
                    Biomes.SAVANNA, Biomes.SAVANNA_PLATEAU, Biomes.MUTATED_SAVANNA, Biomes.MUTATED_SAVANNA_ROCK);
        }
        EntityRegistry.addSpawn(EntitySheep.class, 12, 4, 4, EnumCreatureType.CREATURE, badlands);
        EntityRegistry.addSpawn(EntityPig.class, 10, 4, 4, EnumCreatureType.CREATURE, badlands);
        EntityRegistry.addSpawn(EntityChicken.class, 10, 4, 4, EnumCreatureType.CREATURE, badlands);
        EntityRegistry.addSpawn(EntityCow.class, 8, 4, 4, EnumCreatureType.CREATURE, badlands);
        if (FFDConfig.frogMode != FFDConfig.FeatureMode.DISABLED) {
            EntityRegistry.addSpawn(xy177.farmersfuturedelight.common.entity.EntityFrog.class,
                    10, 2, 5, EnumCreatureType.CREATURE, Biomes.SWAMPLAND, FFDBiomes.MANGROVE_SWAMP);
        }
        registerSquidSpawns();
        if (isLocalGlowSquidEnabled() && FFDConfig.glowSquidSpawnWeight > 0) {
            for (Biome biome : net.minecraftforge.fml.common.registry.ForgeRegistries.BIOMES) {
                Set<BiomeDictionary.Type> types = BiomeDictionary.getTypes(biome);
                if (biome != Biomes.VOID
                        && !types.contains(BiomeDictionary.Type.NETHER)
                        && !types.contains(BiomeDictionary.Type.END)
                        && !types.contains(BiomeDictionary.Type.VOID)) {
                    try {
                        EntityRegistry.addSpawn(EntityGlowSquid.class,
                                FFDConfig.glowSquidSpawnWeight,
                                FFDConfig.glowSquidMinGroupSize,
                                FFDConfig.glowSquidMaxGroupSize,
                                UNDERGROUND_WATER_CREATURE, biome);
                    } catch (UnsupportedOperationException e) {
                        LOGGER.warn("Skipping glow squid spawns in {}: biome spawn list rejected registration",
                                biome.getRegistryName());
                    }
                }
            }
        }
        if (isLocalTurtleEnabled() && FFDConfig.turtleSpawnWeight > 0) {
            EntityRegistry.addSpawn(EntityTurtle.class,
                    FFDConfig.turtleSpawnWeight,
                    FFDConfig.turtleMinGroupSize,
                    FFDConfig.turtleMaxGroupSize,
                    EnumCreatureType.CREATURE,
                    Biomes.BEACH);
        }
        if (isLocalGoatEnabled() && FFDConfig.goatSpawnWeight > 0) {
            EntityRegistry.addSpawn(EntityGoat.class,
                    FFDConfig.goatSpawnWeight,
                    FFDConfig.goatMinGroupSize,
                    FFDConfig.goatMaxGroupSize,
                    EnumCreatureType.CREATURE,
                    FFDBiomes.SNOWY_SLOPES,
                    FFDBiomes.JAGGED_PEAKS,
                    FFDBiomes.FROZEN_PEAKS);
        }
        registerFishSpawns();
        registerDolphinSpawns();
        if (FFDConfig.isContentEnabled("nautilus")) {
            EntityRegistry.addSpawn(xy177.farmersfuturedelight.common.entity.EntityNautilus.class, 5, 1, 1,
                    EnumCreatureType.WATER_CREATURE, Biomes.OCEAN, Biomes.DEEP_OCEAN,
                    FFDBiomes.WARM_OCEAN, FFDBiomes.LUKEWARM_OCEAN, FFDBiomes.DEEP_LUKEWARM_OCEAN);
        }
        if (FFDConfig.isContentEnabled("nautilus")) {
            EntityRegistry.addSpawn(xy177.farmersfuturedelight.common.entity.EntityNautilus.class, 2, 1, 1,
                    EnumCreatureType.WATER_CREATURE, Biomes.FROZEN_OCEAN, FFDBiomes.COLD_OCEAN,
                    FFDBiomes.DEEP_COLD_OCEAN, FFDBiomes.FROZEN_OCEAN, FFDBiomes.DEEP_FROZEN_OCEAN);
        }
        registerDrownedSpawns();
        if (FFDConfig.isContentEnabled("frostbite")) {
            EntityRegistry.addSpawn(EntityFrostbite.class, 25, 4, 4, EnumCreatureType.MONSTER,
                    Biomes.FROZEN_RIVER, Biomes.FROZEN_OCEAN,
                    FFDBiomes.FROZEN_OCEAN, FFDBiomes.DEEP_FROZEN_OCEAN);
        }
        if (FFDConfig.isContentEnabled("frostbite")) {
            EntityRegistry.addSpawn(EntityFrostbite.class, 10, 4, 4, EnumCreatureType.MONSTER,
                    Biomes.MUTATED_ICE_FLATS, Biomes.ICE_PLAINS, FFDBiomes.FROZEN_PEAKS,
                    FFDBiomes.JAGGED_PEAKS, FFDBiomes.SNOWY_SLOPES);
        }
        registerFoxSpawns();
        registerPandaSpawns();
    }

    public static boolean isGlowSquidEnabled() {
        return FFDCompat.isEnabled(FFDConfig.glowSquidMode, FFDCompat.Feature.GLOW_SQUID);
    }

    public static boolean isTurtleEnabled() {
        return FFDItems.isTurtleEnabled();
    }

    public static boolean isAxolotlEnabled() {
        return FFDItems.isAxolotlEnabled();
    }

    public static boolean isGoatEnabled() {
        return FFDItems.isGoatEnabled();
    }

    public static boolean isPhantomEnabled() {
        return FFDItems.isPhantomEnabled();
    }

    public static boolean isLocalGlowSquidEnabled() {
        return FFDCompat.isLocalEntityEnabled(FFDConfig.glowSquidMode,
                FFDCompat.Feature.GLOW_SQUID, GLOW_SQUID_ID, "glow_squid");
    }

    public static boolean isLocalTurtleEnabled() {
        return FFDCompat.isLocalEntityEnabled(FFDConfig.turtleMode,
                FFDCompat.Feature.TURTLE, TURTLE_ID, "turtle");
    }

    public static boolean isLocalAxolotlEnabled() {
        return FFDCompat.isLocalEntityEnabled(FFDConfig.axolotlMode,
                FFDCompat.Feature.AXOLOTL, AXOLOTL_ID, "axolotl");
    }

    public static boolean isLocalGoatEnabled() {
        return FFDCompat.isEnabled(FFDConfig.goatMode);
    }

    public static boolean isLocalBeeEnabled() {
        return FFDConfig.isContentEnabled("bee") && FFDCompat.isLocalEntityEnabled(FFDConfig.honeyMode,
                FFDCompat.Feature.HONEY, BEE_ID, "bee");
    }

    public static boolean isLocalPhantomEnabled() {
        return FFDCompat.isLocalEntityEnabled(FFDConfig.phantomMode,
                FFDCompat.Feature.PHANTOM, PHANTOM_ID, "phantom");
    }

    public static boolean isLocalAllayEnabled() {
        return FFDCompat.isLocalEntityEnabled(FFDConfig.allayMode,
                FFDCompat.Feature.ALLAY, ALLAY_ID, "allay");
    }

    public static boolean isLocalGlowItemFrameEnabled() {
        return FFDCompat.isLocalEntityEnabled(FFDConfig.glowItemFrameMode,
                FFDCompat.Feature.GLOW_ITEM_FRAME, GLOW_ITEM_FRAME_ID,
                "glow_item_frame");
    }

    public static boolean isLocalCodEnabled() {
        return FFDConfig.isContentEnabled("cod") && FFDCompat.isLocalEntityEnabled(FFDConfig.fishMode,
                FFDCompat.Feature.FISH, COD_ID, "cod");
    }

    public static boolean isLocalSalmonEnabled() {
        return FFDConfig.isContentEnabled("salmon") && FFDCompat.isLocalEntityEnabled(FFDConfig.fishMode,
                FFDCompat.Feature.FISH, SALMON_ID, "salmon");
    }

    public static boolean isLocalPufferfishEnabled() {
        return FFDConfig.isContentEnabled("pufferfish") && FFDCompat.isLocalEntityEnabled(FFDConfig.fishMode,
                FFDCompat.Feature.FISH, PUFFERFISH_ID, "pufferfish");
    }

    public static boolean isLocalTropicalFishEnabled() {
        return FFDConfig.isContentEnabled("tropical_fish") && FFDCompat.isLocalEntityEnabled(FFDConfig.fishMode,
                FFDCompat.Feature.FISH, TROPICAL_FISH_ID, "tropical_fish");
    }

    public static boolean isLocalDolphinEnabled() {
        return FFDCompat.isLocalEntityEnabled(FFDConfig.dolphinMode,
                FFDCompat.Feature.DOLPHIN, DOLPHIN_ID, "dolphin");
    }

    public static boolean isDrownedEnabled() {
        return FFDCompat.isEnabled(FFDConfig.drownedMode, FFDCompat.Feature.DROWNED);
    }

    public static boolean isLocalDrownedEnabled() {
        return FFDCompat.isLocalEntityEnabled(FFDConfig.drownedMode,
                FFDCompat.Feature.DROWNED, DROWNED_ID, "drowned");
    }

    public static boolean isLocalCatEnabled() {
        return FFDCompat.isLocalEntityEnabled(FFDConfig.catMode,
                FFDCompat.Feature.CAT, CAT_ID, "cat");
    }

    public static boolean isLocalWanderingTraderEnabled() {
        return FFDCompat.isLocalEntityEnabled(FFDConfig.wanderingTraderMode,
                FFDCompat.Feature.WANDERING_TRADER, WANDERING_TRADER_ID, "wandering_trader");
    }

    public static boolean isLocalTraderLlamaEnabled() {
        return FFDCompat.isLocalEntityEnabled(FFDConfig.wanderingTraderMode,
                FFDCompat.Feature.WANDERING_TRADER, TRADER_LLAMA_ID, "trader_llama");
    }

    public static boolean isLocalFoxEnabled() {
        return FFDCompat.isLocalEntityEnabled(FFDConfig.foxMode,
                FFDCompat.Feature.FOX, FOX_ID, "fox");
    }

    public static boolean isLocalPiglinEnabled() {
        return FFDCompat.isLocalEntityEnabled(FFDConfig.piglinMode, FFDCompat.Feature.PIGLIN, PIGLIN_ID, "piglin");
    }

    public static boolean isLocalPiglinBruteEnabled() {
        return FFDCompat.isLocalEntityEnabled(FFDConfig.piglinBruteMode, FFDCompat.Feature.PIGLIN_BRUTE, PIGLIN_BRUTE_ID, "piglin_brute");
    }

    public static boolean isLocalStriderEnabled() {
        return FFDCompat.isLocalEntityEnabled(FFDConfig.striderMode,
                FFDCompat.Feature.STRIDER, STRIDER_ID, "strider");
    }

    public static boolean isLocalHoglinEnabled() {
        return FFDCompat.isLocalEntityEnabled(FFDConfig.hoglinMode,
                FFDCompat.Feature.HOGLIN, HOGLIN_ID, "hoglin");
    }

    public static boolean isLocalZoglinEnabled() {
        return FFDCompat.isLocalEntityEnabled(FFDConfig.zoglinMode,
                FFDCompat.Feature.ZOGLIN, ZOGLIN_ID, "zoglin");
    }

    public static boolean isLocalPandaEnabled() {
        return FFDCompat.isLocalEntityEnabled(FFDConfig.pandaMode,
                FFDCompat.Feature.PANDA, PANDA_ID, "panda");
    }

    public static boolean isLocalPillagerEnabled() {
        return FFDItems.isLocalCrossbowEnabled()
                && FFDCompat.isLocalEntityEnabled(FFDConfig.pillagerMode,
                FFDCompat.Feature.PILLAGER, PILLAGER_ID, "pillager");
    }

    public static boolean isLocalRavagerEnabled() {
        return FFDCompat.isLocalEntityEnabled(FFDConfig.ravagerMode,
                FFDCompat.Feature.RAVAGER, RAVAGER_ID, "ravager");
    }

    public static boolean isLocalTridentProjectileEnabled() {
        return isLocalDrownedEnabled() || FFDItems.isTridentEnabled();
    }

    public static void registerSquidSpawns() {
        for (Biome biome : net.minecraftforge.fml.common.registry.ForgeRegistries.BIOMES) {
            ResourceLocation id = biome.getRegistryName();
            if (id == null || !("minecraft".equals(id.getResourceDomain())
                    || FarmerFutureDelight.MODID.equals(id.getResourceDomain()))) {
                continue;
            }
            EntityRegistry.removeSpawn(EntitySquid.class, EnumCreatureType.WATER_CREATURE, biome);
            Set<BiomeDictionary.Type> types = BiomeDictionary.getTypes(biome);
            String path = id.getResourcePath().toLowerCase(Locale.ROOT);
            if (types.contains(BiomeDictionary.Type.RIVER)
                    || biome == Biomes.RIVER || biome == Biomes.FROZEN_RIVER) {
                EntityRegistry.addSpawn(EntitySquid.class, 2, 1, 4,
                        EnumCreatureType.WATER_CREATURE, biome);
                continue;
            }
            if (!types.contains(BiomeDictionary.Type.OCEAN)
                    && biome != Biomes.OCEAN && biome != Biomes.DEEP_OCEAN
                    && biome != Biomes.FROZEN_OCEAN) {
                continue;
            }
            boolean deep = path.contains("deep") || biome == Biomes.DEEP_OCEAN;
            boolean lukewarm = path.contains("lukewarm");
            boolean frozen = path.contains("frozen") || biome == Biomes.FROZEN_OCEAN
                    || types.contains(BiomeDictionary.Type.SNOWY);
            boolean cold = path.contains("cold") || types.contains(BiomeDictionary.Type.COLD);
            boolean warm = path.contains("warm") || types.contains(BiomeDictionary.Type.HOT);
            int weight = lukewarm ? deep ? 8 : 10 : frozen ? 1 : cold ? 3 : warm ? 10 : 1;
            int min = warm && !lukewarm && !frozen && !cold ? 4 : 1;
            int max = lukewarm && !deep ? 2 : 4;
            EntityRegistry.addSpawn(EntitySquid.class, weight, min, max,
                    EnumCreatureType.WATER_CREATURE, biome);
        }
    }

    public static void registerFishSpawns() {
        Set<Biome> neutralOceans = new LinkedHashSet<>();
        Set<Biome> coldOceans = new LinkedHashSet<>();
        Set<Biome> frozenOceans = new LinkedHashSet<>();
        Set<Biome> shallowWarmOceans = new LinkedHashSet<>();
        Set<Biome> deepWarmOceans = new LinkedHashSet<>();
        Set<Biome> shallowLukewarmOceans = new LinkedHashSet<>();
        Set<Biome> deepLukewarmOceans = new LinkedHashSet<>();
        Set<Biome> rivers = new LinkedHashSet<>();
        for (Biome biome : net.minecraftforge.fml.common.registry.ForgeRegistries.BIOMES) {
            ResourceLocation id = biome.getRegistryName();
            String path = id == null ? "" : id.getResourcePath().toLowerCase(Locale.ROOT);
            Set<BiomeDictionary.Type> types = BiomeDictionary.getTypes(biome);
            boolean ocean = types.contains(BiomeDictionary.Type.OCEAN)
                    || biome == Biomes.OCEAN || biome == Biomes.DEEP_OCEAN
                    || biome == Biomes.FROZEN_OCEAN;
            boolean river = types.contains(BiomeDictionary.Type.RIVER)
                    || biome == Biomes.RIVER || biome == Biomes.FROZEN_RIVER;
            if (river) {
                rivers.add(biome);
            }
            if (!ocean) {
                continue;
            }
            boolean deep = path.contains("deep") || biome == Biomes.DEEP_OCEAN;
            boolean lukewarm = path.contains("lukewarm");
            boolean frozen = path.contains("frozen") || biome == Biomes.FROZEN_OCEAN
                    || types.contains(BiomeDictionary.Type.SNOWY);
            boolean cold = path.contains("cold") || types.contains(BiomeDictionary.Type.COLD);
            boolean warm = path.contains("warm") || types.contains(BiomeDictionary.Type.HOT);
            if (lukewarm) {
                (deep ? deepLukewarmOceans : shallowLukewarmOceans).add(biome);
            } else if (frozen) {
                frozenOceans.add(biome);
            } else if (cold) {
                coldOceans.add(biome);
            } else if (warm) {
                (deep ? deepWarmOceans : shallowWarmOceans).add(biome);
            } else {
                neutralOceans.add(biome);
            }
        }
        if (isLocalCodEnabled()) {
            addSpawn(EntityCod.class, 10, 3, 6, WATER_AMBIENT, neutralOceans);
            addSpawn(EntityCod.class, 15, 3, 6, WATER_AMBIENT, coldOceans);
            addSpawn(EntityCod.class, 15, 3, 6, WATER_AMBIENT, shallowLukewarmOceans);
            addSpawn(EntityCod.class, 8, 3, 6, WATER_AMBIENT, deepLukewarmOceans);
        }
        if (isLocalSalmonEnabled()) {
            addSpawn(EntitySalmon.class, 15, 1, 5, WATER_AMBIENT, coldOceans);
            addSpawn(EntitySalmon.class, 15, 1, 5, WATER_AMBIENT, frozenOceans);
            addSpawn(EntitySalmon.class, 5, 1, 5, WATER_AMBIENT, rivers);
        }
        if (isLocalPufferfishEnabled()) {
            addSpawn(EntityPufferfish.class, 15, 1, 3, WATER_AMBIENT, shallowWarmOceans);
            addSpawn(EntityPufferfish.class, 5, 1, 3, WATER_AMBIENT, shallowLukewarmOceans);
            addSpawn(EntityPufferfish.class, 5, 1, 3, WATER_AMBIENT, deepLukewarmOceans);
        }
        if (isLocalTropicalFishEnabled()) {
            Set<Biome> tropical = new LinkedHashSet<>(shallowWarmOceans);
            tropical.addAll(deepWarmOceans);
            tropical.addAll(shallowLukewarmOceans);
            tropical.addAll(deepLukewarmOceans);
            tropical.add(FFDBiomes.MANGROVE_SWAMP);
            addSpawn(EntityTropicalFish.class, 25, 8, 8, WATER_AMBIENT, tropical);
        }
    }

    public static void registerDolphinSpawns() {
        if (!isLocalDolphinEnabled() || FFDConfig.dolphinSpawnWeight <= 0) {
            return;
        }
        Set<Biome> neutral = new LinkedHashSet<>();
        Set<Biome> warm = new LinkedHashSet<>();
        for (Biome biome : net.minecraftforge.fml.common.registry.ForgeRegistries.BIOMES) {
            ResourceLocation id = biome.getRegistryName();
            String path = id == null ? "" : id.getResourcePath().toLowerCase(Locale.ROOT);
            Set<BiomeDictionary.Type> types = BiomeDictionary.getTypes(biome);
            boolean ocean = types.contains(BiomeDictionary.Type.OCEAN)
                    || biome == Biomes.OCEAN || biome == Biomes.DEEP_OCEAN
                    || biome == Biomes.FROZEN_OCEAN;
            if (!ocean || path.contains("frozen") || path.contains("cold")
                    || biome == Biomes.FROZEN_OCEAN
                    || types.contains(BiomeDictionary.Type.SNOWY)
                    || types.contains(BiomeDictionary.Type.COLD)) {
                continue;
            }
            if (path.contains("warm") || path.contains("lukewarm")
                    || types.contains(BiomeDictionary.Type.HOT)) {
                warm.add(biome);
            } else {
                neutral.add(biome);
            }
        }
        addSpawn(EntityDolphin.class, FFDConfig.dolphinSpawnWeight,
                FFDConfig.dolphinMinGroupSize, FFDConfig.dolphinMaxGroupSize, EnumCreatureType.WATER_CREATURE, neutral);
        addSpawn(EntityDolphin.class, FFDConfig.dolphinSpawnWeight * 2,
                FFDConfig.dolphinMinGroupSize, FFDConfig.dolphinMaxGroupSize, EnumCreatureType.WATER_CREATURE, warm);
    }

    public static void registerDrownedSpawns() {
        if (!isLocalDrownedEnabled()) {
            return;
        }
        Set<Biome> oceans = new LinkedHashSet<>();
        Set<Biome> rivers = new LinkedHashSet<>();
        Set<Biome> frozenRivers = new LinkedHashSet<>();
        for (Biome biome : net.minecraftforge.fml.common.registry.ForgeRegistries.BIOMES) {
            ResourceLocation id = biome.getRegistryName();
            String path = id == null ? "" : id.getResourcePath().toLowerCase(Locale.ROOT);
            Set<BiomeDictionary.Type> types = BiomeDictionary.getTypes(biome);
            if (types.contains(BiomeDictionary.Type.RIVER)
                    || biome == Biomes.RIVER || biome == Biomes.FROZEN_RIVER) {
                if (biome == Biomes.FROZEN_RIVER || path.contains("frozen")
                        || types.contains(BiomeDictionary.Type.SNOWY)) {
                    frozenRivers.add(biome);
                } else {
                    rivers.add(biome);
                }
            } else if (types.contains(BiomeDictionary.Type.OCEAN)
                    || biome == Biomes.OCEAN || biome == Biomes.DEEP_OCEAN
                    || biome == Biomes.FROZEN_OCEAN) {
                oceans.add(biome);
            }
        }
        addMonsterSpawn(EntityDrowned.class, FFDConfig.drownedOceanSpawnWeight, oceans);
        addMonsterSpawn(EntityDrowned.class, FFDConfig.drownedRiverSpawnWeight, rivers);
        addMonsterSpawn(EntityDrowned.class, FFDConfig.drownedFrozenRiverSpawnWeight, frozenRivers);
    }

    public static void registerFoxSpawns() {
        if (!isLocalFoxEnabled()) {
            return;
        }
        Set<Biome> taigas = new LinkedHashSet<>();
        taigas.add(Biomes.TAIGA);
        taigas.add(Biomes.COLD_TAIGA);
        taigas.add(Biomes.TAIGA_HILLS);
        taigas.add(Biomes.COLD_TAIGA_HILLS);
        taigas.add(Biomes.MUTATED_TAIGA);
        taigas.add(Biomes.MUTATED_TAIGA_COLD);
        taigas.add(Biomes.REDWOOD_TAIGA);
        taigas.add(Biomes.REDWOOD_TAIGA_HILLS);
        taigas.add(Biomes.MUTATED_REDWOOD_TAIGA);
        taigas.add(Biomes.MUTATED_REDWOOD_TAIGA_HILLS);
        EntityRegistry.addSpawn(EntityFox.class, 8, 2, 4,
                EnumCreatureType.CREATURE, taigas.toArray(new Biome[0]));
        EntityRegistry.addSpawn(EntityFox.class, 4, 2, 4, EnumCreatureType.CREATURE, FFDBiomes.GROVE, FFDBiomes.DAPPLED_FOREST);
    }

    public static void registerPandaSpawns() {
        if (isLocalPandaEnabled() && FFDItems.isBambooEnabled()) {
            EntityRegistry.addSpawn(EntityPanda.class, 1, 1, 2,
                    EnumCreatureType.CREATURE, Biomes.JUNGLE);
            EntityRegistry.addSpawn(EntityPanda.class, 80, 1, 2,
                    EnumCreatureType.CREATURE, FFDBiomes.BAMBOO_JUNGLE);
        }
    }

    public static void addSpawn(Class<? extends net.minecraft.entity.EntityLiving> type,
                                 int weight, int min, int max, EnumCreatureType category, Set<Biome> biomes) {
        if (!biomes.isEmpty()) {
            EntityRegistry.addSpawn(type, weight, min, max, category,
                    biomes.toArray(new Biome[0]));
        }
    }

    public static void addMonsterSpawn(Class<? extends net.minecraft.entity.EntityLiving> type,
                                        int weight, Set<Biome> biomes) {
        if (weight > 0 && !biomes.isEmpty()) {
            EntityRegistry.addSpawn(type, weight, 1, 1, EnumCreatureType.MONSTER,
                    biomes.toArray(new Biome[0]));
        }
    }
}
