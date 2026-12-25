package xy177.farmersfuturedelight.common.entity;

import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import java.util.Arrays;
import java.util.Random;
import java.util.Set;
import com.google.common.base.Predicate;
import com.google.common.base.Predicates;
import net.minecraft.block.BlockTallGrass;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityAgeable;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.IEntityLivingData;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.passive.EntityChicken;
import net.minecraft.entity.passive.EntityCow;
import net.minecraft.entity.passive.EntityPig;
import net.minecraft.entity.passive.EntitySheep;
import net.minecraft.entity.passive.EntityWolf;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.entity.projectile.EntityEgg;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.EnumDyeColor;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import net.minecraftforge.common.BiomeDictionary;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.network.FFDNetwork;
import xy177.farmersfuturedelight.common.registry.FFDBlocks;
import xy177.farmersfuturedelight.common.registry.FFDItems;
import xy177.farmersfuturedelight.common.registry.FFDSounds;
import xy177.farmersfuturedelight.common.world.biome.FFDBiomeCompatibility;
import xy177.farmersfuturedelight.common.world.biome.FFDVerticalBiome;

@Mod.EventBusSubscriber(modid = FarmerFutureDelight.MODID)
public final class FFDSpringAnimals {
    private static final String VARIANT = "FFDFarmAnimalVariant";
    private static final String VOICE = "FFDWolfSoundVariant";
    private static final String SADDLE = "FFDFarmAnimalSaddle";

    public static boolean canGraze(Predicate<IBlockState> vanilla, Object candidate, EntityLiving eater) {
        IBlockState state = (IBlockState) candidate;
        return canGraze(vanilla.apply(state), state, eater);
    }

    public static boolean canGraze(boolean original, Object candidate, EntityLiving eater) {
        IBlockState state = (IBlockState) candidate;
        return original || isExtraSheepForage(state, eater);
    }

    public static Predicate<IBlockState> grazingPredicate(Predicate<IBlockState> original, IBlockState state,
                                                           EntityLiving eater) {
        return isExtraSheepForage(state, eater) ? Predicates.alwaysTrue() : original;
    }

    private static boolean isExtraSheepForage(IBlockState state, EntityLiving eater) {
        return eater.getClass() == EntitySheep.class
                && (state.getBlock() == FFDBlocks.SHORT_DRY_GRASS || state.getBlock() == FFDBlocks.TALL_DRY_GRASS
                        || state.getBlock() == Blocks.TALLGRASS
                        && state.getValue(BlockTallGrass.TYPE) == BlockTallGrass.EnumType.FERN);
    }

    public static void setPigSaddle(EntityPig pig, boolean saddled, ItemStack source) {
        pig.setSaddled(saddled);
        storePigSaddle(pig, saddled, source);
    }

    public static void storePigSaddle(EntityPig pig, boolean saddled, ItemStack source) {
        if (!pig.world.isRemote && saddled) {
            ItemStack stored = source.copy();
            stored.setCount(1);
            pig.getEntityData().setTag(SADDLE, stored.writeToNBT(new NBTTagCompound()));
        }
    }

    public static EntityItem dropPigSaddle(EntityPig pig, Item item, int count) {
        ItemStack stored = new ItemStack(pig.getEntityData().getCompoundTag(SADDLE));
        return stored.isEmpty() ? pig.dropItem(item, count) : pig.entityDropItem(stored, 0.0F);
    }

    static ItemStack getPigSaddle(EntityPig pig) {
        ItemStack stored = new ItemStack(pig.getEntityData().getCompoundTag(SADDLE));
        return stored.isEmpty() ? new ItemStack(net.minecraft.init.Items.SADDLE) : stored;
    }

    static void clearPigSaddle(EntityPig pig) {
        pig.setSaddled(false);
        pig.getEntityData().removeTag(SADDLE);
    }

    private static final Set<String> COLD_BIOMES = new ObjectOpenHashSet<>(Arrays.asList(
            "ice_flats", "ice_mountains", "mutated_ice_flats", "snowy_plains", "ice_spikes",
            "frozen_peaks", "jagged_peaks", "snowy_slopes", "grove", "deep_dark",
            "frozen_ocean", "deep_frozen_ocean", "frozen_river",
            "taiga_cold", "taiga_cold_hills", "mutated_taiga_cold", "snowy_taiga",
            "cold_beach", "snowy_beach", "cold_ocean", "deep_cold_ocean",
            "taiga", "taiga_hills", "mutated_taiga", "redwood_taiga", "redwood_taiga_hills",
            "mutated_redwood_taiga", "mutated_redwood_taiga_hills", "old_growth_pine_taiga",
            "old_growth_spruce_taiga", "extreme_hills", "smaller_extreme_hills",
            "mutated_extreme_hills", "extreme_hills_with_trees", "mutated_extreme_hills_with_trees",
            "windswept_forest", "windswept_gravelly_hills", "windswept_hills", "stony_peaks", "dappled_forest"));

