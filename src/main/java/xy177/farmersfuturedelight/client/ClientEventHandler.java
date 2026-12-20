package xy177.farmersfuturedelight.client;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

import net.minecraft.client.renderer.block.model.IBakedModel;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.client.renderer.color.BlockColors;
import net.minecraft.client.renderer.color.IBlockColor;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.audio.SoundManager;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.gui.GuiGameOver;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.multiplayer.PlayerControllerMP;
import net.minecraft.client.renderer.ItemRenderer;
import net.minecraft.client.gui.inventory.GuiEditSign;
import net.minecraft.client.gui.inventory.GuiInventory;
import net.minecraft.client.gui.GuiSleepMP;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.passive.EntityHorse;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.MobEffects;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumHandSide;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.Timer;
import net.minecraft.network.play.client.CPacketClientStatus;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.BiomeColorHelper;
import net.minecraftforge.client.event.ColorHandlerEvent;
import net.minecraftforge.client.event.EntityViewRenderEvent;
import net.minecraftforge.client.event.FOVUpdateEvent;
import net.minecraftforge.client.event.ModelBakeEvent;
import net.minecraftforge.client.event.GuiOpenEvent;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.client.event.RenderSpecificHandEvent;
import net.minecraftforge.client.event.InputUpdateEvent;
import net.minecraftforge.client.event.TextureStitchEvent;
import net.minecraftforge.client.event.sound.PlaySoundSourceEvent;
import net.minecraftforge.client.model.IModel;
import net.minecraftforge.client.model.ModelLoader;
import net.minecraftforge.client.model.ModelLoaderRegistry;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.ObfuscationReflectionHelper;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import net.minecraftforge.registries.IRegistryDelegate;
import net.minecraft.client.renderer.entity.RenderHorse;
import net.minecraft.client.renderer.entity.RenderLivingBase;
import net.minecraft.client.model.ModelIronGolem;
import net.minecraft.entity.monster.EntityIronGolem;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.api.WaterloggedBlockApi;
import xy177.farmersfuturedelight.client.model.WaterloggedPlantBakedModel;
import xy177.farmersfuturedelight.client.model.SpyglassBakedModel;
import xy177.farmersfuturedelight.client.model.TridentBakedModel;
import xy177.farmersfuturedelight.client.model.SignParticleBakedModel;
import xy177.farmersfuturedelight.client.render.LayerLeatherHorseArmor;
import xy177.farmersfuturedelight.client.render.LayerIronGolemCracks;
import xy177.farmersfuturedelight.client.render.LayerWolfArmor;
import xy177.farmersfuturedelight.client.model.CustomRawOreModelLoader;
import xy177.farmersfuturedelight.client.model.CustomDeepslateOreModelLoader;
import xy177.farmersfuturedelight.client.model.CustomStrippedWoodModelLoader;
import xy177.farmersfuturedelight.client.sound.MovingSoundBee;
import xy177.farmersfuturedelight.client.chat.FFDChatScreen;
import xy177.farmersfuturedelight.client.chat.FFDSleepChatScreen;
import xy177.farmersfuturedelight.common.FFDConfig;
import xy177.farmersfuturedelight.common.FFDSignText;
import xy177.farmersfuturedelight.common.FFDPowderSnowEvents;
import xy177.farmersfuturedelight.common.FFDRiptide;
import xy177.farmersfuturedelight.common.entity.EntityBee;
import xy177.farmersfuturedelight.common.entity.EntityCamel;
import xy177.farmersfuturedelight.common.entity.EntityChestBoat;
import xy177.farmersfuturedelight.common.network.FFDNetwork;
import xy177.farmersfuturedelight.common.item.ItemBrush;
import xy177.farmersfuturedelight.common.item.ItemCrossbow;
import xy177.farmersfuturedelight.common.item.ItemSpear;
import xy177.farmersfuturedelight.common.registry.FFDBlocks;
import xy177.farmersfuturedelight.common.registry.FFDCustomRawOres;
import xy177.farmersfuturedelight.common.registry.FFDCustomDeepslateOres;
import xy177.farmersfuturedelight.common.registry.FFDCustomStrippedWoods;
import xy177.farmersfuturedelight.common.registry.FFDDeepslateOreCompat;
import xy177.farmersfuturedelight.common.registry.FFDItems;
import xy177.farmersfuturedelight.common.registry.FFDSounds;
import xy177.farmersfuturedelight.common.world.biome.FFDVerticalBiome;
import xy177.farmersfuturedelight.common.world.biome.FFDVerticalBiomeManager;
import xy177.farmersfuturedelight.common.world.nether.NetherApiCompat;
import xy177.farmersfuturedelight.core.FFDCoreCompat;
import xy177.farmersfuturedelight.core.FFDHeightHooks;

@Mod.EventBusSubscriber(modid = FarmerFutureDelight.MODID, value = Side.CLIENT)
public final class ClientEventHandler {
    public static boolean spearJab() {
        Minecraft minecraft = Minecraft.getMinecraft();
        EntityPlayerSP player = minecraft.player;
        if (player == null || player.isSpectator() || !(player.getHeldItemMainhand().getItem() instanceof ItemSpear)) return false;
        if (!player.isHandActive() && !player.isRowingBoat() && player.getCooledAttackStrength(0.5F) >= 1.0F) {
            FFDNetwork.requestSpearJab();
            SpearClientEffects.startJabCooldown(player);
            player.swingArm(EnumHand.MAIN_HAND);
        }
        return true;
    }
    private static final int MANGROVE_LEAF_ITEM_COLOR = 0x92C648;
    private static final ResourceLocation CAMEL_JUMP_BACKGROUND = new ResourceLocation(FarmerFutureDelight.MODID,
            "textures/gui/sprites/hud/jump_bar_background.png");
    private static final ResourceLocation CAMEL_JUMP_PROGRESS = new ResourceLocation(FarmerFutureDelight.MODID,
            "textures/gui/sprites/hud/jump_bar_progress.png");
    private static final ResourceLocation CAMEL_JUMP_COOLDOWN = new ResourceLocation(FarmerFutureDelight.MODID,
            "textures/gui/sprites/hud/jump_bar_cooldown.png");
    private static final ResourceLocation SPYGLASS_SCOPE =
            id("textures/misc/spyglass_scope.png");
    private static final ResourceLocation POWDER_SNOW_OUTLINE =
            id("textures/misc/powder_snow_outline.png");
    private static final ResourceLocation FROZEN_HEART_ICONS =
            id("textures/gui/icons_frozen.png");
    private static float scopeScale = 0.5F;
    private static Float savedMouseSensitivity;
    private static final Map<EntityLivingBase, float[]> FROZEN_ROTATIONS =
            new IdentityHashMap<>();
    private static final Map<RenderLivingBase<?>, Boolean> HORSE_ARMOR_RENDERERS =
            new WeakHashMap<>();
    private static final Map<RenderLivingBase<?>, Boolean> IRON_GOLEM_CRACK_RENDERERS =
            new WeakHashMap<>();
    private static final Map<RenderLivingBase<?>, Boolean> WOLF_ARMOR_RENDERERS =
            new WeakHashMap<>();
    private static final Map<RenderLivingBase<?>, Boolean> ILLAGER_HEAD_RENDERERS =
            new WeakHashMap<>();
    private ClientEventHandler() {
    }

    @SubscribeEvent
    public static void adjustHoneyDripAttenuation(PlaySoundSourceEvent event) {
        if (FFDSounds.BEEHIVE_DRIP.getSoundName().equals(event.getSound().getSoundLocation())) {
            paulscode.sound.SoundSystem system = ObfuscationReflectionHelper.getPrivateValue(
                    SoundManager.class, event.getManager(), "field_148620_e");
            if (system != null) {
                system.setDistOrRoll(event.getUuid(), 8.0F * Math.max(1.0F, event.getSound().getVolume()));
            }
        }
    }

