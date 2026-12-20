package xy177.farmersfuturedelight.client;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import net.minecraft.block.material.Material;
import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.MusicTicker.MusicType;
import net.minecraft.client.audio.SoundEventAccessor;
import net.minecraft.entity.Entity;
import net.minecraft.init.Biomes;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.biome.Biome;
import net.minecraftforge.common.BiomeDictionary;
import net.minecraftforge.common.util.EnumHelper;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.registry.FFDBiomes;
import xy177.farmersfuturedelight.common.registry.FFDSounds;
import xy177.farmersfuturedelight.common.world.biome.FFDVerticalBiome;
import xy177.farmersfuturedelight.common.world.biome.FFDVerticalBiomeManager;
import xy177.farmersfuturedelight.common.world.deep.DeepCaves;

public final class OverworldBiomeMusic {
    private static final String PREFIX = "music.overworld.";
    private static final Map<Biome, MusicType> SURFACE = new HashMap<>();
    private static final Map<FFDVerticalBiome, MusicType> VERTICAL = new HashMap<>();
    private static final MusicType GAME = music("game");
    private static final MusicType CREATIVE = music("creative");

    static {
        surface(music("badlands"), Biomes.MESA, Biomes.MESA_CLEAR_ROCK, Biomes.MESA_ROCK,
                Biomes.MUTATED_MESA, Biomes.MUTATED_MESA_CLEAR_ROCK, Biomes.MUTATED_MESA_ROCK);
        surface(music("cherry_grove"), FFDBiomes.CHERRY_GROVE);
        surface(music("desert"), Biomes.DESERT, Biomes.DESERT_HILLS, Biomes.MUTATED_DESERT);
        surface(music("flower_forest"), Biomes.MUTATED_FOREST);
        surface(music("forest"), Biomes.FOREST, Biomes.FOREST_HILLS, Biomes.BIRCH_FOREST,
                Biomes.BIRCH_FOREST_HILLS, Biomes.MUTATED_BIRCH_FOREST, Biomes.MUTATED_BIRCH_FOREST_HILLS,
                Biomes.ROOFED_FOREST, Biomes.MUTATED_ROOFED_FOREST, FFDBiomes.DAPPLED_FOREST);
        surface(MusicType.GAME, Biomes.JUNGLE, Biomes.JUNGLE_HILLS, Biomes.JUNGLE_EDGE,
                Biomes.MUTATED_JUNGLE, Biomes.MUTATED_JUNGLE_EDGE, FFDBiomes.BAMBOO_JUNGLE,
                Biomes.SWAMPLAND, Biomes.MUTATED_SWAMPLAND, FFDBiomes.MANGROVE_SWAMP,
                Biomes.REDWOOD_TAIGA, Biomes.REDWOOD_TAIGA_HILLS, Biomes.MUTATED_REDWOOD_TAIGA,
                Biomes.MUTATED_REDWOOD_TAIGA_HILLS, FFDBiomes.PALE_GARDEN);
        mountain("frozen_peaks", FFDBiomes.FROZEN_PEAKS, FFDVerticalBiome.FROZEN_PEAKS);
        mountain("grove", FFDBiomes.GROVE, FFDVerticalBiome.GROVE);
        mountain("jagged_peaks", FFDBiomes.JAGGED_PEAKS, FFDVerticalBiome.JAGGED_PEAKS);
        mountain("snowy_slopes", FFDBiomes.SNOWY_SLOPES, FFDVerticalBiome.SNOWY_SLOPES);
        mountain("stony_peaks", FFDBiomes.STONY_PEAKS, FFDVerticalBiome.STONY_PEAKS);
        surface(MusicType.GAME, FFDBiomes.MEADOW);
        VERTICAL.put(FFDVerticalBiome.MEADOW, MusicType.GAME);
        VERTICAL.put(FFDVerticalBiome.DEEP_DARK, music("deep_dark"));
        VERTICAL.put(FFDVerticalBiome.DRIPSTONE_CAVES, music("dripstone_caves"));
        VERTICAL.put(FFDVerticalBiome.LUSH_CAVES, music("lush_caves"));
        MusicType sulfur = music("sulfur_caves", FFDSounds.SULFUR_CAVES_MUSIC);
        VERTICAL.put(FFDVerticalBiome.SULFUR_CAVES, sulfur);
        VERTICAL.put(FFDVerticalBiome.ICE_CAVES, sulfur);
    }