    private static final Set<String> WARM_BIOMES = new ObjectOpenHashSet<>(Arrays.asList(
            "desert", "desert_hills", "mutated_desert", "warm_ocean", "lukewarm_ocean",
            "deep_lukewarm_ocean", "mangrove_swamp", "jungle", "jungle_hills", "jungle_edge",
            "mutated_jungle", "mutated_jungle_edge", "sparse_jungle", "bamboo_jungle",
            "savanna", "savanna_rock", "savanna_plateau", "mutated_savanna", "mutated_savanna_rock",
            "windswept_savanna", "mesa", "mesa_rock", "mesa_clear_rock", "mutated_mesa",
            "mutated_mesa_rock", "mutated_mesa_clear_rock", "badlands", "eroded_badlands",
            "wooded_badlands"));

    private FFDSpringAnimals() {
    }

    public static Climate climate(World world, BlockPos pos) {
        Biome surface = world.getBiome(pos);
        FFDVerticalBiome vertical = FFDBiomeCompatibility.getEffectiveVerticalBiome(world, pos, surface);
        if (vertical.isCave() || vertical.isMountain()) {
            return COLD_BIOMES.contains(vertical.registryPath()) ? Climate.COLD : Climate.TEMPERATE;
        }
        if (BiomeDictionary.hasType(surface, BiomeDictionary.Type.NETHER)) {
            return Climate.WARM;
        }
        if (BiomeDictionary.hasType(surface, BiomeDictionary.Type.END)) {
            return Climate.COLD;
        }
        ResourceLocation name = surface.getRegistryName();
        if (name != null) {
            String path = name.getResourcePath();
            if (WARM_BIOMES.contains(path)) return Climate.WARM;
            if (COLD_BIOMES.contains(path)) return Climate.COLD;
        }
        return Climate.TEMPERATE;
    }

    public static Climate variant(Entity entity) {
        return Climate.fromId(entity.getEntityData().getByte(VARIANT));
    }

    public static void setVariant(Entity entity, Climate climate) {
        entity.getEntityData().setByte(VARIANT, (byte) climate.ordinal());
    }

    public static void applyTrackedVariant(Entity entity, int id) {
        if (hasClimateVariant(entity)) setVariant(entity, Climate.fromId(id));
        else if (entity.getClass() == EntityWolf.class) FFDWolfVariants.set((EntityWolf) entity, id);
    }

    public static IEntityLivingData initialize(EntityLiving animal, IEntityLivingData data) {
        if (hasClimateVariant(animal) && !animal.getEntityData().hasKey(VARIANT)) {
            setVariant(animal, climate(animal.world, new BlockPos(animal)));
        } else if (animal.getClass() == EntityWolf.class) {
            EntityWolf wolf = (EntityWolf) animal;
            if (!wolf.getEntityData().hasKey(VOICE)) selectWolfVoice(wolf, animal.getRNG());
            return FFDWolfVariants.initialize(wolf, data);
        }
        return data;
    }

    public static void inherit(EntityAgeable child, EntityAgeable first, EntityAgeable second) {
        if (child == null || child.getClass() != first.getClass() || child.getClass() != second.getClass()) {
            return;
        }
        if (hasClimateVariant(child)) {
            setVariant(child, variant(first.getRNG().nextBoolean() ? first : second));
        } else if (child.getClass() == EntityWolf.class) {
            selectWolfVoice((EntityWolf) child, first.getRNG());
            EntityWolf parent = (EntityWolf) (first.getRNG().nextBoolean() ? first : second);
            FFDWolfVariants.set((EntityWolf) child, FFDWolfVariants.get(parent).ordinal());
            if (((EntityWolf) child).isTamed()) child.setHealth(child.getMaxHealth());
        }
    }

    public static boolean hasClimateVariant(Entity entity) {
        Class<?> type = entity.getClass();
        return type == EntityPig.class || type == EntityCow.class || type == EntityChicken.class;
    }

    public static boolean initializeBeforeWorldgenSpawn(Entity entity) {
        Class<?> type = entity.getClass();
        return hasClimateVariant(entity) || type == EntitySheep.class || type == EntityWolf.class;
    }

    public static boolean spawnBeforeInitialization(World world, Entity entity) {
        return initializeBeforeWorldgenSpawn(entity) || world.spawnEntity(entity);
    }

    public static IEntityLivingData spawnAfterInitialization(EntityLiving entity, IEntityLivingData data) {
        if (initializeBeforeWorldgenSpawn(entity)) entity.world.spawnEntity(entity);
        return data;
    }

