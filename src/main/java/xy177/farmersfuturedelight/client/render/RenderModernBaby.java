package xy177.farmersfuturedelight.client.render;

import java.util.HashMap;
import java.util.Map;
import java.util.List;
import java.util.EnumMap;
import com.mojang.authlib.GameProfile;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.renderer.entity.RenderLiving;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderLivingBase;
import net.minecraft.client.renderer.entity.layers.LayerBipedArmor;
import net.minecraft.client.renderer.entity.layers.LayerElytra;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms;
import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.renderer.tileentity.TileEntitySkullRenderer;
import net.minecraft.client.renderer.entity.layers.LayerRenderer;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.entity.monster.EntityHusk;
import net.minecraft.entity.monster.EntityPigZombie;
import net.minecraft.entity.monster.EntityPolarBear;
import net.minecraft.entity.passive.*;
import net.minecraft.item.EnumDyeColor;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemArmor;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTUtil;
import net.minecraft.tileentity.TileEntitySkull;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHandSide;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.ObfuscationReflectionHelper;
import net.minecraftforge.client.ForgeHooksClient;
import net.minecraftforge.fml.relauncher.Side;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.client.model.ModelModernBaby;
import xy177.farmersfuturedelight.client.model.ModelModernBabyArmor;
import xy177.farmersfuturedelight.common.FFDConfig;
import xy177.farmersfuturedelight.common.entity.FFDMooshroomData;
import xy177.farmersfuturedelight.common.entity.FFDSpringAnimals;
import xy177.farmersfuturedelight.common.entity.FFDWolfVariants;
import xy177.farmersfuturedelight.common.entity.EntityFrostbite;
import xy177.farmersfuturedelight.common.entity.FFDSpringAnimals.Climate;

@Mod.EventBusSubscriber(modid = FarmerFutureDelight.MODID, value = Side.CLIENT)
public final class RenderModernBaby extends RenderLiving<EntityLiving> {
    private static final Map<String, RenderModernBaby> RENDERERS = new HashMap<>();
    private final String kind;
    private final ModelModernBaby babyModel;
    private final boolean springStock;
    private final FFDRenderLayerBridge<EntityLiving> externalLayers = new FFDRenderLayerBridge<>();

    private RenderModernBaby(RenderManager manager, String kind, String stockModel, boolean young, boolean modernYoung) {
        super(manager, stockModel == null ? new ModelModernBaby(kind) : stockModel(kind, stockModel, young),
                "rabbit_adult".equals(kind) ? 0.3F : stockModel == null ? 0.25F
                        : ("chicken".equals(kind) ? 0.3F : 0.7F) * (young ? 0.5F : 1.0F));
        this.kind = kind;
        babyModel = (ModelModernBaby) mainModel;
        springStock = stockModel != null;
        if ("sheep".equals(kind)) {
            String wool = stockModel + "_wool";
            addLayer(new StockOverlay(stockModel(kind, wool, young),
                    young && modernYoung ? "sheep/sheep_wool_baby" : "sheep/sheep_wool", false));
            if (!modernYoung) {
                addLayer(new StockOverlay(stockModel(kind, wool + "_undercoat", young),
                        "sheep/sheep_wool_undercoat", true));
            }
        } else if ("pig".equals(kind) && !modernYoung) {
            addLayer(new StockOverlay(stockModel(kind, young ? "pig_baby_saddle" : "pig_saddle", young),
                    "equipment/pig_saddle/saddle", false));
        } else if ("mooshroom".equals(kind) && !young) {
            addLayer(new StockMushrooms());
        }
        if ("wolf".equals(kind)) addLayer(new WolfCollar());
        if ("zombie".equals(kind) || "zombie_pigman".equals(kind)) {
            addLayer(new BabyEquipment());
            addLayer(new BabyArmor());
            addLayer(new LayerElytra(this));
        }
    }

