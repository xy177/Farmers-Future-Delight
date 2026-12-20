package xy177.farmersfuturedelight.client;

import java.util.Arrays;
import java.util.List;
import java.util.function.Supplier;

import javax.annotation.Nullable;

import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.resources.I18n;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.world.World;

import xy177.farmersfuturedelight.common.block.BlockGlowLichen;
import xy177.farmersfuturedelight.common.world.biome.FFDVerticalBiome;
import xy177.farmersfuturedelight.common.world.biome.FFDVerticalBiomeManager;
import xy177.farmersfuturedelight.common.world.nether.NetherApiCompat;

public final class FFDMapCompatHooks {
    public static final Supplier<ITextComponent> VERTICAL_BIOME_TEXT = () -> {
        String name = playerBiomeName();
        return name == null ? null : new TextComponentString(name);
    };

    private FFDMapCompatHooks() {
    }

    @Nullable
    public static String playerBiomeName() {
        return biomeName(playerBiome());
    }

    public static FFDVerticalBiome playerBiome() {
        EntityPlayerSP player = Minecraft.getMinecraft().player;
        return player == null ? FFDVerticalBiome.NONE : verticalBiome(new BlockPos(
                player.posX, player.getEntityBoundingBox().minY, player.posZ));
    }

    @Nullable
    public static String biomeName(FFDVerticalBiome biome) {
        return biome == FFDVerticalBiome.NONE ? null : I18n.format(biome.definition().getTranslationKey());
    }

    public static FFDVerticalBiome verticalBiome(BlockPos pos) {
        World world = Minecraft.getMinecraft().world;
        if (world == null || !world.isBlockLoaded(pos) || NetherApiCompat.isWorld(world)) {
            return FFDVerticalBiome.NONE;
        }
        return FFDVerticalBiomeManager.getBiome(world, pos);
    }

    public static boolean hasPlayerVerticalBiome() {
        return playerBiome() != FFDVerticalBiome.NONE;
    }

    public static List<ITextComponent> appendXaeroBiome(List<ITextComponent> lines,
            Object display, Object biomeDisplay, BlockPos pos) {
        if (display == biomeDisplay && !lines.isEmpty()) {
            String name = biomeName(verticalBiome(pos));
            if (name != null) lines.add(new TextComponentString(name));
        }
        return lines;
    }

    public static void appendLegacyXaeroBiome(List<String> labels, boolean showBiome,
            int y, int height, int size, float scale, boolean after) {
        boolean under = y + size / 4 < (int) (height * scale) / 2;
        if (!showBiome || after != under) return;
        String name = playerBiomeName();
        if (name != null) labels.add(name);
    }

    public static Enum<?>[] expandJourneyMapLabels(Enum<?>[] labels, boolean showVerticalBiome) {
        if (!showVerticalBiome) return labels;
        int extra = 0;
        for (Enum<?> label : labels) {
            if ("Biome".equals(label.name())) extra++;
        }
        if (extra == 0) return labels;
        Enum<?>[] expanded = Arrays.copyOf(labels, labels.length + extra);
        int index = 0;
        for (Enum<?> label : labels) {
            expanded[index++] = label;
            if ("Biome".equals(label.name())) expanded[index++] = null;
        }
        return expanded;
    }

    public static <T> void appendJourneyBiomeSlots(List<T> top, List<T> bottom, T biome, T vertical,
            boolean showVerticalBiome) {
        if (!showVerticalBiome) return;
        int index = top.indexOf(biome);
        if (index >= 0) top.add(index + 1, vertical);
        index = bottom.indexOf(biome);
        if (index >= 0) bottom.add(index + 1, vertical);
    }

    public static MapColor materialMapColor(Material material, IBlockState state) {
        return BlockGlowLichen.isGlowLichen(state)
                ? state.getMapColor(null, BlockPos.ORIGIN) : material.getMaterialMapColor();
    }

    public static MapColor journeyMapColor(MapColor original, IBlockState state) {
        return BlockGlowLichen.isGlowLichen(state) ? state.getMapColor(null, BlockPos.ORIGIN) : original;
    }

    public static double journeyBiomeLineY(double y, double fontScale) {
        return y + (Minecraft.getMinecraft().fontRenderer.FONT_HEIGHT + 4) * fontScale;
    }
}
