package xy177.farmersfuturedelight.client.render;

import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.BlockRendererDispatcher;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.RenderLiving;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.entity.Entity;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumBlockRenderType;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.entity.EntitySulfurCube;

@SideOnly(Side.CLIENT)
public final class RenderSulfurCube extends RenderLiving<EntitySulfurCube> {
    private static final ResourceLocation ADULT_OUTER = texture("outer");
    private static final ResourceLocation CHILD_OUTER = texture("outer_small");
    private static final ResourceLocation ADULT_INNER = texture("inner");
    private static final ResourceLocation CHILD_INNER = texture("inner_small");

    private final CubeModel adultOuter;
    private final CubeModel childOuter = new CubeModel(64, 0, 10);
    private final CubeModel adultInner = new CubeModel(128, 36, 16);
    private final CubeModel childInner = new CubeModel(64, 20, 8);

    public RenderSulfurCube(RenderManager manager) {
        super(manager, new CubeModel(128, 0, 18), 0.5F);
        adultOuter = (CubeModel) mainModel;
    }

    public static ResourceLocation texture(String suffix) {
        return new ResourceLocation(FarmerFutureDelight.MODID, "textures/entity/sulfur_cube/sulfur_cube_" + suffix + ".png");
    }

    @Override
    protected ResourceLocation getEntityTexture(EntitySulfurCube entity) {
        return entity.isChild() ? CHILD_OUTER : ADULT_OUTER;
    }

    @Override
    public void doRender(EntitySulfurCube entity, double x, double y, double z, float yaw, float partialTicks) {
        mainModel = entity.isChild() ? childOuter : adultOuter;
        shadowSize = entity.isChild() ? 0.25F : 0.5F;
        super.doRender(entity, x, y, z, yaw, partialTicks);
    }

    @Override
    protected void preRenderCallback(EntitySulfurCube entity, float partialTicks) {
        boolean child = entity.isChild();
        int size = child ? 1 : 2;
        float squish = entity.hasContent() ? 0.0F : entity.getSquish(partialTicks) / (size * 0.5F + 1.0F);
        float horizontal = 1.0F / (squish + 1.0F);
        float fuse = entity.getFuseTicks() - partialTicks + 1.0F;
        float swell = 1.0F;
        if (fuse > 0.0F && fuse < 10.0F) {
            float progress = 1.0F - fuse / 10.0F;
            progress *= progress;
            swell += progress * progress * 0.3F;
        }
        float scale = swell * 0.999F;
        GlStateManager.scale(horizontal * scale, scale / horizontal, horizontal * scale);
        GlStateManager.translate(0.0F, (child ? 1.24F : 0.98F) - (entity.isInvisible() ? 0.0F : 0.0625F), 0.0F);
    }

    @Override
    protected void renderModel(EntitySulfurCube entity, float swing, float swingAmount, float age,
                               float headYaw, float headPitch, float scale) {
        if (entity.isInvisible()) {
            super.renderModel(entity, swing, swingAmount, age, headYaw, headPitch, scale);
            return;
        }
        ItemStack content = entity.getContent();
        if (content.getItem() instanceof ItemBlock) {
            Block block = ((ItemBlock) content.getItem()).getBlock();
            IBlockState state = block.getStateFromMeta(content.getMetadata());
            BlockRendererDispatcher dispatcher = Minecraft.getMinecraft().getBlockRendererDispatcher();
            bindTexture(TextureMap.LOCATION_BLOCKS_TEXTURE);
            GlStateManager.pushMatrix();
            GlStateManager.rotate(180.0F, 1.0F, 0.0F, 0.0F);
            GlStateManager.translate(-0.5F, -0.518F, -0.5F);
            if (state.getRenderType() == EnumBlockRenderType.MODEL) {
                GlStateManager.rotate(-90.0F, 0.0F, 1.0F, 0.0F);
            }
            dispatcher.renderBlockBrightness(state, 1.0F);
            GlStateManager.popMatrix();
        }
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA,
                GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA, GlStateManager.SourceFactor.ONE,
                GlStateManager.DestFactor.ZERO);
        if (content.isEmpty()) {
            bindTexture(entity.isChild() ? CHILD_INNER : ADULT_INNER);
            (entity.isChild() ? childInner : adultInner).render(entity, swing, swingAmount, age, headYaw, headPitch, scale);
        }
        super.renderModel(entity, swing, swingAmount, age, headYaw, headPitch, scale);
        GlStateManager.disableBlend();
    }

    private static final class CubeModel extends ModelBase {
        private final ModelRenderer cube;

        CubeModel(int atlas, int v, int size) {
            textureWidth = textureHeight = atlas;
            cube = new ModelRenderer(this, 0, v);
            float min = -size * 0.5F;
            cube.addBox(min, min, min, size, size, size);
        }

        @Override
        public void render(Entity entity, float swing, float swingAmount, float age, float headYaw, float headPitch, float scale) {
            cube.render(scale);
        }
    }
}