    public static ModelModernBaby stockModel(String kind, String name, boolean young) {
        return new ModelModernBaby(kind, "spring/" + name, young ? 4.5F : 9.0F);
    }

    static RenderModernBaby zombieRenderer(RenderManager manager) {
        return new RenderModernBaby(manager, "zombie", null, true, true);
    }

    public static String stockModelName(String kind, Climate climate, boolean young, boolean modernYoung) {
        String prefix = "";
        if ("cow".equals(kind) && climate != Climate.TEMPERATE) {
            prefix = climate.name + "_";
        } else if (!modernYoung && climate == Climate.COLD && ("pig".equals(kind) || "chicken".equals(kind))) {
            prefix = "cold_";
        }
        return (modernYoung ? "modern_" : "") + prefix + kind + (young ? "_baby" : "");
    }

    public static String modelKind(EntityLiving entity) {
        Class<?> type = entity.getClass();
        if (type == EntityCow.class || type == EntityMooshroom.class) return "cow";
        if (type == EntitySheep.class) return "sheep";
        if (type == EntityPig.class) return "pig";
        if (type == EntityWolf.class) return "wolf";
        if (type == EntityOcelot.class) return "ocelot";
        if (type == EntityChicken.class) return "chicken";
        if (type == EntityRabbit.class) return entity.isChild() ? "rabbit" : "rabbit_adult";
        if (type == EntityPolarBear.class) return "polar_bear";
        if (type == EntityHorse.class || type == EntityZombieHorse.class || type == EntitySkeletonHorse.class) return "horse";
        if (type == EntityDonkey.class || type == EntityMule.class) return "donkey";
        if (type == EntityLlama.class) return "llama";
        if (type == EntityZombie.class || type == EntityHusk.class) return "zombie";
        if (type == EntityPigZombie.class) return "zombie_pigman";
        return null;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void renderBaby(RenderLivingEvent.Pre<?> event) {
        boolean adultRabbit = event.getEntity().getClass() == EntityRabbit.class && !event.getEntity().isChild();
        if (event.getEntity().getClass() == EntityOcelot.class && !event.getEntity().isChild()) {
            RenderModernOcelot.renderOcelot(event);
            return;
        }
        if (!(event.getEntity() instanceof EntityLiving)
                || event.getRenderer() instanceof RenderModernBaby
                || !event.getRenderer().getClass().getName().startsWith("net.minecraft.client.renderer.entity.")) return;
        EntityLiving entity = (EntityLiving) event.getEntity();
        if (entity.getClass() == EntityPigZombie.class
                && net.minecraftforge.fml.common.Loader.isModLoaded("mobends")
                && xy177.farmersfuturedelight.common.FFDPiglinEvents.modernZombified()) {
            RenderPiglin.renderCompatibleZombified(event);
            return;
        }
        String kind = modelKind(entity);
        if (kind == null) return;
        if (entity.getClass() == EntityMooshroom.class) kind = "mooshroom";
        boolean stock = "cow".equals(kind) || "mooshroom".equals(kind) || "sheep".equals(kind)
                || "pig".equals(kind) || "chicken".equals(kind);
        boolean young = entity.isChild();
        boolean modernYoung = young && FFDConfig.modernBabyModels;
        if (!stock && !adultRabbit && !modernYoung) return;
        List<LayerRenderer<?>> layers = ObfuscationReflectionHelper.getPrivateValue(RenderLivingBase.class,
                event.getRenderer(), "field_177097_h");
        for (LayerRenderer<?> layer : layers) {
            String name = layer.getClass().getName();
            if (!name.startsWith("net.minecraft.client.renderer.entity.")
                    && layer.getClass() != LayerLeatherHorseArmor.class
                    && layer.getClass() != LayerWolfArmor.class
                    && !FFDRenderLayerBridge.supports(layer)) return;
        }
        String model = stock ? stockModelName(kind, FFDSpringAnimals.variant(entity), young, modernYoung) : null;
        String key = stock ? "spring/" + model : kind;
        RenderModernBaby renderer = RENDERERS.get(key);
        if (renderer == null) {
            renderer = new RenderModernBaby(Minecraft.getMinecraft().getRenderManager(), kind, model, young, modernYoung);
            RENDERERS.put(key, renderer);
        }
        if (entity instanceof EntityZombie) {
            for (EntityEquipmentSlot slot : EntityEquipmentSlot.values()) {
                ItemStack stack = entity.getItemStackFromSlot(slot);
                if (slot.getSlotType() == EntityEquipmentSlot.Type.ARMOR && stack.getItem() instanceof ItemArmor
                        && (RenderModernZombieVillager.babyArmorMaterial(stack).isEmpty()
                        || ForgeHooksClient.getArmorModel(entity, stack, slot, renderer.babyModel) != renderer.babyModel)) return;
            }
        }
        if (!renderer.externalLayers.synchronize(renderer, layers, renderer.layerRenderers)) return;
        if (!FFDRenderLayerBridge.cancelOriginalRender(event)) return;
        boolean outlines = ObfuscationReflectionHelper.getPrivateValue(Render.class, event.getRenderer(), "field_188301_f");
        renderer.setRenderOutlines(outlines);
        try {
            renderer.doRender(entity, event.getX(), event.getY(), event.getZ(), entity.rotationYaw, event.getPartialRenderTick());
        } finally {
            renderer.setRenderOutlines(false);
        }
    }

    @Override
    public void doRender(EntityLiving entity, double positionX, double positionY, double positionZ, float yaw, float partialTicks) {
        if (entity instanceof EntityWolf && ((EntityWolf) entity).isWolfWet()) {
            float shading = entity.getBrightness() * ((EntityWolf) entity).getShadingWhileWet(partialTicks);
            GlStateManager.color(shading, shading, shading);
        }
        super.doRender(entity, positionX, positionY, positionZ, yaw, partialTicks);
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
    }

    @Override
    protected void preRenderCallback(EntityLiving entity, float partialTicks) {
        if (entity instanceof EntityHusk) GlStateManager.scale(1.0625F, 1.0625F, 1.0625F);
    }

    @Override
    protected float handleRotationFloat(EntityLiving entity, float partialTicks) {
        if (entity instanceof EntityChicken) {
            EntityChicken chicken = (EntityChicken) entity;
            float flap = chicken.oFlap + (chicken.wingRotation - chicken.oFlap) * partialTicks;
            float speed = chicken.oFlapSpeed + (chicken.destPos - chicken.oFlapSpeed) * partialTicks;
            return (MathHelper.sin(flap) + 1.0F) * speed;
        }
        return super.handleRotationFloat(entity, partialTicks);
    }

    @Override
    protected ResourceLocation getEntityTexture(EntityLiving entity) {
        String path;
        if (springStock) return stockTexture(entity);
        if (entity instanceof EntityWolf) {
            return FFDWolfVariants.texture((EntityWolf) entity, true);
        } else if (entity instanceof EntityRabbit) {
            EntityRabbit rabbit = (EntityRabbit) entity;
            String[] variants = {"brown", "white", "black", "white_splotched", "gold", "salt"};
            String variant = "Toast".equals(net.minecraft.util.text.TextFormatting.getTextWithoutFormattingCodes(rabbit.getName()))
                    ? "toast" : rabbit.getRabbitType() == 99 ? "caerbannog" : variants[MathHelper.clamp(rabbit.getRabbitType(), 0, 5)];
            path = "rabbit/rabbit_" + variant + (rabbit.isChild() ? "_baby" : "");
        } else if (entity instanceof EntityOcelot) {
            int variant = ((EntityOcelot) entity).getTameSkin();
            path = variant == 0 ? "cat/ocelot_baby" : "cat/cat_" + (variant == 1 ? "black" : variant == 2 ? "red" : "siamese") + "_baby";
        } else if (entity instanceof EntityHorse) {
            return FFDModernHorseTextures.get((EntityHorse) entity, true);
        } else if (entity instanceof EntityZombieHorse) path = "horse/horse_zombie_baby";
        else if (entity instanceof EntitySkeletonHorse) path = "horse/horse_skeleton_baby";
        else if (entity instanceof EntityDonkey) path = "horse/donkey_baby";
        else if (entity instanceof EntityMule) path = "horse/mule_baby";
        else if (entity instanceof EntityLlama) {
            String[] variants = {"creamy", "white", "brown", "gray"};
            path = "llama/llama_" + variants[MathHelper.clamp(((EntityLlama) entity).getVariant(), 0, 3)] + "_baby";
        } else if (entity instanceof EntityPigZombie) path = "piglin/zombified_piglin_baby";
        else if (entity instanceof EntityHusk) path = "zombie/husk_baby";
        else if (entity instanceof EntityFrostbite) path = "zombie/frostbite_baby";
        else if (entity instanceof EntityZombie) path = "zombie/zombie_baby";
        else path = "bear/polarbear_baby";
        return texture(path);
    }

    public ResourceLocation stockTexture(EntityLiving entity) {
        boolean modernYoung = entity.isChild() && FFDConfig.modernBabyModels;
        if (entity instanceof EntityMooshroom) {
            String color = FFDMooshroomData.isBrown((EntityMooshroom) entity) ? "brown" : "red";
            return texture("cow/" + (modernYoung ? "mooshroom_" + color + "_baby" : color + "_mooshroom"));
        }
        if (entity instanceof EntitySheep) return texture(modernYoung ? "sheep/sheep_baby" : "sheep/sheep");
        String climate = FFDSpringAnimals.variant(entity).name;
        return texture(kind + "/" + (modernYoung ? kind + "_" + climate + "_baby" : climate + "_" + kind));
    }

    public static ResourceLocation texture(String path) {
        return new ResourceLocation(FarmerFutureDelight.MODID, "textures/entity/" + path + ".png");
    }

    private final class BabyArmor extends LayerBipedArmor {
        private final Map<EntityEquipmentSlot, ModelBiped> models = new EnumMap<>(EntityEquipmentSlot.class);

        private BabyArmor() {
            super(RenderModernBaby.this);
            for (EntityEquipmentSlot slot : EntityEquipmentSlot.values()) {
                if (slot.getSlotType() == EntityEquipmentSlot.Type.ARMOR) {
                    models.put(slot, new ModelModernBabyArmor(kind, slot, babyModel));
                }
            }
        }

        @Override
        protected void initArmor() {
        }

        @Override
        public ModelBiped getModelFromSlot(EntityEquipmentSlot slot) {
            return models.get(slot);
        }

        @Override
        public ResourceLocation getArmorResource(Entity entity, ItemStack stack, EntityEquipmentSlot slot, String overlay) {
            return texture("equipment/humanoid_baby/" + RenderModernZombieVillager.babyArmorMaterial(stack)
                    + (overlay == null ? "" : "_" + overlay));
        }
    }

    private final class BabyEquipment implements LayerRenderer<EntityLiving> {
        @Override
        public void doRenderLayer(EntityLiving entity, float swing, float amount, float partial, float age, float yaw, float pitch, float scale) {
            boolean right = entity.getPrimaryHand() == EnumHandSide.RIGHT;
            renderHeld(entity, right ? entity.getHeldItemMainhand() : entity.getHeldItemOffhand(), EnumHandSide.RIGHT, scale);
            renderHeld(entity, right ? entity.getHeldItemOffhand() : entity.getHeldItemMainhand(), EnumHandSide.LEFT, scale);
            ItemStack head = entity.getItemStackFromSlot(EntityEquipmentSlot.HEAD);
            if (head.isEmpty() || head.getItem() instanceof ItemArmor) return;
            GlStateManager.pushMatrix();
            babyModel.bipedHead.postRender(scale);
            if (head.getItem() == Items.SKULL) {
                GlStateManager.scale(1.1875F, -1.1875F, -1.1875F);
                GameProfile profile = null;
                NBTTagCompound data = head.getTagCompound();
                if (data != null && data.hasKey("SkullOwner", 10)) profile = NBTUtil.readGameProfileFromNBT(data.getCompoundTag("SkullOwner"));
                else if (data != null && data.hasKey("SkullOwner", 8) && !data.getString("SkullOwner").trim().isEmpty()) {
                    profile = TileEntitySkull.updateGameprofile(new GameProfile(null, data.getString("SkullOwner")));
                    data.setTag("SkullOwner", NBTUtil.writeGameProfile(new NBTTagCompound(), profile));
                }
                TileEntitySkullRenderer.instance.renderSkull(-0.5F, 0.0F, -0.5F, EnumFacing.UP, 180.0F, head.getMetadata(), profile, -1, swing);
            } else {
                GlStateManager.translate(0.0F, -0.25F, 0.0F);
                GlStateManager.rotate(180.0F, 0.0F, 1.0F, 0.0F);
                GlStateManager.scale(0.625F, -0.625F, -0.625F);
                Minecraft.getMinecraft().getItemRenderer().renderItem(entity, head, ItemCameraTransforms.TransformType.HEAD);
            }
            GlStateManager.popMatrix();
        }

        public void renderHeld(EntityLiving entity, ItemStack stack, EnumHandSide hand, float scale) {
            if (stack.isEmpty()) return;
            GlStateManager.pushMatrix();
            babyModel.postRenderArm(scale, hand);
            GlStateManager.rotate(-90.0F, 1.0F, 0.0F, 0.0F);
            GlStateManager.rotate(180.0F, 0.0F, 1.0F, 0.0F);
            GlStateManager.translate(0.0F, 0.0625F, -0.28125F);
            boolean left = hand == EnumHandSide.LEFT;
            Minecraft.getMinecraft().getItemRenderer().renderItemSide(entity, stack,
                    left ? ItemCameraTransforms.TransformType.THIRD_PERSON_LEFT_HAND : ItemCameraTransforms.TransformType.THIRD_PERSON_RIGHT_HAND, left);
            GlStateManager.popMatrix();
        }

        @Override
        public boolean shouldCombineTextures() {
            return false;
        }
    }

    private final class StockOverlay implements LayerRenderer<EntityLiving> {
        private final ModelModernBaby model;
        private final ResourceLocation overlay;
        private final boolean undercoat;

        private StockOverlay(ModelModernBaby model, String path, boolean undercoat) {
            this.model = model;
            overlay = texture(path);
            this.undercoat = undercoat;
        }

        @Override
        public void doRenderLayer(EntityLiving entity, float swing, float amount, float partial, float age, float yaw, float pitch, float scale) {
            if (entity.isInvisible()) return;
            if (entity instanceof EntitySheep) {
                EntitySheep sheep = (EntitySheep) entity;
                boolean rainbow = "jeb_".equals(sheep.getCustomNameTag());
                if (undercoat ? !rainbow && sheep.getFleeceColor() == EnumDyeColor.WHITE : sheep.getSheared()) return;
                colorWool(sheep, rainbow, partial);
            } else if (!((EntityPig) entity).getSaddled()) {
                return;
            }
            bindTexture(overlay);
            model.setModelAttributes(mainModel);
            model.setLivingAnimations(entity, swing, amount, partial);
            model.render(entity, swing, amount, age, yaw, pitch, scale);
            GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        }

        @Override
        public boolean shouldCombineTextures() {
            return true;
        }
    }

    public static void colorWool(EntitySheep sheep, boolean rainbow, float partial) {
        if (rainbow) {
            int cycle = sheep.ticksExisted / 25 + sheep.getEntityId();
            int first = woolColor(EnumDyeColor.byMetadata(cycle & 15));
            int next = woolColor(EnumDyeColor.byMetadata((cycle + 1) & 15));
            float blend = (sheep.ticksExisted % 25 + partial) / 25.0F;
            GlStateManager.color(woolChannel(first, next, blend, 16), woolChannel(first, next, blend, 8),
                    woolChannel(first, next, blend, 0), 1.0F);
        } else {
            int color = woolColor(sheep.getFleeceColor());
            GlStateManager.color((color >> 16 & 255) / 255.0F, (color >> 8 & 255) / 255.0F,
                    (color & 255) / 255.0F, 1.0F);
        }
    }

    public static int woolColor(EnumDyeColor dye) {
        if (dye == EnumDyeColor.WHITE) return 0xE6E6E6;
        int color = dye.getColorValue();
        return (color >> 16 & 255) * 3 / 4 << 16 | (color >> 8 & 255) * 3 / 4 << 8 | (color & 255) * 3 / 4;
    }

    public static float woolChannel(int first, int next, float blend, int shift) {
        int start = first >> shift & 255;
        int end = next >> shift & 255;
        return MathHelper.floor(start + blend * (end - start)) / 255.0F;
    }

    private final class StockMushrooms implements LayerRenderer<EntityLiving> {
        @Override
        public void doRenderLayer(EntityLiving entity, float swing, float amount, float partial, float age, float yaw, float pitch, float scale) {
            if (entity.isInvisible()) return;
            IBlockState mushroom = (FFDMooshroomData.isBrown((EntityMooshroom) entity)
                    ? Blocks.BROWN_MUSHROOM : Blocks.RED_MUSHROOM).getDefaultState();
            bindTexture(TextureMap.LOCATION_BLOCKS_TEXTURE);
            GlStateManager.pushMatrix();
            GlStateManager.translate(0.2F, -0.35F, 0.5F);
            draw(mushroom, -48.0F);
            GlStateManager.rotate(42.0F, 0.0F, 1.0F, 0.0F);
            GlStateManager.translate(0.1F, 0.0F, -0.6F);
            draw(mushroom, -48.0F);
            GlStateManager.popMatrix();
            GlStateManager.pushMatrix();
            babyModel.part("head").postRender(scale);
            GlStateManager.translate(0.0F, -0.7F, -0.2F);
            draw(mushroom, -78.0F);
            GlStateManager.popMatrix();
        }

        public void draw(IBlockState mushroom, float yaw) {
            GlStateManager.pushMatrix();
            GlStateManager.rotate(yaw, 0.0F, 1.0F, 0.0F);
            GlStateManager.scale(-1.0F, -1.0F, 1.0F);
            GlStateManager.translate(-0.5F, -0.5F, -0.5F);
            Minecraft.getMinecraft().getBlockRendererDispatcher().renderBlockBrightness(mushroom, 1.0F);
            GlStateManager.popMatrix();
        }

        @Override
        public boolean shouldCombineTextures() {
            return true;
        }
    }

    private final class WolfCollar implements LayerRenderer<EntityLiving> {
        @Override
        public void doRenderLayer(EntityLiving entity, float swing, float amount, float partial, float age, float yaw, float pitch, float scale) {
            EntityWolf wolf = (EntityWolf) entity;
            if (wolf.isInvisible() || !wolf.isTamed()) return;
            float[] color = wolf.getCollarColor().getColorComponentValues();
            bindTexture(texture("wolf/wolf_collar_baby"));
            GlStateManager.color(color[0], color[1], color[2], 1.0F);
            babyModel.setLivingAnimations(entity, swing, amount, partial);
            babyModel.render(entity, swing, amount, age, yaw, pitch, scale);
            GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        }

        @Override
        public boolean shouldCombineTextures() {
            return true;
        }
    }
}
