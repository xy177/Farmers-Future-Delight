package xy177.farmersfuturedelight.client;

import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.item.EnumDyeColor;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.storage.MapData;
import net.minecraft.world.storage.MapDecoration;
import net.minecraftforge.common.util.Constants.NBT;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.FFDEnumValues;
import xy177.farmersfuturedelight.common.item.FFDMapBanners;
import xy177.farmersfuturedelight.common.item.FFDMapDecorationData;
import xy177.farmersfuturedelight.common.item.FFDMapDecorations;

public final class FFDMapDecorationRenderer {
    private static final ResourceLocation[] BANNER_TEXTURES = new ResourceLocation[FFDEnumValues.DYE_COUNT];

    static {
        for (int dyeIndex = 0; dyeIndex < FFDEnumValues.DYE_COUNT; dyeIndex++) {
            EnumDyeColor color = FFDEnumValues.dyeColor(dyeIndex);
            String name = color == EnumDyeColor.SILVER ? "light_gray" : color.getName();
            BANNER_TEXTURES[color.getMetadata()] = new ResourceLocation(FarmerFutureDelight.MODID,
                    "textures/map/decorations/" + name + "_banner.png");
        }
    }

    private FFDMapDecorationRenderer() {
    }

    public static void receive(String mapName, NBTTagCompound decorations) {
        Minecraft minecraft = Minecraft.getMinecraft();
        if (minecraft.world == null) return;
        MapData data = (MapData) minecraft.world.loadData(MapData.class, mapName);
        if (data == null) {
            data = new MapData(mapName);
            minecraft.world.setData(mapName, data);
        }
        ((FFDMapDecorationData) data).ffd$setDecorations(decorations.copy());
    }

    public static void prepare(MapData data) {
        NBTTagCompound decorations = FFDMapDecorations.get(data);
        for (Map.Entry<String, MapDecoration> entry : data.mapDecorations.entrySet()) {
            MapDecoration original = entry.getValue();
            ResourceLocation texture = decorations.hasKey(entry.getKey(), NBT.TAG_STRING)
                    ? FFDMapDecorations.texture(decorations.getString(entry.getKey()))
                    : standardTexture(original.getType());
            if (texture == null) continue;
            if (!(original instanceof Decoration) || !texture.equals(((Decoration) original).texture))
                entry.setValue(new Decoration(original, texture, original.renderOnFrame()));
        }
        NBTTagList banners = decorations.getTagList(FFDMapBanners.BANNERS_KEY, NBT.TAG_COMPOUND);
        for (int index = 0; index < banners.tagCount(); index++) {
            NBTTagCompound marker = banners.getCompoundTagAt(index);
            if (!marker.hasKey("Index", NBT.TAG_INT)) continue;
            String key = "icon-" + marker.getInteger("Index");
            MapDecoration decoration = data.mapDecorations.get(key);
            if (decoration != null && decoration.getType() == MapDecoration.Type.TARGET_POINT
                    && decoration.getX() == marker.getByte("X") && decoration.getY() == marker.getByte("Y")) {
                ResourceLocation texture = BANNER_TEXTURES[EnumDyeColor.byMetadata(marker.getByte("Color")).getMetadata()];
                String label = marker.getString("Name");
                if (!(decoration instanceof BannerDecoration) || !((BannerDecoration) decoration).matches(texture, label)) {
                    data.mapDecorations.put(key, new BannerDecoration(decoration, texture, label));
                }
            }
        }
    }

    public static ResourceLocation standardTexture(MapDecoration.Type type) {
        String path;
        switch (type) {
            case PLAYER: path = "player"; break;
            case PLAYER_OFF_MAP: path = "player_off_map"; break;
            case PLAYER_OFF_LIMITS: path = "player_off_limits"; break;
            case MANSION: path = "woodland_mansion"; break;
            case MONUMENT: path = "ocean_monument"; break;
            case TARGET_X: path = "red_x"; break;
            default: return null;
        }
        return new ResourceLocation(FarmerFutureDelight.MODID, "textures/map/decorations/" + path + ".png");
    }

    public static void renderBannerLabels(MapData data) {
        FontRenderer font = Minecraft.getMinecraft().fontRenderer;
        for (MapDecoration decoration : data.mapDecorations.values()) {
            if (!(decoration instanceof BannerDecoration)) continue;
            String label = ((BannerDecoration) decoration).label;
            int width = font.getStringWidth(label);
            if (width <= 0) {
                continue;
            }
            float scale = Math.min(2.0F / 3.0F, 25.0F / width);
            GlStateManager.pushMatrix();
            GlStateManager.translate(64.0F + decoration.getX() / 2.0F - width * scale / 2.0F,
                    68.0F + decoration.getY() / 2.0F, -0.125F);
            GlStateManager.scale(scale, scale, 1.0F);
            GlStateManager.translate(0.0F, 0.0F, 0.01F);
            Gui.drawRect(-1, -1, width, font.FONT_HEIGHT, 0x80000000);
            GlStateManager.translate(0.0F, 0.0F, -0.01F);
            font.drawString(label, 0.0F, 0.0F, 0xFFFFFFFF, false);
            GlStateManager.popMatrix();
            GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        }
    }

    private static final class BannerDecoration extends Decoration {
        private final String label;

        private BannerDecoration(MapDecoration original, ResourceLocation texture, String label) {
            super(original, texture, true);
            this.label = label;
        }

        public boolean matches(ResourceLocation texture, String label) {
            return super.texture.equals(texture) && this.label.equals(label);
        }
    }

    private static class Decoration extends MapDecoration {
        private final ResourceLocation texture;
        private final boolean renderOnFrame;

        private Decoration(MapDecoration original, ResourceLocation texture, boolean renderOnFrame) {
            super(original.getType(), original.getX(), original.getY(), original.getRotation());
            this.texture = texture;
            this.renderOnFrame = renderOnFrame;
        }

        @Override
        public boolean renderOnFrame() {
            return renderOnFrame;
        }

        @Override
        public boolean render(int index) {
            Minecraft.getMinecraft().getTextureManager().bindTexture(texture);
            GlStateManager.pushMatrix();
            GlStateManager.translate(getX() / 2.0F + 64.0F, getY() / 2.0F + 64.0F, -0.02F);
            GlStateManager.rotate(getRotation() * 360.0F / 16.0F, 0.0F, 0.0F, 1.0F);
            GlStateManager.scale(4.0F, 4.0F, 3.0F);
            GlStateManager.translate(-0.125F, 0.125F, 0.0F);
            Tessellator tessellator = Tessellator.getInstance();
            BufferBuilder buffer = tessellator.getBuffer();
            double depth = index * -0.001D;
            buffer.begin(7, DefaultVertexFormats.POSITION_TEX);
            buffer.pos(-1.0D, 1.0D, depth).tex(0.0D, 0.0D).endVertex();
            buffer.pos(1.0D, 1.0D, depth).tex(1.0D, 0.0D).endVertex();
            buffer.pos(1.0D, -1.0D, depth).tex(1.0D, 1.0D).endVertex();
            buffer.pos(-1.0D, -1.0D, depth).tex(0.0D, 1.0D).endVertex();
            tessellator.draw();
            GlStateManager.popMatrix();
            return true;
        }
    }
}
