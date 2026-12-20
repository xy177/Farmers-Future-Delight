package xy177.farmersfuturedelight.client;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiListWorldSelectionEntry;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.gui.GuiVideoSettings;
import net.minecraft.client.gui.GuiWorldSelection;
import net.minecraft.client.gui.GuiYesNo;
import net.minecraft.client.gui.recipebook.GuiRecipeBook;
import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.model.ModelShield;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderGlobal;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.RenderItem;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.IBakedModel;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.client.resources.I18n;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.inventory.ClickType;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.IRecipe;
import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumHandSide;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.world.storage.WorldSummary;
import net.minecraftforge.client.GuiIngameForge;
import net.minecraftforge.client.event.DrawBlockHighlightEvent;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.client.event.ModelBakeEvent;
import net.minecraftforge.client.event.MouseEvent;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.client.event.RenderTooltipEvent;
import net.minecraftforge.client.model.BakedModelWrapper;
import net.minecraftforge.common.config.Configuration;
import xy177.farmersfuturedelight.common.FFDConfig;
import xy177.farmersfuturedelight.common.FFDConfiguration;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.InputEvent;
import net.minecraftforge.fml.relauncher.Side;
import org.apache.logging.log4j.LogManager;
import org.lwjgl.input.Keyboard;
import org.lwjgl.opengl.Display;
import org.lwjgl.opengl.GL11;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.item.ItemStrawBed;
import xy177.farmersfuturedelight.common.registry.FFDSounds;

@Mod.EventBusSubscriber(value = Side.CLIENT, modid = FarmerFutureDelight.MODID)
public final class FFDBraveryClient {
    private static final String TEXT = "ffd.options.bravery.";
    private static final int OPTIONS_BUTTON = 61102;
    private static final long MINUTE = 60_000_000_000L;
    private static final ResourceLocation GLINT = new ResourceLocation("textures/misc/enchanted_item_glint.png");
    private static final ResourceLocation AIR = new ResourceLocation(FarmerFutureDelight.MODID, "textures/gui/hud/air.png");
    private static final ResourceLocation AIR_EMPTY = new ResourceLocation(FarmerFutureDelight.MODID,
            "textures/gui/hud/air_empty.png");
    private static final ResourceLocation AIR_BURSTING = new ResourceLocation(FarmerFutureDelight.MODID,
            "textures/gui/hud/air_bursting.png");
    private static long lastInput = System.nanoTime();
    private static Configuration options;
    private static boolean showSplash;
    private static boolean outline;
    private static boolean highContrast;
    private static boolean idleLimit;
    private static boolean showBraveryOptions;
    private static EntityPlayer dropPlayer;
    private static int dropTime;
    private static int dropCharge;
    private static GuiRecipeBook recipeBook;
    private static IRecipe lastRecipe;
    private static final Random AIR_JITTER = new Random();
    private static EntityPlayer airPlayer;
    private static int lastPoppedBubble;

    private FFDBraveryClient() {
    }

    public static void loadOptions() {
        if (options != null) return;
        options = FFDConfig.configuration();
        if (options == null) return;
        showSplash = options.get(FFDConfiguration.CLIENT, "showSplash", true).getBoolean();
        outline = options.get(FFDConfiguration.CLIENT, "visibleBlockOutline", false).getBoolean();
        highContrast = options.get(FFDConfiguration.CLIENT, "highContrastTooltips", false).getBoolean();
        idleLimit = options.get(FFDConfiguration.CLIENT, "limitWhileIdle", true).getBoolean();
        showBraveryOptions = options.get(FFDConfiguration.CLIENT, "showBraveryOptions", false,
                "在图形设置中显示勇气之袋选项 / Show Bravery Options in Video Settings").getBoolean();
        if (options.hasChanged()) options.save();
    }

    public static String splash(String text) {
        loadOptions();
        return showSplash ? text : "";
    }

    public static boolean highContrast() {
        loadOptions();
        return highContrast;
    }

    public static int limitFramerate(int configured) {
        if (!Display.isCreated()) return configured;
        loadOptions();
        if (!Display.isVisible()) return Math.min(configured, 10);
        if (!idleLimit) return configured;
        long elapsed = System.nanoTime() - lastInput;
        if (elapsed >= 10 * MINUTE) return Math.min(configured, 10);
        return elapsed >= MINUTE ? Math.min(configured, 30) : configured;
    }