    @SubscribeEvent
    public static void updateSwimmingInput(InputUpdateEvent event) {
        FFDClientSwimmingHooks.updateSwimmingInput(event);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void handleImmediateRespawn(GuiOpenEvent event) {
        Minecraft minecraft = Minecraft.getMinecraft();
        if (FFDClientGameRules.immediateRespawn() && event.getGui() instanceof GuiGameOver
                && minecraft.player != null && minecraft.player.connection != null) {
            minecraft.player.connection.sendPacket(new CPacketClientStatus(
                    CPacketClientStatus.State.PERFORM_RESPAWN));
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void clearImmediateRespawnWithoutWorld(TickEvent.ClientTickEvent event) {
        if (event.phase == TickEvent.Phase.END) {
            Minecraft minecraft = Minecraft.getMinecraft();
            if (minecraft.world == null && minecraft.currentScreen instanceof GuiMainMenu) {
                FFDClientGameRules.setImmediateRespawn(false);
            }
        }
    }

    @SubscribeEvent
    public static void replaceTerrainLoadingScreen(GuiOpenEvent event) {
        if (!FFDConfig.modernWorldLoadingScreen) {
            return;
        }
        Minecraft minecraft = Minecraft.getMinecraft();
        GuiScreen next = event.getGui();
        if (next != null && next.getClass() == net.minecraft.client.gui.GuiScreenWorking.class
                && minecraft.loadingScreen instanceof FFDLoadingScreenRenderer) {
            FFDLoadingScreenRenderer renderer = (FFDLoadingScreenRenderer) minecraft.loadingScreen;
            event.setGui(renderer.createTerrainScreen());
            return;
        }
        if (next != null && next.getClass() == net.minecraft.client.gui.GuiDownloadTerrain.class) {
            if (minecraft.currentScreen instanceof FFDDownloadTerrainScreen
                    && ((FFDDownloadTerrainScreen) minecraft.currentScreen).beginTerrainWait()) {
                event.setCanceled(true);
                return;
            }
            event.setGui(new FFDDownloadTerrainScreen());
            return;
        }
        if (event.getGui() == null
                && minecraft.currentScreen instanceof FFDDownloadTerrainScreen) {
            FFDDownloadTerrainScreen screen =
                    (FFDDownloadTerrainScreen) minecraft.currentScreen;
            if (minecraft.world != null && minecraft.player != null
                    && screen.holdUntilChunksReady()) {
                event.setCanceled(true);
            }
        }
    }

    @SubscribeEvent
    public static void hideScreenOverlay(RenderGameOverlayEvent.Pre event) {
        GuiScreen screen = Minecraft.getMinecraft().currentScreen;
        if (event.getType() == RenderGameOverlayEvent.ElementType.ALL && (screen instanceof GuiSignEditor
                || screen instanceof FFDDownloadTerrainScreen
                || FFDConfig.modernMenuVisuals && screen instanceof net.minecraft.client.gui.GuiDownloadTerrain)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void replaceChatScreen(GuiOpenEvent event) {
        if (!FFDConfig.isCommandCompletionEnabled()) {
            return;
        }
        GuiScreen screen = event.getGui();
        if (screen instanceof FFDChatScreen || screen instanceof FFDSleepChatScreen) {
            return;
        }
        if (screen instanceof GuiSleepMP) {
            event.setGui(new FFDSleepChatScreen());
        } else if (screen instanceof GuiChat) {
            event.setGui(new FFDChatScreen((GuiChat) screen));
        }
    }

    @SubscribeEvent
    public static void openRiddenChestBoat(GuiOpenEvent event) {
        Minecraft minecraft = Minecraft.getMinecraft();
        if (event.getGui() instanceof GuiInventory && minecraft.currentScreen == null && minecraft.player != null
                && minecraft.player.getRidingEntity() instanceof EntityChestBoat) {
            event.setCanceled(true);
            FFDNetwork.openChestBoatInventory();
        }
    }

    @SubscribeEvent
    public static void replaceSignEditor(GuiOpenEvent event) {
        if (!(event.getGui() instanceof GuiEditSign)) {
            return;
        }
        GuiEditSign screen = (GuiEditSign) event.getGui();
        net.minecraft.tileentity.TileEntitySign sign = ObfuscationReflectionHelper.getPrivateValue(
                GuiEditSign.class, screen, "field_146848_f");
        if (sign != null) {
            event.setGui(new GuiSignEditor(sign,
                    FFDSignText.isBackSide(sign, Minecraft.getMinecraft().player)));
        }
    }

    @net.minecraftforge.fml.common.eventhandler.SubscribeEvent
    public static void onWritableBookGuiOpen(net.minecraftforge.client.event.GuiOpenEvent event) {
        if (event.getGui() == null
                || event.getGui().getClass() != net.minecraft.client.gui.GuiScreenBook.class) {
            return;
        }
        net.minecraft.client.gui.GuiScreenBook screen =
                (net.minecraft.client.gui.GuiScreenBook) event.getGui();
        try {
            boolean writable = net.minecraftforge.fml.common.ObfuscationReflectionHelper.getPrivateValue(
                    net.minecraft.client.gui.GuiScreenBook.class, screen, "field_146475_i");
            net.minecraft.item.ItemStack book =
                    net.minecraftforge.fml.common.ObfuscationReflectionHelper.getPrivateValue(
                            net.minecraft.client.gui.GuiScreenBook.class, screen, "field_146474_h");
            net.minecraft.entity.player.EntityPlayer player =
                    net.minecraftforge.fml.common.ObfuscationReflectionHelper.getPrivateValue(
                            net.minecraft.client.gui.GuiScreenBook.class, screen, "field_146468_g");
            if (writable && book.getItem() == net.minecraft.init.Items.WRITABLE_BOOK) {
                event.setGui(new GuiWritableBookEditor(player, book));
            }
        } catch (RuntimeException exception) {
            org.apache.logging.log4j.LogManager.getLogger("FFD Client")
                    .warn("Could not replace writable-book editor", exception);
        }
    }

    @SubscribeEvent
    public static void startBeeSound(EntityJoinWorldEvent event) {
        if (event.getWorld().isRemote && event.getEntity() instanceof EntityBee) {
            Minecraft.getMinecraft().getSoundHandler()
                    .playSound(new MovingSoundBee((EntityBee) event.getEntity()));
        }
    }

    @SubscribeEvent
    public static void stitchParticles(TextureStitchEvent.Pre event) {
        event.getMap().setTextureEntry(new xy177.farmersfuturedelight.client.model.GrayKeySprite(
                id("item/iron_nautilus_armor"), event.getMap()));
        event.getMap().setTextureEntry(new xy177.farmersfuturedelight.client.model.GrayKeySprite(
                id("particle/glow"), event.getMap()));
        xy177.farmersfuturedelight.client.particle.ParticleWindGust.stitchSprites(event.getMap());
        xy177.farmersfuturedelight.client.particle.ParticleCopperInteraction.stitchSprites(event.getMap());
        xy177.farmersfuturedelight.client.particle.ParticleTrialEffect.stitchSprites(event.getMap());
        xy177.farmersfuturedelight.client.particle.ParticleSulfur.stitchSprites(event.getMap());
        xy177.farmersfuturedelight.client.particle.ParticleVibration.stitchSprites(event.getMap());
        xy177.farmersfuturedelight.client.particle.ParticleSculk.stitchSprites(event.getMap());
        event.getMap().registerSprite(id("block/powder_snow"));
        event.getMap().registerSprite(id("particle/soul_fire_flame"));
        event.getMap().registerSprite(id("particle/copper_fire_flame"));
        for(int frame=0;frame<11;frame++)event.getMap().registerSprite(id("particle/soul_"+frame));
        event.getMap().registerSprite(id("particle/drip_hang"));
        event.getMap().registerSprite(id("particle/drip_fall"));
        event.getMap().registerSprite(id("particle/age_lock_glint"));
        event.getMap().registerSprite(id("particle/firefly"));
        event.getMap().registerSprite(id("particle/pale_trail"));
        xy177.farmersfuturedelight.client.particle.ParticleCherryLeaf.stitchSprites(event.getMap());
        xy177.farmersfuturedelight.client.particle.ParticleTintedLeaf.stitchSprites(event.getMap());
        event.getMap().registerSprite(id("particle/glint"));
        event.getMap().registerSprite(id("particle/drip_land"));
        event.getMap().registerSprite(id("particle/bubble"));
        for (int index = 0; index < 12; index++) {
            event.getMap().registerSprite(id("particle/big_smoke_" + index));
        }
        event.getMap().registerSprite(id("entity/conduit/break_particle"));
        for (int i = 0; i < 8; i++) {
            event.getMap().registerSprite(id("particle/generic_" + i));
        }
        if (xy177.farmersfuturedelight.common.registry.FFDEntities
                .isLocalGlowItemFrameEnabled()) {
            event.getMap().registerSprite(id("block/glow_item_frame"));
        }
    }

    @SubscribeEvent
    public static void bakeWaterloggedPlantModels(ModelBakeEvent event) {
        net.minecraft.client.renderer.block.statemap.BlockStateMapper mapper =
                event.getModelManager().getBlockModelShapes().getBlockStateMapper();
        java.util.Set<ModelResourceLocation> waterloggedModels = new java.util.HashSet<>();
        for (net.minecraft.block.Block block : WaterloggedBlockApi.renderedBlocks()) {
            waterloggedModels.addAll(mapper.getVariants(block).values());
        }
        Set<ResourceLocation> waterloggedModelNames = WaterloggedBlockApi.renderedModelNames();
        for (ModelResourceLocation location : new ArrayList<>(event.getModelRegistry().getKeys())) {
            if ("inventory".equals(location.getVariant())) {
                continue;
            }
            if (!waterloggedModels.contains(location)
                    && !waterloggedModelNames.contains(new ResourceLocation(
                            location.getResourceDomain(), location.getResourcePath()))) {
                continue;
            }
            IBakedModel model = event.getModelRegistry().getObject(location);
            if (model != null && !(model instanceof WaterloggedPlantBakedModel)) {
                event.getModelRegistry().putObject(location, new WaterloggedPlantBakedModel(model));
            }
        }
        for (Item spear : FFDItems.SPEARS) {
            ResourceLocation id = spear.getRegistryName();
            ModelResourceLocation icon = new ModelResourceLocation(id, "inventory");
            ModelResourceLocation held = new ModelResourceLocation(
                    new ResourceLocation(id.getResourceDomain(), id.getResourcePath() + "_in_hand"), "inventory");
            IBakedModel flat = event.getModelRegistry().getObject(icon);
            IBakedModel hand = event.getModelRegistry().getObject(held);
            if (flat != null && hand != null) event.getModelRegistry().putObject(icon, new SpyglassBakedModel(flat, hand));
        }
        if (FFDItems.isItemRegistered(FFDItems.SPYGLASS)) {
            ModelResourceLocation flatLocation = new ModelResourceLocation(
                    FarmerFutureDelight.MODID + ":spyglass", "inventory");
            ModelResourceLocation handLocation = new ModelResourceLocation(
                    FarmerFutureDelight.MODID + ":spyglass_in_hand", "inventory");
            IBakedModel flat = event.getModelRegistry().getObject(flatLocation);
            IBakedModel hand = event.getModelRegistry().getObject(handLocation);
            if (flat != null && hand != null) {
                event.getModelRegistry().putObject(flatLocation,
                        new SpyglassBakedModel(flat, hand));
            }
        }
        if (FFDItems.isItemRegistered(FFDItems.TRIDENT)) {
            ModelResourceLocation flatLocation = new ModelResourceLocation(
                    FarmerFutureDelight.MODID + ":trident", "inventory");
            ModelResourceLocation handLocation = new ModelResourceLocation(
                    FarmerFutureDelight.MODID + ":trident_in_hand", "inventory");
            ModelResourceLocation throwingLocation = new ModelResourceLocation(
                    FarmerFutureDelight.MODID + ":trident_throwing", "inventory");
            IBakedModel flat = event.getModelRegistry().getObject(flatLocation);
            IBakedModel hand = event.getModelRegistry().getObject(handLocation);
            IBakedModel throwing = event.getModelRegistry().getObject(throwingLocation);
            if (flat != null && hand != null && throwing != null) {
                event.getModelRegistry().putObject(flatLocation,
                        new TridentBakedModel(flat, hand, throwing));
            }
        }
        String[] woods = {"spruce", "birch", "jungle", "acacia", "dark_oak", "crimson", "warped"};
        for (String wood : woods) {
            TextureAtlasSprite particle = event.getModelManager().getTextureMap().getAtlasSprite(
                    (wood.equals("crimson") || wood.equals("warped")
                            ? new ResourceLocation(FarmerFutureDelight.MODID, "block/" + wood + "_planks")
                            : new ResourceLocation("minecraft", "blocks/planks_"
                                    + (wood.equals("dark_oak") ? "big_oak" : wood))).toString());
            for (String suffix : new String[] {"_sign", "_wall_sign"}) {
                ResourceLocation id = new ResourceLocation(FarmerFutureDelight.MODID, wood + suffix);
                for (ModelResourceLocation location : event.getModelRegistry().getKeys()) {
                    if (!location.getResourceDomain().equals(id.getResourceDomain())
                            || !location.getResourcePath().equals(id.getResourcePath())) continue;
                    IBakedModel model = event.getModelRegistry().getObject(location);
                    if (model != null) event.getModelRegistry().putObject(location,
                            new SignParticleBakedModel(model, particle));
                }
            }
        }
        if (xy177.farmersfuturedelight.common.registry.FFDEntities
                .isLocalGlowItemFrameEnabled()) {
            bakeGlowFrameModel(event, "glow_item_frame", "glow_item_frame", "normal");
            bakeGlowFrameModel(event, "glow_item_frame_map", "glow_item_frame_map", "map");
        }
    }

    public static void bakeGlowFrameModel(ModelBakeEvent event, String sourceModel,
                                            String targetModel, String variant) {
        IModel model = ModelLoaderRegistry.getModelOrMissing(id("block/" + sourceModel));
        IBakedModel baked = model.bake(model.getDefaultState(), DefaultVertexFormats.BLOCK,
                ModelLoader.defaultTextureGetter());
        event.getModelRegistry().putObject(new ModelResourceLocation(
                FarmerFutureDelight.MODID + ":" + targetModel, variant), baked);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void registerWaterColors(ColorHandlerEvent.Block event) {
        SpringPlantModels.registerColors(event.getBlockColors());
        ModernWaterRendering.registerWaterBlockColors(event);
        if (FFDItems.isBlockRegistered(FFDBlocks.MANGROVE_LEAVES)) {
            event.getBlockColors().registerBlockColorHandler((state, world, pos, tintIndex) -> {
                if (tintIndex != 0 && tintIndex != 1) return 0xFFFFFF;
                return world == null || pos == null ? MANGROVE_LEAF_ITEM_COLOR
                        : BiomeColorHelper.getFoliageColorAtPos(world, pos);
            }, FFDBlocks.MANGROVE_LEAVES);
        }
        registerWaterColor(event, ForgeRegistries.BLOCKS.getValuesCollection()
                .toArray(new net.minecraft.block.Block[0]));
        ArrayList<net.minecraft.block.Block> customBlocks = new ArrayList<>();
        for (FFDCustomRawOres.Entry entry : FFDCustomRawOres.entries()) {
            if (entry.isBlockRegistered()) {
                customBlocks.add(entry.block());
            }
        }
        if (!customBlocks.isEmpty()) {
            event.getBlockColors().registerBlockColorHandler((state, world, pos, tintIndex) -> {
                FFDCustomRawOres.Entry entry = FFDCustomRawOres.find(state.getBlock());
                return entry == null ? 0xFFFFFF
                        : CustomRawOreModelLoader.INSTANCE.color(entry, true, tintIndex);
            }, customBlocks.toArray(new net.minecraft.block.Block[0]));
        }
        ArrayList<net.minecraft.block.Block> customStrippedWoodBlocks = new ArrayList<>();
        for (FFDCustomStrippedWoods.Entry entry : FFDCustomStrippedWoods.entries()) {
            if (!entry.isEnabled()) {
                continue;
            }
            if (entry.logBlock() != null && entry.isLogRegistered()) {
                customStrippedWoodBlocks.add(entry.logBlock());
            }
            if (entry.woodBlock() != null && entry.isWoodRegistered()) {
                customStrippedWoodBlocks.add(entry.woodBlock());
            }
        }
        if (!customStrippedWoodBlocks.isEmpty()) {
            event.getBlockColors().registerBlockColorHandler((state, world, pos, tintIndex) -> {
                FFDCustomStrippedWoods.Entry entry = FFDCustomStrippedWoods.find(state.getBlock());
                return entry == null ? 0xFFFFFF
                        : CustomStrippedWoodModelLoader.INSTANCE.color(entry, tintIndex);
            }, customStrippedWoodBlocks.toArray(new net.minecraft.block.Block[0]));
        }
        ArrayList<net.minecraft.block.Block> compatDeepslateOres = new ArrayList<>();
        for (FFDDeepslateOreCompat.EntryView entry : FFDDeepslateOreCompat.clientEntries()) {
            compatDeepslateOres.add(entry.block());
        }
        if (!compatDeepslateOres.isEmpty()) {
            event.getBlockColors().registerBlockColorHandler((state, world, pos, tintIndex) -> {
                        FFDCustomDeepslateOres.Entry custom =
                                FFDCustomDeepslateOres.find(state.getBlock());
                        return custom == null
                                ? FFDDeepslateOreCompat.color(state.getBlock(), tintIndex)
                                : CustomDeepslateOreModelLoader.INSTANCE.color(custom, tintIndex);
                    },
                    compatDeepslateOres.toArray(new net.minecraft.block.Block[0]));
        }
    }

    @SubscribeEvent
    public static void registerCustomRawOreItemColors(ColorHandlerEvent.Item event) {
        event.getItemColors().registerItemColorHandler((stack, tintIndex) -> tintIndex == 1
                ? xy177.farmersfuturedelight.common.item.ItemLeatherHorseArmor.getColor(stack) : -1, FFDItems.WOLF_ARMOR);
        event.getItemColors().registerItemColorHandler((stack, tintIndex) ->
                tintIndex == 0 ? net.minecraft.world.ColorizerGrass.getGrassColor(0.5D, 1.0D) : -1, FFDItems.BUSH);
        if (FFDItems.isItemRegistered(FFDItems.MANGROVE_LEAVES)) {
            event.getItemColors().registerItemColorHandler((stack, tintIndex) ->
                    tintIndex == 0 ? MANGROVE_LEAF_ITEM_COLOR : 0xFFFFFF, FFDItems.MANGROVE_LEAVES);
        }
        if (FFDItems.isItemRegistered(FFDItems.LEATHER_HORSE_ARMOR)) {
            event.getItemColors().registerItemColorHandler((stack, tintIndex) ->
                    tintIndex == 0
                            ? xy177.farmersfuturedelight.common.item.ItemLeatherHorseArmor
                                    .getColor(stack)
                            : 0xFFFFFF, FFDItems.LEATHER_HORSE_ARMOR);
        }
        ArrayList<net.minecraft.item.Item> customItems = new ArrayList<>();
        for (FFDCustomRawOres.Entry entry : FFDCustomRawOres.entries()) {
            if (entry.isRegistered()) {
                customItems.add(entry.item());
                customItems.add(entry.blockItem());
            }
        }
        if (!customItems.isEmpty()) {
            event.getItemColors().registerItemColorHandler((stack, tintIndex) -> {
                FFDCustomRawOres.Entry entry = FFDCustomRawOres.find(stack.getItem());
                return entry == null ? 0xFFFFFF : CustomRawOreModelLoader.INSTANCE.color(
                        entry, stack.getItem() == entry.blockItem(), tintIndex);
            }, customItems.toArray(new net.minecraft.item.Item[0]));
        }
        ArrayList<net.minecraft.item.Item> customStrippedWoodItems = new ArrayList<>();
        for (FFDCustomStrippedWoods.Entry entry : FFDCustomStrippedWoods.entries()) {
            if (!entry.isEnabled()) {
                continue;
            }
            if (entry.logItem() != null && entry.isLogRegistered()) {
                customStrippedWoodItems.add(entry.logItem());
            }
            if (entry.woodItem() != null && entry.isWoodRegistered()) {
                customStrippedWoodItems.add(entry.woodItem());
            }
        }
        if (!customStrippedWoodItems.isEmpty()) {
            event.getItemColors().registerItemColorHandler((stack, tintIndex) -> {
                FFDCustomStrippedWoods.Entry entry = FFDCustomStrippedWoods.find(stack.getItem());
                return entry == null ? 0xFFFFFF
                        : CustomStrippedWoodModelLoader.INSTANCE.color(entry, tintIndex);
            }, customStrippedWoodItems.toArray(new net.minecraft.item.Item[0]));
        }
        ArrayList<net.minecraft.item.Item> compatDeepslateOres = new ArrayList<>();
        for (FFDDeepslateOreCompat.EntryView entry : FFDDeepslateOreCompat.clientEntries()) {
            compatDeepslateOres.add(entry.item());
        }
        if (!compatDeepslateOres.isEmpty()) {
            event.getItemColors().registerItemColorHandler((stack, tintIndex) -> {
                        FFDCustomDeepslateOres.Entry custom =
                                FFDCustomDeepslateOres.find(stack.getItem());
                        return custom == null
                                ? FFDDeepslateOreCompat.color(stack.getItem(), tintIndex)
                                : CustomDeepslateOreModelLoader.INSTANCE.color(custom, tintIndex);
                    },
                    compatDeepslateOres.toArray(new net.minecraft.item.Item[0]));
        }
    }

    public static void registerWaterColor(ColorHandlerEvent.Block event,
                                           net.minecraft.block.Block... candidates) {
        ArrayList<net.minecraft.block.Block> registered = new ArrayList<>();
        for (net.minecraft.block.Block block : candidates) {
            ResourceLocation registryName = block.getRegistryName();
            if (registryName != null && ForgeRegistries.BLOCKS.getValue(registryName) == block) {
                registered.add(block);
            }
        }
        if (!registered.isEmpty()) {
            BlockColors blockColors = event.getBlockColors();
            Map<net.minecraft.block.Block, IBlockColor> originalHandlers =
                    new IdentityHashMap<>();
            Map<IRegistryDelegate<net.minecraft.block.Block>, IBlockColor> handlers =
                    ObfuscationReflectionHelper.getPrivateValue(BlockColors.class, blockColors,
                            "blockColorMap", "field_186725_a");
            for (net.minecraft.block.Block block : registered) {
                IBlockColor original = handlers.get(block.delegate);
                if (original != null) {
                    originalHandlers.put(block, original);
                }
            }
            blockColors.registerBlockColorHandler((state, world, pos, tintIndex) -> {
                        if (tintIndex == WaterloggedPlantBakedModel.FLUID_TINT_INDEX) {
                            return waterColor(state, world, pos, tintIndex);
                        }
                        IBlockColor original = originalHandlers.get(state.getBlock());
                        return original == null
                                ? 0xFFFFFF
                                : original.colorMultiplier(state, world, pos, tintIndex);
                    },
                    registered.toArray(new net.minecraft.block.Block[0]));
        }
    }

    @SubscribeEvent
    public static void modifySpyglassFov(FOVUpdateEvent event) {
        Minecraft minecraft = Minecraft.getMinecraft();
        if (event.getEntity() == minecraft.player && isUsingSpyglass()
                && minecraft.gameSettings.thirdPersonView == 0) {
            event.setNewfov(0.1F);
        }
    }

    @SubscribeEvent
    public static void adjustSpyglassMouseSpeed(TickEvent.RenderTickEvent event) {
        Minecraft minecraft = Minecraft.getMinecraft();
        if (event.phase == TickEvent.Phase.START) {
            if (savedMouseSensitivity == null && isUsingSpyglass()
                    && minecraft.gameSettings.thirdPersonView == 0) {
                savedMouseSensitivity = minecraft.gameSettings.mouseSensitivity;
                float base = savedMouseSensitivity * 0.6F + 0.2F;
                minecraft.gameSettings.mouseSensitivity = (base * 0.5F - 0.2F) / 0.6F;
            }
        } else if (savedMouseSensitivity != null) {
            minecraft.gameSettings.mouseSensitivity = savedMouseSensitivity;
            savedMouseSensitivity = null;
        }
    }

    @SubscribeEvent
    public static void hideSpyglassHand(RenderHandEvent event) {
        if (isUsingSpyglass() && Minecraft.getMinecraft().gameSettings.thirdPersonView == 0) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void renderUsingGoatHorn(RenderSpecificHandEvent event) {
        Minecraft minecraft = Minecraft.getMinecraft();
        if (minecraft.player == null || event.getItemStack().isEmpty()
                || event.getItemStack().getItem() != FFDItems.GOAT_HORN
                || !minecraft.player.isHandActive()
                || minecraft.player.getItemInUseCount() <= 0
                || minecraft.player.getActiveHand() != event.getHand()) {
            return;
        }
        EnumHandSide side = event.getHand() == EnumHand.MAIN_HAND
                ? minecraft.player.getPrimaryHand()
                : minecraft.player.getPrimaryHand().opposite();
        boolean right = side == EnumHandSide.RIGHT;
        GlStateManager.pushMatrix();
        minecraft.getItemRenderer().renderItemSide(minecraft.player, event.getItemStack(),
                right ? ItemCameraTransforms.TransformType.FIRST_PERSON_RIGHT_HAND
                        : ItemCameraTransforms.TransformType.FIRST_PERSON_LEFT_HAND,
                !right);
        GlStateManager.popMatrix();
        event.setCanceled(true);
    }

    @SubscribeEvent
    public static void renderBrushing(RenderSpecificHandEvent event) {
        Minecraft minecraft = Minecraft.getMinecraft();
        ItemStack brush = event.getItemStack();
        if (minecraft.player == null || brush.getItem() != FFDItems.BRUSH || !minecraft.player.isHandActive()
                || minecraft.player.getActiveHand() != event.getHand()
                || minecraft.player.getItemInUseCount() <= 0 || minecraft.objectMouseOver == null
                || minecraft.objectMouseOver.typeOfHit != RayTraceResult.Type.BLOCK) return;
        EnumHandSide side = event.getHand() == EnumHand.MAIN_HAND
                ? minecraft.player.getPrimaryHand() : minecraft.player.getPrimaryHand().opposite();
        boolean right = side == EnumHandSide.RIGHT;
        int sign = right ? 1 : -1;
        float cycle = (minecraft.player.getItemInUseCount() % ItemBrush.CYCLE + 1.0F - event.getPartialTicks())
                / ItemBrush.CYCLE;
        float sweep = -15.0F + 75.0F * MathHelper.cos((1.0F - cycle) * (float) (2.0D * Math.PI));
        GlStateManager.pushMatrix();
        try {
            GlStateManager.translate(sign * 0.56F, -0.52F - event.getEquipProgress() * 0.6F, -0.72F);
            GlStateManager.translate(right ? -0.25D : 0.1D, right ? 0.22D : 0.83D, 0.35D);
            GlStateManager.rotate(-80.0F, 1.0F, 0.0F, 0.0F);
            GlStateManager.rotate(sign * 90.0F, 0.0F, 1.0F, 0.0F);
            GlStateManager.rotate(sweep, 1.0F, 0.0F, 0.0F);
            if (!right) GlStateManager.translate(-0.3D, 0.22D, 0.35D);
            minecraft.getItemRenderer().renderItemSide(minecraft.player, brush,
                    right ? ItemCameraTransforms.TransformType.FIRST_PERSON_RIGHT_HAND
                            : ItemCameraTransforms.TransformType.FIRST_PERSON_LEFT_HAND, !right);
        } finally {
            GlStateManager.popMatrix();
        }
        event.setCanceled(true);
    }

    public static EnumActionResult useItemInAir(PlayerControllerMP controller, EntityPlayer player, World world,
                                               EnumHand hand) {
        return player.getHeldItem(hand).getItem() == FFDItems.BRUSH ? EnumActionResult.PASS
                : controller.processRightClick(player, world, hand);
    }

    public static void swingRightClick(net.minecraft.client.entity.EntityPlayerSP player, EnumHand hand) {
        if (player.getHeldItem(hand).getItem() != FFDItems.BRUSH) player.swingArm(hand);
    }

    public static void resetRightClickEquipProgress(ItemRenderer renderer, EnumHand hand) {
        ItemStack stack = Minecraft.getMinecraft().player.getHeldItem(hand);
        if (stack.getItem() != FFDItems.BRUSH) renderer.resetEquippedProgress(hand);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void renderCrossbow(RenderSpecificHandEvent event) {
        Minecraft minecraft = Minecraft.getMinecraft();
        if (minecraft.player == null) {
            return;
        }
        ItemStack mainHand = minecraft.player.getHeldItemMainhand();
        ItemStack offHand = minecraft.player.getHeldItemOffhand();
        boolean holdsCrossbow = mainHand.getItem() instanceof ItemCrossbow
                || offHand.getItem() instanceof ItemCrossbow;
        if (!holdsCrossbow) {
            return;
        }
        EnumHand visibleHand = null;
        if (minecraft.player.isHandActive()) {
            ItemStack active = minecraft.player.getActiveItemStack();
            if (active.getItem() instanceof ItemCrossbow
                    || active.getItem() instanceof net.minecraft.item.ItemBow) {
                visibleHand = minecraft.player.getActiveHand();
            } else if (minecraft.player.getActiveHand() == EnumHand.MAIN_HAND
                    && offHand.getItem() instanceof ItemCrossbow
                    && ItemCrossbow.isCharged(offHand)) {
                visibleHand = EnumHand.MAIN_HAND;
            }
        } else if (mainHand.getItem() instanceof ItemCrossbow
                && ItemCrossbow.isCharged(mainHand)) {
            visibleHand = EnumHand.MAIN_HAND;
        }
        if (visibleHand != null && event.getHand() != visibleHand) {
            event.setCanceled(true);
            return;
        }
        ItemStack stack = event.getItemStack();
        if (!(stack.getItem() instanceof ItemCrossbow)) {
            return;
        }
        EnumHandSide side = event.getHand() == EnumHand.MAIN_HAND
                ? minecraft.player.getPrimaryHand() : minecraft.player.getPrimaryHand().opposite();
        boolean charging = minecraft.player.isHandActive()
                && minecraft.player.getItemInUseCount() > 0
                && minecraft.player.getActiveHand() == event.getHand()
                && !ItemCrossbow.isCharged(stack);
        GlStateManager.pushMatrix();
        applyCrossbowTransform(side, event.getEquipProgress(), event.getSwingProgress(),
                event.getPartialTicks(), event.getHand() == EnumHand.MAIN_HAND,
                ItemCrossbow.isCharged(stack), charging, stack.getMaxItemUseDuration(),
                minecraft.player.getItemInUseCount(), ItemCrossbow.getChargeDuration(stack));
        boolean right = side == EnumHandSide.RIGHT;
        minecraft.getItemRenderer().renderItemSide(minecraft.player, stack,
                right ? ItemCameraTransforms.TransformType.FIRST_PERSON_RIGHT_HAND
                        : ItemCameraTransforms.TransformType.FIRST_PERSON_LEFT_HAND, !right);
        GlStateManager.popMatrix();
        event.setCanceled(true);
    }

    public static void applyCrossbowTransform(EnumHandSide side, float equipProgress,
                                               float swingProgress, float partialTicks,
                                               boolean mainHand, boolean charged, boolean charging,
                                               int useDuration, int useRemaining, int chargeDuration) {
        int direction = side == EnumHandSide.RIGHT ? 1 : -1;
        GlStateManager.translate(direction * 0.56F, -0.52F + equipProgress * -0.6F, -0.72F);
        if (charging) {
            GlStateManager.translate(direction * -0.4785682F, -0.094387F, 0.05731531F);
            GlStateManager.rotate(-11.935F, 1.0F, 0.0F, 0.0F);
            GlStateManager.rotate(direction * 65.3F, 0.0F, 1.0F, 0.0F);
            GlStateManager.rotate(direction * -9.785F, 0.0F, 0.0F, 1.0F);
            float timeHeld = useDuration - (useRemaining - partialTicks + 1.0F);
            float power = Math.min(1.0F, timeHeld / chargeDuration);
            if (power > 0.1F) {
                float shake = MathHelper.sin((timeHeld - 0.1F) * 1.3F) * (power - 0.1F);
                GlStateManager.translate(0.0F, shake * 0.004F, 0.0F);
            }
            GlStateManager.translate(0.0F, 0.0F, power * 0.04F);
            GlStateManager.scale(1.0F, 1.0F, 1.0F + power * 0.2F);
            GlStateManager.rotate(direction * -45.0F, 0.0F, 1.0F, 0.0F);
        } else {
            float rootSwing = MathHelper.sqrt(swingProgress);
            GlStateManager.translate(direction * -0.4F * MathHelper.sin(rootSwing * (float) Math.PI),
                    0.2F * MathHelper.sin(rootSwing * (float) (Math.PI * 2.0D)),
                    -0.2F * MathHelper.sin(swingProgress * (float) Math.PI));
            float yawSwing = MathHelper.sin(swingProgress * swingProgress * (float) Math.PI);
            GlStateManager.rotate(direction * (45.0F + yawSwing * -20.0F), 0.0F, 1.0F, 0.0F);
            float rollSwing = MathHelper.sin(rootSwing * (float) Math.PI);
            GlStateManager.rotate(direction * rollSwing * -20.0F, 0.0F, 0.0F, 1.0F);
            GlStateManager.rotate(rollSwing * -80.0F, 1.0F, 0.0F, 0.0F);
            GlStateManager.rotate(direction * -45.0F, 0.0F, 1.0F, 0.0F);
            if (charged && swingProgress < 0.001F && mainHand) {
                GlStateManager.translate(direction * -0.641864F, 0.0F, 0.0F);
                GlStateManager.rotate(direction * 10.0F, 0.0F, 1.0F, 0.0F);
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void renderChargingTrident(RenderSpecificHandEvent event) {
        Minecraft minecraft = Minecraft.getMinecraft();
        ItemStack stack = event.getItemStack();
        if (minecraft.player == null || stack.isEmpty()) {
            return;
        }
        if (stack.getItem() == FFDItems.TRIDENT && minecraft.player.isHandActive()
                && minecraft.player.getItemInUseCount() > 0
                && minecraft.player.getActiveHand() == event.getHand()) {
            EnumHandSide side = event.getHand() == EnumHand.MAIN_HAND
                    ? minecraft.player.getPrimaryHand()
                    : minecraft.player.getPrimaryHand().opposite();
            boolean right = side == EnumHandSide.RIGHT;
            GlStateManager.pushMatrix();
            applyChargingTridentTransform(side, event.getEquipProgress(), event.getPartialTicks(),
                    stack.getMaxItemUseDuration(), minecraft.player.getItemInUseCount());
            minecraft.getItemRenderer().renderItemSide(minecraft.player, stack,
                    right ? ItemCameraTransforms.TransformType.FIRST_PERSON_RIGHT_HAND
                            : ItemCameraTransforms.TransformType.FIRST_PERSON_LEFT_HAND,
                    !right);
            GlStateManager.popMatrix();
            event.setCanceled(true);
            return;
        }
        if (FFDRiptide.isActive(minecraft.player)) {
            EnumHandSide side = event.getHand() == EnumHand.MAIN_HAND
                    ? minecraft.player.getPrimaryHand()
                    : minecraft.player.getPrimaryHand().opposite();
            boolean right = side == EnumHandSide.RIGHT;
            GlStateManager.pushMatrix();
            applyRiptideTransform(side, event.getEquipProgress());
            minecraft.getItemRenderer().renderItemSide(minecraft.player, stack,
                    right ? ItemCameraTransforms.TransformType.FIRST_PERSON_RIGHT_HAND
                            : ItemCameraTransforms.TransformType.FIRST_PERSON_LEFT_HAND,
                    !right);
            GlStateManager.popMatrix();
            event.setCanceled(true);
            return;
        }
    }

    public static void applyRiptideTransform(EnumHandSide side, float equipProgress) {
        int direction = side == EnumHandSide.RIGHT ? 1 : -1;
        GlStateManager.translate(direction * 0.56F, -0.52F + equipProgress * -0.6F, -0.72F);
        GlStateManager.translate(direction * -0.4F, 0.8F, 0.3F);
        GlStateManager.rotate(direction * 65.0F, 0.0F, 1.0F, 0.0F);
        GlStateManager.rotate(direction * -85.0F, 0.0F, 0.0F, 1.0F);
    }

    public static void applyChargingTridentTransform(EnumHandSide side, float equipProgress,
                                                     float partialTicks, int useDuration,
                                                     int useRemaining) {
        int direction = side == EnumHandSide.RIGHT ? 1 : -1;
        GlStateManager.translate(direction * 0.56F, -0.52F + equipProgress * -0.6F, -0.72F);
        GlStateManager.translate(direction * -0.5F, 0.7F, 0.1F);
        GlStateManager.rotate(-55.0F, 1.0F, 0.0F, 0.0F);
        GlStateManager.rotate(direction * 35.3F, 0.0F, 1.0F, 0.0F);
        GlStateManager.rotate(direction * -9.785F, 0.0F, 0.0F, 1.0F);
        float timeHeld = useDuration - (useRemaining - partialTicks + 1.0F);
        float power = Math.min(timeHeld / 10.0F, 1.0F);
        if (power > 0.1F) {
            float shake = MathHelper.sin((timeHeld - 0.1F) * 1.3F) * (power - 0.1F);
            GlStateManager.translate(0.0F, shake * 0.004F, 0.0F);
        }
        GlStateManager.translate(0.0F, 0.0F, power * 0.2F);
        GlStateManager.scale(1.0F, 1.0F, 1.0F + power * 0.2F);
        GlStateManager.rotate(direction * 45.0F, 0.0F, -1.0F, 0.0F);
    }

    @SubscribeEvent
    public static void hideSpyglassCrosshair(RenderGameOverlayEvent.Pre event) {
        if (event.getType() == RenderGameOverlayEvent.ElementType.CROSSHAIRS
                && isUsingSpyglass()
                && Minecraft.getMinecraft().gameSettings.thirdPersonView == 0) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void renderSpyglassScope(RenderGameOverlayEvent.Post event) {
        if (event.getType() == RenderGameOverlayEvent.ElementType.ALL && !useLiveSpyglassOverlay()) {
            drawSpyglassScope(event.getResolution());
        }
    }

    public static void renderSpyglassAfterCachedHud() {
        if (!useLiveSpyglassOverlay()) return;
        Minecraft minecraft = Minecraft.getMinecraft();
        if (minecraft.currentScreen instanceof GuiSignEditor
                || minecraft.currentScreen instanceof net.minecraft.client.gui.GuiDownloadTerrain) {
            scopeScale = 0.5F;
            return;
        }
        drawSpyglassScope(null);
    }

    public static boolean useLiveSpyglassOverlay() {
        return FFDCoreCompat.isGnetumSpyglassHookInstalled() && Loader.isModLoaded("gnetum");
    }

    public static void drawSpyglassScope(ScaledResolution resolution) {
        if (!isUsingSpyglass() || Minecraft.getMinecraft().gameSettings.thirdPersonView != 0) {
            scopeScale = 0.5F;
            return;
        }

        Timer timer = ObfuscationReflectionHelper.getPrivateValue(Minecraft.class,
                Minecraft.getMinecraft(), "timer", "field_71428_T");
        scopeScale += (1.125F - scopeScale)
                * MathHelper.clamp(0.5F * timer.elapsedPartialTicks, 0.0F, 1.0F);
        if (resolution == null) resolution = new ScaledResolution(Minecraft.getMinecraft());
        int screenWidth = resolution.getScaledWidth();
        int screenHeight = resolution.getScaledHeight();
        int size = (int) (Math.min(screenWidth, screenHeight) * scopeScale);
        int left = (screenWidth - size) / 2;
        int top = (screenHeight - size) / 2;
        int right = left + size;
        int bottom = top + size;

        GlStateManager.disableDepth();
        GlStateManager.enableBlend();
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        Minecraft.getMinecraft().getTextureManager().bindTexture(SPYGLASS_SCOPE);
        Gui.drawScaledCustomSizeModalRect(left, top, 0.0F, 0.0F, 256, 256,
                size, size, 256.0F, 256.0F);
        Gui.drawRect(0, bottom, screenWidth, screenHeight, 0xFF000000);
        Gui.drawRect(0, 0, screenWidth, top, 0xFF000000);
        Gui.drawRect(0, top, left, bottom, 0xFF000000);
        Gui.drawRect(right, top, screenWidth, bottom, 0xFF000000);
        GlStateManager.enableDepth();
    }

    @SubscribeEvent
    public static void renderPowderSnowFreeze(RenderGameOverlayEvent.Post event) {
        Minecraft minecraft = Minecraft.getMinecraft();
        if (event.getType() != RenderGameOverlayEvent.ElementType.ALL
                || minecraft.player == null) {
            return;
        }
        float frozen = FFDPowderSnowEvents.getFrozenPercent(minecraft.player);
        if (frozen <= 0.0F) {
            return;
        }

        ScaledResolution resolution = event.getResolution();
        GlStateManager.disableDepth();
        GlStateManager.enableBlend();
        GlStateManager.color(1.0F, 1.0F, 1.0F, frozen);
        minecraft.getTextureManager().bindTexture(POWDER_SNOW_OUTLINE);
        Gui.drawScaledCustomSizeModalRect(0, 0, 0.0F, 0.0F, 256, 256,
                resolution.getScaledWidth(), resolution.getScaledHeight(), 256.0F, 256.0F);
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        GlStateManager.enableDepth();
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void renderCamelJumpBar(RenderGameOverlayEvent.Pre event) {
        if (event.getType() != RenderGameOverlayEvent.ElementType.JUMPBAR) return;
        Minecraft minecraft = Minecraft.getMinecraft();
        if (minecraft.player == null || !(minecraft.player.getRidingEntity() instanceof EntityCamel)) return;
        EntityCamel camel = (EntityCamel) minecraft.player.getRidingEntity();
        if (camel.getControllingPassenger() != minecraft.player) return;
        int width = 182;
        int left = (event.getResolution().getScaledWidth() - width) / 2;
        int top = event.getResolution().getScaledHeight() - 29;
        boolean cooling = camel.getDashCooldown() > 0;
        minecraft.getTextureManager().bindTexture(cooling ? CAMEL_JUMP_COOLDOWN : CAMEL_JUMP_BACKGROUND);
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        Gui.drawModalRectWithCustomSizedTexture(left, top, 0, 0, width, 5, width, 5);
        int filled = MathHelper.clamp(MathHelper.floor(minecraft.player.getHorseJumpPower() * width), 0, width);
        if (!cooling && filled > 0) {
            minecraft.getTextureManager().bindTexture(CAMEL_JUMP_PROGRESS);
            Gui.drawModalRectWithCustomSizedTexture(left, top, 0, 0, filled, 5, width, 5);
        }
        minecraft.getTextureManager().bindTexture(Gui.ICONS);
        event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void bindFrozenHeartIconsBeforeMantle(RenderGameOverlayEvent.Pre event) {
        if (Loader.isModLoaded("mantle")) {
            bindFrozenHeartTexture(event);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void bindFrozenHeartIcons(RenderGameOverlayEvent.Pre event) {
        if (!Loader.isModLoaded("mantle")) {
            bindFrozenHeartTexture(event);
        }
    }

    public static void bindFrozenHeartTexture(RenderGameOverlayEvent.Pre event) {
        Minecraft minecraft = Minecraft.getMinecraft();
        if (event.getType() == RenderGameOverlayEvent.ElementType.HEALTH
                && minecraft.player != null
                && FFDPowderSnowEvents.getFrozenPercent(minecraft.player) >= 1.0F
                && !minecraft.player.isPotionActive(MobEffects.POISON)
                && !minecraft.player.isPotionActive(MobEffects.WITHER)) {
            minecraft.getTextureManager().bindTexture(FROZEN_HEART_ICONS);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    public static void beginFrozenShake(RenderLivingEvent.Pre<?> event) {
        if (event.isCanceled()) {
            return;
        }
        EntityLivingBase entity = event.getEntity();
        if (FFDPowderSnowEvents.getFrozenPercent(entity) < 1.0F
                && !entity.getEntityData().getBoolean(
                        xy177.farmersfuturedelight.common.FFDGameplayEvents.DROWNED_CONVERTING_TAG)) {
            return;
        }
        float[] rotation = {entity.prevRenderYawOffset, entity.renderYawOffset};
        FROZEN_ROTATIONS.put(entity, rotation);
        float shake = (float) (Math.cos(Math.floor(entity.ticksExisted
                + event.getPartialRenderTick()) * 3.25F) * Math.PI * 0.4D);
        entity.prevRenderYawOffset += shake;
        entity.renderYawOffset += shake;
    }

    @SubscribeEvent
    public static void addHorseArmorLayer(RenderLivingEvent.Pre<?> event) {
        if (!(event.getEntity() instanceof EntityHorse)
                || !(event.getRenderer() instanceof RenderHorse)
                || HORSE_ARMOR_RENDERERS.containsKey(event.getRenderer())) {
            return;
        }
        RenderLivingBase<?> renderer = event.getRenderer();
        renderer.addLayer(new LayerLeatherHorseArmor(renderer));
        HORSE_ARMOR_RENDERERS.put(renderer, Boolean.TRUE);
    }

    @SubscribeEvent
    public static void addIronGolemCrackLayer(RenderLivingEvent.Pre<?> event) {
        if (!(event.getEntity() instanceof EntityIronGolem)
                || IRON_GOLEM_CRACK_RENDERERS.containsKey(event.getRenderer())
                || !(event.getRenderer().getMainModel() instanceof ModelIronGolem)) {
            return;
        }
        RenderLivingBase<?> renderer = event.getRenderer();
        renderer.addLayer(new LayerIronGolemCracks(renderer));
        IRON_GOLEM_CRACK_RENDERERS.put(renderer, Boolean.TRUE);
    }

    @SubscribeEvent
    public static void addWolfArmorLayer(RenderLivingEvent.Pre<?> event) {
        if (event.getEntity().getClass() != net.minecraft.entity.passive.EntityWolf.class
                || !(event.getRenderer().getMainModel() instanceof xy177.farmersfuturedelight.client.model.ModelModernAdultWolf)
                || WOLF_ARMOR_RENDERERS.containsKey(event.getRenderer())) return;
        event.getRenderer().addLayer(new LayerWolfArmor());
        WOLF_ARMOR_RENDERERS.put(event.getRenderer(), Boolean.TRUE);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void endFrozenShake(RenderLivingEvent.Post<?> event) {
        float[] rotation = FROZEN_ROTATIONS.remove(event.getEntity());
        if (rotation != null) {
            event.getEntity().prevRenderYawOffset = rotation[0];
            event.getEntity().renderYawOffset = rotation[1];
        }
    }

    @SubscribeEvent
    public static void addIllagerHeadLayer(RenderLivingEvent.Pre<?> event) {
        Class<?> entityClass = event.getEntity().getClass();
        if (entityClass != net.minecraft.entity.monster.EntityEvoker.class
                && entityClass != net.minecraft.entity.monster.EntityVindicator.class
                && entityClass != net.minecraft.entity.monster.EntityIllusionIllager.class) return;
        RenderLivingBase<?> renderer = event.getRenderer();
        if (!(renderer.getMainModel() instanceof net.minecraft.client.model.ModelIllager)
                || ILLAGER_HEAD_RENDERERS.containsKey(renderer)) return;
        Class<?> rendererClass = renderer.getClass();
        if (rendererClass != net.minecraft.client.renderer.entity.RenderEvoker.class
                && rendererClass != net.minecraft.client.renderer.entity.RenderVindicator.class
                && rendererClass != net.minecraft.client.renderer.entity.RenderIllusionIllager.class) return;
        renderer.addLayer(new net.minecraft.client.renderer.entity.layers.LayerCustomHead(
                ((net.minecraft.client.model.ModelIllager) renderer.getMainModel()).head));
        ILLAGER_HEAD_RENDERERS.put(renderer, Boolean.TRUE);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void updateVerticalBiomeDebug(RenderGameOverlayEvent.Text event) {
        Minecraft minecraft = Minecraft.getMinecraft();
        if (!minecraft.gameSettings.showDebugInfo || minecraft.world == null
                || minecraft.player == null || minecraft.isReducedDebug()) return;
        Entity camera = minecraft.getRenderViewEntity();
        if (camera == null) return;
        BlockPos pos = new BlockPos(camera.posX, camera.getEntityBoundingBox().minY, camera.posZ);
        if (!minecraft.world.isBlockLoaded(pos)) return;
        FFDVerticalBiome vertical = FFDVerticalBiomeManager.getBiome(minecraft.world, pos);
        if (vertical == FFDVerticalBiome.NONE && minecraft.world.provider.getDimension() == -1) {
            vertical = NetherApiCompat.verticalBiome(minecraft.world, pos);
            if (vertical == FFDVerticalBiome.NETHER_WASTES) return;
        }
        if (vertical == FFDVerticalBiome.NONE) return;

        List<String> lines = event.getLeft();
        String verticalId = vertical.registryName().toString();
        String verticalName = I18n.format(vertical.definition().getTranslationKey());
        String line = I18n.format("debug.farmers_future_delight.biome",
                verticalName, verticalId);
        int biomeLine = findBiomeLine(lines);
        if (biomeLine >= 0) {
            lines.set(biomeLine, line);
        } else {
            lines.add(line);
            biomeLine = lines.size() - 1;
        }

        if (vertical.isCave()) {
            Biome surface = minecraft.world.getBiome(pos);
            ResourceLocation surfaceId = surface.getRegistryName();
            String surfaceName = surface.getBiomeName();
            lines.add(biomeLine + 1,
                    I18n.format("debug.farmers_future_delight.biome_2d", surfaceName,
                            surfaceId == null ? "unknown" : surfaceId.toString()));
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void renderPowderSnowFogColor(EntityViewRenderEvent.FogColors event) {
        if (event.getState().getBlock() != FFDBlocks.POWDER_SNOW) {
            return;
        }
        event.setRed(0x9F / 255.0F);
        event.setGreen(0xBB / 255.0F);
        event.setBlue(0xCC / 255.0F);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void renderPowderSnowFog(EntityViewRenderEvent.RenderFogEvent event) {
        if (event.getState().getBlock() != FFDBlocks.POWDER_SNOW) {
            return;
        }
        boolean spectator = event.getEntity() instanceof net.minecraft.entity.player.EntityPlayer
                && ((net.minecraft.entity.player.EntityPlayer) event.getEntity()).isSpectator();
        GlStateManager.setFog(GlStateManager.FogMode.LINEAR);
        GlStateManager.setFogStart(spectator ? -8.0F : 0.0F);
        GlStateManager.setFogEnd(spectator ? event.getFarPlaneDistance() * 0.5F : 2.0F);
    }

    public static boolean isUsingSpyglass() {
        Minecraft minecraft = Minecraft.getMinecraft();
        if (minecraft.player == null || !minecraft.player.isHandActive()) {
            return false;
        }
        ItemStack active = minecraft.player.getActiveItemStack();
        return !active.isEmpty() && active.getItem() == FFDItems.SPYGLASS;
    }

    public static int findBiomeLine(java.util.List<String> lines) {
        for (int index = 0; index < lines.size(); index++) {
            String line = lines.get(index);
            if (line != null && line.startsWith("Biome: ")) {
                return index;
            }
        }
        return -1;
    }

    public static int waterColor(net.minecraft.block.state.IBlockState state, IBlockAccess world,
                                  BlockPos pos, int tintIndex) {
        if (tintIndex != WaterloggedPlantBakedModel.FLUID_TINT_INDEX
                || world == null || pos == null) {
            return 0xFFFFFF;
        }
        Fluid fluid = WaterloggedBlockApi.getContainedFluid(world, pos);
        if (fluid != null && fluid != FluidRegistry.WATER) {
            int color = world instanceof net.minecraft.world.World
                    ? fluid.getColor((net.minecraft.world.World) world, pos)
                    : fluid.getColor(new FluidStack(fluid, Fluid.BUCKET_VOLUME));
            return color & 0xFFFFFF;
        }
        return ModernWaterRendering.getWaterColor(world, pos);
    }

    public static ResourceLocation id(String path) {
        return new ResourceLocation(FarmerFutureDelight.MODID, path);
    }
}