    public static EnumDyeColor sheepColor(Random random, EntitySheep sheep) {
        if (sheep.getClass() != EntitySheep.class) {
            return EntitySheep.getRandomSheepColor(random);
        }
        int roll = random.nextInt(100);
        EnumDyeColor common;
        switch (climate(sheep.world, new BlockPos(sheep))) {
            case WARM:
                if (roll < 5) return EnumDyeColor.GRAY;
                if (roll < 10) return EnumDyeColor.SILVER;
                if (roll < 15) return EnumDyeColor.WHITE;
                if (roll < 18) return EnumDyeColor.BLACK;
                common = EnumDyeColor.BROWN;
                break;
            case COLD:
                if (roll < 5) return EnumDyeColor.SILVER;
                if (roll < 10) return EnumDyeColor.GRAY;
                if (roll < 15) return EnumDyeColor.WHITE;
                if (roll < 18) return EnumDyeColor.BROWN;
                common = EnumDyeColor.BLACK;
                break;
            default:
                if (roll < 5) return EnumDyeColor.BLACK;
                if (roll < 10) return EnumDyeColor.GRAY;
                if (roll < 15) return EnumDyeColor.SILVER;
                if (roll < 18) return EnumDyeColor.BROWN;
                common = EnumDyeColor.WHITE;
                break;
        }
        return random.nextInt(500) == 0 ? EnumDyeColor.PINK : common;
    }

    public static Item chickenEgg(EntityChicken chicken, Item original) {
        return chicken.getClass() == EntityChicken.class ? egg(variant(chicken)) : original;
    }

    public static Item egg(Climate climate) {
        switch (climate) {
            case WARM: return FFDItems.isItemRegistered(FFDItems.BROWN_EGG) ? FFDItems.BROWN_EGG : Items.EGG;
            case COLD: return FFDItems.isItemRegistered(FFDItems.BLUE_EGG) ? FFDItems.BLUE_EGG : Items.EGG;
            default: return Items.EGG;
        }
    }

    public static Item eggParticle(Item original, EntityEgg projectile) {
        return projectile instanceof EntityColoredEgg ? egg(((EntityColoredEgg) projectile).variant()) : original;
    }

    public static boolean hatch(World world, Entity entity, EntityEgg projectile) {
        if (projectile instanceof EntityColoredEgg) {
            setVariant(entity, ((EntityColoredEgg) projectile).variant());
        }
        return world.spawnEntity(entity);
    }

    public static void selectWolfVoice(EntityWolf wolf, Random random) {
        wolf.getEntityData().setByte(VOICE, (byte) random.nextInt(FFDSounds.wolfVoiceCount()));
    }

    public static SoundEvent wolfVoice(SoundEvent original, EntityWolf wolf) {
        if (wolf.getClass() != EntityWolf.class) return original;
        if (wolf.isChild()) return variantSound(original, "wolf", "baby_wolf");
        return FFDSounds.wolfVoice(wolf.getEntityData().getByte(VOICE), original);
    }

    public static SoundEvent farmVoice(SoundEvent original, EntityAgeable animal) {
        if (animal.getClass() == EntityPig.class) return variantSound(original, "pig", pigVoice(animal));
        if (animal.getClass() == EntityCow.class && voiceIndex(animal, 2) == 1) {
            return variantSound(original, "cow", "cow_moody");
        }
        if (animal.getClass() == EntityChicken.class) {
            if (animal.isChild()) return variantSound(original, "chicken", "baby_chicken");
            if (voiceIndex(animal, 2) == 1) return variantSound(original, "chicken", "chicken_picky");
        }
        return original;
    }

    public static void playFeedingSound(EntityAgeable animal) {
        if (animal.getClass() == EntityPig.class && !animal.world.isRemote) {
            animal.playSound(FFDSounds.farmAnimalSound(pigVoice(animal), "eat", null), 1.0F, 1.0F);
        }
    }

    private static String pigVoice(EntityAgeable pig) {
        if (pig.isChild()) return "baby_pig";
        switch (voiceIndex(pig, 3)) {
            case 1: return "pig_big";
            case 2: return "pig_mini";
            default: return "pig";
        }
    }

    private static int voiceIndex(EntityAgeable animal, int variants) {
        return Math.floorMod(animal.getUniqueID().hashCode(), variants);
    }

    private static SoundEvent variantSound(SoundEvent original, String species, String variant) {
        ResourceLocation id = original.getRegistryName();
        String prefix = "entity." + species + ".";
        if (id == null || !"minecraft".equals(id.getResourceDomain())
                || !id.getResourcePath().startsWith(prefix)) return original;
        return FFDSounds.farmAnimalSound(variant, id.getResourcePath().substring(prefix.length()), original);
    }

    @SubscribeEvent
    public static void startTracking(PlayerEvent.StartTracking event) {
        if (!(event.getEntityPlayer() instanceof EntityPlayerMP)) return;
        Entity target = event.getTarget();
        EntityPlayerMP player = (EntityPlayerMP) event.getEntityPlayer();
        if (hasClimateVariant(target)) {
            FFDNetwork.sendFarmAnimalVariant(player, target, variant(target).ordinal());
        } else if (target.getClass() == EntityWolf.class) {
            FFDNetwork.sendFarmAnimalVariant(player, target, FFDWolfVariants.get((EntityWolf) target).ordinal());
        }
    }

    public enum Climate {
        TEMPERATE("temperate"), WARM("warm"), COLD("cold");

        public final String name;

        Climate(String name) {
            this.name = name;
        }

        public static Climate fromId(int id) {
            if (id == 1) return WARM;
            if (id == 2) return COLD;
            return TEMPERATE;
        }
    }
}