    @SubscribeEvent
    public static void keyboard(InputEvent.KeyInputEvent event) { lastInput = System.nanoTime(); }

    @SubscribeEvent
    public static void mouse(MouseEvent event) { lastInput = System.nanoTime(); }

    @SubscribeEvent
    public static void guiKeyboard(GuiScreenEvent.KeyboardInputEvent.Pre event) { lastInput = System.nanoTime(); }

    @SubscribeEvent
    public static void guiMouse(GuiScreenEvent.MouseInputEvent.Pre event) { lastInput = System.nanoTime(); }

    @SubscribeEvent
    public static void videoOptions(GuiScreenEvent.InitGuiEvent.Post event) {
        if (!(event.getGui() instanceof GuiVideoSettings)) return;
        loadOptions();
        if (!showBraveryOptions) return;
        int middle = event.getGui().width / 2;
        for (GuiButton button : event.getButtonList()) {
            if (button.id != 200) continue;
            button.x = middle + 2;
            button.setWidth(96);
            event.getButtonList().add(new GuiButton(OPTIONS_BUTTON, middle - 98, button.y, 96, button.height,
                    I18n.format(TEXT + "button")));
            return;
        }
    }

    @SubscribeEvent
    public static void openOptions(GuiScreenEvent.ActionPerformedEvent.Pre event) {
        if (!(event.getGui() instanceof GuiVideoSettings) || event.getButton().id != OPTIONS_BUTTON) return;
        event.setCanceled(true);
        Minecraft.getMinecraft().displayGuiScreen(new DisplayOptions(event.getGui()));
    }

