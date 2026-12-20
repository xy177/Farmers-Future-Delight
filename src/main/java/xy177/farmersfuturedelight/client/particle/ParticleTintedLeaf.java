package xy177.farmersfuturedelight.client.particle;

import java.util.Random;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import xy177.farmersfuturedelight.FarmerFutureDelight;

@SideOnly(Side.CLIENT)
public final class ParticleTintedLeaf extends ParticleFallingLeaf {
    private static final int SPRITE_COUNT = 12;

    private ParticleTintedLeaf(World world, double x, double y, double z, Random random, int color) {
        super(world, x, y, z, random, false);
        setParticleTexture(Minecraft.getMinecraft().getTextureMapBlocks()
                .getAtlasSprite(spriteId(random.nextInt(SPRITE_COUNT)).toString()));
        setRBGColorF((color >> 16 & 255) / 255.0F, (color >> 8 & 255) / 255.0F, (color & 255) / 255.0F);
    }

    public static void stitchSprites(TextureMap atlas) {
        int alignment = 1 << atlas.getMipmapLevels();
        for (int index = 0; index < SPRITE_COUNT; index++) {
            atlas.setTextureEntry(new ParticleCherryLeaf.LeafSprite(spriteId(index), alignment));
        }
    }

    public static ResourceLocation spriteId(int index) {
        return new ResourceLocation(FarmerFutureDelight.MODID, "particle/leaf_" + index);
    }

    public static void spawn(World world, double x, double y, double z, Random random, int color) {
        if (canSpawn(world, x, y, z)) {
            Minecraft.getMinecraft().effectRenderer.addEffect(new ParticleTintedLeaf(world, x, y, z, random, color));
        }
    }
}
