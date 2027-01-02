package xy177.farmersfuturedelight.common.potion;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.WorldServer;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.registry.FFDPotions;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.function.BiConsumer;

public final class PotionDarkness extends Potion {
    private static final ResourceLocation ICON = new ResourceLocation(FarmerFutureDelight.MODID,
            "textures/mob_effect/darkness.png");
    public PotionDarkness() {
        super(true, 0x292721);
        setPotionName("effect." + FarmerFutureDelight.MODID + ".darkness");
    }

    public static void applyAround(WorldServer world, Vec3d position, @Nullable Entity source, int radius) {
        visitTargets(world, position, source, radius, EntityPlayer::addPotionEffect);
    }

    public static void visitTargets(WorldServer world, Vec3d position, @Nullable Entity source, int radius,
                                    BiConsumer<EntityPlayer, PotionEffect> target) {
        for (EntityPlayer player : world.playerEntities) {
            if (player.isCreative() || player.isSpectator() || !player.isEntityAlive()
                    || source != null && source.isOnSameTeam(player)
                    || player.getDistanceSq(position.x, position.y, position.z) >= radius * radius) continue;
            PotionEffect active = player.getActivePotionEffect(FFDPotions.DARKNESS);
            if (active == null || active.getDuration() < 200) {
                target.accept(player, new PotionEffect(FFDPotions.DARKNESS, 260, 0, false, false));
            }
        }
    }

    @SideOnly(Side.CLIENT)
    public static void drawIcon(int left, int top, float alpha) {
        Minecraft.getMinecraft().getTextureManager().bindTexture(ICON);
        GlStateManager.color(1.0F, 1.0F, 1.0F, alpha);
        Gui.drawModalRectWithCustomSizedTexture(left, top, 0.0F, 0.0F, 18, 18, 18.0F, 18.0F);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void renderInventoryEffect(@Nonnull PotionEffect effect, @Nonnull Gui gui, int left, int top, float depth) {
        drawIcon(left + 6, top + 7, 1.0F);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void renderHUDEffect(@Nonnull PotionEffect effect, @Nonnull Gui gui, int left, int top, float depth, float alpha) {
        drawIcon(left + 3, top + 3, alpha);
    }
}