    @SubscribeEvent
    public static void tooltip(RenderTooltipEvent.Color event) {
        if (!highContrast()) return;
        event.setBackground(0xFF101314);
        event.setBorderStart(0xFFDBEDE4);
        event.setBorderEnd(0xFF9CB5A9);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void blockOutline(DrawBlockHighlightEvent event) {
        loadOptions();
        RayTraceResult target = event.getTarget();
        if (!outline || target == null || target.typeOfHit != RayTraceResult.Type.BLOCK) return;
        EntityPlayer player = event.getPlayer();
        BlockPos pos = target.getBlockPos();
        IBlockState state = player.world.getBlockState(pos);
        if (state.getMaterial() == Material.AIR || !player.world.getWorldBorder().contains(pos)) return;
        float time = event.getPartialTicks();
        AxisAlignedBB box = state.getSelectedBoundingBox(player.world, pos).grow(0.002D).offset(
                -interpolate(player.lastTickPosX, player.posX, time), -interpolate(player.lastTickPosY, player.posY, time),
                -interpolate(player.lastTickPosZ, player.posZ, time));
        GlStateManager.disableTexture2D();
        GlStateManager.depthMask(false);
        GlStateManager.glLineWidth(5.0F);
        RenderGlobal.drawSelectionBoundingBox(box, 0.03F, 0.03F, 0.03F, 1.0F);
        GlStateManager.glLineWidth(2.0F);
        RenderGlobal.drawSelectionBoundingBox(box, 0.96F, 0.94F, 0.77F, 1.0F);
        GlStateManager.glLineWidth(1.0F);
        GlStateManager.depthMask(true);
        GlStateManager.enableTexture2D();
        event.setCanceled(true);
    }

    public static double interpolate(double from, double to, float fraction) {
        return from + (to - from) * fraction;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void breath(RenderGameOverlayEvent.Pre event) {
        if (event.getType() != RenderGameOverlayEvent.ElementType.AIR) return;
        Minecraft minecraft = Minecraft.getMinecraft();
        Entity view = minecraft.getRenderViewEntity();
        if (!(view instanceof EntityPlayer)) return;
        EntityPlayer player = (EntityPlayer) view;
        boolean underwater = player.isInsideOfMaterial(Material.WATER);
        if (airPlayer != player || !underwater) {
            airPlayer = player;
            lastPoppedBubble = 0;
        }
        int air = MathHelper.clamp(player.getAir(), 0, 300);
        if (!underwater && air == 300) return;
        event.setCanceled(true);

        int intact = MathHelper.ceil((air - 2) / 30.0F);
        int full = MathHelper.ceil(air / 30.0F);
        int emptyDelay = underwater && air > 0 ? 1 : 0;
        int emptyStart = MathHelper.ceil((air + emptyDelay) / 30.0F);
        int emptyCount = 10 - emptyStart;
        int hudTick = minecraft.ingameGUI.getUpdateCounter();
        boolean shake = emptyCount == 10 && hudTick % 2 == 0;
        if (shake) AIR_JITTER.setSeed(hudTick * 312871);

        int right = event.getResolution().getScaledWidth() / 2 + 82;
        int top = event.getResolution().getScaledHeight() - GuiIngameForge.right_height;
        GlStateManager.enableBlend();
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        ResourceLocation bound = null;
        for (int bubble = 1; bubble <= 10; bubble++) {
            ResourceLocation sprite;
            int y = top;
            if (bubble <= intact) {
                sprite = AIR;
            } else if (underwater && intact != full && bubble == full) {
                sprite = AIR_BURSTING;
                if (lastPoppedBubble != bubble) {
                    float volume = 0.5F + 0.1F * Math.max(0, emptyCount - 2);
                    float pitch = 1.0F + 0.1F * Math.max(0, emptyCount - 4);
                    player.playSound(FFDSounds.AIR_BUBBLE_POP, volume, pitch);
                    lastPoppedBubble = bubble;
                }
            } else if (bubble > emptyStart) {
                sprite = AIR_EMPTY;
                if (shake) y += AIR_JITTER.nextInt(2);
            } else {
                continue;
            }
            if (sprite != bound) {
                minecraft.getTextureManager().bindTexture(sprite);
                bound = sprite;
            }
            Gui.drawModalRectWithCustomSizedTexture(right - (bubble - 1) * 8, y, 0, 0, 9, 9, 9, 9);
        }
        minecraft.getTextureManager().bindTexture(Gui.ICONS);
        GlStateManager.disableBlend();
        GuiIngameForge.right_height += 10;
    }

    public static boolean throttleCreativeDrop(Slot slot, int slotId, int button, ClickType type) {
        EntityPlayer player = Minecraft.getMinecraft().player;
        if (player == null || !player.capabilities.isCreativeMode) return false;
        boolean throwSlot = type == ClickType.THROW && slot != null && slot.getHasStack() && slot.canTakeStack(player);
        boolean throwCursor = slot == null && slotId == -999 && (type == ClickType.PICKUP || type == ClickType.THROW)
                && (button == 0 || button == 1) && !player.inventory.getItemStack().isEmpty();
        if (!throwSlot && !throwCursor) return false;
        int tick = player.ticksExisted;
        if (dropPlayer != player || tick < dropTime) dropCharge = 0;
        else dropCharge = Math.max(0, dropCharge - (tick - dropTime));
        dropPlayer = player;
        dropTime = tick;
        if (dropCharge >= 200) return true;
        dropCharge += 20;
        return false;
    }

    public static void rememberRecipe(GuiRecipeBook book, IRecipe recipe) {
        if (recipe == null) return;
        recipeBook = book;
        lastRecipe = recipe;
    }

    public static boolean repeatRecipe(GuiRecipeBook book, GuiTextField search, int key) {
        Minecraft mc = Minecraft.getMinecraft();
        if (key != Keyboard.KEY_SPACE && key != Keyboard.KEY_RETURN && key != Keyboard.KEY_NUMPADENTER) return false;
        if ((search != null && search.isFocused()) || !book.isVisible() || book != recipeBook || lastRecipe == null || mc.player == null
                || mc.player.isSpectator()) return false;
        mc.playerController.func_194338_a(mc.player.openContainer.windowId, lastRecipe,
                GuiScreen.isShiftKeyDown(), mc.player);
        return true;
    }

    public static void poseShield(ModelBiped model, Entity entity) {
        if (!(entity instanceof EntityPlayer)) return;
        EntityPlayer player = (EntityPlayer) entity;
        ItemStack active = player.getActiveItemStack();
        if (!player.isHandActive() || active.isEmpty() || !active.getItem().isShield(active, player)) return;
        boolean right = (player.getPrimaryHand() == EnumHandSide.RIGHT) == (player.getActiveHand() == EnumHand.MAIN_HAND);
        ModelRenderer arm = right ? model.bipedRightArm : model.bipedLeftArm;
        arm.rotateAngleX = -0.94F + MathHelper.clamp(model.bipedHead.rotateAngleX, -1.40F, 0.44F);
        arm.rotateAngleY = (right ? -0.52F : 0.52F) + MathHelper.clamp(model.bipedHead.rotateAngleY, -0.62F, 0.62F);
    }

    public static void renderGuiItem(RenderItem renderer, ItemStack stack, IBakedModel model) {
        if (!(stack.getItem() instanceof ItemStrawBed) || !model.isGui3d()) {
            BundleClientEvents.renderBundleGuiModel(renderer, stack, model);
            return;
        }

        boolean depthEnabled = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        boolean cullEnabled = GL11.glIsEnabled(GL11.GL_CULL_FACE);
        GL11.glPushAttrib(GL11.GL_LIGHTING_BIT);
        try {
            GlStateManager.enableDepth();
            GlStateManager.enableCull();
            GlStateManager.pushMatrix();
            GlStateManager.loadIdentity();
            GlStateManager.glLight(GL11.GL_LIGHT0, GL11.GL_POSITION,
                    RenderHelper.setColorBuffer(-0.9334393F, -0.2626947F, -0.24430015F, 0.0F));
            GlStateManager.glLight(GL11.GL_LIGHT1, GL11.GL_POSITION,
                    RenderHelper.setColorBuffer(-0.1035714F, -0.97660685F, 0.18844642F, 0.0F));
            GlStateManager.popMatrix();
            renderer.renderItem(stack, model);
        } finally {
            GL11.glPopAttrib();
            if (!cullEnabled) GlStateManager.disableCull();
            if (!depthEnabled) GlStateManager.disableDepth();
        }
    }

    public static void renderShield(ModelShield model, ItemStack stack) {
        model.render();
        if (!stack.hasEffect()) return;
        Minecraft client = Minecraft.getMinecraft();
        GlStateManager.enableBlend();
        GlStateManager.depthMask(false);
        GlStateManager.depthFunc(514);
        GlStateManager.disableLighting();
        GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_COLOR, GlStateManager.DestFactor.ONE);
        client.getTextureManager().bindTexture(GLINT);
        GlStateManager.color(0.27F, 0.15F, 0.38F, 1.0F);
        GlStateManager.matrixMode(5890);
        GlStateManager.pushMatrix();
        GlStateManager.scale(0.55F, 0.55F, 1.0F);
        GlStateManager.translate(0.0F, (Minecraft.getSystemTime() % 4500L) / 4500.0F, 0.0F);
        GlStateManager.rotate(22.0F, 0.0F, 0.0F, 1.0F);
        GlStateManager.matrixMode(5888);
        model.render();
        GlStateManager.matrixMode(5890);
        GlStateManager.popMatrix();
        GlStateManager.matrixMode(5888);
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
        GlStateManager.disableBlend();
        GlStateManager.enableLighting();
        GlStateManager.depthFunc(515);
        GlStateManager.depthMask(true);
    }

    @SubscribeEvent
    public static void bakeSpawner(ModelBakeEvent event) {
        for (String variant : new String[]{"normal", "inventory"}) {
            ModelResourceLocation location = new ModelResourceLocation(Blocks.MOB_SPAWNER.getRegistryName(), variant);
            IBakedModel model = event.getModelRegistry().getObject(location);
            if (model != null && model != event.getModelManager().getMissingModel()) {
                event.getModelRegistry().putObject(location, new SpawnerCage(model));
            }
        }
    }

    public static boolean openRecovery(GuiListWorldSelectionEntry entry, WorldSummary summary, GuiWorldSelection parent) {
        Minecraft mc = Minecraft.getMinecraft();
        Path main = mc.getSaveLoader().getFile(summary.getFileName(), "level.dat").toPath();
        Path backup = main.resolveSibling("level.dat_old");
        if (validSave(main) || !validSave(backup)) return false;
        mc.displayGuiScreen(new GuiYesNo((confirm, id) -> {
            if (!confirm) {
                mc.displayGuiScreen(parent);
                return;
            }
            try {
                restoreSave(main, backup);
                entry.joinWorld();
            } catch (IOException ex) {
                LogManager.getLogger("FFD").error("Could not restore {}", main, ex);
                mc.displayGuiScreen(new GuiYesNo((closed, ignored) -> mc.displayGuiScreen(parent),
                        I18n.format(TEXT + "recovery_failed"), summary.getDisplayName(),
                        I18n.format("gui.done"), I18n.format("gui.back"), 0));
            }
        }, I18n.format(TEXT + "recovery_title"), I18n.format(TEXT + "recovery_message", summary.getDisplayName()),
                I18n.format(TEXT + "recover"), I18n.format("gui.cancel"), 0));
        return true;
    }

    public static boolean validSave(Path file) {
        if (!Files.isRegularFile(file)) return false;
        try (InputStream in = Files.newInputStream(file)) {
            return CompressedStreamTools.readCompressed(in).hasKey("Data", 10);
        } catch (IOException ex) {
            return false;
        }
    }

    public static void restoreSave(Path main, Path backup) throws IOException {
        if (validSave(main)) return;
        if (!validSave(backup)) throw new IOException("Unreadable world backup " + backup);
        Path staged = Files.createTempFile(main.getParent(), "level-recovery-", ".dat");
        try {
            Files.copy(backup, staged, StandardCopyOption.REPLACE_EXISTING);
            if (!validSave(staged)) throw new IOException("Unreadable staged world data " + staged);
            if (Files.exists(main)) {
                Path damaged = Files.createTempFile(main.getParent(), "level-damaged-", ".dat");
                Files.copy(main, damaged, StandardCopyOption.REPLACE_EXISTING);
            }
            Files.move(staged, main, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(staged);
        }
    }

    private static final class SpawnerCage extends BakedModelWrapper<IBakedModel> {
        SpawnerCage(IBakedModel original) { super(original); }

        @Override
        public List<BakedQuad> getQuads(IBlockState state, EnumFacing side, long seed) {
            List<BakedQuad> faces = originalModel.getQuads(state, side, seed);
            if (faces.isEmpty()) return faces;
            List<BakedQuad> result = new ArrayList<>(faces.size() * 2);
            result.addAll(faces);
            for (BakedQuad face : faces) {
                int[] source = face.getVertexData();
                int[] reversed = new int[source.length];
                int stride = source.length / 4;
                for (int vertex = 0; vertex < 4; vertex++) {
                    System.arraycopy(source, vertex * stride, reversed, (3 - vertex) * stride, stride);
                }
                result.add(new BakedQuad(reversed, face.getTintIndex(), face.getFace().getOpposite(), face.getSprite(),
                        face.shouldApplyDiffuseLighting(), face.getFormat()));
            }
            return result;
        }
    }

    private static final class DisplayOptions extends GuiScreen {
        private final GuiScreen parent;

        DisplayOptions(GuiScreen parent) { this.parent = parent; }

        @Override
        public void initGui() {
            loadOptions();
            buttonList.clear();
            String[] labels = {label("splash", showSplash), label("outline", outline), label("contrast", highContrast),
                    I18n.format(TEXT + "fps", I18n.format(TEXT + (idleLimit ? "afk" : "minimized")))};
            for (int index = 0; index < labels.length; index++) {
                buttonList.add(new GuiButton(index, width / 2 - 103, 30 + index * 22, 206, 20, labels[index]));
            }
            buttonList.add(new GuiButton(200, width / 2 - 103, height - 27, 206, 20, I18n.format("gui.done")));
        }

        public String label(String key, boolean on) {
            return I18n.format(TEXT + key, I18n.format(on ? "options.on" : "options.off"));
        }

        @Override
        protected void actionPerformed(GuiButton button) {
            switch (button.id) {
                case 0: options.get(FFDConfiguration.CLIENT, "showSplash", true).set(showSplash = !showSplash); break;
                case 1: options.get(FFDConfiguration.CLIENT, "visibleBlockOutline", false).set(outline = !outline); break;
                case 2: options.get(FFDConfiguration.CLIENT, "highContrastTooltips", false).set(highContrast = !highContrast); break;
                case 3: options.get(FFDConfiguration.CLIENT, "limitWhileIdle", true).set(idleLimit = !idleLimit); break;
                default: mc.displayGuiScreen(parent); return;
            }
            options.save();
            initGui();
        }

        @Override
        protected void keyTyped(char character, int key) throws IOException {
            if (key == Keyboard.KEY_ESCAPE) mc.displayGuiScreen(parent);
            else super.keyTyped(character, key);
        }

        @Override
        public void drawScreen(int mouseX, int mouseY, float partialTicks) {
            drawDefaultBackground();
            drawCenteredString(fontRenderer, I18n.format(TEXT + "button"), width / 2, 10, 0xFFFFFF);
            super.drawScreen(mouseX, mouseY, partialTicks);
        }
    }
}