    private OverworldBiomeMusic() {
    }

    public static MusicType select(MusicType original) {
        if (original != MusicType.GAME && original != MusicType.CREATIVE) return original;
        Minecraft client = Minecraft.getMinecraft();
        if (client.world == null || client.player == null
                || client.world.provider.getDimension() != 0 && !DeepCaves.isDeepCaves(client.world)) return original;
        Entity camera = client.getRenderViewEntity();
        if (camera == null) return original;
        BlockPos pos = new BlockPos(camera.getPositionEyes(1.0F));
        MusicType selected = VERTICAL.get(FFDVerticalBiomeManager.getBiome(client.world, pos));
        if (selected == null) {
            Biome biome = client.world.getBiome(pos);
            selected = SURFACE.get(biome);
            if (selected == null && client.player.isInsideOfMaterial(Material.WATER)
                    && (BiomeDictionary.hasType(biome, BiomeDictionary.Type.OCEAN)
                    || BiomeDictionary.hasType(biome, BiomeDictionary.Type.RIVER))) return original;
        }
        if (selected == null) selected = original == MusicType.CREATIVE ? CREATIVE : GAME;
        return selected != MusicType.GAME && available(client, selected) ? selected : original;
    }

    static boolean hasCaveMusic(Minecraft client) {
        Entity camera = client.getRenderViewEntity();
        if (camera == null || client.world == null) return false;
        FFDVerticalBiome biome = FFDVerticalBiomeManager.getBiome(client.world,
                new BlockPos(camera.getPositionEyes(1.0F)));
        if (biome == FFDVerticalBiome.SULFUR_CAVES || biome == FFDVerticalBiome.ICE_CAVES) return true;
        MusicType selected = VERTICAL.get(biome);
        return biome.isCave() && selected != null && available(client, selected);
    }

    public static boolean keepPlaying(ResourceLocation next, Object current) {
        return keepPlaying(next.equals(current), next, current);
    }

    public static boolean keepPlaying(boolean equal, ResourceLocation next, Object current) {
        if (equal) return true;
        if (!(current instanceof ResourceLocation)) return false;
        ResourceLocation previous = (ResourceLocation) current;
        return (isPackMusic(next) || isPackMusic(previous)) && isOverworld(next) && isOverworld(previous);
    }

    public static boolean isPackMusic(ResourceLocation event) {
        return FarmerFutureDelight.MODID.equals(event.getResourceDomain())
                && event.getResourcePath().startsWith(PREFIX);
    }

    public static boolean isOverworld(ResourceLocation event) {
        return isPackMusic(event) || "minecraft".equals(event.getResourceDomain())
                && ("music.game".equals(event.getResourcePath()) || "music.creative".equals(event.getResourcePath()));
    }

    public static boolean available(Minecraft client, MusicType type) {
        SoundEventAccessor music = client.getSoundHandler().getAccessor(type.getMusicLocation().getSoundName());
        return music != null && music.getWeight() > 0;
    }

    public static MusicType music(String name) {
        return music(name, new SoundEvent(new ResourceLocation(FarmerFutureDelight.MODID, PREFIX + name)));
    }

    public static MusicType music(String name, SoundEvent event) {
        return EnumHelper.addEnum(MusicType.class, "FFD_" + name.toUpperCase(Locale.ROOT),
                new Class<?>[] {SoundEvent.class, int.class, int.class}, event, 12000, 24000);
    }

    public static void surface(MusicType type, Biome... biomes) {
        for (Biome biome : biomes) SURFACE.put(biome, type);
    }

    public static void mountain(String name, Biome surfaceBiome, FFDVerticalBiome verticalBiome) {
        MusicType type = music(name);
        surface(type, surfaceBiome);
        VERTICAL.put(verticalBiome, type);
    }
}
