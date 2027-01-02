package xy177.farmersfuturedelight.core;

import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import net.minecraft.launchwrapper.IClassTransformer;
import net.minecraftforge.fml.common.asm.transformers.deobf.FMLDeobfuscatingRemapper;
import net.minecraftforge.fml.relauncher.FMLLaunchHandler;
import net.minecraftforge.fml.relauncher.Side;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.FieldNode;
import org.objectweb.asm.tree.FrameNode;
import org.objectweb.asm.tree.IincInsnNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.IntInsnNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.LabelNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.LineNumberNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.TableSwitchInsnNode;
import org.objectweb.asm.tree.TryCatchBlockNode;
import org.objectweb.asm.tree.TypeInsnNode;
import org.objectweb.asm.tree.VarInsnNode;
import xy177.farmersfuturedelight.common.FFDConfig;
import xy177.farmersfuturedelight.common.FFDLodestoneCompass;
import xy177.farmersfuturedelight.common.registry.FFDRawOreDropHooks;
import xy177.farmersfuturedelight.common.worldgen.FFDMineshaftHooks;

import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class FFDHeightTransformer implements IClassTransformer {
    private static final Logger LOGGER = LogManager.getLogger("FFD Height Core");
    private static final String HOOKS = Type.getInternalName(FFDHeightHooks.class);
    private static final String GAMEPLAY_HOOKS = Type.getInternalName(FFDGameplayHooks.class);
    private static final String TRAILS_RULES = "xy177/farmersfuturedelight/core/FFDTrailsRules";
    private static final String TRAPDOOR_POWER = "xy177/farmersfuturedelight/common/FFDTrapdoorPower";
    private static final String FIREWORK_HOOKS =
            "xy177/farmersfuturedelight/core/FFDFireworkHooks";
    private static final String CROSSBOW_ARROW_HOOKS =
            "xy177/farmersfuturedelight/core/FFDCrossbowArrowHooks";
    private static final String SQUID_AGE_HOOKS =
            "xy177/farmersfuturedelight/core/FFDSquidAgeHooks";
    private static final String SQUID_BEHAVIOR_HOOKS =
            "xy177/farmersfuturedelight/core/FFDSquidBehaviorHooks";
    private static final String CLIENT_HOOKS = Type.getInternalName(FFDClientHeightHooks.class);
    private static final String CLIENT_SWIMMING_HOOKS =
            "xy177/farmersfuturedelight/client/FFDClientSwimmingHooks";
    private static final String MO_BENDS_COMPAT =
            "xy177/farmersfuturedelight/client/FFDMoBendsCompat";
    private static final String CLIENT_OPTIONS =
            "xy177/farmersfuturedelight/client/FFDClientOptions";
    private static final String CLIENT_BUBBLE_COLUMN_HOOKS =
            "xy177/farmersfuturedelight/client/FFDClientBubbleColumnHooks";
    private static final String COMPOSTER_HOOKS =
            "xy177/farmersfuturedelight/client/FFDComposterClientHooks";
    private static final String PULSAR_HOOKS = Type.getInternalName(FFDPulsarHooks.class);
    private static final String MINESHAFT_HOOKS = Type.getInternalName(FFDMineshaftHooks.class);
    private static final String WEATHER2_HOOKS = Type.getInternalName(FFDWeather2CompatHooks.class);
    private static final String RAW_ORE_DROP_HOOKS = Type.getInternalName(FFDRawOreDropHooks.class);
    private static final String VIEW_FRUSTUM_ACCESS = Type.getInternalName(FFDViewFrustumAccess.class);
    private static final String RENDER_GLOBAL_ACCESS = Type.getInternalName(FFDRenderGlobalAccess.class);
    private static final String CONFIG = Type.getInternalName(FFDConfig.class);
    private static final String STORAGE = "net/minecraft/world/chunk/storage/ExtendedBlockStorage";
    private static final String CAVE_BIOMES_EXTENDED_WORLD_TYPE =
            "net/celestiald/cavebiomes/api/IExtendedHeightWorldType";
    private static final boolean CAVE_BIOMES_HEIGHT_CORE = FFDCoreCompat.isCaveBiomesApiPresent();
    private static final boolean DEPTHS_UPDATE_HEIGHT_CORE =
            FFDCoreCompat.isDepthsUpdateHeightCorePresent();
    private static final boolean CAVES_NOT_CLIFFS = FFDCoreCompat.isCavesNotCliffsPresent();

    private static final Set<String> WORLD_CLASS = names("net.minecraft.world.World");
    private static final Set<String> DYNAMIC_LIGHTS_CLASS = names(
            "atomicstryker.dynamiclights.client.DynamicLights");
    private static final Set<String> COMMAND_BASE_CLASS = names("net.minecraft.command.CommandBase");
    private static final Set<String> HEIGHT_BOUNDED_COMMAND_CLASSES = names(
            "net.minecraft.command.CommandFill",
            "net.minecraft.command.CommandClone",
            "net.minecraft.command.CommandCompare");
    private static final Set<String> WORLD_PROVIDER_CLASS = names("net.minecraft.world.WorldProvider");
    private static final Set<String> WORLD_SERVER_CLASS = names("net.minecraft.world.WorldServer");
    private static final Set<String> WORLD_ENTITY_SPAWNER_CLASS = names("net.minecraft.world.WorldEntitySpawner");
    private static final Set<String> BLOCK_CLASS = names("net.minecraft.block.Block");
    private static final Set<String> BLOCK_FENCE_CLASS = names("net.minecraft.block.BlockFence");
    private static final Set<String> ITEM_BLOCK_CLASS = names("net.minecraft.item.ItemBlock");
    private static final Set<String> BLOCK_STATE_CONTAINER_CLASS = names(
            "net.minecraft.block.state.BlockStateContainer");
    private static final Set<String> STATE_MAPPER_BASE_CLASS = names(
            "net.minecraft.client.renderer.block.statemap.StateMapperBase");
    private static final Set<String> BLOCK_PISTON_BASE_CLASS = names("net.minecraft.block.BlockPistonBase");
    private static final Set<String> BLOCK_PISTON_STRUCTURE_HELPER_CLASS = names(
            "net.minecraft.block.state.BlockPistonStructureHelper");
    private static final Set<String> TILE_ENTITY_PISTON_CLASS = names(
            "net.minecraft.tileentity.TileEntityPiston");
    private static final Set<String> BLOCK_FALLING_CLASS = names("net.minecraft.block.BlockFalling");
    private static final Set<String> BLOCK_DRAGON_EGG_CLASS = names("net.minecraft.block.BlockDragonEgg");
    private static final Set<String> BLOCK_PORTAL_CLASS = names("net.minecraft.block.BlockPortal");
    private static final Set<String> BLOCK_PORTAL_SIZE_CLASS = names("net.minecraft.block.BlockPortal$Size");
    private static final Set<String> BLOCK_MUSHROOM_CLASS = names("net.minecraft.block.BlockMushroom");
    private static final Set<String> BLOCK_LILY_PAD_CLASS = names("net.minecraft.block.BlockLilyPad");
    private static final Set<String> BLOCK_SNOW_CLASS = names("net.minecraft.block.BlockSnow");
    private static final Set<String> BLOCK_GRASS_CLASS = names("net.minecraft.block.BlockGrass");
    private static final Set<String> BLOCK_FARMLAND_CLASS = names("net.minecraft.block.BlockFarmland");
    private static final Set<String> SNOWY_GROUND_CLASS = names(
            "net.minecraft.block.BlockDirt", "net.minecraft.block.BlockMycelium");
    private static final Set<String> ITEM_DYE_CLASS = names("net.minecraft.item.ItemDye");
    private static final Set<String> ITEM_SEEDS_CLASS = names(
            "net.minecraft.item.ItemSeeds", "net.minecraft.item.ItemSeedFood");
    private static final Set<String> BLOCK_LIQUID_CLASS = names("net.minecraft.block.BlockLiquid");
    private static final Set<String> BLOCK_DYNAMIC_LIQUID_CLASS = names(
            "net.minecraft.block.BlockDynamicLiquid");
    private static final Set<String> BLOCK_STATIC_LIQUID_CLASS = names("net.minecraft.block.BlockStaticLiquid");
    private static final Set<String> FORGE_BLOCK_FLUID_BASE_CLASS = names(
            "net.minecraftforge.fluids.BlockFluidBase");
    private static final Set<String> FORGE_BLOCK_FLUID_CLASSIC_CLASS = names(
            "net.minecraftforge.fluids.BlockFluidClassic");
    private static final Set<String> BLOCK_FLUID_RENDERER_CLASS = names(
            "net.minecraft.client.renderer.BlockFluidRenderer");
    private static final Set<String> BLOCK_RENDERER_DISPATCHER_CLASS = names(
            "net.minecraft.client.renderer.BlockRendererDispatcher");
    private static final Set<String> FLUIDLOGGED_FLUID_STATE_CLASS = names(
            "git.jbredwards.fluidlogged_api.api.util.FluidState");
    private static final Set<String> BLOCK_CHORUS_FLOWER_CLASS = names("net.minecraft.block.BlockChorusFlower");
    private static final Set<String> EXPLOSION_CLASS = names("net.minecraft.world.Explosion");
    private static final Set<String> PATH_NAVIGATE_GROUND_CLASS = names("net.minecraft.pathfinding.PathNavigateGround");
    private static final Set<String> PATH_FINDER_CLASS = names("net.minecraft.pathfinding.PathFinder");
    private static final Set<String> WALK_NODE_PROCESSOR_CLASS = names("net.minecraft.pathfinding.WalkNodeProcessor");
    private static final Set<String> ENTITY_LIVING_BASE_CLASS = names("net.minecraft.entity.EntityLivingBase");
    private static final Set<String> ENTITY_PLAYER_CLASS = names("net.minecraft.entity.player.EntityPlayer");
    private static final Set<String> ENTITY_PLAYER_SP_CLASS = names("net.minecraft.client.entity.EntityPlayerSP");
    private static final Set<String> MOVEMENT_INPUT_CLASS = names("net.minecraft.util.MovementInputFromOptions");
    private static final Set<String> GUI_NEW_CHAT_CLASS = names("net.minecraft.client.gui.GuiNewChat");
    private static final Set<String> GUI_INGAME_CLASS = names("net.minecraft.client.gui.GuiIngame");
    private static final Set<String> ACTIVE_RENDER_INFO_CLASS = names("net.minecraft.client.renderer.ActiveRenderInfo");
    private static final Set<String> ENTITY_RENDERER_CLASS = names(
            "net.minecraft.client.renderer.EntityRenderer");
    private static final Set<String> TILE_RENDERER_DISPATCHER_CLASS = names(
            "net.minecraft.client.renderer.tileentity.TileEntityRendererDispatcher");
    private static final Set<String> MODEL_BIPED_CLASS = names("net.minecraft.client.model.ModelBiped");
    private static final Set<String> MODEL_ZOMBIE_CLASS = names("net.minecraft.client.model.ModelZombie");
    private static final Set<String> RENDER_PLAYER_CLASS = names("net.minecraft.client.renderer.entity.RenderPlayer");
    private static final Set<String> LAYER_HELD_ITEM_CLASS = names(
            "net.minecraft.client.renderer.entity.layers.LayerHeldItem");
    private static final Set<String> ENTITY_BAT_CLASS = names("net.minecraft.entity.passive.EntityBat");
    private static final Set<String> ENTITY_SLIME_CLASS = names("net.minecraft.entity.monster.EntitySlime");
    private static final Set<String> ENTITY_SHULKER_CLASS = names("net.minecraft.entity.monster.EntityShulker");
    private static final Set<String> ENTITY_ARROW_CLASS = names("net.minecraft.entity.projectile.EntityArrow");
    private static final Set<String> ITEM_ARROW_CLASS = names("net.minecraft.item.ItemArrow");
    private static final Set<String> ENTITY_XP_ORB_CLASS = names("net.minecraft.entity.item.EntityXPOrb");
    private static final Set<String> CHUNK_CLASS = names("net.minecraft.world.chunk.Chunk");
    private static final Set<String> EMPTY_CHUNK_CLASS = names("net.minecraft.world.chunk.EmptyChunk");
    private static final Set<String> ENTITY_CLASS = names("net.minecraft.entity.Entity");
    private static final Set<String> BOAT_CLASS = names("net.minecraft.entity.item.EntityBoat");
    private static final Set<String> RENDER_BOAT_CLASS = names(
            "net.minecraft.client.renderer.entity.RenderBoat");
    private static final Set<String> RENDER_LIVING_CLASS = names(
            "net.minecraft.client.renderer.entity.RenderLiving");
    private static final Set<String> RENDER_MOOSHROOM_CLASS = names(
            "net.minecraft.client.renderer.entity.RenderMooshroom",
            "net.minecraft.client.renderer.entity.layers.LayerMooshroomMushroom");
    private static final Set<String> MINECART_CLASS = names("net.minecraft.entity.item.EntityMinecart");
    private static final Set<String> FALLING_BLOCK_CLASS = names("net.minecraft.entity.item.EntityFallingBlock");
    private static final Set<String> REALISTIC_PHYSICS_CHUNK_CLASS = names(
            "xbigellx.realisticphysics.internal.level.chunk.RPChunk");
    private static final Set<String> REALISTIC_PHYSICS_LEVEL_CLASS = names(
            "xbigellx.realisticphysics.internal.level.RPLevel");
    private static final Set<String> REALISTIC_PHYSICS_QUEUE_CLASS = names(
            "xbigellx.realisticphysics.internal.util.PriorityChunkQueue");
    private static final Set<String> REALISTIC_PHYSICS_TASK_CLASS = names(
            "xbigellx.rbp.internal.physics.task.BlockPhysicsTask");
    private static final Set<String> REALISTIC_PHYSICS_SCHEDULER_CLASS = names(
            "xbigellx.rbp.internal.physics.BlockOperationScheduler");
    private static final Set<String> CAULDRON_CLASS = names("net.minecraft.block.BlockCauldron");
    private static final Set<String> JUKEBOX_CLASS = names("net.minecraft.block.BlockJukebox");
    private static final Set<String> COMPASS_BASE_ITEM_CLASS = names("net.minecraft.item.Item");
    private static final Set<String> BEACON_TILE_ENTITY_CLASS = names(
            "net.minecraft.tileentity.TileEntityBeacon");
    private static final Set<String> PLAYER_MP_CLASS = names("net.minecraft.entity.player.EntityPlayerMP");
    private static final Set<String> PLAYER_LIST_CLASS = names("net.minecraft.server.management.PlayerList");
    private static final Set<String> TELEPORTER_CLASS = names("net.minecraft.world.Teleporter");
    private static final Set<String> CHUNK_CACHE_CLASS = names("net.minecraft.world.ChunkCache");
    private static final Set<String> ANVIL_CLASS = names("net.minecraft.world.chunk.storage.AnvilChunkLoader");
    private static final Set<String> CHUNK_PACKET_CLASS = names("net.minecraft.network.play.server.SPacketChunkData");
    private static final Set<String> NET_HANDLER_PLAY_SERVER_CLASS = names(
            "net.minecraft.network.NetHandlerPlayServer");
    private static final Set<String> VIEW_FRUSTUM_CLASS = names("net.minecraft.client.renderer.ViewFrustum");
    private static final Set<String> RENDER_GLOBAL_CLASS = names("net.minecraft.client.renderer.RenderGlobal");
    private static final Set<String> RENDER_CHUNK_CLASS = names(
            "net.minecraft.client.renderer.chunk.RenderChunk");
    private static final Set<String> MINECRAFT_CLIENT_CLASS = names("net.minecraft.client.Minecraft");
    private static final Set<String> GUI_SCREEN_BOOK_CLASS = names(
            "net.minecraft.client.gui.GuiScreenBook");
    private static final Set<String> OPTIFINE_RENDER_CHUNK_UTILS_CLASS = names(
            "net.optifine.util.RenderChunkUtils");
    private static final Set<String> OPTIFINE_SHADER_VERTEX_BUILDER_CLASS = names(
            "net.optifine.shaders.SVertexBuilder");
    private static final Set<String> OPTIFINE_CLEAR_WATER_CLASS = names("net.optifine.ClearWater");
    private static final Set<String> HWYLA_BLOCK_HUD_CLASSES = names(
            "mcp.mobius.waila.addons.core.HUDHandlerBlocks");
    private static final Set<String> PLAYER_CHUNK_ENTRY_CLASS = names("net.minecraft.server.management.PlayerChunkMapEntry");
    private static final Set<String> PLAYER_CHUNK_MAP_CLASS = names("net.minecraft.server.management.PlayerChunkMap");
    private static final Set<String> STRONGHOLD_GENERATOR_CLASS = names("net.minecraft.world.gen.structure.MapGenStronghold");
    private static final Set<String> MULTI_BLOCK_PACKET_CLASS = names("net.minecraft.network.play.server.SPacketMultiBlockChange");
    private static final Set<String> MULTI_BLOCK_DATA_CLASS = names("net.minecraft.network.play.server.SPacketMultiBlockChange$BlockUpdateData");
    private static final Set<String> STRUCTURE_START_CLASS = names(
            "net.minecraft.world.gen.structure.StructureStart");
    private static final Set<String> ANCIENT_WARFARE_BUILDER_CLASSES = names(
            "net.shadowmage.ancientwarfare.structure.template.build.StructureBuilder");
    private static final Set<String> ANCIENT_WARFARE_WORLD_STRUCTURE_GENERATOR_CLASSES = names(
            "net.shadowmage.ancientwarfare.structure.worldgen.WorldStructureGenerator");
    private static final Set<String> ANCIENT_WARFARE_SMOOTHING_MATRIX_CLASSES = names(
            "net.shadowmage.ancientwarfare.structure.template.build.validation.border.SmoothingMatrix");
    private static final Set<String> ANCIENT_WARFARE_QUARRY_CLASSES = names(
            "net.shadowmage.ancientwarfare.automation.tile.worksite.WorkSiteQuarry");
    private static final Set<String> MINER_GOLEMS_MINER_AI_CLASSES = names(
            "wolforce.minergolems.entities.ai.MinerAI_7_FindAndBreakBlock");
    private static final Set<String> ICE_AND_FIRE_WORLDGEN_EVENTS_CLASSES = names(
            "com.github.alexthe666.iceandfire.event.WorldGenEvents");
    private static final Set<String> DEEPER_DEPTHS_STRUCTURE_GENERATOR_CLASSES = names(
            "com.deeperdepths.common.world.chambers.WorldGenTrialChambers",
            "com.deeperdepths.common.world.ancient_cities.WorldGenAncientCities");
    private static final Set<String> FORGE_HOOKS_CLIENT_CLASS = names(
            "net.minecraftforge.client.ForgeHooksClient");
    private static final Set<String> OPTIMIZED_WORLD_RENDERER_CLASSES = names(
            "org.taumc.celeritas.impl.render.terrain.CeleritasWorldRenderer",
            "com.dhj.actinium.render.terrain.ActiniumWorldRenderer");
    private static final Set<String> OPTIMIZED_SECTION_MANAGER_CLASSES = names(
            "org.taumc.celeritas.impl.render.terrain.VintageRenderSectionManager",
            "com.dhj.actinium.render.terrain.VintageRenderSectionManager");
    private static final Set<String> OPTIMIZED_WORLD_SLICE_CLASSES = names(
            "org.taumc.celeritas.impl.world.WorldSlice",
            "com.dhj.actinium.world.WorldSlice");
    private static final Set<String> OPTIMIZED_CLONED_SECTION_CLASSES = names(
            "org.taumc.celeritas.impl.world.cloned.ClonedChunkSection",
            "com.dhj.actinium.world.cloned.ClonedChunkSection");
    private static final Set<String> PULSAR_WORLD_UTIL_CLASSES = names(
            "com.sumirelabs.pulsar.util.WorldUtil");
    private static final Set<String> VINTAGE_FIX_CHUNK_MIXIN_CLASSES = names(
            "org.embeddedt.vintagefix.mixin.chunk_access.ChunkMixin");
    private static final Set<String> STELLAR_CORE_WORLD_POS_MIXIN_CLASSES = names(
            "github.kasuminova.stellarcore.mixin.minecraft.world_pos_judgement.MixinWorld");
    private static final Set<String> NOTHIRIUM_WORLD_UTIL_CLASSES = names(
            "meldexun.nothirium.mc.util.WorldUtil");
    private static final Set<String> NOTHIRIUM_RENDER_CHUNK_CLASSES = names(
            "meldexun.nothirium.mc.renderer.chunk.RenderChunk");
    private static final Set<String> NOTHIRIUM_RENDER_MANAGER_CLASSES = names(
            "meldexun.nothirium.mc.renderer.ChunkRenderManager");
    private static final Set<String> NOTHIRIUM_COMPILE_TASK_CLASSES = names(
            "meldexun.nothirium.mc.renderer.chunk.RenderChunkTaskCompile");
    private static final Set<String> NOTHIRIUM_VERTICAL_DIRECTION_CLASSES = names(
            "meldexun.nothirium.util.Direction$1",
            "meldexun.nothirium.util.Direction$2");
    private static final Set<String> DISTANT_HORIZONS_CHUNK_WRAPPER_CLASSES = names(
            "com.seibel.distanthorizons.common.wrappers.chunk.ChunkWrapper");
    private static final Set<String> DISTANT_HORIZONS_LEVEL_WRAPPER_CLASSES = names(
            "com.seibel.distanthorizons.common.wrappers.world.ClientLevelWrapper",
            "com.seibel.distanthorizons.common.wrappers.world.ServerLevelWrapper");
    private static final Set<String> NETHER_API_CHUNK_GENERATOR_CLASSES = names(
            "git.jbredwards.nether_api.mod.common.world.gen.ChunkGeneratorNether");
    private static final Set<String> WEATHER2_STORM_CLASSES = names(
            "weather2.weathersystem.storm.StormObject");
    private static final Set<String> YUNG_MINESHAFT_PIECE_CLASSES = names(
            "com.yungnickyoung.minecraft.bettermineshafts.world.generator.pieces.MineshaftPiece");
    private static final Set<String> DEADLY_WORLD_CONFIG_PROPERTY_CLASSES = names(
            "fathertoast.deadlyworld.config.Config$PropertyCategory");
    private static final Set<String> DEADLY_WORLD_FEATURE_GENERATOR_CLASSES = names(
            "fathertoast.deadlyworld.featuregen.FeatureGenerator");
    private static final Set<String> DEADLY_WORLD_FLOOR_FEATURE_CLASSES = names(
            "fathertoast.deadlyworld.featuregen.WorldGenFloorFeature");
    private static final Set<String> DEADLY_WORLD_ORE_GENERATOR_CLASSES = names(
            "fathertoast.deadlyworld.oregen.OreGenerator");
    private static final Set<String> CORPSE_ENTITY_CLASSES = names(
            "de.maxhenkel.corpse.entities.EntityCorpse");
    private static final Set<String> LYCANITES_RANDOM_SPAWN_LOCATION_CLASSES = names(
            "com.lycanitesmobs.core.spawner.location.RandomSpawnLocation");
    private static final Set<String> LYCANITES_BLOCK_SPAWN_LOCATION_CLASSES = names(
            "com.lycanitesmobs.core.spawner.location.BlockSpawnLocation");
    private static final Set<String> FORGIVING_VOID_CLASSES = names(
            "net.blay09.mods.forgivingvoid.ForgivingVoid");
    private static final Set<String> UNFORGIVING_VOID_CLASSES = names(
            "the_fireplace.unforgivingvoid.UnforgivingVoid");
    private static final Set<String> TAIGA_GENERATOR_CLASSES = names(
            "com.sosnitzka.taiga.util.Generator");
    private static final Set<String> HBM_BEDROCK_ORE_CLASSES = names(
            "com.hbm.world.feature.BedrockOre");
    private static final Set<String> HBM_BEDROCK_OIL_CLASSES = names(
            "com.hbm.world.feature.BedrockOilDeposit");
    private static final Map<String, String> PULSAR_DEV_MIXIN_TARGETS = pulsarDevMixinTargets();
    private static final Map<String, String> PULSAR_DEV_METHOD_NAMES = pulsarDevMethodNames();
    private static final Map<String, String> PULSAR_DEV_FIELD_NAMES = pulsarDevFieldNames();
    private static final Map<String, String> PULSAR_DEV_CLASS_METHOD_NAMES =
            pulsarDevClassMethodNames();
    private static final Map<String, String> PULSAR_DEV_CLASS_FIELD_NAMES =
            pulsarDevClassFieldNames();
    private static final Set<String> XAERO_WRITER_CLASSES = names(
            "xaero.common.minimap.write.MinimapWriter",
            "xaero.map.MapWriter");
    private static final Set<String> XAERO_CAVE_START_CLASSES = names(
            "xaero.map.misc.CaveStartCalculator");
    private static final Set<String> XAERO_MAP_PROCESSOR_CLASSES = names(
            "xaero.map.MapProcessor");
    private static final Set<String> XAERO_WORLD_DATA_READER_CLASSES = names(
            "xaero.map.file.worldsave.WorldDataReader");
    private static final Set<String> XAERO_MAP_SAVE_LOAD_CLASSES = names(
            "xaero.map.file.MapSaveLoad");
    private static final Set<String> XAERO_MINIMAP_TILE_CLASSES = names(
            "xaero.common.minimap.region.MinimapTile");
    private static final Set<String> XAERO_MAP_TILE_CHUNK_CLASSES = names(
            "xaero.map.region.MapTileChunk");
    private static final Set<String> XAERO_MAP_BLOCK_CLASSES = names(
            "xaero.map.region.MapBlock");
    private static final Set<String> XAERO_CAVE_OPTIONS_CLASSES = names(
            "xaero.map.gui.GuiCaveModeOptions");
    private static final Set<String> VOXELMAP_MAP_CLASSES = names(
            "com.mamiyaotaru.voxelmap.Map");
    private static final Set<String> VOXELMAP_DATA_CLASSES = names(
            "com.mamiyaotaru.voxelmap.persistent.CompressibleMapData");
    private static final Set<String> VOXELMAP_WAYPOINT_GUI_CLASSES = names(
            "com.mamiyaotaru.voxelmap.gui.GuiWaypoints");
    private static final Set<String> VOXELMAP_PERSISTENT_GUI_CLASSES = names(
            "com.mamiyaotaru.voxelmap.persistent.GuiPersistentMap");
    private static final Set<String> VOXELMAP_COMMAND_CLASSES = names(
            "com.mamiyaotaru.voxelmap.util.CommandUtils");
    private static final Set<String> FFD_WORLD_TYPE_CLASS = names(
            "xy177.farmersfuturedelight.common.world.WorldTypeExtended");
    private static final Set<String> CAVE_BIOMES_OWNED_HEIGHT_CLASSES = names(
            "net.minecraft.world.World",
            "net.minecraft.command.CommandBase",
            "net.minecraft.command.CommandFill",
            "net.minecraft.command.CommandClone",
            "net.minecraft.command.CommandCompare",
            "net.minecraft.world.WorldEntitySpawner",
            "net.minecraft.world.chunk.Chunk",
            "net.minecraft.entity.Entity",
            "net.minecraft.entity.item.EntityMinecart",
            "net.minecraft.entity.item.EntityFallingBlock",
            "net.minecraft.entity.player.EntityPlayerMP",
            "net.minecraft.server.management.PlayerList",
            "net.minecraft.world.Teleporter",
            "net.minecraft.world.ChunkCache",
            "net.minecraft.world.chunk.storage.AnvilChunkLoader",
            "net.minecraft.network.play.server.SPacketChunkData",
            "net.minecraft.client.renderer.ViewFrustum",
            "net.minecraft.client.renderer.RenderGlobal",
            "net.minecraft.server.management.PlayerChunkMapEntry",
            "net.minecraft.network.play.server.SPacketMultiBlockChange",
            "net.minecraft.network.play.server.SPacketMultiBlockChange$BlockUpdateData");
    private static final Set<String> DEPTHS_UPDATE_OWNED_HEIGHT_CLASSES = names(
            "net.minecraft.world.World",
            "net.minecraft.world.WorldEntitySpawner",
            "net.minecraft.entity.Entity",
            "net.minecraft.entity.item.EntityFallingBlock",
            "net.minecraft.world.ChunkCache",
            "net.minecraft.world.chunk.storage.AnvilChunkLoader",
            "net.minecraft.network.play.server.SPacketChunkData",
            "net.minecraft.client.renderer.ViewFrustum",
            "net.minecraft.client.renderer.RenderGlobal",
            "net.minecraft.server.management.PlayerChunkMapEntry",
            "net.minecraft.network.play.server.SPacketMultiBlockChange",
            "net.minecraft.network.play.server.SPacketMultiBlockChange$BlockUpdateData");

    public static Set<String> names(String... names) {
        return new ObjectOpenHashSet<>(Arrays.asList(names));
    }

    public static Map<String, String> pulsarDevMixinTargets() {
        Map<String, String> result = new Object2ObjectOpenHashMap<>();
        result.put("com.sumirelabs.pulsar.mixin.MixinBlockFaceLight",
                "net/minecraft/block/Block");
        result.put("com.sumirelabs.pulsar.mixin.MixinBlockModelRendererLight",
                "net/minecraft/client/renderer/BlockModelRenderer");
        result.put("com.sumirelabs.pulsar.mixin.MixinBlockRenderLight",
                "net/minecraft/block/Block");
        result.put("com.sumirelabs.pulsar.mixin.MixinBlockSlabFaceLight",
                "net/minecraft/block/BlockSlab");
        result.put("com.sumirelabs.pulsar.mixin.MixinBlockStairsFaceLight",
                "net/minecraft/block/BlockStairs");
        result.put("com.sumirelabs.pulsar.mixin.MixinBlockStateImplementation",
                "net/minecraft/block/state/BlockStateContainer$StateImplementation");
        result.put("com.sumirelabs.pulsar.mixin.MixinCeleritasWorldSlice",
                "org/taumc/celeritas/impl/world/WorldSlice");
        result.put("com.sumirelabs.pulsar.mixin.MixinChunk",
                "net/minecraft/world/chunk/Chunk");
        result.put("com.sumirelabs.pulsar.mixin.MixinChunkCacheRenderLight",
                "net/minecraft/world/ChunkCache");
        result.put("com.sumirelabs.pulsar.mixin.MixinChunkSectionChanges",
                "net/minecraft/world/chunk/Chunk");
        result.put("com.sumirelabs.pulsar.mixin.MixinChunkVanillaLighting",
                "net/minecraft/world/chunk/Chunk");
        result.put("com.sumirelabs.pulsar.mixin.MixinPlayerChunkMapEntry",
                "net/minecraft/server/management/PlayerChunkMapEntry");
        result.put("com.sumirelabs.pulsar.mixin.MixinRenderJSONPaintingLight",
                "git/jbredwards/jsonpaintings/mod/client/RenderJSONPainting");
        result.put("com.sumirelabs.pulsar.mixin.MixinRenderPaintingLight",
                "net/minecraft/client/renderer/entity/RenderPainting");
        result.put("com.sumirelabs.pulsar.mixin.MixinSPacketChunkData",
                "net/minecraft/network/play/server/SPacketChunkData");
        result.put("com.sumirelabs.pulsar.mixin.MixinWorld",
                "net/minecraft/world/World");
        result.put("com.sumirelabs.pulsar.mixin.MixinWorldEntitySpawner",
                "net/minecraft/world/WorldEntitySpawner");
        result.put("com.sumirelabs.pulsar.mixin.MixinWorldRenderLight",
                "net/minecraft/world/World");
        result.put("com.sumirelabs.pulsar.mixin.MixinWorldServer",
                "net/minecraft/world/WorldServer");
        return result;
    }

    public static Map<String, String> pulsarDevMethodNames() {
        Map<String, String> result = new Object2ObjectOpenHashMap<>();
        putPulsarMethod(result, "net/minecraft/block/Block", "getPackedLightmapCoords",
                "(Lnet/minecraft/block/state/IBlockState;Lnet/minecraft/world/IBlockAccess;"
                        + "Lnet/minecraft/util/math/BlockPos;)I", "func_185484_c");
        putPulsarMethod(result, "net/minecraft/block/Block", "getAmbientOcclusionLightValue",
                "(Lnet/minecraft/block/state/IBlockState;)F", "func_185485_f");
        putPulsarMethod(result, "net/minecraft/world/chunk/Chunk", "getBlockStorageArray",
                "()[Lnet/minecraft/world/chunk/storage/ExtendedBlockStorage;", "func_76587_i");
        putPulsarMethod(result, "net/minecraft/world/chunk/Chunk", "getLightFor",
                "(Lnet/minecraft/world/EnumSkyBlock;Lnet/minecraft/util/math/BlockPos;)I",
                "func_177413_a");
        putPulsarMethod(result, "net/minecraft/world/chunk/Chunk", "onLoad", "()V",
                "func_76631_c");
        putPulsarMethod(result, "net/minecraft/world/chunk/Chunk", "onUnload", "()V",
                "func_76623_d");
        putPulsarMethod(result, "net/minecraft/world/chunk/Chunk", "read",
                "(Lnet/minecraft/network/PacketBuffer;IZ)V", "func_186033_a");
        putPulsarMethod(result, "net/minecraft/world/chunk/Chunk", "setBlockState",
                "(Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/state/IBlockState;)"
                        + "Lnet/minecraft/block/state/IBlockState;", "func_177436_a");
        putPulsarMethod(result, "net/minecraft/world/chunk/Chunk", "getTopFilledSegment", "()I",
                "func_76625_h");
        putPulsarMethod(result, "net/minecraft/world/chunk/Chunk", "getBlockState",
                "(III)Lnet/minecraft/block/state/IBlockState;", "func_186032_a");
        putPulsarMethod(result, "net/minecraft/world/chunk/Chunk", "markDirty", "()V",
                "func_76630_e");
        putPulsarMethod(result, "net/minecraft/world/chunk/Chunk", "generateSkylightMap", "()V",
                "func_76603_b");
        putPulsarMethod(result, "net/minecraft/world/chunk/Chunk", "relightBlock", "(III)V",
                "func_76615_h");
        putPulsarMethod(result, "net/minecraft/world/chunk/Chunk", "recheckGaps", "(Z)V",
                "func_150803_c");
        putPulsarMethod(result, "net/minecraft/world/chunk/Chunk", "enqueueRelightChecks", "()V",
                "func_76594_o");
        putPulsarMethod(result, "net/minecraft/world/chunk/Chunk", "checkLight", "()V",
                "func_150809_p");
        putPulsarMethod(result, "net/minecraft/world/ChunkCache", "getLightFor",
                "(Lnet/minecraft/world/EnumSkyBlock;Lnet/minecraft/util/math/BlockPos;)I",
                "func_175628_b");
        putPulsarMethod(result, "net/minecraft/world/ChunkCache", "getBlockState",
                "(Lnet/minecraft/util/math/BlockPos;)Lnet/minecraft/block/state/IBlockState;",
                "func_180495_p");
        putPulsarMethod(result, "net/minecraft/world/ChunkCache", "getLightForExt",
                "(Lnet/minecraft/world/EnumSkyBlock;Lnet/minecraft/util/math/BlockPos;)I",
                "func_175629_a");
        putPulsarMethod(result, "net/minecraft/server/management/PlayerChunkMapEntry",
                "sendToPlayers", "()Z", "func_187272_b");
        putPulsarMethod(result, "net/minecraft/client/renderer/entity/RenderPainting",
                "renderPainting", "(Lnet/minecraft/entity/item/EntityPainting;IIII)V",
                "func_77010_a");
        putPulsarMethod(result, "net/minecraft/client/renderer/BufferBuilder", "begin",
                "(ILnet/minecraft/client/renderer/vertex/VertexFormat;)V", "func_181668_a");
        putPulsarMethod(result, "net/minecraft/client/renderer/BufferBuilder", "pos",
                "(DDD)Lnet/minecraft/client/renderer/BufferBuilder;", "func_181662_b");
        putPulsarMethod(result, "net/minecraft/client/renderer/BufferBuilder", "normal",
                "(FFF)Lnet/minecraft/client/renderer/BufferBuilder;", "func_181663_c");
        putPulsarMethod(result, "net/minecraft/client/renderer/BufferBuilder", "lightmap",
                "(II)Lnet/minecraft/client/renderer/BufferBuilder;", "func_187314_a");
        putPulsarMethod(result, "net/minecraft/block/state/IBlockState", "getBlock",
                "()Lnet/minecraft/block/Block;", "func_177230_c");
        putPulsarMethod(result, "net/minecraft/block/state/IBlockState", "getValue",
                "(Lnet/minecraft/block/properties/IProperty;)Ljava/lang/Comparable;",
                "func_177229_b");
        putPulsarMethod(result, "net/minecraft/block/state/IBlockState", "getLightValue", "()I",
                "func_185906_d");
        putPulsarMethod(result, "net/minecraft/block/state/IBlockState", "useNeighborBrightness",
                "()Z", "func_185916_f");
        putPulsarMethod(result, "net/minecraft/block/state/IBlockState", "isBlockNormalCube",
                "()Z", "func_185898_k");
        putPulsarMethod(result, "net/minecraft/block/BlockSlab", "isFullCube",
                "(Lnet/minecraft/block/state/IBlockState;)Z", "func_149686_d");
        putPulsarMethod(result, "net/minecraft/util/EnumFacing", "getAxis",
                "()Lnet/minecraft/util/EnumFacing$Axis;", "func_176740_k");
        putPulsarMethod(result, "net/minecraft/util/EnumFacing", "getXOffset", "()I",
                "func_82601_c");
        putPulsarMethod(result, "net/minecraft/util/EnumFacing", "getYOffset", "()I",
                "func_96559_d");
        putPulsarMethod(result, "net/minecraft/util/EnumFacing", "getZOffset", "()I",
                "func_82599_e");
        putPulsarMethod(result, "net/minecraft/util/math/BlockPos", "getX", "()I",
                "func_177958_n");
        putPulsarMethod(result, "net/minecraft/util/math/BlockPos", "getY", "()I",
                "func_177956_o");
        putPulsarMethod(result, "net/minecraft/util/math/BlockPos", "getZ", "()I",
                "func_177952_p");
        putPulsarMethod(result, "net/minecraft/util/math/BlockPos", "offset",
                "(Lnet/minecraft/util/EnumFacing;)Lnet/minecraft/util/math/BlockPos;",
                "func_177972_a");
        putPulsarMethod(result, "net/minecraft/world/IBlockAccess", "getCombinedLight",
                "(Lnet/minecraft/util/math/BlockPos;I)I", "func_175626_b");
        putPulsarMethod(result, "net/minecraft/world/World", "markBlocksDirtyVertical",
                "(IIII)V", "func_72975_g");
        putPulsarMethod(result, "net/minecraft/world/WorldProvider", "hasSkyLight", "()Z",
                "func_191066_m");
        putPulsarMethod(result, "net/minecraft/world/chunk/Chunk", "getWorld",
                "()Lnet/minecraft/world/World;", "func_177412_p");
        putPulsarMethod(result, "net/minecraft/world/chunk/NibbleArray", "getData", "()[B",
                "func_177481_a");
        putPulsarMethod(result, "net/minecraft/world/chunk/NibbleArray", "set", "(IIII)V",
                "func_76581_a");
        putPulsarMethod(result, "net/minecraft/world/chunk/storage/ExtendedBlockStorage",
                "getBlockLight", "()Lnet/minecraft/world/chunk/NibbleArray;", "func_76661_k");
        putPulsarMethod(result, "net/minecraft/world/chunk/storage/ExtendedBlockStorage",
                "getSkyLight", "()Lnet/minecraft/world/chunk/NibbleArray;", "func_76671_l");
        putPulsarMethod(result, "net/minecraft/world/World", "checkLightFor",
                "(Lnet/minecraft/world/EnumSkyBlock;Lnet/minecraft/util/math/BlockPos;)Z",
                "func_180500_c");
        putPulsarMethod(result, "net/minecraft/world/World", "getLightFor",
                "(Lnet/minecraft/world/EnumSkyBlock;Lnet/minecraft/util/math/BlockPos;)I",
                "func_175642_b");
        putPulsarMethod(result, "net/minecraft/world/World", "getBlockState",
                "(Lnet/minecraft/util/math/BlockPos;)Lnet/minecraft/block/state/IBlockState;",
                "func_180495_p");
        putPulsarMethod(result, "net/minecraft/world/World", "getLightFromNeighborsFor",
                "(Lnet/minecraft/world/EnumSkyBlock;Lnet/minecraft/util/math/BlockPos;)I",
                "func_175705_a");
        putPulsarMethod(result, "net/minecraft/world/WorldEntitySpawner", "findChunksForSpawning",
                "(Lnet/minecraft/world/WorldServer;ZZZ)I", "func_77192_a");
        putPulsarMethod(result, "net/minecraft/world/WorldServer", "tick", "()V",
                "func_72835_b");
        return result;
    }

    public static Map<String, String> pulsarDevFieldNames() {
        Map<String, String> result = new Object2ObjectOpenHashMap<>();
        putPulsarField(result, "net/minecraft/world/chunk/Chunk", "x", "I", "field_76635_g");
        putPulsarField(result, "net/minecraft/world/chunk/Chunk", "z", "I", "field_76647_h");
        putPulsarField(result, "net/minecraft/world/chunk/Chunk", "isLightPopulated", "Z",
                "field_150814_l");
        putPulsarField(result, "net/minecraft/world/chunk/Chunk", "isTerrainPopulated", "Z",
                "field_76646_k");
        putPulsarField(result, "net/minecraft/world/chunk/Chunk", "heightMap", "[I",
                "field_76634_f");
        putPulsarField(result, "net/minecraft/world/chunk/Chunk", "precipitationHeightMap", "[I",
                "field_76638_b");
        putPulsarField(result, "net/minecraft/world/chunk/Chunk", "heightMapMinimum", "I",
                "field_82912_p");
        putPulsarField(result, "net/minecraft/world/chunk/Chunk", "world",
                "Lnet/minecraft/world/World;", "field_76637_e");
        putPulsarField(result, "net/minecraft/server/management/PlayerChunkMapEntry", "chunk",
                "Lnet/minecraft/world/chunk/Chunk;", "field_187286_f");
        putPulsarField(result, "net/minecraft/world/WorldEntitySpawner",
                "eligibleChunksForSpawning", "Ljava/util/Set;", "field_77193_b");
        putPulsarField(result, "net/minecraft/block/BlockSlab", "HALF",
                "Lnet/minecraft/block/properties/PropertyEnum;", "field_176554_a");
        putPulsarField(result, "net/minecraft/block/BlockStairs", "HALF",
                "Lnet/minecraft/block/properties/PropertyEnum;", "field_176308_b");
        putPulsarField(result, "net/minecraft/util/EnumFacing", "VALUES",
                "[Lnet/minecraft/util/EnumFacing;", "field_82609_l");
        putPulsarField(result, "net/minecraft/util/math/ChunkPos", "x", "I",
                "field_77276_a");
        putPulsarField(result, "net/minecraft/util/math/ChunkPos", "z", "I",
                "field_77275_b");
        putPulsarField(result, "net/minecraft/world/EnumSkyBlock", "defaultLightValue", "I",
                "field_77198_c");
        putPulsarField(result, "net/minecraft/world/World", "isRemote", "Z",
                "field_72995_K");
        putPulsarField(result, "net/minecraft/world/World", "provider",
                "Lnet/minecraft/world/WorldProvider;", "field_73011_w");
        putPulsarField(result, "net/minecraft/world/chunk/Chunk", "NULL_BLOCK_STORAGE",
                "Lnet/minecraft/world/chunk/storage/ExtendedBlockStorage;", "field_186036_a");
        return result;
    }

    public static Map<String, String> pulsarDevClassMethodNames() {
        Map<String, String> result = new Object2ObjectOpenHashMap<>();
        putPulsarMethod(result, "net/minecraft/block/Block", "getDefaultState",
                "()Lnet/minecraft/block/state/IBlockState;", "func_176223_P");
        putPulsarMethod(result, "net/minecraft/block/Block", "getMetaFromState",
                "(Lnet/minecraft/block/state/IBlockState;)I", "func_176201_c");
        putPulsarMethod(result, "net/minecraft/block/Block", "getStateFromMeta",
                "(I)Lnet/minecraft/block/state/IBlockState;", "func_176203_a");
        putPulsarMethod(result, "net/minecraft/block/state/IBlockState", "getBlock",
                "()Lnet/minecraft/block/Block;", "func_177230_c");
        putPulsarMethod(result, "net/minecraft/block/state/IBlockState", "getLightOpacity",
                "()I", "func_185891_c");
        putPulsarMethod(result, "net/minecraft/block/state/IBlockState", "getLightValue",
                "()I", "func_185906_d");
        putPulsarMethod(result, "net/minecraft/block/state/IBlockState", "isFullCube",
                "()Z", "func_185917_h");
        putPulsarMethod(result, "net/minecraft/client/Minecraft", "getIntegratedServer",
                "()Lnet/minecraft/server/integrated/IntegratedServer;", "func_71401_C");
        putPulsarMethod(result, "net/minecraft/client/Minecraft", "getMinecraft",
                "()Lnet/minecraft/client/Minecraft;", "func_71410_x");
        putPulsarMethod(result, "net/minecraft/client/renderer/vertex/VertexFormat", "addElement",
                "(Lnet/minecraft/client/renderer/vertex/VertexFormatElement;)"
                        + "Lnet/minecraft/client/renderer/vertex/VertexFormat;",
                "func_181721_a");
        putPulsarMethod(result, "net/minecraft/command/ICommandSender", "getEntityWorld",
                "()Lnet/minecraft/world/World;", "func_130014_f_");
        putPulsarMethod(result, "net/minecraft/command/ICommandSender", "sendMessage",
                "(Lnet/minecraft/util/text/ITextComponent;)V", "func_145747_a");
        putPulsarMethod(result, "net/minecraft/nbt/NBTTagCompound", "getByte",
                "(Ljava/lang/String;)B", "func_74771_c");
        putPulsarMethod(result, "net/minecraft/nbt/NBTTagCompound", "getByteArray",
                "(Ljava/lang/String;)[B", "func_74770_j");
        putPulsarMethod(result, "net/minecraft/nbt/NBTTagCompound", "getCompoundTag",
                "(Ljava/lang/String;)Lnet/minecraft/nbt/NBTTagCompound;", "func_74775_l");
        putPulsarMethod(result, "net/minecraft/nbt/NBTTagCompound", "getInteger",
                "(Ljava/lang/String;)I", "func_74762_e");
        putPulsarMethod(result, "net/minecraft/nbt/NBTTagCompound", "getTagList",
                "(Ljava/lang/String;I)Lnet/minecraft/nbt/NBTTagList;", "func_150295_c");
        putPulsarMethod(result, "net/minecraft/nbt/NBTTagCompound", "hasKey",
                "(Ljava/lang/String;I)Z", "func_150297_b");
        putPulsarMethod(result, "net/minecraft/nbt/NBTTagCompound", "setByte",
                "(Ljava/lang/String;B)V", "func_74774_a");
        putPulsarMethod(result, "net/minecraft/nbt/NBTTagCompound", "setByteArray",
                "(Ljava/lang/String;[B)V", "func_74773_a");
        putPulsarMethod(result, "net/minecraft/nbt/NBTTagCompound", "setInteger",
                "(Ljava/lang/String;I)V", "func_74768_a");
        putPulsarMethod(result, "net/minecraft/nbt/NBTTagCompound", "setTag",
                "(Ljava/lang/String;Lnet/minecraft/nbt/NBTBase;)V", "func_74782_a");
        putPulsarMethod(result, "net/minecraft/nbt/NBTTagList", "appendTag",
                "(Lnet/minecraft/nbt/NBTBase;)V", "func_74742_a");
        putPulsarMethod(result, "net/minecraft/nbt/NBTTagList", "getCompoundTagAt",
                "(I)Lnet/minecraft/nbt/NBTTagCompound;", "func_150305_b");
        putPulsarMethod(result, "net/minecraft/nbt/NBTTagList", "tagCount",
                "()I", "func_74745_c");
        putPulsarMethod(result, "net/minecraft/server/MinecraftServer", "addScheduledTask",
                "(Ljava/lang/Runnable;)Lcom/google/common/util/concurrent/ListenableFuture;",
                "func_152344_a");
        putPulsarMethod(result, "net/minecraft/server/MinecraftServer", "getWorld",
                "(I)Lnet/minecraft/world/WorldServer;", "func_71218_a");
        putPulsarMethod(result, "net/minecraft/server/management/PlayerChunkMap", "getEntry",
                "(II)Lnet/minecraft/server/management/PlayerChunkMapEntry;", "func_187301_b");
        putPulsarMethod(result, "net/minecraft/server/management/PlayerChunkMapEntry",
                "sendPacket", "(Lnet/minecraft/network/Packet;)V", "func_187267_a");
        putPulsarMethod(result, "net/minecraft/util/math/BlockPos$MutableBlockPos", "setPos",
                "(III)Lnet/minecraft/util/math/BlockPos$MutableBlockPos;", "func_181079_c");
        putPulsarMethod(result, "net/minecraft/util/math/BlockPos", "down",
                "()Lnet/minecraft/util/math/BlockPos;", "func_177977_b");
        putPulsarMethod(result, "net/minecraft/util/math/BlockPos", "east",
                "()Lnet/minecraft/util/math/BlockPos;", "func_177974_f");
        putPulsarMethod(result, "net/minecraft/util/math/BlockPos", "getX", "()I",
                "func_177958_n");
        putPulsarMethod(result, "net/minecraft/util/math/BlockPos", "getY", "()I",
                "func_177956_o");
        putPulsarMethod(result, "net/minecraft/util/math/BlockPos", "getZ", "()I",
                "func_177952_p");
        putPulsarMethod(result, "net/minecraft/util/math/BlockPos", "north",
                "()Lnet/minecraft/util/math/BlockPos;", "func_177978_c");
        putPulsarMethod(result, "net/minecraft/util/math/BlockPos", "south",
                "()Lnet/minecraft/util/math/BlockPos;", "func_177968_d");
        putPulsarMethod(result, "net/minecraft/util/math/BlockPos", "up",
                "()Lnet/minecraft/util/math/BlockPos;", "func_177984_a");
        putPulsarMethod(result, "net/minecraft/util/math/BlockPos", "west",
                "()Lnet/minecraft/util/math/BlockPos;", "func_177976_e");
        putPulsarMethod(result, "net/minecraft/util/math/MathHelper", "floor", "(D)I",
                "func_76128_c");
        putPulsarMethod(result, "net/minecraft/world/World", "getCombinedLight",
                "(Lnet/minecraft/util/math/BlockPos;I)I", "func_175626_b");
        putPulsarMethod(result, "net/minecraft/world/World", "getMinecraftServer",
                "()Lnet/minecraft/server/MinecraftServer;", "func_73046_m");
        putPulsarMethod(result, "net/minecraft/world/World", "markBlockRangeForRenderUpdate",
                "(IIIIII)V", "func_147458_c");
        putPulsarMethod(result, "net/minecraft/world/WorldProvider", "hasSkyLight", "()Z",
                "func_191066_m");
        putPulsarMethod(result, "net/minecraft/world/WorldServer", "getPlayerChunkMap",
                "()Lnet/minecraft/server/management/PlayerChunkMap;", "func_184164_w");
        putPulsarMethod(result, "net/minecraft/world/biome/Biome", "getBiomeForId",
                "(I)Lnet/minecraft/world/biome/Biome;", "func_185357_a");
        putPulsarMethod(result, "net/minecraft/world/chunk/Chunk", "getBlockStorageArray",
                "()[Lnet/minecraft/world/chunk/storage/ExtendedBlockStorage;", "func_76587_i");
        putPulsarMethod(result, "net/minecraft/world/chunk/Chunk", "getWorld",
                "()Lnet/minecraft/world/World;", "func_177412_p");
        putPulsarMethod(result, "net/minecraft/world/chunk/NibbleArray", "get", "(III)I",
                "func_76582_a");
        putPulsarMethod(result, "net/minecraft/world/chunk/NibbleArray", "getData", "()[B",
                "func_177481_a");
        putPulsarMethod(result, "net/minecraft/world/chunk/NibbleArray", "set", "(IIII)V",
                "func_76581_a");
        putPulsarMethod(result, "net/minecraft/world/chunk/storage/ExtendedBlockStorage", "get",
                "(III)Lnet/minecraft/block/state/IBlockState;", "func_177485_a");
        putPulsarMethod(result, "net/minecraft/world/chunk/storage/ExtendedBlockStorage",
                "getBlockLight", "()Lnet/minecraft/world/chunk/NibbleArray;", "func_76661_k");
        putPulsarMethod(result, "net/minecraft/world/chunk/storage/ExtendedBlockStorage",
                "getSkyLight", "()Lnet/minecraft/world/chunk/NibbleArray;", "func_76671_l");
        putPulsarMethod(result, "net/minecraft/world/chunk/storage/ExtendedBlockStorage", "isEmpty",
                "()Z", "func_76663_a");
        putPulsarMethod(result, "net/minecraftforge/client/ClientCommandHandler",
                "registerCommand",
                "(Lnet/minecraft/command/ICommand;)Lnet/minecraft/command/ICommand;",
                "func_71560_a");
        putPulsarMethod(result, "com/sumirelabs/pulsar/command/CommandPulsar", "execute",
                "(Lnet/minecraft/server/MinecraftServer;Lnet/minecraft/command/ICommandSender;"
                        + "[Ljava/lang/String;)V", "func_184881_a");
        putPulsarMethod(result, "com/sumirelabs/pulsar/command/CommandPulsar", "getName",
                "()Ljava/lang/String;", "func_71517_b");
        putPulsarMethod(result, "com/sumirelabs/pulsar/command/CommandPulsar",
                "getRequiredPermissionLevel", "()I", "func_82362_a");
        putPulsarMethod(result, "com/sumirelabs/pulsar/command/CommandPulsar",
                "getTabCompletions",
                "(Lnet/minecraft/server/MinecraftServer;Lnet/minecraft/command/ICommandSender;"
                        + "[Ljava/lang/String;Lnet/minecraft/util/math/BlockPos;)Ljava/util/List;",
                "func_184883_a");
        putPulsarMethod(result, "com/sumirelabs/pulsar/command/CommandPulsar", "getUsage",
                "(Lnet/minecraft/command/ICommandSender;)Ljava/lang/String;", "func_71518_a");
        putPulsarMethod(result, "com/sumirelabs/pulsar/command/CommandPulsarClient",
                "checkPermission",
                "(Lnet/minecraft/server/MinecraftServer;Lnet/minecraft/command/ICommandSender;)Z",
                "func_184882_a");
        putPulsarMethod(result, "com/sumirelabs/pulsar/command/CommandPulsarClient", "execute",
                "(Lnet/minecraft/server/MinecraftServer;Lnet/minecraft/command/ICommandSender;"
                        + "[Ljava/lang/String;)V", "func_184881_a");
        putPulsarMethod(result, "com/sumirelabs/pulsar/command/CommandPulsarClient", "getName",
                "()Ljava/lang/String;", "func_71517_b");
        putPulsarMethod(result, "com/sumirelabs/pulsar/command/CommandPulsarClient",
                "getRequiredPermissionLevel", "()I", "func_82362_a");
        putPulsarMethod(result, "com/sumirelabs/pulsar/command/CommandPulsarClient", "getUsage",
                "(Lnet/minecraft/command/ICommandSender;)Ljava/lang/String;", "func_71518_a");
        putPulsarMethod(result,
                "com/sumirelabs/pulsar/light/engine/FaceOcclusion$FakeBlockAccess", "getBiome",
                "(Lnet/minecraft/util/math/BlockPos;)Lnet/minecraft/world/biome/Biome;",
                "func_180494_b");
        putPulsarMethod(result,
                "com/sumirelabs/pulsar/light/engine/FaceOcclusion$FakeBlockAccess",
                "getBlockState",
                "(Lnet/minecraft/util/math/BlockPos;)Lnet/minecraft/block/state/IBlockState;",
                "func_180495_p");
        putPulsarMethod(result,
                "com/sumirelabs/pulsar/light/engine/FaceOcclusion$FakeBlockAccess",
                "getCombinedLight", "(Lnet/minecraft/util/math/BlockPos;I)I", "func_175626_b");
        putPulsarMethod(result,
                "com/sumirelabs/pulsar/light/engine/FaceOcclusion$FakeBlockAccess",
                "getStrongPower",
                "(Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/util/EnumFacing;)I",
                "func_175627_a");
        putPulsarMethod(result,
                "com/sumirelabs/pulsar/light/engine/FaceOcclusion$FakeBlockAccess",
                "getTileEntity",
                "(Lnet/minecraft/util/math/BlockPos;)Lnet/minecraft/tileentity/TileEntity;",
                "func_175625_s");
        putPulsarMethod(result,
                "com/sumirelabs/pulsar/light/engine/FaceOcclusion$FakeBlockAccess",
                "getWorldType", "()Lnet/minecraft/world/WorldType;", "func_175624_G");
        putPulsarMethod(result,
                "com/sumirelabs/pulsar/light/engine/FaceOcclusion$FakeBlockAccess", "isAirBlock",
                "(Lnet/minecraft/util/math/BlockPos;)Z", "func_175623_d");
        return result;
    }

    public static Map<String, String> pulsarDevClassFieldNames() {
        Map<String, String> result = new Object2ObjectOpenHashMap<>();
        putPulsarField(result, "net/minecraft/client/Minecraft", "gameSettings",
                "Lnet/minecraft/client/settings/GameSettings;", "field_71474_y");
        putPulsarField(result, "net/minecraft/client/Minecraft", "player",
                "Lnet/minecraft/client/entity/EntityPlayerSP;", "field_71439_g");
        putPulsarField(result, "net/minecraft/client/Minecraft", "world",
                "Lnet/minecraft/client/multiplayer/WorldClient;", "field_71441_e");
        putPulsarField(result, "net/minecraft/client/renderer/vertex/DefaultVertexFormats",
                "NORMAL_3B", "Lnet/minecraft/client/renderer/vertex/VertexFormatElement;",
                "field_181717_q");
        putPulsarField(result, "net/minecraft/client/renderer/vertex/DefaultVertexFormats",
                "PADDING_1B", "Lnet/minecraft/client/renderer/vertex/VertexFormatElement;",
                "field_181718_r");
        putPulsarField(result, "net/minecraft/client/renderer/vertex/DefaultVertexFormats",
                "POSITION_3F", "Lnet/minecraft/client/renderer/vertex/VertexFormatElement;",
                "field_181713_m");
        putPulsarField(result, "net/minecraft/client/renderer/vertex/DefaultVertexFormats",
                "TEX_2F", "Lnet/minecraft/client/renderer/vertex/VertexFormatElement;",
                "field_181715_o");
        putPulsarField(result, "net/minecraft/client/renderer/vertex/DefaultVertexFormats",
                "TEX_2S", "Lnet/minecraft/client/renderer/vertex/VertexFormatElement;",
                "field_181716_p");
        putPulsarField(result, "net/minecraft/client/settings/GameSettings", "ambientOcclusion",
                "I", "field_74348_k");
        putPulsarField(result, "net/minecraft/entity/item/EntityPainting$EnumArt", "sizeX",
                "I", "field_75703_B");
        putPulsarField(result, "net/minecraft/entity/item/EntityPainting$EnumArt", "sizeY",
                "I", "field_75704_C");
        putPulsarField(result, "net/minecraft/entity/item/EntityPainting", "art",
                "Lnet/minecraft/entity/item/EntityPainting$EnumArt;", "field_70522_e");
        putPulsarField(result, "net/minecraft/entity/item/EntityPainting", "facingDirection",
                "Lnet/minecraft/util/EnumFacing;", "field_174860_b");
        putPulsarField(result, "net/minecraft/entity/item/EntityPainting", "posX", "D",
                "field_70165_t");
        putPulsarField(result, "net/minecraft/entity/item/EntityPainting", "posY", "D",
                "field_70163_u");
        putPulsarField(result, "net/minecraft/entity/item/EntityPainting", "posZ", "D",
                "field_70161_v");
        putPulsarField(result, "net/minecraft/entity/item/EntityPainting", "world",
                "Lnet/minecraft/world/World;", "field_70170_p");
        putPulsarField(result, "net/minecraft/entity/player/EntityPlayer", "dimension", "I",
                "field_71093_bK");
        putPulsarField(result, "net/minecraft/entity/player/EntityPlayerMP", "posX", "D",
                "field_70165_t");
        putPulsarField(result, "net/minecraft/entity/player/EntityPlayerMP", "posZ", "D",
                "field_70161_v");
        putPulsarField(result, "net/minecraft/init/Blocks", "AIR",
                "Lnet/minecraft/block/Block;", "field_150350_a");
        putPulsarField(result, "net/minecraft/util/math/BlockPos", "ORIGIN",
                "Lnet/minecraft/util/math/BlockPos;", "field_177992_a");
        putPulsarField(result, "net/minecraft/world/World", "isRemote", "Z", "field_72995_K");
        putPulsarField(result, "net/minecraft/world/World", "provider",
                "Lnet/minecraft/world/WorldProvider;", "field_73011_w");
        putPulsarField(result, "net/minecraft/world/WorldType", "DEFAULT",
                "Lnet/minecraft/world/WorldType;", "field_77137_b");
        putPulsarField(result, "net/minecraft/world/chunk/Chunk", "x", "I", "field_76635_g");
        putPulsarField(result, "net/minecraft/world/chunk/Chunk", "z", "I", "field_76647_h");
        return result;
    }

    public static void putPulsarMethod(Map<String, String> result, String owner, String name,
            String desc, String mappedName) {
        result.put(pulsarMemberKey(owner, name, desc), mappedName);
        String nameOnlyKey = pulsarMemberKey(owner, name, "");
        String previous = result.get(nameOnlyKey);
        if (previous == null || previous.equals(mappedName)) {
            result.put(nameOnlyKey, mappedName);
        }
    }

    public static void putPulsarField(Map<String, String> result, String owner, String name,
            String desc, String mappedName) {
        result.put(pulsarMemberKey(owner, name, desc), mappedName);
    }

    public static String pulsarMemberKey(String owner, String name, String desc) {
        return owner + '#' + name + desc;
    }

    @Override
    public byte[] transform(String name, String transformedName, byte[] basicClass) {
        if (basicClass == null) {
            return null;
        }
        if (FFDGibbedTransformer.handles(transformedName) && FMLLaunchHandler.side() == Side.CLIENT) {
            return transformOptionalCompat(transformedName, basicClass,
                    bytes -> FFDGibbedTransformer.transform(transformedName, bytes));
        }
        if ("mcjty.theoneprobe.apiimpl.providers.DefaultProbeInfoEntityProvider".equals(transformedName)
                || "mcjty.theoneprobe.apiimpl.providers.DefaultProbeInfoProvider".equals(transformedName)
                || "mcp.mobius.waila.addons.core.PluginCore".equals(transformedName)
                || "mcp.mobius.waila.addons.minecraft.HUDHandlerVillager".equals(transformedName)) {
            return transformOptionalCompat(transformedName, basicClass, FFDHeightTransformer::transformProbeProviders);
        }
        if ("net.minecraft.world.chunk.BlockStateContainer".equals(transformedName)) {
            return FFDSectionChangeTransformer.transform(basicClass);
        }
        if (FFDTreeGenerationTransformer.handles(transformedName)) {
            basicClass = FFDTreeGenerationTransformer.transform(transformedName, basicClass);
        }
        if (FFDFurnaceExperienceTransformer.handles(transformedName)) {
            basicClass = FFDFurnaceExperienceTransformer.transform(basicClass);
        }
        if (FFDSpringAnimalTransformer.handles(transformedName)) {
            basicClass = FFDSpringAnimalTransformer.transform(basicClass);
        }
        if (FFDArchaeologyTransformer.handles(transformedName)) {
            basicClass = FFDArchaeologyTransformer.transform(basicClass);
        }
        if (FFDBraveryClientTransformer.handles(transformedName)) {
            basicClass = FFDBraveryClientTransformer.transform(basicClass);
        }
        if (FFDMapCompatTransformer.handles(transformedName)) {
            basicClass = FFDMapCompatTransformer.transform(transformedName, basicClass);
        }
        if (FFDBraveryTransformer.handles(transformedName)) {
            basicClass = FFDBraveryTransformer.transform(basicClass);
        }
        if (FFDEnderPearlTransformer.handles(transformedName)) {
            basicClass = FFDEnderPearlTransformer.transform(basicClass);
        }
        if (FFDTrailsRulesTransformer.handles(transformedName)) {
            basicClass = FFDTrailsRulesTransformer.transform(basicClass);
        }
        if ("bettercombat.mod.util.Helpers".equals(transformedName)) {
            return transformOptionalCompat(transformedName, basicClass, FFDMaceTransformer::transform);
        }
        if (FFDMaceTransformer.handles(transformedName)) {
            basicClass = FFDMaceTransformer.transform(basicClass);
        }
        if ("net.minecraft.client.renderer.entity.RenderPainting".equals(transformedName)) {
            basicClass = transformTrialPaintingTexture(basicClass);
        }
        if (VINTAGE_FIX_CHUNK_MIXIN_CLASSES.contains(transformedName)) {
            return transformOptionalCompat(transformedName, basicClass,
                FFDHeightTransformer::transformVintageFixChunkMixin);
        }
        if (STELLAR_CORE_WORLD_POS_MIXIN_CLASSES.contains(transformedName)) {
            return transformOptionalCompat(transformedName, basicClass,
                FFDHeightTransformer::transformStellarCoreWorldPosMixin);
        }
        if (NOTHIRIUM_WORLD_UTIL_CLASSES.contains(transformedName)) {
            return transformOptionalCompat(transformedName, basicClass,
                FFDHeightTransformer::transformNothiriumWorldUtil);
        }
        if (NOTHIRIUM_RENDER_CHUNK_CLASSES.contains(transformedName)) {
            return transformOptionalCompat(transformedName, basicClass,
                FFDHeightTransformer::transformNothiriumRenderChunk);
        }
        if (NOTHIRIUM_RENDER_MANAGER_CLASSES.contains(transformedName)) {
            return transformOptionalCompat(transformedName, basicClass,
                FFDHeightTransformer::transformNothiriumRenderManager);
        }
        if (NOTHIRIUM_COMPILE_TASK_CLASSES.contains(transformedName)) {
            return transformOptionalCompat(transformedName, basicClass,
                FFDHeightTransformer::transformNothiriumCompileTask);
        }
        if (NOTHIRIUM_VERTICAL_DIRECTION_CLASSES.contains(transformedName)) {
            return transformOptionalCompat(transformedName, basicClass,
                bytes -> transformNothiriumVerticalDirection(transformedName, bytes));
        }
        if (DISTANT_HORIZONS_CHUNK_WRAPPER_CLASSES.contains(transformedName)) {
            return transformOptionalCompat(transformedName, basicClass,
                FFDHeightTransformer::transformDistantHorizonsChunkWrapper);
        }
        if (DISTANT_HORIZONS_LEVEL_WRAPPER_CLASSES.contains(transformedName)) {
            return transformOptionalCompat(transformedName, basicClass,
                bytes -> transformDistantHorizonsLevelWrapper(transformedName, bytes));
        }
        if (NETHER_API_CHUNK_GENERATOR_CLASSES.contains(transformedName)) {
            return transformOptionalCompat(transformedName, basicClass,
                FFDHeightTransformer::transformNetherApiChunkGenerator);
        }
        if (WEATHER2_STORM_CLASSES.contains(transformedName)) {
            return transformOptionalCompat(transformedName, basicClass,
                FFDHeightTransformer::transformWeather2StormObject);
        }
        if (YUNG_MINESHAFT_PIECE_CLASSES.contains(transformedName)) {
            return transformOptionalCompat(transformedName, basicClass,
                FFDHeightTransformer::transformYungMineshaftPiece);
        }
        if (DEADLY_WORLD_CONFIG_PROPERTY_CLASSES.contains(transformedName)) {
            return transformOptionalCompat(transformedName, basicClass,
                FFDHeightTransformer::transformDeadlyWorldConfigProperty);
        }
        if (DEADLY_WORLD_FEATURE_GENERATOR_CLASSES.contains(transformedName)) {
            return transformOptionalCompat(transformedName, basicClass,
                FFDHeightTransformer::transformDeadlyWorldFeatureGenerator);
        }
        if (DEADLY_WORLD_FLOOR_FEATURE_CLASSES.contains(transformedName)) {
            return transformOptionalCompat(transformedName, basicClass,
                FFDHeightTransformer::transformDeadlyWorldFloorFeature);
        }
        if (DEADLY_WORLD_ORE_GENERATOR_CLASSES.contains(transformedName)) {
            return transformOptionalCompat(transformedName, basicClass,
                FFDHeightTransformer::transformDeadlyWorldOreGenerator);
        }
        if (CORPSE_ENTITY_CLASSES.contains(transformedName)) {
            return transformOptionalCompat(transformedName, basicClass,
                FFDHeightTransformer::transformCorpseEntity);
        }
        if (LYCANITES_RANDOM_SPAWN_LOCATION_CLASSES.contains(transformedName)) {
            return transformOptionalCompat(transformedName, basicClass,
                FFDHeightTransformer::transformLycanitesRandomSpawnLocation);
        }
        if (LYCANITES_BLOCK_SPAWN_LOCATION_CLASSES.contains(transformedName)) {
            return transformOptionalCompat(transformedName, basicClass,
                FFDHeightTransformer::transformLycanitesBlockSpawnLocation);
        }
        if ("vazkii.quark.misc.feature.HorseWhistle".equals(transformedName)) {
            return transformQuarkHorseWhistle(basicClass);
        }
        if (FORGIVING_VOID_CLASSES.contains(transformedName)) {
            return transformOptionalCompat(transformedName, basicClass,
                FFDHeightTransformer::transformForgivingVoid);
        }
        if (UNFORGIVING_VOID_CLASSES.contains(transformedName)) {
            return transformOptionalCompat(transformedName, basicClass,
                FFDHeightTransformer::transformUnforgivingVoid);
        }
        if (TAIGA_GENERATOR_CLASSES.contains(transformedName)) {
            return transformOptionalCompat(transformedName, basicClass,
                FFDHeightTransformer::transformTaigaGenerator);
        }
        if (FFDNuclearHeightTransformer.supports(transformedName)) {
            return transformOptionalCompat(transformedName, basicClass,
                FFDNuclearHeightTransformer::transform);
        }
        if (HBM_BEDROCK_ORE_CLASSES.contains(transformedName)) {
            return transformOptionalCompat(transformedName, basicClass,
                FFDHeightTransformer::transformHbmBedrockOre);
        }
        if (HBM_BEDROCK_OIL_CLASSES.contains(transformedName)) {
            return transformOptionalCompat(transformedName, basicClass,
                FFDHeightTransformer::transformHbmBedrockOilDeposit);
        }
        if (DEEPER_DEPTHS_STRUCTURE_GENERATOR_CLASSES.contains(transformedName)) {
            return transformOptionalCompat(transformedName, basicClass,
                FFDHeightTransformer::transformDeeperDepthsStructureGenerator);
        }
        if (OPTIFINE_SHADER_VERTEX_BUILDER_CLASS.contains(transformedName)) {
            return transformOptionalCompat(transformedName, basicClass,
                FFDHeightTransformer::transformOptiFineShaderVertexBuilder);
        }
        if (OPTIFINE_CLEAR_WATER_CLASS.contains(transformedName)) {
            return transformOptionalCompat(transformedName, basicClass,
                FFDHeightTransformer::transformOptiFineClearWater);
        }
        if (HWYLA_BLOCK_HUD_CLASSES.contains(transformedName)) {
            return transformOptionalCompat(transformedName, basicClass,
                FFDHeightTransformer::transformHwylaBlockHud);
        }
        if (FLUIDLOGGED_FLUID_STATE_CLASS.contains(transformedName)) {
            return transformOptionalCompat(transformedName, basicClass,
                FFDHeightTransformer::transformFluidloggedFluidState);
        }
        if (REALISTIC_PHYSICS_CHUNK_CLASS.contains(transformedName)) {
            return transformOptionalCompat(transformedName, basicClass,
                FFDHeightTransformer::transformRealisticPhysicsChunk);
        }
        if (REALISTIC_PHYSICS_LEVEL_CLASS.contains(transformedName)) {
            return transformOptionalCompat(transformedName, basicClass,
                FFDHeightTransformer::transformRealisticPhysicsLevel);
        }
        if (REALISTIC_PHYSICS_QUEUE_CLASS.contains(transformedName)) {
            return transformOptionalCompat(transformedName, basicClass,
                FFDHeightTransformer::transformRealisticPhysicsQueue);
        }
        if (REALISTIC_PHYSICS_TASK_CLASS.contains(transformedName)) {
            return transformOptionalCompat(transformedName, basicClass,
                FFDHeightTransformer::transformRealisticPhysicsTask);
        }
        if (REALISTIC_PHYSICS_SCHEDULER_CLASS.contains(transformedName)) {
            return transformOptionalCompat(transformedName, basicClass,
                FFDHeightTransformer::transformRealisticPhysicsScheduler);
        }
        if (PULSAR_DEV_MIXIN_TARGETS.containsKey(transformedName)) {
            return transformOptionalCompat(transformedName, basicClass,
                bytes -> transformPulsarDevMixin(transformedName, bytes));
        }
        if (transformedName != null
                && transformedName.startsWith("com.sumirelabs.pulsar.")) {
            return transformOptionalCompat(transformedName, basicClass,
                bytes -> {
                    byte[] transformed = transformPulsarDevClass(transformedName, bytes);
                    return PULSAR_WORLD_UTIL_CLASSES.contains(transformedName)
                            ? transformPulsarWorldUtil(transformed) : transformed;
                });
        }
        if (FFD_WORLD_TYPE_CLASS.contains(transformedName) && CAVE_BIOMES_HEIGHT_CORE) {
            return transformFfdWorldTypeForCaveBiomes(basicClass);
        }
        if (ENTITY_CLASS.contains(transformedName)
                && (CAVE_BIOMES_HEIGHT_CORE || DEPTHS_UPDATE_HEIGHT_CORE)) {
            return transformEntityGameplayOnly(basicClass);
        }
        if ("net.minecraft.entity.item.EntityItem".equals(transformedName)) {
            return transformItemBuoyancy(basicClass);
        }
        if ("net.minecraft.block.BlockStem".equals(transformedName)
                || "net.minecraft.world.gen.feature.WorldGenPumpkin".equals(transformedName)) {
            return transformUncarvedPumpkin(basicClass);
        }
        if ("net.minecraft.world.gen.ChunkGeneratorOverworld".equals(transformedName)) {
            return transformOverworldStructures(basicClass);
        }
        if ("net.minecraft.world.WorldProviderHell".equals(transformedName)) {
            return transformNetherProvider(basicClass);
        }
        if ("biomesoplenty.common.world.ChunkGeneratorOverworldBOP".equals(transformedName)) {
            return transformOptionalCompat(transformedName, basicClass,
                FFDHeightTransformer::transformBiomesOPlentyStructures);
        }
        if (CAVE_BIOMES_HEIGHT_CORE) {
            if (WORLD_PROVIDER_CLASS.contains(transformedName)) {
                return transformWorldProviderCloudOnly(basicClass);
            }
            if (WORLD_SERVER_CLASS.contains(transformedName)) {
                return transformWorldServerGameplayOnly(basicClass);
            }
            if (CAVE_BIOMES_OWNED_HEIGHT_CLASSES.contains(transformedName)) {
                return basicClass;
            }
        }
        if (DEPTHS_UPDATE_HEIGHT_CORE) {
            if (WORLD_PROVIDER_CLASS.contains(transformedName)) {
                return transformWorldProviderCloudOnly(basicClass);
            }
            if (CHUNK_CLASS.contains(transformedName)) {
                return transformChunkLegacyWorldgenOnly(basicClass);
            }
            if (DEPTHS_UPDATE_OWNED_HEIGHT_CLASSES.contains(transformedName)) {
                return basicClass;
            }
        }
        if ("mod.acgaming.universaltweaks.util.UTEntityAABBUtil".equals(transformedName)
                && !CAVE_BIOMES_HEIGHT_CORE && !DEPTHS_UPDATE_HEIGHT_CORE) {
            return transformOptionalCompat(transformedName, basicClass,
                    FFDHeightTransformer::transformUniversalTweaksEntityQuery);
        }
        if (DYNAMIC_LIGHTS_CLASS.contains(transformedName)) {
            return transformDynamicLights(basicClass);
        }
        if (WORLD_CLASS.contains(transformedName)) {
            return transformWorld(basicClass);
        }
        if (MINECRAFT_CLIENT_CLASS.contains(transformedName)) {
            return transformMinecraftClient(basicClass);
        }
        if ("net.minecraft.client.audio.MusicTicker".equals(transformedName)) {
            return transformMusicTicker(basicClass);
        }
        if ("net.minecraft.client.renderer.ItemRenderer".equals(transformedName)) {
            return transformItemRenderer(basicClass);
        }
        if (GUI_SCREEN_BOOK_CLASS.contains(transformedName)) {
            return transformGuiScreenBook(basicClass);
        }
        if ("net.minecraft.client.gui.GuiScreenBook$NextPageButton".equals(transformedName)) {
            return transformBookPageButton(basicClass);
        }
        if (BLOCK_FLUID_RENDERER_CLASS.contains(transformedName)) {
            return transformBlockFluidRenderer(basicClass);
        }
        if (FORGE_BLOCK_FLUID_BASE_CLASS.contains(transformedName)) {
            return transformOptionalCompat(transformedName, basicClass,
                FFDHeightTransformer::transformForgeBlockFluidBase);
        }
        if (FORGE_BLOCK_FLUID_CLASSIC_CLASS.contains(transformedName)) {
            return transformOptionalCompat(transformedName, basicClass,
                FFDHeightTransformer::transformForgeBlockFluidClassic);
        }
        if ("net.minecraftforge.fluids.FluidStack".equals(transformedName)) {
            return transformSavedFluidStack(basicClass);
        }
        if (BLOCK_RENDERER_DISPATCHER_CLASS.contains(transformedName)) {
            return transformBlockRendererDispatcher(basicClass);
        }
        if (ENTITY_PLAYER_CLASS.contains(transformedName)) {
            return transformEntityPlayer(basicClass);
        }
        if (ENTITY_PLAYER_SP_CLASS.contains(transformedName)) {
            return transformEntityPlayerSP(basicClass);
        }
        if (MOVEMENT_INPUT_CLASS.contains(transformedName)) {
            ClassNode node = read(basicClass);
            MethodNode input = findMethod(node, "updatePlayerMoveState", "func_78898_a", "()V");
            require(patchToggleKeys(input) > 0, "Missing movement input key checks");
            return write(node);
        }
        if (GUI_NEW_CHAT_CLASS.contains(transformedName)) {
            return transformChatTextBackground(basicClass);
        }
        if (GUI_INGAME_CLASS.contains(transformedName)) {
            return transformHudTextBackground(basicClass);
        }
        if (ACTIVE_RENDER_INFO_CLASS.contains(transformedName)) {
            return transformWaterloggedViewpoint(basicClass);
        }
        if (ENTITY_RENDERER_CLASS.contains(transformedName)) {
            return transformEntityRendererSwimmingCamera(basicClass);
        }
        if (TILE_RENDERER_DISPATCHER_CLASS.contains(transformedName)) {
            return transformBeaconRenderDistance(basicClass);
        }
        if (MODEL_BIPED_CLASS.contains(transformedName)) {
            return transformModelBiped(basicClass);
        }
        if (MODEL_ZOMBIE_CLASS.contains(transformedName)) {
            return transformModelZombie(basicClass);
        }
        if ("goblinbob.mobends.standard.animation.bit.biped.item.BipedActionController".equals(transformedName)) {
            return transformOptionalCompat(transformedName, basicClass,
                FFDHeightTransformer::transformMoBendsItemActions);
        }
        if ("goblinbob.mobends.core.data.LivingEntityData".equals(transformedName)) {
            return transformOptionalCompat(transformedName, basicClass,
                FFDHeightTransformer::transformMoBendsBowChecks);
        }
        if ("goblinbob.mobends.core.mutators.Mutator".equals(transformedName)) {
            return transformOptionalCompat(transformedName, basicClass,
                FFDHeightTransformer::transformMoBendsAnimations);
        }
        if ("goblinbob.mobends.core.client.event.EntityRenderHandler".equals(transformedName)) {
            return transformOptionalCompat(transformedName, basicClass,
                FFDHeightTransformer::transformMoBendsEntityRendering);
        }
        if ("goblinbob.mobends.standard.client.renderer.entity.layers.LayerCustomHeldItem".equals(transformedName)) {
            return transformOptionalCompat(transformedName, basicClass,
                FFDHeightTransformer::transformHeldSpyglass);
        }
        if ("goblinbob.mobends.standard.animation.controller.PlayerController".equals(transformedName)) {
            return transformOptionalCompat(transformedName, basicClass,
                FFDHeightTransformer::transformMoBendsSwimming);
        }
        if (RENDER_PLAYER_CLASS.contains(transformedName)) {
            return transformRenderPlayerSwimming(basicClass);
        }
        if (LAYER_HELD_ITEM_CLASS.contains(transformedName)) {
            return transformHeldSpyglass(basicClass);
        }
        if (COMMAND_BASE_CLASS.contains(transformedName)) {
            return transformCommandBase(basicClass);
        }
        if (HEIGHT_BOUNDED_COMMAND_CLASSES.contains(transformedName)) {
            return transformHeightBoundedCommand(basicClass,
                    "net.minecraft.command.CommandFill".equals(transformedName) ? 1 : 2);
        }
        if ("net.minecraft.server.MinecraftServer".equals(transformedName)) {
            return transformMinecraftServer(basicClass);
        }
        if (NET_HANDLER_PLAY_SERVER_CLASS.contains(transformedName)) {
            return transformNetHandlerPlayServer(basicClass);
        }
        if (WORLD_PROVIDER_CLASS.contains(transformedName)) {
            return transformWorldProvider(basicClass);
        }
        if (WORLD_SERVER_CLASS.contains(transformedName)) {
            return transformWorldServer(basicClass);
        }
        if (WORLD_ENTITY_SPAWNER_CLASS.contains(transformedName)) {
            return transformWorldEntitySpawner(basicClass);
        }
        if ("net.minecraft.world.biome.Biome".equals(transformedName)) {
            return transformBiomeCreatureTypeSwitch(basicClass);
        }
        if (BLOCK_CLASS.contains(transformedName)) {
            return transformBlock(basicClass);
        }
        if ("net.minecraft.block.BlockSponge".equals(transformedName)) {
            return transformSpongePlacement(basicClass);
        }
        if ("net.minecraft.block.BlockNote".equals(transformedName)) {
            return transformNoteBlock(basicClass);
        }
        if ("net.minecraft.tileentity.TileEntityNote".equals(transformedName)) {
            return transformNoteTile(basicClass);
        }
        if (BLOCK_FENCE_CLASS.contains(transformedName)) {
            return transformBlockFence(basicClass);
        }
        if (ITEM_BLOCK_CLASS.contains(transformedName)) {
            return transformItemBlock(basicClass);
        }
        if ("net.minecraft.item.ItemLilyPad".equals(transformedName)) {
            return transformLilyPadItem(basicClass);
        }
        if ("net.minecraft.item.ItemFood".equals(transformedName)) {
            return transformItemFood(basicClass);
        }
        if ("net.minecraft.item.ItemSoup".equals(transformedName)) {
            return transformItemSoup(basicClass);
        }
        if ("net.minecraft.inventory.Container".equals(transformedName)) {
            return transformBundleContainer(basicClass);
        }
        if ("net.minecraft.item.ItemMap".equals(transformedName)) {
            return transformItemMap(basicClass);
        }
        if ("net.minecraft.item.crafting.RecipesMapExtending".equals(transformedName)) {
            ClassNode node = read(basicClass);
            MethodNode exploration = findMethod(node, "isExplorationMap", "func_190934_a",
                    "(Lnet/minecraft/world/storage/MapData;)Z");
            LabelNode vanilla = new LabelNode();
            exploration.instructions.insert(list(new VarInsnNode(Opcodes.ALOAD, 1),
                    new MethodInsnNode(Opcodes.INVOKESTATIC,
                            "xy177/farmersfuturedelight/common/item/FFDMapDecorations", "isExplorationMap",
                            "(Lnet/minecraft/world/storage/MapData;)Z", false),
                    new JumpInsnNode(Opcodes.IFEQ, vanilla), new InsnNode(Opcodes.ICONST_1),
                    new InsnNode(Opcodes.IRETURN), vanilla, new FrameNode(Opcodes.F_SAME, 0, null, 0, null)));
            return write(node);
        }
        if ("net.minecraft.world.storage.MapData".equals(transformedName)) {
            return transformMapDecorationData(basicClass);
        }
        if ("net.minecraft.world.storage.MapData$MapInfo".equals(transformedName)) {
            return transformMapViewer(basicClass);
        }
        if ("net.minecraft.client.gui.MapItemRenderer".equals(transformedName)) {
            return transformMapDecorationRenderer(basicClass);
        }
        if ("net.minecraft.item.ItemBanner".equals(transformedName)) {
            return transformStructureBannerItem(basicClass);
        }
        if ("net.minecraft.tileentity.TileEntityBanner".equals(transformedName)) {
            return transformStructureBannerTile(basicClass);
        }
        if ("net.minecraft.command.CommandLocate".equals(transformedName)) {
            return transformLocateCommand(basicClass);
        }
        if ("net.minecraft.command.CommandHandler".equals(transformedName)) {
            return transformCommandCompletion(basicClass);
        }
        if ("net.minecraft.entity.item.EntityFireworkRocket".equals(transformedName)) {
            return transformFireworkRocket(basicClass);
        }
        if ("net.minecraft.item.ItemFirework".equals(transformedName)) {
            return transformItemFirework(basicClass);
        }
        if ("net.minecraft.item.ItemTippedArrow".equals(transformedName)
                || "net.minecraft.item.ItemSpectralArrow".equals(transformedName)) {
            return transformItemArrowSubtype(basicClass, transformedName);
        }
        if ("net.minecraft.item.ItemShears".equals(transformedName)) {
            return transformItemShears(basicClass);
        }
        if ("net.minecraft.block.BlockLeaves".equals(transformedName)) {
            return transformBlockLeaves(basicClass);
        }
        if (BLOCK_STATE_CONTAINER_CLASS.contains(transformedName)) {
            return transformBlockStateContainer(basicClass);
        }
        if (STATE_MAPPER_BASE_CLASS.contains(transformedName)) {
            return transformStateMapperBase(basicClass);
        }
        if (BLOCK_PISTON_BASE_CLASS.contains(transformedName)) {
            return transformPistonBase(basicClass);
        }
        if (BLOCK_PISTON_STRUCTURE_HELPER_CLASS.contains(transformedName)) {
            return transformPistonStructureHelper(basicClass);
        }
        if (TILE_ENTITY_PISTON_CLASS.contains(transformedName)) {
            return transformPistonEntityMovement(basicClass);
        }
        if (BLOCK_FALLING_CLASS.contains(transformedName)) {
            if (DEPTHS_UPDATE_HEIGHT_CORE) {
                LOGGER.info("Delegated BlockFalling lower build-height bounds to Depths Update");
                return basicClass;
            }
            return transformFallingBlockLogic(basicClass);
        }
        if (BLOCK_DRAGON_EGG_CLASS.contains(transformedName)) {
            return transformDragonEgg(basicClass);
        }
        if (BLOCK_PORTAL_CLASS.contains(transformedName)) {
            return transformBlockPortal(basicClass);
        }
        if (BLOCK_PORTAL_SIZE_CLASS.contains(transformedName)) {
            return transformPortalSize(basicClass);
        }
        if (BLOCK_MUSHROOM_CLASS.contains(transformedName)) {
            if (CAVES_NOT_CLIFFS) {
                LOGGER.info("Delegated mushroom support to Caves Not Cliffs");
                return basicClass;
            }
            return transformMushroom(basicClass);
        }
        if (BLOCK_LILY_PAD_CLASS.contains(transformedName)) {
            if (CAVES_NOT_CLIFFS) {
                LOGGER.info("Delegated lily-pad support to Caves Not Cliffs");
                return basicClass;
            }
            return transformLilyPad(basicClass);
        }
        if (BLOCK_GRASS_CLASS.contains(transformedName)) {
            return transformGrass(basicClass);
        }
        if (BLOCK_SNOW_CLASS.contains(transformedName)) {
            return transformSnowLayer(basicClass);
        }
        if (BLOCK_FARMLAND_CLASS.contains(transformedName)) {
            return transformFarmland(basicClass);
        }
        if (SNOWY_GROUND_CLASS.contains(transformedName)) {
            ClassNode node = read(basicClass);
            patchPowderSnowCover(node);
            return write(node);
        }
        if (ITEM_DYE_CLASS.contains(transformedName)) {
            return transformUnderwaterBonemeal(basicClass);
        }
        if (ITEM_SEEDS_CLASS.contains(transformedName)) {
            return transformSeedPlantingSound(basicClass);
        }
        if (BLOCK_LIQUID_CLASS.contains(transformedName)) {
            return transformLiquid(basicClass);
        }
        if ("net.minecraft.block.BlockSoulSand".equals(transformedName)) {
            ClassNode node=read(basicClass);
            MethodNode collide=findMethod(node,"onEntityCollidedWithBlock","func_180634_a","(Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/state/IBlockState;Lnet/minecraft/entity/Entity;)V");
            LabelNode vanilla=new LabelNode();
            collide.instructions.insert(list(new VarInsnNode(Opcodes.ALOAD,4),new MethodInsnNode(Opcodes.INVOKESTATIC,
                    "xy177/farmersfuturedelight/common/FFDNetherMaterials","ignoreSoulSand","(Lnet/minecraft/entity/Entity;)Z",false),
                    new JumpInsnNode(Opcodes.IFEQ,vanilla),new InsnNode(Opcodes.RETURN),vanilla,new FrameNode(Opcodes.F_SAME,0,null,0,null)));
            return write(node);
        }
        if (BLOCK_DYNAMIC_LIQUID_CLASS.contains(transformedName)) {
            return transformDynamicLiquid(basicClass);
        }
        if ("net.minecraft.block.BlockTrapDoor".equals(transformedName)) {
            return transformTrapDoor(basicClass);
        }
        if ("net.minecraft.block.BlockFenceGate".equals(transformedName)) {
            ClassNode node = read(basicClass);
            MethodNode place = findMethod(node, "canPlaceBlockAt", "func_176196_c",
                    "(Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;)Z");
            node.methods.remove(place);
            return write(node);
        }
        if (BLOCK_STATIC_LIQUID_CLASS.contains(transformedName)) {
            return transformStaticLiquid(basicClass);
        }
        if (BLOCK_CHORUS_FLOWER_CLASS.contains(transformedName)) {
            return transformChorusFlower(basicClass);
        }
        if (EXPLOSION_CLASS.contains(transformedName)) {
            return transformExplosion(basicClass);
        }
        if (ENTITY_SHULKER_CLASS.contains(transformedName)) {
            return transformShulker(basicClass);
        }
        if (ENTITY_ARROW_CLASS.contains(transformedName)) {
            return transformEntityArrow(basicClass);
        }
        if ("net.minecraft.entity.projectile.EntityThrowable".equals(transformedName)) {
            ClassNode node = read(basicClass);
            MethodNode update = findMethod(node, "onUpdate", "func_70071_h_", "()V");
            require(patchProjectileFire(update) == 1, "Expected one thrown projectile fire-path hook");
            for (AbstractInsnNode instruction : update.instructions.toArray()) {
                if (!(instruction instanceof MethodInsnNode)) continue;
                MethodInsnNode call = (MethodInsnNode) instruction;
                if (!"net/minecraft/world/World".equals(call.owner)
                        || !("rayTraceBlocks".equals(call.name) || "func_72933_a".equals(call.name))
                        || !"(Lnet/minecraft/util/math/Vec3d;Lnet/minecraft/util/math/Vec3d;)Lnet/minecraft/util/math/RayTraceResult;"
                                .equals(call.desc)) continue;
                String hooks = Type.getInternalName(FFDProjectileFire.class);
                LabelNode start = new LabelNode();
                LabelNode end = new LabelNode();
                LabelNode handler = new LabelNode();
                update.instructions.insertBefore(call, list(
                        new MethodInsnNode(Opcodes.INVOKESTATIC, hooks, "beginThrowableTrace", "()V", false),
                        start));
                update.instructions.insert(call, list(end,
                        new MethodInsnNode(Opcodes.INVOKESTATIC, hooks, "endThrowableTrace", "()V", false)));
                update.instructions.add(list(handler,
                        new FrameNode(Opcodes.F_FULL, 0, new Object[0], 1, new Object[]{"java/lang/Throwable"}),
                        new MethodInsnNode(Opcodes.INVOKESTATIC, hooks, "endThrowableTrace", "()V", false),
                        new InsnNode(Opcodes.ATHROW)));
                update.tryCatchBlocks.add(new TryCatchBlockNode(start, end, handler, null));
                break;
            }
            return write(node);
        }
        if ("net.minecraft.entity.projectile.EntitySpectralArrow".equals(transformedName)) {
            return transformEntitySpectralArrow(basicClass);
        }
        if (ITEM_ARROW_CLASS.contains(transformedName)) {
            return transformItemArrow(basicClass);
        }
        if (PATH_NAVIGATE_GROUND_CLASS.contains(transformedName)) {
            return transformPathNavigateGround(basicClass);
        }
        if (PATH_FINDER_CLASS.contains(transformedName)) {
            return transformPathFinder(basicClass);
        }
        if (WALK_NODE_PROCESSOR_CLASS.contains(transformedName)) {
            return transformWalkNodeProcessor(basicClass);
        }
        if ("net.minecraft.entity.EntityLiving".equals(transformedName)) {
            return transformEntityLiving(basicClass);
        }
        if ("net.minecraft.entity.EntityCreature".equals(transformedName)) {
            return transformCreatureLeash(basicClass);
        }
        if ("net.minecraft.item.ItemLead".equals(transformedName)) {
            return transformLead(basicClass);
        }
        if ("net.minecraft.entity.EntityLeashKnot".equals(transformedName)) {
            return transformLeashKnot(basicClass);
        }
        if ("net.minecraft.entity.ai.EntityAITarget".equals(transformedName)) {
            return transformAITarget(basicClass);
        }
        if (ENTITY_LIVING_BASE_CLASS.contains(transformedName)) {
            return transformEntityLivingBase(basicClass);
        }
        if ("net.minecraft.entity.passive.EntityVillager".equals(transformedName)) {
            return transformVillagerTrades(basicClass);
        }
        if ("net.minecraft.entity.passive.EntityVillager$ListEnchantedBookForEmeralds".equals(transformedName)) {
            return transformImplicitEnchantmentSources(basicClass, true,
                    "(Lnet/minecraft/entity/IMerchant;Lnet/minecraft/village/MerchantRecipeList;Ljava/util/Random;)V");
        }
        if ("net.minecraft.world.storage.loot.functions.EnchantRandomly".equals(transformedName)) {
            return transformImplicitEnchantmentSources(basicClass, false,
                    "(Lnet/minecraft/item/ItemStack;Ljava/util/Random;Lnet/minecraft/world/storage/loot/LootContext;)Lnet/minecraft/item/ItemStack;");
        }
        if ("net.minecraft.enchantment.EnchantmentHelper".equals(transformedName)) {
            return transformImplicitEnchantmentSources(basicClass, false,
                    "(ILnet/minecraft/item/ItemStack;Z)Ljava/util/List;");
        }
        if ("net.minecraft.village.Village".equals(transformedName)) {
            return transformVillageGolems(basicClass);
        }
        if ("net.minecraft.entity.monster.EntityZombie".equals(transformedName)) {
            return transformVillagerConversion(basicClass, false);
        }
        if ("net.minecraft.entity.monster.EntityZombieVillager".equals(transformedName)) {
            return transformVillagerConversion(basicClass, true);
        }
        if ("net.minecraft.entity.monster.EntityPigZombie".equals(transformedName)) {
            return transformZombifiedPiglin(basicClass);
        }
        if ("net.minecraft.entity.passive.EntitySquid".equals(transformedName)) {
            return transformSquid(basicClass);
        }
        if ("net.minecraft.entity.EntityAgeable".equals(transformedName)) {
            return FFDAgeLockTransformer.transform(basicClass);
        }
        if ("net.minecraft.entity.passive.EntityAnimal".equals(transformedName)) {
            return FFDAgeLockTransformer.transformAnimalFeeding(basicClass);
        }
        if ("net.minecraft.entity.passive.AbstractHorse".equals(transformedName)
                || "net.minecraft.entity.passive.EntityLlama".equals(transformedName)) {
            return FFDAgeLockTransformer.transformHorseFeeding(basicClass);
        }
        if ("net.minecraft.entity.passive.EntityHorse".equals(transformedName)) {
            return FFDHorseSoundTransformer.transformArmor(basicClass);
        }
        if ("net.minecraft.entity.passive.EntityZombieHorse".equals(transformedName)) {
            return FFDZombieHorseTransformer.transform(basicClass);
        }
        if ("net.minecraft.entity.passive.EntityOcelot".equals(transformedName)) {
            return FFDOcelotSoundTransformer.transform(basicClass);
        }
        if (ENTITY_BAT_CLASS.contains(transformedName)) {
            return transformEntityBat(basicClass);
        }
        if (ENTITY_SLIME_CLASS.contains(transformedName)) {
            return transformEntitySlime(basicClass);
        }
        if (ENTITY_XP_ORB_CLASS.contains(transformedName)) {
            return transformExperienceOrb(basicClass);
        }
        if (CHUNK_CLASS.contains(transformedName)) {
            return transformChunk(basicClass);
        }
        if (EMPTY_CHUNK_CLASS.contains(transformedName)) {
            return transformEmptyChunk(basicClass);
        }
        if (ENTITY_CLASS.contains(transformedName)) {
            return transformEntity(basicClass);
        }
        if (BOAT_CLASS.contains(transformedName)) {
            return transformBoat(basicClass);
        }
        if (RENDER_BOAT_CLASS.contains(transformedName)) {
            return transformRenderBoat(basicClass);
        }
        if (RENDER_LIVING_CLASS.contains(transformedName)) {
            return transformRenderLiving(basicClass);
        }
        if (RENDER_MOOSHROOM_CLASS.contains(transformedName)) {
            return transformRenderMooshroom(basicClass);
        }
        if (MINECART_CLASS.contains(transformedName)) {
            return transformMinecart(basicClass);
        }
        if (FALLING_BLOCK_CLASS.contains(transformedName)) {
            return transformFallingBlock(basicClass);
        }
        if (CAULDRON_CLASS.contains(transformedName)) {
            return transformCauldron(basicClass);
        }
        if (JUKEBOX_CLASS.contains(transformedName)) {
            return transformJukebox(basicClass);
        }
        if ("net.minecraft.block.BlockChest".equals(transformedName)) {
            return transformPlaylistChest(basicClass);
        }
        if ("net.minecraftforge.items.VanillaDoubleChestItemHandler".equals(transformedName)) {
            ClassNode node = read(basicClass);
            MethodNode get = findMethod(node, "get", "get", "(Lnet/minecraft/tileentity/TileEntityChest;)"
                    + "Lnet/minecraftforge/items/VanillaDoubleChestItemHandler;");
            patchChestInventoryNeighbor(get, 1, 2);
            return write(node);
        }
        if ("net.minecraft.client.renderer.tileentity.TileEntityChestRenderer".equals(transformedName)) {
            return transformModernChestRenderer(basicClass);
        }
        if ("net.minecraft.entity.projectile.EntityFishHook".equals(transformedName)) {
            ClassNode node = read(basicClass);
            FFDNetherUpdateTransformer.fishing(node);
            return write(node);
        }
        if ("net.minecraft.block.BlockRedstoneComparator".equals(transformedName)) {
            return transformShelfComparator(basicClass);
        }
        if ("net.minecraft.block.BlockRedstoneWire".equals(transformedName)) {
            ClassNode node = read(basicClass);
            FFDNetherUpdateTransformer.redstone(node);
            return write(node);
        }
        if ("net.minecraft.tileentity.TileEntityLockableLoot".equals(transformedName)) {
            ClassNode node = read(basicClass);
            FFDNetherUpdateTransformer.containerLoot(node);
            return write(node);
        }
        if ("net.minecraft.tileentity.TileEntityChest".equals(transformedName)) {
            return transformCopperChest(basicClass);
        }
        if ("net.minecraft.item.ItemStack".equals(transformedName)) {
            return transformLegacySpawnEggStack(basicClass);
        }
        if ("net.minecraft.item.ItemMonsterPlacer".equals(transformedName)) {
            return transformSpawnEggItem(basicClass);
        }
        if (COMPASS_BASE_ITEM_CLASS.contains(transformedName)) {
            return transformCompassBaseItem(basicClass);
        }
        if (BEACON_TILE_ENTITY_CLASS.contains(transformedName)) {
            return transformBeaconTileEntity(basicClass);
        }
        if (PLAYER_MP_CLASS.contains(transformedName)) {
            return transformPlayerMP(basicClass);
        }
        if (PLAYER_LIST_CLASS.contains(transformedName)) {
            return transformPlayerList(basicClass);
        }
        if (TELEPORTER_CLASS.contains(transformedName)) {
            return transformTeleporter(basicClass);
        }
        if (CHUNK_CACHE_CLASS.contains(transformedName)) {
            return transformChunkCache(basicClass);
        }
        if (ANVIL_CLASS.contains(transformedName)) {
            return transformAnvilChunkLoader(basicClass);
        }
        if (CHUNK_PACKET_CLASS.contains(transformedName)) {
            return transformChunkPacket(basicClass);
        }
        if (VIEW_FRUSTUM_CLASS.contains(transformedName)) {
            return transformViewFrustum(basicClass);
        }
        if (RENDER_GLOBAL_CLASS.contains(transformedName)) {
            return transformRenderGlobal(basicClass);
        }
        if ("net.minecraft.client.particle.ParticleManager".equals(transformedName)) {
            if (FFDCoreCompat.hasActiniumIrisMixins()) return basicClass;
            ClassNode node = read(basicClass);
            MethodNode particles = findMethodOptional(node, "renderParticles", "func_78874_a",
                    "(Lnet/minecraft/entity/Entity;F)V");
            return patchTransparencyBatches(particles) ? write(node) : basicClass;
        }
        if (RENDER_CHUNK_CLASS.contains(transformedName)) {
            return transformRenderChunk(basicClass);
        }
        if ("net.minecraft.client.renderer.ChunkRenderContainer".equals(transformedName)) {
            ClassNode node = read(basicClass);
            MethodNode prepare = findMethod(node, "preRenderChunk", "func_178003_a",
                    "(Lnet/minecraft/client/renderer/chunk/RenderChunk;)V");
            prepare.instructions.insert(list(
                    new VarInsnNode(Opcodes.ALOAD, 1),
                    new MethodInsnNode(Opcodes.INVOKESTATIC, "xy177/farmersfuturedelight/client/ModernChunkFade",
                            "prepareSection", prepare.desc, false)));
            return write(node);
        }
        if (OPTIFINE_RENDER_CHUNK_UTILS_CLASS.contains(transformedName)) {
            return transformOptiFineRenderChunkUtils(basicClass);
        }
        if (PLAYER_CHUNK_ENTRY_CLASS.contains(transformedName)) {
            return transformPlayerChunkMapEntry(basicClass);
        }
        if (PLAYER_CHUNK_MAP_CLASS.contains(transformedName)) {
            return transformModernPlayerChunkMap(basicClass);
        }
        if (STRONGHOLD_GENERATOR_CLASS.contains(transformedName)) {
            return transformModernStrongholdPreparation(basicClass);
        }
        if (MULTI_BLOCK_PACKET_CLASS.contains(transformedName)) {
            return transformMultiBlockPacket(basicClass);
        }
        if (MULTI_BLOCK_DATA_CLASS.contains(transformedName)) {
            return transformMultiBlockData(basicClass);
        }
        if (STRUCTURE_START_CLASS.contains(transformedName)) {
            return transformStructureStart(basicClass);
        }
        if (ANCIENT_WARFARE_BUILDER_CLASSES.contains(transformedName)) {
            return transformOptionalCompat(transformedName, basicClass,
                FFDHeightTransformer::transformAncientWarfareStructureBuilder);
        }
        if (ANCIENT_WARFARE_WORLD_STRUCTURE_GENERATOR_CLASSES.contains(transformedName)) {
            return transformOptionalCompat(transformedName, basicClass,
                FFDHeightTransformer::transformAncientWarfareWorldStructureGenerator);
        }
        if (ANCIENT_WARFARE_SMOOTHING_MATRIX_CLASSES.contains(transformedName)) {
            return transformOptionalCompat(transformedName, basicClass,
                FFDHeightTransformer::transformAncientWarfareSmoothingMatrix);
        }
        if (ANCIENT_WARFARE_QUARRY_CLASSES.contains(transformedName)) {
            return transformOptionalCompat(transformedName, basicClass,
                FFDHeightTransformer::transformAncientWarfareQuarry);
        }
        if (MINER_GOLEMS_MINER_AI_CLASSES.contains(transformedName)) {
            return transformOptionalCompat(transformedName, basicClass,
                FFDHeightTransformer::transformMinerGolemsMinerAi);
        }
        if (ICE_AND_FIRE_WORLDGEN_EVENTS_CLASSES.contains(transformedName)) {
            return transformOptionalCompat(transformedName, basicClass,
                FFDHeightTransformer::transformIceAndFireWorldgenEvents);
        }
        if (FORGE_HOOKS_CLIENT_CLASS.contains(transformedName)) {
            return transformForgeHooksClient(basicClass);
        }
        if (!FFDCoreCompat.usesNativeActiniumHeight(transformedName)) {
            if (OPTIMIZED_WORLD_RENDERER_CLASSES.contains(transformedName)) {
                return transformOptimizedWorldRenderer(basicClass);
            }
            if (OPTIMIZED_SECTION_MANAGER_CLASSES.contains(transformedName)) {
                return transformOptimizedSectionManager(basicClass);
            }
            if (OPTIMIZED_WORLD_SLICE_CLASSES.contains(transformedName)) {
                return transformOptimizedWorldSlice(basicClass);
            }
            if (OPTIMIZED_CLONED_SECTION_CLASSES.contains(transformedName)) {
                return transformOptimizedClonedSection(basicClass);
            }
        }
        if (XAERO_WRITER_CLASSES.contains(transformedName)) {
            return transformOptionalCompat(transformedName, basicClass,
                bytes -> transformXaeroWriter(transformedName, bytes));
        }
        if (XAERO_CAVE_START_CLASSES.contains(transformedName)) {
            return transformOptionalCompat(transformedName, basicClass,
                FFDHeightTransformer::transformXaeroCaveStartCalculator);
        }
        if (XAERO_MAP_PROCESSOR_CLASSES.contains(transformedName)) {
            return transformOptionalCompat(transformedName, basicClass,
                FFDHeightTransformer::transformXaeroMapProcessor);
        }
        if (XAERO_WORLD_DATA_READER_CLASSES.contains(transformedName)) {
            return transformOptionalCompat(transformedName, basicClass,
                FFDHeightTransformer::transformXaeroWorldDataReader);
        }
        if (XAERO_MAP_SAVE_LOAD_CLASSES.contains(transformedName)) {
            return transformOptionalCompat(transformedName, basicClass,
                FFDHeightTransformer::transformXaeroMapSaveLoad);
        }
        if (XAERO_MINIMAP_TILE_CLASSES.contains(transformedName)) {
            return transformOptionalCompat(transformedName, basicClass,
                FFDHeightTransformer::transformXaeroMinimapTile);
        }
        if (XAERO_MAP_TILE_CHUNK_CLASSES.contains(transformedName)) {
            return transformOptionalCompat(transformedName, basicClass,
                FFDHeightTransformer::transformXaeroMapTileChunk);
        }
        if (XAERO_MAP_BLOCK_CLASSES.contains(transformedName)) {
            return transformOptionalCompat(transformedName, basicClass,
                FFDHeightTransformer::transformXaeroMapBlock);
        }
        if (XAERO_CAVE_OPTIONS_CLASSES.contains(transformedName)) {
            return transformOptionalCompat(transformedName, basicClass,
                FFDHeightTransformer::transformXaeroCaveOptions);
        }
        if (VOXELMAP_MAP_CLASSES.contains(transformedName)) {
            return transformOptionalCompat(transformedName, basicClass,
                FFDHeightTransformer::transformVoxelMap);
        }
        if (VOXELMAP_DATA_CLASSES.contains(transformedName)) {
            return transformOptionalCompat(transformedName, basicClass,
                FFDHeightTransformer::transformVoxelMapData);
        }
        if (VOXELMAP_WAYPOINT_GUI_CLASSES.contains(transformedName)) {
            return transformOptionalCompat(transformedName, basicClass,
                bytes -> transformVoxelMapWaypointTeleport(bytes,
                        "func_146284_a",
                        "(Lnet/minecraft/client/gui/GuiButton;)V"));
        }
        if (VOXELMAP_PERSISTENT_GUI_CLASSES.contains(transformedName)) {
            return transformOptionalCompat(transformedName, basicClass,
                bytes -> transformVoxelMapWaypointTeleport(bytes,
                        "popupAction",
                        "(Lcom/mamiyaotaru/voxelmap/gui/overridden/Popup;I)V"));
        }
        if (VOXELMAP_COMMAND_CLASSES.contains(transformedName)) {
            return transformOptionalCompat(transformedName, basicClass,
                bytes -> transformVoxelMapWaypointTeleport(bytes,
                        "teleport", "(Ljava/lang/String;)V"));
        }
        return basicClass;
    }

    private interface OptionalTransformer {
        byte[] transform(byte[] bytes);
    }

    public static byte[] transformOptionalCompat(String className, byte[] basicClass,
            OptionalTransformer transformer) {
        try {
            return transformer.transform(basicClass);
        } catch (RuntimeException exception) {
            LOGGER.warn("Skipping optional FFD compatibility for {}", className, exception);
            return basicClass;
        }
    }

    public static byte[] transformForgivingVoid(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode method = findMethod(node, "onPlayerTick", "onPlayerTick",
                "(Lnet/minecraftforge/fml/common/gameevent/TickEvent$PlayerTickEvent;)V");
        int patched = patchVoidTriggerYReads(method,
                "net/blay09/mods/forgivingvoid/ModConfig");
        require(patched == 2, "Expected two Forgiving Void triggerAtY reads, patched " + patched);
        LOGGER.info("Patched Forgiving Void trigger height for extended-height worlds");
        return write(node);
    }

    public static byte[] transformUnforgivingVoid(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode method = findMethod(node, "onPlayerTick", "onPlayerTick",
                "(Lnet/minecraftforge/fml/common/gameevent/TickEvent$PlayerTickEvent;)V");
        int patched = patchVoidTriggerYReads(method,
                "the_fireplace/unforgivingvoid/UnforgivingVoid$ConfigValues");
        require(patched == 1,
                "Expected one Unforgiving Void triggerAtY read, patched " + patched);
        LOGGER.info("Patched Unforgiving Void trigger height for extended-height worlds");
        return write(node);
    }

    public static int patchVoidTriggerYReads(MethodNode method, String configOwner) {
        int patched = 0;
        for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null;) {
            AbstractInsnNode next = instruction.getNext();
            if (instruction instanceof FieldInsnNode
                    && instruction.getOpcode() == Opcodes.GETSTATIC) {
                FieldInsnNode field = (FieldInsnNode) instruction;
                if (configOwner.equals(field.owner) && "triggerAtY".equals(field.name)
                        && "I".equals(field.desc)) {
                    InsnList replacement = new InsnList();
                    replacement.add(new VarInsnNode(Opcodes.ALOAD, 0));
                    replacement.add(new FieldInsnNode(Opcodes.GETFIELD,
                            "net/minecraftforge/fml/common/gameevent/TickEvent$PlayerTickEvent",
                            "player", "Lnet/minecraft/entity/player/EntityPlayer;"));
                    replacement.add(new FieldInsnNode(Opcodes.GETSTATIC, field.owner,
                            field.name, field.desc));
                    replacement.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS,
                            "adjustVoidTriggerY",
                            "(Lnet/minecraft/entity/Entity;I)I", false));
                    method.instructions.insertBefore(instruction, replacement);
                    method.instructions.remove(instruction);
                    patched++;
                }
            }
            instruction = next;
        }
        return patched;
    }

    public static byte[] transformFfdWorldTypeForCaveBiomes(byte[] basicClass) {
        ClassNode node = read(basicClass);
        if (!node.interfaces.contains(CAVE_BIOMES_EXTENDED_WORLD_TYPE)) {
            node.interfaces.add(CAVE_BIOMES_EXTENDED_WORLD_TYPE);
        }
        LOGGER.info("Delegating ffd_cac height storage, networking, saving, and rendering to CaveBiomesAPI");
        return write(node);
    }

    public static byte[] transformFluidloggedFluidState(byte[] basicClass) {
        ClassNode node = read(basicClass);
        String owner = "git/jbredwards/fluidlogged_api/api/util/FluidState";
        MethodNode ofState = findMethod(node, "of", "of",
                "(Lnet/minecraft/block/state/IBlockState;)L" + owner + ";");
        ofState.instructions.insert(list(
                new VarInsnNode(Opcodes.ALOAD, 0),
                new MethodInsnNode(Opcodes.INVOKESTATIC, GAMEPLAY_HOOKS,
                        "fluidloggedApiFluidState",
                        "(Lnet/minecraft/block/state/IBlockState;)"
                                + "Lnet/minecraft/block/state/IBlockState;", false),
                new VarInsnNode(Opcodes.ASTORE, 0)));
        MethodNode predicate = findMethod(node, "lambda$buildFluidLevelLookup$0",
                "lambda$buildFluidLevelLookup$0",
                "(Lnet/minecraft/block/state/IBlockState;)Z");
        int patched = 0;
        for (AbstractInsnNode instruction = predicate.instructions.getFirst(); instruction != null;
                instruction = instruction.getNext()) {
            if (!(instruction instanceof MethodInsnNode)) {
                continue;
            }
            MethodInsnNode call = (MethodInsnNode) instruction;
            if (call.getOpcode() != Opcodes.INVOKEVIRTUAL || !owner.equals(call.owner)
                    || !"getLevel".equals(call.name) || !"()I".equals(call.desc)) {
                continue;
            }
            LabelNode nonEmpty = new LabelNode();
            predicate.instructions.insertBefore(call, list(
                    new InsnNode(Opcodes.DUP),
                    new MethodInsnNode(Opcodes.INVOKEVIRTUAL, owner, "isEmpty", "()Z", false),
                    new JumpInsnNode(Opcodes.IFEQ, nonEmpty),
                    new InsnNode(Opcodes.POP),
                    new InsnNode(Opcodes.ICONST_0),
                    new InsnNode(Opcodes.IRETURN),
                    nonEmpty,
                    new FrameNode(Opcodes.F_SAME1, 0, null, 1, new Object[] {owner})));
            patched++;
        }
        require(patched == 1,
                "Expected one Fluidlogged API fluid-level predicate call, patched " + patched);
        LOGGER.info("Patched Fluidlogged API mixed-state fluid lookup");
        return write(node);
    }

    public static byte[] transformLycanitesRandomSpawnLocation(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode randomY = findMethod(node, "getRandomYCoord", "getRandomYCoord",
                "(Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;)I");
        int patchedLowerBound = 0;
        for (AbstractInsnNode instruction = randomY.instructions.getFirst(); instruction != null;
                instruction = instruction.getNext()) {
            if (!(instruction instanceof MethodInsnNode)) {
                continue;
            }
            MethodInsnNode call = (MethodInsnNode) instruction;
            if (call.getOpcode() != Opcodes.INVOKESTATIC
                    || !"java/lang/Math".equals(call.owner)
                    || !"max".equals(call.name) || !"(II)I".equals(call.desc)) {
                continue;
            }
            AbstractInsnNode lowerBound = previousReal(call);
            if (!isIntConstant(lowerBound, 0)) {
                continue;
            }
            randomY.instructions.insertBefore(lowerBound, list(
                    new VarInsnNode(Opcodes.ALOAD, 1),
                    new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "minY",
                            "(Lnet/minecraft/world/World;)I", false)));
            randomY.instructions.remove(lowerBound);
            patchedLowerBound++;
        }
        require(patchedLowerBound == 1,
                "Expected one Lycanites random-spawn lower bound, patched " + patchedLowerBound);

        MethodNode ground = findMethod(node, "posHasGround", "posHasGround",
                "(Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;)Z");
        int patchedFloorCheck = 0;
        for (AbstractInsnNode instruction = ground.instructions.getFirst(); instruction != null;
                instruction = instruction.getNext()) {
            if (!(instruction instanceof JumpInsnNode)
                    || instruction.getOpcode() != Opcodes.IFNE) {
                continue;
            }
            AbstractInsnNode getY = previousReal(instruction);
            if (!(getY instanceof MethodInsnNode)) {
                continue;
            }
            MethodInsnNode getYCall = (MethodInsnNode) getY;
            if (getYCall.getOpcode() != Opcodes.INVOKEVIRTUAL
                    || !"net/minecraft/util/math/BlockPos".equals(getYCall.owner)
                    || !("getY".equals(getYCall.name) || "func_177956_o".equals(getYCall.name))
                    || !"()I".equals(getYCall.desc)) {
                continue;
            }
            JumpInsnNode jump = (JumpInsnNode) instruction;
            ground.instructions.insertBefore(instruction, list(
                    new VarInsnNode(Opcodes.ALOAD, 1),
                    new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "minY",
                            "(Lnet/minecraft/world/World;)I", false),
                    new JumpInsnNode(Opcodes.IF_ICMPNE, jump.label)));
            ground.instructions.remove(instruction);
            patchedFloorCheck++;
        }
        require(patchedFloorCheck == 1,
                "Expected one Lycanites ground-floor check, patched " + patchedFloorCheck);
        LOGGER.info("Patched Lycanites custom spawn locations for extended world height");
        return write(node);
    }

    public static byte[] transformTaigaGenerator(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode method = findMethod(node, "generateOreDescending", "generateOreDescending",
                "(Ljava/util/List;Lnet/minecraft/block/state/IBlockState;Ljava/util/Random;"
                        + "II Lnet/minecraft/world/World;III)V".replace(" ", ""));
        method.instructions.insert(list(
                new VarInsnNode(Opcodes.ALOAD, 1),
                new VarInsnNode(Opcodes.ALOAD, 5),
                new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "beginTaigaEezoWorldgen",
                        "(Lnet/minecraft/block/state/IBlockState;Lnet/minecraft/world/World;)V",
                        false),
                new VarInsnNode(Opcodes.ILOAD, 7),
                new VarInsnNode(Opcodes.ALOAD, 1),
                new VarInsnNode(Opcodes.ALOAD, 5),
                new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "adjustTaigaEezoMinY",
                        "(ILnet/minecraft/block/state/IBlockState;Lnet/minecraft/world/World;)I",
                        false),
                new VarInsnNode(Opcodes.ISTORE, 7),
                new VarInsnNode(Opcodes.ILOAD, 8),
                new VarInsnNode(Opcodes.ALOAD, 1),
                new VarInsnNode(Opcodes.ALOAD, 5),
                new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "adjustTaigaEezoMaxY",
                        "(ILnet/minecraft/block/state/IBlockState;Lnet/minecraft/world/World;)I",
                        false),
                new VarInsnNode(Opcodes.ISTORE, 8)));
        int returns = 0;
        for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null;
                instruction = instruction.getNext()) {
            if (instruction.getOpcode() != Opcodes.RETURN) {
                continue;
            }
            method.instructions.insertBefore(instruction, new MethodInsnNode(
                    Opcodes.INVOKESTATIC, HOOKS, "endExtendedWorldgenHeight", "()V", false));
            returns++;
        }
        require(returns == 1,
                "Expected one TAIGA descending-ore return, patched " + returns);
        LOGGER.info("Patched TAIGA zero-ore generation for extended world height");
        return write(node);
    }

    public static byte[] transformHbmBedrockOre(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode spawning = findMethodByName(node, "checkSpawningConditions");
        int originY = patchHbmOriginY(spawning);
        require(originY == 1, "Expected one HBM bedrock-ore origin Y, patched " + originY);

        MethodNode generation = findMethodByName(node, "executeOriginalLogic");
        int positions = patchHbmMutableSetPosY(generation, 1);
        require(positions == 2, "Expected two HBM bedrock-ore Y positions, patched " + positions);
        LOGGER.info("Patched HBM bedrock ore generation for extended world height");
        return write(node);
    }

    public static byte[] transformHbmBedrockOilDeposit(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode generation = findMethodByName(node, "postGenerate");
        int positions = patchHbmMutableSetPosY(generation, 1);
        require(positions == 1, "Expected one HBM bedrock-oil Y position, patched " + positions);
        LOGGER.info("Patched HBM bedrock oil generation for extended world height");
        return write(node);
    }

    public static int patchHbmOriginY(MethodNode method) {
        int patched = 0;
        for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null;
                instruction = instruction.getNext()) {
            if (!(instruction instanceof MethodInsnNode)) {
                continue;
            }
            MethodInsnNode call = (MethodInsnNode) instruction;
            if (call.getOpcode() != Opcodes.INVOKESTATIC
                    || !"com/hbm/lib/Library".equals(call.owner)
                    || !"getBlockPosY".equals(call.name)
                    || !"(J)I".equals(call.desc)) {
                continue;
            }
            method.instructions.insert(call, list(
                    new VarInsnNode(Opcodes.ALOAD, 1),
                    new InsnNode(Opcodes.SWAP),
                    new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "hbmBedrockY",
                            "(Lnet/minecraft/world/World;I)I", false)));
            patched++;
        }
        return patched;
    }

    public static int patchHbmMutableSetPosY(MethodNode method, int worldLocal) {
        int patched = 0;
        for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null;
                instruction = instruction.getNext()) {
            if (!(instruction instanceof MethodInsnNode)) {
                continue;
            }
            MethodInsnNode call = (MethodInsnNode) instruction;
            if (!isHbmMutableSetPos(call)) {
                continue;
            }
            AbstractInsnNode z = previousReal(call);
            AbstractInsnNode y = previousReal(z);
            if (y == null) {
                continue;
            }
            method.instructions.insertBefore(y, new VarInsnNode(Opcodes.ALOAD, worldLocal));
            method.instructions.insert(y, new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS,
                    "hbmBedrockY", "(Lnet/minecraft/world/World;I)I", false));
            patched++;
        }
        return patched;
    }

    public static boolean isHbmMutableSetPos(MethodInsnNode call) {
        boolean deobfuscatedOwner = "net/minecraft/util/math/BlockPos$MutableBlockPos".equals(call.owner)
                && ("(III)Lnet/minecraft/util/math/BlockPos$MutableBlockPos;".equals(call.desc)
                        || "(III)Lnet/minecraft/util/math/BlockPos;".equals(call.desc));
        boolean obfuscatedOwner = "et".equals(call.owner) && "(III)Let;".equals(call.desc);
        return call.getOpcode() == Opcodes.INVOKEVIRTUAL
                && (deobfuscatedOwner || obfuscatedOwner)
                && ("setPos".equals(call.name) || "func_181079_c".equals(call.name)
                        || "a".equals(call.name));
    }

    public static byte[] transformLycanitesBlockSpawnLocation(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode positions = findMethod(node, "getSpawnPositions", "getSpawnPositions",
                "(Lnet/minecraft/world/World;Lnet/minecraft/entity/player/EntityPlayer;"
                        + "Lnet/minecraft/util/math/BlockPos;)Ljava/util/List;");
        int patched = 0;
        for (AbstractInsnNode instruction = positions.instructions.getFirst(); instruction != null;
                instruction = instruction.getNext()) {
            if (!isIntConstant(instruction, 0)) {
                continue;
            }
            AbstractInsnNode store = nextReal(instruction);
            if (!(store instanceof VarInsnNode) || store.getOpcode() != Opcodes.ISTORE) {
                continue;
            }
            AbstractInsnNode loadThis = nextReal(store);
            AbstractInsnNode yMinField = nextReal(loadThis);
            if (!(loadThis instanceof VarInsnNode) || loadThis.getOpcode() != Opcodes.ALOAD
                    || ((VarInsnNode) loadThis).var != 0
                    || !(yMinField instanceof FieldInsnNode)
                    || yMinField.getOpcode() != Opcodes.GETFIELD
                    || !"I".equals(((FieldInsnNode) yMinField).desc)
                    || !"yMin".equals(((FieldInsnNode) yMinField).name)) {
                continue;
            }
            positions.instructions.insertBefore(instruction, list(
                    new VarInsnNode(Opcodes.ALOAD, 1),
                    new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "minY",
                            "(Lnet/minecraft/world/World;)I", false)));
            positions.instructions.remove(instruction);
            patched++;
        }
        require(patched == 1,
                "Expected one Lycanites block-spawn lower bound, patched " + patched);
        LOGGER.info("Patched Lycanites block-based spawn locations for extended world height");
        return write(node);
    }

    public static byte[] transformWeather2StormObject(byte[] basicClass) {
        ClassNode node = read(basicClass);
        require("weather2/weathersystem/storm/StormObject".equals(node.name),
                "Unexpected Weather2 storm class");
        MethodNode method = findMethod(node, "tickProgression", "tickProgression", "()V");
        int patched = 0;
        for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null;
                instruction = instruction.getNext()) {
            if (!(instruction instanceof MethodInsnNode)) {
                continue;
            }
            MethodInsnNode call = (MethodInsnNode) instruction;
            if (call.getOpcode() != Opcodes.INVOKEVIRTUAL
                    || !"net/minecraft/world/World".equals(call.owner)
                    || !"(Lnet/minecraft/util/math/BlockPos;)Lnet/minecraft/block/state/IBlockState;"
                            .equals(call.desc)
                    || !("getBlockState".equals(call.name) || "func_180495_p".equals(call.name))) {
                continue;
            }
            call.setOpcode(Opcodes.INVOKESTATIC);
            call.owner = WEATHER2_HOOKS;
            call.name = "getLoadedBlockState";
            call.desc = "(Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;)"
                    + "Lnet/minecraft/block/state/IBlockState;";
            call.itf = false;
            patched++;
        }
        require(patched == 1,
                "Expected one Weather2 storm block-state lookup, patched " + patched);
        LOGGER.info("Patched Weather2 storm sampling to avoid synchronous FFD chunk generation");
        return write(node);
    }

    public static byte[] transformYungMineshaftPiece(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode method = findMethod(node, "generateLeg", "generateLeg",
                "(Lnet/minecraft/world/World;Ljava/util/Random;"
                        + "Lnet/minecraft/world/gen/structure/StructureBoundingBox;II"
                        + "Lcom/yungnickyoung/minecraft/bettermineshafts/util/BlockSetSelector;)V");
        int patched = 0;
        for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null;
                instruction = instruction.getNext()) {
            if (!(instruction instanceof JumpInsnNode)
                    || instruction.getOpcode() != Opcodes.IFLE) {
                continue;
            }
            AbstractInsnNode previous = previousReal(instruction);
            if (!(previous instanceof MethodInsnNode)
                    || !"(I)I".equals(((MethodInsnNode) previous).desc)) {
                continue;
            }
            method.instructions.insertBefore(instruction, list(
                    new VarInsnNode(Opcodes.ALOAD, 1),
                    new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "minY",
                            "(Lnet/minecraft/world/World;)I", false)));
            JumpInsnNode branch = (JumpInsnNode) instruction;
            method.instructions.set(instruction,
                    new JumpInsnNode(Opcodes.IF_ICMPLE, branch.label));
            patched++;
        }
        require(patched == 1, "Expected one YUNG mineshaft leg lower bound, patched " + patched);
        LOGGER.info("Patched YUNG mineshaft leg lower build-height bound");
        return write(node);
    }

    public static byte[] transformDeadlyWorldConfigProperty(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode method = findMethod(node, "cprop", "cprop",
                "(Ljava/lang/String;ILjava/lang/String;[I)"
                        + "Lnet/minecraftforge/common/config/Property;");
        int patched = 0;
        for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null;
                instruction = instruction.getNext()) {
            if (!(instruction instanceof MethodInsnNode)) {
                continue;
            }
            MethodInsnNode call = (MethodInsnNode) instruction;
            if (call.getOpcode() != Opcodes.INVOKEVIRTUAL
                    || !"net/minecraftforge/common/config/Configuration".equals(call.owner)
                    || !"get".equals(call.name)
                    || !"(Ljava/lang/String;Ljava/lang/String;ILjava/lang/String;II)"
                            .concat("Lnet/minecraftforge/common/config/Property;")
                            .equals(call.desc)) {
                continue;
            }
            call.setOpcode(Opcodes.INVOKESTATIC);
            call.owner = HOOKS;
            call.name = "deadlyWorldHeightProperty";
            call.desc = "(Lnet/minecraftforge/common/config/Configuration;"
                    + "Ljava/lang/String;Ljava/lang/String;ILjava/lang/String;II)"
                    + "Lnet/minecraftforge/common/config/Property;";
            call.itf = false;
            patched++;
        }
        require(patched == 1, "Expected one Deadly World height config range, patched " + patched);
        LOGGER.info("Patched Deadly World configured height lower bounds");
        return write(node);
    }

    public static byte[] transformDeadlyWorldFeatureGenerator(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode pre = findMethod(node, "prePopulateChunk", "prePopulateChunk",
                "(Lnet/minecraftforge/event/terraingen/PopulateChunkEvent$Pre;)V");
        MethodNode post = findMethod(node, "postPopulateChunk", "postPopulateChunk",
                "(Lnet/minecraftforge/event/terraingen/PopulateChunkEvent$Post;)V");
        int patched = wrapDeadlyWorldEvent(pre,
                "net/minecraftforge/event/terraingen/PopulateChunkEvent")
                + wrapDeadlyWorldEvent(post,
                        "net/minecraftforge/event/terraingen/PopulateChunkEvent");
        require(patched == 2, "Expected two Deadly World feature event scopes, patched " + patched);
        LOGGER.info("Patched Deadly World feature generation for extended height");
        return write(node);
    }

    public static byte[] transformDeadlyWorldOreGenerator(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode pre = findMethod(node, "preOreGen", "preOreGen",
                "(Lnet/minecraftforge/event/terraingen/DecorateBiomeEvent$Pre;)V");
        MethodNode post = findMethod(node, "postOreGen", "postOreGen",
                "(Lnet/minecraftforge/event/terraingen/DecorateBiomeEvent$Post;)V");
        int patched = wrapDeadlyWorldEvent(pre,
                "net/minecraftforge/event/terraingen/DecorateBiomeEvent")
                + wrapDeadlyWorldEvent(post,
                        "net/minecraftforge/event/terraingen/DecorateBiomeEvent");
        require(patched == 2, "Expected two Deadly World ore event scopes, patched " + patched);
        LOGGER.info("Patched Deadly World ore generation for extended height");
        return write(node);
    }

    public static int wrapDeadlyWorldEvent(MethodNode method, String eventOwner) {
        method.instructions.insert(list(
                new VarInsnNode(Opcodes.ALOAD, 1),
                new MethodInsnNode(Opcodes.INVOKEVIRTUAL, eventOwner, "getWorld",
                        "()Lnet/minecraft/world/World;", false),
                new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "beginDeadlyWorldGeneration",
                        "(Lnet/minecraft/world/World;)V", false)));
        int returns = 0;
        for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null;
                instruction = instruction.getNext()) {
            if (instruction.getOpcode() != Opcodes.RETURN) {
                continue;
            }
            method.instructions.insertBefore(instruction, list(
                    new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS,
                            "endExtendedWorldgenHeight", "()V", false)));
            returns++;
        }
        require(returns == 1, "Expected one Deadly World event return, patched " + returns);
        return 1;
    }

    public static byte[] transformDeadlyWorldFloorFeature(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode method = findMethod(node, "generate", "generate",
                "(Lfathertoast/deadlyworld/config/Config;"
                        + "Lfathertoast/deadlyworld/config/TargetBlock$TargetMap;"
                        + "Lnet/minecraft/world/World;Ljava/util/Random;"
                        + "Lnet/minecraft/util/math/BlockPos;)Lnet/minecraft/util/math/BlockPos;");
        method.instructions.insert(list(
                new VarInsnNode(Opcodes.ALOAD, 3),
                new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "beginDeadlyWorldGeneration",
                        "(Lnet/minecraft/world/World;)V", false)));
        int patched = 0;
        for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null;
                instruction = instruction.getNext()) {
            if (!isIntConstant(instruction, 5)) {
                continue;
            }
            AbstractInsnNode previous = previousReal(instruction);
            AbstractInsnNode branch = nextReal(instruction);
            if (!(previous instanceof MethodInsnNode)
                    || !isBlockPosCoordinateGetter(previous)
                    || !(branch instanceof JumpInsnNode)
                    || branch.getOpcode() != Opcodes.IF_ICMPLE) {
                continue;
            }
            method.instructions.insertBefore(instruction, list(
                    new VarInsnNode(Opcodes.ALOAD, 3),
                    new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "deadlyWorldFloorMinY",
                            "(Lnet/minecraft/world/World;)I", false)));
            method.instructions.remove(instruction);
            patched++;
        }
        int returns = 0;
        for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null;
                instruction = instruction.getNext()) {
            if (instruction.getOpcode() != Opcodes.ARETURN) {
                continue;
            }
            method.instructions.insertBefore(instruction, list(
                    new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS,
                            "endExtendedWorldgenHeight", "()V", false)));
            returns++;
        }
        require(patched == 1, "Expected one Deadly World floor scan lower bound, patched " + patched);
        require(returns == 2, "Expected two Deadly World floor-feature returns, patched " + returns);
        LOGGER.info("Patched Deadly World floor-feature lower build-height bound");
        return write(node);
    }

    public static byte[] transformCorpseEntity(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode create = findMethod(node, "createFromDeath", "createFromDeath",
                "(Lnet/minecraft/entity/player/EntityPlayer;Lde/maxhenkel/corpse/Death;)"
                        + "Lde/maxhenkel/corpse/entities/EntityCorpse;");
        int createPatched = 0;
        for (AbstractInsnNode instruction = create.instructions.getFirst(); instruction != null;) {
            AbstractInsnNode next = instruction.getNext();
            if (instruction.getOpcode() == Opcodes.DCONST_0) {
                create.instructions.insertBefore(instruction, list(
                        new VarInsnNode(Opcodes.ALOAD, 0),
                        new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "corpseMinY",
                                "(Lnet/minecraft/entity/Entity;)D", false)));
                create.instructions.remove(instruction);
                createPatched++;
            }
            instruction = next;
        }
        require(createPatched == 2,
                "Expected two Corpse creation lower bounds, patched " + createPatched);

        MethodNode update = findMethod(node, "onUpdate", "func_70071_h_", "()V");
        int comparePatched = 0;
        int teleportPatched = 0;
        for (AbstractInsnNode instruction = update.instructions.getFirst(); instruction != null;) {
            AbstractInsnNode next = instruction.getNext();
            if (instruction.getOpcode() == Opcodes.DCONST_0) {
                AbstractInsnNode previous = previousReal(instruction);
                AbstractInsnNode following = nextReal(instruction);
                boolean positionComparison = previous instanceof FieldInsnNode
                        && previous.getOpcode() == Opcodes.GETFIELD
                        && "D".equals(((FieldInsnNode) previous).desc)
                        && following != null
                        && (following.getOpcode() == Opcodes.DCMPG
                                || following.getOpcode() == Opcodes.DCMPL);
                boolean teleportY = previous instanceof FieldInsnNode
                        && previous.getOpcode() == Opcodes.GETFIELD
                        && "D".equals(((FieldInsnNode) previous).desc)
                        && following != null && following.getOpcode() == Opcodes.ALOAD;
                if (positionComparison || teleportY) {
                    update.instructions.insertBefore(instruction, list(
                            new VarInsnNode(Opcodes.ALOAD, 0),
                            new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "corpseMinY",
                                    "(Lnet/minecraft/entity/Entity;)D", false)));
                    update.instructions.remove(instruction);
                    if (positionComparison) {
                        comparePatched++;
                    } else {
                        teleportPatched++;
                    }
                }
            }
            instruction = next;
        }
        require(comparePatched == 2,
                "Expected two Corpse update lower-bound comparisons, patched " + comparePatched);
        require(teleportPatched == 1,
                "Expected one Corpse update lower-bound teleport, patched " + teleportPatched);
        LOGGER.info("Patched Corpse negative-height placement and updates");
        return write(node);
    }

    public static void repairMixedHeightOverrides(Object target) {
        ClassNode node = (ClassNode) target;
        if ("net/minecraft/block/Block".equals(node.name)) {
            for (MethodNode method : node.methods) {
                if (isMergedFrom(method, "org.dimdev.jeid.mixin.core.misc.MixinBlock")) {
                    MethodNode getStateId = findMethod(node, "getStateId", "func_176210_f",
                            "(Lnet/minecraft/block/state/IBlockState;)I");
                    patchStateIdReturns(getStateId);
                    break;
                }
            }
        } else if ("net/minecraft/world/World".equals(node.name)) {
            MethodNode method = findMethodOptional(node, "isOutsideBuildHeight", "func_189509_E",
                    "(Lnet/minecraft/util/math/BlockPos;)Z");
            if (method != null && isMergedFrom(method,
                    "github.kasuminova.stellarcore.mixin.minecraft.world_pos_judgement.MixinWorld")) {
                replace(method, list(new VarInsnNode(Opcodes.ALOAD, 0),
                        new VarInsnNode(Opcodes.ALOAD, 1),
                        new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "isOutsideBuildHeight",
                                "(Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;)Z", false),
                        new InsnNode(Opcodes.IRETURN)));
                LOGGER.info("Restored extended-height bounds after StellarCore mixins");
            }
        } else if ("net/minecraft/world/chunk/Chunk".equals(node.name)) {
            MethodNode method = findMethodOptional(node, "getBlockState", "func_186032_a",
                    "(III)Lnet/minecraft/block/state/IBlockState;");
            if (method != null && isMergedFrom(method,
                    "org.embeddedt.vintagefix.mixin.chunk_access.ChunkMixin")) {
                replace(method, list(new VarInsnNode(Opcodes.ALOAD, 0),
                        new VarInsnNode(Opcodes.ILOAD, 1), new VarInsnNode(Opcodes.ILOAD, 2),
                        new VarInsnNode(Opcodes.ILOAD, 3),
                        new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "getBlockState",
                                "(Lnet/minecraft/world/chunk/Chunk;III)Lnet/minecraft/block/state/IBlockState;",
                                false), new InsnNode(Opcodes.ARETURN)));
                LOGGER.info("Restored extended-height block access after VintageFix mixins");
            }
        }
    }

    public static boolean isMergedFrom(MethodNode method, String mixin) {
        AnnotationNode annotation = findAnnotation(method.visibleAnnotations,
                "Lorg/spongepowered/asm/mixin/transformer/meta/MixinMerged;");
        if (annotation == null) annotation = findAnnotation(method.invisibleAnnotations,
                "Lorg/spongepowered/asm/mixin/transformer/meta/MixinMerged;");
        if (annotation == null || annotation.values == null) return false;
        Object[] fields = annotation.values instanceof ObjectArrayList
                ? ((ObjectArrayList<?>) annotation.values).elements() : null;
        for (int index = 0, limit = annotation.values.size(); index + 1 < limit; index += 2) {
            if ("mixin".equals((fields == null ? annotation.values.get(index) : fields[index]))) {
                return mixin.equals((fields == null ? annotation.values.get(index + 1) : fields[index + 1]));
            }
        }
        return false;
    }

    public static boolean hasStellarCoreHeightOverwrite(URL mixinClass) {
        try (InputStream input = mixinClass.openStream()) {
            ClassNode node = new ClassNode(Opcodes.ASM5);
            new ClassReader(input).accept(node, ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG
                    | ClassReader.SKIP_FRAMES);
            return findStellarCoreHeightOverwrite(node) != null;
        } catch (IOException | IllegalArgumentException exception) {
            LOGGER.warn("Could not inspect StellarCore world-position mixin", exception);
            return true;
        }
    }

    public static MethodNode findStellarCoreHeightOverwrite(ClassNode node) {
        MethodNode method = findMethodOptional(node, "isOutsideBuildHeight", "func_189509_E",
                "(Lnet/minecraft/util/math/BlockPos;)Z");
        return method != null && findAnnotation(method.visibleAnnotations,
                "Lorg/spongepowered/asm/mixin/Overwrite;") != null ? method : null;
    }

    public static byte[] transformStellarCoreWorldPosMixin(byte[] basicClass) {
        ClassNode node = read(basicClass);
        require("github/kasuminova/stellarcore/mixin/minecraft/world_pos_judgement/MixinWorld"
                        .equals(node.name),
                "Unexpected StellarCore world-position mixin class");
        MethodNode overwrite = findStellarCoreHeightOverwrite(node);
        if (overwrite == null) return basicClass;
        replace(overwrite, list(
                new VarInsnNode(Opcodes.ALOAD, 0),
                new TypeInsnNode(Opcodes.CHECKCAST,
                        "net/minecraft/world/World"),
                new VarInsnNode(Opcodes.ALOAD, 1),
                new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "isOutsideBuildHeight",
                        "(Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;)Z", false),
                new InsnNode(Opcodes.IRETURN)));
        LOGGER.info("Patched StellarCore world-position bounds for extended height");
        return write(node);
    }

    public static byte[] transformVintageFixChunkMixin(byte[] basicClass) {
        ClassNode node = read(basicClass);
        require("org/embeddedt/vintagefix/mixin/chunk_access/ChunkMixin".equals(node.name),
                "Unexpected VintageFix ChunkMixin class");
        replace(findMethod(node, "getBlockState", "func_186032_a",
                "(III)Lnet/minecraft/block/state/IBlockState;"), list(
                new VarInsnNode(Opcodes.ALOAD, 0),
                new TypeInsnNode(Opcodes.CHECKCAST,
                        "net/minecraft/world/chunk/Chunk"),
                new VarInsnNode(Opcodes.ILOAD, 1),
                new VarInsnNode(Opcodes.ILOAD, 2),
                new VarInsnNode(Opcodes.ILOAD, 3),
                new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "getBlockState",
                        "(Lnet/minecraft/world/chunk/Chunk;III)Lnet/minecraft/block/state/IBlockState;",
                        false),
                new InsnNode(Opcodes.ARETURN)));
        LOGGER.info("Patched VintageFix 0.7.0 ChunkMixin for FFD height storage");
        return write(node);
    }

    public static byte[] transformNothiriumWorldUtil(byte[] basicClass) {
        ClassNode node = read(basicClass);
        require("meldexun/nothirium/mc/util/WorldUtil".equals(node.name),
                "Unexpected Nothirium WorldUtil class");
        replace(findMethod(node, "getSection", "getSection",
                "(Lnet/minecraft/world/World;III)Lnet/minecraft/world/chunk/storage/ExtendedBlockStorage;"),
                list(
                        new VarInsnNode(Opcodes.ALOAD, 0),
                        new VarInsnNode(Opcodes.ILOAD, 1),
                        new VarInsnNode(Opcodes.ILOAD, 2),
                        new VarInsnNode(Opcodes.ILOAD, 3),
                        new MethodInsnNode(Opcodes.INVOKESTATIC, CLIENT_HOOKS,
                                "getNothiriumSection",
                                "(Lnet/minecraft/world/World;III)Lnet/minecraft/world/chunk/storage/ExtendedBlockStorage;",
                                false),
                        new InsnNode(Opcodes.ARETURN)));
        LOGGER.info("Patched Nothirium WorldUtil section lookup for signed height");
        return write(node);
    }

    public static byte[] transformNothiriumRenderChunk(byte[] basicClass) {
        ClassNode node = read(basicClass);
        require("meldexun/nothirium/mc/renderer/chunk/RenderChunk".equals(node.name),
                "Unexpected Nothirium RenderChunk class");
        LabelNode outsideWorld = new LabelNode();
        replace(findMethod(node, "markDirty", "markDirty", "()V"),
                list(new VarInsnNode(Opcodes.ALOAD, 0),
                        new MethodInsnNode(Opcodes.INVOKEVIRTUAL, node.name,
                                "getSectionY", "()I", false),
                        new MethodInsnNode(Opcodes.INVOKESTATIC, CLIENT_HOOKS,
                                "isNothiriumSectionInWorld", "(I)Z", false),
                        new JumpInsnNode(Opcodes.IFEQ, outsideWorld),
                        new VarInsnNode(Opcodes.ALOAD, 0),
                        new MethodInsnNode(Opcodes.INVOKESPECIAL,
                                "meldexun/nothirium/renderer/chunk/AbstractRenderChunk",
                                "markDirty", "()V", false),
                        new InsnNode(Opcodes.RETURN),
                        outsideWorld,
                        new FrameNode(Opcodes.F_SAME, 0, null, 0, null),
                        new VarInsnNode(Opcodes.ALOAD, 0),
                        new MethodInsnNode(Opcodes.INVOKEVIRTUAL, node.name,
                                "getVisibility", "()Lmeldexun/nothirium/util/VisibilitySet;", false),
                        new MethodInsnNode(Opcodes.INVOKEVIRTUAL,
                                "meldexun/nothirium/util/VisibilitySet",
                                "setAllVisible", "()V", false),
                        new InsnNode(Opcodes.RETURN)));
        LOGGER.info("Patched Nothirium RenderChunk dirty marking for signed height");
        return write(node);
    }

    public static byte[] transformNothiriumRenderManager(byte[] basicClass) {
        ClassNode node = read(basicClass);
        require("meldexun/nothirium/mc/renderer/ChunkRenderManager".equals(node.name),
                "Unexpected Nothirium ChunkRenderManager class");
        MethodNode allChanged = findMethod(node, "allChanged", "allChanged", "()V");
        int patchedInit = 0;
        for (AbstractInsnNode instruction = allChanged.instructions.getFirst(); instruction != null;
                instruction = instruction.getNext()) {
            if (!(instruction instanceof MethodInsnNode)
                    || instruction.getOpcode() != Opcodes.INVOKEINTERFACE
                    || !"init".equals(((MethodInsnNode) instruction).name)
                    || !"(III)V".equals(((MethodInsnNode) instruction).desc)) {
                continue;
            }
            AbstractInsnNode zLoad = previousReal(instruction);
            AbstractInsnNode yLoad = previousReal(zLoad);
            AbstractInsnNode xLoad = previousReal(yLoad);
            require(xLoad instanceof VarInsnNode && yLoad instanceof VarInsnNode
                            && zLoad instanceof VarInsnNode
                            && xLoad.getOpcode() == Opcodes.ILOAD
                            && yLoad.getOpcode() == Opcodes.ILOAD
                            && zLoad.getOpcode() == Opcodes.ILOAD,
                    "Unexpected Nothirium render-grid init shape");
            int renderDistanceLocal = ((VarInsnNode) xLoad).var;
            InsnList replacement = list(
                    new VarInsnNode(Opcodes.ILOAD, renderDistanceLocal),
                    new MethodInsnNode(Opcodes.INVOKESTATIC, CLIENT_HOOKS,
                            "nothiriumVerticalRenderDistance", "(I)I", false));
            allChanged.instructions.insertBefore(yLoad, replacement);
            allChanged.instructions.remove(yLoad);
            patchedInit++;
            break;
        }
        require(patchedInit == 1, "Expected one Nothirium render-grid init, patched " + patchedInit);

        replace(findMethod(node, "totalSections", "totalSections", "()I"),
                list(new MethodInsnNode(Opcodes.INVOKESTATIC,
                                "net/minecraft/client/Minecraft", "func_71410_x",
                                "()Lnet/minecraft/client/Minecraft;", false),
                        new FieldInsnNode(Opcodes.GETFIELD, "net/minecraft/client/Minecraft",
                                "field_71474_y",
                                "Lnet/minecraft/client/settings/GameSettings;"),
                        new FieldInsnNode(Opcodes.GETFIELD,
                                "net/minecraft/client/settings/GameSettings",
                                "field_151451_c", "I"),
                        new MethodInsnNode(Opcodes.INVOKESTATIC, CLIENT_HOOKS,
                                "nothiriumTotalSections", "(I)I", false),
                        new InsnNode(Opcodes.IRETURN)));
        LOGGER.info("Patched Nothirium render-grid height and section count");
        return write(node);
    }

    public static byte[] transformNothiriumCompileTask(byte[] basicClass) {
        ClassNode node = read(basicClass);
        require("meldexun/nothirium/mc/renderer/chunk/RenderChunkTaskCompile".equals(node.name),
                "Unexpected Nothirium RenderChunkTaskCompile class");
        MethodNode compile = findMethod(node, "compileSection", "compileSection",
                "()Lmeldexun/nothirium/api/renderer/chunk/RenderChunkTaskResult;");
        FieldInsnNode queueField = null;
        for (AbstractInsnNode instruction = compile.instructions.getFirst(); instruction != null;
                instruction = instruction.getNext()) {
            if (instruction instanceof FieldInsnNode
                    && instruction.getOpcode() == Opcodes.GETSTATIC
                    && "Ljava/util/concurrent/BlockingQueue;".equals(
                            ((FieldInsnNode) instruction).desc)) {
                queueField = (FieldInsnNode) instruction;
                break;
            }
        }
        require(queueField != null, "Missing Nothirium compile buffer queue");
        LabelNode permitAcquired = new LabelNode();
        compile.instructions.insertBefore(queueField, list(
                new MethodInsnNode(Opcodes.INVOKESTATIC, CLIENT_HOOKS,
                        "acquireNothiriumBufferPermit", "()Z", false),
                new JumpInsnNode(Opcodes.IFNE, permitAcquired),
                new FieldInsnNode(Opcodes.GETSTATIC,
                        "meldexun/nothirium/api/renderer/chunk/RenderChunkTaskResult",
                        "CANCELLED",
                        "Lmeldexun/nothirium/api/renderer/chunk/RenderChunkTaskResult;"),
                new InsnNode(Opcodes.ARETURN),
                permitAcquired,
                new FrameNode(Opcodes.F_SAME, 0, null, 0, null)));

        MethodNode freeBuffer = findMethod(node, "freeBuffer", "freeBuffer",
                "(Lnet/minecraft/client/renderer/RegionRenderCacheBuilder;)V");
        int patchedRelease = 0;
        for (AbstractInsnNode instruction = freeBuffer.instructions.getFirst(); instruction != null;
                instruction = instruction.getNext()) {
            if (!(instruction instanceof MethodInsnNode)
                    || !"java/util/concurrent/BlockingQueue".equals(
                            ((MethodInsnNode) instruction).owner)
                    || !"add".equals(((MethodInsnNode) instruction).name)
                    || !"(Ljava/lang/Object;)Z".equals(((MethodInsnNode) instruction).desc)) {
                continue;
            }
            MethodInsnNode replacement = (MethodInsnNode) instruction;
            replacement.setOpcode(Opcodes.INVOKESTATIC);
            replacement.owner = CLIENT_HOOKS;
            replacement.name = "releaseNothiriumBuffer";
            replacement.desc = "(Ljava/util/concurrent/BlockingQueue;"
                    + "Lnet/minecraft/client/renderer/RegionRenderCacheBuilder;)V";
            replacement.itf = false;
            AbstractInsnNode pop = nextReal(replacement);
            require(pop != null && pop.getOpcode() == Opcodes.POP,
                    "Missing Nothirium buffer queue result discard");
            freeBuffer.instructions.remove(pop);
            patchedRelease++;
        }
        require(patchedRelease == 1,
                "Expected one Nothirium compile buffer release, patched " + patchedRelease);
        LOGGER.info("Patched Nothirium compile buffers with bounded direct-memory permits");
        return write(node);
    }

    public static byte[] transformNothiriumVerticalDirection(String className,
            byte[] basicClass) {
        ClassNode node = read(basicClass);
        require(className.replace('.', '/').equals(node.name),
                "Unexpected Nothirium Direction class");
        MethodNode method = findMethod(node, "isFaceCulled", "isFaceCulled",
                "(Lmeldexun/nothirium/api/renderer/chunk/IRenderChunk;DDD)Z");
        if (className.endsWith("$1")) {
            int patched = 0;
            for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null;
                    instruction = instruction.getNext()) {
                if (instruction instanceof IntInsnNode
                        && instruction.getOpcode() == Opcodes.BIPUSH
                        && ((IntInsnNode) instruction).operand == 16) {
                    method.instructions.insertBefore(instruction,
                            new MethodInsnNode(Opcodes.INVOKESTATIC, CLIENT_HOOKS,
                                    "currentWorldMaxSectionYExclusive", "()I", false));
                    method.instructions.remove(instruction);
                    patched++;
                    break;
                }
            }
            require(patched == 1,
                    "Expected one Nothirium upper section boundary, patched " + patched);
        } else {
            int patched = 0;
            for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null;
                    instruction = instruction.getNext()) {
                if (instruction instanceof JumpInsnNode
                        && instruction.getOpcode() == Opcodes.IFGE) {
                    method.instructions.insertBefore(instruction,
                            new MethodInsnNode(Opcodes.INVOKESTATIC, CLIENT_HOOKS,
                                    "currentWorldMinSectionY", "()I", false));
                    ((JumpInsnNode) instruction).setOpcode(Opcodes.IF_ICMPGE);
                    patched++;
                    break;
                }
            }
            require(patched == 1,
                    "Expected one Nothirium lower section boundary, patched " + patched);
        }
        LOGGER.info("Patched Nothirium vertical face culling for {}", node.name);
        return write(node);
    }

    public static byte[] transformDistantHorizonsChunkWrapper(byte[] basicClass) {
        ClassNode node = read(basicClass);
        require("com/seibel/distanthorizons/common/wrappers/chunk/ChunkWrapper".equals(node.name),
                "Unexpected Distant Horizons ChunkWrapper class");
        String chunkDesc = "Lnet/minecraft/world/chunk/Chunk;";
        replace(findMethod(node, "getHeight", "getHeight", "(" + chunkDesc + ")I"),
                list(new VarInsnNode(Opcodes.ALOAD, 0),
                        new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "maxYInclusive",
                                "(" + chunkDesc + ")I", false),
                        new InsnNode(Opcodes.IRETURN)));
        replace(findMethod(node, "getInclusiveMinBuildHeight", "getInclusiveMinBuildHeight",
                        "(" + chunkDesc + ")I"),
                list(new VarInsnNode(Opcodes.ALOAD, 0),
                        new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "minY",
                                "(" + chunkDesc + ")I", false),
                        new InsnNode(Opcodes.IRETURN)));
        replace(findMethod(node, "getExclusiveMaxBuildHeight", "getExclusiveMaxBuildHeight",
                        "(" + chunkDesc + ")I"),
                list(new VarInsnNode(Opcodes.ALOAD, 0),
                        new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "maxYExclusive",
                                "(" + chunkDesc + ")I", false),
                        new InsnNode(Opcodes.IRETURN)));
        replace(findMethod(node, "getMinNonEmptyHeight", "getMinNonEmptyHeight", "()I"),
                list(new VarInsnNode(Opcodes.ALOAD, 0),
                        new FieldInsnNode(Opcodes.GETFIELD, node.name, "chunk", chunkDesc),
                        new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS,
                                "distantHorizonsMinNonEmptyHeight",
                                "(" + chunkDesc + ")I", false),
                        new InsnNode(Opcodes.IRETURN)));
        replace(findMethod(node, "getMaxNonEmptyHeight", "getMaxNonEmptyHeight", "()I"),
                list(new VarInsnNode(Opcodes.ALOAD, 0),
                        new FieldInsnNode(Opcodes.GETFIELD, node.name, "chunk", chunkDesc),
                        new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS,
                                "distantHorizonsMaxNonEmptyHeight",
                                "(" + chunkDesc + ")I", false),
                        new InsnNode(Opcodes.IRETURN)));
        replace(findMethod(node, "getChunkSectionMinHeight", "getChunkSectionMinHeight", "(I)I"),
                list(new VarInsnNode(Opcodes.ILOAD, 1),
                        new VarInsnNode(Opcodes.ALOAD, 0),
                        new FieldInsnNode(Opcodes.GETFIELD, node.name, "chunk", chunkDesc),
                        new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS,
                                "sectionBaseYForChunkIndex", "(I" + chunkDesc + ")I", false),
                        new InsnNode(Opcodes.IRETURN)));
        LOGGER.info("Patched Distant Horizons chunk height and storage ordering");
        return write(node);
    }

    public static byte[] transformDistantHorizonsLevelWrapper(String className,
            byte[] basicClass) {
        ClassNode node = read(basicClass);
        require(className.replace('.', '/').equals(node.name),
                "Unexpected Distant Horizons level wrapper class");
        FieldNode levelField = null;
        for (FieldNode field : node.fields) {
            if ("level".equals(field.name) && field.desc.startsWith("Lnet/minecraft/")) {
                levelField = field;
                break;
            }
        }
        require(levelField != null, "Missing Distant Horizons wrapped level field");
        replace(findMethod(node, "getMinHeight", "getMinHeight", "()I"),
                list(new VarInsnNode(Opcodes.ALOAD, 0),
                        new FieldInsnNode(Opcodes.GETFIELD, node.name,
                                levelField.name, levelField.desc),
                        new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "minY",
                                "(Lnet/minecraft/world/World;)I", false),
                        new InsnNode(Opcodes.IRETURN)));
        replace(findMethod(node, "getMaxHeight", "getMaxHeight", "()I"),
                list(new VarInsnNode(Opcodes.ALOAD, 0),
                        new FieldInsnNode(Opcodes.GETFIELD, node.name,
                                levelField.name, levelField.desc),
                        new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "maxYExclusive",
                                "(Lnet/minecraft/world/World;)I", false),
                        new InsnNode(Opcodes.IRETURN)));
        LOGGER.info("Patched Distant Horizons level height for {}", node.name);
        return write(node);
    }

    public static byte[] transformNetherApiChunkGenerator(byte[] basicClass) {
        ClassNode node = read(basicClass);
        int patched = 0;
        for (MethodNode method : node.methods) {
            for (AbstractInsnNode instruction = method.instructions.getFirst();
                    instruction != null; instruction = instruction.getNext()) {
                if (!(instruction instanceof MethodInsnNode)) {
                    continue;
                }
                MethodInsnNode call = (MethodInsnNode) instruction;
                if (!("getActualHeight".equals(call.name)
                        || "func_72940_L".equals(call.name))
                        || !"()I".equals(call.desc)) {
                    continue;
                }
                method.instructions.set(call, new MethodInsnNode(Opcodes.INVOKESTATIC,
                        HOOKS, "netherApiGenerationHeight",
                        "(Lnet/minecraft/world/World;)I", false));
                patched++;
            }
        }
        require(patched == 3,
                "Expected three Nether API generation-height calls, patched " + patched);
        String hooks = "xy177/farmersfuturedelight/common/world/nether/NetherApiCompat";
        MethodNode locate = findMethod(node, "getNearestStructurePos", "func_180513_a",
                "(Lnet/minecraft/world/World;Ljava/lang/String;Lnet/minecraft/util/math/BlockPos;Z)"
                        + "Lnet/minecraft/util/math/BlockPos;");
        for (AbstractInsnNode instruction : locate.instructions.toArray()) {
            if (instruction.getOpcode() != Opcodes.ARETURN) continue;
            locate.instructions.insertBefore(instruction, list(new VarInsnNode(Opcodes.ALOAD, 1),
                    new VarInsnNode(Opcodes.ALOAD, 2), new VarInsnNode(Opcodes.ALOAD, 3),
                    new VarInsnNode(Opcodes.ILOAD, 4), new MethodInsnNode(Opcodes.INVOKESTATIC, hooks,
                            "locateStructure",
                            "(Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/world/World;Ljava/lang/String;"
                                    + "Lnet/minecraft/util/math/BlockPos;Z)Lnet/minecraft/util/math/BlockPos;", false)));
        }
        MethodNode inside = findMethod(node, "isInsideStructure", "func_193414_a",
                "(Lnet/minecraft/world/World;Ljava/lang/String;Lnet/minecraft/util/math/BlockPos;)Z");
        for (AbstractInsnNode instruction : inside.instructions.toArray()) {
            if (instruction.getOpcode() != Opcodes.IRETURN) continue;
            inside.instructions.insertBefore(instruction, list(new VarInsnNode(Opcodes.ALOAD, 1),
                    new VarInsnNode(Opcodes.ALOAD, 2), new VarInsnNode(Opcodes.ALOAD, 3),
                    new MethodInsnNode(Opcodes.INVOKESTATIC, hooks, "isInsideStructure",
                            "(ZLnet/minecraft/world/World;Ljava/lang/String;Lnet/minecraft/util/math/BlockPos;)Z", false)));
        }
        interceptStructureQueries(locate, inside);
        MethodNode spawns = findMethod(node, "getPossibleCreatures", "func_177458_a",
                "(Lnet/minecraft/entity/EnumCreatureType;Lnet/minecraft/util/math/BlockPos;)Ljava/util/List;");
        int spawnCalls = 0;
        for (AbstractInsnNode instruction : spawns.instructions.toArray()) {
            if (!(instruction instanceof MethodInsnNode)) continue;
            MethodInsnNode call = (MethodInsnNode) instruction;
            if (!"net/minecraft/world/biome/Biome".equals(call.owner)
                    || !("getSpawnableList".equals(call.name) || "func_76747_a".equals(call.name))
                    || !"(Lnet/minecraft/entity/EnumCreatureType;)Ljava/util/List;".equals(call.desc)) continue;
            spawns.instructions.set(call, new MethodInsnNode(Opcodes.INVOKESTATIC, hooks, "getBiomeSpawns",
                    "(Lnet/minecraft/world/biome/Biome;Lnet/minecraft/entity/EnumCreatureType;)Ljava/util/List;", false));
            spawnCalls++;
        }
        require(spawnCalls == 1, "Expected one Nether API biome spawn-list call, patched " + spawnCalls);
        LOGGER.info("Patched Nether API generation height, FFD structure queries and biome spawns");
        return write(node);
    }

    public static byte[] transformForgeHooksClient(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode method = findMethod(node, "getSkyBlendColour", "getSkyBlendColour",
                "(Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;)I");
        LabelNode smoothBlend = new LabelNode();
        method.instructions.insertBefore(method.instructions.getFirst(), list(
                new FieldInsnNode(Opcodes.GETSTATIC, CONFIG,
                        "smoothBiomeSkyColors", "Z"),
                new JumpInsnNode(Opcodes.IFNE, smoothBlend),
                new VarInsnNode(Opcodes.ALOAD, 0),
                new VarInsnNode(Opcodes.ALOAD, 1),
                new MethodInsnNode(Opcodes.INVOKESTATIC, CLIENT_HOOKS,
                        "getDirectBiomeSkyColour",
                        "(Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;)I", false),
                new InsnNode(Opcodes.IRETURN),
                smoothBlend,
                new FrameNode(Opcodes.F_SAME, 0, null, 0, null)));
        LOGGER.info("Patched optional biome sky-color blending");
        return write(node);
    }

    public static byte[] transformBoat(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode method = findMethod(node, "checkInWater", "func_184446_u", "()Z");
        int patched = 0;
        for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null;
                instruction = instruction.getNext()) {
            if (instruction instanceof LdcInsnNode
                    && Double.valueOf(Double.MIN_VALUE).equals(((LdcInsnNode) instruction).cst)) {
                ((LdcInsnNode) instruction).cst = Double.NEGATIVE_INFINITY;
                patched++;
            }
        }
        require(patched == 1, "Expected one boat water-level sentinel, patched " + patched);
        MethodNode update = findMethod(node, "onUpdate", "func_70071_h_", "()V");
        int pickupChecks = 0;
        for (AbstractInsnNode instruction : update.instructions.toArray()) {
            if (instruction instanceof TypeInsnNode && instruction.getOpcode() == Opcodes.INSTANCEOF
                    && "net/minecraft/entity/passive/EntityWaterMob"
                            .equals(((TypeInsnNode) instruction).desc)) {
                update.instructions.insertBefore(instruction, new InsnNode(Opcodes.DUP));
                update.instructions.insert(instruction, list(new InsnNode(Opcodes.SWAP),
                        new MethodInsnNode(Opcodes.INVOKESTATIC, GAMEPLAY_HOOKS, "cannotBePickedUpByBoat",
                                "(ZLnet/minecraft/entity/Entity;)Z", false)));
                pickupChecks++;
            }
        }
        require(pickupChecks == 1, "Expected one boat automatic pickup check, patched " + pickupChecks);
        MethodNode positionRider = findMethod(node, "updatePassenger", "func_184232_k", "(Lnet/minecraft/entity/Entity;)V");
        for (AbstractInsnNode instruction : positionRider.instructions.toArray()) {
            if (instruction.getOpcode() == Opcodes.RETURN) positionRider.instructions.insertBefore(instruction,
                    list(new VarInsnNode(Opcodes.ALOAD, 0), new VarInsnNode(Opcodes.ALOAD, 1),
                            new MethodInsnNode(Opcodes.INVOKESTATIC, "xy177/farmersfuturedelight/common/entity/EntityFutureBoat",
                                    "updateVanillaPassenger", "(Lnet/minecraft/entity/item/EntityBoat;Lnet/minecraft/entity/Entity;)V", false)));
        }
        patchBoatLeashes(node, update);
        LOGGER.info("Patched boat water-level detection for negative heights");
        return write(node);
    }

    public static void patchBoatLeashes(ClassNode node, MethodNode update) {
        String hooks = "xy177/farmersfuturedelight/common/entity/FFDBoatLeashes";
        String boat = "(Lnet/minecraft/entity/item/EntityBoat;)V";
        MethodNode staticInit = findMethod(node, "<clinit>", "<clinit>", "()V");
        for (AbstractInsnNode instruction : staticInit.instructions.toArray()) {
            if (instruction.getOpcode() == Opcodes.RETURN) staticInit.instructions.insertBefore(instruction,
                    new MethodInsnNode(Opcodes.INVOKESTATIC, hooks, "registerParameter", "()V", false));
        }
        MethodNode init = findMethod(node, "entityInit", "func_70088_a", "()V");
        for (AbstractInsnNode instruction : init.instructions.toArray()) {
            if (instruction.getOpcode() == Opcodes.RETURN) init.instructions.insertBefore(instruction,
                    list(new VarInsnNode(Opcodes.ALOAD, 0), new MethodInsnNode(Opcodes.INVOKESTATIC,
                            hooks, "initBoat", boat, false)));
        }
        int tickCalls = 0;
        for (AbstractInsnNode instruction : update.instructions.toArray()) {
            if (!(instruction instanceof MethodInsnNode) || instruction.getOpcode() != Opcodes.INVOKESPECIAL) continue;
            MethodInsnNode call = (MethodInsnNode) instruction;
            if (!node.superName.equals(call.owner) || !update.name.equals(call.name) || !update.desc.equals(call.desc)) continue;
            update.instructions.insert(call, list(new VarInsnNode(Opcodes.ALOAD, 0),
                    new MethodInsnNode(Opcodes.INVOKESTATIC, hooks, "tick", boat, false)));
            tickCalls++;
        }
        require(tickCalls == 1, "Expected one superclass boat update, found " + tickCalls);
        MethodNode death = findMethodOptional(node, "setDead", "func_70106_y", "()V");
        if (death == null) {
            death = new MethodNode(Opcodes.ACC_PUBLIC, "onUpdate".equals(update.name) ? "setDead" : "func_70106_y",
                    "()V", null, null);
            death.instructions.add(list(new VarInsnNode(Opcodes.ALOAD, 0),
                    new MethodInsnNode(Opcodes.INVOKESPECIAL, node.superName, death.name, "()V", false),
                    new InsnNode(Opcodes.RETURN)));
            death.maxLocals = 1;
            node.methods.add(death);
        }
        death.instructions.insert(list(new VarInsnNode(Opcodes.ALOAD, 0),
                new MethodInsnNode(Opcodes.INVOKESTATIC, hooks, "onDeath", boat, false)));
    }

    public static byte[] transformRenderBoat(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode method = findMethod(node, "setupRotation", "func_188311_a",
                "(Lnet/minecraft/entity/item/EntityBoat;FF)V");
        int patched = 0;
        for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null;
                instruction = instruction.getNext()) {
            if (instruction instanceof MethodInsnNode) {
                MethodInsnNode call = (MethodInsnNode) instruction;
                if ("net/minecraft/client/renderer/GlStateManager".equals(call.owner)
                        && "(FFF)V".equals(call.desc)
                        && ("scale".equals(call.name) || "func_179152_a".equals(call.name))) {
                    method.instructions.insertBefore(call, list(
                            new VarInsnNode(Opcodes.ALOAD, 1),
                            new VarInsnNode(Opcodes.FLOAD, 3),
                            new MethodInsnNode(Opcodes.INVOKESTATIC,
                                    CLIENT_BUBBLE_COLUMN_HOOKS, "applyBoatRotation",
                                    "(Lnet/minecraft/entity/item/EntityBoat;F)V", false)));
                    patched++;
                }
            }
        }
        require(patched == 1, "Expected one boat render scale call, patched " + patched);
        MethodNode render = findMethod(node, "doRender", "func_76986_a",
                "(Lnet/minecraft/entity/item/EntityBoat;DDDFF)V");
        String outlines = "doRender".equals(render.name) ? "renderOutlines" : "field_188301_f";
        for (AbstractInsnNode instruction : render.instructions.toArray()) {
            if (instruction.getOpcode() != Opcodes.RETURN) continue;
            render.instructions.insertBefore(instruction, list(
                    new VarInsnNode(Opcodes.ALOAD, 1),
                    new VarInsnNode(Opcodes.DLOAD, 2),
                    new VarInsnNode(Opcodes.DLOAD, 4),
                    new VarInsnNode(Opcodes.DLOAD, 6),
                    new VarInsnNode(Opcodes.FLOAD, 8),
                    new VarInsnNode(Opcodes.FLOAD, 9),
                    new VarInsnNode(Opcodes.ALOAD, 0),
                    new FieldInsnNode(Opcodes.GETFIELD, node.name, outlines, "Z"),
                    new MethodInsnNode(Opcodes.INVOKESTATIC,
                            "xy177/farmersfuturedelight/client/render/RenderFFDLeash", "renderBoat",
                            "(Lnet/minecraft/entity/item/EntityBoat;DDDFFZ)V", false)));
        }
        LOGGER.info("Patched boat bubble-column rocking render");
        return writeWithFrames(node);
    }

    public static byte[] transformRenderLiving(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode render = findMethod(node, "renderLeash", "func_110827_b",
                "(Lnet/minecraft/entity/EntityLiving;DDDFF)V");
        LabelNode legacy = new LabelNode();
        render.instructions.insert(list(
                new VarInsnNode(Opcodes.ALOAD, 1),
                new VarInsnNode(Opcodes.DLOAD, 2),
                new VarInsnNode(Opcodes.DLOAD, 4),
                new VarInsnNode(Opcodes.DLOAD, 6),
                new VarInsnNode(Opcodes.FLOAD, 8),
                new VarInsnNode(Opcodes.FLOAD, 9),
                new MethodInsnNode(Opcodes.INVOKESTATIC,
                        "xy177/farmersfuturedelight/client/render/RenderFFDLeash", "renderLiving",
                        "(Lnet/minecraft/entity/EntityLiving;DDDFF)Z", false),
                new JumpInsnNode(Opcodes.IFEQ, legacy),
                new InsnNode(Opcodes.RETURN),
                legacy));
        LOGGER.info("Patched living entity leash rendering");
        return writeWithFrames(node);
    }

    public static byte[] transformRenderMooshroom(byte[] basicClass) {
        ClassNode node = read(basicClass);
        if (node.name.endsWith("/LayerMooshroomMushroom")) {
            int mushrooms = 0;
            for (MethodNode layerMethod : node.methods) {
                for (AbstractInsnNode instruction = layerMethod.instructions.getFirst(); instruction != null;
                        instruction = instruction.getNext()) {
                    if (!(instruction instanceof FieldInsnNode)) continue;
                    FieldInsnNode field = (FieldInsnNode) instruction;
                    if (field.getOpcode() != Opcodes.GETSTATIC || !"net/minecraft/init/Blocks".equals(field.owner)
                            || !("RED_MUSHROOM".equals(field.name) || "field_150337_Q".equals(field.name))) continue;
                    layerMethod.instructions.insert(field, list(new VarInsnNode(Opcodes.ALOAD, 1),
                            new MethodInsnNode(Opcodes.INVOKESTATIC,
                                    "xy177/farmersfuturedelight/client/FFDClientMooshroomHooks", "getMushroom",
                                    "(Lnet/minecraft/block/BlockBush;Lnet/minecraft/entity/passive/EntityMooshroom;)Lnet/minecraft/block/BlockBush;", false)));
                    mushrooms++;
                }
            }
            require(mushrooms == 3, "Expected three mooshroom mushrooms, patched " + mushrooms);
            return writeWithFrames(node);
        }
        MethodNode constructor = findMethod(node, "<init>", "<init>",
                "(Lnet/minecraft/client/renderer/entity/RenderManager;)V");
        int models = 0;
        for (AbstractInsnNode instruction = constructor.instructions.getFirst(); instruction != null;
                instruction = instruction.getNext()) {
            if (instruction instanceof TypeInsnNode && instruction.getOpcode() == Opcodes.NEW
                    && "net/minecraft/client/model/ModelCow".equals(((TypeInsnNode) instruction).desc)) {
                ((TypeInsnNode) instruction).desc = "xy177/farmersfuturedelight/client/model/ModelMooshroom";
                models++;
            } else if (instruction instanceof MethodInsnNode) {
                MethodInsnNode call = (MethodInsnNode) instruction;
                if ("net/minecraft/client/model/ModelCow".equals(call.owner) && "<init>".equals(call.name)) {
                    call.owner = "xy177/farmersfuturedelight/client/model/ModelMooshroom";
                }
            }
        }
        require(models == 1, "Expected one mooshroom model, patched " + models);
        MethodNode method = findMethod(node, "getEntityTexture", "func_110775_a",
                "(Lnet/minecraft/entity/passive/EntityMooshroom;)"
                        + "Lnet/minecraft/util/ResourceLocation;");
        int patched = 0;
        for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null;
                instruction = instruction.getNext()) {
            if (instruction.getOpcode() != Opcodes.ARETURN) {
                continue;
            }
            method.instructions.insertBefore(instruction, list(
                    new VarInsnNode(Opcodes.ALOAD, 1),
                    new InsnNode(Opcodes.SWAP),
                    new MethodInsnNode(Opcodes.INVOKESTATIC,
                            "xy177/farmersfuturedelight/client/FFDClientMooshroomHooks",
                            "getTexture",
                            "(Lnet/minecraft/entity/passive/EntityMooshroom;"
                                    + "Lnet/minecraft/util/ResourceLocation;)"
                                    + "Lnet/minecraft/util/ResourceLocation;",
                            false)));
            patched++;
        }
        require(patched == 1, "Expected one mooshroom texture return, patched " + patched);
        LOGGER.info("Patched mooshroom variant texture selection");
        return writeWithFrames(node);
    }

    public static byte[] transformOptimizedWorldRenderer(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode minimum = findMethodOptional(node, "getMinimumBuildHeight",
                "getMinimumBuildHeight", "()I");
        MethodNode maximum = findMethodOptional(node, "getMaximumBuildHeight",
                "getMaximumBuildHeight", "()I");
        if (minimum == null && maximum == null) {
            LOGGER.info("Optimized renderer {} delegates build height to its section manager",
                    node.name);
            return basicClass;
        }
        require(minimum != null && maximum != null,
                "Expected matching optimized renderer build-height methods");
        for (MethodNode method : node.methods) {
            if (method != minimum && !"initRenderer".equals(method.name)) {
                continue;
            }
            for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null;
                    instruction = instruction.getNext()) {
                if (!(instruction instanceof MethodInsnNode)
                        || instruction.getOpcode() != Opcodes.INVOKESTATIC) {
                    continue;
                }
                MethodInsnNode call = (MethodInsnNode) instruction;
                if (!"com/dhj/actinium/compat/depthsupdate/DepthsUpdateCompat".equals(call.owner)
                        || !"getMinBuildHeight".equals(call.name)
                        || !"(Lnet/minecraft/world/World;)I".equals(call.desc)) {
                    continue;
                }
                call.owner = HOOKS;
                call.name = "minY";
                LOGGER.info("Patched optimized renderer minimum build height for {}", node.name);
                return write(node);
            }
        }
        FieldInsnNode worldField = null;
        for (AbstractInsnNode instruction = maximum.instructions.getFirst(); instruction != null;
                instruction = instruction.getNext()) {
            if (instruction instanceof FieldInsnNode
                    && instruction.getOpcode() == Opcodes.GETFIELD) {
                FieldInsnNode field = (FieldInsnNode) instruction;
                AbstractInsnNode cast = nextReal(field);
                if ("Lnet/minecraft/client/multiplayer/WorldClient;".equals(field.desc)
                        || "Lnet/minecraft/world/World;".equals(field.desc)
                        || ("Ljava/lang/Object;".equals(field.desc) && cast instanceof TypeInsnNode
                        && cast.getOpcode() == Opcodes.CHECKCAST
                        && ("net/minecraft/client/multiplayer/WorldClient".equals(((TypeInsnNode) cast).desc)
                            || "net/minecraft/world/World".equals(((TypeInsnNode) cast).desc)))) {
                    worldField = field;
                    break;
                }
            }
        }
        require(worldField != null, "Missing optimized renderer world field");
        replace(minimum, list(
                new VarInsnNode(Opcodes.ALOAD, 0),
                new FieldInsnNode(Opcodes.GETFIELD, worldField.owner,
                        worldField.name, worldField.desc),
                new TypeInsnNode(Opcodes.CHECKCAST,
                        "net/minecraft/world/World"),
                new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "minY",
                        "(Lnet/minecraft/world/World;)I", false),
                new InsnNode(Opcodes.IRETURN)));
        LOGGER.info("Patched optimized renderer minimum build height for {}", node.name);
        return write(node);
    }

    public static byte[] transformOptimizedSectionManager(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode create = null;
        for (MethodNode method : node.methods) {
            if ("create".equals(method.name) && (method.access & Opcodes.ACC_STATIC) != 0
                    && method.desc.endsWith(")L" + node.name + ";")) {
                create = method;
                break;
            }
        }
        require(create != null, "Missing optimized section-manager factory");
        int rangesPatched = 0;
        int rangeCallsPatched = 0;
        for (AbstractInsnNode instruction = create.instructions.getFirst(); instruction != null;
                instruction = instruction.getNext()) {
            if (!(instruction instanceof MethodInsnNode)
                    || instruction.getOpcode() != Opcodes.INVOKESTATIC) {
                continue;
            }
            MethodInsnNode call = (MethodInsnNode) instruction;
            if (!"com/dhj/actinium/compat/depthsupdate/DepthsUpdateCompat".equals(call.owner)
                    || !"(Lnet/minecraft/world/World;)I".equals(call.desc)) {
                continue;
            }
            if ("getMinSection".equals(call.name)) {
                call.owner = HOOKS;
                call.name = "minSectionY";
                rangeCallsPatched++;
            } else if ("getMaxSection".equals(call.name)) {
                call.owner = HOOKS;
                call.name = "maxSectionYExclusive";
                rangeCallsPatched++;
            }
        }
        require(rangeCallsPatched == 0 || rangeCallsPatched == 2,
                "Expected both optimized renderer section-range calls, patched "
                        + rangeCallsPatched);
        if (rangeCallsPatched == 2) {
            rangesPatched = 1;
        }
        for (AbstractInsnNode instruction = create.instructions.getFirst();
                rangesPatched == 0 && instruction != null; instruction = instruction.getNext()) {
            if (!(instruction instanceof MethodInsnNode)
                    || instruction.getOpcode() != Opcodes.INVOKESPECIAL) {
                continue;
            }
            MethodInsnNode call = (MethodInsnNode) instruction;
            if (!node.name.equals(call.owner) || !"<init>".equals(call.name)
                    || !call.desc.endsWith(";II)V")) {
                continue;
            }
            AbstractInsnNode maximum = previousReal(instruction);
            AbstractInsnNode minimum = previousReal(maximum);
            if (maximum != null && maximum.getOpcode() == Opcodes.ISHR && isPushFour(minimum)) {
                AbstractInsnNode height = previousReal(minimum);
                AbstractInsnNode world = previousReal(height);
                require(world instanceof VarInsnNode && world.getOpcode() == Opcodes.ALOAD
                                && ((VarInsnNode) world).var == 1 && height instanceof MethodInsnNode,
                        "Missing optimized renderer world height lookup");
                MethodInsnNode getter = (MethodInsnNode) height;
                require(getter.getOpcode() == Opcodes.INVOKEVIRTUAL && "()I".equals(getter.desc)
                                && ("getHeight".equals(getter.name) || "func_72800_K".equals(getter.name))
                                && ("net/minecraft/client/multiplayer/WorldClient".equals(getter.owner)
                                || "net/minecraft/world/World".equals(getter.owner)),
                        "Unexpected optimized renderer world height lookup");
                minimum = previousReal(world);
            } else {
                require(isIntConstant(maximum, 16), "Missing optimized renderer maximum-section constant");
            }
            require(isIntConstant(minimum, 0),
                    "Missing optimized renderer minimum-section constant");
            create.instructions.insertBefore(minimum, list(
                    new VarInsnNode(Opcodes.ALOAD, 1),
                    new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "minSectionY",
                            "(Lnet/minecraft/world/World;)I", false),
                    new VarInsnNode(Opcodes.ALOAD, 1),
                    new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "maxSectionYExclusive",
                            "(Lnet/minecraft/world/World;)I", false)));
            while (minimum != instruction) {
                AbstractInsnNode next = nextReal(minimum);
                create.instructions.remove(minimum);
                minimum = next;
            }
            rangesPatched++;
        }
        require(rangesPatched == 1,
                "Expected one optimized renderer section range, patched " + rangesPatched);

        MethodNode empty = findMethod(node, "isSectionVisuallyEmpty",
                "isSectionVisuallyEmpty", "(III)Z");
        FieldInsnNode worldField = null;
        for (AbstractInsnNode instruction = empty.instructions.getFirst(); instruction != null;
                instruction = instruction.getNext()) {
            if (instruction instanceof FieldInsnNode
                    && instruction.getOpcode() == Opcodes.GETFIELD
                    && "Lnet/minecraft/client/multiplayer/WorldClient;".equals(
                            ((FieldInsnNode) instruction).desc)) {
                worldField = (FieldInsnNode) instruction;
                break;
            }
        }
        require(worldField != null, "Missing optimized section-manager world field");
        replace(empty, list(
                new VarInsnNode(Opcodes.ALOAD, 0),
                new FieldInsnNode(Opcodes.GETFIELD, worldField.owner,
                        worldField.name, worldField.desc),
                new VarInsnNode(Opcodes.ILOAD, 1),
                new VarInsnNode(Opcodes.ILOAD, 2),
                new VarInsnNode(Opcodes.ILOAD, 3),
                new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "isSectionVisuallyEmpty",
                        "(Lnet/minecraft/world/World;III)Z", false),
                new InsnNode(Opcodes.IRETURN)));
        LOGGER.info("Patched optimized render section range and storage lookup for {}", node.name);
        return write(node);
    }

    public static byte[] transformOptimizedWorldSlice(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode prepare = null;
        for (MethodNode method : node.methods) {
            if ("prepare".equals(method.name) && (method.access & Opcodes.ACC_STATIC) != 0) {
                prepare = method;
                break;
            }
        }
        require(prepare != null, "Missing optimized world-slice prepare method");
        int patched = 0;
        for (AbstractInsnNode instruction = prepare.instructions.getFirst(); instruction != null;
                instruction = instruction.getNext()) {
            if (!(instruction instanceof MethodInsnNode)
                    || instruction.getOpcode() != Opcodes.INVOKESTATIC) {
                continue;
            }
            MethodInsnNode call = (MethodInsnNode) instruction;
            if ("com/dhj/actinium/compat/depthsupdate/DepthsUpdateCompat".equals(call.owner)
                    && "toStorageIndex".equals(call.name)
                    && "(Lnet/minecraft/world/World;I)I".equals(call.desc)) {
                call.owner = HOOKS;
                call.name = "storageIndexForSectionY";
                patched++;
            }
        }
        for (AbstractInsnNode instruction = prepare.instructions.getFirst();
                patched == 0 && instruction != null; instruction = instruction.getNext()) {
            if (!(instruction instanceof MethodInsnNode)
                    || !"y".equals(((MethodInsnNode) instruction).name)
                    || !"()I".equals(((MethodInsnNode) instruction).desc)) {
                continue;
            }
            AbstractInsnNode store = nextReal(instruction);
            if (!(store instanceof VarInsnNode) || store.getOpcode() != Opcodes.ISTORE) {
                continue;
            }
            int sectionY = ((VarInsnNode) store).var;
            AbstractInsnNode lowerLoad = nextReal(store);
            AbstractInsnNode lowerJump = nextReal(lowerLoad);
            AbstractInsnNode upperLoad = nextReal(lowerJump);
            AbstractInsnNode storageLoad = nextReal(upperLoad);
            AbstractInsnNode storageLength = nextReal(storageLoad);
            AbstractInsnNode upperJump = nextReal(storageLength);
            if (!(lowerLoad instanceof VarInsnNode) || lowerLoad.getOpcode() != Opcodes.ILOAD
                    || ((VarInsnNode) lowerLoad).var != sectionY
                    || !(lowerJump instanceof JumpInsnNode)
                    || lowerJump.getOpcode() != Opcodes.IFLT
                    || !(upperLoad instanceof VarInsnNode)
                    || upperLoad.getOpcode() != Opcodes.ILOAD
                    || ((VarInsnNode) upperLoad).var != sectionY
                    || !(storageLoad instanceof VarInsnNode)
                    || storageLoad.getOpcode() != Opcodes.ALOAD
                    || storageLength.getOpcode() != Opcodes.ARRAYLENGTH
                    || !(upperJump instanceof JumpInsnNode)
                    || upperJump.getOpcode() != Opcodes.IF_ICMPLT) {
                continue;
            }
            prepare.instructions.insert(store, list(
                    new VarInsnNode(Opcodes.ILOAD, sectionY),
                    new VarInsnNode(Opcodes.ALOAD, 0),
                    new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS,
                            "storageIndexForSectionY",
                            "(ILnet/minecraft/world/World;)I", false),
                    new VarInsnNode(Opcodes.ISTORE, sectionY)));
            patched++;
            break;
        }
        if (patched == 0) {
            for (AbstractInsnNode instruction = prepare.instructions.getFirst();
                    instruction != null; instruction = instruction.getNext()) {
                if (instruction.getOpcode() != Opcodes.AALOAD) {
                    continue;
                }
                AbstractInsnNode index = previousReal(instruction);
                if (!(index instanceof MethodInsnNode)
                        || !"y".equals(((MethodInsnNode) index).name)
                        || !"()I".equals(((MethodInsnNode) index).desc)) {
                    continue;
                }
                prepare.instructions.insertBefore(instruction, list(
                        new VarInsnNode(Opcodes.ALOAD, 0),
                        new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS,
                                "storageIndexForSectionY",
                                "(ILnet/minecraft/world/World;)I", false)));
                patched++;
            }
        }
        require(patched == 1, "Expected one optimized world-slice storage lookup, patched "
                + patched);
        LOGGER.info("Patched optimized world-slice section mapping for {}", node.name);
        return write(node);
    }

    public static byte[] transformOptimizedClonedSection(byte[] basicClass) {
        ClassNode node = read(basicClass);
        String legacyDescriptor = "(Lnet/minecraft/world/chunk/Chunk;I)"
                + "Lnet/minecraft/world/chunk/storage/ExtendedBlockStorage;";
        MethodNode method = findMethodOptional(node, "getChunkSection", "getChunkSection",
                legacyDescriptor);
        int chunkLocal = 0;
        int sectionLocal = 1;
        if (method == null) {
            method = findMethodOptional(node, "getChunkSection", "getChunkSection",
                    "(Lnet/minecraft/world/World;Lnet/minecraft/world/chunk/Chunk;I)"
                            + "Lnet/minecraft/world/chunk/storage/ExtendedBlockStorage;");
            chunkLocal = 1;
            sectionLocal = 2;
        }
        require(method != null, "Missing optimized cloned-section storage method");
        replace(method, list(
                new VarInsnNode(Opcodes.ALOAD, chunkLocal),
                new VarInsnNode(Opcodes.ILOAD, sectionLocal),
                new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "getStorageForSectionY",
                        "(Lnet/minecraft/world/chunk/Chunk;I)Lnet/minecraft/world/chunk/storage/ExtendedBlockStorage;",
                        false),
                new InsnNode(Opcodes.ARETURN)));
        LOGGER.info("Patched optimized cloned-section storage mapping for {}", node.name);
        return write(node);
    }

    public static byte[] transformPulsarWorldUtil(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode method = findMethod(node, "getHeightContext", "getHeightContext",
                "(Lnet/minecraft/world/World;)Lcom/sumirelabs/pulsar/util/WorldHeightContext;");
        replace(method, list(
                new VarInsnNode(Opcodes.ALOAD, 0),
                new MethodInsnNode(Opcodes.INVOKESTATIC, PULSAR_HOOKS, "getHeightContext",
                        "(Lnet/minecraft/world/World;)Ljava/lang/Object;", false),
                new TypeInsnNode(Opcodes.CHECKCAST,
                        "com/sumirelabs/pulsar/util/WorldHeightContext"),
                new InsnNode(Opcodes.ARETURN)));
        LOGGER.info("Patched Pulsar height-context integration");
        return write(node);
    }

    public static byte[] transformPulsarDevClass(String className, byte[] basicClass) {
        if (classMajorVersion(basicClass) != 69) {
            return basicClass;
        }
        ClassNode node = read(basicClass);
        require(node.name.equals(className.replace('.', '/')),
                "Unexpected Pulsar class structure for " + className);

        int definitions = 0;
        int methodCalls = 0;
        int fieldAccesses = 0;
        for (MethodNode method : node.methods) {
            String mappedDefinition = mapPulsarDevClassMethod(node.name, method.name, method.desc);
            if (!mappedDefinition.equals(method.name)) {
                method.name = mappedDefinition;
                definitions++;
            }
            for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null;
                    instruction = instruction.getNext()) {
                if (instruction instanceof MethodInsnNode) {
                    MethodInsnNode call = (MethodInsnNode) instruction;
                    String mapped = mapPulsarDevClassMethod(call.owner, call.name, call.desc);
                    if (!mapped.equals(call.name)) {
                        call.name = mapped;
                        methodCalls++;
                    }
                } else if (instruction instanceof FieldInsnNode) {
                    FieldInsnNode access = (FieldInsnNode) instruction;
                    String mapped = mapPulsarDevClassField(access.owner, access.name, access.desc);
                    if (!mapped.equals(access.name)) {
                        access.name = mapped;
                        fieldAccesses++;
                    }
                }
            }
        }

        int patched = definitions + methodCalls + fieldAccesses;
        if (patched == 0) {
            return basicClass;
        }
        LOGGER.info("Remapped Pulsar 0.2.4-dev class {}: {} definitions, {} method calls, "
                        + "{} field accesses",
                className, definitions, methodCalls, fieldAccesses);
        return write(node);
    }

    public static byte[] transformPulsarDevMixin(String className, byte[] basicClass) {
        if (classMajorVersion(basicClass) != 69) {
            return basicClass;
        }
        ClassNode node = read(basicClass);
        String targetOwner = PULSAR_DEV_MIXIN_TARGETS.get(className);
        require(targetOwner != null && node.name.equals(className.replace('.', '/')),
                "Unexpected Pulsar mixin class structure for " + className);

        int definitions = 0;
        int annotations = 0;
        int instructions = 0;
        for (FieldNode field : node.fields) {
            if (!hasPulsarMixinAnnotation(field.visibleAnnotations,
                    "Lorg/spongepowered/asm/mixin/Shadow;")) {
                continue;
            }
            String mapped = mapPulsarField(targetOwner, field.name, field.desc);
            if (!mapped.equals(field.name)) {
                field.name = mapped;
                definitions++;
            }
        }
        for (MethodNode method : node.methods) {
            if (hasPulsarMixinAnnotation(method.visibleAnnotations,
                    "Lorg/spongepowered/asm/mixin/Shadow;")
                    || hasPulsarMixinAnnotation(method.visibleAnnotations,
                            "Lorg/spongepowered/asm/mixin/Overwrite;")) {
                String mapped = mapPulsarMethod(targetOwner, method.name, method.desc);
                if (!mapped.equals(method.name)) {
                    method.name = mapped;
                    definitions++;
                }
            }
            annotations += remapPulsarMixinAnnotations(method.visibleAnnotations, targetOwner);
            annotations += remapPulsarMixinAnnotations(method.invisibleAnnotations, targetOwner);
            for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null;
                    instruction = instruction.getNext()) {
                if (instruction instanceof MethodInsnNode) {
                    MethodInsnNode call = (MethodInsnNode) instruction;
                    String owner = node.name.equals(call.owner) ? targetOwner : call.owner;
                    String mapped = mapPulsarMethod(owner, call.name, call.desc);
                    if (!mapped.equals(call.name)) {
                        call.name = mapped;
                        instructions++;
                    }
                } else if (instruction instanceof FieldInsnNode) {
                    FieldInsnNode access = (FieldInsnNode) instruction;
                    String owner = node.name.equals(access.owner) ? targetOwner : access.owner;
                    String mapped = mapPulsarField(owner, access.name, access.desc);
                    if (!mapped.equals(access.name)) {
                        access.name = mapped;
                        instructions++;
                    }
                }
            }
        }

        boolean fallbackPatched = "com.sumirelabs.pulsar.mixin.MixinChunk".equals(className)
                && patchPulsarChunkLightFallback(node);

        int patched = definitions + annotations + instructions + (fallbackPatched ? 1 : 0);
        if (patched == 0) {
            return basicClass;
        }
        LOGGER.info("Remapped Pulsar 0.2.4-dev mixin {}: {} definitions, {} selectors, "
                        + "{} member accesses",
                className, definitions, annotations, instructions);
        return write(node);
    }

    public static boolean patchPulsarChunkLightFallback(ClassNode node) {
        MethodNode light = null;
        for (MethodNode method : node.methods) {
            if (method.name.endsWith("$getLightFor")
                    && method.desc.startsWith("(Lnet/minecraft/world/EnumSkyBlock;"
                            + "Lnet/minecraft/util/math/BlockPos;")) {
                light = method;
                break;
            }
        }
        if (light == null) {
            return false;
        }
        for (AbstractInsnNode instruction = light.instructions.getFirst(); instruction != null;
                instruction = instruction.getNext()) {
            if (instruction instanceof MethodInsnNode) {
                MethodInsnNode call = (MethodInsnNode) instruction;
                if (HOOKS.equals(call.owner) && "usesExtendedHeight".equals(call.name)
                        && "(Lnet/minecraft/world/World;)Z".equals(call.desc)) {
                    return false;
                }
            }
        }

        FieldNode worldField = null;
        for (FieldNode field : node.fields) {
            if ("Lnet/minecraft/world/World;".equals(field.desc)) {
                worldField = field;
                break;
            }
        }
        if (worldField == null) {
            LOGGER.warn("Skipped Pulsar light fallback patch: MixinChunk has no world field");
            return false;
        }

        for (AbstractInsnNode instruction = light.instructions.getFirst(); instruction != null;
                instruction = instruction.getNext()) {
            if (!(instruction instanceof MethodInsnNode)
                    || !(((MethodInsnNode) instruction).name.endsWith("$isLightUsable")
                            || "isLightUsable".equals(((MethodInsnNode) instruction).name))) {
                continue;
            }
            AbstractInsnNode branch = instruction.getNext();
            while (branch != null && branch.getType() != AbstractInsnNode.JUMP_INSN) {
                branch = branch.getNext();
            }
            if (!(branch instanceof JumpInsnNode)
                    || branch.getOpcode() != Opcodes.IFNE) {
                continue;
            }
            AbstractInsnNode returnInstruction = branch.getNext();
            while (returnInstruction != null && returnInstruction.getOpcode() != Opcodes.RETURN) {
                returnInstruction = returnInstruction.getNext();
            }
            if (returnInstruction == null) {
                continue;
            }

            LabelNode vanilla = new LabelNode();
            InsnList fallback = new InsnList();
            fallback.add(new VarInsnNode(Opcodes.ALOAD, 0));
            fallback.add(new FieldInsnNode(Opcodes.GETFIELD, node.name, worldField.name,
                    worldField.desc));
            fallback.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "usesExtendedHeight",
                    "(Lnet/minecraft/world/World;)Z", false));
            fallback.add(new JumpInsnNode(Opcodes.IFEQ, vanilla));
            fallback.add(new VarInsnNode(Opcodes.ALOAD, 3));
            fallback.add(new VarInsnNode(Opcodes.ALOAD, 0));
            fallback.add(new TypeInsnNode(Opcodes.CHECKCAST, "net/minecraft/world/chunk/Chunk"));
            fallback.add(new VarInsnNode(Opcodes.ALOAD, 1));
            fallback.add(new VarInsnNode(Opcodes.ALOAD, 2));
            fallback.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "getLightFor",
                    "(Lnet/minecraft/world/chunk/Chunk;Lnet/minecraft/world/EnumSkyBlock;"
                            + "Lnet/minecraft/util/math/BlockPos;)I", false));
            fallback.add(new MethodInsnNode(Opcodes.INVOKESTATIC, "java/lang/Integer", "valueOf",
                    "(I)Ljava/lang/Integer;", false));
            fallback.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL,
                    "org/spongepowered/asm/mixin/injection/callback/CallbackInfoReturnable",
                    "setReturnValue", "(Ljava/lang/Object;)V", false));
            fallback.add(new InsnNode(Opcodes.RETURN));
            fallback.add(vanilla);
            light.instructions.insertBefore(returnInstruction, fallback);
            LOGGER.info("Patched Pulsar MixinChunk light fallback for extended-height worlds");
            return true;
        }
        LOGGER.warn("Skipped Pulsar light fallback patch: no usable-light guard");
        return false;
    }

    public static int remapPulsarMixinAnnotations(List<AnnotationNode> annotations,
            String targetOwner) {
        if (annotations == null) {
            return 0;
        }
        int patched = 0;
        for (AnnotationNode annotation : annotations) {
            patched += remapPulsarMixinAnnotation(annotation, targetOwner);
        }
        return patched;
    }

    public static int remapPulsarMixinAnnotation(AnnotationNode annotation, String targetOwner) {
        if (annotation.values == null || !pulsarAnnotationRemaps(annotation)) {
            return 0;
        }
        int patched = 0;
        Object[] fields = annotation.values instanceof ObjectArrayList
                ? ((ObjectArrayList<?>) annotation.values).elements() : null;
        for (int index = 0, limit = annotation.values.size(); index < limit; index += 2) {
            String key = (String) (fields == null ? annotation.values.get(index) : fields[index]);
            Object value = (fields == null ? annotation.values.get(index + 1) : fields[index + 1]);
            if ("method".equals(key)) {
                patched += remapPulsarMixinSelectorValue(annotation.values, index + 1, value,
                        targetOwner);
            } else if ("target".equals(key)) {
                patched += remapPulsarMixinSelectorValue(annotation.values, index + 1, value,
                        targetOwner);
            } else if (value instanceof AnnotationNode) {
                patched += remapPulsarMixinAnnotation((AnnotationNode) value, targetOwner);
            } else if (value instanceof List<?>) {
                for (Object entry : (List<?>) value) {
                    if (entry instanceof AnnotationNode) {
                        patched += remapPulsarMixinAnnotation((AnnotationNode) entry, targetOwner);
                    }
                }
            }
        }
        return patched;
    }

    @SuppressWarnings("unchecked")
    public static int remapPulsarMixinSelectorValue(List<Object> annotationValues,
            int valueIndex, Object value, String targetOwner) {
        if (value instanceof String) {
            String selector = (String) value;
            String mapped = remapPulsarMixinSelector(selector, targetOwner);
            if (!mapped.equals(selector)) {
                annotationValues.set(valueIndex, mapped);
                return 1;
            }
            return 0;
        }
        if (!(value instanceof List<?>)) {
            return 0;
        }
        int patched = 0;
        List<Object> entries = (List<Object>) value;
        Object[] values = entries instanceof ObjectArrayList ? ((ObjectArrayList<?>) entries).elements() : null;
        for (int index = 0, limit = entries.size(); index < limit; index++) {
            Object entry = values == null ? entries.get(index) : values[index];
            if (!(entry instanceof String)) {
                continue;
            }
            String selector = (String) entry;
            String mapped = remapPulsarMixinSelector(selector, targetOwner);
            if (!mapped.equals(selector)) {
                entries.set(index, mapped);
                patched++;
            }
        }
        return patched;
    }

    public static String remapPulsarMixinSelector(String selector, String targetOwner) {
        if (selector == null || selector.startsWith("<")) {
            return selector;
        }
        if (selector.startsWith("L")) {
            int ownerEnd = selector.indexOf(';');
            int methodStart = selector.indexOf('(', ownerEnd + 1);
            if (ownerEnd < 2 || methodStart < 0) {
                return selector;
            }
            String owner = selector.substring(1, ownerEnd);
            String name = selector.substring(ownerEnd + 1, methodStart);
            String mapped = mapPulsarMethod(owner, name, selector.substring(methodStart));
            return mapped.equals(name) ? selector
                    : selector.substring(0, ownerEnd + 1) + mapped + selector.substring(methodStart);
        }
        int methodStart = selector.indexOf('(');
        String name = methodStart < 0 ? selector : selector.substring(0, methodStart);
        String desc = methodStart < 0 ? "" : selector.substring(methodStart);
        String mapped = mapPulsarMethod(targetOwner, name, desc);
        return mapped.equals(name) ? selector : mapped + desc;
    }

    public static boolean pulsarAnnotationRemaps(AnnotationNode annotation) {
        if (annotation.values == null) {
            return true;
        }
        Object[] fields = annotation.values instanceof ObjectArrayList
                ? ((ObjectArrayList<?>) annotation.values).elements() : null;
        for (int index = 0, limit = annotation.values.size(); index < limit; index += 2) {
            if ("remap".equals((fields == null ? annotation.values.get(index) : fields[index]))) {
                return !Boolean.FALSE.equals((fields == null ? annotation.values.get(index + 1) : fields[index + 1]));
            }
        }
        return true;
    }

    public static boolean hasPulsarMixinAnnotation(List<AnnotationNode> annotations, String desc) {
        if (annotations == null) {
            return false;
        }
        for (AnnotationNode annotation : annotations) {
            if (desc.equals(annotation.desc)) {
                return true;
            }
        }
        return false;
    }

    public static String mapPulsarMethod(String owner, String name, String desc) {
        String mapped = PULSAR_DEV_METHOD_NAMES.get(pulsarMemberKey(owner, name, desc));
        if (mapped == null && desc.length() == 0) {
            mapped = PULSAR_DEV_METHOD_NAMES.get(pulsarMemberKey(owner, name, ""));
        }
        return mapped == null ? name : mapped;
    }

    public static String mapPulsarField(String owner, String name, String desc) {
        String mapped = PULSAR_DEV_FIELD_NAMES.get(pulsarMemberKey(owner, name, desc));
        return mapped == null ? name : mapped;
    }

    public static String mapPulsarDevClassMethod(String owner, String name, String desc) {
        String mapped = PULSAR_DEV_CLASS_METHOD_NAMES.get(pulsarMemberKey(owner, name, desc));
        return mapped == null ? name : mapped;
    }

    public static String mapPulsarDevClassField(String owner, String name, String desc) {
        String mapped = PULSAR_DEV_CLASS_FIELD_NAMES.get(pulsarMemberKey(owner, name, desc));
        return mapped == null ? name : mapped;
    }

    public static int classMajorVersion(byte[] bytes) {
        return (bytes[6] & 0xFF) << 8 | bytes[7] & 0xFF;
    }

    public static byte[] transformXaeroWriter(String className, byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode method = findMethod(node, "getSectionBasedHeight", "getSectionBasedHeight",
                "(Lnet/minecraft/world/chunk/Chunk;I)I");
        replace(method, list(
                new VarInsnNode(Opcodes.ALOAD, 1),
                new VarInsnNode(Opcodes.ILOAD, 2),
                new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "getSectionBasedHeight",
                        "(Lnet/minecraft/world/chunk/Chunk;I)I", false),
                new InsnNode(Opcodes.IRETURN)));
        if ("xaero.common.minimap.write.MinimapWriter".equals(className)) {
            MethodNode getCaving = findMethod(node, "getCaving", "getCaving",
                    "(DDDLnet/minecraft/world/World;)I");
            patchXaeroCaveDetector(getCaving, 7);

            MethodNode loadBlockColor = findMethodByName(node, "loadBlockColor");
            patchXaeroLowYFloor(loadBlockColor, 2, false);

            MethodNode findBlock = findMethodByName(node, "findBlock");
            patchXaeroMaxYConstants(findBlock, 1, 1);
        } else {
            MethodNode writeChunk = findMethodByName(node, "writeChunk");
            patchXaeroLowYFloor(writeChunk, 1, true);
            int decodedHeights = patchXaeroWorldMapEffectiveHeights(writeChunk, 13);
            require(decodedHeights > 0, "Missing Xaero world-map effective-height reads");

            MethodNode loadPixel = findMethodByName(node, "loadPixel");
            patchXaeroMaxYConstants(loadPixel, 1, 1);
        }
        LOGGER.info("Patched Xaero extended cave-height handling for {}", node.name);
        return write(node);
    }

    public static byte[] transformXaeroCaveStartCalculator(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode method = findMethod(node, "getCaving", "getCaving",
                "(DDDLnet/minecraft/world/World;)I");
        patchXaeroCaveDetector(method, 7);
        LOGGER.info("Patched Xaero world-map cave detector for {}", node.name);
        return write(node);
    }

    public static byte[] transformXaeroMapProcessor(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode method = findMethod(node, "updateCaveStart", "updateCaveStart", "()V");
        String worldField = findReferencedField(method, node.name,
                "Lnet/minecraft/client/multiplayer/WorldClient;");
        int patched = 0;
        int newCaveStartLocal = -1;
        for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null;
                instruction = instruction.getNext()) {
            if (!(instruction instanceof MethodInsnNode)) {
                continue;
            }
            MethodInsnNode clamp = (MethodInsnNode) instruction;
            if (clamp.getOpcode() != Opcodes.INVOKESTATIC || !"(III)I".equals(clamp.desc)
                    || !("func_76125_a".equals(clamp.name) || "clamp".equals(clamp.name))) {
                continue;
            }
            AbstractInsnNode subtract = previousReal(clamp);
            AbstractInsnNode one = previousReal(subtract);
            AbstractInsnNode getHeight = previousReal(one);
            AbstractInsnNode worldGet = previousReal(getHeight);
            AbstractInsnNode loadThis = previousReal(worldGet);
            AbstractInsnNode lowerZero = previousReal(loadThis);
            require(subtract != null && subtract.getOpcode() == Opcodes.ISUB,
                    "Unexpected Xaero cave clamp upper bound");
            require(isIntConstant(one, 1) && getHeight instanceof MethodInsnNode,
                    "Unexpected Xaero cave clamp height lookup");
            require(worldGet instanceof FieldInsnNode
                    && ((FieldInsnNode) worldGet).name.equals(worldField)
                    && loadThis != null && loadThis.getOpcode() == Opcodes.ALOAD
                    && isIntConstant(lowerZero, 0),
                    "Unexpected Xaero cave clamp lower bound");
            AbstractInsnNode store = nextReal(clamp);
            require(store instanceof VarInsnNode && store.getOpcode() == Opcodes.ISTORE,
                    "Unexpected Xaero cave-start result local");

            replaceIntConstantWithWorldHook(method, lowerZero, 0, worldField,
                    "Lnet/minecraft/client/multiplayer/WorldClient;", "minY");
            method.instructions.insertBefore(getHeight, new MethodInsnNode(Opcodes.INVOKESTATIC,
                    HOOKS, "maxYInclusive", "(Lnet/minecraft/world/World;)I", false));
            method.instructions.remove(getHeight);
            method.instructions.remove(one);
            method.instructions.remove(subtract);
            newCaveStartLocal = ((VarInsnNode) store).var;
            patched++;
        }
        require(patched == 1 && newCaveStartLocal >= 0,
                "Expected one Xaero cave-start clamp, patched " + patched);

        int configuredCaveStartLocal = -1;
        int isMapScreenLocal = -1;
        int detectedCaveStartLocal = -1;
        for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null;
                instruction = instruction.getNext()) {
            if (instruction instanceof FieldInsnNode) {
                FieldInsnNode field =
                        (FieldInsnNode) instruction;
                if (instruction.getOpcode() == Opcodes.GETSTATIC
                        && "CAVE_MODE_START".equals(field.name)) {
                    configuredCaveStartLocal = findNextIntStore(instruction, 8);
                }
            }
            if (instruction instanceof TypeInsnNode
                    && instruction.getOpcode() == Opcodes.INSTANCEOF
                    && "xaero/map/gui/GuiMap".equals(
                            ((TypeInsnNode) instruction).desc)) {
                isMapScreenLocal = findNextIntStore(instruction, 16);
            }
            if (instruction instanceof MethodInsnNode) {
                MethodInsnNode call = (MethodInsnNode) instruction;
                if ("xaero/map/misc/CaveStartCalculator".equals(call.owner)
                        && "getCaving".equals(call.name)
                        && "(DDDLnet/minecraft/world/World;)I".equals(call.desc)) {
                    detectedCaveStartLocal = findNextIntStore(instruction, 4);
                }
            }
        }
        int automaticPreparationPatched = 0;
        int automaticResultPatched = 0;
        if (configuredCaveStartLocal >= 0 && isMapScreenLocal >= 0
                && detectedCaveStartLocal >= 0) {
            for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null;
                    instruction = instruction.getNext()) {
                if (instruction instanceof JumpInsnNode
                        && instruction.getOpcode() == Opcodes.IF_ICMPNE) {
                    AbstractInsnNode minimum = previousReal(instruction);
                    AbstractInsnNode caveStartLoad = previousReal(minimum);
                    AbstractInsnNode fallthrough = nextReal(instruction);
                    if (isIntConstant(minimum, Integer.MIN_VALUE)
                            && caveStartLoad instanceof VarInsnNode
                            && caveStartLoad.getOpcode() == Opcodes.ILOAD
                            && ((VarInsnNode) caveStartLoad).var == newCaveStartLocal
                            && fallthrough instanceof MethodInsnNode
                            && "java/lang/System".equals(((MethodInsnNode) fallthrough).owner)
                            && "currentTimeMillis".equals(
                                    ((MethodInsnNode) fallthrough).name)) {
                        method.instructions.insertBefore(caveStartLoad, list(
                                new VarInsnNode(Opcodes.ILOAD, newCaveStartLocal),
                                new VarInsnNode(Opcodes.ILOAD, isMapScreenLocal),
                                new VarInsnNode(Opcodes.ILOAD, configuredCaveStartLocal),
                                new VarInsnNode(Opcodes.ALOAD, 0),
                                new FieldInsnNode(Opcodes.GETFIELD,
                                        node.name, worldField,
                                        "Lnet/minecraft/client/multiplayer/WorldClient;"),
                                new MethodInsnNode(Opcodes.INVOKESTATIC, CLIENT_HOOKS,
                                        "prepareXaeroFullMapAutoCaveStart",
                                        "(IZILnet/minecraft/world/World;)I", false),
                                new VarInsnNode(Opcodes.ISTORE, newCaveStartLocal)));
                        automaticPreparationPatched++;
                    }
                }

                if (instruction instanceof FieldInsnNode
                        && instruction.getOpcode() == Opcodes.GETFIELD) {
                    FieldInsnNode field =
                            (FieldInsnNode) instruction;
                    AbstractInsnNode store = nextReal(instruction);
                    if ("localCaveMode".equals(field.name) && "I".equals(field.desc)
                            && store instanceof VarInsnNode
                            && store.getOpcode() == Opcodes.ISTORE
                            && ((VarInsnNode) store).var == newCaveStartLocal) {
                        method.instructions.insertBefore(store, list(
                                new VarInsnNode(Opcodes.ILOAD, isMapScreenLocal),
                                new VarInsnNode(Opcodes.ILOAD, configuredCaveStartLocal),
                                new VarInsnNode(Opcodes.ILOAD, detectedCaveStartLocal),
                                new VarInsnNode(Opcodes.ALOAD, 0),
                                new FieldInsnNode(Opcodes.GETFIELD,
                                        node.name, worldField,
                                        "Lnet/minecraft/client/multiplayer/WorldClient;"),
                                new MethodInsnNode(Opcodes.INVOKESTATIC, CLIENT_HOOKS,
                                        "resolveXaeroFullMapCaveStart",
                                        "(IZIILnet/minecraft/world/World;)I", false)));
                        automaticResultPatched++;
                    }
                }
            }
        }
        if (automaticPreparationPatched != 1 || automaticResultPatched != 1) {
            LOGGER.warn("Xaero full-map automatic cave-state patch incomplete for {}: "
                            + "new={}, configured={}, screen={}, detected={}, preparation={}, result={}",
                    node.name, newCaveStartLocal, configuredCaveStartLocal, isMapScreenLocal,
                    detectedCaveStartLocal, automaticPreparationPatched,
                    automaticResultPatched);
        } else {
            LOGGER.info("Patched Xaero world-map automatic cave-state ownership for {}",
                    node.name);
        }
        LOGGER.info("Patched Xaero world-map cave-start range for {}", node.name);
        return write(node);
    }

    public static byte[] transformXaeroWorldDataReader(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode method = findMethod(node, "buildTile", "buildTile",
                "(Lnet/minecraft/nbt/NBTTagCompound;Lxaero/map/region/MapTile;"
                        + "Lxaero/map/region/MapTileChunk;IIIIIIZZLnet/minecraft/world/World;"
                        + "Lxaero/map/world/MapDimensionTypeInfo;Z)Z");
        patchXaeroLowYFloor(method, 12, true);
        patchXaeroMaxYConstants(method, 12, 2);

        int sectionOrderingPatched = 0;
        int dimensionHeightPatched = 0;
        for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null;) {
            AbstractInsnNode next = instruction.getNext();
            if (instruction instanceof MethodInsnNode) {
                MethodInsnNode call = (MethodInsnNode) instruction;
                AbstractInsnNode tagType = previousReal(instruction);
                AbstractInsnNode tagName = previousReal(tagType);
                AbstractInsnNode store = nextReal(instruction);
                if ("net/minecraft/nbt/NBTTagCompound".equals(call.owner)
                        && "(Ljava/lang/String;I)Lnet/minecraft/nbt/NBTTagList;".equals(call.desc)
                        && isIntConstant(tagType, 10)
                        && tagName instanceof LdcInsnNode
                        && "Sections".equals(((LdcInsnNode) tagName).cst)
                        && store instanceof VarInsnNode && store.getOpcode() == Opcodes.ASTORE) {
                    int sectionsLocal = ((VarInsnNode) store).var;
                    method.instructions.insert(store, list(
                            new VarInsnNode(Opcodes.ALOAD, sectionsLocal),
                            new VarInsnNode(Opcodes.ALOAD, 12),
                            new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS,
                                    "sortXaeroWorldMapSections",
                                    "(Lnet/minecraft/nbt/NBTTagList;Lnet/minecraft/world/World;)"
                                            + "Lnet/minecraft/nbt/NBTTagList;",
                                    false),
                            new VarInsnNode(Opcodes.ASTORE, sectionsLocal)));
                    sectionOrderingPatched++;
                }
                if ("xaero/map/world/MapDimensionTypeInfo".equals(call.owner)
                        && "getHeight".equals(call.name) && "()I".equals(call.desc)) {
                    AbstractInsnNode one = nextReal(instruction);
                    AbstractInsnNode subtract = nextReal(one);
                    require(isIntConstant(one, 1) && subtract != null
                            && subtract.getOpcode() == Opcodes.ISUB,
                            "Unexpected Xaero saved-world height expression");
                    method.instructions.insertBefore(instruction, list(
                            new InsnNode(Opcodes.POP),
                            new VarInsnNode(Opcodes.ALOAD, 12),
                            new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "maxYInclusive",
                                    "(Lnet/minecraft/world/World;)I", false)));
                    method.instructions.remove(instruction);
                    method.instructions.remove(one);
                    method.instructions.remove(subtract);
                    dimensionHeightPatched++;
                }
            }
            instruction = next;
        }
        require(dimensionHeightPatched == 1,
                "Expected one Xaero saved-world dimension height, patched "
                        + dimensionHeightPatched);
        require(sectionOrderingPatched == 1,
                "Expected one Xaero saved-world section ordering, patched "
                        + sectionOrderingPatched);
        LOGGER.info("Patched Xaero saved-world cave scanning for {}", node.name);
        return write(node);
    }

    public static byte[] transformXaeroMapSaveLoad(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode method = findMethod(node, "getCacheFolder", "getCacheFolder",
                "(Ljava/nio/file/Path;)Ljava/nio/file/Path;");
        String mapProcessorField = findField(node, "Lxaero/map/MapProcessor;");
        int patched = 0;
        for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null;
                instruction = instruction.getNext()) {
            if (!(instruction instanceof MethodInsnNode)) {
                continue;
            }
            MethodInsnNode call = (MethodInsnNode) instruction;
            AbstractInsnNode resolve = nextReal(instruction);
            if (!"java/lang/StringBuilder".equals(call.owner)
                    || !"toString".equals(call.name)
                    || !"()Ljava/lang/String;".equals(call.desc)
                    || !(resolve instanceof MethodInsnNode)
                    || !"java/nio/file/Path".equals(((MethodInsnNode) resolve).owner)
                    || !"resolve".equals(((MethodInsnNode) resolve).name)
                    || !"(Ljava/lang/String;)Ljava/nio/file/Path;"
                            .equals(((MethodInsnNode) resolve).desc)) {
                continue;
            }
            method.instructions.insert(instruction, list(
                    new VarInsnNode(Opcodes.ALOAD, 0),
                    new FieldInsnNode(Opcodes.GETFIELD, node.name,
                            mapProcessorField, "Lxaero/map/MapProcessor;"),
                    new MethodInsnNode(Opcodes.INVOKEVIRTUAL, "xaero/map/MapProcessor",
                            "getWorld", "()Lnet/minecraft/client/multiplayer/WorldClient;", false),
                    new MethodInsnNode(Opcodes.INVOKESTATIC, CLIENT_HOOKS,
                            "resolveXaeroCacheFolderName",
                            "(Ljava/lang/String;Lnet/minecraft/world/World;)Ljava/lang/String;",
                            false)));
            patched++;
        }
        require(patched == 1, "Expected one Xaero cache-folder namespace, patched " + patched);
        LOGGER.info("Patched Xaero extended-height cache namespace for {}", node.name);
        return write(node);
    }

    public static byte[] transformXaeroMinimapTile(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode method = findMethod(node, "getHeight", "getHeight", "(II)I");
        int patched = 0;
        for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null;
                instruction = instruction.getNext()) {
            if (instruction.getOpcode() != Opcodes.IRETURN) {
                continue;
            }
            method.instructions.insertBefore(instruction, list(
                    new VarInsnNode(Opcodes.ALOAD, 0),
                    new FieldInsnNode(Opcodes.GETFIELD, node.name,
                            "caveLevel", "I"),
                    new VarInsnNode(Opcodes.ALOAD, 0),
                    new FieldInsnNode(Opcodes.GETFIELD, node.name,
                            "X", "I"),
                    new VarInsnNode(Opcodes.ALOAD, 0),
                    new FieldInsnNode(Opcodes.GETFIELD, node.name,
                            "Z", "I"),
                    new VarInsnNode(Opcodes.ILOAD, 1),
                    new VarInsnNode(Opcodes.ILOAD, 2),
                    new MethodInsnNode(Opcodes.INVOKESTATIC, CLIENT_HOOKS,
                            "decodeXaeroMinimapHeight", "(IIIIII)I", false)));
            patched++;
        }
        require(patched == 1, "Expected one Xaero minimap height return, patched " + patched);
        LOGGER.info("Patched Xaero minimap cached-height decoding for {}", node.name);
        return write(node);
    }

    public static byte[] transformXaeroMapTileChunk(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode method = findMethodByName(node, "updateBuffers");
        int worldLocal = -1;
        int tileLocal = -1;
        int xLocal = -1;
        int zLocal = -1;
        int caveStartLocal = -1;
        for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null;
                instruction = instruction.getNext()) {
            if (!(instruction instanceof MethodInsnNode)) {
                continue;
            }
            MethodInsnNode call = (MethodInsnNode) instruction;
            if ("xaero/map/MapProcessor".equals(call.owner)
                    && "getWorld".equals(call.name)
                    && "()Lnet/minecraft/client/multiplayer/WorldClient;".equals(call.desc)) {
                AbstractInsnNode store = nextReal(instruction);
                require(store instanceof VarInsnNode && store.getOpcode() == Opcodes.ASTORE,
                        "Unexpected Xaero world-map world local");
                worldLocal = ((VarInsnNode) store).var;
            }
            if ("xaero/map/region/MapTile".equals(call.owner)
                    && "getWrittenCaveStart".equals(call.name) && "()I".equals(call.desc)) {
                AbstractInsnNode tileLoad = previousReal(instruction);
                AbstractInsnNode store = nextReal(instruction);
                require(tileLoad instanceof VarInsnNode
                                && tileLoad.getOpcode() == Opcodes.ALOAD
                                && store instanceof VarInsnNode
                                && store.getOpcode() == Opcodes.ISTORE,
                        "Unexpected Xaero cave-start local");
                tileLocal = ((VarInsnNode) tileLoad).var;
                caveStartLocal = ((VarInsnNode) store).var;
            }
            if ("xaero/map/region/MapTile".equals(call.owner)
                    && "getBlock".equals(call.name) && "(II)Lxaero/map/region/MapBlock;".equals(call.desc)) {
                AbstractInsnNode zLoad = previousReal(instruction);
                AbstractInsnNode xLoad = previousReal(zLoad);
                require(xLoad instanceof VarInsnNode && xLoad.getOpcode() == Opcodes.ILOAD
                                && zLoad instanceof VarInsnNode
                                && zLoad.getOpcode() == Opcodes.ILOAD,
                        "Unexpected Xaero world-map pixel locals");
                xLocal = ((VarInsnNode) xLoad).var;
                zLocal = ((VarInsnNode) zLoad).var;
            }
        }
        require(worldLocal >= 0 && tileLocal >= 0 && caveStartLocal >= 0
                        && xLocal >= 0 && zLocal >= 0,
                "Missing Xaero world-map height decoding locals");

        int patched = 0;
        for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null;
                instruction = instruction.getNext()) {
            if (!(instruction instanceof MethodInsnNode)) {
                continue;
            }
            MethodInsnNode call = (MethodInsnNode) instruction;
            if (!"xaero/map/region/texture/RegionTexture".equals(call.owner)
                    && !"xaero/map/region/texture/LeafRegionTexture".equals(call.owner)) {
                continue;
            }
            if (!("getHeight".equals(call.name) || "getTopHeight".equals(call.name))
                    || !"(II)I".equals(call.desc)) {
                continue;
            }
            method.instructions.insert(instruction, list(
                    new VarInsnNode(Opcodes.ILOAD, caveStartLocal),
                    new VarInsnNode(Opcodes.ALOAD, worldLocal),
                    new VarInsnNode(Opcodes.ALOAD, tileLocal),
                    new MethodInsnNode(Opcodes.INVOKEVIRTUAL, "xaero/map/region/MapTile",
                            "getChunkX", "()I", false),
                    new VarInsnNode(Opcodes.ALOAD, tileLocal),
                    new MethodInsnNode(Opcodes.INVOKEVIRTUAL, "xaero/map/region/MapTile",
                            "getChunkZ", "()I", false),
                    new VarInsnNode(Opcodes.ILOAD, xLocal),
                    new VarInsnNode(Opcodes.ILOAD, zLocal),
                    new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS,
                            "decodeXaeroWorldMapHeightAt",
                            "(IILnet/minecraft/world/World;IIII)I", false)));
            patched++;
        }
        require(patched == 2, "Expected two Xaero world-map height reads, patched " + patched);
        LOGGER.info("Patched Xaero world-map cached-height decoding for {}", node.name);
        return write(node);
    }

    public static byte[] transformXaeroMapBlock(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode method = findMethodByName(node, "fixHeightType");
        int patched = 0;
        for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null;
                instruction = instruction.getNext()) {
            if (!(instruction instanceof MethodInsnNode)) {
                continue;
            }
            MethodInsnNode call = (MethodInsnNode) instruction;
            boolean mapBlockHeight = "xaero/map/region/MapBlock".equals(call.owner)
                    && "getEffectiveHeight".equals(call.name) && call.desc.endsWith(")I");
            boolean textureHeight = "xaero/map/region/texture/LeafRegionTexture".equals(call.owner)
                    && "getHeight".equals(call.name) && "(II)I".equals(call.desc);
            if (!mapBlockHeight && !textureHeight) {
                continue;
            }
            method.instructions.insert(instruction, list(
                    new VarInsnNode(Opcodes.ILOAD, 8),
                    new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS,
                            "decodeXaeroHeightNearReference", "(II)I", false)));
            patched++;
        }
        require(patched == 5, "Expected five Xaero world-map slope heights, patched " + patched);
        LOGGER.info("Patched Xaero world-map extended surface slopes for {}", node.name);
        return write(node);
    }

    public static byte[] transformXaeroCaveOptions(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode method = findMethodByName(node, "createSlider");
        int patched = 0;
        for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null;) {
            AbstractInsnNode next = instruction.getNext();
            if (!isIntConstant(instruction, 255)) {
                instruction = next;
                continue;
            }
            AbstractInsnNode maxStore = nextReal(instruction);
            AbstractInsnNode minStore = previousReal(instruction);
            AbstractInsnNode minZero = previousReal(minStore);
            if (!(maxStore instanceof VarInsnNode) || maxStore.getOpcode() != Opcodes.ISTORE
                    || !(minStore instanceof VarInsnNode)
                    || minStore.getOpcode() != Opcodes.ISTORE
                    || !isIntConstant(minZero, 0)) {
                instruction = next;
                continue;
            }
            method.instructions.insertBefore(minZero, new MethodInsnNode(Opcodes.INVOKESTATIC,
                    CLIENT_HOOKS, "currentWorldMinY", "()I", false));
            method.instructions.remove(minZero);
            method.instructions.insertBefore(instruction, new MethodInsnNode(Opcodes.INVOKESTATIC,
                    CLIENT_HOOKS, "currentWorldMaxYInclusive", "()I", false));
            method.instructions.remove(instruction);
            patched++;
            instruction = next;
        }
        require(patched == 1, "Expected one Xaero cave slider range, patched " + patched);
        LOGGER.info("Patched Xaero cave-mode slider world-height range for {}", node.name);
        return write(node);
    }

    public static void patchXaeroCaveDetector(MethodNode method, int worldLocal) {
        int yLocal = -1;
        int topLocal = -1;
        int lowerBoundPatched = 0;
        for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null;
                instruction = instruction.getNext()) {
            if (!(instruction instanceof MethodInsnNode)) {
                continue;
            }
            MethodInsnNode call = (MethodInsnNode) instruction;
            if (call.getOpcode() != Opcodes.INVOKESTATIC || !"java/lang/Math".equals(call.owner)
                    || !"max".equals(call.name) || !"(II)I".equals(call.desc)) {
                continue;
            }
            AbstractInsnNode lowerZero = previousReal(instruction);
            AbstractInsnNode store = nextReal(instruction);
            if (!isIntConstant(lowerZero, 0) || !(store instanceof VarInsnNode)
                    || store.getOpcode() != Opcodes.ISTORE) {
                continue;
            }
            replaceIntConstantWithWorldHook(method, lowerZero, worldLocal, "minY");
            yLocal = ((VarInsnNode) store).var;
            lowerBoundPatched++;
            break;
        }
        require(lowerBoundPatched == 1 && yLocal >= 0,
                "Missing Xaero cave detector lower bound");

        for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null;
                instruction = instruction.getNext()) {
            if (!(instruction instanceof VarInsnNode) || instruction.getOpcode() != Opcodes.ILOAD
                    || ((VarInsnNode) instruction).var != yLocal) {
                continue;
            }
            AbstractInsnNode bottomStore = nextReal(instruction);
            AbstractInsnNode minusOne = nextReal(bottomStore);
            AbstractInsnNode topStore = nextReal(minusOne);
            if (bottomStore instanceof VarInsnNode && bottomStore.getOpcode() == Opcodes.ISTORE
                    && isIntConstant(minusOne, -1) && topStore instanceof VarInsnNode
                    && topStore.getOpcode() == Opcodes.ISTORE) {
                topLocal = ((VarInsnNode) topStore).var;
                break;
            }
        }
        require(topLocal >= 0, "Missing Xaero cave detector top local");

        int zeroComparisonsPatched = 0;
        for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null;
                instruction = instruction.getNext()) {
            if (!(instruction instanceof JumpInsnNode)
                    || instruction.getOpcode() != Opcodes.IFGE) {
                continue;
            }
            AbstractInsnNode load = previousReal(instruction);
            if (!(load instanceof VarInsnNode) || load.getOpcode() != Opcodes.ILOAD) {
                continue;
            }
            int variable = ((VarInsnNode) load).var;
            if (variable != yLocal && variable != topLocal) {
                continue;
            }
            method.instructions.insertBefore(instruction, list(
                    new VarInsnNode(Opcodes.ALOAD, worldLocal),
                    new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "minY",
                            "(Lnet/minecraft/world/World;)I", false)));
            ((JumpInsnNode) instruction).setOpcode(Opcodes.IF_ICMPGE);
            zeroComparisonsPatched++;
        }
        require(zeroComparisonsPatched == 2,
                "Expected two Xaero cave detector lower comparisons, patched "
                        + zeroComparisonsPatched);

        patchXaeroMaxYConstants(method, worldLocal, 3);

        int playerSectionLocal = -1;
        for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null;
                instruction = instruction.getNext()) {
            if (instruction.getOpcode() != Opcodes.ISHR) {
                continue;
            }
            AbstractInsnNode four = previousReal(instruction);
            AbstractInsnNode loadY = previousReal(four);
            AbstractInsnNode store = nextReal(instruction);
            if (!isIntConstant(four, 4) || !(loadY instanceof VarInsnNode)
                    || loadY.getOpcode() != Opcodes.ILOAD
                    || ((VarInsnNode) loadY).var != yLocal
                    || !(store instanceof VarInsnNode) || store.getOpcode() != Opcodes.ISTORE) {
                continue;
            }
            method.instructions.insertBefore(four, list(
                    new VarInsnNode(Opcodes.ALOAD, worldLocal),
                    new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "storageIndex",
                            "(ILnet/minecraft/world/World;)I", false)));
            method.instructions.remove(four);
            method.instructions.remove(instruction);
            playerSectionLocal = ((VarInsnNode) store).var;
            break;
        }
        require(playerSectionLocal >= 0, "Missing Xaero cave detector section index");

        int loopSectionLocal = -1;
        for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null;
                instruction = instruction.getNext()) {
            if (!(instruction instanceof VarInsnNode) || instruction.getOpcode() != Opcodes.ILOAD
                    || ((VarInsnNode) instruction).var != playerSectionLocal) {
                continue;
            }
            AbstractInsnNode store = nextReal(instruction);
            if (store instanceof VarInsnNode && store.getOpcode() == Opcodes.ISTORE) {
                loopSectionLocal = ((VarInsnNode) store).var;
                break;
            }
        }
        require(loopSectionLocal >= 0, "Missing Xaero cave detector section loop");

        int sectionYPatched = 0;
        for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null;) {
            AbstractInsnNode next = instruction.getNext();
            if (instruction.getOpcode() == Opcodes.ISHL) {
                AbstractInsnNode four = previousReal(instruction);
                AbstractInsnNode loadSection = previousReal(four);
                if (isIntConstant(four, 4) && loadSection instanceof VarInsnNode
                        && loadSection.getOpcode() == Opcodes.ILOAD
                        && ((VarInsnNode) loadSection).var == loopSectionLocal) {
                    method.instructions.insertBefore(four, list(
                            new VarInsnNode(Opcodes.ALOAD, worldLocal),
                            new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS,
                                    "sectionMinYForStorageIndex",
                                    "(ILnet/minecraft/world/World;)I", false)));
                    method.instructions.remove(four);
                    method.instructions.remove(instruction);
                    sectionYPatched++;
                }
            }
            instruction = next;
        }
        require(sectionYPatched == 2,
                "Expected two Xaero cave detector section heights, patched " + sectionYPatched);
    }

    public static void patchXaeroLowYFloor(MethodNode method, int worldLocal,
            boolean patchInitialValue) {
        int lowYLocal = -1;
        AbstractInsnNode clampAssignment = null;
        JumpInsnNode comparison = null;
        for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null;
                instruction = instruction.getNext()) {
            if (!(instruction instanceof JumpInsnNode)
                    || instruction.getOpcode() != Opcodes.IFGE) {
                continue;
            }
            AbstractInsnNode load = previousReal(instruction);
            AbstractInsnNode zero = nextReal(instruction);
            AbstractInsnNode store = nextReal(zero);
            if (!(load instanceof VarInsnNode) || load.getOpcode() != Opcodes.ILOAD
                    || !isIntConstant(zero, 0) || !(store instanceof VarInsnNode)
                    || store.getOpcode() != Opcodes.ISTORE
                    || ((VarInsnNode) load).var != ((VarInsnNode) store).var) {
                continue;
            }
            lowYLocal = ((VarInsnNode) load).var;
            comparison = (JumpInsnNode) instruction;
            clampAssignment = zero;
            break;
        }
        require(lowYLocal >= 0 && comparison != null,
                "Missing Xaero cave scan lower-bound clamp in " + method.name);

        method.instructions.insertBefore(comparison, list(
                new VarInsnNode(Opcodes.ALOAD, worldLocal),
                new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "minY",
                        "(Lnet/minecraft/world/World;)I", false)));
        comparison.setOpcode(Opcodes.IF_ICMPGE);
        replaceIntConstantWithWorldHook(method, clampAssignment, worldLocal, "minY");

        if (!patchInitialValue) {
            return;
        }
        AbstractInsnNode initialValue = null;
        for (AbstractInsnNode instruction = comparison.getPrevious(); instruction != null;
                instruction = instruction.getPrevious()) {
            if (!(instruction instanceof VarInsnNode) || instruction.getOpcode() != Opcodes.ISTORE
                    || ((VarInsnNode) instruction).var != lowYLocal) {
                continue;
            }
            AbstractInsnNode value = previousReal(instruction);
            if (isIntConstant(value, 0)) {
                initialValue = value;
                break;
            }
        }
        require(initialValue != null, "Missing Xaero initial cave scan lower bound");
        replaceIntConstantWithWorldHook(method, initialValue, worldLocal, "minY");
    }

    public static void patchXaeroMaxYConstants(MethodNode method, int worldLocal,
            int expected) {
        int patched = 0;
        for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null;) {
            AbstractInsnNode next = instruction.getNext();
            if (isIntConstant(instruction, 255)
                    && (nextReal(instruction) == null
                            || nextReal(instruction).getOpcode() != Opcodes.IAND)) {
                replaceIntConstantWithWorldHook(method, instruction, worldLocal, "maxYInclusive");
                patched++;
            }
            instruction = next;
        }
        require(patched == expected,
                "Expected " + expected + " Xaero max-Y constants in " + method.name
                        + ", patched " + patched);
    }

    public static int patchXaeroWorldMapEffectiveHeights(MethodNode method,
            int caveStartLocal) {
        int surfaceReferenceLocal = -1;
        for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null;
                instruction = instruction.getNext()) {
            if (!(instruction instanceof MethodInsnNode)) {
                continue;
            }
            MethodInsnNode call = (MethodInsnNode) instruction;
            if (!"net/minecraft/world/chunk/Chunk".equals(call.owner)
                    || !("getHeightValue".equals(call.name)
                            || "func_76611_b".equals(call.name))
                    || !"(II)I".equals(call.desc)) {
                continue;
            }
            AbstractInsnNode store = nextReal(instruction);
            require(store instanceof VarInsnNode && store.getOpcode() == Opcodes.ISTORE,
                    "Unexpected Xaero world-map surface height local");
            call.setOpcode(Opcodes.INVOKESTATIC);
            call.owner = HOOKS;
            call.name = "getXaeroSurfaceHeight";
            call.desc = "(Lnet/minecraft/world/chunk/Chunk;II)I";
            call.itf = false;
            surfaceReferenceLocal = ((VarInsnNode) store).var;
            break;
        }
        require(surfaceReferenceLocal >= 0, "Missing Xaero world-map surface height local");

        int patched = 0;
        for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null;
                instruction = instruction.getNext()) {
            if (!(instruction instanceof MethodInsnNode)) {
                continue;
            }
            MethodInsnNode call = (MethodInsnNode) instruction;
            if (!"xaero/map/region/MapBlock".equals(call.owner)
                    || !"getEffectiveHeight".equals(call.name) || !call.desc.endsWith(")I")) {
                continue;
            }
            method.instructions.insert(instruction, list(
                    new VarInsnNode(Opcodes.ILOAD, caveStartLocal),
                    new VarInsnNode(Opcodes.ILOAD, surfaceReferenceLocal),
                    new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS,
                            "decodeXaeroWorldMapHeight", "(III)I", false)));
            patched++;
        }
        return patched;
    }

    public static void replaceIntConstantWithWorldHook(MethodNode method,
            AbstractInsnNode constant, int worldLocal, String hook) {
        method.instructions.insertBefore(constant, list(
                new VarInsnNode(Opcodes.ALOAD, worldLocal),
                new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, hook,
                        "(Lnet/minecraft/world/World;)I", false)));
        method.instructions.remove(constant);
    }

    public static void replaceIntConstantWithWorldHook(MethodNode method,
            AbstractInsnNode constant, int thisLocal, String worldField, String worldDesc,
            String hook) {
        method.instructions.insertBefore(constant, list(
                new VarInsnNode(Opcodes.ALOAD, thisLocal),
                new FieldInsnNode(Opcodes.GETFIELD,
                        "xaero/map/MapProcessor", worldField, worldDesc),
                new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, hook,
                        "(Lnet/minecraft/world/World;)I", false)));
        method.instructions.remove(constant);
    }

    public static byte[] transformVoxelMap(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode newWorld = findMethod(node, "newWorld", "newWorld",
                "(Lnet/minecraft/world/World;)V");
        newWorld.instructions.insertBefore(newWorld.instructions.getFirst(), list(
                new VarInsnNode(Opcodes.ALOAD, 1),
                new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "setVoxelMapWorld",
                        "(Lnet/minecraft/world/World;)V", false),
                new VarInsnNode(Opcodes.ALOAD, 0),
                new VarInsnNode(Opcodes.ALOAD, 1),
                new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "maxYExclusive",
                        "(Lnet/minecraft/world/World;)I", false),
                new FieldInsnNode(Opcodes.PUTFIELD, node.name,
                        "worldHeight", "I")));

        MethodNode blockHeight = findMethod(node, "getBlockHeight", "getBlockHeight",
                "(ZZLnet/minecraft/world/World;II)I");
        replace(blockHeight, list(
                new VarInsnNode(Opcodes.ILOAD, 1),
                new VarInsnNode(Opcodes.ILOAD, 2),
                new VarInsnNode(Opcodes.ALOAD, 3),
                new VarInsnNode(Opcodes.ILOAD, 4),
                new VarInsnNode(Opcodes.ILOAD, 5),
                new VarInsnNode(Opcodes.ALOAD, 0),
                new FieldInsnNode(Opcodes.GETFIELD, node.name,
                        "lastY", "I"),
                new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "getVoxelMapBlockHeight",
                        "(ZZLnet/minecraft/world/World;III)I", false),
                new InsnNode(Opcodes.IRETURN)));

        MethodNode seafloor = findMethod(node, "getSeafloorHeight", "getSeafloorHeight",
                "(Lnet/minecraft/world/World;III)[I");
        replace(seafloor, list(
                new VarInsnNode(Opcodes.ALOAD, 1),
                new VarInsnNode(Opcodes.ILOAD, 2),
                new VarInsnNode(Opcodes.ILOAD, 3),
                new VarInsnNode(Opcodes.ILOAD, 4),
                new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS,
                        "getVoxelMapSeafloorHeight",
                        "(Lnet/minecraft/world/World;III)[I", false),
                new InsnNode(Opcodes.ARETURN)));
        int clamps = patchVoxelMapHeightClamps(node);
        require(clamps == 3, "Expected three VoxelMap world-height clamps, patched " + clamps);
        LOGGER.info("Patched VoxelMap live-map height scans and bounds");
        return write(node);
    }

    public static byte[] transformVoxelMapData(byte[] basicClass) {
        ClassNode node = read(basicClass);
        patchVoxelMapDataGetter(node, "getHeight", 0);
        patchVoxelMapDataGetter(node, "getOceanFloorHeight", 4);
        patchVoxelMapDataGetter(node, "getTransparentHeight", 8);
        patchVoxelMapDataGetter(node, "getFoliageHeight", 12);
        patchVoxelMapDataSetter(node, "setHeight", 0);
        patchVoxelMapDataSetter(node, "setOceanFloorHeight", 4);
        patchVoxelMapDataSetter(node, "setTransparentHeight", 8);
        patchVoxelMapDataSetter(node, "setFoliageHeight", 12);
        LOGGER.info("Patched VoxelMap persistent height encoding for extended worlds");
        return write(node);
    }

    public static byte[] transformVoxelMapWaypointTeleport(byte[] basicClass,
            String methodName, String methodDesc) {
        ClassNode node = read(basicClass);
        MethodNode method = findMethod(node, methodName, methodName, methodDesc);
        int patched = 0;
        for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null;) {
            AbstractInsnNode next = instruction.getNext();
            if (instruction instanceof MethodInsnNode) {
                MethodInsnNode getY = (MethodInsnNode) instruction;
                AbstractInsnNode fallbackJump = nextReal(getY);
                if (getY.getOpcode() == Opcodes.INVOKEVIRTUAL
                        && "com/mamiyaotaru/voxelmap/util/Waypoint".equals(getY.owner)
                        && "getY".equals(getY.name) && "()I".equals(getY.desc)
                        && fallbackJump instanceof JumpInsnNode
                        && fallbackJump.getOpcode() == Opcodes.IFLE) {
                    JumpInsnNode oldJump = (JumpInsnNode) fallbackJump;
                    method.instructions.insertBefore(oldJump, list(
                            new MethodInsnNode(Opcodes.INVOKESTATIC, CLIENT_HOOKS,
                                    "shouldUseVoxelMapWaypointFallback", "(I)Z", false),
                            new JumpInsnNode(Opcodes.IFNE, oldJump.label)));
                    method.instructions.remove(oldJump);
                    patched++;
                }
            }
            instruction = next;
        }
        require(patched == 1, "Expected one VoxelMap waypoint teleport height fallback in "
                + node.name + "." + methodName + ", patched " + patched);
        LOGGER.info("Patched VoxelMap waypoint teleport height in {}", node.name);
        return write(node);
    }

    public static void patchVoxelMapDataGetter(ClassNode node, String name, int bit) {
        MethodNode method = findMethod(node, name, name, "(II)I");
        replace(method, list(
                new VarInsnNode(Opcodes.ALOAD, 0),
                new VarInsnNode(Opcodes.ILOAD, 1),
                new VarInsnNode(Opcodes.ILOAD, 2),
                new IntInsnNode(Opcodes.BIPUSH, bit),
                new MethodInsnNode(Opcodes.INVOKEVIRTUAL, node.name, "getData",
                        "(III)B", false),
                new IntInsnNode(Opcodes.SIPUSH, 255),
                new InsnNode(Opcodes.IAND),
                new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "decodeVoxelMapHeight",
                        "(I)I", false),
                new InsnNode(Opcodes.IRETURN)));
    }

    public static void patchVoxelMapDataSetter(ClassNode node, String name, int bit) {
        MethodNode method = findMethod(node, name, name, "(III)V");
        replace(method, list(
                new VarInsnNode(Opcodes.ALOAD, 0),
                new VarInsnNode(Opcodes.ILOAD, 1),
                new VarInsnNode(Opcodes.ILOAD, 2),
                new IntInsnNode(Opcodes.BIPUSH, bit),
                new VarInsnNode(Opcodes.ILOAD, 3),
                new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "encodeVoxelMapHeight",
                        "(I)I", false),
                new InsnNode(Opcodes.I2B),
                new MethodInsnNode(Opcodes.INVOKEVIRTUAL, node.name, "setData",
                        "(IIIB)V", false),
                new InsnNode(Opcodes.RETURN)));
    }

    public static int patchVoxelMapHeightClamps(ClassNode node) {
        int patched = 0;
        for (MethodNode method : node.methods) {
            for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null;) {
                AbstractInsnNode next = instruction.getNext();
                if (!(instruction instanceof MethodInsnNode)
                        || instruction.getOpcode() != Opcodes.INVOKESTATIC) {
                    instruction = next;
                    continue;
                }
                MethodInsnNode max = (MethodInsnNode) instruction;
                if (!"java/lang/Math".equals(max.owner) || !"max".equals(max.name)
                        || !"(II)I".equals(max.desc)) {
                    instruction = next;
                    continue;
                }
                AbstractInsnNode zero = previousReal(instruction);
                AbstractInsnNode minimum = previousReal(zero);
                if (zero == null || zero.getOpcode() != Opcodes.ICONST_0
                        || !(minimum instanceof MethodInsnNode)
                        || !"java/lang/Math".equals(((MethodInsnNode) minimum).owner)
                        || !"min".equals(((MethodInsnNode) minimum).name)
                        || !"(II)I".equals(((MethodInsnNode) minimum).desc)) {
                    instruction = next;
                    continue;
                }
                InsnList replacement = new InsnList();
                int worldLocal = findWorldArgumentLocal(method);
                if (worldLocal >= 0) {
                    replacement.add(new VarInsnNode(Opcodes.ALOAD, worldLocal));
                } else {
                    replacement.add(new VarInsnNode(Opcodes.ALOAD, 0));
                    replacement.add(new FieldInsnNode(Opcodes.GETFIELD,
                            node.name, "world", "Lnet/minecraft/world/World;"));
                }
                replacement.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS,
                        "clampYToWorld", "(ILnet/minecraft/world/World;)I", false));
                method.instructions.insertBefore(zero, replacement);
                method.instructions.remove(zero);
                method.instructions.remove(instruction);
                patched++;
                instruction = next;
            }
        }
        return patched;
    }

    public static int findWorldArgumentLocal(MethodNode method) {
        Type[] arguments = Type.getArgumentTypes(method.desc);
        int local = (method.access & Opcodes.ACC_STATIC) == 0 ? 1 : 0;
        for (Type argument : arguments) {
            if ("Lnet/minecraft/world/World;".equals(argument.getDescriptor())) {
                return local;
            }
            local += argument.getSize();
        }
        return -1;
    }

    public static byte[] transformOverworldStructures(byte[] basicClass) {
        ClassNode node = read(basicClass);
        String hooks = "xy177/farmersfuturedelight/common/worldgen/FFDStructureHooks";
        MethodNode generate = findMethod(node, "generateChunk", "func_185932_a", "(II)Lnet/minecraft/world/chunk/Chunk;");
        int patched = 0;
        for (AbstractInsnNode instruction = generate.instructions.getFirst(); instruction != null; instruction = instruction.getNext()) {
            if (!(instruction instanceof MethodInsnNode)) continue;
            MethodInsnNode call = (MethodInsnNode) instruction;
            if ((!"setBlocksInChunk".equals(call.name) && !"func_185976_a".equals(call.name))
                    || !"(IILnet/minecraft/world/chunk/ChunkPrimer;)V".equals(call.desc)) continue;
            AbstractInsnNode argument = call.getPrevious();
            while (argument != null && argument.getOpcode() < 0) argument = argument.getPrevious();
            require(argument instanceof VarInsnNode && argument.getOpcode() == Opcodes.ALOAD,
                    "Missing terrain primer argument");
            int primer = ((VarInsnNode) argument).var;
            generate.instructions.insert(call, list(new VarInsnNode(Opcodes.ALOAD, 0),
                    new VarInsnNode(Opcodes.ILOAD, 1), new VarInsnNode(Opcodes.ILOAD, 2),
                    new VarInsnNode(Opcodes.ALOAD, primer), new MethodInsnNode(Opcodes.INVOKESTATIC,
                            hooks, "applyLegacyTerrain", "(Lnet/minecraft/world/gen/ChunkGeneratorOverworld;IILnet/minecraft/world/chunk/ChunkPrimer;)V", false)));
            patched++;
        }
        require(patched == 1, "Expected one overworld base-terrain call, patched " + patched);
        MethodNode locate = findMethod(node, "getNearestStructurePos", "func_180513_a",
                "(Lnet/minecraft/world/World;Ljava/lang/String;Lnet/minecraft/util/math/BlockPos;Z)Lnet/minecraft/util/math/BlockPos;");
        MethodNode inside = findMethod(node, "isInsideStructure", "func_193414_a",
                "(Lnet/minecraft/world/World;Ljava/lang/String;Lnet/minecraft/util/math/BlockPos;)Z");
        for (AbstractInsnNode instruction = locate.instructions.getFirst(); instruction != null; instruction = instruction.getNext()) {
            if (instruction.getOpcode() != Opcodes.ARETURN) continue;
            locate.instructions.insertBefore(instruction, list(new VarInsnNode(Opcodes.ALOAD, 1),
                    new VarInsnNode(Opcodes.ALOAD, 2), new VarInsnNode(Opcodes.ALOAD, 3), new VarInsnNode(Opcodes.ILOAD, 4),
                    new MethodInsnNode(Opcodes.INVOKESTATIC, hooks, "locate",
                            "(Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/world/World;Ljava/lang/String;Lnet/minecraft/util/math/BlockPos;Z)Lnet/minecraft/util/math/BlockPos;", false)));
        }
        for (AbstractInsnNode instruction = inside.instructions.getFirst(); instruction != null; instruction = instruction.getNext()) {
            if (instruction.getOpcode() != Opcodes.IRETURN) continue;
            inside.instructions.insertBefore(instruction, list(new VarInsnNode(Opcodes.ALOAD, 1),
                    new VarInsnNode(Opcodes.ALOAD, 2), new VarInsnNode(Opcodes.ALOAD, 3),
                    new MethodInsnNode(Opcodes.INVOKESTATIC, hooks, "isInside",
                            "(ZLnet/minecraft/world/World;Ljava/lang/String;Lnet/minecraft/util/math/BlockPos;)Z", false)));
        }
        interceptStructureQueries(locate, inside);
        LOGGER.info("Patched modern structure terrain, location and containment into overworld generation");
        return write(node);
    }

    private static void interceptStructureQueries(MethodNode locate, MethodNode inside) {
        String queries = "xy177/farmersfuturedelight/common/worldgen/FFDStructureQueries";
        String worldAndName = "(Lnet/minecraft/world/World;Ljava/lang/String;";
        String position = "Lnet/minecraft/util/math/BlockPos;";
        LabelNode vanillaLocate = new LabelNode();
        locate.instructions.insert(list(new VarInsnNode(Opcodes.ALOAD, 1), new VarInsnNode(Opcodes.ALOAD, 2),
                new MethodInsnNode(Opcodes.INVOKESTATIC, queries, "manages", worldAndName + ")Z", false),
                new JumpInsnNode(Opcodes.IFEQ, vanillaLocate),
                new VarInsnNode(Opcodes.ALOAD, 1), new VarInsnNode(Opcodes.ALOAD, 2),
                new VarInsnNode(Opcodes.ALOAD, 3), new VarInsnNode(Opcodes.ILOAD, 4), new IntInsnNode(Opcodes.BIPUSH, 100),
                new MethodInsnNode(Opcodes.INVOKESTATIC, queries, "locate", worldAndName + position + "ZI)" + position, false),
                new InsnNode(Opcodes.ARETURN), vanillaLocate, new FrameNode(Opcodes.F_SAME, 0, null, 0, null)));
        LabelNode vanillaInside = new LabelNode();
        inside.instructions.insert(list(new VarInsnNode(Opcodes.ALOAD, 1), new VarInsnNode(Opcodes.ALOAD, 2),
                new MethodInsnNode(Opcodes.INVOKESTATIC, queries, "manages", worldAndName + ")Z", false),
                new JumpInsnNode(Opcodes.IFEQ, vanillaInside),
                new VarInsnNode(Opcodes.ALOAD, 1), new VarInsnNode(Opcodes.ALOAD, 2), new VarInsnNode(Opcodes.ALOAD, 3),
                new MethodInsnNode(Opcodes.INVOKESTATIC, queries, "inside", worldAndName + position + ")Z", false),
                new InsnNode(Opcodes.IRETURN), vanillaInside, new FrameNode(Opcodes.F_SAME, 0, null, 0, null)));
    }

    public static byte[] transformBiomesOPlentyStructures(byte[] basicClass) {
        ClassNode node = read(basicClass);
        String hooks = "xy177/farmersfuturedelight/common/worldgen/FFDStructureHooks";
        MethodNode locate = findMethod(node, "getNearestStructurePos", "func_180513_a",
                "(Lnet/minecraft/world/World;Ljava/lang/String;Lnet/minecraft/util/math/BlockPos;Z)Lnet/minecraft/util/math/BlockPos;");
        MethodNode inside = findMethod(node, "isInsideStructure", "func_193414_a",
                "(Lnet/minecraft/world/World;Ljava/lang/String;Lnet/minecraft/util/math/BlockPos;)Z");
        int locateReturns = 0;
        for (AbstractInsnNode instruction : locate.instructions.toArray()) {
            if (instruction.getOpcode() != Opcodes.ARETURN) continue;
            locate.instructions.insertBefore(instruction, list(new VarInsnNode(Opcodes.ALOAD, 1),
                    new VarInsnNode(Opcodes.ALOAD, 2), new VarInsnNode(Opcodes.ALOAD, 3),
                    new VarInsnNode(Opcodes.ILOAD, 4), new MethodInsnNode(Opcodes.INVOKESTATIC,
                            hooks, "locate",
                            "(Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/world/World;Ljava/lang/String;"
                                    + "Lnet/minecraft/util/math/BlockPos;Z)Lnet/minecraft/util/math/BlockPos;", false)));
            locateReturns++;
        }
        int insideReturns = 0;
        for (AbstractInsnNode instruction : inside.instructions.toArray()) {
            if (instruction.getOpcode() != Opcodes.IRETURN) continue;
            inside.instructions.insertBefore(instruction, list(new VarInsnNode(Opcodes.ALOAD, 1),
                    new VarInsnNode(Opcodes.ALOAD, 2), new VarInsnNode(Opcodes.ALOAD, 3),
                    new MethodInsnNode(Opcodes.INVOKESTATIC, hooks, "isInside",
                            "(ZLnet/minecraft/world/World;Ljava/lang/String;Lnet/minecraft/util/math/BlockPos;)Z", false)));
            insideReturns++;
        }
        require(locateReturns == 1, "Expected one Biomes O' Plenty structure-locate return, patched " + locateReturns);
        require(insideReturns > 0, "Expected Biomes O' Plenty structure-containment returns, patched " + insideReturns);
        interceptStructureQueries(locate, inside);
        LOGGER.info("Patched Biomes O' Plenty structure location and containment");
        return write(node);
    }

    public static byte[] transformStructureStart(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode method = findMethod(node, "generateStructure", "func_75068_a",
                "(Lnet/minecraft/world/World;Ljava/util/Random;"
                        + "Lnet/minecraft/world/gen/structure/StructureBoundingBox;)V");
        method.instructions.insert(list(
                new VarInsnNode(Opcodes.ALOAD, 0),
                new VarInsnNode(Opcodes.ALOAD, 1),
                new VarInsnNode(Opcodes.ALOAD, 3),
                new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS,
                        "beginCompatStructure",
                        "(Lnet/minecraft/world/gen/structure/StructureStart;"
                                + "Lnet/minecraft/world/World;"
                                + "Lnet/minecraft/world/gen/structure/StructureBoundingBox;)V",
                        false)));
        int patched = 0;
        for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null;
             instruction = instruction.getNext()) {
            if (instruction.getOpcode() != Opcodes.RETURN) {
                continue;
            }
            method.instructions.insertBefore(instruction, list(
                    new VarInsnNode(Opcodes.ALOAD, 0),
                    new VarInsnNode(Opcodes.ALOAD, 1),
                    new VarInsnNode(Opcodes.ALOAD, 3),
                    new MethodInsnNode(Opcodes.INVOKESTATIC, MINESHAFT_HOOKS,
                            "addModernMineshaftSupports",
                            "(Lnet/minecraft/world/gen/structure/StructureStart;"
                                    + "Lnet/minecraft/world/World;"
                                    + "Lnet/minecraft/world/gen/structure/StructureBoundingBox;)V",
                            false),
                    new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS,
                            "endExtendedWorldgenHeight", "()V", false)));
            patched++;
        }
        require(patched == 1, "Expected one structure generation return, patched " + patched);
        LOGGER.info("Patched completed mineshafts with support columns and hanging chains");
        return write(node);
    }

    public static byte[] transformAncientWarfareStructureBuilder(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode placeBlock = findMethod(node, "placeBlock", "placeBlock",
                "(Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/state/IBlockState;I)Z");
        int blockLowerBounds = 0;
        for (AbstractInsnNode instruction = placeBlock.instructions.getFirst(); instruction != null;
                instruction = instruction.getNext()) {
            if (!(instruction instanceof MethodInsnNode)
                    || instruction.getOpcode() != Opcodes.INVOKEVIRTUAL) {
                continue;
            }
            MethodInsnNode call = (MethodInsnNode) instruction;
            if (!"net/minecraft/util/math/BlockPos".equals(call.owner)
                    || !"()I".equals(call.desc)
                    || !("getY".equals(call.name) || "func_177956_o".equals(call.name))) {
                continue;
            }
            AbstractInsnNode jumpNode = nextReal(instruction);
            if (!(jumpNode instanceof JumpInsnNode)
                    || jumpNode.getOpcode() != Opcodes.IFLE) {
                continue;
            }
            placeBlock.instructions.insertBefore(jumpNode, list(
                    new VarInsnNode(Opcodes.ALOAD, 0),
                    new FieldInsnNode(Opcodes.GETFIELD, node.name, "world",
                            "Lnet/minecraft/world/World;"),
                    new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "minY",
                            "(Lnet/minecraft/world/World;)I", false)));
            JumpInsnNode jump =
                    (JumpInsnNode) jumpNode;
            placeBlock.instructions.set(jump,
                    new JumpInsnNode(Opcodes.IF_ICMPLT, jump.label));
            blockLowerBounds++;
            break;
        }
        require(blockLowerBounds == 1,
                "Expected one Ancient Warfare StructureBuilder lower bound, patched " + blockLowerBounds);

        MethodNode placeRule = findMethod(node, "placeRule", "placeRule",
                "(Lnet/shadowmage/ancientwarfare/structure/api/TemplateRule;)V");
        int ruleLowerBounds = 0;
        for (AbstractInsnNode instruction = placeRule.instructions.getFirst(); instruction != null;
                instruction = instruction.getNext()) {
            if (!(instruction instanceof MethodInsnNode)
                    || instruction.getOpcode() != Opcodes.INVOKEVIRTUAL) {
                continue;
            }
            MethodInsnNode call = (MethodInsnNode) instruction;
            if (!"net/minecraft/util/math/BlockPos".equals(call.owner)
                    || !"()I".equals(call.desc)
                    || !("getY".equals(call.name) || "func_177956_o".equals(call.name))) {
                continue;
            }
            AbstractInsnNode jumpNode = nextReal(instruction);
            if (!(jumpNode instanceof JumpInsnNode)
                    || jumpNode.getOpcode() != Opcodes.IFGT) {
                continue;
            }
            placeRule.instructions.insertBefore(jumpNode, list(
                    new VarInsnNode(Opcodes.ALOAD, 0),
                    new FieldInsnNode(Opcodes.GETFIELD, node.name, "world",
                            "Lnet/minecraft/world/World;"),
                    new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "minY",
                            "(Lnet/minecraft/world/World;)I", false)));
            JumpInsnNode jump =
                    (JumpInsnNode) jumpNode;
            placeRule.instructions.set(jump,
                    new JumpInsnNode(Opcodes.IF_ICMPGE, jump.label));
            ruleLowerBounds++;
            break;
        }
        require(ruleLowerBounds == 1,
                "Expected one Ancient Warfare StructureBuilder rule lower bound, patched " + ruleLowerBounds);

        MethodNode topSolid = findMethod(node, "isTopBlockSolid", "isTopBlockSolid",
                "(Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;)Z");
        int topSolidLowerBounds = 0;
        for (AbstractInsnNode instruction = topSolid.instructions.getFirst(); instruction != null;
                instruction = instruction.getNext()) {
            if (!(instruction instanceof JumpInsnNode)
                    || instruction.getOpcode() != Opcodes.IFLT) {
                continue;
            }
            topSolid.instructions.insertBefore(instruction, list(
                    new VarInsnNode(Opcodes.ALOAD, 1),
                    new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "minY",
                            "(Lnet/minecraft/world/World;)I", false)));
            JumpInsnNode jump =
                    (JumpInsnNode) instruction;
            topSolid.instructions.set(jump,
                    new JumpInsnNode(Opcodes.IF_ICMPLT, jump.label));
            topSolidLowerBounds++;
            break;
        }
        require(topSolidLowerBounds == 1,
                "Expected one Ancient Warfare top-solid lower bound, patched " + topSolidLowerBounds);
        LOGGER.info("Patched Ancient Warfare structure placement for extended lower height");
        return write(node);
    }

    public static byte[] transformAncientWarfareWorldStructureGenerator(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode method = findMethod(node, "getTargetY", "getTargetY",
                "(Lnet/minecraft/world/World;IIZI)I");
        int patched = 0;
        for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null;
                instruction = instruction.getNext()) {
            if (!(instruction instanceof JumpInsnNode)
                    || instruction.getOpcode() != Opcodes.IFLE) {
                continue;
            }
            method.instructions.insertBefore(instruction, list(
                    new VarInsnNode(Opcodes.ALOAD, 0),
                    new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "minY",
                            "(Lnet/minecraft/world/World;)I", false)));
            JumpInsnNode jump =
                    (JumpInsnNode) instruction;
            method.instructions.set(jump,
                    new JumpInsnNode(Opcodes.IF_ICMPLT, jump.label));
            patched++;
            break;
        }
        require(patched == 1,
                "Expected one Ancient Warfare target-Y lower bound, patched " + patched);
        LOGGER.info("Patched Ancient Warfare target-Y scan for extended lower height");
        return write(node);
    }

    public static byte[] transformAncientWarfareSmoothingMatrix(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode method = findMethod(node, "decorate", "decorate",
                "(Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;)V");
        int patched = 0;
        for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null;
                instruction = instruction.getNext()) {
            if (!(instruction instanceof MethodInsnNode)) {
                continue;
            }
            MethodInsnNode call = (MethodInsnNode) instruction;
            if (!"net/minecraft/world/biome/Biome".equals(call.owner)
                    || !"(Lnet/minecraft/world/World;Ljava/util/Random;"
                            .concat("Lnet/minecraft/util/math/BlockPos;)V").equals(call.desc)
                    || !("decorate".equals(call.name) || "func_180624_a".equals(call.name))) {
                continue;
            }
            call.setOpcode(Opcodes.INVOKESTATIC);
            call.owner = "xy177/farmersfuturedelight/core/FFDHeightHooks";
            call.name = "decorateBiome";
            call.desc = "(Lnet/minecraft/world/biome/Biome;Lnet/minecraft/world/World;Ljava/util/Random;"
                    + "Lnet/minecraft/util/math/BlockPos;)V";
            patched++;
        }
        require(patched == 1,
                "Expected one Ancient Warfare biome decoration call, patched " + patched);
        LOGGER.info("Patched Ancient Warfare biome decoration for legacy height assumptions");
        return write(node);
    }

    public static byte[] transformAncientWarfareQuarry(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode method = findMethod(node, "harvestBlock", "harvestBlock",
                "(Lnet/minecraft/util/math/BlockPos;)Z");
        int patched = 0;
        for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null;
                instruction = instruction.getNext()) {
            if (!(instruction instanceof MethodInsnNode)) {
                continue;
            }
            MethodInsnNode call = (MethodInsnNode) instruction;
            if (call.getOpcode() != Opcodes.INVOKESTATIC
                    || !"net/minecraftforge/event/ForgeEventFactory".equals(call.owner)
                    || !"fireBlockHarvesting".equals(call.name)
                    || !"(Ljava/util/List;Lnet/minecraft/world/World;"
                            .concat("Lnet/minecraft/util/math/BlockPos;")
                            .concat("Lnet/minecraft/block/state/IBlockState;IFZ")
                            .concat("Lnet/minecraft/entity/player/EntityPlayer;)F")
                            .equals(call.desc)) {
                continue;
            }
            AbstractInsnNode pop = nextReal(call);
            require(pop != null && pop.getOpcode() == Opcodes.POP,
                    "Unexpected Ancient Warfare quarry harvesting result");
            method.instructions.insert(pop, list(
                    new VarInsnNode(Opcodes.ALOAD, 4),
                    new VarInsnNode(Opcodes.ALOAD, 0),
                    new MethodInsnNode(Opcodes.INVOKEVIRTUAL, node.name, "getFortune", "()I", false),
                    new MethodInsnNode(Opcodes.INVOKESTATIC, RAW_ORE_DROP_HOOKS,
                            "convertMachineDrops",
                            "(Lnet/minecraft/util/NonNullList;I)Lnet/minecraft/util/NonNullList;",
                            false),
                    new VarInsnNode(Opcodes.ASTORE, 4)));
            patched++;
        }
        require(patched == 1, "Expected one Ancient Warfare quarry harvesting hook, patched "
                + patched);
        LOGGER.info("Patched Ancient Warfare quarry raw ore drops");
        return write(node);
    }

    public static byte[] transformMinerGolemsMinerAi(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode method = findMethod(node, "mine", "mine",
                "(Lnet/minecraft/util/math/BlockPos;Z)V");
        int patched = 0;
        for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null;
                instruction = instruction.getNext()) {
            if (!(instruction instanceof MethodInsnNode)) {
                continue;
            }
            MethodInsnNode call = (MethodInsnNode) instruction;
            if (call.getOpcode() != Opcodes.INVOKEVIRTUAL
                    || !"net/minecraft/block/Block".equals(call.owner)
                    || !"getDrops".equals(call.name)
                    || !"(Lnet/minecraft/util/NonNullList;Lnet/minecraft/world/IBlockAccess;"
                            .concat("Lnet/minecraft/util/math/BlockPos;")
                            .concat("Lnet/minecraft/block/state/IBlockState;I)V")
                            .equals(call.desc)) {
                continue;
            }
            method.instructions.insert(call, list(
                    new VarInsnNode(Opcodes.ALOAD, 5),
                    new InsnNode(Opcodes.ICONST_0),
                    new MethodInsnNode(Opcodes.INVOKESTATIC, RAW_ORE_DROP_HOOKS,
                            "convertMachineDrops",
                            "(Lnet/minecraft/util/NonNullList;I)Lnet/minecraft/util/NonNullList;",
                            false),
                    new VarInsnNode(Opcodes.ASTORE, 5)));
            patched++;
        }
        require(patched == 1, "Expected one Miner Golems mining hook, patched " + patched);
        LOGGER.info("Patched Miner Golems raw ore drops");
        return write(node);
    }

    public static byte[] transformIceAndFireWorldgenEvents(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode method = findMethod(node, "degradeSurface", "degradeSurface",
                "(Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;)Lnet/minecraft/util/math/BlockPos;");
        int patched = 0;
        for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null;
                instruction = instruction.getNext()) {
            if (instruction.getOpcode() != Opcodes.ICONST_1) {
                continue;
            }
            AbstractInsnNode jumpNode = nextReal(instruction);
            if (!(jumpNode instanceof JumpInsnNode)
                    || jumpNode.getOpcode() != Opcodes.IF_ICMPLE) {
                continue;
            }
            method.instructions.remove(instruction);
            method.instructions.insertBefore(jumpNode, list(
                    new VarInsnNode(Opcodes.ALOAD, 0),
                    new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "minY",
                            "(Lnet/minecraft/world/World;)I", false)));
            patched++;
            break;
        }
        require(patched == 1,
                "Expected one Ice and Fire degradeSurface lower bound, patched " + patched);
        MethodNode generate = findMethod(node, "generate", "generate",
                "(Ljava/util/Random;IILnet/minecraft/world/World;"
                        + "Lnet/minecraft/world/gen/IChunkGenerator;"
                        + "Lnet/minecraft/world/chunk/IChunkProvider;)V");
        int worldLocal = findWorldArgumentLocal(generate);
        require(worldLocal >= 0, "Could not find Ice and Fire world argument");
        generate.instructions.insert(list(
                new VarInsnNode(Opcodes.ALOAD, worldLocal),
                new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS,
                        "beginIceAndFireWorldgen", "(Lnet/minecraft/world/World;)V", false)));
        int returnsPatched = 0;
        for (AbstractInsnNode instruction = generate.instructions.getFirst(); instruction != null;
                instruction = instruction.getNext()) {
            if (instruction.getOpcode() != Opcodes.RETURN) {
                continue;
            }
            generate.instructions.insertBefore(instruction, new MethodInsnNode(Opcodes.INVOKESTATIC,
                    HOOKS, "endExtendedWorldgenHeight", "()V", false));
            returnsPatched++;
        }
        require(returnsPatched >= 1,
                "Expected Ice and Fire worldgen returns, patched " + returnsPatched);
        LOGGER.info("Patched Ice and Fire world generation for extended height");
        return write(node);
    }

    public static byte[] transformDeeperDepthsStructureGenerator(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode generate = findMethod(node, "generate", "func_180709_b",
                "(Lnet/minecraft/world/World;Ljava/util/Random;"
                        + "Lnet/minecraft/util/math/BlockPos;)Z");
        generate.instructions.insert(list(
                new VarInsnNode(Opcodes.ALOAD, 1),
                new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS,
                        "beginDeeperDepthsStructure", "(Lnet/minecraft/world/World;)V", false)));
        int returnsPatched = 0;
        for (AbstractInsnNode instruction = generate.instructions.getFirst(); instruction != null;
                instruction = instruction.getNext()) {
            if (instruction.getOpcode() != Opcodes.IRETURN) {
                continue;
            }
            generate.instructions.insertBefore(instruction, new MethodInsnNode(Opcodes.INVOKESTATIC,
                    HOOKS, "endExtendedWorldgenHeight", "()V", false));
            returnsPatched++;
        }
        require(returnsPatched >= 1,
                "Expected Deeper Depths structure generator returns, patched " + returnsPatched);
        LOGGER.info("Patched Deeper Depths structure generation for extended height");
        return write(node);
    }

    public static byte[] transformCommandBase(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode method = findMethod(node, "parseBlockPos", "func_175757_a",
                "(Lnet/minecraft/command/ICommandSender;[Ljava/lang/String;IZ)Lnet/minecraft/util/math/BlockPos;");
        replace(method, list(
                new VarInsnNode(Opcodes.ALOAD, 0),
                new VarInsnNode(Opcodes.ALOAD, 1),
                new VarInsnNode(Opcodes.ILOAD, 2),
                new VarInsnNode(Opcodes.ILOAD, 3),
                new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "parseBlockPos",
                        "(Lnet/minecraft/command/ICommandSender;[Ljava/lang/String;IZ)Lnet/minecraft/util/math/BlockPos;", false),
                new InsnNode(Opcodes.ARETURN)));
        LOGGER.info("Patched command coordinate parsing for extended build height");
        return write(node);
    }

    public static byte[] transformNetHandlerPlayServer(byte[] basicClass) {
        ClassNode node = read(basicClass);
        int diggingPatched = patchPlayerBuildLimitCalls(findMethod(node,
                "processPlayerDigging", "func_147345_a",
                "(Lnet/minecraft/network/play/client/CPacketPlayerDigging;)V"));
        int usePatched = patchPlayerBuildLimitCalls(findMethod(node,
                "processTryUseItemOnBlock", "func_184337_a",
                "(Lnet/minecraft/network/play/client/CPacketPlayerTryUseItemOnBlock;)V"));
        int bookEditPatched = patchBookPageValidation(findMethod(node,
                "processCustomPayload", "func_147349_a",
                "(Lnet/minecraft/network/play/client/CPacketCustomPayload;)V"));
        require(diggingPatched == 1 && usePatched == 3,
                "Unexpected player build-limit calls: digging=" + diggingPatched
                        + ", use=" + usePatched);
        require(bookEditPatched == 2,
                "Expected two book page validations, patched " + bookEditPatched);
        String playerType = "Lnet/minecraft/entity/player/EntityPlayerMP;";
        MethodNode entityAction = findMethod(node, "processEntityAction", "func_147357_a",
                "(Lnet/minecraft/network/play/client/CPacketEntityAction;)V");
        patchMountJumpControl(entityAction, list(new VarInsnNode(Opcodes.ALOAD, 0),
                new FieldInsnNode(Opcodes.GETFIELD, node.name, findField(node, playerType), playerType)));
        MethodNode playerMove = findMethod(node, "processPlayer", "func_147347_a",
                "(Lnet/minecraft/network/play/client/CPacketPlayer;)V");
        MethodNode vehicleMove = findMethod(node, "processVehicleMove", "func_184338_a",
                "(Lnet/minecraft/network/play/client/CPacketVehicleMove;)V");
        patchHappyGhastFlightCheck(node, playerMove, "hasPlayerSupport");
        patchHappyGhastFlightCheck(node, vehicleMove, "hasVehicleSupport");
        patchSpearMovement(node, playerMove, false);
        patchSpearMovement(node, vehicleMove, true);
        MethodNode teleport = findMethod(node, "setPlayerLocation", "func_175089_a", "(DDDFFLjava/util/Set;)V");
        teleport.instructions.insert(list(new VarInsnNode(Opcodes.ALOAD, 0),
                new FieldInsnNode(Opcodes.GETFIELD, node.name, findField(node, playerType), playerType),
                new MethodInsnNode(Opcodes.INVOKESTATIC, "xy177/farmersfuturedelight/common/item/ItemSpear",
                        "clearPlayerMovement", "(" + playerType + ")V", false)));
        LOGGER.info("Patched player block digging and placement build limits");
        LOGGER.info("Patched server book edit validation for the 100-page limit");
        return write(node);
    }

    public static void patchSpearMovement(ClassNode node, MethodNode method, boolean vehicle) {
        String playerType = "Lnet/minecraft/entity/player/EntityPlayerMP;";
        String playerField = findField(node, playerType);
        String mcpName = vehicle ? "addMovementStat" : "handleFalling";
        String srgName = vehicle ? "func_71000_j" : "func_71122_b";
        String desc = vehicle ? "(DDD)V" : "(DZ)V";
        int oldX = vehicle ? 4 : 3;
        for (AbstractInsnNode instruction : method.instructions.toArray()) {
            if (!(instruction instanceof MethodInsnNode)) continue;
            MethodInsnNode call = (MethodInsnNode) instruction;
            if (!"net/minecraft/entity/player/EntityPlayerMP".equals(call.owner) || !desc.equals(call.desc)
                    || !(mcpName.equals(call.name) || srgName.equals(call.name))) continue;
            InsnList hook = list(new VarInsnNode(Opcodes.ALOAD, 0),
                    new FieldInsnNode(Opcodes.GETFIELD, node.name, playerField, playerType));
            hook.add(vehicle ? new VarInsnNode(Opcodes.ALOAD, 2) : new InsnNode(Opcodes.DUP));
            hook.add(list(new VarInsnNode(Opcodes.DLOAD, oldX), new VarInsnNode(Opcodes.DLOAD, oldX + 2),
                    new VarInsnNode(Opcodes.DLOAD, oldX + 4),
                    new MethodInsnNode(Opcodes.INVOKESTATIC, "xy177/farmersfuturedelight/common/item/ItemSpear",
                            "recordPlayerMovement", "(" + playerType + "Lnet/minecraft/entity/Entity;DDD)V", false)));
            method.instructions.insert(call, hook);
            return;
        }
        throw new IllegalStateException("Missing accepted movement in " + method.name);
    }

    public static void patchHappyGhastFlightCheck(ClassNode node, MethodNode method, String hook) {
        String playerType = "Lnet/minecraft/entity/player/EntityPlayerMP;";
        for (AbstractInsnNode instruction : method.instructions.toArray()) {
            if (!(instruction instanceof MethodInsnNode)) continue;
            MethodInsnNode call = (MethodInsnNode) instruction;
            if (!"net/minecraft/world/WorldServer".equals(call.owner)
                    || !"(Lnet/minecraft/util/math/AxisAlignedBB;)Z".equals(call.desc)
                    || !("checkBlockCollision".equals(call.name) || "func_72829_c".equals(call.name))) continue;
            method.instructions.insert(call, list(new VarInsnNode(Opcodes.ALOAD, 0),
                    new FieldInsnNode(Opcodes.GETFIELD, node.name, findField(node, playerType), playerType),
                    new MethodInsnNode(Opcodes.INVOKESTATIC,
                            "xy177/farmersfuturedelight/common/entity/EntityHappyGhast", hook,
                            "(ZLnet/minecraft/entity/player/EntityPlayer;)Z", false)));
            return;
        }
        throw new IllegalStateException("Missing flight support check in " + method.name);
    }

    public static int patchBookPageValidation(MethodNode method) {
        int patched = 0;
        for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null;) {
            AbstractInsnNode next = instruction.getNext();
            if (!(instruction instanceof MethodInsnNode)) {
                instruction = next;
                continue;
            }
            MethodInsnNode call = (MethodInsnNode) instruction;
            if (Opcodes.INVOKESTATIC != call.getOpcode()
                    || !"(Lnet/minecraft/nbt/NBTTagCompound;)Z".equals(call.desc)) {
                instruction = next;
                continue;
            }
            if ("net/minecraft/item/ItemWritableBook".equals(call.owner)
                    || "net/minecraft/item/ItemWrittenBook".equals(call.owner)) {
                method.instructions.insertBefore(call, new InsnNode(Opcodes.DUP));
                method.instructions.insert(call, list(new InsnNode(Opcodes.SWAP),
                        new MethodInsnNode(Opcodes.INVOKESTATIC, GAMEPLAY_HOOKS, "isBookPageContentValid",
                                "(ZLnet/minecraft/nbt/NBTTagCompound;)Z", false)));
                patched++;
            }
            instruction = next;
        }
        return patched;
    }

    public static byte[] transformBookPageButton(byte[] basicClass) {
        ClassNode node = read(basicClass);
        boolean mapped = node.methods.stream().anyMatch(method -> method.name.startsWith("func_"));
        MethodNode sound = new MethodNode(Opcodes.ACC_PUBLIC,
                mapped ? "func_146113_a" : "playPressSound",
                "(Lnet/minecraft/client/audio/SoundHandler;)V", null, null);
        sound.instructions.add(new VarInsnNode(Opcodes.ALOAD, 1));
        sound.instructions.add(new MethodInsnNode(Opcodes.INVOKESTATIC,
                "xy177/farmersfuturedelight/client/GuiWritableBookEditor", "playPageTurn",
                "(Lnet/minecraft/client/audio/SoundHandler;)V", false));
        sound.instructions.add(new InsnNode(Opcodes.RETURN));
        node.methods.add(sound);
        return write(node);
    }

    public static byte[] transformGuiScreenBook(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode addPage = findMethod(node, "addNewPage", "func_146461_i", "()V");
        int pageCountPatched = 0;
        for (AbstractInsnNode instruction = addPage.instructions.getFirst(); instruction != null;
                instruction = instruction.getNext()) {
            if (instruction instanceof IntInsnNode
                    && instruction.getOpcode() == Opcodes.BIPUSH
                    && ((IntInsnNode) instruction).operand == 50) {
                addPage.instructions.set(instruction, new IntInsnNode(Opcodes.BIPUSH, 100));
                pageCountPatched++;
            }
        }
        MethodNode insertText = findMethod(node, "pageInsertIntoCurrent", "func_146459_b",
                "(Ljava/lang/String;)V");
        int pageLengthPatched = 0;
        for (AbstractInsnNode instruction = insertText.instructions.getFirst(); instruction != null;
                instruction = instruction.getNext()) {
            if (instruction instanceof IntInsnNode
                    && instruction.getOpcode() == Opcodes.SIPUSH
                    && ((IntInsnNode) instruction).operand == 256) {
                insertText.instructions.set(instruction, new IntInsnNode(Opcodes.SIPUSH, 1024));
                pageLengthPatched++;
            }
        }
        require(pageCountPatched == 1 && pageLengthPatched == 1,
                "Unexpected book editor limits: pageCount=" + pageCountPatched
                        + ", pageLength=" + pageLengthPatched);
        LOGGER.info("Raised writable-book editor limits to 100 pages and 1024 characters per page");
        return write(node);
    }

    public static int patchPlayerBuildLimitCalls(MethodNode method) {
        int worldLocal = -1;
        for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null;
                instruction = instruction.getNext()) {
            if (!(instruction instanceof MethodInsnNode)) {
                continue;
            }
            MethodInsnNode call = (MethodInsnNode) instruction;
            if ("net/minecraft/server/MinecraftServer".equals(call.owner)
                    && ("getWorld".equals(call.name) || "func_71218_a".equals(call.name))
                    && "(I)Lnet/minecraft/world/WorldServer;".equals(call.desc)) {
                AbstractInsnNode store = nextReal(call);
                if (store instanceof VarInsnNode && store.getOpcode() == Opcodes.ASTORE) {
                    worldLocal = ((VarInsnNode) store).var;
                    break;
                }
            }
        }
        if (worldLocal < 0) {
            throw new IllegalStateException("Could not locate player world local in " + method.name);
        }

        int patched = 0;
        for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null; ) {
            AbstractInsnNode next = instruction.getNext();
            if (instruction instanceof MethodInsnNode) {
                MethodInsnNode call = (MethodInsnNode) instruction;
                if ("net/minecraft/server/MinecraftServer".equals(call.owner)
                        && ("getBuildLimit".equals(call.name)
                                || "func_71207_Z".equals(call.name))
                        && "()I".equals(call.desc)) {
                    InsnList replacement = list(
                            new InsnNode(Opcodes.POP),
                            new VarInsnNode(Opcodes.ALOAD, worldLocal),
                            new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS,
                                    "playerBuildLimit", "(Lnet/minecraft/world/World;)I", false));
                    method.instructions.insertBefore(call, replacement);
                    method.instructions.remove(call);
                    patched++;
                }
            }
            instruction = next;
        }
        return patched;
    }

    public static byte[] transformCauldron(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode method = findMethod(node, "fillWithRain", "func_176224_k",
                "(Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;)V");
        LabelNode vanilla = new LabelNode();
        method.instructions.insertBefore(method.instructions.getFirst(), list(
                new VarInsnNode(Opcodes.ALOAD, 0),
                new VarInsnNode(Opcodes.ALOAD, 1),
                new VarInsnNode(Opcodes.ALOAD, 2),
                new MethodInsnNode(Opcodes.INVOKESTATIC, GAMEPLAY_HOOKS,
                        "handleCauldronPrecipitation",
                        "(Lnet/minecraft/block/BlockCauldron;Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;)Z",
                        false),
                new JumpInsnNode(Opcodes.IFEQ, vanilla),
                new InsnNode(Opcodes.RETURN),
                vanilla,
                new FrameNode(Opcodes.F_SAME, 0, null, 0, null)));
        LOGGER.info("Patched cauldron precipitation for rain and powder snow");
        return write(node);
    }

    public static byte[] transformJukebox(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode method = findMethod(node, "getComparatorInputOverride", "func_180641_l",
                "(Lnet/minecraft/block/state/IBlockState;Lnet/minecraft/world/World;"
                        + "Lnet/minecraft/util/math/BlockPos;)I");
        int patched = 0;
        for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null;
             instruction = instruction.getNext()) {
            if (instruction.getOpcode() != Opcodes.IRETURN
                    || previousReal(instruction).getOpcode() == Opcodes.ICONST_0) {
                continue;
            }
            method.instructions.insertBefore(instruction, list(
                    new VarInsnNode(Opcodes.ALOAD, 2),
                    new VarInsnNode(Opcodes.ALOAD, 3),
                    new MethodInsnNode(Opcodes.INVOKESTATIC, GAMEPLAY_HOOKS,
                            "adjustJukeboxComparatorOutput",
                            "(ILnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;)I",
                            false)));
            patched++;
        }
        require(patched >= 1, "Expected at least one occupied-jukebox comparator return, patched " + patched);
        String hooks = "xy177/farmersfuturedelight/common/FFDAllayJukeboxes";
        String worldPos = "Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;";
        String state = "Lnet/minecraft/block/state/IBlockState;";
        boolean mcp = "getComparatorInputOverride".equals(method.name);

        MethodNode eject = findMethod(node, "dropRecord", "func_180678_e", "(" + worldPos + state + ")V");
        LabelNode vanillaDrop = new LabelNode();
        eject.instructions.insert(list(new VarInsnNode(Opcodes.ALOAD, 1), new VarInsnNode(Opcodes.ALOAD, 2),
                new MethodInsnNode(Opcodes.INVOKESTATIC, hooks, "ejectPlaylistRecord", "(" + worldPos + ")Z", false),
                new JumpInsnNode(Opcodes.IFEQ, vanillaDrop), new InsnNode(Opcodes.RETURN), vanillaDrop,
                new FrameNode(Opcodes.F_SAME, 0, null, 0, null)));

        String addedName = mcp ? "onBlockAdded" : "func_176213_c";
        MethodNode added = new MethodNode(Opcodes.ACC_PUBLIC, addedName, "(" + worldPos + state + ")V", null, null);
        added.instructions.add(list(new VarInsnNode(Opcodes.ALOAD, 0), new VarInsnNode(Opcodes.ALOAD, 1),
                new VarInsnNode(Opcodes.ALOAD, 2), new VarInsnNode(Opcodes.ALOAD, 3),
                new MethodInsnNode(Opcodes.INVOKESPECIAL, node.superName, addedName, added.desc, false),
                new VarInsnNode(Opcodes.ALOAD, 1), new VarInsnNode(Opcodes.ALOAD, 2),
                new MethodInsnNode(Opcodes.INVOKESTATIC, hooks, "trackJukebox", "(" + worldPos + ")V", false),
                new InsnNode(Opcodes.RETURN)));
        node.methods.add(added);

        MethodNode powerSource = new MethodNode(Opcodes.ACC_PUBLIC, mcp ? "canProvidePower" : "func_149744_f",
                "(" + state + ")Z", null, null);
        powerSource.instructions.add(list(new InsnNode(Opcodes.ICONST_1), new InsnNode(Opcodes.IRETURN)));
        node.methods.add(powerSource);
        String accessPos = "Lnet/minecraft/world/IBlockAccess;Lnet/minecraft/util/math/BlockPos;";
        String powerArgs = "(" + state + accessPos + "Lnet/minecraft/util/EnumFacing;)";
        MethodNode weakPower = new MethodNode(Opcodes.ACC_PUBLIC, mcp ? "getWeakPower" : "func_180656_a",
                powerArgs + "I", null, null);
        weakPower.instructions.add(list(new VarInsnNode(Opcodes.ALOAD, 2), new VarInsnNode(Opcodes.ALOAD, 3),
                new MethodInsnNode(Opcodes.INVOKESTATIC, hooks, "playbackSignal", "(" + accessPos + ")I", false),
                new InsnNode(Opcodes.IRETURN)));
        node.methods.add(weakPower);
        MethodNode checkWeak = new MethodNode(Opcodes.ACC_PUBLIC, "shouldCheckWeakPower", powerArgs + "Z", null, null);
        checkWeak.instructions.add(list(new InsnNode(Opcodes.ICONST_0), new InsnNode(Opcodes.IRETURN)));
        node.methods.add(checkWeak);
        LOGGER.info("Patched jukebox playlist, playback power and modern comparator output");
        return write(node);
    }

    public static byte[] transformPlaylistChest(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode activate = findMethod(node, "onBlockActivated", "func_180639_a",
                "(Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/state/IBlockState;"
                        + "Lnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/util/EnumHand;Lnet/minecraft/util/EnumFacing;FFF)Z");
        String inventory = "Lnet/minecraft/inventory/IInventory;";
        int patched = 0;
        for (AbstractInsnNode instruction : activate.instructions.toArray()) {
            if (!(instruction instanceof MethodInsnNode)) continue;
            MethodInsnNode call = (MethodInsnNode) instruction;
            if (!("(" + inventory + ")V").equals(call.desc)) continue;
            activate.instructions.insertBefore(call, list(new VarInsnNode(Opcodes.ALOAD, 1),
                    new VarInsnNode(Opcodes.ALOAD, 2)));
            activate.instructions.set(call, new MethodInsnNode(Opcodes.INVOKESTATIC,
                    "xy177/farmersfuturedelight/common/FFDAllayJukeboxes", "openChest",
                    "(Lnet/minecraft/entity/player/EntityPlayer;" + inventory
                            + "Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;)V", false));
            patched++;
        }
        require(patched == 1, "Expected one chest menu opening, patched " + patched);
        patchModernChestPlacement(node);
        return write(node);
    }

    public static void patchModernChestPlacement(ClassNode node) {
        String chest = "Lnet/minecraft/block/BlockChest;";
        String state = "Lnet/minecraft/block/state/IBlockState;";
        String stateContainer = "Lnet/minecraft/block/state/BlockStateContainer;";
        String block = "Lnet/minecraft/block/Block;";
        String world = "Lnet/minecraft/world/World;";
        String access = "Lnet/minecraft/world/IBlockAccess;";
        String pos = "Lnet/minecraft/util/math/BlockPos;";
        String facing = "Lnet/minecraft/util/EnumFacing;";
        String mirror = "Lnet/minecraft/util/Mirror;";
        String living = "Lnet/minecraft/entity/EntityLivingBase;";
        String stack = "Lnet/minecraft/item/ItemStack;";
        String bounds = "Lnet/minecraft/util/math/AxisAlignedBB;";

        MethodNode create = findMethod(node, "createBlockState", "func_180661_e", "()" + stateContainer);
        chestReturn(create, Opcodes.ARETURN, "createStateContainer", "(" + stateContainer + chest + ")" + stateContainer,
                new VarInsnNode(Opcodes.ALOAD, 0));
        MethodNode decode = findMethod(node, "getStateFromMeta", "func_176203_a", "(I)" + state);
        chestReturn(decode, Opcodes.ARETURN, "decode", "(" + state + "I)" + state,
                new VarInsnNode(Opcodes.ILOAD, 1));
        MethodNode encode = findMethod(node, "getMetaFromState", "func_176201_c", "(" + state + ")I");
        chestReturn(encode, Opcodes.IRETURN, "encode", "(I" + state + ")I", new VarInsnNode(Opcodes.ALOAD, 1));
        MethodNode place = findMethod(node, "getStateForPlacement", "func_180642_a",
                "(" + world + pos + facing + "FFFI" + living + ")" + state);
        chestReturn(place, Opcodes.ARETURN, "place", "(" + state + world + pos + facing + living + ")" + state,
                new VarInsnNode(Opcodes.ALOAD, 1), new VarInsnNode(Opcodes.ALOAD, 2),
                new VarInsnNode(Opcodes.ALOAD, 3), new VarInsnNode(Opcodes.ALOAD, 8));
        MethodNode canPlace = findMethod(node, "canPlaceBlockAt", "func_176196_c", "(" + world + pos + ")Z");
        chestReturn(canPlace, Opcodes.IRETURN, "canPlace", "(Z" + chest + ")Z", new VarInsnNode(Opcodes.ALOAD, 0));
        MethodNode doubleChest = findMethod(node, "isDoubleChest", "func_176454_e", "(" + world + pos + ")Z");
        chestReturn(doubleChest, Opcodes.IRETURN, "isDouble", "(Z" + world + pos + ")Z",
                new VarInsnNode(Opcodes.ALOAD, 1), new VarInsnNode(Opcodes.ALOAD, 2));
        MethodNode mirrorState = findMethod(node, "withMirror", "func_185471_a", "(" + state + mirror + ")" + state);
        chestReturn(mirrorState, Opcodes.ARETURN, "mirror", "(" + state + state + mirror + ")" + state,
                new VarInsnNode(Opcodes.ALOAD, 1), new VarInsnNode(Opcodes.ALOAD, 2));

        MethodNode added = findMethod(node, "onBlockAdded", "func_176213_c", "(" + world + pos + state + ")V");
        chestGuard(added, "onAdded", "(" + world + pos + state + ")Z", 1, 2, 3);
        MethodNode placed = findMethod(node, "onBlockPlacedBy", "func_180633_a",
                "(" + world + pos + state + living + stack + ")V");
        chestGuard(placed, "onPlaced", "(" + world + pos + state + stack + ")Z", 1, 2, 3, 5);
        MethodNode changed = findMethod(node, "neighborChanged", "func_189540_a",
                "(" + state + world + pos + block + pos + ")V");
        changed.instructions.insert(list(new VarInsnNode(Opcodes.ALOAD, 1), new VarInsnNode(Opcodes.ALOAD, 2),
                new VarInsnNode(Opcodes.ALOAD, 3), new VarInsnNode(Opcodes.ALOAD, 5),
                chestHook("neighborChanged", "(" + state + world + pos + pos + ")V")));

        MethodNode box = findMethod(node, "getBoundingBox", "func_185496_a", "(" + state + access + pos + ")" + bounds);
        LabelNode legacyBounds = new LabelNode();
        box.instructions.insert(list(new VarInsnNode(Opcodes.ALOAD, 1), new VarInsnNode(Opcodes.ALOAD, 2),
                new VarInsnNode(Opcodes.ALOAD, 3), chestHook("bounds", "(" + state + access + pos + ")" + bounds),
                new InsnNode(Opcodes.DUP), new JumpInsnNode(Opcodes.IFNULL, legacyBounds),
                new InsnNode(Opcodes.ARETURN), legacyBounds, new FrameNode(Opcodes.F_SAME1, 0, null, 1,
                        new Object[]{"net/minecraft/util/math/AxisAlignedBB"}), new InsnNode(Opcodes.POP)));

        MethodNode container = findMethod(node, "getContainer", "func_189418_a",
                "(" + world + pos + "Z)Lnet/minecraft/world/ILockableContainer;");
        patchChestInventoryNeighbor(container, 1, 2);
    }

    public static void patchChestInventoryNeighbor(MethodNode method, int worldSlot, int posSlot) {
        String block = "Lnet/minecraft/block/Block;";
        String world = "Lnet/minecraft/world/World;";
        String pos = "Lnet/minecraft/util/math/BlockPos;";
        int patched = 0;
        for (AbstractInsnNode instruction : method.instructions.toArray()) {
            if (!(instruction instanceof MethodInsnNode)) continue;
            MethodInsnNode call = (MethodInsnNode) instruction;
            if (!call.desc.equals("()" + block) || !call.owner.equals("net/minecraft/block/state/IBlockState")) continue;
            AbstractInsnNode neighborPos = previousReal(previousReal(call));
            require(neighborPos instanceof VarInsnNode && neighborPos.getOpcode() == Opcodes.ALOAD,
                    "Expected a local chest neighbor position");
            method.instructions.insert(call, list(new VarInsnNode(Opcodes.ALOAD, worldSlot),
                    new VarInsnNode(Opcodes.ALOAD, posSlot), new VarInsnNode(Opcodes.ALOAD, ((VarInsnNode) neighborPos).var),
                    chestHook("inventoryNeighbor", "(" + block + world + pos + pos + ")" + block)));
            patched++;
        }
        require(patched == 1, "Expected one chest inventory neighbor, patched " + patched);
    }

    public static byte[] transformModernChestRenderer(byte[] basicClass) {
        ClassNode node = read(basicClass);
        String chest = "Lnet/minecraft/tileentity/TileEntityChest;";
        MethodNode render = findMethod(node, "render", "func_192841_a", "(" + chest + "DDDFIF)V");
        int patched = 0;
        for (AbstractInsnNode instruction : render.instructions.toArray()) {
            if (!(instruction instanceof MethodInsnNode)) continue;
            MethodInsnNode call = (MethodInsnNode) instruction;
            if (!"()I".equals(call.desc)
                    || !("getBlockMetadata".equals(call.name) || "func_145832_p".equals(call.name))) continue;
            render.instructions.insert(call, list(new VarInsnNode(Opcodes.ALOAD, 1), chestHook("renderFacing", "(I" + chest + ")I")));
            patched++;
        }
        require(patched > 0, "Expected chest renderer metadata reads");
        return write(node);
    }

    public static MethodInsnNode chestHook(String hook, String descriptor) {
        return new MethodInsnNode(Opcodes.INVOKESTATIC,
                "xy177/farmersfuturedelight/common/block/ModernChestPlacement", hook, descriptor, false);
    }

    public static void chestReturn(MethodNode method, int opcode, String hook, String descriptor,
                                    AbstractInsnNode... arguments) {
        for (AbstractInsnNode instruction : method.instructions.toArray()) {
            if (instruction.getOpcode() != opcode) continue;
            InsnList call = new InsnList();
            for (AbstractInsnNode argument : arguments) call.add(argument.clone(null));
            call.add(chestHook(hook, descriptor));
            method.instructions.insertBefore(instruction, call);
        }
    }

    public static void chestGuard(MethodNode method, String hook, String descriptor, int... slots) {
        InsnList guard = new InsnList();
        for (int slot : slots) guard.add(new VarInsnNode(Opcodes.ALOAD, slot));
        LabelNode legacy = new LabelNode();
        method.instructions.insert(list(guard, chestHook(hook, descriptor), new JumpInsnNode(Opcodes.IFEQ, legacy),
                new InsnNode(Opcodes.RETURN), legacy, new FrameNode(Opcodes.F_SAME, 0, null, 0, null)));
    }

    public static byte[] transformBeaconTileEntity(byte[] basicClass) {
        ClassNode node = read(basicClass);
        List<String> booleanFields = findFields(node, "Z");
        require(booleanFields.size() == 1,
                "Expected one existing beacon boolean field, found " + booleanFields.size());
        String activeField = booleanFields.get(0);
        String previousField = "ffdPreviousActive";
        require(node.fields.stream().noneMatch(field -> previousField.equals(field.name)),
                "Duplicate beacon activity field");
        node.fields.add(new FieldNode(Opcodes.ACC_PRIVATE | Opcodes.ACC_SYNTHETIC,
                previousField, "Z", null, null));

        MethodNode update = findMethod(node, "update", "func_73660_a", "()V");
        int updateHooks = insertBeforeReturns(update, list(
                new VarInsnNode(Opcodes.ALOAD, 0),
                new VarInsnNode(Opcodes.ALOAD, 0),
                new VarInsnNode(Opcodes.ALOAD, 0),
                new FieldInsnNode(Opcodes.GETFIELD, node.name,
                        activeField, "Z"),
                new VarInsnNode(Opcodes.ALOAD, 0),
                new FieldInsnNode(Opcodes.GETFIELD, node.name,
                        previousField, "Z"),
                new MethodInsnNode(Opcodes.INVOKESTATIC, GAMEPLAY_HOOKS,
                        "updateBeaconSounds",
                        "(Lnet/minecraft/tileentity/TileEntityBeacon;ZZ)Z", false),
                new FieldInsnNode(Opcodes.PUTFIELD, node.name,
                        previousField, "Z")));
        require(updateHooks == 1, "Expected one beacon update return, patched " + updateHooks);

        MethodNode setField = findMethod(node, "setField", "func_174885_b", "(II)V");
        int fieldHooks = insertBeforeReturns(setField, list(
                new VarInsnNode(Opcodes.ALOAD, 0),
                new VarInsnNode(Opcodes.ILOAD, 1),
                new VarInsnNode(Opcodes.ALOAD, 0),
                new FieldInsnNode(Opcodes.GETFIELD, node.name,
                        activeField, "Z"),
                new MethodInsnNode(Opcodes.INVOKESTATIC, GAMEPLAY_HOOKS,
                        "handleBeaconFieldUpdate",
                        "(Lnet/minecraft/tileentity/TileEntityBeacon;IZ)V", false)));
        require(fieldHooks == 1,
                "Expected one beacon field-update return, patched " + fieldHooks);

        MethodNode bounds = new MethodNode(Opcodes.ACC_PUBLIC, "getRenderBoundingBox",
                "()Lnet/minecraft/util/math/AxisAlignedBB;", null, null);
        bounds.instructions.add(list(
                new VarInsnNode(Opcodes.ALOAD, 0),
                new MethodInsnNode(Opcodes.INVOKESTATIC, GAMEPLAY_HOOKS, "getBeaconRenderBounds",
                        "(Lnet/minecraft/tileentity/TileEntityBeacon;)Lnet/minecraft/util/math/AxisAlignedBB;", false),
                new InsnNode(Opcodes.ARETURN)));
        node.methods.add(bounds);
        return write(node);
    }

    public static MethodInsnNode blockReplacementStateCall() {
        return new MethodInsnNode(Opcodes.INVOKESTATIC, GAMEPLAY_HOOKS, "blockReplacementState",
                "(Lnet/minecraft/block/state/IBlockState;)Lnet/minecraft/block/state/IBlockState;", false);
    }

    public static byte[] transformBlockFence(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode connect = findMethod(node, "canConnectTo", "func_176524_e",
                "(Lnet/minecraft/world/IBlockAccess;Lnet/minecraft/util/math/BlockPos;"
                        + "Lnet/minecraft/util/EnumFacing;)Z");
        int materials = 0;
        for (AbstractInsnNode instruction = connect.instructions.getFirst();
                instruction != null; instruction = instruction.getNext()) {
            if (!(instruction instanceof MethodInsnNode)) {
                continue;
            }
            MethodInsnNode call = (MethodInsnNode) instruction;
            if ("net/minecraft/block/state/IBlockState".equals(call.owner)
                    && ("getMaterial".equals(call.name) || "func_185904_a".equals(call.name))
                    && "()Lnet/minecraft/block/material/Material;".equals(call.desc)) {
                connect.instructions.insertBefore(call, blockReplacementStateCall());
                materials++;
            }
        }
        require(materials == 1, "Expected one fence connection material, patched " + materials);
        MethodNode attachmentException = findMethod(node, "isExcepBlockForAttachWithPiston", "func_194142_e",
                "(Lnet/minecraft/block/Block;)Z");
        for (AbstractInsnNode instruction : attachmentException.instructions.toArray()) {
            if (instruction.getOpcode() == Opcodes.IRETURN) {
                attachmentException.instructions.insertBefore(instruction, list(
                        new VarInsnNode(Opcodes.ALOAD, 0),
                        new MethodInsnNode(Opcodes.INVOKESTATIC, GAMEPLAY_HOOKS, "isFenceConnectionException",
                                "(ZLnet/minecraft/block/Block;)Z", false)));
            }
        }
        LOGGER.info("Patched fence connections for waterlogged states and plain pumpkins");
        return write(node);
    }

    private static void patchStateIdReturns(MethodNode method) {
        for (AbstractInsnNode instruction : method.instructions.toArray()) {
            if (instruction.getOpcode() != Opcodes.IRETURN) continue;
            AbstractInsnNode previous = instruction.getPrevious();
            if (previous instanceof MethodInsnNode) {
                MethodInsnNode call = (MethodInsnNode) previous;
                if (GAMEPLAY_HOOKS.equals(call.owner) && "encodeUniversalWaterloggedStateId".equals(call.name)) {
                    continue;
                }
            }
            method.instructions.insertBefore(instruction, list(
                    new VarInsnNode(Opcodes.ALOAD, 0),
                    new MethodInsnNode(Opcodes.INVOKESTATIC, GAMEPLAY_HOOKS,
                            "encodeUniversalWaterloggedStateId",
                            "(ILnet/minecraft/block/state/IBlockState;)I", false)));
        }
    }

    public static byte[] transformBlock(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode metadata = findMethod(node, "getMetaFromState", "func_176201_c",
                "(Lnet/minecraft/block/state/IBlockState;)I");
        LabelNode originalMetadata = new LabelNode();
        metadata.instructions.insert(list(
                new VarInsnNode(Opcodes.ALOAD, 1),
                new MethodInsnNode(Opcodes.INVOKESTATIC, GAMEPLAY_HOOKS,
                    "usesZeroDefaultMetadata",
                        "(Lnet/minecraft/block/state/IBlockState;)Z", false),
                new JumpInsnNode(Opcodes.IFEQ, originalMetadata),
                new InsnNode(Opcodes.ICONST_0),
                new InsnNode(Opcodes.IRETURN),
                originalMetadata,
                new FrameNode(Opcodes.F_SAME, 0, null, 0, null)));
        MethodNode replaceable = findMethod(node, "isReplaceable", "func_176200_f",
                "(Lnet/minecraft/world/IBlockAccess;Lnet/minecraft/util/math/BlockPos;)Z");
        int replacementMaterials = 0;
        boolean externalFluidloggedBlock = FFDCoreCompat.isFluidloggedBlockPluginPresent();
        if (!externalFluidloggedBlock) {
            for (AbstractInsnNode instruction = replaceable.instructions.getFirst();
                    instruction != null; instruction = instruction.getNext()) {
                if (!(instruction instanceof MethodInsnNode)) {
                    continue;
                }
                MethodInsnNode call = (MethodInsnNode) instruction;
                if (("getMaterial".equals(call.name) || "func_185904_a".equals(call.name))
                        && "()Lnet/minecraft/block/material/Material;".equals(call.desc)) {
                    replaceable.instructions.insertBefore(call, blockReplacementStateCall());
                    replacementMaterials++;
                }
            }
        }
        if (externalFluidloggedBlock) {
            LOGGER.info("Preserved Fluidlogged API Block replacement hook");
        } else {
            require(replacementMaterials == 1,
                    "Expected one block replacement material, patched " + replacementMaterials);
        }
        MethodNode canSustainPlant = findMethod(node, "canSustainPlant", "canSustainPlant",
                "(Lnet/minecraft/block/state/IBlockState;Lnet/minecraft/world/IBlockAccess;"
                        + "Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/util/EnumFacing;"
                        + "Lnet/minecraftforge/common/IPlantable;)Z");
        patchPlantWaterLevel(canSustainPlant, 2, 3, false);
        MethodNode getStateId = findMethod(node, "getStateId", "func_176210_f",
                "(Lnet/minecraft/block/state/IBlockState;)I");
        patchStateIdReturns(getStateId);
        MethodNode getStateById = findMethod(node, "getStateById", "func_176220_d",
                "(I)Lnet/minecraft/block/state/IBlockState;");
        int decodedStateIds = 0;
        for (AbstractInsnNode instruction = getStateById.instructions.getFirst();
                instruction != null; instruction = instruction.getNext()) {
            if (instruction.getOpcode() == Opcodes.ARETURN) {
                getStateById.instructions.insertBefore(instruction, list(
                        new VarInsnNode(Opcodes.ILOAD, 0),
                        new MethodInsnNode(Opcodes.INVOKESTATIC, GAMEPLAY_HOOKS,
                                "decodeUniversalWaterloggedStateId",
                                "(Lnet/minecraft/block/state/IBlockState;I)"
                                        + "Lnet/minecraft/block/state/IBlockState;", false)));
                decodedStateIds++;
            }
        }
        require(decodedStateIds == 1,
                "Expected one Block state-id decode return, patched " + decodedStateIds);
        LabelNode vanillaStateId = new LabelNode();
        getStateById.instructions.insert(list(
                new InsnNode(Opcodes.ACONST_NULL),
                new VarInsnNode(Opcodes.ILOAD, 0),
                new MethodInsnNode(Opcodes.INVOKESTATIC, GAMEPLAY_HOOKS,
                        "decodeUniversalWaterloggedStateId",
                        "(Lnet/minecraft/block/state/IBlockState;I)"
                                + "Lnet/minecraft/block/state/IBlockState;", false),
                new InsnNode(Opcodes.DUP),
                new JumpInsnNode(Opcodes.IFNULL, vanillaStateId),
                new InsnNode(Opcodes.ARETURN),
                vanillaStateId,
                new FrameNode(Opcodes.F_SAME1, 0, null, 1,
                        new Object[] {"net/minecraft/block/state/IBlockState"}),
                new InsnNode(Opcodes.POP)));
        MethodNode renderLayer = findMethod(node, "canRenderInLayer", "canRenderInLayer",
                "(Lnet/minecraft/block/state/IBlockState;"
                        + "Lnet/minecraft/util/BlockRenderLayer;)Z");
        int renderLayers = 0;
        for (AbstractInsnNode instruction = renderLayer.instructions.getFirst();
                instruction != null; instruction = instruction.getNext()) {
            if (instruction.getOpcode() == Opcodes.IRETURN) {
                renderLayer.instructions.insertBefore(instruction, list(
                        new VarInsnNode(Opcodes.ALOAD, 1),
                        new VarInsnNode(Opcodes.ALOAD, 2),
                        new MethodInsnNode(Opcodes.INVOKESTATIC, CLIENT_HOOKS,
                                "canRenderWaterloggedLayer",
                                "(ZLnet/minecraft/block/state/IBlockState;"
                                        + "Lnet/minecraft/util/BlockRenderLayer;)Z", false)));
                renderLayers++;
            }
        }
        require(renderLayers >= 1,
                "Expected at least one Block render-layer return, patched " + renderLayers);
        MethodNode removedByPlayer = findMethod(node, "removedByPlayer", "removedByPlayer",
                "(Lnet/minecraft/block/state/IBlockState;Lnet/minecraft/world/World;"
                        + "Lnet/minecraft/util/math/BlockPos;"
                        + "Lnet/minecraft/entity/player/EntityPlayer;Z)Z");
        int removals = 0;
        int harvests = 0;
        for (AbstractInsnNode instruction = removedByPlayer.instructions.getFirst();
                instruction != null; instruction = instruction.getNext()) {
            if (!(instruction instanceof MethodInsnNode)) {
                continue;
            }
            MethodInsnNode call = (MethodInsnNode) instruction;
            if (node.name.equals(call.owner)
                    && ("onBlockHarvested".equals(call.name)
                            || "func_176208_a".equals(call.name))
                    && "(Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;"
                            .concat("Lnet/minecraft/block/state/IBlockState;"
                                    + "Lnet/minecraft/entity/player/EntityPlayer;)V")
                            .equals(call.desc)) {
                LabelNode originalRemoval = new LabelNode();
                removedByPlayer.instructions.insert(call, list(
                        new VarInsnNode(Opcodes.ALOAD, 2),
                        new VarInsnNode(Opcodes.ALOAD, 3),
                        new MethodInsnNode(Opcodes.INVOKESTATIC,
                                "xy177/farmersfuturedelight/api/WaterloggedBlockApi",
                                "isWaterlogged", "(Lnet/minecraft/world/IBlockAccess;"
                                        + "Lnet/minecraft/util/math/BlockPos;)Z", false),
                        new JumpInsnNode(Opcodes.IFEQ, originalRemoval),
                        new VarInsnNode(Opcodes.ALOAD, 2),
                        new VarInsnNode(Opcodes.ALOAD, 3),
                        new VarInsnNode(Opcodes.ALOAD, 1),
                        new MethodInsnNode(Opcodes.INVOKESTATIC, GAMEPLAY_HOOKS,
                                "removeWaterloggedBlockByPlayer",
                                "(Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;"
                                        + "Lnet/minecraft/block/state/IBlockState;)Z", false),
                        new InsnNode(Opcodes.IRETURN),
                        originalRemoval,
                        new FrameNode(Opcodes.F_SAME, 0, null, 0, null)));
                harvests++;
            }
            if ("net/minecraft/world/World".equals(call.owner)
                    && ("setBlockState".equals(call.name) || "func_180501_a".equals(call.name))
                    && "(Lnet/minecraft/util/math/BlockPos;"
                            .concat("Lnet/minecraft/block/state/IBlockState;I)Z")
                            .equals(call.desc)) {
                removals++;
            }
        }
        require(harvests == 1,
                "Expected one Block harvest callback, patched " + harvests);
        if (!externalFluidloggedBlock) {
            require(removals == 1,
                    "Expected one Block removal state change, patched " + removals);
        }
        MethodNode exploded = findMethod(node, "onBlockExploded", "onBlockExploded",
                "(Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;"
                        + "Lnet/minecraft/world/Explosion;)V");
        int explosions = redirectSetBlockToAir(exploded);
        require(explosions == 1,
                "Expected one Block explosion state change, patched " + explosions);
        MethodNode method = findMethod(node, "getPlayerRelativeBlockHardness", "func_180647_a",
                "(Lnet/minecraft/block/state/IBlockState;Lnet/minecraft/entity/player/EntityPlayer;"
                        + "Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;)F");
        int patched = 0;
        for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null;
             instruction = instruction.getNext()) {
            if (instruction.getOpcode() != Opcodes.FRETURN) {
                continue;
            }
            method.instructions.insertBefore(instruction, list(
                    new VarInsnNode(Opcodes.ALOAD, 1),
                    new VarInsnNode(Opcodes.ALOAD, 2),
                    new VarInsnNode(Opcodes.ALOAD, 3),
                    new VarInsnNode(Opcodes.ALOAD, 4),
                    new MethodInsnNode(Opcodes.INVOKESTATIC, GAMEPLAY_HOOKS,
                            "adjustInfestedBlockBreakProgress",
                            "(FLnet/minecraft/block/state/IBlockState;"
                                    + "Lnet/minecraft/entity/player/EntityPlayer;"
                                    + "Lnet/minecraft/world/World;"
                                    + "Lnet/minecraft/util/math/BlockPos;)F",
                            false)));
            patched++;
        }
        require(patched == 1, "Expected one Block break-progress return, patched " + patched);
        LOGGER.info("Patched universal waterlogged state ids, rendering, removal, and break progress");
        return write(node);
    }

    public static byte[] transformBlockLeaves(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode destroy = findMethod(node, "destroy", "func_176235_d",
                "(Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;)V");
        int decay = redirectSetBlockToAir(destroy);
        require(decay == 1, "Expected one BlockLeaves decay state change, patched " + decay);
        return write(node);
    }

    public static int redirectSetBlockToAir(MethodNode method) {
        int patched = 0;
        for (AbstractInsnNode instruction = method.instructions.getFirst();
                instruction != null; instruction = instruction.getNext()) {
            if (!(instruction instanceof MethodInsnNode)) {
                continue;
            }
            MethodInsnNode call = (MethodInsnNode) instruction;
            if ("net/minecraft/world/World".equals(call.owner)
                    && ("setBlockToAir".equals(call.name) || "func_175698_g".equals(call.name))
                    && "(Lnet/minecraft/util/math/BlockPos;)Z".equals(call.desc)) {
                call.setOpcode(Opcodes.INVOKESTATIC);
                call.owner = GAMEPLAY_HOOKS;
                call.name = "setBlockToAirRestoringFluid";
                call.desc = "(Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;)Z";
                call.itf = false;
                patched++;
            }
        }
        return patched;
    }

    public static byte[] transformItemShears(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode method = findMethod(node, "onBlockStartBreak", "onBlockStartBreak",
                "(Lnet/minecraft/item/ItemStack;Lnet/minecraft/util/math/BlockPos;"
                        + "Lnet/minecraft/entity/player/EntityPlayer;)Z");
        int patched = 0;
        for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null;
                instruction = instruction.getNext()) {
            if (!(instruction instanceof MethodInsnNode)) continue;
            MethodInsnNode call = (MethodInsnNode) instruction;
            if ("net/minecraft/world/World".equals(call.owner)
                    && ("setBlockState".equals(call.name) || "func_180501_a".equals(call.name))
                    && "(Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/state/IBlockState;I)Z"
                            .equals(call.desc)) {
                call.setOpcode(Opcodes.INVOKESTATIC);
                call.owner = GAMEPLAY_HOOKS;
                call.name = "setBlockStateAfterShearing";
                call.desc = "(Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;"
                        + "Lnet/minecraft/block/state/IBlockState;I)Z";
                call.itf = false;
                patched++;
            }
        }
        require(patched == 1, "Expected one shears removal hook, patched " + patched);
        return write(node);
    }

    public static byte[] transformItemBlock(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode method = findMethod(node, "onItemUse", "func_180614_a",
                "(Lnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/world/World;"
                        + "Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/util/EnumHand;"
                        + "Lnet/minecraft/util/EnumFacing;FFF)Lnet/minecraft/util/EnumActionResult;");
        String placementDescriptor = "(Lnet/minecraft/world/World;"
                + "Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/util/EnumFacing;"
                + "FFFILnet/minecraft/entity/EntityLivingBase;Lnet/minecraft/util/EnumHand;)"
                + "Lnet/minecraft/block/state/IBlockState;";
        int patched = 0;
        for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null;
             instruction = instruction.getNext()) {
            if (!(instruction instanceof MethodInsnNode)) {
                continue;
            }
            MethodInsnNode call = (MethodInsnNode) instruction;
            if (!"net/minecraft/block/Block".equals(call.owner)
                    || !("getStateForPlacement".equals(call.name)
                    || "func_180642_a".equals(call.name))
                    || !placementDescriptor.equals(call.desc)) {
                continue;
            }
            method.instructions.insert(instruction, list(
                    new VarInsnNode(Opcodes.ALOAD, 2),
                    new VarInsnNode(Opcodes.ALOAD, 3),
                    new MethodInsnNode(Opcodes.INVOKESTATIC, GAMEPLAY_HOOKS,
                            "waterlogPlacedBlockState",
                            "(Lnet/minecraft/block/state/IBlockState;Lnet/minecraft/world/World;"
                                    + "Lnet/minecraft/util/math/BlockPos;)"
                                    + "Lnet/minecraft/block/state/IBlockState;", false)));
            patched++;
        }
        require(patched == 1, "Expected one ItemBlock placement-state hook, patched " + patched);

        MethodNode placement = findMethod(node, "placeBlockAt", "placeBlockAt",
                "(Lnet/minecraft/item/ItemStack;Lnet/minecraft/entity/player/EntityPlayer;"
                        + "Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;"
                        + "Lnet/minecraft/util/EnumFacing;FFF"
                        + "Lnet/minecraft/block/state/IBlockState;)Z");
        int stateLocal = placement.maxLocals++;
        int flagsLocal = placement.maxLocals++;
        int stateTagHooks = 0;
        for (AbstractInsnNode instruction = placement.instructions.getFirst(); instruction != null;
             instruction = instruction.getNext()) {
            if (!(instruction instanceof MethodInsnNode)) {
                continue;
            }
            MethodInsnNode call = (MethodInsnNode) instruction;
            if (!"net/minecraft/world/World".equals(call.owner)
                    || !("setBlockState".equals(call.name) || "func_180501_a".equals(call.name))
                    || !"(Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/state/IBlockState;I)Z"
                            .equals(call.desc)) {
                continue;
            }
            placement.instructions.insertBefore(call, list(
                    new VarInsnNode(Opcodes.ISTORE, flagsLocal),
                    new VarInsnNode(Opcodes.ASTORE, stateLocal),
                    new VarInsnNode(Opcodes.ALOAD, 1),
                    new VarInsnNode(Opcodes.ALOAD, stateLocal),
                    new MethodInsnNode(Opcodes.INVOKESTATIC,
                            "xy177/farmersfuturedelight/common/FFDItemBlockStateTag",
                            "applyItemStateTag",
                            "(Lnet/minecraft/item/ItemStack;"
                                    + "Lnet/minecraft/block/state/IBlockState;)"
                                    + "Lnet/minecraft/block/state/IBlockState;",
                            false),
                    new VarInsnNode(Opcodes.ILOAD, flagsLocal)));
            stateTagHooks++;
        }
        require(stateTagHooks == 1,
                "Expected one ItemBlock state-tag placement hook, patched " + stateTagHooks);
        LOGGER.info("Patched ItemBlock waterlogging and item-state placement hooks");
        return write(node);
    }

    public static byte[] transformBlockStateContainer(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode constructor = findMethod(node, "<init>", "<init>",
                "(Lnet/minecraft/block/Block;[Lnet/minecraft/block/properties/IProperty;"
                        + "Lcom/google/common/collect/ImmutableMap;)V");
        constructor.instructions.insert(list(
                new VarInsnNode(Opcodes.ALOAD, 1),
                new VarInsnNode(Opcodes.ALOAD, 2),
                new MethodInsnNode(Opcodes.INVOKESTATIC, GAMEPLAY_HOOKS,
                        "appendUniversalWaterloggedProperty",
                        "(Lnet/minecraft/block/Block;"
                                + "[Lnet/minecraft/block/properties/IProperty;)"
                                + "[Lnet/minecraft/block/properties/IProperty;", false),
                new VarInsnNode(Opcodes.ASTORE, 2)));
        LOGGER.info("Patched compatible block state containers for universal waterlogging");
        return write(node);
    }

    public static byte[] transformStateMapperBase(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode method = findMethod(node, "getPropertyString", "func_178131_a",
                "(Ljava/util/Map;)Ljava/lang/String;");
        method.instructions.insert(list(
                new VarInsnNode(Opcodes.ALOAD, 1),
                new MethodInsnNode(Opcodes.INVOKESTATIC, GAMEPLAY_HOOKS,
                        "withoutUniversalWaterloggedProperty",
                        "(Ljava/util/Map;)Ljava/util/Map;", false),
                new VarInsnNode(Opcodes.ASTORE, 1)));
        LOGGER.info("Patched model-state lookup for universal waterlogging");
        return write(node);
    }

    public static byte[] transformTrapDoor(byte[] basicClass) {
        ClassNode node = read(basicClass);
        String state = "Lnet/minecraft/block/state/IBlockState;";
        String worldPos = "Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;";
        MethodNode neighbor = findMethod(node, "neighborChanged", "func_189540_a",
                "(" + state + worldPos + "Lnet/minecraft/block/Block;Lnet/minecraft/util/math/BlockPos;)V");
        boolean mcp = "neighborChanged".equals(neighbor.name);
        LabelNode done = new LabelNode();
        replace(neighbor, list(
                new VarInsnNode(Opcodes.ALOAD, 1),
                new VarInsnNode(Opcodes.ALOAD, 2),
                new VarInsnNode(Opcodes.ALOAD, 3),
                new MethodInsnNode(Opcodes.INVOKESTATIC, TRAPDOOR_POWER, "onNeighborChanged",
                        "(" + state + worldPos + ")I", false),
                new VarInsnNode(Opcodes.ISTORE, 6),
                new VarInsnNode(Opcodes.ILOAD, 6),
                new JumpInsnNode(Opcodes.IFLT, done),
                new VarInsnNode(Opcodes.ALOAD, 0),
                new InsnNode(Opcodes.ACONST_NULL),
                new VarInsnNode(Opcodes.ALOAD, 2),
                new VarInsnNode(Opcodes.ALOAD, 3),
                new VarInsnNode(Opcodes.ILOAD, 6),
                new MethodInsnNode(Opcodes.INVOKEVIRTUAL, node.name, mcp ? "playSound" : "func_185731_a",
                        "(Lnet/minecraft/entity/player/EntityPlayer;" + worldPos + "Z)V", false),
                done,
                new FrameNode(Opcodes.F_APPEND, 1, new Object[]{Opcodes.INTEGER}, 0, null),
                new InsnNode(Opcodes.RETURN)));
        MethodNode placed = new MethodNode(Opcodes.ACC_PUBLIC, mcp ? "onBlockPlacedBy" : "func_180633_a",
                "(" + worldPos + state + "Lnet/minecraft/entity/EntityLivingBase;Lnet/minecraft/item/ItemStack;)V",
                null, null);
        placed.instructions.add(list(new VarInsnNode(Opcodes.ALOAD, 1), new VarInsnNode(Opcodes.ALOAD, 2),
                new VarInsnNode(Opcodes.ALOAD, 3),
                new MethodInsnNode(Opcodes.INVOKESTATIC, TRAPDOOR_POWER, "onPlaced",
                        "(" + worldPos + state + ")V", false),
                new InsnNode(Opcodes.RETURN)));
        node.methods.add(placed);
        int patched = 0;
        for (MethodNode method : node.methods) {
            if (!"onBlockActivated".equals(method.name) && !"func_180639_a".equals(method.name)) continue;
            for (AbstractInsnNode instruction : method.instructions.toArray()) {
                if (!(instruction instanceof MethodInsnNode)) continue;
                MethodInsnNode call = (MethodInsnNode) instruction;
                if ("net/minecraft/world/World".equals(call.owner)
                        && ("setBlockState".equals(call.name) || "func_180501_a".equals(call.name))
                        && "(Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/state/IBlockState;I)Z"
                                .equals(call.desc)) {
                    method.instructions.insert(call, list(new InsnNode(Opcodes.DUP),
                            new VarInsnNode(Opcodes.ALOAD, 1),
                            new VarInsnNode(Opcodes.ALOAD, 2),
                            new MethodInsnNode(Opcodes.INVOKESTATIC, GAMEPLAY_HOOKS,
                                    "updateWaterloggedTrapdoor", "(ZLnet/minecraft/world/World;"
                                            + "Lnet/minecraft/util/math/BlockPos;)V", false)));
                    patched++;
                }
            }
        }
        require(patched == 1, "Expected one manual trapdoor open state change, patched " + patched);
        return write(node);
    }

    public static byte[] transformDynamicLiquid(byte[] basicClass) {
        if (FFDCoreCompat.isFluidloggedBlockPluginPresent()) {
            LOGGER.info("Preserved Fluidlogged API BlockDynamicLiquid flow hook");
            return basicClass;
        }
        ClassNode node = read(basicClass);
        MethodNode method = findMethod(node, "isBlocked", "func_176372_g",
                "(Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;"
                        + "Lnet/minecraft/block/state/IBlockState;)Z");
        int patched = 0;
        for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null;
                instruction = instruction.getNext()) {
            if (instruction.getOpcode() != Opcodes.IRETURN) {
                continue;
            }
            method.instructions.insertBefore(instruction, list(
                    new VarInsnNode(Opcodes.ALOAD, 0),
                    new VarInsnNode(Opcodes.ALOAD, 3),
                    new VarInsnNode(Opcodes.ALOAD, 1),
                    new VarInsnNode(Opcodes.ALOAD, 2),
                    new MethodInsnNode(Opcodes.INVOKESTATIC, GAMEPLAY_HOOKS,
                            "blocksFlowingWater",
                        "(ZLnet/minecraft/block/Block;"
                                    + "Lnet/minecraft/block/state/IBlockState;"
                                    + "Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;)Z",
                        false)));
            patched++;
        }
        require(patched > 0, "Missing BlockDynamicLiquid isBlocked returns");
        int levelReads = 0;
        for (MethodNode candidate : node.methods) {
            for (AbstractInsnNode instruction = candidate.instructions.getFirst(); instruction != null;) {
                AbstractInsnNode next = instruction.getNext();
                if (instruction instanceof MethodInsnNode) {
                    MethodInsnNode call = (MethodInsnNode) instruction;
                    if (("getValue".equals(call.name) || "func_177229_b".equals(call.name))
                            && "(Lnet/minecraft/block/properties/IProperty;)Ljava/lang/Comparable;"
                                    .equals(call.desc)) {
                        candidate.instructions.set(instruction, new MethodInsnNode(
                                Opcodes.INVOKESTATIC, GAMEPLAY_HOOKS, "getLiquidLevelValue",
                                "(Lnet/minecraft/block/state/IBlockState;"
                                        + "Lnet/minecraft/block/properties/IProperty;)"
                                        + "Ljava/lang/Comparable;",
                                false));
                        levelReads++;
                    }
                }
                instruction = next;
            }
        }
        require(levelReads > 0, "Missing BlockDynamicLiquid fluid-level reads");
        MethodNode adjacent = findMethod(node, "checkAdjacentBlock", "func_176371_a",
                "(Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;I)I");
        int adjacentDepthReads = 0;
        for (AbstractInsnNode instruction = adjacent.instructions.getFirst();
                instruction != null; instruction = instruction.getNext()) {
            if (!(instruction instanceof MethodInsnNode)) {
                continue;
            }
            MethodInsnNode call = (MethodInsnNode) instruction;
            if (("getDepth".equals(call.name) || "func_189542_i".equals(call.name))
                    && "(Lnet/minecraft/block/state/IBlockState;)I".equals(call.desc)) {
                adjacent.instructions.insert(call, list(
                        new VarInsnNode(Opcodes.ALOAD, 0),
                        new VarInsnNode(Opcodes.ALOAD, 1),
                        new VarInsnNode(Opcodes.ALOAD, 2),
                        new MethodInsnNode(Opcodes.INVOKESTATIC, GAMEPLAY_HOOKS,
                                "waterloggedLiquidDepth",
                                "(ILnet/minecraft/block/Block;"
                                        + "Lnet/minecraft/world/IBlockAccess;"
                                        + "Lnet/minecraft/util/math/BlockPos;)I", false)));
                adjacentDepthReads++;
            }
        }
        require(adjacentDepthReads == 1,
                "Expected one adjacent liquid-depth sample, found " + adjacentDepthReads);
        String adjacentDescriptor = "(Lnet/minecraft/world/World;"
                + "Lnet/minecraft/util/math/BlockPos;ILnet/minecraft/util/math/BlockPos;)I";
        MethodNode shapedAdjacent = new MethodNode(Opcodes.ACC_PUBLIC,
                "ffd$checkWaterloggedAdjacent", adjacentDescriptor, null, null);
        LabelNode open = new LabelNode();
        shapedAdjacent.instructions.add(list(
                new VarInsnNode(Opcodes.ALOAD, 0),
                new VarInsnNode(Opcodes.ALOAD, 1),
                new VarInsnNode(Opcodes.ALOAD, 4),
                new VarInsnNode(Opcodes.ALOAD, 2),
                new MethodInsnNode(Opcodes.INVOKESTATIC, GAMEPLAY_HOOKS,
                        "isWaterloggedFlowOccluded",
                        "(Lnet/minecraft/block/Block;Lnet/minecraft/world/World;"
                                + "Lnet/minecraft/util/math/BlockPos;"
                                + "Lnet/minecraft/util/math/BlockPos;)Z", false),
                new JumpInsnNode(Opcodes.IFEQ, open),
                new VarInsnNode(Opcodes.ILOAD, 3),
                new InsnNode(Opcodes.IRETURN),
                open,
                new FrameNode(Opcodes.F_SAME, 0, null, 0, null),
                new VarInsnNode(Opcodes.ALOAD, 0),
                new VarInsnNode(Opcodes.ALOAD, 1),
                new VarInsnNode(Opcodes.ALOAD, 2),
                new VarInsnNode(Opcodes.ILOAD, 3),
                new MethodInsnNode(Opcodes.INVOKEVIRTUAL, node.name,
                        adjacent.name, adjacent.desc, false),
                new InsnNode(Opcodes.IRETURN)));
        node.methods.add(shapedAdjacent);
        MethodNode tick = findMethod(node, "updateTick", "func_180650_b",
                "(Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;"
                        + "Lnet/minecraft/block/state/IBlockState;Ljava/util/Random;)V");
        int neighborReads = 0;
        int aboveReads = 0;
        for (AbstractInsnNode instruction = tick.instructions.getFirst();
                instruction != null; instruction = instruction.getNext()) {
            if (!(instruction instanceof MethodInsnNode)) {
                continue;
            }
            MethodInsnNode call = (MethodInsnNode) instruction;
            if (call.name.equals(adjacent.name) && call.desc.equals(adjacent.desc)) {
                tick.instructions.insertBefore(call, new VarInsnNode(Opcodes.ALOAD, 2));
                call.name = shapedAdjacent.name;
                call.desc = adjacentDescriptor;
                neighborReads++;
            } else if (("getDepth".equals(call.name) || "func_189542_i".equals(call.name))
                    && "(Lnet/minecraft/block/state/IBlockState;)I".equals(call.desc)) {
                tick.instructions.insert(call, list(
                        new VarInsnNode(Opcodes.ALOAD, 0),
                        new VarInsnNode(Opcodes.ALOAD, 1),
                        new VarInsnNode(Opcodes.ALOAD, 2),
                        new MethodInsnNode(Opcodes.INVOKESTATIC, GAMEPLAY_HOOKS,
                                "waterloggedDepthAbove",
                                "(ILnet/minecraft/block/Block;Lnet/minecraft/world/World;"
                                        + "Lnet/minecraft/util/math/BlockPos;)I", false)));
                aboveReads++;
            }
        }
        require(neighborReads == 1 && aboveReads == 1,
                "Expected liquid neighbor and above samples, found "
                        + neighborReads + "/" + aboveReads);
        LOGGER.info("Patched flowing-water interaction with waterloggable blocks at {} returns",
                patched);
        LOGGER.info("Patched {} BlockDynamicLiquid fluid-level reads for universal waterlogging",
                levelReads);
        return write(node);
    }

    public static byte[] transformLiquid(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode mixing=findMethod(node,"checkForMixing","func_176365_e","(Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/state/IBlockState;)Z");
        LabelNode legacyMixing=new LabelNode();
        mixing.instructions.insert(list(new VarInsnNode(Opcodes.ALOAD,1),new VarInsnNode(Opcodes.ALOAD,2),new VarInsnNode(Opcodes.ALOAD,3),
                new MethodInsnNode(Opcodes.INVOKESTATIC,"xy177/farmersfuturedelight/common/FFDNetherMaterials","basalt",
                "(Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/state/IBlockState;)Z",false),
                new JumpInsnNode(Opcodes.IFEQ,legacyMixing),new InsnNode(Opcodes.ICONST_1),new InsnNode(Opcodes.IRETURN),legacyMixing,
                new FrameNode(Opcodes.F_SAME,0,null,0,null)));
        MethodNode method = findMethod(node, "getDepth", "func_189542_i",
                "(Lnet/minecraft/block/state/IBlockState;)I");
        LabelNode vanilla = new LabelNode();
        method.instructions.insert(list(
                new VarInsnNode(Opcodes.ALOAD, 1),
                new MethodInsnNode(Opcodes.INVOKESTATIC, GAMEPLAY_HOOKS,
                        "isWaterloggedStateForLiquid",
                        "(Lnet/minecraft/block/state/IBlockState;)Z", false),
                new JumpInsnNode(Opcodes.IFEQ, vanilla),
                new VarInsnNode(Opcodes.ALOAD, 0),
                new MethodInsnNode(Opcodes.INVOKESTATIC, GAMEPLAY_HOOKS,
                        "waterloggedLiquidDepth", "(Lnet/minecraft/block/Block;)I", false),
                new InsnNode(Opcodes.IRETURN),
                vanilla,
                new FrameNode(Opcodes.F_SAME, 0, null, 0, null)));
        MethodNode height = findMethod(node, "getBlockLiquidHeight", "func_190973_f",
                "(Lnet/minecraft/block/state/IBlockState;Lnet/minecraft/world/IBlockAccess;"
                        + "Lnet/minecraft/util/math/BlockPos;)F");
        height.instructions.insert(list(
                new VarInsnNode(Opcodes.ALOAD, 0),
                new MethodInsnNode(Opcodes.INVOKESTATIC, GAMEPLAY_HOOKS, "fluidloggedApiFluidState",
                        "(Lnet/minecraft/block/state/IBlockState;)Lnet/minecraft/block/state/IBlockState;", false),
                new VarInsnNode(Opcodes.ASTORE, 0)));
        MethodNode side = findMethodOptional(node, "shouldSideBeRendered", "func_176225_a",
                "(Lnet/minecraft/block/state/IBlockState;Lnet/minecraft/world/IBlockAccess;"
                        + "Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/util/EnumFacing;)Z");
        if (side != null) {
            for (AbstractInsnNode instruction = side.instructions.getFirst();
                    instruction != null; instruction = instruction.getNext()) {
                if (instruction.getOpcode() == Opcodes.IRETURN) {
                    side.instructions.insertBefore(instruction, list(
                            new VarInsnNode(Opcodes.ALOAD, 1),
                            new VarInsnNode(Opcodes.ALOAD, 2),
                            new VarInsnNode(Opcodes.ALOAD, 3),
                            new VarInsnNode(Opcodes.ALOAD, 4),
                            new MethodInsnNode(Opcodes.INVOKESTATIC, CLIENT_HOOKS,
                                    "fluidSideVisible",
                                    "(ZLnet/minecraft/block/state/IBlockState;"
                                            + "Lnet/minecraft/world/IBlockAccess;"
                                            + "Lnet/minecraft/util/math/BlockPos;"
                                            + "Lnet/minecraft/util/EnumFacing;)Z", false)));
                }
            }
        }
        LOGGER.info("Patched liquid depth, surface height and internal fluidlogged faces");
        return write(node);
    }

    public static byte[] transformForgeBlockFluidBase(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode displace = findMethod(node, "canDisplace", "canDisplace",
                "(Lnet/minecraft/world/IBlockAccess;Lnet/minecraft/util/math/BlockPos;)Z");
        LabelNode regularDisplace = new LabelNode();
        displace.instructions.insert(list(
                new VarInsnNode(Opcodes.ALOAD, 1),
                new VarInsnNode(Opcodes.ALOAD, 2),
                new MethodInsnNode(Opcodes.INVOKESTATIC, GAMEPLAY_HOOKS, "protectContainedHost",
                        "(Lnet/minecraft/world/IBlockAccess;Lnet/minecraft/util/math/BlockPos;)Z", false),
                new JumpInsnNode(Opcodes.IFEQ, regularDisplace),
                new InsnNode(Opcodes.ICONST_0),
                new InsnNode(Opcodes.IRETURN),
                regularDisplace,
                new FrameNode(Opcodes.F_SAME, 0, null, 0, null)));
        MethodNode effective = findMethod(node, "getEffectiveQuanta", "getEffectiveQuanta",
                "(Lnet/minecraft/world/IBlockAccess;Lnet/minecraft/util/math/BlockPos;)I");
        LabelNode normal = new LabelNode();
        effective.instructions.insert(list(
                new VarInsnNode(Opcodes.ALOAD, 0),
                new VarInsnNode(Opcodes.ALOAD, 1),
                new VarInsnNode(Opcodes.ALOAD, 2),
                new MethodInsnNode(Opcodes.INVOKESTATIC, GAMEPLAY_HOOKS,
                        "isContainedFluidSource",
                        "(Lnet/minecraft/block/Block;Lnet/minecraft/world/IBlockAccess;"
                                + "Lnet/minecraft/util/math/BlockPos;)Z", false),
                new JumpInsnNode(Opcodes.IFEQ, normal),
                new VarInsnNode(Opcodes.ALOAD, 0),
                new FieldInsnNode(Opcodes.GETFIELD, node.name, "quantaPerBlock", "I"),
                new InsnNode(Opcodes.IRETURN),
                normal,
                new FrameNode(Opcodes.F_SAME, 0, null, 0, null)));
        MethodNode vertical = findMethod(node, "hasVerticalFlow", "hasVerticalFlow",
                "(Lnet/minecraft/world/IBlockAccess;Lnet/minecraft/util/math/BlockPos;)Z");
        int verticalReturns = 0;
        for (AbstractInsnNode instruction = vertical.instructions.getFirst();
                instruction != null; instruction = instruction.getNext()) {
            if (instruction.getOpcode() == Opcodes.IRETURN) {
                vertical.instructions.insertBefore(instruction, list(
                        new VarInsnNode(Opcodes.ALOAD, 0),
                        new VarInsnNode(Opcodes.ALOAD, 1),
                        new VarInsnNode(Opcodes.ALOAD, 2),
                        new VarInsnNode(Opcodes.ALOAD, 0),
                        new FieldInsnNode(Opcodes.GETFIELD, node.name, "densityDir", "I"),
                        new MethodInsnNode(Opcodes.INVOKESTATIC, GAMEPLAY_HOOKS,
                                "hasContainedFluidAlongDensity",
                                "(Lnet/minecraft/block/Block;Lnet/minecraft/world/IBlockAccess;"
                                        + "Lnet/minecraft/util/math/BlockPos;I)Z", false),
                        new InsnNode(Opcodes.IOR)));
                verticalReturns++;
            }
        }
        require(verticalReturns == 1,
                "Expected one Forge vertical-fluid return, found " + verticalReturns);
        LOGGER.info("Patched Forge fluid quanta and vertical source lookup for fluidlogged blocks");
        return write(node);
    }

    public static byte[] transformForgeBlockFluidClassic(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode quanta = findMethod(node, "getQuantaValue", "getQuantaValue",
                "(Lnet/minecraft/world/IBlockAccess;Lnet/minecraft/util/math/BlockPos;)I");
        for (AbstractInsnNode instruction = quanta.instructions.getFirst(); instruction != null;
                instruction = instruction.getNext()) {
            if (instruction.getOpcode() == Opcodes.IRETURN) {
                quanta.instructions.insertBefore(instruction, list(
                        new VarInsnNode(Opcodes.ALOAD, 0),
                        new VarInsnNode(Opcodes.ALOAD, 1),
                        new VarInsnNode(Opcodes.ALOAD, 2),
                        new VarInsnNode(Opcodes.ALOAD, 0),
                        new FieldInsnNode(Opcodes.GETFIELD, node.name, "quantaPerBlock", "I"),
                        new MethodInsnNode(Opcodes.INVOKESTATIC, GAMEPLAY_HOOKS, "containedFluidQuanta",
                                "(ILnet/minecraft/block/Block;Lnet/minecraft/world/IBlockAccess;"
                                        + "Lnet/minecraft/util/math/BlockPos;I)I", false)));
            }
        }
        MethodNode source = findMethod(node, "isSourceBlock", "isSourceBlock",
                "(Lnet/minecraft/world/IBlockAccess;Lnet/minecraft/util/math/BlockPos;)Z");
        LabelNode normal = new LabelNode();
        source.instructions.insert(list(
                new VarInsnNode(Opcodes.ALOAD, 0),
                new VarInsnNode(Opcodes.ALOAD, 1),
                new VarInsnNode(Opcodes.ALOAD, 2),
                new MethodInsnNode(Opcodes.INVOKESTATIC, GAMEPLAY_HOOKS,
                        "isContainedFluidSource",
                        "(Lnet/minecraft/block/Block;Lnet/minecraft/world/IBlockAccess;"
                                + "Lnet/minecraft/util/math/BlockPos;)Z", false),
                new JumpInsnNode(Opcodes.IFEQ, normal),
                new InsnNode(Opcodes.ICONST_1),
                new InsnNode(Opcodes.IRETURN),
                normal,
                new FrameNode(Opcodes.F_SAME, 0, null, 0, null)));
        LOGGER.info("Patched Forge classic-fluid source lookup for fluidlogged blocks");
        return write(node);
    }

    public static byte[] transformPistonStructureHelper(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode method = findMethod(node, "addBranchingBlocks", "func_177250_b",
                "(Lnet/minecraft/util/math/BlockPos;)Z");
        String worldField = findField(node, "Lnet/minecraft/world/World;");
        String moveDirectionField = findField(node, "Lnet/minecraft/util/EnumFacing;");
        MethodNode line = findMethod(node, "addBlockLine", "func_177251_a",
                "(Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/util/EnumFacing;)Z");
        String addBlockLine = line.name;
        boolean mcp = "addBranchingBlocks".equals(method.name);
        String getAxis = mcp ? "getAxis" : "func_176740_k";
        String offset = mcp ? "offset" : "func_177972_a";
        String getBlockState = mcp ? "getBlockState" : "func_180495_p";
        int previousState = line.maxLocals++;
        int stateSlot = -1;
        int reads = 0;
        int pushes = 0;
        int pullHooks = 0;
        for (AbstractInsnNode instruction : line.instructions.toArray()) {
            if (!(instruction instanceof MethodInsnNode)) continue;
            MethodInsnNode call = (MethodInsnNode) instruction;
            if (call.owner.equals("net/minecraft/world/World") && call.name.equals(getBlockState)) {
                reads++;
                if (reads == 1) {
                    AbstractInsnNode store = call.getNext();
                    while (store != null && store.getOpcode() < 0) store = store.getNext();
                    require(store instanceof VarInsnNode && store.getOpcode() == Opcodes.ASTORE,
                            "Expected piston line state local");
                    stateSlot = ((VarInsnNode) store).var;
                } else if (reads == 2) {
                    line.instructions.insertBefore(call, list(
                            new VarInsnNode(Opcodes.ALOAD, stateSlot),
                            new VarInsnNode(Opcodes.ASTORE, previousState)));
                }
            }
            if (call.owner.equals("net/minecraft/block/BlockPistonBase")
                    && (call.name.equals("canPush") || call.name.equals("func_185646_a"))) {
                if (++pushes != 2) continue;
                line.instructions.insert(call, list(
                        new VarInsnNode(Opcodes.ALOAD, previousState),
                        new VarInsnNode(Opcodes.ALOAD, stateSlot),
                        new MethodInsnNode(Opcodes.INVOKESTATIC, GAMEPLAY_HOOKS,
                                "canPistonPullBlock", "(ZLnet/minecraft/block/state/IBlockState;"
                                        + "Lnet/minecraft/block/state/IBlockState;)Z", false)));
                pullHooks++;
            }
        }
        require(pullHooks == 1, "Expected one piston backward adhesion hook");
        String helper = node.name;
        method.instructions.clear();
        if (method.tryCatchBlocks != null) {
            method.tryCatchBlocks.clear();
        }
        if (method.localVariables != null) {
            method.localVariables.clear();
        }
        LabelNode loop = new LabelNode();
        LabelNode skipBranch = new LabelNode();
        LabelNode done = new LabelNode();
        method.instructions.add(new MethodInsnNode(Opcodes.INVOKESTATIC,
                "net/minecraft/util/EnumFacing", "values", "()[Lnet/minecraft/util/EnumFacing;",
                false));
        method.instructions.add(new VarInsnNode(Opcodes.ASTORE, 2));
        method.instructions.add(new InsnNode(Opcodes.ICONST_0));
        method.instructions.add(new VarInsnNode(Opcodes.ISTORE, 3));
        method.instructions.add(loop);
        method.instructions.add(new VarInsnNode(Opcodes.ILOAD, 3));
        method.instructions.add(new VarInsnNode(Opcodes.ALOAD, 2));
        method.instructions.add(new InsnNode(Opcodes.ARRAYLENGTH));
        method.instructions.add(new JumpInsnNode(Opcodes.IF_ICMPGE, done));
        method.instructions.add(new VarInsnNode(Opcodes.ALOAD, 2));
        method.instructions.add(new VarInsnNode(Opcodes.ILOAD, 3));
        method.instructions.add(new InsnNode(Opcodes.AALOAD));
        method.instructions.add(new VarInsnNode(Opcodes.ASTORE, 4));
        method.instructions.add(new VarInsnNode(Opcodes.ALOAD, 4));
        method.instructions.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL,
                "net/minecraft/util/EnumFacing", getAxis,
                "()Lnet/minecraft/util/EnumFacing$Axis;", false));
        method.instructions.add(new VarInsnNode(Opcodes.ALOAD, 0));
        method.instructions.add(new FieldInsnNode(Opcodes.GETFIELD, helper, moveDirectionField,
                "Lnet/minecraft/util/EnumFacing;"));
        method.instructions.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL,
                "net/minecraft/util/EnumFacing", getAxis,
                "()Lnet/minecraft/util/EnumFacing$Axis;", false));
        method.instructions.add(new JumpInsnNode(Opcodes.IF_ACMPEQ, skipBranch));
        method.instructions.add(new VarInsnNode(Opcodes.ALOAD, 1));
        method.instructions.add(new VarInsnNode(Opcodes.ALOAD, 4));
        method.instructions.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL,
                "net/minecraft/util/math/BlockPos", offset,
                "(Lnet/minecraft/util/EnumFacing;)Lnet/minecraft/util/math/BlockPos;", false));
        method.instructions.add(new VarInsnNode(Opcodes.ASTORE, 5));
        method.instructions.add(new VarInsnNode(Opcodes.ALOAD, 0));
        method.instructions.add(new FieldInsnNode(Opcodes.GETFIELD, helper, worldField,
                "Lnet/minecraft/world/World;"));
        method.instructions.add(new VarInsnNode(Opcodes.ALOAD, 1));
        method.instructions.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL,
                "net/minecraft/world/World", getBlockState,
                "(Lnet/minecraft/util/math/BlockPos;)Lnet/minecraft/block/state/IBlockState;",
                false));
        method.instructions.add(new VarInsnNode(Opcodes.ASTORE, 6));
        method.instructions.add(new VarInsnNode(Opcodes.ALOAD, 0));
        method.instructions.add(new FieldInsnNode(Opcodes.GETFIELD, helper, worldField,
                "Lnet/minecraft/world/World;"));
        method.instructions.add(new VarInsnNode(Opcodes.ALOAD, 5));
        method.instructions.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL,
                "net/minecraft/world/World", getBlockState,
                "(Lnet/minecraft/util/math/BlockPos;)Lnet/minecraft/block/state/IBlockState;",
                false));
        method.instructions.add(new VarInsnNode(Opcodes.ASTORE, 7));
        method.instructions.add(new VarInsnNode(Opcodes.ALOAD, 6));
        method.instructions.add(new VarInsnNode(Opcodes.ALOAD, 7));
        method.instructions.add(new MethodInsnNode(Opcodes.INVOKESTATIC, GAMEPLAY_HOOKS,
                "canPistonBlocksStick",
                "(Lnet/minecraft/block/state/IBlockState;Lnet/minecraft/block/state/IBlockState;)Z",
                false));
        method.instructions.add(new JumpInsnNode(Opcodes.IFEQ, skipBranch));
        method.instructions.add(new VarInsnNode(Opcodes.ALOAD, 0));
        method.instructions.add(new VarInsnNode(Opcodes.ALOAD, 5));
        method.instructions.add(new VarInsnNode(Opcodes.ALOAD, 4));
        method.instructions.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, helper, addBlockLine,
                "(Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/util/EnumFacing;)Z", false));
        LabelNode continueLoop = new LabelNode();
        method.instructions.add(new JumpInsnNode(Opcodes.IFNE, continueLoop));
        method.instructions.add(new InsnNode(Opcodes.ICONST_0));
        method.instructions.add(new InsnNode(Opcodes.IRETURN));
        method.instructions.add(continueLoop);
        method.instructions.add(skipBranch);
        method.instructions.add(new IincInsnNode(3, 1));
        method.instructions.add(new JumpInsnNode(Opcodes.GOTO, loop));
        method.instructions.add(done);
        method.instructions.add(new InsnNode(Opcodes.ICONST_1));
        method.instructions.add(new InsnNode(Opcodes.IRETURN));
        method.maxLocals = 8;
        method.maxStack = 5;
        LOGGER.info("Patched piston branching to keep honey and slime blocks separate");
        return writeWithFrames(node);
    }

    public static byte[] transformPistonEntityMovement(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode update = findMethod(node, "update", "func_73660_a", "()V");
        MethodNode collisions = findMethod(node, "moveCollidedEntities", "func_184322_i", "(F)V");
        boolean mcp = "update".equals(update.name);
        String progress = mcp ? "progress" : "field_145873_m";
        String state = findField(node, "Lnet/minecraft/block/state/IBlockState;");
        String movingEntity = findField(node, "Ljava/lang/ThreadLocal;");
        int accelerations = 0;
        for (AbstractInsnNode instruction = collisions.instructions.getFirst(); instruction != null;
                instruction = instruction.getNext()) {
            if (!(instruction instanceof MethodInsnNode)) continue;
            MethodInsnNode call = (MethodInsnNode) instruction;
            if (!"isStickyBlock".equals(call.name)
                    || !"(Lnet/minecraft/block/state/IBlockState;)Z".equals(call.desc)) continue;
            collisions.instructions.insert(call, list(
                    new VarInsnNode(Opcodes.ALOAD, 0),
                    new FieldInsnNode(Opcodes.GETFIELD, node.name, state,
                            "Lnet/minecraft/block/state/IBlockState;"),
                    new MethodInsnNode(Opcodes.INVOKESTATIC, GAMEPLAY_HOOKS,
                            "pistonAcceleratesEntities", "(ZLnet/minecraft/block/state/IBlockState;)Z",
                            false)));
            accelerations++;
        }
        int movements = 0;
        for (AbstractInsnNode instruction = update.instructions.getFirst(); instruction != null;
                instruction = instruction.getNext()) {
            if (!(instruction instanceof MethodInsnNode)) continue;
            MethodInsnNode call = (MethodInsnNode) instruction;
            if (!call.owner.equals(node.name) || !call.name.equals(collisions.name)
                    || !"(F)V".equals(call.desc)) continue;
            int nextProgress = update.maxLocals++;
            update.instructions.insertBefore(call, list(
                    new InsnNode(Opcodes.DUP),
                    new VarInsnNode(Opcodes.FSTORE, nextProgress)));
            update.instructions.insert(call, list(
                    new VarInsnNode(Opcodes.ALOAD, 0),
                    new VarInsnNode(Opcodes.ALOAD, 0),
                    new FieldInsnNode(Opcodes.GETFIELD, node.name, progress, "F"),
                    new VarInsnNode(Opcodes.FLOAD, nextProgress),
                    new FieldInsnNode(Opcodes.GETSTATIC, node.name, movingEntity,
                            "Ljava/lang/ThreadLocal;"),
                    new MethodInsnNode(Opcodes.INVOKESTATIC, GAMEPLAY_HOOKS,
                            "moveHoneyPistonEntities",
                            "(Lnet/minecraft/tileentity/TileEntityPiston;FFLjava/lang/ThreadLocal;)V",
                            false)));
            movements++;
        }
        require(accelerations == 1 && movements == 1,
                "Expected piston acceleration and movement hooks, found "
                        + accelerations + "/" + movements);
        LOGGER.info("Patched honey piston entity transport without slime acceleration");
        return writeWithFrames(node);
    }

    public static byte[] transformPistonBase(byte[] basicClass) {
        ClassNode node = read(basicClass);
        if (!CAVE_BIOMES_HEIGHT_CORE) {
            MethodNode canPush = findMethod(node, "canPush", "func_185646_a",
                    "(Lnet/minecraft/block/state/IBlockState;Lnet/minecraft/world/World;"
                            + "Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/util/EnumFacing;"
                            + "ZLnet/minecraft/util/EnumFacing;)Z");
            int lowerBounds = 0;
            for (AbstractInsnNode instruction = canPush.instructions.getFirst(); instruction != null;
                    instruction = instruction.getNext()) {
                if (!(instruction instanceof MethodInsnNode)) {
                    continue;
                }
                MethodInsnNode call = (MethodInsnNode) instruction;
                if (!"net/minecraft/util/math/BlockPos".equals(call.owner)
                        || !"()I".equals(call.desc)
                        || !("getY".equals(call.name) || "func_177956_o".equals(call.name))) {
                    continue;
                }
                AbstractInsnNode next = nextReal(instruction);
                if (!(next instanceof JumpInsnNode)
                        || (next.getOpcode() != Opcodes.IFLT
                                && next.getOpcode() != Opcodes.IFEQ)) {
                    continue;
                }
                canPush.instructions.insertBefore(next, list(
                        new VarInsnNode(Opcodes.ALOAD, 1),
                        new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "minY",
                                "(Lnet/minecraft/world/World;)I", false)));
                ((JumpInsnNode) next).setOpcode(next.getOpcode() == Opcodes.IFLT
                        ? Opcodes.IF_ICMPLT : Opcodes.IF_ICMPEQ);
                lowerBounds++;
            }
            require(lowerBounds == 2,
                    "Expected two piston lower build-height comparisons, patched " + lowerBounds);
        }
        MethodNode method = findMethod(node, "doMove", "func_176319_a",
                "(Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;"
                        + "Lnet/minecraft/util/EnumFacing;Z)Z");
        int patched = 0;
        for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null;
             instruction = instruction.getNext()) {
            if (!(instruction instanceof MethodInsnNode)) {
                continue;
            }
            MethodInsnNode call = (MethodInsnNode) instruction;
            if (!"(Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;"
                    .concat("Lnet/minecraft/block/state/IBlockState;FI)V").equals(call.desc)
                    || !("dropBlockAsItemWithChance".equals(call.name)
                            || "func_180653_a".equals(call.name))) {
                continue;
            }
            AbstractInsnNode stateLoad = previousReal(previousReal(previousReal(instruction)));
            AbstractInsnNode positionLoad = previousReal(stateLoad);
            require(stateLoad instanceof VarInsnNode && stateLoad.getOpcode() == Opcodes.ALOAD
                            && positionLoad instanceof VarInsnNode
                            && positionLoad.getOpcode() == Opcodes.ALOAD,
                    "Missing piston destroy position/state arguments");
            method.instructions.insert(instruction, list(
                    new VarInsnNode(Opcodes.ALOAD, 1),
                    new VarInsnNode(Opcodes.ALOAD, ((VarInsnNode) positionLoad).var),
                    new VarInsnNode(Opcodes.ALOAD, ((VarInsnNode) stateLoad).var),
                    new MethodInsnNode(Opcodes.INVOKESTATIC, GAMEPLAY_HOOKS,
                            "spawnPistonDestroyParticles",
                            "(Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;"
                                    + "Lnet/minecraft/block/state/IBlockState;)V",
                            false)));
            patched++;
        }
        require(patched == 1, "Expected one piston destroy loop, patched " + patched);
        LOGGER.info("Patched piston-destroyed block particles");
        if (CAVE_BIOMES_HEIGHT_CORE) {
            LOGGER.info("Delegated piston build-height bounds to CaveBiomesAPI");
        } else {
            LOGGER.info("Patched piston build-height bounds");
        }
        return write(node);
    }

    public static byte[] transformFallingBlockLogic(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode method = findMethod(node, "checkFallable", "func_176503_e",
                "(Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;)V");
        int patched = patchDynamicLowerBounds(method, 1, 2, 3);
        require(patched == 3, "Expected three BlockFalling lower bounds, patched " + patched);
        LOGGER.info("Patched BlockFalling lower build-height bounds");
        return write(node);
    }

    public static byte[] transformDragonEgg(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode method = findMethod(node, "checkFall", "func_180683_d",
                "(Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;)V");
        int patched = patchDynamicLowerBounds(method, 1, 2, 3);
        require(patched == 3, "Expected three BlockDragonEgg lower bounds, patched " + patched);
        LOGGER.info("Patched BlockDragonEgg lower build-height bounds");
        return write(node);
    }

    public static int patchDynamicLowerBounds(MethodNode method, int worldLocal,
            int posLocal, int expected) {
        int patched = 0;
        for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null;) {
            AbstractInsnNode next = instruction.getNext();
            if (instruction instanceof MethodInsnNode
                    && "net/minecraft/util/math/BlockPos".equals(((MethodInsnNode) instruction).owner)
                    && "()I".equals(((MethodInsnNode) instruction).desc)
                    && ("getY".equals(((MethodInsnNode) instruction).name)
                            || "func_177956_o".equals(((MethodInsnNode) instruction).name))) {
                AbstractInsnNode jump = nextReal(instruction);
                if (jump instanceof JumpInsnNode
                        && (jump.getOpcode() == Opcodes.IFLT || jump.getOpcode() == Opcodes.IFLE)) {
                    int opcode = jump.getOpcode() == Opcodes.IFLT
                            ? Opcodes.IF_ICMPLT : Opcodes.IF_ICMPLE;
                    method.instructions.insertBefore(jump, list(
                            new VarInsnNode(Opcodes.ALOAD, worldLocal),
                            new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "minY",
                                    "(Lnet/minecraft/world/World;)I", false)));
                    ((JumpInsnNode) jump).setOpcode(opcode);
                    patched++;
                }
            }
            instruction = next;
        }
        return patched;
    }

    public static byte[] transformBlockPortal(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode update = findMethod(node, "updateTick", "func_180650_b",
                "(Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;"
                        + "Lnet/minecraft/block/state/IBlockState;Ljava/util/Random;)V");
        int patched = patchDynamicLowerBounds(update, 1, 2, 1);
        require(patched == 1, "Expected one portal lower bound, patched " + patched);
        LOGGER.info("Patched portal lower build-height bounds");
        return write(node);
    }

    public static byte[] transformPortalSize(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode constructor = findMethod(node, "<init>", "<init>",
                "(Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;"
                        + "Lnet/minecraft/util/EnumFacing$Axis;)V");
        int patched = patchDynamicLowerBounds(constructor, 1, 2, 1);
        require(patched == 1, "Expected one portal-size lower bound, patched " + patched);
        LOGGER.info("Patched portal-size lower build-height bound");
        return write(node);
    }

    public static byte[] transformMushroom(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode method = findMethod(node, "canBlockStay", "func_180671_f",
                "(Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;"
                        + "Lnet/minecraft/block/state/IBlockState;)Z");
        int[] patched = patchDynamicWorldBounds(method, 1);
        require(patched[0] == 1 && patched[1] == 1,
                "Expected mushroom min/max bounds, patched " + patched[0] + "/" + patched[1]);
        LOGGER.info("Patched mushroom build-height bounds");
        return write(node);
    }

    public static byte[] transformLilyPad(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode method = findMethod(node, "canBlockStay", "func_180671_f",
                "(Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;"
                        + "Lnet/minecraft/block/state/IBlockState;)Z");
        int[] patched = patchDynamicWorldBounds(method, 1);
        require(patched[0] == 1 && patched[1] == 1,
                "Expected lily-pad min/max bounds, patched " + patched[0] + "/" + patched[1]);
        patchPlantWaterLevel(method, 1, 2, true);
        LOGGER.info("Patched lily-pad build-height bounds and fluid support");
        return write(node);
    }

    public static byte[] transformSnowLayer(byte[] basicClass) {
        ClassNode node = read(basicClass);
        String descriptor = "(Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;)Z";
        MethodNode method = findMethod(node, "canPlaceBlockAt", "func_176196_c", descriptor);
        LabelNode vanilla = new LabelNode();
        method.instructions.insert(list(
                new VarInsnNode(Opcodes.ALOAD, 1), new VarInsnNode(Opcodes.ALOAD, 2),
                new MethodInsnNode(Opcodes.INVOKESTATIC, GAMEPLAY_HOOKS, "canPackIceSupportCaveSnow", descriptor, false),
                new JumpInsnNode(Opcodes.IFEQ, vanilla),
                new InsnNode(Opcodes.ICONST_1), new InsnNode(Opcodes.IRETURN),
                vanilla, new FrameNode(Opcodes.F_SAME, 0, null, 0, null)));
        return write(node);
    }

    public static byte[] transformLilyPadItem(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode method = findMethod(node, "onItemRightClick", "func_77659_a",
                "(Lnet/minecraft/world/World;Lnet/minecraft/entity/player/EntityPlayer;"
                        + "Lnet/minecraft/util/EnumHand;)Lnet/minecraft/util/ActionResult;");
        return patchPlantWaterLevel(method, 1, 6, false) ? write(node) : basicClass;
    }

    public static boolean patchPlantWaterLevel(MethodNode method, int worldLocal, int posLocal,
                                                boolean aboveSupport) {
        int patched = 0;
        int external = 0;
        String fluidState = "git/jbredwards/fluidlogged_api/api/util/FluidState";
        for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null;
                instruction = instruction.getNext()) {
            if (instruction instanceof MethodInsnNode && instruction.getOpcode() == Opcodes.INVOKESTATIC) {
                MethodInsnNode lookup = (MethodInsnNode) instruction;
                AbstractInsnNode next = nextReal(lookup);
                if (fluidState.equals(lookup.owner) && "of".equals(lookup.name)
                        && ("(Lnet/minecraft/block/state/IBlockState;)L" + fluidState + ";").equals(lookup.desc)
                        && next instanceof MethodInsnNode && next.getOpcode() == Opcodes.INVOKEVIRTUAL) {
                    MethodInsnNode level = (MethodInsnNode) next;
                    if (fluidState.equals(level.owner) && "getLevel".equals(level.name) && "()I".equals(level.desc)) {
                        external++;
                    }
                }
            }
            if (!(instruction instanceof FieldInsnNode) || instruction.getOpcode() != Opcodes.GETSTATIC) continue;
            FieldInsnNode level = (FieldInsnNode) instruction;
            if (!"net/minecraft/block/BlockLiquid".equals(level.owner)
                    || !("LEVEL".equals(level.name) || "field_176367_b".equals(level.name))) continue;
            AbstractInsnNode lookup = nextReal(level);
            if (!(lookup instanceof MethodInsnNode)) continue;
            MethodInsnNode call = (MethodInsnNode) lookup;
            if (!"net/minecraft/block/state/IBlockState".equals(call.owner)
                    || !"(Lnet/minecraft/block/properties/IProperty;)Ljava/lang/Comparable;".equals(call.desc)) continue;
            method.instructions.insertBefore(level, list(
                    new VarInsnNode(Opcodes.ALOAD, worldLocal),
                    new VarInsnNode(Opcodes.ALOAD, posLocal),
                    new InsnNode(aboveSupport ? Opcodes.ICONST_1 : Opcodes.ICONST_0)));
            method.instructions.remove(level);
            call.setOpcode(Opcodes.INVOKESTATIC);
            call.owner = GAMEPLAY_HOOKS;
            call.name = "plantWaterLevel";
            call.desc = "(Lnet/minecraft/block/state/IBlockState;Lnet/minecraft/world/IBlockAccess;"
                    + "Lnet/minecraft/util/math/BlockPos;Z)Ljava/lang/Integer;";
            call.itf = false;
            instruction = call;
            patched++;
        }
        require(patched + external == 1, "Expected one plant water-level lookup in " + method.name
                + ", patched " + patched + ", handled by Fluidlogged API " + external);
        return patched != 0;
    }

    public static int[] patchDynamicWorldBounds(MethodNode method, int worldLocal) {
        int minPatched = 0;
        int maxPatched = 0;
        for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null;) {
            AbstractInsnNode next = instruction.getNext();
            if (instruction instanceof MethodInsnNode
                    && "net/minecraft/util/math/BlockPos".equals(((MethodInsnNode) instruction).owner)
                    && "()I".equals(((MethodInsnNode) instruction).desc)
                    && ("getY".equals(((MethodInsnNode) instruction).name)
                            || "func_177956_o".equals(((MethodInsnNode) instruction).name))) {
                AbstractInsnNode operand = nextReal(instruction);
                if (operand instanceof JumpInsnNode
                        && operand.getOpcode() == Opcodes.IFLT) {
                    method.instructions.insertBefore(operand,
                            new VarInsnNode(Opcodes.ALOAD, worldLocal));
                    method.instructions.insertBefore(operand,
                            new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "minY",
                                    "(Lnet/minecraft/world/World;)I", false));
                    ((JumpInsnNode) operand).setOpcode(Opcodes.IF_ICMPLT);
                    minPatched++;
                    instruction = next;
                    continue;
                }
                AbstractInsnNode jump = nextReal(operand);
                if (isIntConstant(operand, 0) && jump instanceof JumpInsnNode
                        && jump.getOpcode() == Opcodes.IF_ICMPLT) {
                    method.instructions.insertBefore(operand,
                            new VarInsnNode(Opcodes.ALOAD, worldLocal));
                    method.instructions.insertBefore(operand, new MethodInsnNode(Opcodes.INVOKESTATIC,
                            HOOKS, "minY", "(Lnet/minecraft/world/World;)I", false));
                    method.instructions.remove(operand);
                    minPatched++;
                } else if (isIntConstant(operand, 256)
                        && jump instanceof JumpInsnNode
                        && (jump.getOpcode() == Opcodes.IF_ICMPGE
                                || jump.getOpcode() == Opcodes.IF_ICMPLT)) {
                    method.instructions.insertBefore(operand,
                            new VarInsnNode(Opcodes.ALOAD, worldLocal));
                    method.instructions.insertBefore(operand, new MethodInsnNode(Opcodes.INVOKESTATIC,
                            HOOKS, "maxYExclusive", "(Lnet/minecraft/world/World;)I", false));
                    method.instructions.remove(operand);
                    maxPatched++;
                }
            }
            instruction = next;
        }
        return new int[] {minPatched, maxPatched};
    }

    public static byte[] transformGrass(byte[] basicClass) {
        ClassNode node = read(basicClass);
        patchPowderSnowCover(node);
        MethodNode method = findMethod(node, "updateTick", "func_180650_b",
                "(Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;"
                        + "Lnet/minecraft/block/state/IBlockState;Ljava/util/Random;)V");
        int[] patched = patchDynamicWorldBounds(method, 1);
        require(patched[0] == 1 && patched[1] == 1,
                "Expected grass min/max bounds, patched " + patched[0] + "/" + patched[1]);
        boolean bukkitEvents = false;
        for (AbstractInsnNode instruction : method.instructions.toArray()) {
            if (instruction.getOpcode() == Opcodes.NEW && instruction instanceof TypeInsnNode
                && "org/bukkit/event/block/BlockFadeEvent".equals(((TypeInsnNode) instruction).desc)) {
                bukkitEvents = true;
                break;
            }
        }
        int loadedChecks = 0;
        int stateWrites = 0;
        for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null;
                instruction = instruction.getNext()) {
            if (!(instruction instanceof MethodInsnNode)) {
                continue;
            }
            MethodInsnNode call = (MethodInsnNode) instruction;
            if (call.getOpcode() != Opcodes.INVOKEVIRTUAL
                    || !"net/minecraft/world/World".equals(call.owner)) {
                continue;
            }
            if (("isAreaLoaded".equals(call.name) || "func_175697_a".equals(call.name))
                    && "(Lnet/minecraft/util/math/BlockPos;I)Z".equals(call.desc)) {
                if (!bukkitEvents) {
                    method.instructions.insert(call, list(
                        new VarInsnNode(Opcodes.ALOAD, 1),
                        new VarInsnNode(Opcodes.ALOAD, 2),
                        new MethodInsnNode(Opcodes.INVOKESTATIC, GAMEPLAY_HOOKS, "canTickGrass",
                                "(ZLnet/minecraft/world/World;"
                                        + "Lnet/minecraft/util/math/BlockPos;)Z", false)));
                }
                loadedChecks++;
            } else if (("setBlockState".equals(call.name) || "func_175656_a".equals(call.name))
                    && "(Lnet/minecraft/util/math/BlockPos;"
                            .concat("Lnet/minecraft/block/state/IBlockState;)Z").equals(call.desc)) {
                call.setOpcode(Opcodes.INVOKESTATIC);
                call.owner = GAMEPLAY_HOOKS;
                call.name = "setGrassTickState";
                call.desc = "(Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;"
                        + "Lnet/minecraft/block/state/IBlockState;)Z";
                call.itf = false;
                stateWrites++;
            }
        }
        if (bukkitEvents) {
            patchBukkitGrassTick(method);
        }
        require(loadedChecks == 1 && stateWrites == (bukkitEvents ? 0 : 2),
                "Expected grass loaded check/state writes, patched " + loadedChecks + "/" + stateWrites);
        LOGGER.info("Patched grass spread build-height bounds and fluid survival");
        return write(node);
    }

    public static void patchBukkitGrassTick(MethodNode method) {
        AbstractInsnNode lightStart = null;
        JumpInsnNode decayBranch = null;
        TypeInsnNode spread = null;
        MethodInsnNode spreadUpdate = null;
        JumpInsnNode spreadBranch = null;
        int stateWrites = 0;
        boolean beforeFade = true;
        for (AbstractInsnNode instruction : method.instructions.toArray()) {
            if (instruction instanceof TypeInsnNode && instruction.getOpcode() == Opcodes.NEW) {
                String type = ((TypeInsnNode) instruction).desc;
                if ("org/bukkit/event/block/BlockFadeEvent".equals(type)) {
                    beforeFade = false;
                } else if ("org/bukkit/event/block/BlockSpreadEvent".equals(type)) {
                    spread = (TypeInsnNode) instruction;
                }
            }
            if (beforeFade && instruction instanceof JumpInsnNode) {
                decayBranch = (JumpInsnNode) instruction;
            }
            if (spread == null && !beforeFade && instruction instanceof JumpInsnNode) {
                spreadBranch = (JumpInsnNode) instruction;
            }
            if (!(instruction instanceof MethodInsnNode)) {
                continue;
            }
            MethodInsnNode call = (MethodInsnNode) instruction;
            if (lightStart == null && "net/minecraft/world/World".equals(call.owner)
                    && ("getLightFromNeighbors".equals(call.name) || "func_175671_l".equals(call.name))
                    && "(Lnet/minecraft/util/math/BlockPos;)I".equals(call.desc)) {
                lightStart = previousReal(previousReal(previousReal(call)));
            }
            if ("org/bukkit/block/BlockState".equals(call.owner)
                    && "update".equals(call.name) && "(Z)Z".equals(call.desc)) {
                stateWrites++;
                if (spread != null) {
                    spreadUpdate = call;
                }
            }
        }
        require(lightStart instanceof VarInsnNode && lightStart.getOpcode() == Opcodes.ALOAD
                        && ((VarInsnNode) lightStart).var == 1 && decayBranch != null
                        && decayBranch.getOpcode() == Opcodes.IF_ICMPLE,
                "Missing Bukkit grass decay branch");
        require(stateWrites == 2 && spread != null && spreadUpdate != null && spreadBranch != null
                        && method.instructions.indexOf(spreadBranch.label)
                                > method.instructions.indexOf(spreadUpdate),
                "Expected two Bukkit grass state writes, found " + stateWrites);
        AbstractInsnNode snapshot = nextReal(nextReal(spread));
        AbstractInsnNode result = nextReal(spreadUpdate);
        require(snapshot instanceof VarInsnNode && snapshot.getOpcode() == Opcodes.ALOAD
                        && result != null && result.getOpcode() == Opcodes.POP,
                "Missing Bukkit grass spread snapshot/update result");
        int snapshotLocal = ((VarInsnNode) snapshot).var;
        LabelNode decay = new LabelNode();
        method.instructions.insert(decayBranch, list(decay,
                new FrameNode(Opcodes.F_SAME, 0, null, 0, null)));
        method.instructions.insertBefore(lightStart, list(
                new VarInsnNode(Opcodes.ALOAD, 1), new VarInsnNode(Opcodes.ALOAD, 2),
                new MethodInsnNode(Opcodes.INVOKESTATIC, GAMEPLAY_HOOKS, "grassNeedsDecay",
                        "(Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;)Z", false),
                new JumpInsnNode(Opcodes.IFNE, decay)));
        InsnList guard = list(new VarInsnNode(Opcodes.ALOAD, 1));
        for (String coordinate : new String[] {"getX", "getY", "getZ"}) {
            guard.add(new VarInsnNode(Opcodes.ALOAD, snapshotLocal));
            guard.add(new MethodInsnNode(Opcodes.INVOKEINTERFACE, "org/bukkit/block/BlockState",
                    coordinate, "()I", true));
        }
        guard.add(new MethodInsnNode(Opcodes.INVOKESTATIC, GAMEPLAY_HOOKS, "canGrassSpreadAt",
                "(Lnet/minecraft/world/World;III)Z", false));
        guard.add(new JumpInsnNode(Opcodes.IFEQ, spreadBranch.label));
        method.instructions.insertBefore(spread, guard);
    }

    public static byte[] transformFarmland(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode added = findMethod(node, "onBlockAdded", "func_176213_c",
                "(Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;"
                        + "Lnet/minecraft/block/state/IBlockState;)V");
        int solidChecks = 0;
        for (MethodNode method : new MethodNode[] {added,
                findMethod(node, "neighborChanged", "func_189540_a",
                        "(Lnet/minecraft/block/state/IBlockState;Lnet/minecraft/world/World;"
                                + "Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/Block;"
                                + "Lnet/minecraft/util/math/BlockPos;)V")}) {
            for (AbstractInsnNode instruction : method.instructions.toArray()) {
                if (!(instruction instanceof MethodInsnNode)) {
                    continue;
                }
                MethodInsnNode call = (MethodInsnNode) instruction;
                if (call.getOpcode() != Opcodes.INVOKEVIRTUAL
                        || !"net/minecraft/block/material/Material".equals(call.owner)
                        || !("isSolid".equals(call.name) || "func_76220_a".equals(call.name))
                        || !"()Z".equals(call.desc)) {
                    continue;
                }
                InsnList arguments = new InsnList();
                arguments.add(new VarInsnNode(Opcodes.ALOAD, method == added ? 1 : 2));
                arguments.add(new VarInsnNode(Opcodes.ALOAD, method == added ? 2 : 3));
                method.instructions.insertBefore(call, arguments);
                method.instructions.set(call, new MethodInsnNode(Opcodes.INVOKESTATIC,
                        GAMEPLAY_HOOKS, "farmlandShouldTurnToDirt",
                        "(Lnet/minecraft/block/material/Material;Lnet/minecraft/world/World;"
                                + "Lnet/minecraft/util/math/BlockPos;)Z", false));
                solidChecks++;
            }
        }
        require(solidChecks == 2, "Expected two farmland solid checks, patched " + solidChecks);
        MethodNode hasCrops = findMethod(node, "hasCrops", "func_176529_d",
                "(Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;)Z");
        LabelNode originalCropCheck = new LabelNode();
        hasCrops.instructions.insert(list(
                new VarInsnNode(Opcodes.ALOAD, 1),
                new VarInsnNode(Opcodes.ALOAD, 2),
                new MethodInsnNode(Opcodes.INVOKESTATIC, GAMEPLAY_HOOKS,
                        "farmlandHasMaintainingBlock",
                        "(Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;)Z", false),
                new JumpInsnNode(Opcodes.IFEQ, originalCropCheck),
                new InsnNode(Opcodes.ICONST_1),
                new InsnNode(Opcodes.IRETURN),
                originalCropCheck));
        MethodNode method = findMethod(node, "hasWater", "func_176530_e",
                "(Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;)Z");
        int patched = 0;
        for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null;
                instruction = instruction.getNext()) {
            if (!(instruction instanceof MethodInsnNode)) {
                continue;
            }
            MethodInsnNode call = (MethodInsnNode) instruction;
            boolean blockLookup = call.getOpcode() == Opcodes.INVOKEVIRTUAL
                    && "net/minecraft/world/World".equals(call.owner)
                    && ("getBlockState".equals(call.name) || "func_180495_p".equals(call.name))
                    && "(Lnet/minecraft/util/math/BlockPos;)Lnet/minecraft/block/state/IBlockState;"
                            .equals(call.desc);
            boolean fluidloggedLookup = call.getOpcode() == Opcodes.INVOKESTATIC
                    && "git/jbredwards/fluidlogged_api/api/util/FluidloggedUtils".equals(call.owner)
                    && "getFluidOrReal".equals(call.name)
                    && ("(Lnet/minecraft/world/IBlockAccess;Lnet/minecraft/util/math/BlockPos;)"
                            + "Lnet/minecraft/block/state/IBlockState;").equals(call.desc);
            boolean foamfixLookup = call.getOpcode() == Opcodes.INVOKESTATIC
                    && "pl/asie/foamfix/ghostbuster/GhostBusterSafeAccessors".equals(call.owner)
                    && "getBlockState".equals(call.name)
                    && ("(Lnet/minecraft/world/IBlockAccess;Lnet/minecraft/util/math/BlockPos;)"
                            + "Lnet/minecraft/block/state/IBlockState;").equals(call.desc);
            if (blockLookup || fluidloggedLookup || foamfixLookup) {
                method.instructions.insertBefore(call, new InsnNode(Opcodes.DUP2));
                method.instructions.insert(call, new MethodInsnNode(Opcodes.INVOKESTATIC,
                        GAMEPLAY_HOOKS, "farmlandFluidState",
                        "(Lnet/minecraft/world/IBlockAccess;Lnet/minecraft/util/math/BlockPos;"
                                + "Lnet/minecraft/block/state/IBlockState;)"
                                + "Lnet/minecraft/block/state/IBlockState;", false));
                patched++;
            }
        }
        require(patched == 1, "Expected one farmland fluid lookup, patched " + patched);
        LOGGER.info("Patched farmland maintenance and fluid lookup");
        return writeWithFrames(node);
    }

    public static void patchPowderSnowCover(ClassNode node) {
        MethodNode method = findMethod(node, "getActualState", "func_176221_a",
                "(Lnet/minecraft/block/state/IBlockState;Lnet/minecraft/world/IBlockAccess;"
                        + "Lnet/minecraft/util/math/BlockPos;)Lnet/minecraft/block/state/IBlockState;");
        int patched = 0;
        for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null;
                instruction = instruction.getNext()) {
            if (!(instruction instanceof MethodInsnNode)) {
                continue;
            }
            MethodInsnNode call = (MethodInsnNode) instruction;
            if ("net/minecraft/block/state/IBlockState".equals(call.owner)
                    && ("getBlock".equals(call.name) || "func_177230_c".equals(call.name))
                    && "()Lnet/minecraft/block/Block;".equals(call.desc)) {
                method.instructions.insert(call, new MethodInsnNode(Opcodes.INVOKESTATIC,
                        GAMEPLAY_HOOKS, "snowCoverBlock",
                        "(Lnet/minecraft/block/Block;)Lnet/minecraft/block/Block;", false));
                patched++;
            }
        }
        require(patched == 1, "Expected one snow-cover block lookup in " + node.name
                + ", patched " + patched);
    }

    public static byte[] transformUnderwaterBonemeal(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode method = findMethod(node, "onItemUse", "func_180614_a",
                "(Lnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/world/World;"
                        + "Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/util/EnumHand;"
                        + "Lnet/minecraft/util/EnumFacing;FFF)Lnet/minecraft/util/EnumActionResult;");
        int patched = 0;
        for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null;
                instruction = instruction.getNext()) {
            if (instruction.getOpcode() == Opcodes.ARETURN) {
                method.instructions.insertBefore(instruction, list(
                        new VarInsnNode(Opcodes.ALOAD, 1),
                        new VarInsnNode(Opcodes.ALOAD, 2),
                        new VarInsnNode(Opcodes.ALOAD, 3),
                        new VarInsnNode(Opcodes.ALOAD, 4),
                        new VarInsnNode(Opcodes.ALOAD, 5),
                        new MethodInsnNode(Opcodes.INVOKESTATIC,
                                "xy177/farmersfuturedelight/common/FFDUnderwaterBonemeal", "onItemUse",
                                "(Lnet/minecraft/util/EnumActionResult;"
                                        + "Lnet/minecraft/entity/player/EntityPlayer;"
                                        + "Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;"
                                        + "Lnet/minecraft/util/EnumHand;Lnet/minecraft/util/EnumFacing;)"
                                        + "Lnet/minecraft/util/EnumActionResult;", false)));
                patched++;
            }
        }
        require(patched > 0, "Expected dye interaction returns for underwater bonemeal");
        MethodNode bonemeal = findMethod(node, "applyBonemeal", "applyBonemeal",
                "(Lnet/minecraft/item/ItemStack;Lnet/minecraft/world/World;"
                        + "Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/entity/player/EntityPlayer;"
                        + "Lnet/minecraft/util/EnumHand;)Z");
        int soundReturns = 0;
        for (AbstractInsnNode instruction = bonemeal.instructions.getFirst(); instruction != null;
                instruction = instruction.getNext()) {
            if (instruction.getOpcode() == Opcodes.IRETURN) {
                bonemeal.instructions.insertBefore(instruction, list(
                        new VarInsnNode(Opcodes.ALOAD, 1),
                        new VarInsnNode(Opcodes.ALOAD, 2),
                        new MethodInsnNode(Opcodes.INVOKESTATIC,
                                "xy177/farmersfuturedelight/common/FFDGrowthSounds", "onBonemeal",
                                "(ZLnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;)Z",
                                false)));
                soundReturns++;
            }
        }
        require(soundReturns > 0, "Expected bonemeal result returns for growth sound");
        return write(node);
    }

    public static byte[] transformSeedPlantingSound(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode method = findMethod(node, "onItemUse", "func_180614_a",
                "(Lnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/world/World;"
                        + "Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/util/EnumHand;"
                        + "Lnet/minecraft/util/EnumFacing;FFF)Lnet/minecraft/util/EnumActionResult;");
        int patched = 0;
        for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null;
                instruction = instruction.getNext()) {
            if (!(instruction instanceof MethodInsnNode)) continue;
            MethodInsnNode call = (MethodInsnNode) instruction;
            if ("net/minecraft/world/World".equals(call.owner)
                    && ("setBlockState".equals(call.name) || "func_175656_a".equals(call.name)
                            || "func_180501_a".equals(call.name))
                    && ("(Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/state/IBlockState;)Z"
                            .equals(call.desc)
                            || "(Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/state/IBlockState;I)Z"
                                    .equals(call.desc))) {
                method.instructions.insert(instruction, list(
                        new VarInsnNode(Opcodes.ALOAD, 2),
                        new VarInsnNode(Opcodes.ALOAD, 3),
                        new VarInsnNode(Opcodes.ALOAD, 1),
                        new MethodInsnNode(Opcodes.INVOKESTATIC,
                                "xy177/farmersfuturedelight/common/FFDGrowthSounds", "onPlant",
                                "(ZLnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;"
                                        + "Lnet/minecraft/entity/player/EntityPlayer;)Z", false)));
                patched++;
            }
        }
        require(patched == 1, "Expected one seed placement for planting sound, patched " + patched);
        return write(node);
    }

    public static byte[] transformStaticLiquid(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode method = findMethod(node, "updateTick", "func_180650_b",
                "(Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;"
                        + "Lnet/minecraft/block/state/IBlockState;Ljava/util/Random;)V");
        int[] updatePatched = patchDynamicWorldBounds(method, 1);
        MethodNode burn = findMethod(node, "getCanBlockBurn", "func_176368_m",
                "(Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;)Z");
        int[] burnPatched = patchDynamicWorldBounds(burn, 1);
        boolean fluidloggedBurn = isFluidloggedStaticLiquidBurnHook(burn);
        require(updatePatched[0] == 2 && updatePatched[1] == 1,
                "Expected static-liquid update min/max bounds, patched "
                        + updatePatched[0] + "/" + updatePatched[1]);
        require((burnPatched[0] == 1 && burnPatched[1] == 1)
                        || (burnPatched[0] == 0 && burnPatched[1] == 0 && fluidloggedBurn),
                "Expected static-liquid burn min/max bounds, patched "
                        + burnPatched[0] + "/" + burnPatched[1]);
        MethodNode ignitionCheck = new MethodNode(Opcodes.ACC_PRIVATE | Opcodes.ACC_SYNTHETIC,
                "ffd$canLavaIgniteBlock", burn.desc, null, null);
        int callsPatched = 0;
        for (MethodNode caller : node.methods) {
            for (AbstractInsnNode instruction : caller.instructions.toArray()) {
                if (instruction instanceof MethodInsnNode) {
                    MethodInsnNode call = (MethodInsnNode) instruction;
                    if (node.name.equals(call.owner) && burn.name.equals(call.name) && burn.desc.equals(call.desc)) {
                        call.name = ignitionCheck.name;
                        callsPatched++;
                    }
                }
            }
        }
        require(callsPatched == 2, "Expected two static-liquid ignition checks, patched " + callsPatched);
        ignitionCheck.instructions.add(list(new VarInsnNode(Opcodes.ALOAD, 0),
                new VarInsnNode(Opcodes.ALOAD, 1), new VarInsnNode(Opcodes.ALOAD, 2),
                new MethodInsnNode(Opcodes.INVOKESPECIAL, node.name, burn.name, burn.desc, false),
                new VarInsnNode(Opcodes.ALOAD, 1), new VarInsnNode(Opcodes.ALOAD, 2),
                new MethodInsnNode(Opcodes.INVOKESTATIC, GAMEPLAY_HOOKS, "canLavaIgniteBlock",
                        "(Z" + burn.desc.substring(1), false), new InsnNode(Opcodes.IRETURN)));
        node.methods.add(ignitionCheck);
        LOGGER.info("Patched static-liquid fire checks build-height bounds");
        return write(node);
    }

    public static boolean isFluidloggedStaticLiquidBurnHook(MethodNode method) {
        for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null;
                instruction = instruction.getNext()) {
            if (instruction instanceof MethodInsnNode) {
                MethodInsnNode call = (MethodInsnNode) instruction;
                if (call.getOpcode() == Opcodes.INVOKESTATIC
                        && "git/jbredwards/fluidlogged_api/mod/asm/plugins/vanilla/block/PluginBlockStaticLiquid$Hooks"
                                .equals(call.owner)
                        && "getCanBlockBurn".equals(call.name)
                        && "(Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;)Z"
                                .equals(call.desc)) {
                    return true;
                }
            }
        }
        return false;
    }

    public static byte[] transformChorusFlower(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode method = findMethod(node, "updateTick", "func_180650_b",
                "(Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;"
                        + "Lnet/minecraft/block/state/IBlockState;Ljava/util/Random;)V");
        int[] patched = patchDynamicWorldBounds(method, 1);
        require(patched[0] == 0 && patched[1] == 1,
                "Expected one chorus-flower upper bound, patched "
                        + patched[0] + "/" + patched[1]);
        LOGGER.info("Patched chorus-flower build-height bounds");
        return write(node);
    }

    public static byte[] transformExplosion(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode method = findMethod(node, "doExplosionB", "func_77279_a", "(Z)V");
        String sourceField = findField(node, "Lnet/minecraft/entity/Entity;");
        String worldField = findField(node, "Lnet/minecraft/world/World;");
        int patched = 0;
        int fortuneLocal = method.maxLocals++;
        for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null;
                instruction = instruction.getNext()) {
            if (!(instruction instanceof MethodInsnNode)) {
                continue;
            }
            MethodInsnNode call = (MethodInsnNode) instruction;
            if ("net/minecraft/block/Block".equals(call.owner)
                    && ("dropBlockAsItemWithChance".equals(call.name)
                    || "func_180653_a".equals(call.name))
                    && call.desc.endsWith("FI)V")) {
                method.instructions.insertBefore(call, list(new VarInsnNode(Opcodes.ISTORE, fortuneLocal),
                        new VarInsnNode(Opcodes.ALOAD, 0),
                        new FieldInsnNode(Opcodes.GETFIELD, node.name, sourceField,
                                "Lnet/minecraft/entity/Entity;"),
                        new VarInsnNode(Opcodes.ALOAD, 0),
                        new FieldInsnNode(Opcodes.GETFIELD, node.name, worldField,
                                "Lnet/minecraft/world/World;"),
                        new MethodInsnNode(Opcodes.INVOKESTATIC, GAMEPLAY_HOOKS,
                                "explosionDropChance", "(FLnet/minecraft/entity/Entity;Lnet/minecraft/world/World;)F",
                                false),
                        new VarInsnNode(Opcodes.ILOAD, fortuneLocal)));
                patched++;
            }
        }
        require(patched == 1, "Expected one explosion block-drop chance, patched " + patched);
        LOGGER.info("Patched TNT explosion block-drop decay rule");
        return write(node);
    }

    public static byte[] transformPathFinder(byte[] basicClass) {
        ClassNode node = read(basicClass);
        String budgetField = "ffd$navigationBudget";
        String routines = "xy177/farmersfuturedelight/common/registry/FFDVillagerRoutines";
        String point = "net/minecraft/pathfinding/PathPoint";
        node.fields.add(new FieldNode(Opcodes.ACC_PRIVATE | Opcodes.ACC_SYNTHETIC,
                budgetField, "I", null, null));
        MethodNode prepare = findMethod(node, "findPath", "func_186334_a",
                "(Lnet/minecraft/world/IBlockAccess;Lnet/minecraft/entity/EntityLiving;DDDF)"
                        + "Lnet/minecraft/pathfinding/Path;");
        prepare.instructions.insert(list(
                new VarInsnNode(Opcodes.ALOAD, 0),
                new VarInsnNode(Opcodes.ALOAD, 2),
                new VarInsnNode(Opcodes.FLOAD, 9),
                new MethodInsnNode(Opcodes.INVOKESTATIC, routines, "navigationBudget",
                        "(Lnet/minecraft/entity/EntityLiving;F)I", false),
                new FieldInsnNode(Opcodes.PUTFIELD, node.name, budgetField, "I")));
        MethodNode search = findMethod(node, "findPath", "func_186335_a",
                "(L" + point + ";L" + point + ";F)Lnet/minecraft/pathfinding/Path;");
        int budgets = 0;
        int steps = 0;
        for (AbstractInsnNode instruction = search.instructions.getFirst(); instruction != null;) {
            AbstractInsnNode next = instruction.getNext();
            if (instruction instanceof IntInsnNode && ((IntInsnNode) instruction).operand == 200) {
                search.instructions.insertBefore(instruction, list(
                        new VarInsnNode(Opcodes.ALOAD, 0),
                        new FieldInsnNode(Opcodes.GETFIELD, node.name, budgetField, "I")));
                search.instructions.remove(instruction);
                budgets++;
            } else if (instruction instanceof MethodInsnNode) {
                MethodInsnNode invocation = (MethodInsnNode) instruction;
                if (point.equals(invocation.owner)
                        && ("distanceManhattan".equals(invocation.name) || "func_186281_c".equals(invocation.name))
                        && nextReal(instruction).getOpcode() == Opcodes.FSTORE) {
                    search.instructions.insertBefore(instruction, list(
                            new VarInsnNode(Opcodes.ALOAD, 0),
                            new FieldInsnNode(Opcodes.GETFIELD, node.name, budgetField, "I"),
                            new MethodInsnNode(Opcodes.INVOKESTATIC, routines, "navigationStep",
                                    "(L" + point + ";L" + point + ";I)F", false)));
                    search.instructions.remove(instruction);
                    steps++;
                }
            }
            instruction = next;
        }
        require(budgets == 1 && steps == 1, "Expected one path budget and one path-step metric, patched "
                + budgets + "/" + steps);
        LOGGER.info("Patched villager path-search budget and step distance");
        return write(node);
    }

    public static byte[] transformPathNavigateGround(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode method = findMethod(node, "getPathToPos", "func_179680_a",
                "(Lnet/minecraft/util/math/BlockPos;)Lnet/minecraft/pathfinding/Path;");
        int patched = patchPathNavigateLowerBounds(method, node.name, 2);
        require(patched == 2, "Expected two ground-navigation lower bounds, patched " + patched);
        MethodNode pathableY = findMethod(node, "getPathablePosY", "func_179687_p", "()I");
        FieldInsnNode entityField = findReferencedFieldInstruction(
                pathableY, "Lnet/minecraft/entity/EntityLiving;");
        int rounded = 0;
        for (AbstractInsnNode instruction = pathableY.instructions.getFirst(); instruction != null;) {
            AbstractInsnNode next = instruction.getNext();
            if (instruction.getOpcode() == Opcodes.D2I) {
                pathableY.instructions.insertBefore(instruction, list(
                        new VarInsnNode(Opcodes.ALOAD, 0),
                        new FieldInsnNode(Opcodes.GETFIELD,
                                entityField.owner, entityField.name, entityField.desc),
                        new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "pathableY",
                                "(DLnet/minecraft/entity/Entity;)I", false)));
                pathableY.instructions.remove(instruction);
                rounded++;
            }
            instruction = next;
        }
        require(rounded == 3, "Expected three ground-navigation Y conversions, patched " + rounded);
        MethodNode pathFollow = new MethodNode(Opcodes.ACC_PROTECTED,
                "getPathToPos".equals(method.name) ? "pathFollow" : "func_75508_h",
                "()V", null, null);
        pathFollow.instructions.add(list(
                new VarInsnNode(Opcodes.ALOAD, 0),
                new FieldInsnNode(Opcodes.GETFIELD, entityField.owner, entityField.name, entityField.desc),
                new MethodInsnNode(Opcodes.INVOKESTATIC, GAMEPLAY_HOOKS, "advanceWaterSinkingPath",
                        "(Lnet/minecraft/entity/EntityLiving;)V", false),
                new VarInsnNode(Opcodes.ALOAD, 0),
                new MethodInsnNode(Opcodes.INVOKESPECIAL, node.superName, pathFollow.name, "()V", false),
                new InsnNode(Opcodes.RETURN)));
        node.methods.add(pathFollow);
        MethodNode searchRange = new MethodNode(Opcodes.ACC_PUBLIC,
                "getPathToPos".equals(method.name) ? "getPathSearchRange" : "func_111269_d",
                "()F", null, null);
        searchRange.instructions.add(list(
                new VarInsnNode(Opcodes.ALOAD, 0),
                new FieldInsnNode(Opcodes.GETFIELD, entityField.owner, entityField.name, entityField.desc),
                new VarInsnNode(Opcodes.ALOAD, 0),
                new MethodInsnNode(Opcodes.INVOKESPECIAL, node.superName, searchRange.name, "()F", false),
                new MethodInsnNode(Opcodes.INVOKESTATIC,
                        "xy177/farmersfuturedelight/common/registry/FFDVillagerRoutines", "navigationRange",
                        "(Lnet/minecraft/entity/EntityLiving;F)F", false),
                new InsnNode(Opcodes.FRETURN)));
        node.methods.add(searchRange);
        LOGGER.info("Patched ground-navigation lower bounds and negative-Y rounding");
        return write(node);
    }

    public static int patchPathNavigateLowerBounds(MethodNode method, String owner, int expected) {
        FieldInsnNode worldField = findReferencedFieldInstruction(
                method, "Lnet/minecraft/world/World;");
        int patched = 0;
        for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null;) {
            AbstractInsnNode next = instruction.getNext();
            if (instruction instanceof MethodInsnNode
                    && "net/minecraft/util/math/BlockPos".equals(((MethodInsnNode) instruction).owner)
                    && "()I".equals(((MethodInsnNode) instruction).desc)
                    && ("getY".equals(((MethodInsnNode) instruction).name)
                            || "func_177956_o".equals(((MethodInsnNode) instruction).name))) {
                AbstractInsnNode jump = nextReal(instruction);
                if (jump instanceof JumpInsnNode
                        && (jump.getOpcode() == Opcodes.IFLE || jump.getOpcode() == Opcodes.IFLT)) {
                    int opcode = jump.getOpcode() == Opcodes.IFLE
                            ? Opcodes.IF_ICMPLE : Opcodes.IF_ICMPLT;
                    method.instructions.insertBefore(jump, list(
                            new VarInsnNode(Opcodes.ALOAD, 0),
                            new FieldInsnNode(Opcodes.GETFIELD,
                                    worldField.owner, worldField.name, worldField.desc),
                            new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "minY",
                                    "(Lnet/minecraft/world/World;)I", false)));
                    ((JumpInsnNode) jump).setOpcode(opcode);
                    patched++;
                    if (patched == expected) {
                        break;
                    }
                }
            }
            instruction = next;
        }
        return patched;
    }

    public static byte[] transformWalkNodeProcessor(byte[] basicClass) {
        ClassNode node = read(basicClass);
        String pathMinYField = "ffd$pathMinY";
        node.fields.add(new FieldNode(Opcodes.ACC_PRIVATE, pathMinYField, "I", null, null));
        MethodNode init = findMethod(node, "init", "func_186315_a",
                "(Lnet/minecraft/world/IBlockAccess;"
                        + "Lnet/minecraft/entity/EntityLiving;)V");
        init.instructions.insert(list(
                new VarInsnNode(Opcodes.ALOAD, 0),
                new VarInsnNode(Opcodes.ALOAD, 2),
                new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "minY",
                        "(Lnet/minecraft/entity/Entity;)I", false),
                new FieldInsnNode(Opcodes.PUTFIELD, node.name, pathMinYField, "I")));
        MethodNode method = findMethod(node, "getStart", "func_186318_b",
                "()Lnet/minecraft/pathfinding/PathPoint;");
        int patched = 0;
        for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null;) {
            AbstractInsnNode next = instruction.getNext();
            if (instruction instanceof MethodInsnNode
                    && "net/minecraft/util/math/BlockPos".equals(((MethodInsnNode) instruction).owner)
                    && "()I".equals(((MethodInsnNode) instruction).desc)
                    && ("getY".equals(((MethodInsnNode) instruction).name)
                            || "func_177956_o".equals(((MethodInsnNode) instruction).name))) {
                AbstractInsnNode jump = nextReal(instruction);
                if (jump instanceof JumpInsnNode
                        && jump.getOpcode() == Opcodes.IFLE) {
                    method.instructions.insertBefore(jump, list(
                            new VarInsnNode(Opcodes.ALOAD, 0),
                            new FieldInsnNode(Opcodes.GETFIELD, node.name, pathMinYField, "I")));
                    ((JumpInsnNode) jump).setOpcode(Opcodes.IF_ICMPLE);
                    patched++;
                }
            }
            instruction = next;
        }
        require(patched == 1, "Expected one walk-node lower build-height bound, patched " + patched);

        MethodNode safePoint = findMethod(node, "getSafePoint", "func_186332_a",
                "(IIIIDLnet/minecraft/util/EnumFacing;)Lnet/minecraft/pathfinding/PathPoint;");
        int safePointPatched = 0;
        for (AbstractInsnNode instruction = safePoint.instructions.getFirst(); instruction != null;) {
            AbstractInsnNode next = instruction.getNext();
            AbstractInsnNode jump = nextReal(instruction);
            if (instruction instanceof VarInsnNode
                    && instruction.getOpcode() == Opcodes.ILOAD
                    && ((VarInsnNode) instruction).var == 2
                    && jump instanceof JumpInsnNode
                    && jump.getOpcode() == Opcodes.IFLE) {
                safePoint.instructions.insertBefore(jump, list(
                        new VarInsnNode(Opcodes.ALOAD, 0),
                        new FieldInsnNode(Opcodes.GETFIELD, node.name, pathMinYField, "I")));
                ((JumpInsnNode) jump).setOpcode(Opcodes.IF_ICMPLE);
                safePointPatched++;
            }
            instruction = next;
        }
        require(safePointPatched == 1,
                "Expected one safe-point lower build-height bound, patched " + safePointPatched);

        boolean mcp = "init".equals(init.name);
        String pathPoint = "net/minecraft/pathfinding/PathPoint";
        String pointDescriptor = "L" + pathPoint + ";";
        MethodNode sinkingPoint = new MethodNode(Opcodes.ACC_PRIVATE | Opcodes.ACC_SYNTHETIC,
                "ffd$waterSinkingPoint", "(" + pointDescriptor + ")" + pointDescriptor,
                null, null);
        LabelNode unchangedPoint = new LabelNode();
        sinkingPoint.instructions.add(list(
                new VarInsnNode(Opcodes.ALOAD, 1),
                new JumpInsnNode(Opcodes.IFNULL, unchangedPoint),
                new VarInsnNode(Opcodes.ALOAD, 1),
                new VarInsnNode(Opcodes.ALOAD, 0),
                new VarInsnNode(Opcodes.ALOAD, 0),
                new FieldInsnNode(Opcodes.GETFIELD, node.name,
                        mcp ? "blockaccess" : "field_176169_a", "Lnet/minecraft/world/IBlockAccess;"),
                new VarInsnNode(Opcodes.ALOAD, 0),
                new FieldInsnNode(Opcodes.GETFIELD, node.name,
                        mcp ? "entity" : "field_186326_b", "Lnet/minecraft/entity/EntityLiving;"),
                new MethodInsnNode(Opcodes.INVOKESTATIC, GAMEPLAY_HOOKS, "waterSinkingPathY",
                        "(" + pointDescriptor + "Lnet/minecraft/pathfinding/WalkNodeProcessor;"
                                + "Lnet/minecraft/world/IBlockAccess;Lnet/minecraft/entity/EntityLiving;)I",
                        false),
                new VarInsnNode(Opcodes.ISTORE, 2),
                new VarInsnNode(Opcodes.ILOAD, 2),
                new VarInsnNode(Opcodes.ALOAD, 1),
                new FieldInsnNode(Opcodes.GETFIELD, pathPoint, mcp ? "y" : "field_75837_b", "I"),
                new JumpInsnNode(Opcodes.IF_ICMPEQ, unchangedPoint),
                new VarInsnNode(Opcodes.ALOAD, 0),
                new VarInsnNode(Opcodes.ALOAD, 1),
                new FieldInsnNode(Opcodes.GETFIELD, pathPoint, mcp ? "x" : "field_75839_a", "I"),
                new VarInsnNode(Opcodes.ILOAD, 2),
                new VarInsnNode(Opcodes.ALOAD, 1),
                new FieldInsnNode(Opcodes.GETFIELD, pathPoint, mcp ? "z" : "field_75838_c", "I"),
                new MethodInsnNode(Opcodes.INVOKEVIRTUAL, node.name,
                        mcp ? "openPoint" : "func_176159_a", "(III)" + pointDescriptor, false),
                new VarInsnNode(Opcodes.ASTORE, 3),
                new VarInsnNode(Opcodes.ALOAD, 3),
                new FieldInsnNode(Opcodes.GETSTATIC, "net/minecraft/pathfinding/PathNodeType",
                        "WATER", "Lnet/minecraft/pathfinding/PathNodeType;"),
                new FieldInsnNode(Opcodes.PUTFIELD, pathPoint,
                        mcp ? "nodeType" : "field_186287_m", "Lnet/minecraft/pathfinding/PathNodeType;"),
                new VarInsnNode(Opcodes.ALOAD, 3),
                new VarInsnNode(Opcodes.ALOAD, 3),
                new FieldInsnNode(Opcodes.GETFIELD, pathPoint, mcp ? "costMalus" : "field_186286_l", "F"),
                new VarInsnNode(Opcodes.ALOAD, 1),
                new FieldInsnNode(Opcodes.GETFIELD, pathPoint, mcp ? "costMalus" : "field_186286_l", "F"),
                new MethodInsnNode(Opcodes.INVOKESTATIC, "java/lang/Math", "max", "(FF)F", false),
                new FieldInsnNode(Opcodes.PUTFIELD, pathPoint, mcp ? "costMalus" : "field_186286_l", "F"),
                new VarInsnNode(Opcodes.ALOAD, 3),
                new InsnNode(Opcodes.ARETURN),
                unchangedPoint,
                new FrameNode(Opcodes.F_SAME, 0, null, 0, null),
                new VarInsnNode(Opcodes.ALOAD, 1),
                new InsnNode(Opcodes.ARETURN)));
        node.methods.add(sinkingPoint);
        for (AbstractInsnNode instruction = safePoint.instructions.getFirst();
                instruction != null; instruction = instruction.getNext()) {
            if (instruction.getOpcode() == Opcodes.ARETURN) {
                safePoint.instructions.insertBefore(instruction, list(
                        new VarInsnNode(Opcodes.ALOAD, 0),
                        new InsnNode(Opcodes.SWAP),
                        new MethodInsnNode(Opcodes.INVOKESPECIAL, node.name,
                                sinkingPoint.name, sinkingPoint.desc, false)));
            }
        }

        MethodNode pathNodeType = findMethod(node, "getPathNodeType", "func_186330_a",
                "(Lnet/minecraft/world/IBlockAccess;III)Lnet/minecraft/pathfinding/PathNodeType;");
        int pathNodeTypePatched = 0;
        for (AbstractInsnNode instruction = pathNodeType.instructions.getFirst();
                instruction != null;) {
            AbstractInsnNode next = instruction.getNext();
            AbstractInsnNode previous = previousReal(instruction);
            AbstractInsnNode jump = nextReal(instruction);
            if (instruction.getOpcode() == Opcodes.ICONST_1
                    && previous instanceof VarInsnNode
                    && previous.getOpcode() == Opcodes.ILOAD
                    && ((VarInsnNode) previous).var == 3
                    && jump instanceof JumpInsnNode
                    && jump.getOpcode() == Opcodes.IF_ICMPLT) {
                pathNodeType.instructions.insertBefore(instruction, list(
                        new VarInsnNode(Opcodes.ALOAD, 0),
                        new FieldInsnNode(Opcodes.GETFIELD, node.name, pathMinYField, "I"),
                        new InsnNode(Opcodes.ICONST_1),
                        new InsnNode(Opcodes.IADD)));
                pathNodeType.instructions.remove(instruction);
                pathNodeTypePatched++;
            }
            instruction = next;
        }
        require(pathNodeTypePatched == 1,
                "Expected one path-node floor lookup bound, patched " + pathNodeTypePatched);
        LOGGER.info("Patched walk-node lower build-height bounds");
        return write(node);
    }

    public static byte[] transformSquid(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode update = findMethod(node, "onLivingUpdate", "func_70636_d", "()V");
        boolean mcp = "onLivingUpdate".equals(update.name);
        String squid = "Lnet/minecraft/entity/passive/EntitySquid;";
        String skipTravelField = "ffdSkipInterpolatedTravel";
        node.fields.add(new FieldNode(Opcodes.ACC_PRIVATE | Opcodes.ACC_SYNTHETIC,
                skipTravelField, "Z", null, null));
        MethodNode clinit = findMethodOptional(node, "<clinit>", "<clinit>", "()V");
        if (clinit == null) {
            clinit = new MethodNode(Opcodes.ACC_STATIC, "<clinit>", "()V", null, null);
            clinit.instructions.add(new InsnNode(Opcodes.RETURN));
            node.methods.add(clinit);
        }
        insertBeforeReturns(clinit, list(new MethodInsnNode(Opcodes.INVOKESTATIC,
                SQUID_AGE_HOOKS, "initialize", "()V", false)));
        String[] mcpNames = {"entityInit", "writeEntityToNBT", "readEntityFromNBT",
                "notifyDataManagerChange", "onInitialSpawn", "processInteract", "isChild"};
        String[] srgNames = {"func_70088_a", "func_70014_b", "func_70037_a",
                "func_184206_a", "func_180482_a", "func_184645_a", "func_70631_g_"};
        String[] descriptors = {"()V", "(Lnet/minecraft/nbt/NBTTagCompound;)V",
                "(Lnet/minecraft/nbt/NBTTagCompound;)V",
                "(Lnet/minecraft/network/datasync/DataParameter;)V",
                "(Lnet/minecraft/world/DifficultyInstance;Lnet/minecraft/entity/IEntityLivingData;)"
                        + "Lnet/minecraft/entity/IEntityLivingData;",
                "(Lnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/util/EnumHand;)Z", "()Z"};
        for (int i = 0; i < mcpNames.length; i++) {
            require(findMethodOptional(node, mcpNames[i], srgNames[i], descriptors[i]) == null,
                    "Unexpected squid age override " + mcpNames[i]);
            String name = mcp ? mcpNames[i] : srgNames[i];
            MethodNode method = new MethodNode(i == 0 ? Opcodes.ACC_PROTECTED : Opcodes.ACC_PUBLIC,
                    name, descriptors[i], null, null);
            node.methods.add(method);
            method.instructions.add(new VarInsnNode(Opcodes.ALOAD, 0));
            if (i <= 4) {
                if (i > 0) {
                    method.instructions.add(new VarInsnNode(Opcodes.ALOAD, 1));
                }
                if (i == 4) {
                    method.instructions.add(new VarInsnNode(Opcodes.ALOAD, 2));
                }
                method.instructions.add(new MethodInsnNode(Opcodes.INVOKESPECIAL,
                        node.superName, name, descriptors[i], false));
                method.instructions.add(new VarInsnNode(Opcodes.ALOAD, 0));
            }
            if (i == 0) {
                method.instructions.add(new MethodInsnNode(Opcodes.INVOKESTATIC,
                        SQUID_AGE_HOOKS, "register", "(" + squid + ")V", false));
            } else if (i == 1 || i == 2) {
                method.instructions.add(new VarInsnNode(Opcodes.ALOAD, 1));
                method.instructions.add(new MethodInsnNode(Opcodes.INVOKESTATIC,
                        SQUID_AGE_HOOKS, i == 1 ? "write" : "read",
                        "(" + squid + "Lnet/minecraft/nbt/NBTTagCompound;)V", false));
            } else if (i == 3) {
                LabelNode done = new LabelNode();
                method.instructions.add(list(
                        new VarInsnNode(Opcodes.ALOAD, 1),
                        new MethodInsnNode(Opcodes.INVOKESTATIC, SQUID_AGE_HOOKS, "ageChanged",
                                "(" + squid + "Lnet/minecraft/network/datasync/DataParameter;)Z", false),
                        new JumpInsnNode(Opcodes.IFEQ, done),
                        new VarInsnNode(Opcodes.ALOAD, 0),
                        new VarInsnNode(Opcodes.ALOAD, 0),
                        new MethodInsnNode(Opcodes.INVOKESTATIC, SQUID_AGE_HOOKS,
                                "size", "(" + squid + ")F", false),
                        new InsnNode(Opcodes.DUP),
                        new MethodInsnNode(Opcodes.INVOKEVIRTUAL, node.name,
                                mcp ? "setSize" : "func_70105_a", "(FF)V", false),
                        done, new FrameNode(Opcodes.F_SAME, 0, null, 0, null)));
            } else if (i == 4) {
                method.instructions.add(new MethodInsnNode(Opcodes.INVOKESTATIC, SQUID_AGE_HOOKS,
                        "spawn", "(Lnet/minecraft/entity/IEntityLivingData;" + squid
                                + ")Lnet/minecraft/entity/IEntityLivingData;", false));
            } else if (i == 5) {
                method.instructions.add(list(new VarInsnNode(Opcodes.ALOAD, 1),
                        new VarInsnNode(Opcodes.ALOAD, 2),
                        new MethodInsnNode(Opcodes.INVOKESTATIC, SQUID_AGE_HOOKS, "interact",
                                "(" + squid + "Lnet/minecraft/entity/player/EntityPlayer;"
                                        + "Lnet/minecraft/util/EnumHand;)Z", false)));
            } else {
                method.instructions.add(new MethodInsnNode(Opcodes.INVOKESTATIC,
                        SQUID_AGE_HOOKS, "isChild", "(" + squid + ")Z", false));
            }
            method.instructions.add(new InsnNode(i < 4 ? Opcodes.RETURN
                    : i == 4 ? Opcodes.ARETURN : Opcodes.IRETURN));
        }
        int ageUpdates = 0;
        for (AbstractInsnNode instruction : update.instructions.toArray()) {
            if (instruction instanceof MethodInsnNode
                    && instruction.getOpcode() == Opcodes.INVOKESPECIAL
                    && update.name.equals(((MethodInsnNode) instruction).name)
                    && "()V".equals(((MethodInsnNode) instruction).desc)) {
                update.instructions.insertBefore(instruction, list(new VarInsnNode(Opcodes.ALOAD, 0),
                        new VarInsnNode(Opcodes.ALOAD, 0),
                        new VarInsnNode(Opcodes.ALOAD, 0),
                        new FieldInsnNode(Opcodes.GETFIELD, "net/minecraft/entity/EntityLivingBase",
                                mcp ? "newPosRotationIncrements" : "field_70716_bi", "I"),
                        new MethodInsnNode(Opcodes.INVOKESTATIC, SQUID_BEHAVIOR_HOOKS,
                                "shouldSkipInterpolatedTravel", "(" + squid + "I)Z", false),
                        new FieldInsnNode(Opcodes.PUTFIELD, node.name, skipTravelField, "Z")));
                update.instructions.insert(instruction, list(new VarInsnNode(Opcodes.ALOAD, 0),
                        new MethodInsnNode(Opcodes.INVOKESTATIC, SQUID_AGE_HOOKS,
                                "tick", "(" + squid + ")V", false)));
                ageUpdates++;
            }
        }
        require(ageUpdates == 1, "Expected one squid parent update, patched " + ageUpdates);
        MethodNode travel = findMethod(node, "travel", "func_191986_a", "(FFF)V");
        LabelNode normalTravel = new LabelNode();
        travel.instructions.insert(list(new VarInsnNode(Opcodes.ALOAD, 0),
                new FieldInsnNode(Opcodes.GETFIELD, node.name, skipTravelField, "Z"),
                new JumpInsnNode(Opcodes.IFEQ, normalTravel),
                new VarInsnNode(Opcodes.ALOAD, 0), new InsnNode(Opcodes.ICONST_0),
                new FieldInsnNode(Opcodes.PUTFIELD, node.name, skipTravelField, "Z"),
                new InsnNode(Opcodes.RETURN), normalTravel,
                new FrameNode(Opcodes.F_SAME, 0, null, 0, null)));
        MethodNode eye = findMethod(node, "getEyeHeight", "func_70047_e", "()F");
        for (AbstractInsnNode instruction : eye.instructions.toArray()) {
            if (instruction.getOpcode() == Opcodes.FRETURN) {
                eye.instructions.insertBefore(instruction, list(new VarInsnNode(Opcodes.ALOAD, 0),
                        new MethodInsnNode(Opcodes.INVOKESTATIC, SQUID_AGE_HOOKS,
                                "eyeHeight", "(F" + squid + ")F", false)));
            }
        }
        MethodNode goals = findMethod(node, "initEntityAI", "func_184651_r", "()V");
        require(insertBeforeReturns(goals, list(new VarInsnNode(Opcodes.ALOAD, 0),
                new MethodInsnNode(Opcodes.INVOKESTATIC, SQUID_BEHAVIOR_HOOKS,
                        "register", "(" + squid + ")V", false))) == 1,
                "Expected one squid goal setup exit");
        MethodNode canSpawn = findMethod(node, "getCanSpawnHere", "func_70601_bi", "()Z");
        replace(canSpawn, list(new VarInsnNode(Opcodes.ALOAD, 0),
                new MethodInsnNode(Opcodes.INVOKESTATIC, SQUID_BEHAVIOR_HOOKS,
                        "canSpawn", "(" + squid + ")Z", false),
                new InsnNode(Opcodes.IRETURN)));
        String attackName = mcp ? "attackEntityFrom" : "func_70097_a";
        String attackDesc = "(Lnet/minecraft/util/DamageSource;F)Z";
        require(findMethodOptional(node, "attackEntityFrom", "func_70097_a", attackDesc) == null,
                "Unexpected squid damage override");
        MethodNode attack = new MethodNode(Opcodes.ACC_PUBLIC, attackName, attackDesc, null, null);
        node.methods.add(attack);
        attack.instructions.add(list(new VarInsnNode(Opcodes.ALOAD, 0),
                new VarInsnNode(Opcodes.ALOAD, 1), new VarInsnNode(Opcodes.FLOAD, 2),
                new MethodInsnNode(Opcodes.INVOKESPECIAL, node.superName, attackName,
                        attackDesc, false), new VarInsnNode(Opcodes.ALOAD, 0),
                new MethodInsnNode(Opcodes.INVOKESTATIC, SQUID_BEHAVIOR_HOOKS, "hurt",
                        "(Z" + squid + ")Z", false),
                new InsnNode(Opcodes.IRETURN)));
        MethodNode status = findMethodOptional(node, "handleStatusUpdate", "func_70103_a", "(B)V");
        if (status != null) {
            LabelNode original = new LabelNode();
            status.instructions.insert(list(new VarInsnNode(Opcodes.ALOAD, 0),
                    new VarInsnNode(Opcodes.ILOAD, 1),
                    new MethodInsnNode(Opcodes.INVOKESTATIC, SQUID_BEHAVIOR_HOOKS,
                            "handleInk", "(" + squid + "B)Z", false),
                    new JumpInsnNode(Opcodes.IFEQ, original), new InsnNode(Opcodes.RETURN),
                    original, new FrameNode(Opcodes.F_SAME, 0, null, 0, null)));
        }
        LOGGER.info("Patched squid age, spawning, metadata, NBT, goals, ink and client motion");
        return write(node);
    }

    public static byte[] transformZombifiedPiglin(byte[] basicClass) {
        ClassNode node=read(basicClass);
        MethodNode eye=findMethodOptional(node,"getEyeHeight","func_70047_e","()F");
        if(eye!=null) {
            for(AbstractInsnNode instruction:eye.instructions.toArray())if(instruction.getOpcode()==Opcodes.FRETURN)eye.instructions.insertBefore(instruction,
                    list(new VarInsnNode(Opcodes.ALOAD,0),new MethodInsnNode(Opcodes.INVOKESTATIC,
                    "xy177/farmersfuturedelight/common/FFDPiglinEvents","eyeHeight",
                    "(FLnet/minecraft/entity/monster/EntityPigZombie;)F",false)));
            return write(node);
        }
        boolean mcp=node.methods.stream().anyMatch(method->"initEntityAI".equals(method.name));
        eye=new MethodNode(Opcodes.ACC_PUBLIC,mcp?"getEyeHeight":"func_70047_e","()F",null,null);
        eye.instructions.add(list(new VarInsnNode(Opcodes.ALOAD,0),
                new MethodInsnNode(Opcodes.INVOKESPECIAL,node.superName,eye.name,"()F",false),
                new VarInsnNode(Opcodes.ALOAD,0),new MethodInsnNode(Opcodes.INVOKESTATIC,
                "xy177/farmersfuturedelight/common/FFDPiglinEvents","eyeHeight",
                "(FLnet/minecraft/entity/monster/EntityPigZombie;)F",false),new InsnNode(Opcodes.FRETURN)));
        eye.maxStack=2;eye.maxLocals=1;node.methods.add(eye);
        return write(node);
    }

    public static byte[] transformVillageGolems(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode tick = findMethod(node, "tick", "func_75560_a", "(I)V");
        int patched = 0;
        for (AbstractInsnNode instruction : tick.instructions.toArray()) {
            if (!(instruction instanceof MethodInsnNode)) continue;
            MethodInsnNode call = (MethodInsnNode) instruction;
            if (!"java/util/Random".equals(call.owner) || !"nextInt".equals(call.name)
                    || !"(I)I".equals(call.desc) || !isIntConstant(previousReal(instruction), 7000)) continue;
            tick.instructions.insert(instruction, list(new VarInsnNode(Opcodes.ALOAD, 0),
                    new MethodInsnNode(Opcodes.INVOKESTATIC,
                            "xy177/farmersfuturedelight/common/registry/FFDVillagerGolems", "legacySpawnRoll",
                            "(ILnet/minecraft/village/Village;)I", false)));
            patched++;
        }
        require(patched == 1, "Expected one legacy village golem roll, patched " + patched);
        return write(node);
    }

    public static byte[] transformVillagerConversion(byte[] basicClass, boolean curing) {
        ClassNode node = read(basicClass);
        MethodNode method = curing
                ? findMethod(node, "finishConversion", "func_190738_dp", "()V")
                : findMethod(node, "onKillEntity", "func_70074_a", "(Lnet/minecraft/entity/EntityLivingBase;)V");
        int patched = 0;
        int initialized = 0;
        for (AbstractInsnNode instruction : method.instructions.toArray()) {
            if (!(instruction instanceof MethodInsnNode)) continue;
            MethodInsnNode call = (MethodInsnNode) instruction;
            if (curing && "net/minecraft/entity/passive/EntityVillager".equals(call.owner)
                    && ("finalizeMobSpawn".equals(call.name) || "func_190672_a".equals(call.name))
                    && "(Lnet/minecraft/world/DifficultyInstance;Lnet/minecraft/entity/IEntityLivingData;Z)Lnet/minecraft/entity/IEntityLivingData;".equals(call.desc)) {
                method.instructions.insertBefore(call, new VarInsnNode(Opcodes.ALOAD, 0));
                call.setOpcode(Opcodes.INVOKESTATIC);
                call.owner = "xy177/farmersfuturedelight/common/registry/FFDVillagerConversion";
                call.name = "initializeCure";
                call.desc = "(Lnet/minecraft/entity/passive/EntityVillager;Lnet/minecraft/world/DifficultyInstance;"
                        + "Lnet/minecraft/entity/IEntityLivingData;ZLnet/minecraft/entity/monster/EntityZombieVillager;)"
                        + "Lnet/minecraft/entity/IEntityLivingData;";
                initialized++;
                continue;
            }
            boolean bukkitSpawn = ("addEntity".equals(call.name) || "spawnEntity".equals(call.name))
                    && "(Lnet/minecraft/entity/Entity;Lorg/bukkit/event/entity/CreatureSpawnEvent$SpawnReason;)Z"
                            .equals(call.desc);
            if (!bukkitSpawn && (!("spawnEntity".equals(call.name) || "func_72838_d".equals(call.name))
                    || !"(Lnet/minecraft/entity/Entity;)Z".equals(call.desc))) continue;
            InsnList callback = new InsnList();
            if (bukkitSpawn) {
                callback.add(new InsnNode(Opcodes.SWAP));
            }
            callback.add(new VarInsnNode(Opcodes.ALOAD, curing ? 0 : 1));
            callback.add(new MethodInsnNode(Opcodes.INVOKESTATIC,
                    "xy177/farmersfuturedelight/common/registry/FFDVillagerConversion",
                    curing ? "onCure" : "onInfection", "(Lnet/minecraft/entity/Entity;"
                    + (curing ? "Lnet/minecraft/entity/monster/EntityZombieVillager;"
                    : "Lnet/minecraft/entity/EntityLivingBase;") + ")Lnet/minecraft/entity/Entity;", false));
            if (bukkitSpawn) {
                callback.add(new InsnNode(Opcodes.SWAP));
            }
            method.instructions.insertBefore(instruction, callback);
            patched++;
        }
        require(patched == 1, "Expected one villager conversion spawn, patched " + patched);
        require(initialized == (curing ? 1 : 0), "Unexpected villager cure initialization count " + initialized);
        return write(node);
    }

    public static byte[] transformProbeProviders(byte[] basicClass) {
        ClassNode node = read(basicClass);
        String hooks = "xy177/farmersfuturedelight/common/compat/FFDProbeCompat";
        boolean nativeCauldronInfo = node.methods.stream().anyMatch(method -> "showCauldron".equals(method.name));
        for (MethodNode method : node.methods) {
            if ("register".equals(method.name)
                    && "(Lmcp/mobius/waila/api/IWailaRegistrar;)V".equals(method.desc)) {
                for (AbstractInsnNode instruction : method.instructions.toArray()) {
                    if (instruction.getOpcode() != Opcodes.RETURN) continue;
                    method.instructions.insertBefore(instruction, list(new VarInsnNode(Opcodes.ALOAD, 1),
                            new FieldInsnNode(Opcodes.GETSTATIC, "mcp/mobius/waila/addons/core/HUDHandlerBlocks",
                                    "INSTANCE", "Lmcp/mobius/waila/api/IWailaDataProvider;"),
                            new LdcInsnNode(Type.getObjectType(
                                    "xy177/farmersfuturedelight/common/tile/TileEntityBeehive")),
                            new MethodInsnNode(Opcodes.INVOKEINTERFACE, "mcp/mobius/waila/api/IWailaRegistrar",
                                    "registerNBTProvider", "(Lmcp/mobius/waila/api/IWailaDataProvider;Ljava/lang/Class;)V", true)));
                }
            } else if ("addProbeEntityInfo".equals(method.name)) {
                int professionBranches = 0;
                for (AbstractInsnNode instruction : method.instructions.toArray()) {
                    if (instruction.getOpcode() != Opcodes.INSTANCEOF
                            || !"net/minecraft/entity/passive/EntityVillager".equals(((TypeInsnNode) instruction).desc)) continue;
                    method.instructions.insertBefore(instruction, list(new VarInsnNode(Opcodes.ALOAD, 2),
                            new MethodInsnNode(Opcodes.INVOKESTATIC, hooks, "legacyVillagerInfo",
                                    "(Lnet/minecraft/entity/Entity;Ljava/lang/Object;)Z", false)));
                    method.instructions.remove(instruction);
                    professionBranches++;
                }
                if (professionBranches == 0) {
                    for (AbstractInsnNode instruction = method.instructions.getLast(); instruction != null; instruction = instruction.getPrevious()) {
                        if (instruction.getOpcode() != Opcodes.RETURN) continue;
                        method.instructions.insertBefore(instruction, list(new VarInsnNode(Opcodes.ALOAD, 5),
                                new VarInsnNode(Opcodes.ALOAD, 2), new MethodInsnNode(Opcodes.INVOKESTATIC, hooks,
                                        "legacyVillagerInfo", "(Lnet/minecraft/entity/Entity;Ljava/lang/Object;)Z", false),
                                new InsnNode(Opcodes.POP)));
                        break;
                    }
                }
            } else if ("getWailaBody".equals(method.name) && method.desc.startsWith("(Lnet/minecraft/entity/Entity;")) {
                LabelNode fallback = new LabelNode();
                method.instructions.insert(list(new VarInsnNode(Opcodes.ALOAD, 1), new VarInsnNode(Opcodes.ALOAD, 2),
                        new MethodInsnNode(Opcodes.INVOKESTATIC, hooks, "wailaVillager",
                                "(Lnet/minecraft/entity/Entity;Ljava/util/List;)Ljava/util/List;", false),
                        new InsnNode(Opcodes.DUP), new JumpInsnNode(Opcodes.IFNULL, fallback),
                        new InsnNode(Opcodes.ARETURN), fallback,
                        new FrameNode(Opcodes.F_SAME1, 0, null, 1, new Object[]{"java/util/List"}),
                        new InsnNode(Opcodes.POP)));
            } else if ("showCauldron".equals(method.name)) {
                LabelNode vanilla = new LabelNode();
                method.instructions.insert(list(new VarInsnNode(Opcodes.ALOAD, 1), new VarInsnNode(Opcodes.ALOAD, 2),
                        new MethodInsnNode(Opcodes.INVOKESTATIC, hooks, "cauldron",
                                "(Ljava/lang/Object;Lnet/minecraft/block/state/IBlockState;)Z", false),
                        new JumpInsnNode(Opcodes.IFEQ, vanilla), new InsnNode(Opcodes.RETURN), vanilla,
                        new FrameNode(Opcodes.F_SAME, 0, null, 0, null)));
            } else if ("addProbeInfo".equals(method.name)) {
                method.instructions.insert(list(new VarInsnNode(Opcodes.ALOAD, 2), new VarInsnNode(Opcodes.ALOAD, 4),
                        new VarInsnNode(Opcodes.ALOAD, 5), new VarInsnNode(Opcodes.ALOAD, 6),
                        new InsnNode(nativeCauldronInfo ? Opcodes.ICONST_1 : Opcodes.ICONST_0),
                        new MethodInsnNode(Opcodes.INVOKESTATIC, hooks, "blockInfo",
                                "(Ljava/lang/Object;Lnet/minecraft/world/World;Lnet/minecraft/block/state/IBlockState;Ljava/lang/Object;Z)V", false)));
            }
        }
        return write(node);
    }

    public static byte[] transformImplicitEnchantmentSources(byte[] basicClass, boolean trade, String descriptor) {
        ClassNode node = read(basicClass);
        String registry = "net/minecraft/util/registry/RegistryNamespaced";
        String original = trade ? "(Ljava/util/Random;)Ljava/lang/Object;" : "()Ljava/util/Iterator;";
        for (MethodNode method : node.methods) {
            if (!descriptor.equals(method.desc)) continue;
            for (AbstractInsnNode instruction : method.instructions.toArray()) {
                if (!(instruction instanceof MethodInsnNode) || instruction.getOpcode() != Opcodes.INVOKEVIRTUAL) continue;
                MethodInsnNode call = (MethodInsnNode) instruction;
                if (!registry.equals(call.owner) || !original.equals(call.desc)) continue;
                AbstractInsnNode receiver = previousReal(trade ? previousReal(call) : call);
                if (!(receiver instanceof FieldInsnNode) || receiver.getOpcode() != Opcodes.GETSTATIC
                        || !"net/minecraft/enchantment/Enchantment".equals(((FieldInsnNode) receiver).owner)) continue;
                MethodInsnNode selection = new MethodInsnNode(Opcodes.INVOKESTATIC,
                        "xy177/farmersfuturedelight/common/enchantment/EnchantmentSwiftSneak",
                        trade ? "randomTrade" : "discoverable", "(L" + registry + ";" + original.substring(1), false);
                method.instructions.set(call, selection);
                if (!trade) return write(node);
                LabelNode selected = new LabelNode();
                method.instructions.insert(selection, list(new InsnNode(Opcodes.DUP),
                        new JumpInsnNode(Opcodes.IFNONNULL, selected), new InsnNode(Opcodes.POP),
                        new InsnNode(Opcodes.RETURN), selected));
                return writeWithFrames(node);
            }
        }
        return basicClass;
    }

    public static byte[] transformVillagerTrades(byte[] basicClass) {
        ClassNode node = read(basicClass);
        String hooks = "xy177/farmersfuturedelight/common/registry/FFDVillagerRestocking";
        String routines = "xy177/farmersfuturedelight/common/registry/FFDVillagerRoutines";
        String villager = "Lnet/minecraft/entity/passive/EntityVillager;";
        String compound = "Lnet/minecraft/nbt/NBTTagCompound;";
        String recipes = "Lnet/minecraft/village/MerchantRecipeList;";
        MethodNode trade = findMethod(node, "useRecipe", "func_70933_a",
                "(Lnet/minecraft/village/MerchantRecipe;)V");
        MethodNode updateAiTasks = findMethod(node, "updateAITasks", "func_70619_bc", "()V");
        int vanillaRestockChecks = 0;
        for (AbstractInsnNode instruction : updateAiTasks.instructions.toArray()) {
            if (!(instruction instanceof MethodInsnNode)) continue;
            MethodInsnNode call = (MethodInsnNode) instruction;
            if (!("isTrading".equals(call.name) || "func_70940_q".equals(call.name))
                    || !"()Z".equals(call.desc)) continue;
            AbstractInsnNode receiver = previousReal(call);
            AbstractInsnNode condition = call.getNext();
            while (condition != null && condition.getOpcode() < 0) condition = condition.getNext();
            require(receiver instanceof VarInsnNode && receiver.getOpcode() == Opcodes.ALOAD
                            && ((VarInsnNode) receiver).var == 0,
                    "Expected villager receiver before vanilla trade refresh check");
            require(condition instanceof JumpInsnNode && condition.getOpcode() == Opcodes.IFNE,
                    "Expected vanilla trade refresh guard to skip to the next updateAITasks section");
            InsnList skipModernRestock = new InsnList();
            skipModernRestock.add(new VarInsnNode(Opcodes.ALOAD, 0));
            skipModernRestock.add(new MethodInsnNode(Opcodes.INVOKESTATIC, hooks, "isManaged",
                    "(" + villager + ")Z", false));
            skipModernRestock.add(new JumpInsnNode(Opcodes.IFNE, ((JumpInsnNode) condition).label));
            updateAiTasks.instructions.insertBefore(receiver, skipModernRestock);
            vanillaRestockChecks++;
        }
        require(vanillaRestockChecks == 1, "Expected one vanilla villager trade refresh check, patched "
                + vanillaRestockChecks);
        MethodNode growingAdult = findMethod(node, "onGrowingAdult", "func_175500_n", "()V");
        for (AbstractInsnNode instruction : growingAdult.instructions.toArray()) {
            if (instruction.getOpcode() == Opcodes.RETURN) growingAdult.instructions.insertBefore(instruction,
                    list(new VarInsnNode(Opcodes.ALOAD, 0), new MethodInsnNode(Opcodes.INVOKESTATIC,
                            routines, "onGrowingAdult", "(" + villager + ")V", false)));
        }
        MethodNode removed = findMethodOptional(node, "setDead", "func_70106_y", "()V");
        if (removed == null) {
            removed = new MethodNode(Opcodes.ACC_PUBLIC,
                    "useRecipe".equals(trade.name) ? "setDead" : "func_70106_y", "()V", null, null);
            removed.instructions.add(list(new VarInsnNode(Opcodes.ALOAD, 0),
                    new MethodInsnNode(Opcodes.INVOKESPECIAL, node.superName, removed.name, "()V", false),
                    new InsnNode(Opcodes.RETURN)));
            removed.maxStack = 1;
            removed.maxLocals = 1;
            node.methods.add(removed);
        }
        removed.instructions.insert(list(new VarInsnNode(Opcodes.ALOAD, 0),
                new MethodInsnNode(Opcodes.INVOKESTATIC, routines, "onRemoved",
                        "(" + villager + ")V", false)));
        String stateHooks = "xy177/farmersfuturedelight/common/registry/FFDVillagerTypes";
        MethodNode eyeHeight = findMethod(node, "getEyeHeight", "func_70047_e", "()F");
        for (AbstractInsnNode instruction : eyeHeight.instructions.toArray()) {
            if (instruction.getOpcode() == Opcodes.FRETURN) eyeHeight.instructions.insertBefore(instruction,
                    list(new VarInsnNode(Opcodes.ALOAD, 0), new MethodInsnNode(Opcodes.INVOKESTATIC,
                            stateHooks, "eyeHeight", "(F" + villager + ")F", false)));
        }
        MethodNode displayName = findMethod(node, "getDisplayName", "func_145748_c_",
                "()Lnet/minecraft/util/text/ITextComponent;");
        LabelNode legacyName = new LabelNode();
        displayName.instructions.insert(list(new VarInsnNode(Opcodes.ALOAD, 0),
                new MethodInsnNode(Opcodes.INVOKESTATIC, stateHooks, "displayName",
                        "(" + villager + ")Lnet/minecraft/util/text/ITextComponent;", false),
                new InsnNode(Opcodes.DUP), new JumpInsnNode(Opcodes.IFNULL, legacyName),
                new InsnNode(Opcodes.ARETURN), legacyName,
                new FrameNode(Opcodes.F_SAME1, 0, null, 1, new Object[]{"net/minecraft/util/text/ITextComponent"}),
                new InsnNode(Opcodes.POP)));
        MethodNode professionSetter = findMethod(node, "setProfession", "func_70938_b", "(I)V");
        professionSetter.instructions.insert(list(new VarInsnNode(Opcodes.ALOAD, 0),
                new MethodInsnNode(Opcodes.INVOKESTATIC,
                        "xy177/farmersfuturedelight/common/registry/FFDProfessionWorkstations",
                        "onExplicitProfession", "(" + villager + ")V", false)));
        MethodNode initialize = findMethod(node, "finalizeMobSpawn", "func_190672_a",
                "(Lnet/minecraft/world/DifficultyInstance;Lnet/minecraft/entity/IEntityLivingData;Z)"
                        + "Lnet/minecraft/entity/IEntityLivingData;");
        int randomProfessionCalls = 0;
        for (AbstractInsnNode instruction : initialize.instructions.toArray()) {
            if (!(instruction instanceof MethodInsnNode)) continue;
            MethodInsnNode call = (MethodInsnNode) instruction;
            if (!"net/minecraftforge/fml/common/registry/VillagerRegistry".equals(call.owner)
                    || !"setRandomProfession".equals(call.name)
                    || !("(" + villager + "Ljava/util/Random;)V").equals(call.desc)) continue;
            call.owner = "xy177/farmersfuturedelight/common/registry/FFDProfessionWorkstations";
            randomProfessionCalls++;
        }
        require(randomProfessionCalls == 1, "Expected one villager random profession initialization, patched "
                + randomProfessionCalls);
        LabelNode legacy = new LabelNode();
        InsnList intercept = new InsnList();
        intercept.add(new VarInsnNode(Opcodes.ALOAD, 0));
        intercept.add(new VarInsnNode(Opcodes.ALOAD, 1));
        intercept.add(new MethodInsnNode(Opcodes.INVOKESTATIC, hooks, "useRecipe",
                "(" + villager + "Lnet/minecraft/village/MerchantRecipe;)Z", false));
        intercept.add(new JumpInsnNode(Opcodes.IFEQ, legacy));
        intercept.add(new InsnNode(Opcodes.RETURN));
        intercept.add(legacy);
        intercept.add(new FrameNode(Opcodes.F_SAME, 0, null, 0, null));
        trade.instructions.insert(intercept);
        MethodNode populate = findMethod(node, "populateBuyingList", "func_175554_cu", "()V");
        int cureCareerSelections = 0;
        for (AbstractInsnNode instruction : populate.instructions.toArray()) {
            if (!(instruction instanceof MethodInsnNode)) continue;
            MethodInsnNode call = (MethodInsnNode) instruction;
            if (!"net/minecraftforge/fml/common/registry/VillagerRegistry$VillagerProfession".equals(call.owner)
                    || !"getRandomCareer".equals(call.name) || !"(Ljava/util/Random;)I".equals(call.desc)) continue;
            populate.instructions.insertBefore(call, new VarInsnNode(Opcodes.ALOAD, 0));
            call.setOpcode(Opcodes.INVOKESTATIC);
            call.owner = "xy177/farmersfuturedelight/common/registry/FFDVillagerConversion";
            call.name = "selectCureCareer";
            call.desc = "(Lnet/minecraftforge/fml/common/registry/VillagerRegistry$VillagerProfession;"
                    + "Ljava/util/Random;" + villager + ")I";
            cureCareerSelections++;
        }
        require(cureCareerSelections == 1, "Expected one villager career selection, patched " + cureCareerSelections);
        LabelNode oldPopulation = new LabelNode();
        InsnList modernPopulation = new InsnList();
        LabelNode curePopulation = new LabelNode();
        modernPopulation.add(new VarInsnNode(Opcodes.ALOAD, 0));
        modernPopulation.add(new MethodInsnNode(Opcodes.INVOKESTATIC,
                "xy177/farmersfuturedelight/common/registry/FFDVillagerConversion", "preserveCureOffers",
                "(" + villager + ")Z", false));
        modernPopulation.add(new JumpInsnNode(Opcodes.IFEQ, curePopulation));
        modernPopulation.add(new InsnNode(Opcodes.RETURN));
        modernPopulation.add(curePopulation);
        modernPopulation.add(new FrameNode(Opcodes.F_SAME, 0, null, 0, null));
        modernPopulation.add(new VarInsnNode(Opcodes.ALOAD, 0));
        modernPopulation.add(new MethodInsnNode(Opcodes.INVOKESTATIC,
                "xy177/farmersfuturedelight/common/registry/FFDVillagerConversion", "useLegacyCureOffers",
                "(" + villager + ")Z", false));
        modernPopulation.add(new JumpInsnNode(Opcodes.IFNE, oldPopulation));
        modernPopulation.add(new VarInsnNode(Opcodes.ALOAD, 0));
        modernPopulation.add(new MethodInsnNode(Opcodes.INVOKESTATIC,
                "xy177/farmersfuturedelight/common/registry/FFDModernVillagerTrades", "populate",
                "(" + villager + ")Z", false));
        modernPopulation.add(new JumpInsnNode(Opcodes.IFEQ, oldPopulation));
        modernPopulation.add(new InsnNode(Opcodes.RETURN));
        modernPopulation.add(oldPopulation);
        modernPopulation.add(new FrameNode(Opcodes.F_SAME, 0, null, 0, null));
        populate.instructions.insert(modernPopulation);
        MethodNode offers = findMethod(node, "getRecipes", "func_70934_b",
                "(Lnet/minecraft/entity/player/EntityPlayer;)" + recipes);
        for (AbstractInsnNode instruction : offers.instructions.toArray()) {
            if (instruction.getOpcode() != Opcodes.ARETURN) continue;
            InsnList wrap = new InsnList();
            wrap.add(new VarInsnNode(Opcodes.ALOAD, 0));
            wrap.add(new InsnNode(Opcodes.SWAP));
            wrap.add(new MethodInsnNode(Opcodes.INVOKESTATIC, hooks, "wrapOffers",
                    "(" + villager + recipes + ")" + recipes, false));
            offers.instructions.insertBefore(instruction, wrap);
        }
        MethodNode customer = findMethod(node, "setCustomer", "func_70932_a_",
                "(Lnet/minecraft/entity/player/EntityPlayer;)V");
        for (AbstractInsnNode instruction : customer.instructions.toArray()) {
            if (instruction.getOpcode() != Opcodes.RETURN) continue;
            InsnList callback = new InsnList();
            callback.add(new VarInsnNode(Opcodes.ALOAD, 0));
            callback.add(new MethodInsnNode(Opcodes.INVOKESTATIC, hooks, "onCustomerChanged",
                    "(" + villager + ")V", false));
            customer.instructions.insertBefore(instruction, callback);
        }
        String[] names = {"readEntityFromNBT", "writeEntityToNBT"};
        String[] srg = {"func_70037_a", "func_70014_b"};
        String[] callbacks = {"readVillager", "writeVillager"};
        for (int index = 0; index < names.length; index++) {
            MethodNode method = findMethod(node, names[index], srg[index], "(" + compound + ")V");
            if (index == 0) {
                method.instructions.insert(list(new VarInsnNode(Opcodes.ALOAD, 1),
                        new MethodInsnNode(Opcodes.INVOKESTATIC, hooks, "prepareRead",
                                "(" + compound + ")V", false)));
            }
            for (AbstractInsnNode instruction : method.instructions.toArray()) {
                if (instruction.getOpcode() != Opcodes.RETURN) continue;
                InsnList callback = new InsnList();
                callback.add(new VarInsnNode(Opcodes.ALOAD, 0));
                callback.add(new VarInsnNode(Opcodes.ALOAD, 1));
                callback.add(new MethodInsnNode(Opcodes.INVOKESTATIC, hooks, callbacks[index],
                        "(" + villager + compound + ")V", false));
                method.instructions.insertBefore(instruction, callback);
            }
        }
        String[] foodMethods = {"hasEnoughFoodToBreed", "canAbondonItems", "wantsMoreFood"};
        String[] foodSrg = {"func_175553_cp", "func_175555_cq", "func_175557_cr"};
        String[] foodCallbacks = {"hasEnoughFood", "hasExcessFood", "wantsMoreFood"};
        for (int index = 0; index < foodMethods.length; index++) {
            MethodNode method = findMethod(node, foodMethods[index], foodSrg[index], "()Z");
            for (AbstractInsnNode instruction : method.instructions.toArray()) {
                if (instruction.getOpcode() != Opcodes.IRETURN) continue;
                method.instructions.insertBefore(instruction, list(new VarInsnNode(Opcodes.ALOAD, 0),
                        new MethodInsnNode(Opcodes.INVOKESTATIC,
                                "xy177/farmersfuturedelight/common/registry/FFDVillagerWork", foodCallbacks[index],
                                "(Z" + villager + ")Z", false)));
            }
        }
        MethodNode ambient = findMethod(node, "getAmbientSound", "func_184639_G",
                "()Lnet/minecraft/util/SoundEvent;");
        for (AbstractInsnNode instruction : ambient.instructions.toArray()) {
            if (instruction.getOpcode() != Opcodes.ARETURN) continue;
            ambient.instructions.insertBefore(instruction, list(new VarInsnNode(Opcodes.ALOAD, 0),
                    new MethodInsnNode(Opcodes.INVOKESTATIC,
                            "xy177/farmersfuturedelight/common/registry/FFDVillagerWork", "ambientSound",
                            "(Lnet/minecraft/util/SoundEvent;" + villager + ")Lnet/minecraft/util/SoundEvent;", false)));
        }
        return write(node);
    }

    public static byte[] transformEntityLiving(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode method = findMethod(node, "despawnEntity", "func_70623_bb", "()V");
        LabelNode natural = new LabelNode();
        method.instructions.insert(list(new VarInsnNode(Opcodes.ALOAD, 0),
                new MethodInsnNode(Opcodes.INVOKESTATIC,
                        "xy177/farmersfuturedelight/common/raid/FFDRaidManager", "isParticipant",
                        "(Lnet/minecraft/entity/EntityLivingBase;)Z", false),
                new JumpInsnNode(Opcodes.IFEQ, natural), new InsnNode(Opcodes.RETURN), natural,
                new FrameNode(Opcodes.F_SAME, 0, null, 0, null)));
        LOGGER.info("Patched raid participants against natural distance despawning");

        MethodNode setAttackTarget = findMethod(node, "setAttackTarget", "func_70624_b",
                "(Lnet/minecraft/entity/EntityLivingBase;)V");
        insertIllagerTargetGuard(setAttackTarget, "ignores", Opcodes.RETURN,
                new VarInsnNode(Opcodes.ALOAD, 0), new VarInsnNode(Opcodes.ALOAD, 1));
        MethodNode interaction = findMethod(node, "processInitialInteract", "func_184230_a",
                "(Lnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/util/EnumHand;)Z");
        replaceLeashCall(interaction, "setLeashHolder", "func_110162_b", "(Lnet/minecraft/entity/Entity;Z)V", "tieLiving");
        replaceLeashCall(interaction, "clearLeashed", "func_110160_i", "(ZZ)V", "untieLiving");
        MethodNode ai = findMethod(node, "updateEntityActionState", "func_70626_be", "()V");
        for (AbstractInsnNode instruction : ai.instructions.toArray()) {
            if (instruction.getOpcode() != Opcodes.INSTANCEOF || !(instruction instanceof TypeInsnNode)
                    || !"net/minecraft/entity/EntityLiving".equals(((TypeInsnNode) instruction).desc)) continue;
            AbstractInsnNode previous = previousReal(instruction);
            if (!(previous instanceof MethodInsnNode)) continue;
            String name = ((MethodInsnNode) previous).name;
            if (!"getRidingEntity".equals(name) && !"func_184187_bx".equals(name)) continue;
            ai.instructions.insertBefore(instruction, new VarInsnNode(Opcodes.ALOAD, 0));
            ai.instructions.set(instruction, new MethodInsnNode(Opcodes.INVOKESTATIC,
                    "xy177/farmersfuturedelight/common/entity/FFDZombieSpearGoal", "shouldTransferRiderNavigation",
                    "(Lnet/minecraft/entity/Entity;Lnet/minecraft/entity/Entity;)Z", false));
            break;
        }
        return write(node);
    }

    public static byte[] transformCreatureLeash(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode update = findMethod(node, "updateLeashedState", "func_110159_bB", "()V");
        for (AbstractInsnNode instruction : update.instructions.toArray()) {
            if (!(instruction instanceof LdcInsnNode) || !Float.valueOf(10.0F).equals(((LdcInsnNode) instruction).cst)) continue;
            AbstractInsnNode originalDistance = instruction.getPrevious();
            if (originalDistance.getOpcode() != Opcodes.FLOAD) continue;
            update.instructions.insertBefore(originalDistance, list(new VarInsnNode(Opcodes.ALOAD, 0),
                    leashCall("distance", "(Lnet/minecraft/entity/EntityLiving;)F")));
            update.instructions.remove(originalDistance);
            update.instructions.insertBefore(instruction, list(new VarInsnNode(Opcodes.ALOAD, 0),
                    leashCall("snapDistance", "(Lnet/minecraft/entity/EntityLiving;)F")));
            update.instructions.remove(instruction);
        }
        replaceLeashCall(update, "clearLeashed", "func_110160_i", "(ZZ)V", "snapLiving");
        replaceCreatureLeashPull(update);
        return write(node);
    }

    public static byte[] transformLead(byte[] basicClass) {
        ClassNode node = read(basicClass);
        String descriptor = "(Lnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;)Z";
        MethodNode attach = findMethod(node, "attachToFence", "func_180618_a", descriptor);
        replace(attach, list(new VarInsnNode(Opcodes.ALOAD, 0), new VarInsnNode(Opcodes.ALOAD, 1),
                new VarInsnNode(Opcodes.ALOAD, 2), leashCall("attachToFence", descriptor), new InsnNode(Opcodes.IRETURN)));
        return write(node);
    }

    public static byte[] transformLeashKnot(byte[] basicClass) {
        ClassNode node = read(basicClass);
        String interaction = "(Lnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/util/EnumHand;)Z";
        MethodNode interact = findMethod(node, "processInitialInteract", "func_184230_a", interaction);
        replace(interact, list(new VarInsnNode(Opcodes.ALOAD, 0), new VarInsnNode(Opcodes.ALOAD, 1),
                new VarInsnNode(Opcodes.ALOAD, 2), leashCall("interactKnot", "(Lnet/minecraft/entity/EntityLeashKnot;"
                        + interaction.substring(1)), new InsnNode(Opcodes.IRETURN)));
        MethodNode placeSound = findMethod(node, "playPlaceSound", "func_184523_o", "()V");
        for (AbstractInsnNode instruction : placeSound.instructions.toArray()) {
            if (instruction.getOpcode() == Opcodes.GETSTATIC && instruction instanceof FieldInsnNode
                    && "Lnet/minecraft/util/SoundEvent;".equals(((FieldInsnNode) instruction).desc)) {
                placeSound.instructions.set(instruction, new FieldInsnNode(Opcodes.GETSTATIC,
                        "xy177/farmersfuturedelight/common/registry/FFDSounds", "LEAD_TIED", "Lnet/minecraft/util/SoundEvent;"));
            }
        }
        return write(node);
    }

    public static void replaceCreatureLeashPull(MethodNode method) {
        for (AbstractInsnNode instruction : method.instructions.toArray()) {
            if (!(instruction instanceof LdcInsnNode) || !Float.valueOf(6.0F).equals(((LdcInsnNode) instruction).cst)) continue;
            AbstractInsnNode start = previousReal(instruction);
            AbstractInsnNode compare = nextReal(instruction);
            AbstractInsnNode branch = nextReal(compare);
            if (start.getOpcode() != Opcodes.FLOAD || compare.getOpcode() != Opcodes.FCMPL
                    || branch.getOpcode() != Opcodes.IFLE) continue;
            LabelNode close = ((JumpInsnNode) branch).label;
            AbstractInsnNode skipClose = previousReal(close);
            require(skipClose.getOpcode() == Opcodes.GOTO, "Missing leash pull exit");
            method.instructions.insertBefore(start, list(new VarInsnNode(Opcodes.ALOAD, 0),
                    new VarInsnNode(Opcodes.ALOAD, 1), leashCall("pullCreature",
                            "(Lnet/minecraft/entity/EntityLiving;Lnet/minecraft/entity/Entity;)Z"),
                    new JumpInsnNode(Opcodes.IFNE, ((JumpInsnNode) skipClose).label)));
            for (AbstractInsnNode original = start; original != close;) {
                AbstractInsnNode next = original.getNext();
                if (original.getOpcode() >= 0) method.instructions.remove(original);
                original = next;
            }
            return;
        }
        throw new IllegalStateException("Missing creature leash pull");
    }

    public static void replaceLeashCall(MethodNode method, String mcp, String srg, String descriptor, String hook) {
        for (AbstractInsnNode instruction : method.instructions.toArray()) {
            if (!(instruction instanceof MethodInsnNode)) continue;
            MethodInsnNode call = (MethodInsnNode) instruction;
            if ((mcp.equals(call.name) || srg.equals(call.name)) && descriptor.equals(call.desc)) {
                method.instructions.set(call, leashCall(hook, "(Lnet/minecraft/entity/EntityLiving;" + descriptor.substring(1)));
            }
        }
    }

    public static MethodInsnNode leashCall(String name, String descriptor) {
        return new MethodInsnNode(Opcodes.INVOKESTATIC, "xy177/farmersfuturedelight/common/entity/FFDLeashes",
                name, descriptor, false);
    }

    public static byte[] transformAITarget(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode suitable = findMethod(node, "isSuitableTarget", "func_179445_a",
                "(Lnet/minecraft/entity/EntityLiving;Lnet/minecraft/entity/EntityLivingBase;ZZ)Z");
        insertIllagerTargetGuard(suitable, "ignores", Opcodes.IRETURN,
                new VarInsnNode(Opcodes.ALOAD, 0), new VarInsnNode(Opcodes.ALOAD, 1));

        MethodNode continuation = findMethod(node, "shouldContinueExecuting", "func_75253_b", "()Z");
        String creature = "Lnet/minecraft/entity/EntityCreature;";
        String living = "Lnet/minecraft/entity/EntityLivingBase;";
        insertIllagerTargetGuard(continuation, "ignoresCurrent", Opcodes.IRETURN,
                new VarInsnNode(Opcodes.ALOAD, 0),
                new FieldInsnNode(Opcodes.GETFIELD, node.name, findField(node, creature), creature),
                new VarInsnNode(Opcodes.ALOAD, 0),
                new FieldInsnNode(Opcodes.GETFIELD, node.name, findField(node, living), living));
        return write(node);
    }

    public static void insertIllagerTargetGuard(MethodNode method, String hook, int returnOpcode,
                                                 AbstractInsnNode... arguments) {
        LabelNode allowed = new LabelNode();
        InsnList guard = list(arguments);
        guard.add(new MethodInsnNode(Opcodes.INVOKESTATIC,
                "xy177/farmersfuturedelight/common/entity/ai/FFDIllagerTargets", hook,
                "(Lnet/minecraft/entity/EntityLiving;Lnet/minecraft/entity/EntityLivingBase;)Z", false));
        guard.add(new JumpInsnNode(Opcodes.IFEQ, allowed));
        if (returnOpcode == Opcodes.IRETURN) {
            guard.add(new InsnNode(Opcodes.ICONST_0));
        }
        guard.add(new InsnNode(returnOpcode));
        guard.add(allowed);
        guard.add(new FrameNode(Opcodes.F_SAME, 0, null, 0, null));
        method.instructions.insert(guard);
    }

    public static byte[] transformEntityLivingBase(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode method = findMethod(node, "attemptTeleport", "func_184595_k",
                "(DDD)Z");
        int patched = patchDynamicLowerBounds(method, 15, 8, 1);
        require(patched == 1, "Expected one entity-teleport lower build-height bound, patched " + patched);
        patchPowderSnowJump(node);
        patchConduitPowerBreathing(node);
        patchAirRecovery(node);
        patchDolphinsGraceWaterDrag(node);
        patchJumpClimbing(node);
        patchWaterSinking(node);
        patchSlowFallingGravity(node);
        patchSweetBerryHurtStatus(node);
        patchTrialEffectParticles(node);
        MethodNode dismount = findMethod(node, "dismountEntity", "func_110145_l", "(Lnet/minecraft/entity/Entity;)V");
        LabelNode vanillaDismount = new LabelNode();
        LabelNode handledDismount = new LabelNode();
        dismount.instructions.insert(list(new VarInsnNode(Opcodes.ALOAD, 0), new VarInsnNode(Opcodes.ALOAD, 1),
                new MethodInsnNode(Opcodes.INVOKESTATIC, "xy177/farmersfuturedelight/common/entity/EntityFutureBoat",
                        "dismount", "(Lnet/minecraft/entity/EntityLivingBase;Lnet/minecraft/entity/Entity;)Z", false),
                new JumpInsnNode(Opcodes.IFNE, handledDismount),
                new VarInsnNode(Opcodes.ALOAD, 0), new VarInsnNode(Opcodes.ALOAD, 1),
                new MethodInsnNode(Opcodes.INVOKESTATIC, "xy177/farmersfuturedelight/common/entity/EntityHappyGhast",
                        "dismountOnRoof", "(Lnet/minecraft/entity/EntityLivingBase;Lnet/minecraft/entity/Entity;)Z", false),
                new JumpInsnNode(Opcodes.IFEQ, vanillaDismount), handledDismount,
                new FrameNode(Opcodes.F_SAME, 0, null, 0, null), new InsnNode(Opcodes.RETURN), vanillaDismount,
                new FrameNode(Opcodes.F_SAME, 0, null, 0, null)));
        MethodNode swing = findMethod(node, "getArmSwingAnimationEnd", "func_82166_i", "()I");
        for (AbstractInsnNode instruction : swing.instructions.toArray()) {
            if (instruction.getOpcode() != Opcodes.IRETURN) continue;
            swing.instructions.insertBefore(instruction, list(new VarInsnNode(Opcodes.ALOAD, 0),
                    new MethodInsnNode(Opcodes.INVOKESTATIC, "xy177/farmersfuturedelight/common/item/ItemSpear",
                            "swingDuration", "(ILnet/minecraft/entity/EntityLivingBase;)I", false)));
        }
        FFDNetherUpdateTransformer.knockBack(node);
        LOGGER.info("Patched entity teleport lower build-height bound, powder-snow jump, conduit breathing and dolphins-grace water drag");
        return write(node);
    }

    public static void patchTrialEffectParticles(ClassNode node) {
        String hooks = "xy177/farmersfuturedelight/common/potion/FFDTrialEffects";
        String entity = "(Lnet/minecraft/entity/EntityLivingBase;)V";
        MethodNode clinit = findMethod(node, "<clinit>", "<clinit>", "()V");
        insertBeforeReturns(clinit, list(new MethodInsnNode(Opcodes.INVOKESTATIC,
                hooks, "defineKey", "()V", false)));
        MethodNode init = findMethod(node, "entityInit", "func_70088_a", "()V");
        insertBeforeReturns(init, list(new VarInsnNode(Opcodes.ALOAD, 0),
                new MethodInsnNode(Opcodes.INVOKESTATIC, hooks, "initialize", entity, false)));
        MethodNode metadata = findMethod(node, "updatePotionMetadata", "func_175135_B", "()V");
        insertBeforeReturns(metadata, list(new VarInsnNode(Opcodes.ALOAD, 0),
                new MethodInsnNode(Opcodes.INVOKESTATIC, hooks, "updateParticles", entity, false)));
        MethodNode update = findMethod(node, "updatePotionEffects", "func_70679_bo", "()V");
        MethodNode hurt = findMethod(node, "attackEntityFrom", "func_70097_a", "(Lnet/minecraft/util/DamageSource;F)Z");
        for (AbstractInsnNode instruction : hurt.instructions.toArray()) {
            if (instruction.getOpcode() == Opcodes.IRETURN) {
                hurt.instructions.insertBefore(instruction, list(new VarInsnNode(Opcodes.ALOAD, 0),
                        new MethodInsnNode(Opcodes.INVOKESTATIC, hooks, "onHurt",
                                "(ZLnet/minecraft/entity/EntityLivingBase;)Z", false)));
            }
        }
        for (AbstractInsnNode instruction : update.instructions.toArray()) {
            if (!(instruction instanceof MethodInsnNode)) continue;
            MethodInsnNode call = (MethodInsnNode) instruction;
            if (!("spawnParticle".equals(call.name) || "func_175688_a".equals(call.name))
                    || !"(Lnet/minecraft/util/EnumParticleTypes;DDDDDD[I)V".equals(call.desc)) continue;
            update.instructions.insertBefore(call, new VarInsnNode(Opcodes.ALOAD, 0));
            update.instructions.set(call, new MethodInsnNode(Opcodes.INVOKESTATIC, hooks, "spawnEffectParticle",
                    "(Lnet/minecraft/world/World;Lnet/minecraft/util/EnumParticleTypes;DDDDDD[ILnet/minecraft/entity/EntityLivingBase;)V", false));
        }
    }

    public static void patchWaterSinking(ClassNode node) {
        MethodNode jump = findMethod(node, "handleJumpWater", "func_70629_bd", "()V");
        int impulses = 0;
        for (AbstractInsnNode instruction : jump.instructions.toArray()) {
            if (instruction instanceof LdcInsnNode
                    && Double.valueOf(0.03999999910593033D).equals(((LdcInsnNode) instruction).cst)) {
                jump.instructions.insert(instruction, list(new VarInsnNode(Opcodes.ALOAD, 0),
                        new MethodInsnNode(Opcodes.INVOKESTATIC, GAMEPLAY_HOOKS, "waterJumpImpulse",
                                "(DLnet/minecraft/entity/EntityLivingBase;)D", false)));
                impulses++;
            }
        }
        require(impulses == 1, "Expected one water jump impulse, patched " + impulses);
        MethodNode travel = findMethod(node, "travel", "func_191986_a", "(FFF)V");
        LdcInsnNode waterGravity = null;
        for (AbstractInsnNode instruction : travel.instructions.toArray()) {
            if (instruction instanceof LdcInsnNode
                    && Double.valueOf(0.02D).equals(((LdcInsnNode) instruction).cst)) {
                waterGravity = (LdcInsnNode) instruction;
            }
        }
        require(waterGravity != null, "Missing water gravity");
        travel.instructions.insert(waterGravity, list(new VarInsnNode(Opcodes.ALOAD, 0),
                new MethodInsnNode(Opcodes.INVOKESTATIC, GAMEPLAY_HOOKS, "waterSinkingGravity",
                        "(DLnet/minecraft/entity/EntityLivingBase;)D", false)));
    }

    public static void patchSlowFallingGravity(ClassNode node) {
        MethodNode travel = findMethod(node, "travel", "func_191986_a", "(FFF)V");
        int patched = 0;
        for (AbstractInsnNode instruction : travel.instructions.toArray()) {
            AbstractInsnNode subtraction = nextReal(instruction);
            if (subtraction == null || subtraction.getOpcode() != Opcodes.DSUB) {
                continue;
            }
            boolean vanillaGravity = instruction instanceof LdcInsnNode
                    && Double.valueOf(0.08D).equals(((LdcInsnNode) instruction).cst);
            boolean galacticraftGravity = false;
            if (instruction instanceof MethodInsnNode) {
                MethodInsnNode call = (MethodInsnNode) instruction;
                galacticraftGravity = call.getOpcode() == Opcodes.INVOKESTATIC
                        && "micdoodle8/mods/galacticraft/core/TransformerHooks".equals(call.owner)
                        && "getGravityForEntity".equals(call.name)
                        && "(Lnet/minecraft/entity/Entity;)D".equals(call.desc);
            }
            if (!vanillaGravity && !galacticraftGravity) continue;
            travel.instructions.insertBefore(subtraction, list(new VarInsnNode(Opcodes.ALOAD, 0),
                    new MethodInsnNode(Opcodes.INVOKESTATIC,
                            "xy177/farmersfuturedelight/common/FFDGameplayEvents", "slowFallingAirGravity",
                            "(DLnet/minecraft/entity/EntityLivingBase;)D", false)));
            patched++;
        }
        require(patched == 1, "Expected one ordinary air gravity subtraction, patched " + patched);
    }

    public static byte[] transformItemBuoyancy(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode update = findMethod(node, "onUpdate", "func_70071_h_", "()V");
        transformNetheriteItemFireProtection(node, update);
        for (AbstractInsnNode instruction : update.instructions.toArray()) {
            if (instruction instanceof MethodInsnNode) {
                MethodInsnNode call = (MethodInsnNode) instruction;
                if (call.getOpcode() == Opcodes.INVOKESTATIC
                        && "com/creativemd/itemphysic/physics/ServerPhysic".equals(call.owner)
                        && "updatePre".equals(call.name)
                        && "(Lnet/minecraft/entity/item/EntityItem;)Z".equals(call.desc)) {
                    LOGGER.info("Preserved ItemPhysic item physics without adding duplicate water buoyancy");
                    return writeWithFrames(node);
                }
            }
        }
        transformNetheriteItemLavaBounce(update);
        int patched = 0;
        for (AbstractInsnNode instruction : update.instructions.toArray()) {
            if (instruction instanceof MethodInsnNode) {
                MethodInsnNode call = (MethodInsnNode) instruction;
                if (("hasNoGravity".equals(call.name) || "func_189652_ae".equals(call.name))
                        && "()Z".equals(call.desc)) {
                    update.instructions.insert(call, list(new VarInsnNode(Opcodes.ALOAD, 0),
                            new MethodInsnNode(Opcodes.INVOKESTATIC, GAMEPLAY_HOOKS,
                                    "itemWaterBuoyancy", "(ZLnet/minecraft/entity/item/EntityItem;)Z", false)));
                    patched++;
                }
            }
        }
        require(patched == 1, "Expected one item gravity check, patched " + patched);
        return writeWithFrames(node);
    }

    public static void transformNetheriteItemFireProtection(ClassNode node, MethodNode update) {
        update.instructions.insert(list(new VarInsnNode(Opcodes.ALOAD, 0),
                new MethodInsnNode(Opcodes.INVOKESTATIC, GAMEPLAY_HOOKS,
                        "updateNetheriteItemFireImmunity",
                        "(Lnet/minecraft/entity/item/EntityItem;)V", false)));
        boolean deobfuscated = "onUpdate".equals(update.name);
        String changedName = deobfuscated ? "notifyDataManagerChange" : "func_184206_a";
        String changedDescriptor = "(Lnet/minecraft/network/datasync/DataParameter;)V";
        MethodNode changed = null;
        for (MethodNode method : node.methods) {
            if (changedName.equals(method.name) && changedDescriptor.equals(method.desc)) {
                changed = method;
                break;
            }
        }
        if (changed == null) {
            changed = new MethodNode(Opcodes.ACC_PUBLIC, changedName, changedDescriptor, null, null);
            changed.instructions.add(list(new VarInsnNode(Opcodes.ALOAD, 0),
                    new VarInsnNode(Opcodes.ALOAD, 1),
                    new MethodInsnNode(Opcodes.INVOKESPECIAL, node.superName, changedName,
                            changedDescriptor, false), new InsnNode(Opcodes.RETURN)));
            node.methods.add(changed);
        }
        for (AbstractInsnNode instruction : changed.instructions.toArray()) {
            if (instruction.getOpcode() == Opcodes.RETURN) {
                changed.instructions.insertBefore(instruction, list(new VarInsnNode(Opcodes.ALOAD, 0),
                        new MethodInsnNode(Opcodes.INVOKESTATIC, GAMEPLAY_HOOKS,
                                "updateNetheriteItemFireImmunity",
                                "(Lnet/minecraft/entity/item/EntityItem;)V", false)));
            }
        }
        MethodNode attack = findMethod(node, "attackEntityFrom", "func_70097_a",
                "(Lnet/minecraft/util/DamageSource;F)Z");
        LabelNode notNetheriteFireDamage = new LabelNode();
        attack.instructions.insertBefore(attack.instructions.getFirst(), list(
                new VarInsnNode(Opcodes.ALOAD, 0),
                new VarInsnNode(Opcodes.ALOAD, 1),
                new MethodInsnNode(Opcodes.INVOKESTATIC, GAMEPLAY_HOOKS,
                        "cancelNetheriteItemFireDamage",
                        "(Lnet/minecraft/entity/item/EntityItem;Lnet/minecraft/util/DamageSource;)Z",
                        false),
                new JumpInsnNode(Opcodes.IFEQ, notNetheriteFireDamage),
                new InsnNode(Opcodes.ICONST_0),
                new InsnNode(Opcodes.IRETURN),
                notNetheriteFireDamage));
    }

    public static void transformNetheriteItemLavaBounce(MethodNode update) {
        int lavaChecksPatched = 0;
        boolean foundLavaMaterial = false;
        for (AbstractInsnNode instruction : update.instructions.toArray()) {
            if (instruction instanceof FieldInsnNode) {
                FieldInsnNode field = (FieldInsnNode) instruction;
                if (field.getOpcode() == Opcodes.GETSTATIC
                        && "net/minecraft/block/material/Material".equals(field.owner)
                        && ("LAVA".equals(field.name) || "field_151587_i".equals(field.name))
                        && "Lnet/minecraft/block/material/Material;".equals(field.desc)) {
                    foundLavaMaterial = true;
                }
            } else if (foundLavaMaterial && instruction instanceof JumpInsnNode) {
                JumpInsnNode jump = (JumpInsnNode) instruction;
                if (jump.getOpcode() == Opcodes.IF_ACMPNE) {
                    update.instructions.insert(jump, list(new VarInsnNode(Opcodes.ALOAD, 0),
                            new MethodInsnNode(Opcodes.INVOKESTATIC, GAMEPLAY_HOOKS,
                                    "isNetheriteItemEntity",
                                    "(Lnet/minecraft/entity/item/EntityItem;)Z", false),
                            new JumpInsnNode(Opcodes.IFNE, jump.label)));
                    lavaChecksPatched++;
                    break;
                }
            } else if (instruction instanceof MethodInsnNode) {
                MethodInsnNode call = (MethodInsnNode) instruction;
                boolean fluidloggedWorldCall = call.getOpcode() == Opcodes.INVOKEVIRTUAL
                        && "net/minecraft/world/World".equals(call.owner)
                        && ("isMaterialInBB".equals(call.name) || "func_72875_a".equals(call.name))
                        && ("(Lnet/minecraft/util/math/AxisAlignedBB;"
                                + "Lnet/minecraft/block/material/Material;)Z").equals(call.desc);
                boolean fluidloggedRedirectCall = call.getOpcode() == Opcodes.INVOKESTATIC
                        && ("git/jbredwards/fluidlogged_api/mod/asm/transformers/"
                                + "TransformerMethodRedirects$Hooks").equals(call.owner)
                        && "isMaterialInBB".equals(call.name)
                        && ("(Lnet/minecraft/world/World;"
                                + "Lnet/minecraft/util/math/AxisAlignedBB;"
                                + "Lnet/minecraft/block/material/Material;Ljava/lang/Object;)Z"
                                ).equals(call.desc);
                AbstractInsnNode next = instruction.getNext();
                if ((fluidloggedWorldCall || fluidloggedRedirectCall)
                        && next instanceof JumpInsnNode
                        && next.getOpcode() == Opcodes.IFEQ) {
                    JumpInsnNode jump = (JumpInsnNode) next;
                    update.instructions.insert(jump, list(new VarInsnNode(Opcodes.ALOAD, 0),
                            new MethodInsnNode(Opcodes.INVOKESTATIC, GAMEPLAY_HOOKS,
                                    "isNetheriteItemEntity",
                                    "(Lnet/minecraft/entity/item/EntityItem;)Z", false),
                            new JumpInsnNode(Opcodes.IFNE, jump.label)));
                    lavaChecksPatched++;
                    LOGGER.info("Preserved Fluidlogged API item lava movement hook");
                    break;
                }
            }
        }
        require(lavaChecksPatched == 1,
                "Expected one item lava movement check, patched " + lavaChecksPatched);
    }

    public static byte[] transformUncarvedPumpkin(byte[] basicClass) {
        ClassNode node = read(basicClass);
        int patched = 0;
        for (MethodNode method : node.methods) {
            boolean stem = "getActualState".equals(method.name) || "func_176221_a".equals(method.name)
                    || "updateTick".equals(method.name) || "func_180650_b".equals(method.name);
            for (AbstractInsnNode instruction : method.instructions.toArray()) {
                if (stem && instruction instanceof FieldInsnNode) {
                    FieldInsnNode field = (FieldInsnNode) instruction;
                    if (field.getOpcode() == Opcodes.GETFIELD && node.name.equals(field.owner)
                            && "Lnet/minecraft/block/Block;".equals(field.desc)) {
                        method.instructions.insert(field, new MethodInsnNode(Opcodes.INVOKESTATIC,
                                GAMEPLAY_HOOKS, "pumpkinStemFruit",
                                "(Lnet/minecraft/block/Block;)Lnet/minecraft/block/Block;", false));
                        patched++;
                    }
                }
                if (node.name.endsWith("/WorldGenPumpkin") && instruction instanceof MethodInsnNode) {
                    MethodInsnNode call = (MethodInsnNode) instruction;
                    if (("setBlockState".equals(call.name) || "func_180501_a".equals(call.name))
                            && "(Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/state/IBlockState;I)Z"
                                    .equals(call.desc)) {
                        method.instructions.set(call, new MethodInsnNode(Opcodes.INVOKESTATIC,
                                GAMEPLAY_HOOKS, "generateUncarvedPumpkin",
                                "(Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;"
                                        + "Lnet/minecraft/block/state/IBlockState;I)Z", false));
                        patched++;
                    }
                }
            }
        }
        require(patched == (node.name.endsWith("/BlockStem") ? 3 : 1),
                "Unexpected pumpkin growth patch count " + patched);
        return write(node);
    }

    public static void patchSweetBerryHurtStatus(ClassNode node) {
        MethodNode attack = findMethod(node, "attackEntityFrom", "func_70097_a",
                "(Lnet/minecraft/util/DamageSource;F)Z");
        int packets = 0;
        for (AbstractInsnNode instruction : attack.instructions.toArray()) {
            if (!(instruction instanceof MethodInsnNode)) {
                continue;
            }
            MethodInsnNode call = (MethodInsnNode) instruction;
            if (("setEntityState".equals(call.name) || "func_72960_a".equals(call.name))
                    && "(Lnet/minecraft/entity/Entity;B)V".equals(call.desc)) {
                attack.instructions.insertBefore(call, list(
                        new VarInsnNode(Opcodes.ALOAD, 0),
                        new VarInsnNode(Opcodes.ALOAD, 1),
                        new MethodInsnNode(Opcodes.INVOKESTATIC, GAMEPLAY_HOOKS,
                                "sweetBerryHurtStatus",
                                "(BLnet/minecraft/entity/EntityLivingBase;"
                                        + "Lnet/minecraft/util/DamageSource;)B", false)));
                packets++;
            }
        }
        require(packets == 3, "Expected three living hurt-status packets, patched " + packets);
        MethodNode status = findMethodOptional(node, "handleStatusUpdate", "func_70103_a", "(B)V");
        if (status == null) {
            return;
        }
        int branches = 0;
        int sounds = 0;
        for (AbstractInsnNode instruction : status.instructions.toArray()) {
            if (instruction.getOpcode() == Opcodes.ICONST_2) {
                AbstractInsnNode previous = previousReal(instruction);
                if (previous instanceof VarInsnNode && previous.getOpcode() == Opcodes.ILOAD
                        && ((VarInsnNode) previous).var == 1) {
                    status.instructions.insert(previous, new MethodInsnNode(
                            Opcodes.INVOKESTATIC, GAMEPLAY_HOOKS,
                            "normalizeSweetBerryHurtStatus", "(B)B", false));
                    branches++;
                }
            }
            if (instruction instanceof MethodInsnNode) {
                MethodInsnNode call = (MethodInsnNode) instruction;
                if (("getHurtSound".equals(call.name) || "func_184601_bQ".equals(call.name))
                        && "(Lnet/minecraft/util/DamageSource;)Lnet/minecraft/util/SoundEvent;"
                                .equals(call.desc)) {
                    status.instructions.insertBefore(call, list(
                            new VarInsnNode(Opcodes.ILOAD, 1),
                            new MethodInsnNode(Opcodes.INVOKESTATIC, GAMEPLAY_HOOKS,
                                    "sweetBerryHurtSource",
                                    "(Lnet/minecraft/util/DamageSource;B)"
                                            + "Lnet/minecraft/util/DamageSource;", false)));
                    sounds++;
                }
            }
        }
        require(branches == 1 && sounds == 1,
                "Expected one berry hurt-status branch and sound, patched " + branches + "/" + sounds);
    }

    public static void patchJumpClimbing(ClassNode node) {
        MethodNode method = findMethod(node, "travel", "func_191986_a", "(FFF)V");
        String jumpingField = null;
        for (FieldNode field : node.fields) {
            if ("Z".equals(field.desc)
                    && ("isJumping".equals(field.name)
                            || "field_70703_bu".equals(field.name))) {
                jumpingField = field.name;
                break;
            }
        }
        require(jumpingField != null, "Missing EntityLivingBase jumping field");
        method.instructions.insertBefore(method.instructions.getFirst(), list(
                new VarInsnNode(Opcodes.ALOAD, 0),
                new VarInsnNode(Opcodes.FLOAD, 2),
                new MethodInsnNode(Opcodes.INVOKESTATIC, GAMEPLAY_HOOKS,
                        "waterSinkingVertical",
                        "(Lnet/minecraft/entity/EntityLivingBase;F)F", false),
                new VarInsnNode(Opcodes.FSTORE, 2)));
        int patched = 0;
        for (AbstractInsnNode instruction = method.instructions.getFirst();
                instruction != null; instruction = instruction.getNext()) {
            if (!(instruction instanceof FieldInsnNode)) {
                continue;
            }
            FieldInsnNode collision = (FieldInsnNode) instruction;
            if (collision.getOpcode() != Opcodes.GETFIELD
                    || !"Z".equals(collision.desc)
                    || !("collidedHorizontally".equals(collision.name)
                            || "field_70123_F".equals(collision.name))) {
                continue;
            }
            AbstractInsnNode branch = nextReal(collision);
            boolean alreadyJumping = false;
            if (branch instanceof JumpInsnNode && branch.getOpcode() == Opcodes.IFNE) {
                AbstractInsnNode load = nextReal(branch);
                AbstractInsnNode jumping = nextReal(load);
                AbstractInsnNode jumpBranch = nextReal(jumping);
                if (!(load instanceof VarInsnNode) || load.getOpcode() != Opcodes.ALOAD
                        || ((VarInsnNode) load).var != 0
                        || !(jumping instanceof FieldInsnNode) || jumping.getOpcode() != Opcodes.GETFIELD
                        || !node.name.equals(((FieldInsnNode) jumping).owner)
                        || !jumpingField.equals(((FieldInsnNode) jumping).name)
                        || !"Z".equals(((FieldInsnNode) jumping).desc)
                        || !(jumpBranch instanceof JumpInsnNode)
                        || jumpBranch.getOpcode() != Opcodes.IFEQ
                        || nextReal(((JumpInsnNode) branch).label) != nextReal(jumpBranch)) {
                    continue;
                }
                branch = jumpBranch;
                alreadyJumping = true;
            }
            if (!(branch instanceof JumpInsnNode) || branch.getOpcode() != Opcodes.IFEQ) {
                continue;
            }
            boolean followedByClimbable = false;
            int lookahead = 0;
            for (AbstractInsnNode i = branch.getNext();
                    i != null && lookahead++ < 8; i = i.getNext()) {
                if (i instanceof MethodInsnNode
                        && i.getOpcode() == Opcodes.INVOKEVIRTUAL
                        && ("isOnLadder".equals(((MethodInsnNode) i).name)
                                || "func_70617_f_".equals(((MethodInsnNode) i).name))
                        && "()Z".equals(((MethodInsnNode) i).desc)) {
                    AbstractInsnNode ladderBranch = nextReal(i);
                    followedByClimbable = !alreadyJumping
                            || (ladderBranch instanceof JumpInsnNode
                                    && ladderBranch.getOpcode() == Opcodes.IFEQ
                                    && ((JumpInsnNode) ladderBranch).label == ((JumpInsnNode) branch).label);
                    break;
                }
                if (i instanceof JumpInsnNode || i.getOpcode() == Opcodes.IRETURN) {
                    break;
                }
            }
            if (!followedByClimbable) {
                continue;
            }
            if (!alreadyJumping && !FFDCoreCompat.isFutureMcCorePresent()) {
                method.instructions.insert(collision, list(
                        new VarInsnNode(Opcodes.ALOAD, 0),
                        new FieldInsnNode(Opcodes.GETFIELD, node.name, jumpingField, "Z"),
                        new InsnNode(Opcodes.IOR)));
            }
            patched++;
        }
        require(patched == 1, "Expected one ladder jump condition, patched " + patched);
        for (AbstractInsnNode instruction = method.instructions.getFirst();
                instruction != null; instruction = instruction.getNext()) {
            if (instruction instanceof MethodInsnNode) {
                MethodInsnNode call = (MethodInsnNode) instruction;
                if (("isSneaking".equals(call.name) || "func_70093_af".equals(call.name))
                        && "()Z".equals(call.desc)) {
                    method.instructions.insert(call, list(new VarInsnNode(Opcodes.ALOAD, 0),
                            new MethodInsnNode(Opcodes.INVOKESTATIC, GAMEPLAY_HOOKS,
                                    "holdClimbingPosition", "(ZLnet/minecraft/entity/EntityLivingBase;)Z", false)));
                }
            }
        }
    }

    public static void patchConduitPowerBreathing(ClassNode node) {
        MethodNode method = findMethod(node, "onEntityUpdate", "func_70030_z", "()V");
        int patched = 0;
        for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null;
                instruction = instruction.getNext()) {
            if (!(instruction instanceof MethodInsnNode)) {
                continue;
            }
            MethodInsnNode call = (MethodInsnNode) instruction;
            if (call.getOpcode() != Opcodes.INVOKEVIRTUAL
                    || !("isPotionActive".equals(call.name)
                            || "func_70644_a".equals(call.name))
                    || !"(Lnet/minecraft/potion/Potion;)Z".equals(call.desc)) {
                continue;
            }
            AbstractInsnNode previous = previousReal(instruction);
            if (!(previous instanceof FieldInsnNode)
                    || previous.getOpcode() != Opcodes.GETSTATIC) {
                continue;
            }
            FieldInsnNode field = (FieldInsnNode) previous;
            if (!("WATER_BREATHING".equals(field.name)
                    || "field_76427_o".equals(field.name))) {
                continue;
            }
            method.instructions.insert(call, list(new VarInsnNode(Opcodes.ALOAD, 0),
                    new MethodInsnNode(Opcodes.INVOKESTATIC, GAMEPLAY_HOOKS, "hasWaterBreathingEffect",
                            "(ZLnet/minecraft/entity/EntityLivingBase;)Z", false)));
            patched++;
        }
        require(patched == 1,
                "Expected one conduit breathing branch, patched " + patched);
    }

    public static void patchAirRecovery(ClassNode node) {
        MethodNode method = findMethod(node, "onEntityUpdate", "func_70030_z", "()V");
        int submerged = 0;
        int recovery = 0;
        for (AbstractInsnNode instruction : method.instructions.toArray()) {
            if (instruction instanceof MethodInsnNode) {
                MethodInsnNode call = (MethodInsnNode) instruction;
                if (("isInsideOfMaterial".equals(call.name) || "func_70055_a".equals(call.name))
                        && "(Lnet/minecraft/block/material/Material;)Z".equals(call.desc)) {
                    AbstractInsnNode previous = previousReal(call);
                    if (previous instanceof FieldInsnNode
                            && ("WATER".equals(((FieldInsnNode) previous).name)
                                    || "field_151586_h".equals(((FieldInsnNode) previous).name))) {
                        method.instructions.insert(call, list(new VarInsnNode(Opcodes.ALOAD, 0),
                                new MethodInsnNode(Opcodes.INVOKESTATIC, GAMEPLAY_HOOKS,
                                        "updateBreathingInWater", "(ZLnet/minecraft/entity/EntityLivingBase;)Z", false)));
                        submerged++;
                    }
                }
            }
            if (instruction instanceof IntInsnNode && ((IntInsnNode) instruction).operand == 300) {
                method.instructions.insert(instruction, list(new VarInsnNode(Opcodes.ALOAD, 0),
                        new MethodInsnNode(Opcodes.INVOKESTATIC, GAMEPLAY_HOOKS,
                                "recoverAirSupply", "(ILnet/minecraft/entity/EntityLivingBase;)I", false)));
                recovery++;
            }
        }
        require(submerged == 1 && recovery == 1,
                "Expected one submerged check and air recovery, patched " + submerged + "/" + recovery);
        LOGGER.info("Patched bubble-column breathing and player air recovery");
    }

    public static void patchDolphinsGraceWaterDrag(ClassNode node) {
        MethodNode method = findMethod(node, "travel", "func_191986_a", "(FFF)V");
        int dragLocal = -1;
        MethodInsnNode waterMoveRelative = null;
        for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null;
                instruction = instruction.getNext()) {
            if (!(instruction instanceof MethodInsnNode)) {
                continue;
            }
            MethodInsnNode call = (MethodInsnNode) instruction;
            if (call.getOpcode() == Opcodes.INVOKEVIRTUAL
                    && node.name.equals(call.owner)
                    && ("getWaterSlowDown".equals(call.name)
                            || "func_189749_co".equals(call.name))
                    && "()F".equals(call.desc)) {
                AbstractInsnNode store = nextReal(call);
                require(store instanceof VarInsnNode && store.getOpcode() == Opcodes.FSTORE,
                        "Missing water drag local");
                dragLocal = ((VarInsnNode) store).var;
                continue;
            }
            if (dragLocal >= 0 && call.getOpcode() == Opcodes.INVOKEVIRTUAL
                    && node.name.equals(call.owner)
                    && ("moveRelative".equals(call.name)
                            || "func_191958_b".equals(call.name))
                    && "(FFFF)V".equals(call.desc)) {
                waterMoveRelative = call;
                break;
            }
        }
        require(dragLocal >= 0 && waterMoveRelative != null,
                "Missing water movement drag branch");
        AbstractInsnNode receiver = waterMoveRelative;
        for (int i = 0; i < 5; i++) {
            receiver = previousReal(receiver);
        }
        require(receiver instanceof VarInsnNode && receiver.getOpcode() == Opcodes.ALOAD
                        && ((VarInsnNode) receiver).var == 0,
                "Unexpected water moveRelative receiver");
        method.instructions.insertBefore(receiver, list(
                new VarInsnNode(Opcodes.ALOAD, 0),
                new VarInsnNode(Opcodes.FLOAD, dragLocal),
                new MethodInsnNode(Opcodes.INVOKESTATIC, GAMEPLAY_HOOKS,
                        "dolphinsGraceWaterDrag",
                        "(Lnet/minecraft/entity/EntityLivingBase;F)F", false),
                new VarInsnNode(Opcodes.FSTORE, dragLocal)));
    }

    public static byte[] transformEntityPlayer(byte[] basicClass) {
        ClassNode node = read(basicClass);
        transformPlayerSleep(node);
        MethodNode canEat = findMethod(node, "canEat", "func_71043_e", "(Z)Z");
        int foodReturns = 0;
        for (AbstractInsnNode instruction : canEat.instructions.toArray()) {
            if (instruction.getOpcode() == Opcodes.IRETURN) {
                canEat.instructions.insertBefore(instruction, list(
                        new VarInsnNode(Opcodes.ALOAD, 0),
                        new MethodInsnNode(Opcodes.INVOKESTATIC, GAMEPLAY_HOOKS,
                                "canEatFood", "(ZLnet/minecraft/entity/player/EntityPlayer;)Z", false)));
                foodReturns++;
            }
        }
        require(foodReturns > 0, "Missing player food eligibility return");
        MethodNode updateSize = findMethod(node, "updateSize", "func_184808_cD", "()V");
        int crouchHeightsPatched = 0;
        for (AbstractInsnNode instruction : updateSize.instructions.toArray()) {
            if (instruction instanceof LdcInsnNode
                    && Float.valueOf(1.65F).equals(((LdcInsnNode) instruction).cst)) {
                updateSize.instructions.insert(instruction, new MethodInsnNode(Opcodes.INVOKESTATIC,
                        GAMEPLAY_HOOKS, "crouchingHeight", "(F)F", false));
                crouchHeightsPatched++;
            }
        }
        require(crouchHeightsPatched == 1,
                "Expected one player crouching height, patched " + crouchHeightsPatched);
        int crouchPoseCallsPatched = 0;
        for (AbstractInsnNode instruction : updateSize.instructions.toArray()) {
            if (!(instruction instanceof MethodInsnNode)) {
                continue;
            }
            MethodInsnNode call = (MethodInsnNode) instruction;
            if (call.getOpcode() == Opcodes.INVOKEVIRTUAL && node.name.equals(call.owner)
                    && ("isSneaking".equals(call.name) || "func_70093_af".equals(call.name))
                    && "()Z".equals(call.desc)) {
                updateSize.instructions.insert(call, new VarInsnNode(Opcodes.ALOAD, 0));
                updateSize.instructions.insert(call.getNext(), new MethodInsnNode(Opcodes.INVOKESTATIC,
                        GAMEPLAY_HOOKS, "shouldUseCrouchingPose",
                        "(ZLnet/minecraft/entity/player/EntityPlayer;)Z", false));
                crouchPoseCallsPatched++;
            }
        }
        require(crouchPoseCallsPatched == 1,
                "Expected one player crouching-pose check, patched " + crouchPoseCallsPatched);
        updateSize.instructions.insertBefore(updateSize.instructions.getFirst(), list(
                new VarInsnNode(Opcodes.ALOAD, 0),
                new MethodInsnNode(Opcodes.INVOKESTATIC, GAMEPLAY_HOOKS,
                        "updateSwimmingState",
                        "(Lnet/minecraft/entity/player/EntityPlayer;)V", false)));

        int sizePatched = 0;
        for (AbstractInsnNode instruction = updateSize.instructions.getFirst(); instruction != null;
                instruction = instruction.getNext()) {
            if (!(instruction instanceof MethodInsnNode)) {
                continue;
            }
            MethodInsnNode call = (MethodInsnNode) instruction;
            if (call.getOpcode() != Opcodes.INVOKEVIRTUAL
                    || !node.name.equals(call.owner)
                    || !("isElytraFlying".equals(call.name)
                            || "func_184613_cA".equals(call.name))
                    || !"()Z".equals(call.desc)) {
                continue;
            }
            updateSize.instructions.insert(instruction, list(
                    new VarInsnNode(Opcodes.ALOAD, 0),
                    new MethodInsnNode(Opcodes.INVOKESTATIC, GAMEPLAY_HOOKS,
                            "useSwimmingSize",
                            "(Lnet/minecraft/entity/player/EntityPlayer;)Z", false),
                    new InsnNode(Opcodes.IOR)));
            sizePatched++;
        }
        require(sizePatched == 1,
                "Expected one player swimming-size branch, patched " + sizePatched);

        MethodNode eyeHeight = findMethod(node, "getEyeHeight", "func_70047_e", "()F");
        int eyeHeightPatched = 0;
        for (AbstractInsnNode instruction : eyeHeight.instructions.toArray()) {
            if (instruction.getOpcode() == Opcodes.FRETURN) {
                eyeHeight.instructions.insertBefore(instruction, list(
                        new VarInsnNode(Opcodes.ALOAD, 0),
                        new MethodInsnNode(Opcodes.INVOKESTATIC, GAMEPLAY_HOOKS,
                                "playerEyeHeight",
                                "(FLnet/minecraft/entity/player/EntityPlayer;)F", false)));
                eyeHeightPatched++;
            }
        }
        require(eyeHeightPatched > 0, "Missing player eye-height return");

        MethodNode travel = findMethod(node, "travel", "func_191986_a", "(FFF)V");
        LabelNode vanillaTravel = new LabelNode();
        travel.instructions.insertBefore(travel.instructions.getFirst(), list(
                new VarInsnNode(Opcodes.ALOAD, 0),
                new VarInsnNode(Opcodes.FLOAD, 1),
                new VarInsnNode(Opcodes.FLOAD, 2),
                new VarInsnNode(Opcodes.FLOAD, 3),
                new MethodInsnNode(Opcodes.INVOKESTATIC, GAMEPLAY_HOOKS,
                        "handleSwimmingTravel",
                        "(Lnet/minecraft/entity/player/EntityPlayer;FFF)Z", false),
                new JumpInsnNode(Opcodes.IFEQ, vanillaTravel),
                new InsnNode(Opcodes.RETURN),
                vanillaTravel,
                new FrameNode(Opcodes.F_SAME, 0, null, 0, null)));
        MethodNode hurtSound = findMethod(node, "getHurtSound", "func_184601_bQ",
                "(Lnet/minecraft/util/DamageSource;)Lnet/minecraft/util/SoundEvent;");
        for (AbstractInsnNode instruction : hurtSound.instructions.toArray()) {
            if (instruction.getOpcode() == Opcodes.ARETURN) {
                hurtSound.instructions.insertBefore(instruction, list(
                        new VarInsnNode(Opcodes.ALOAD, 1),
                        new MethodInsnNode(Opcodes.INVOKESTATIC, GAMEPLAY_HOOKS,
                                "playerHurtSound",
                                "(Lnet/minecraft/util/SoundEvent;Lnet/minecraft/util/DamageSource;)"
                                        + "Lnet/minecraft/util/SoundEvent;", false)));
            }
        }
        MethodNode swimSound = findMethod(node, "getSwimSound", "func_184184_Z",
                "()Lnet/minecraft/util/SoundEvent;");
        for (AbstractInsnNode instruction : swimSound.instructions.toArray()) {
            if (instruction.getOpcode() == Opcodes.ARETURN) {
                swimSound.instructions.insertBefore(instruction, list(
                        new MethodInsnNode(Opcodes.INVOKESTATIC, GAMEPLAY_HOOKS,
                                "playerSwimSound",
                                "(Lnet/minecraft/util/SoundEvent;)Lnet/minecraft/util/SoundEvent;", false)));
            }
        }
        MethodNode splashSound = findMethod(node, "getSplashSound", "func_184181_aa",
                "()Lnet/minecraft/util/SoundEvent;");
        for (AbstractInsnNode instruction : splashSound.instructions.toArray()) {
            if (instruction.getOpcode() == Opcodes.ARETURN) {
                splashSound.instructions.insertBefore(instruction, list(
                        new VarInsnNode(Opcodes.ALOAD, 0),
                        new MethodInsnNode(Opcodes.INVOKESTATIC, GAMEPLAY_HOOKS,
                                "playerSplashSound",
                                "(Lnet/minecraft/util/SoundEvent;Lnet/minecraft/entity/player/EntityPlayer;)"
                                        + "Lnet/minecraft/util/SoundEvent;", false)));
            }
        }
        LOGGER.info("Patched player swimming state, size, travel and water sounds");
        return write(node);
    }

    public static void transformPlayerSleep(ClassNode node) {
        MethodNode sleep = findMethod(node, "trySleep", "func_180469_a",
                "(Lnet/minecraft/util/math/BlockPos;)Lnet/minecraft/entity/player/EntityPlayer$SleepResult;");
        String hooks = "xy177/farmersfuturedelight/core/FFDBedHooks";
        int events = 0;
        int ranges = 0;
        int bounds = 0;
        int monsters = 0;
        int results = 0;
        for (AbstractInsnNode instruction : sleep.instructions.toArray()) {
            if (instruction instanceof LdcInsnNode && Float.valueOf(0.6875F).equals(((LdcInsnNode) instruction).cst)) {
                sleep.instructions.insert(instruction, list(new VarInsnNode(Opcodes.ALOAD, 0),
                        new VarInsnNode(Opcodes.ALOAD, 1),
                        new MethodInsnNode(Opcodes.INVOKESTATIC, hooks, "sleepHeight",
                                "(FLnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/util/math/BlockPos;)F", false)));
            }
            if (instruction.getOpcode() == Opcodes.ARETURN) {
                sleep.instructions.insertBefore(instruction, list(new VarInsnNode(Opcodes.ALOAD, 0),
                        new MethodInsnNode(Opcodes.INVOKESTATIC,
                                "xy177/farmersfuturedelight/common/FFDPhantomSpawner", "onSleepResult",
                                "(Lnet/minecraft/entity/player/EntityPlayer$SleepResult;"
                                        + "Lnet/minecraft/entity/player/EntityPlayer;)"
                                        + "Lnet/minecraft/entity/player/EntityPlayer$SleepResult;",
                                false)));
                results++;
                continue;
            }
            if (!(instruction instanceof MethodInsnNode)) {
                continue;
            }
            MethodInsnNode call = (MethodInsnNode) instruction;
            if ("net/minecraftforge/event/ForgeEventFactory".equals(call.owner)
                    && "onPlayerSleepInBed".equals(call.name)) {
                sleep.instructions.insert(call, list(new VarInsnNode(Opcodes.ALOAD, 0),
                        new VarInsnNode(Opcodes.ALOAD, 1),
                        new MethodInsnNode(Opcodes.INVOKESTATIC, hooks, "prepareSleep",
                                "(Lnet/minecraft/entity/player/EntityPlayer$SleepResult;"
                                        + "Lnet/minecraft/entity/player/EntityPlayer;"
                                        + "Lnet/minecraft/util/math/BlockPos;)"
                                        + "Lnet/minecraft/entity/player/EntityPlayer$SleepResult;", false)));
                events++;
            } else if (node.name.equals(call.owner)
                    && "(Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/util/EnumFacing;)Z".equals(call.desc)) {
                sleep.instructions.insert(call, list(new VarInsnNode(Opcodes.ALOAD, 0),
                        new VarInsnNode(Opcodes.ALOAD, 1),
                        new MethodInsnNode(Opcodes.INVOKESTATIC, hooks, "bedInRange",
                                "(ZLnet/minecraft/entity/player/EntityPlayer;"
                                        + "Lnet/minecraft/util/math/BlockPos;)Z",
                                false)));
                ranges++;
            } else if ("net/minecraft/util/math/AxisAlignedBB".equals(call.owner)
                    && "<init>".equals(call.name) && "(DDDDDD)V".equals(call.desc)) {
                sleep.instructions.insert(call, list(new VarInsnNode(Opcodes.ALOAD, 0),
                        new VarInsnNode(Opcodes.ALOAD, 1),
                        new MethodInsnNode(Opcodes.INVOKESTATIC, hooks, "monsterBounds",
                                "(Lnet/minecraft/util/math/AxisAlignedBB;Lnet/minecraft/entity/player/EntityPlayer;"
                                        + "Lnet/minecraft/util/math/BlockPos;)Lnet/minecraft/util/math/AxisAlignedBB;",
                                false)));
                bounds++;
            } else if ("java/util/List".equals(call.owner) && "isEmpty".equals(call.name)
                    && "()Z".equals(call.desc)) {
                sleep.instructions.insert(call, list(new VarInsnNode(Opcodes.ALOAD, 0),
                        new VarInsnNode(Opcodes.ALOAD, 1),
                        new MethodInsnNode(Opcodes.INVOKESTATIC, hooks, "noMonsters",
                                "(ZLnet/minecraft/entity/player/EntityPlayer;"
                                        + "Lnet/minecraft/util/math/BlockPos;)Z", false)));
                monsters++;
            }
        }
        require(events == 1 && ranges == 1 && bounds == 1 && monsters == 1 && results > 0,
                "Unexpected player bed hooks " + events + "/" + ranges + "/" + bounds + "/" + monsters
                        + "/" + results);
        MethodNode wake = findMethod(node, "wakeUpPlayer", "func_70999_a", "(ZZZ)V");
        for (AbstractInsnNode instruction : wake.instructions.toArray()) {
            if (instruction instanceof MethodInsnNode) {
                MethodInsnNode call = (MethodInsnNode) instruction;
                if (node.name.equals(call.owner) && "(Lnet/minecraft/util/math/BlockPos;Z)V".equals(call.desc)
                        && ("setSpawnPoint".equals(call.name) || "func_180473_a".equals(call.name))) {
                    wake.instructions.set(call, new MethodInsnNode(Opcodes.INVOKESTATIC, hooks, "setSleepingSpawn",
                            "(Lnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/util/math/BlockPos;Z)V", false));
                }
            } else if (instruction.getOpcode() == Opcodes.RETURN) {
                wake.instructions.insertBefore(instruction, list(new VarInsnNode(Opcodes.ALOAD, 0),
                        new MethodInsnNode(Opcodes.INVOKESTATIC, hooks, "finishWake",
                                "(Lnet/minecraft/entity/player/EntityPlayer;)V", false)));
            }
        }
    }

    public static byte[] transformNoteBlock(byte[] basicClass) {
        ClassNode node = read(basicClass);
        String hooks = "xy177/farmersfuturedelight/core/FFDNoteBlockHooks";
        MethodNode received = findMethod(node, "eventReceived", "func_189539_a",
                "(Lnet/minecraft/block/state/IBlockState;Lnet/minecraft/world/World;"
                        + "Lnet/minecraft/util/math/BlockPos;II)Z");
        LabelNode normal = new LabelNode();
        received.instructions.insert(list(new VarInsnNode(Opcodes.ALOAD, 1), new VarInsnNode(Opcodes.ALOAD, 2),
                new VarInsnNode(Opcodes.ALOAD, 3), new VarInsnNode(Opcodes.ILOAD, 4), new VarInsnNode(Opcodes.ILOAD, 5),
                new MethodInsnNode(Opcodes.INVOKESTATIC, hooks, "playHead",
                        "(Lnet/minecraft/block/state/IBlockState;Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;II)I", false),
                new InsnNode(Opcodes.DUP), new JumpInsnNode(Opcodes.IFLT, normal), new InsnNode(Opcodes.IRETURN),
                normal, new FrameNode(Opcodes.F_SAME1, 0, null, 1, new Object[] {Opcodes.INTEGER}), new InsnNode(Opcodes.POP)));
        MethodNode activate = findMethod(node, "onBlockActivated", "func_180639_a",
                "(Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/state/IBlockState;"
                        + "Lnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/util/EnumHand;Lnet/minecraft/util/EnumFacing;FFF)Z");
        LabelNode tune = new LabelNode();
        activate.instructions.insert(list(new VarInsnNode(Opcodes.ALOAD, 4), new VarInsnNode(Opcodes.ALOAD, 5),
                new VarInsnNode(Opcodes.ALOAD, 6), new MethodInsnNode(Opcodes.INVOKESTATIC, hooks, "placeHead",
                        "(Lnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/util/EnumHand;Lnet/minecraft/util/EnumFacing;)Z", false),
                new JumpInsnNode(Opcodes.IFEQ, tune), new InsnNode(Opcodes.ICONST_0), new InsnNode(Opcodes.IRETURN),
                tune, new FrameNode(Opcodes.F_SAME, 0, null, 0, null)));
        int patched = 0;
        for (AbstractInsnNode instruction : received.instructions.toArray()) {
            if (!(instruction instanceof MethodInsnNode)) {
                continue;
            }
            MethodInsnNode call = (MethodInsnNode) instruction;
            if (node.name.equals(call.owner) && "(I)Lnet/minecraft/util/SoundEvent;".equals(call.desc)) {
                received.instructions.insert(call, list(new VarInsnNode(Opcodes.ALOAD, 2),
                        new VarInsnNode(Opcodes.ALOAD, 3), new VarInsnNode(Opcodes.ILOAD, 4),
                        new MethodInsnNode(Opcodes.INVOKESTATIC,
                                hooks, "instrument",
                                "(Lnet/minecraft/util/SoundEvent;Lnet/minecraft/world/World;"
                                        + "Lnet/minecraft/util/math/BlockPos;I)Lnet/minecraft/util/SoundEvent;",
                                false)));
                patched++;
            }
        }
        require(patched == 1, "Unexpected note block instrument calls " + patched);
        LOGGER.info("Patched modern note block instruments preserving Forge play events");
        return write(node);
    }

    public static byte[] transformNoteTile(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode trigger = findMethod(node, "triggerNote", "func_175108_a",
                "(Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;)V");
        for (AbstractInsnNode instruction : trigger.instructions.toArray()) {
            if (!(instruction instanceof MethodInsnNode)) continue;
            MethodInsnNode call = (MethodInsnNode) instruction;
            if ("net/minecraft/block/state/IBlockState".equals(call.owner)
                    && "()Lnet/minecraft/block/material/Material;".equals(call.desc)) {
                trigger.instructions.set(call, new MethodInsnNode(Opcodes.INVOKESTATIC,
                        "xy177/farmersfuturedelight/core/FFDNoteBlockHooks", "topMaterial",
                        "(Lnet/minecraft/block/state/IBlockState;)Lnet/minecraft/block/material/Material;", false));
                return write(node);
            }
        }
        return basicClass;
    }

    public static byte[] transformFireworkRocket(byte[] basicClass) {
        ClassNode node = new ClassNode(Opcodes.ASM5);
        new ClassReader(basicClass).accept(node, ClassReader.EXPAND_FRAMES);
        MethodNode clinit = findMethod(node, "<clinit>", "<clinit>", "()V");
        insertBeforeReturns(clinit, list(new MethodInsnNode(Opcodes.INVOKESTATIC,
                FIREWORK_HOOKS, "initialize", "()V", false)));
        MethodNode init = findMethod(node, "entityInit", "func_70088_a", "()V");
        insertBeforeReturns(init, list(new VarInsnNode(Opcodes.ALOAD, 0),
                new MethodInsnNode(Opcodes.INVOKESTATIC, FIREWORK_HOOKS, "register",
                        "(Lnet/minecraft/entity/item/EntityFireworkRocket;)V", false)));
        MethodNode itemInit = findMethod(node, "<init>", "<init>",
                "(Lnet/minecraft/world/World;DDDLnet/minecraft/item/ItemStack;)V");
        insertBeforeReturns(itemInit, list(new VarInsnNode(Opcodes.ALOAD, 0),
                new VarInsnNode(Opcodes.ALOAD, 8),
                new MethodInsnNode(Opcodes.INVOKESTATIC, GAMEPLAY_HOOKS,
                        "captureProjectileCanDestroy",
                        "(Lnet/minecraft/entity/Entity;Lnet/minecraft/item/ItemStack;)V", false)));
        MethodNode shooterInit = findMethod(node, "<init>", "<init>",
                "(Lnet/minecraft/world/World;Lnet/minecraft/item/ItemStack;"
                        + "Lnet/minecraft/entity/EntityLivingBase;)V");
        insertBeforeReturns(shooterInit, list(new VarInsnNode(Opcodes.ALOAD, 0),
                new VarInsnNode(Opcodes.ALOAD, 3),
                new MethodInsnNode(Opcodes.INVOKESTATIC, FIREWORK_HOOKS, "setShooter",
                        "(Lnet/minecraft/entity/item/EntityFireworkRocket;"
                                + "Lnet/minecraft/entity/EntityLivingBase;)V", false)));
        String[] mcpNames = {"writeEntityToNBT", "readEntityFromNBT"};
        String[] srgNames = {"func_70014_b", "func_70037_a"};
        for (int index = 0; index < mcpNames.length; index++) {
            MethodNode data = findMethod(node, mcpNames[index], srgNames[index],
                    "(Lnet/minecraft/nbt/NBTTagCompound;)V");
            for (AbstractInsnNode instruction : data.instructions.toArray()) {
                if (instruction instanceof FrameNode) {
                    FrameNode frame = (FrameNode) instruction;
                    frame.local = frame.local == null ? new ObjectArrayList<>()
                            : new ObjectArrayList<>(frame.local);
                    for (int slot = frame.local.size(); slot < 2; slot++) {
                        frame.local.add(Opcodes.TOP);
                    }
                    frame.local.set(0, node.name);
                    frame.local.set(1, "net/minecraft/nbt/NBTTagCompound");
                }
            }
            insertBeforeReturns(data, list(new VarInsnNode(Opcodes.ALOAD, 0),
                    new VarInsnNode(Opcodes.ALOAD, 1),
                    new MethodInsnNode(Opcodes.INVOKESTATIC, FIREWORK_HOOKS,
                            index == 0 ? "write" : "read",
                            "(Lnet/minecraft/entity/item/EntityFireworkRocket;"
                                    + "Lnet/minecraft/nbt/NBTTagCompound;)V", false)));
        }
        MethodNode update = findMethod(node, "onUpdate", "func_70071_h_", "()V");
        int movement = 0;
        for (AbstractInsnNode instruction : update.instructions.toArray()) {
            if (instruction instanceof MethodInsnNode) {
                MethodInsnNode call = (MethodInsnNode) instruction;
                if (("move".equals(call.name) || "func_70091_d".equals(call.name))
                        && "(Lnet/minecraft/entity/MoverType;DDD)V".equals(call.desc)) {
                    update.instructions.insertBefore(call, list(new VarInsnNode(Opcodes.ALOAD, 0),
                            new MethodInsnNode(Opcodes.INVOKESTATIC, FIREWORK_HOOKS, "onFlightMove",
                                    "(Lnet/minecraft/entity/item/EntityFireworkRocket;)V", false)));
                    movement++;
                }
            }
        }
        require(movement == 1, "Expected one firework flight movement, patched " + movement);
        MethodInsnNode attachedPositionCall = null;
        for (AbstractInsnNode instruction : update.instructions.toArray()) {
            if (instruction instanceof MethodInsnNode) {
                MethodInsnNode call = (MethodInsnNode) instruction;
                if (("net/minecraft/entity/Entity".equals(call.owner) || node.name.equals(call.owner))
                        && ("setPosition".equals(call.name) || "func_70107_b".equals(call.name)
                                || "a".equals(call.name))
                        && "(DDD)V".equals(call.desc)) {
                    require(attachedPositionCall == null,
                            "Multiple attached firework position updates");
                    attachedPositionCall = call;
                }
            }
        }
        require(attachedPositionCall != null, "Missing attached firework position update");
        int attachedVelocity = 0;
        for (AbstractInsnNode instruction = attachedPositionCall.getNext(); instruction != null;
                instruction = instruction.getNext()) {
            if (!(instruction instanceof FieldInsnNode)) {
                continue;
            }
            FieldInsnNode field = (FieldInsnNode) instruction;
            if (instruction.getOpcode() == Opcodes.PUTFIELD && "D".equals(field.desc)
                    && ("net/minecraft/entity/Entity".equals(field.owner)
                            || node.name.equals(field.owner))
                    && ("motionZ".equals(field.name) || "field_70179_y".equals(field.name)
                            || "c".equals(field.name))) {
                update.instructions.insert(field, list(new VarInsnNode(Opcodes.ALOAD, 0),
                        new MethodInsnNode(Opcodes.INVOKESTATIC, FIREWORK_HOOKS,
                                "onAttachedFlight",
                                "(Lnet/minecraft/entity/item/EntityFireworkRocket;)V", false)));
                attachedVelocity++;
                break;
            }
        }
        require(attachedVelocity == 1,
                "Expected attached firework velocity update, patched " + attachedVelocity);
        int ageRead = 0;
        for (AbstractInsnNode instruction : update.instructions.toArray()) {
            if (!(instruction instanceof FieldInsnNode)) {
                continue;
            }
            FieldInsnNode field = (FieldInsnNode) instruction;
            if (instruction.getOpcode() == Opcodes.GETFIELD && "I".equals(field.desc)
                    && node.name.equals(field.owner)
                    && ("fireworkAge".equals(field.name) || "field_92056_a".equals(field.name)
                            || "c".equals(field.name))) {
                LabelNode continueUpdate = new LabelNode();
                update.instructions.insertBefore(instruction, list(new VarInsnNode(Opcodes.ALOAD, 0),
                        new MethodInsnNode(Opcodes.INVOKESTATIC, FIREWORK_HOOKS,
                                "finishFlightMove",
                                "(Lnet/minecraft/entity/item/EntityFireworkRocket;)Z", false),
                        new JumpInsnNode(Opcodes.IFEQ, continueUpdate), new InsnNode(Opcodes.RETURN),
                        continueUpdate,
                        new FrameNode(Opcodes.F_SAME, 0, null, 0, null)));
                ageRead++;
                break;
            }
        }
        require(ageRead == 1, "Expected firework age read after movement, patched " + ageRead);
        int horizontal = 0;
        int vertical = 0;
        for (AbstractInsnNode instruction : update.instructions.toArray()) {
            if (!(instruction instanceof LdcInsnNode)) {
                continue;
            }
            Object constant = ((LdcInsnNode) instruction).cst;
            String hook;
            if (Double.valueOf(1.15D).equals(constant)) {
                hook = "horizontalAcceleration";
                horizontal++;
            } else if (Double.valueOf(0.04D).equals(constant)) {
                hook = "verticalAcceleration";
                vertical++;
            } else {
                continue;
            }
            update.instructions.insert(instruction, list(new VarInsnNode(Opcodes.ALOAD, 0),
                    new MethodInsnNode(Opcodes.INVOKESTATIC, FIREWORK_HOOKS, hook,
                            "(DLnet/minecraft/entity/item/EntityFireworkRocket;)D", false)));
        }
        require(horizontal == 2 && vertical == 1,
                "Unexpected firework acceleration constants " + horizontal + "/" + vertical);
        LOGGER.info("Patched directional firework motion, collision, synchronization and persistence");
        return writeWithFrames(node);
    }

    public static byte[] transformSpongePlacement(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode added = findMethod(node, "onBlockAdded", "func_176213_c",
                "(Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;"
                        + "Lnet/minecraft/block/state/IBlockState;)V");
        LabelNode absorb = new LabelNode();
        added.instructions.insert(list(
                new VarInsnNode(Opcodes.ALOAD, 1),
                new VarInsnNode(Opcodes.ALOAD, 2),
                new VarInsnNode(Opcodes.ALOAD, 3),
                new MethodInsnNode(Opcodes.INVOKESTATIC, GAMEPLAY_HOOKS,
                        "dryPlacedSponge", "(Lnet/minecraft/world/World;"
                                + "Lnet/minecraft/util/math/BlockPos;"
                                + "Lnet/minecraft/block/state/IBlockState;)Z", false),
                new JumpInsnNode(Opcodes.IFEQ, absorb),
                new InsnNode(Opcodes.RETURN), absorb,
                new FrameNode(Opcodes.F_SAME, 0, null, 0, null)));
        LOGGER.info("Patched wet sponge drying in evaporating dimensions");
        return write(node);
    }

    public static byte[] transformStructureBannerItem(byte[] basicClass) {
        ClassNode node = new ClassNode(Opcodes.ASM5);
        new ClassReader(basicClass).accept(node, ClassReader.EXPAND_FRAMES);
        String hooks = "xy177/farmersfuturedelight/common/worldgen/FFDStructureBanners";
        String stack = "Lnet/minecraft/item/ItemStack;";
        String rarity = "Lnet/minecraft/item/EnumRarity;";
        MethodNode name = findMethod(node, "getItemStackDisplayName", "func_77653_i", "(" + stack + ")Ljava/lang/String;");
        normalizeFrameLocals(node, name, "net/minecraft/item/ItemStack");
        for (AbstractInsnNode instruction : name.instructions.toArray()) {
            if (instruction.getOpcode() == Opcodes.ARETURN) name.instructions.insertBefore(instruction, list(
                    new VarInsnNode(Opcodes.ALOAD, 1), new MethodInsnNode(Opcodes.INVOKESTATIC, hooks,
                            "itemName", "(Ljava/lang/String;" + stack + ")Ljava/lang/String;", false)));
        }
        String rarityName = name.name.startsWith("func_") ? "func_77613_e" : "getRarity";
        MethodNode existing = findMethodOptional(node, "getRarity", "func_77613_e", "(" + stack + ")" + rarity);
        if (existing == null) {
            existing = new MethodNode(Opcodes.ACC_PUBLIC, rarityName, "(" + stack + ")" + rarity, null, null);
            existing.instructions.add(list(new VarInsnNode(Opcodes.ALOAD, 0), new VarInsnNode(Opcodes.ALOAD, 1),
                    new MethodInsnNode(Opcodes.INVOKESPECIAL, node.superName, rarityName, "(" + stack + ")" + rarity, false),
                    new InsnNode(Opcodes.ARETURN)));
            node.methods.add(existing);
        }
        for (AbstractInsnNode instruction : existing.instructions.toArray()) {
            if (instruction.getOpcode() == Opcodes.ARETURN) existing.instructions.insertBefore(instruction, list(
                    new VarInsnNode(Opcodes.ALOAD, 1), new MethodInsnNode(Opcodes.INVOKESTATIC, hooks,
                            "rarity", "(" + rarity + stack + ")" + rarity, false)));
        }
        normalizeFrameLocals(node, existing, "net/minecraft/item/ItemStack");
        return write(node);
    }

    public static byte[] transformStructureBannerTile(byte[] basicClass) {
        ClassNode node = new ClassNode(Opcodes.ASM5);
        new ClassReader(basicClass).accept(node, ClassReader.EXPAND_FRAMES);
        String hooks = "xy177/farmersfuturedelight/common/worldgen/FFDStructureBanners";
        String banner = "Lnet/minecraft/tileentity/TileEntityBanner;";
        String stack = "Lnet/minecraft/item/ItemStack;";
        String component = "Lnet/minecraft/util/text/ITextComponent;";
        MethodNode display = findMethod(node, "getDisplayName", "func_145748_c_", "()" + component);
        normalizeFrameLocals(node, display);
        for (AbstractInsnNode instruction : display.instructions.toArray()) {
            if (instruction.getOpcode() == Opcodes.ARETURN) display.instructions.insertBefore(instruction, list(
                    new VarInsnNode(Opcodes.ALOAD, 0), new MethodInsnNode(Opcodes.INVOKESTATIC, hooks,
                            "blockName", "(" + component + banner + ")" + component, false)));
        }
        MethodNode item = findMethod(node, "getItem", "func_190615_l", "()" + stack);
        normalizeFrameLocals(node, item);
        for (AbstractInsnNode instruction : item.instructions.toArray()) {
            if (instruction.getOpcode() == Opcodes.ARETURN) item.instructions.insertBefore(instruction, list(
                    new VarInsnNode(Opcodes.ALOAD, 0), new MethodInsnNode(Opcodes.INVOKESTATIC, hooks,
                            "dropped", "(" + stack + banner + ")" + stack, false)));
        }
        MethodNode placed = findMethod(node, "setItemValues", "func_175112_a", "(" + stack + "Z)V");
        normalizeFrameLocals(node, placed, "net/minecraft/item/ItemStack", Opcodes.INTEGER);
        for (AbstractInsnNode instruction : placed.instructions.toArray()) {
            if (instruction.getOpcode() == Opcodes.RETURN) placed.instructions.insertBefore(instruction, list(
                    new VarInsnNode(Opcodes.ALOAD, 0), new VarInsnNode(Opcodes.ALOAD, 1),
                    new MethodInsnNode(Opcodes.INVOKESTATIC, hooks, "placed", "(" + banner + stack + ")V", false)));
        }
        return write(node);
    }

    public static void normalizeFrameLocals(ClassNode node, MethodNode method, Object... arguments) {
        for (AbstractInsnNode instruction : method.instructions.toArray()) {
            if (!(instruction instanceof FrameNode)) continue;
            FrameNode frame = (FrameNode) instruction;
            frame.local = frame.local == null ? new ObjectArrayList<>()
                    : new ObjectArrayList<>(frame.local);
            for (int slot = frame.local.size(); slot < arguments.length + 1; slot++) frame.local.add(Opcodes.TOP);
            frame.local.set(0, node.name);
            for (int index = 0; index < arguments.length; index++) frame.local.set(index + 1, arguments[index]);
        }
    }

    public static byte[] transformMapDecorationData(byte[] basicClass) {
        ClassNode node = read(basicClass);
        String access = "xy177/farmersfuturedelight/common/item/FFDMapDecorationData";
        String hooks = "xy177/farmersfuturedelight/common/item/FFDMapDecorations";
        String compound = "Lnet/minecraft/nbt/NBTTagCompound;";
        node.interfaces.add(access);
        addMapDataField(node, "ffd$decorations", "Decorations", compound);
        addMapDataField(node, "ffd$banners", "Banners", "Lxy177/farmersfuturedelight/common/item/FFDMapBanners;");
        MethodNode readData = findMethod(node, "readFromNBT", "func_76184_a", "(" + compound + ")V");
        for (AbstractInsnNode instruction : readData.instructions.toArray()) {
            if (instruction.getOpcode() == Opcodes.RETURN) readData.instructions.insertBefore(instruction, list(
                    new VarInsnNode(Opcodes.ALOAD, 0), new VarInsnNode(Opcodes.ALOAD, 1),
                    new MethodInsnNode(Opcodes.INVOKESTATIC, hooks, "read",
                            "(Lnet/minecraft/world/storage/MapData;" + compound + ")V", false)));
        }
        MethodNode writeData = findMethod(node, "writeToNBT", "func_189551_b", "(" + compound + ")" + compound);
        for (AbstractInsnNode instruction : writeData.instructions.toArray()) {
            if (instruction.getOpcode() == Opcodes.ARETURN) writeData.instructions.insertBefore(instruction, list(
                    new VarInsnNode(Opcodes.ALOAD, 0), new MethodInsnNode(Opcodes.INVOKESTATIC, hooks,
                            "write", "(" + compound + "Lnet/minecraft/world/storage/MapData;)" + compound, false)));
        }
        MethodNode packet = findMethod(node, "getMapPacket", "func_176052_a",
                "(Lnet/minecraft/item/ItemStack;Lnet/minecraft/world/World;"
                        + "Lnet/minecraft/entity/player/EntityPlayer;)Lnet/minecraft/network/Packet;");
        for (AbstractInsnNode instruction : packet.instructions.toArray()) {
            if (instruction.getOpcode() == Opcodes.ARETURN) packet.instructions.insertBefore(instruction, list(
                    new VarInsnNode(Opcodes.ALOAD, 0), new VarInsnNode(Opcodes.ALOAD, 3),
                    new MethodInsnNode(Opcodes.INVOKESTATIC, hooks, "sync",
                            "(Lnet/minecraft/network/Packet;Lnet/minecraft/world/storage/MapData;"
                                    + "Lnet/minecraft/entity/player/EntityPlayer;)Lnet/minecraft/network/Packet;", false)));
        }
        MethodNode update = findMethod(node, "updateDecorations", "func_191095_a",
                "(Lnet/minecraft/world/storage/MapDecoration$Type;Lnet/minecraft/world/World;"
                        + "Ljava/lang/String;DDD)V");
        LabelNode vanillaUpdate = new LabelNode();
        update.instructions.insert(list(new VarInsnNode(Opcodes.ALOAD, 0),
                new VarInsnNode(Opcodes.ALOAD, 2), new VarInsnNode(Opcodes.ALOAD, 3),
                new VarInsnNode(Opcodes.DLOAD, 4), new VarInsnNode(Opcodes.DLOAD, 6),
                new VarInsnNode(Opcodes.DLOAD, 8),
                new MethodInsnNode(Opcodes.INVOKESTATIC, hooks, "updateTarget",
                        "(Lnet/minecraft/world/storage/MapData;Lnet/minecraft/world/World;"
                                + "Ljava/lang/String;DDD)Z", false),
                new JumpInsnNode(Opcodes.IFEQ, vanillaUpdate), new InsnNode(Opcodes.RETURN),
                vanillaUpdate, new FrameNode(Opcodes.F_SAME, 0, null, 0, null)));
        return write(node);
    }

    public static byte[] transformMapViewer(byte[] basicClass) {
        ClassNode node = read(basicClass);
        String player = "Lnet/minecraft/entity/player/EntityPlayer;";
        FieldNode viewer = node.fields.stream().filter(field -> player.equals(field.desc)).findFirst()
                .orElseThrow(() -> new IllegalStateException("Missing map viewer field"));
        MethodNode packet = findMethod(node, "getPacket", "func_176101_a",
                "(Lnet/minecraft/item/ItemStack;)Lnet/minecraft/network/Packet;");
        int patched = 0;
        for (AbstractInsnNode instruction : packet.instructions.toArray()) {
            if (!(instruction instanceof MethodInsnNode)) continue;
            MethodInsnNode call = (MethodInsnNode) instruction;
            if (!"java/util/Map".equals(call.owner) || !"values".equals(call.name)) continue;
            AbstractInsnNode field = previousReal(call);
            require(field instanceof FieldInsnNode && field.getOpcode() == Opcodes.GETFIELD,
                    "Missing map decoration field before values");
            packet.instructions.insertBefore(field, list(new VarInsnNode(Opcodes.ALOAD, 0),
                    new FieldInsnNode(Opcodes.GETFIELD, node.name, viewer.name, viewer.desc),
                    new MethodInsnNode(Opcodes.INVOKESTATIC,
                            "xy177/farmersfuturedelight/common/item/FFDMapDecorations", "visibleDecorations",
                            "(Lnet/minecraft/world/storage/MapData;" + player + ")Ljava/util/Collection;", false)));
            packet.instructions.remove(field);
            packet.instructions.remove(call);
            patched++;
        }
        require(patched == 2, "Expected two map decoration collections, patched " + patched);
        return write(node);
    }

    public static byte[] transformBundleContainer(byte[] basicClass) {
        ClassNode node = read(basicClass);
        String clickType = "Lnet/minecraft/inventory/ClickType;";
        String player = "Lnet/minecraft/entity/player/EntityPlayer;";
        String stack = "Lnet/minecraft/item/ItemStack;";
        MethodNode click = findMethod(node, "slotClick", "func_184996_a", "(II" + clickType + player + ")" + stack);
        LabelNode vanilla = new LabelNode();
        click.instructions.insert(list(new VarInsnNode(Opcodes.ALOAD, 0), new VarInsnNode(Opcodes.ILOAD, 1),
                new VarInsnNode(Opcodes.ILOAD, 2), new VarInsnNode(Opcodes.ALOAD, 3),
                new VarInsnNode(Opcodes.ALOAD, 4), new MethodInsnNode(Opcodes.INVOKESTATIC,
                        "xy177/farmersfuturedelight/common/item/ItemBundle", "handleSlotClick",
                        "(Lnet/minecraft/inventory/Container;II" + clickType + player + ")" + stack, false),
                new InsnNode(Opcodes.DUP), new JumpInsnNode(Opcodes.IFNULL, vanilla), new InsnNode(Opcodes.ARETURN),
                vanilla, new FrameNode(Opcodes.F_SAME1, 0, null, 1, new Object[] {"net/minecraft/item/ItemStack"}),
                new InsnNode(Opcodes.POP)));
        return write(node);
    }

    public static void addMapDataField(ClassNode node, String field, String property, String descriptor) {
        node.fields.add(new FieldNode(Opcodes.ACC_PRIVATE, field, descriptor, null, null));
        MethodNode getter = new MethodNode(Opcodes.ACC_PUBLIC, "ffd$get" + property, "()" + descriptor, null, null);
        getter.instructions.add(list(new VarInsnNode(Opcodes.ALOAD, 0),
                new FieldInsnNode(Opcodes.GETFIELD, node.name, field, descriptor), new InsnNode(Opcodes.ARETURN)));
        node.methods.add(getter);
        MethodNode setter = new MethodNode(Opcodes.ACC_PUBLIC, "ffd$set" + property, "(" + descriptor + ")V", null, null);
        setter.instructions.add(list(new VarInsnNode(Opcodes.ALOAD, 0), new VarInsnNode(Opcodes.ALOAD, 1),
                new FieldInsnNode(Opcodes.PUTFIELD, node.name, field, descriptor), new InsnNode(Opcodes.RETURN)));
        node.methods.add(setter);
    }

    public static byte[] transformMapDecorationRenderer(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode render = findMethod(node, "renderMap", "func_148250_a", "(Lnet/minecraft/world/storage/MapData;Z)V");
        String renderer = "xy177/farmersfuturedelight/client/FFDMapDecorationRenderer";
        render.instructions.insert(list(new VarInsnNode(Opcodes.ALOAD, 1),
                new MethodInsnNode(Opcodes.INVOKESTATIC, renderer, "prepare",
                        "(Lnet/minecraft/world/storage/MapData;)V", false)));
        for (AbstractInsnNode instruction : render.instructions.toArray()) {
            if (instruction.getOpcode() == Opcodes.RETURN) {
                render.instructions.insertBefore(instruction, list(new VarInsnNode(Opcodes.ALOAD, 1),
                        new MethodInsnNode(Opcodes.INVOKESTATIC, renderer, "renderBannerLabels",
                                "(Lnet/minecraft/world/storage/MapData;)V", false)));
            }
        }
        return write(node);
    }

    public static byte[] transformLocateCommand(byte[] basicClass) {
        ClassNode node = new ClassNode(Opcodes.ASM5);
        new ClassReader(basicClass).accept(node, ClassReader.EXPAND_FRAMES);
        String hooks = "xy177/farmersfuturedelight/common/worldgen/FFDStructureHooks";
        MethodNode execute = findMethod(node, "execute", "func_184881_a",
                "(Lnet/minecraft/server/MinecraftServer;Lnet/minecraft/command/ICommandSender;[Ljava/lang/String;)V");
        execute.instructions.insert(list(new VarInsnNode(Opcodes.ALOAD, 3),
                new MethodInsnNode(Opcodes.INVOKESTATIC, hooks, "locateArguments",
                        "([Ljava/lang/String;)[Ljava/lang/String;", false), new VarInsnNode(Opcodes.ASTORE, 3)));
        String lookup = "(Ljava/lang/String;Lnet/minecraft/util/math/BlockPos;Z)Lnet/minecraft/util/math/BlockPos;";
        for (AbstractInsnNode instruction : execute.instructions.toArray()) {
            if (!(instruction instanceof MethodInsnNode)) continue;
            MethodInsnNode call = (MethodInsnNode) instruction;
            if ((call.name.equals("findNearestStructure") || call.name.equals("func_190528_a"))
                    && lookup.equals(call.desc)) {
                execute.instructions.set(call, new MethodInsnNode(Opcodes.INVOKESTATIC, hooks, "locateFromCommand",
                        "(Lnet/minecraft/world/World;" + lookup.substring(1), false));
            }
            if ("net/minecraft/command/ICommandSender".equals(call.owner)
                    && ("sendMessage".equals(call.name) || "func_145747_a".equals(call.name))
                    && "(Lnet/minecraft/util/text/ITextComponent;)V".equals(call.desc)) {
                execute.instructions.insertBefore(call, new MethodInsnNode(Opcodes.INVOKESTATIC,
                        "xy177/farmersfuturedelight/common/command/FFDLocateResults", "structure",
                        "(Lnet/minecraft/util/text/ITextComponent;)Lnet/minecraft/util/text/ITextComponent;", false));
            }
        }
        return write(node);
    }

    public static byte[] transformCommandCompletion(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode complete = findMethod(node, "getTabCompletions", "func_180524_a",
                "(Lnet/minecraft/command/ICommandSender;Ljava/lang/String;"
                        + "Lnet/minecraft/util/math/BlockPos;)Ljava/util/List;");
        String descriptor = "(Lnet/minecraft/server/MinecraftServer;Lnet/minecraft/command/ICommandSender;"
                + "[Ljava/lang/String;Lnet/minecraft/util/math/BlockPos;)Ljava/util/List;";
        for (AbstractInsnNode instruction : complete.instructions.toArray()) {
            if (!(instruction instanceof MethodInsnNode)) continue;
            MethodInsnNode call = (MethodInsnNode) instruction;
            if ("net/minecraft/command/ICommand".equals(call.owner) && descriptor.equals(call.desc)
                    && ("getTabCompletions".equals(call.name) || "func_184883_a".equals(call.name))) {
                complete.instructions.set(call, new MethodInsnNode(Opcodes.INVOKESTATIC,
                        "xy177/farmersfuturedelight/common/worldgen/FFDStructureHooks", "completeCommand",
                        "(Lnet/minecraft/command/ICommand;" + descriptor.substring(1), false));
            }
        }
        return write(node);
    }

    public static byte[] transformCopperChest(byte[] basicClass) {
        ClassNode node = read(basicClass);
        String hooks = "xy177/farmersfuturedelight/common/tile/TileEntityCopperChest";
        MethodNode invalidate = findMethod(node, "invalidate", "func_145843_s", "()V");
        chestReturn(invalidate, Opcodes.RETURN, "clearRemovedChestAdjacency",
                "(Lnet/minecraft/tileentity/TileEntityChest;)V", new VarInsnNode(Opcodes.ALOAD, 0));
        MethodNode adjacent = findMethod(node, "isChestAt", "func_174912_b",
                "(Lnet/minecraft/util/math/BlockPos;)Z");
        for (AbstractInsnNode instruction : adjacent.instructions.toArray()) {
            if (instruction.getOpcode() == Opcodes.IRETURN) adjacent.instructions.insertBefore(instruction, list(
                    new VarInsnNode(Opcodes.ALOAD, 0), new VarInsnNode(Opcodes.ALOAD, 1),
                    new MethodInsnNode(Opcodes.INVOKESTATIC, hooks, "allowsAdjacency",
                            "(ZLnet/minecraft/tileentity/TileEntityChest;Lnet/minecraft/util/math/BlockPos;)Z", false)));
        }
        MethodNode tick = findMethod(node, "update", "func_73660_a", "()V");
        for (AbstractInsnNode instruction : tick.instructions.toArray()) {
            if (!(instruction instanceof FieldInsnNode)) continue;
            FieldInsnNode field = (FieldInsnNode) instruction;
            if (field.getOpcode() == Opcodes.PUTFIELD && node.name.equals(field.owner)
                    && ("numPlayersUsing".equals(field.name) || "field_145987_o".equals(field.name))) {
                AbstractInsnNode count = previousReal(field);
                if (count.getOpcode() == Opcodes.ICONST_0) {
                    tick.instructions.insertBefore(count, list(new VarInsnNode(Opcodes.ALOAD, 0),
                            new MethodInsnNode(Opcodes.INVOKESTATIC, hooks, "countGolemOpeners",
                                    "(Lnet/minecraft/tileentity/TileEntityChest;)I", false)));
                    tick.instructions.remove(count);
                }
            }
            if (field.getOpcode() != Opcodes.GETSTATIC || !"net/minecraft/init/SoundEvents".equals(field.owner)
                    || !("BLOCK_CHEST_OPEN".equals(field.name) || "BLOCK_CHEST_CLOSE".equals(field.name)
                    || "field_187657_V".equals(field.name) || "field_187651_T".equals(field.name))) continue;
            tick.instructions.insert(field, list(new VarInsnNode(Opcodes.ALOAD, 0),
                    new MethodInsnNode(Opcodes.INVOKESTATIC, hooks, "hingeSound",
                            "(Lnet/minecraft/util/SoundEvent;Lnet/minecraft/tileentity/TileEntityChest;)Lnet/minecraft/util/SoundEvent;", false)));
        }
        return write(node);
    }

    public static byte[] transformItemMap(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode update = findMethod(node, "updateMapData", "func_77872_a",
                "(Lnet/minecraft/world/World;Lnet/minecraft/entity/Entity;"
                        + "Lnet/minecraft/world/storage/MapData;)V");
        LabelNode continueUpdate = new LabelNode();
        update.instructions.insert(list(
                new VarInsnNode(Opcodes.ALOAD, 1),
                new VarInsnNode(Opcodes.ALOAD, 3),
                new MethodInsnNode(Opcodes.INVOKESTATIC,
                        "xy177/farmersfuturedelight/common/item/FFDMapLockData",
                        "shouldSkipUpdate",
                        "(Lnet/minecraft/world/World;Lnet/minecraft/world/storage/MapData;)Z",
                        false),
                new JumpInsnNode(Opcodes.IFEQ, continueUpdate),
                new InsnNode(Opcodes.RETURN),
                continueUpdate,
                new FrameNode(Opcodes.F_SAME, 0, null, 0, null)));
        int samples = 0;
        for (AbstractInsnNode instruction : update.instructions.toArray()) {
            if (!(instruction instanceof MethodInsnNode)) continue;
            MethodInsnNode call = (MethodInsnNode) instruction;
            if (!"net/minecraft/world/chunk/Chunk".equals(call.owner)
                    || !("getHeightValue".equals(call.name) || "func_76611_b".equals(call.name))
                    || !"(II)I".equals(call.desc)) {
                continue;
            }
            int chunk = update.maxLocals++;
            int x = update.maxLocals++;
            int z = update.maxLocals++;
            update.instructions.insertBefore(call, list(new VarInsnNode(Opcodes.ISTORE, z),
                    new VarInsnNode(Opcodes.ISTORE, x),
                    new InsnNode(Opcodes.DUP), new VarInsnNode(Opcodes.ASTORE, chunk),
                    new VarInsnNode(Opcodes.ALOAD, chunk),
                    new VarInsnNode(Opcodes.ILOAD, x), new VarInsnNode(Opcodes.ILOAD, z),
                    new VarInsnNode(Opcodes.ALOAD, 1), new VarInsnNode(Opcodes.ALOAD, 3),
                    new MethodInsnNode(Opcodes.INVOKESTATIC,
                            "xy177/farmersfuturedelight/common/item/FFDMapBanners", "checkSampledColumn",
                            "(Lnet/minecraft/world/chunk/Chunk;IILnet/minecraft/world/World;"
                                    + "Lnet/minecraft/world/storage/MapData;)V", false),
                    new VarInsnNode(Opcodes.ILOAD, x), new VarInsnNode(Opcodes.ILOAD, z)));
            samples++;
        }
        require(samples == 1, "Expected one map terrain sampling hook, patched " + samples);
        return write(node);
    }

    public static byte[] transformItemFood(byte[] basicClass) {
        ClassNode node = new ClassNode(Opcodes.ASM5);
        new ClassReader(basicClass).accept(node, ClassReader.EXPAND_FRAMES);
        MethodNode finish = findMethod(node, "onItemUseFinish", "func_77654_b",
                "(Lnet/minecraft/item/ItemStack;Lnet/minecraft/world/World;"
                        + "Lnet/minecraft/entity/EntityLivingBase;)Lnet/minecraft/item/ItemStack;");
        int patched = 0;
        for (AbstractInsnNode instruction : finish.instructions.toArray()) {
            if (instruction instanceof FrameNode) {
                FrameNode frame = (FrameNode) instruction;
                frame.local = frame.local == null ? new ObjectArrayList<>()
                        : new ObjectArrayList<>(frame.local);
                for (int slot = frame.local.size(); slot < 4; slot++) {
                    frame.local.add(Opcodes.TOP);
                }
                frame.local.set(0, node.name);
                frame.local.set(1, "net/minecraft/item/ItemStack");
                frame.local.set(2, "net/minecraft/world/World");
                frame.local.set(3, "net/minecraft/entity/EntityLivingBase");
            }
            if (!(instruction instanceof MethodInsnNode)) {
                continue;
            }
            MethodInsnNode call = (MethodInsnNode) instruction;
            if (call.getOpcode() == Opcodes.INVOKEVIRTUAL
                    && "net/minecraft/item/ItemStack".equals(call.owner)
                    && ("shrink".equals(call.name) || "func_190918_g".equals(call.name))
                    && "(I)V".equals(call.desc)) {
                finish.instructions.insertBefore(call, new VarInsnNode(Opcodes.ALOAD, 3));
                finish.instructions.set(call, new MethodInsnNode(Opcodes.INVOKESTATIC,
                        GAMEPLAY_HOOKS, "consumeFood",
                        "(Lnet/minecraft/item/ItemStack;ILnet/minecraft/entity/EntityLivingBase;)V",
                        false));
                patched++;
            }
        }
        require(patched == 1, "Expected one food consumption, patched " + patched);
        LOGGER.info("Patched creative food consumption");
        return write(node);
    }

    public static byte[] transformItemSoup(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode finish = findMethod(node, "onItemUseFinish", "func_77654_b",
                "(Lnet/minecraft/item/ItemStack;Lnet/minecraft/world/World;"
                        + "Lnet/minecraft/entity/EntityLivingBase;)Lnet/minecraft/item/ItemStack;");
        int patched = 0;
        for (AbstractInsnNode instruction : finish.instructions.toArray()) {
            if (instruction.getOpcode() == Opcodes.ARETURN) {
                finish.instructions.insertBefore(instruction, list(
                        new VarInsnNode(Opcodes.ALOAD, 1),
                        new VarInsnNode(Opcodes.ALOAD, 3),
                        new MethodInsnNode(Opcodes.INVOKESTATIC, GAMEPLAY_HOOKS,
                                "foodRemainder",
                                "(Lnet/minecraft/item/ItemStack;Lnet/minecraft/item/ItemStack;"
                                        + "Lnet/minecraft/entity/EntityLivingBase;)Lnet/minecraft/item/ItemStack;",
                                false)));
                patched++;
            }
        }
        require(patched > 0, "Missing soup remainder return");
        LOGGER.info("Patched creative soup remainder");
        return write(node);
    }

    public static byte[] transformEntityPlayerSP(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode headspace = findMethodOptional(node, "isHeadspaceFree", "isHeadspaceFree",
                "(Lnet/minecraft/util/math/BlockPos;I)Z");
        if (headspace != null) {
            LabelNode legacy = new LabelNode();
            headspace.instructions.insert(list(
                    new MethodInsnNode(Opcodes.INVOKESTATIC, GAMEPLAY_HOOKS,
                            "isSwimmingSystemEnabled", "()Z", false),
                    new JumpInsnNode(Opcodes.IFEQ, legacy),
                    new VarInsnNode(Opcodes.ALOAD, 0),
                    new VarInsnNode(Opcodes.ALOAD, 1),
                    new MethodInsnNode(Opcodes.INVOKESTATIC, CLIENT_SWIMMING_HOOKS, "isHeadspaceFree",
                            "(Lnet/minecraft/client/entity/EntityPlayerSP;Lnet/minecraft/util/math/BlockPos;)Z", false),
                    new InsnNode(Opcodes.IRETURN), legacy, new FrameNode(Opcodes.F_SAME, 0, null, 0, null)));
        }
        patchMountJumpControl(findMethod(node, "isRidingHorse", "func_110317_t", "()Z"),
                list(new VarInsnNode(Opcodes.ALOAD, 0)));
        MethodNode method = findMethod(node, "onLivingUpdate", "func_70636_d", "()V");
        require(patchToggleKeys(method) > 0, "Missing local player key checks");
        patchLocalItemUseMovement(method, node.name);
        int patched = insertBeforeReturns(method, list(
                new VarInsnNode(Opcodes.ALOAD, 0),
                new MethodInsnNode(Opcodes.INVOKESTATIC, CLIENT_SWIMMING_HOOKS,
                        "updateLocalPlayer",
                        "(Lnet/minecraft/client/entity/EntityPlayerSP;)V", false)));
        require(patched > 0, "Missing EntityPlayerSP onLivingUpdate return");
        LOGGER.info("Patched local swimming input and sprint state");
        return write(node);
    }

    public static void patchLocalItemUseMovement(MethodNode method, String playerClass) {
        for (AbstractInsnNode instruction : method.instructions.toArray()) {
            if (!(instruction instanceof MethodInsnNode)) continue;
            MethodInsnNode call = (MethodInsnNode) instruction;
            if (playerClass.equals(call.owner) && "()Z".equals(call.desc)
                    && ("isHandActive".equals(call.name) || "func_184587_cr".equals(call.name))) {
                method.instructions.insert(call, list(new VarInsnNode(Opcodes.ALOAD, 0),
                        new MethodInsnNode(Opcodes.INVOKESTATIC,
                                "xy177/farmersfuturedelight/client/SpearClientEffects", "isSlowedByItemUse",
                                "(ZLnet/minecraft/client/entity/EntityPlayerSP;)Z", false)));
            }
        }
    }

    public static byte[] transformQuarkHorseWhistle(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode update = findMethodOptional(node, "onEntityTick", "onEntityTick",
                "(Lnet/minecraftforge/event/entity/living/LivingEvent$LivingUpdateEvent;)V");
        if (update == null) return basicClass;
        for (AbstractInsnNode instruction : update.instructions.toArray()) {
            if (instruction.getOpcode() == Opcodes.INSTANCEOF
                    && "net/minecraft/entity/passive/AbstractHorse".equals(((TypeInsnNode) instruction).desc)) {
                update.instructions.set(instruction, new MethodInsnNode(Opcodes.INVOKESTATIC, GAMEPLAY_HOOKS,
                        "canAttachQuarkHorseWhistleGoal", "(Lnet/minecraft/entity/Entity;)Z", false));
                LOGGER.info("Patched Quark Horse Whistle navigator compatibility");
                return write(node);
            }
        }
        return basicClass;
    }

    public static void patchMountJumpControl(MethodNode method, InsnList rider) {
        for (AbstractInsnNode instruction : method.instructions.toArray()) {
            if (instruction instanceof MethodInsnNode) {
                MethodInsnNode call = (MethodInsnNode) instruction;
                if ("net/minecraft/entity/IJumpingMount".equals(call.owner) && "()Z".equals(call.desc)) {
                    method.instructions.insertBefore(call, new InsnNode(Opcodes.DUP));
                    InsnList result = list(new InsnNode(Opcodes.SWAP));
                    result.add(rider);
                    result.add(new MethodInsnNode(Opcodes.INVOKESTATIC, GAMEPLAY_HOOKS, "checkMountJumpRider",
                            "(ZLnet/minecraft/entity/IJumpingMount;Lnet/minecraft/entity/player/EntityPlayer;)Z", false));
                    method.instructions.insert(call, result);
                    return;
                }
            }
        }
        LOGGER.warn("Mount jump control call absent in {}", method.name);
    }

    public static int patchToggleKeys(MethodNode method) {
        int patched = 0;
        for (AbstractInsnNode instruction : method.instructions.toArray()) {
            if (!(instruction instanceof MethodInsnNode)) {
                continue;
            }
            MethodInsnNode call = (MethodInsnNode) instruction;
            if ("net/minecraft/client/settings/KeyBinding".equals(call.owner)
                    && ("isKeyDown".equals(call.name) || "func_151470_d".equals(call.name))
                    && "()Z".equals(call.desc)) {
                method.instructions.insertBefore(call, new InsnNode(Opcodes.DUP));
                method.instructions.insert(call, list(new InsnNode(Opcodes.SWAP),
                        new MethodInsnNode(Opcodes.INVOKESTATIC, CLIENT_OPTIONS, "effectiveKeyState",
                                "(ZLnet/minecraft/client/settings/KeyBinding;)Z", false)));
                patched++;
            }
        }
        return patched;
    }

    public static byte[] transformChatTextBackground(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode draw = findMethod(node, "drawChat", "func_146230_a", "(I)V");
        int backgroundAlpha = draw.maxLocals++;
        int alphaCaptures = 0;
        for (AbstractInsnNode instruction : draw.instructions.toArray()) {
            if (instruction.getOpcode() != Opcodes.F2I
                    || previousReal(instruction).getOpcode() != Opcodes.FMUL) {
                continue;
            }
            AbstractInsnNode opacity = previousReal(previousReal(instruction));
            AbstractInsnNode conversion = previousReal(opacity);
            AbstractInsnNode alpha = previousReal(conversion);
            if (opacity.getOpcode() == Opcodes.FLOAD && conversion.getOpcode() == Opcodes.I2F
                    && alpha instanceof VarInsnNode && alpha.getOpcode() == Opcodes.ILOAD) {
                draw.instructions.insertBefore(alpha, list(
                        new VarInsnNode(Opcodes.ILOAD, ((VarInsnNode) alpha).var),
                        new VarInsnNode(Opcodes.ISTORE, backgroundAlpha)));
                alphaCaptures++;
            }
        }
        require(alphaCaptures == 1, "Expected one unfaded chat alpha, found " + alphaCaptures);
        int backgrounds = 0;
        for (AbstractInsnNode instruction : draw.instructions.toArray()) {
            if (!(instruction instanceof MethodInsnNode)) {
                continue;
            }
            MethodInsnNode call = (MethodInsnNode) instruction;
            if (("drawRect".equals(call.name) || "func_73734_a".equals(call.name))
                    && "(IIIII)V".equals(call.desc)) {
                draw.instructions.insertBefore(call, list(new InsnNode(Opcodes.POP),
                        new VarInsnNode(Opcodes.ILOAD, backgroundAlpha),
                        new MethodInsnNode(Opcodes.INVOKESTATIC, CLIENT_OPTIONS,
                                "chatBackgroundColor", "(I)I", false)));
                backgrounds++;
                break;
            }
        }
        require(backgrounds == 1, "Missing chat line background");
        return writeWithFrames(node);
    }

    public static byte[] transformHudTextBackground(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode scoreboard = findMethod(node, "renderScoreboard", "func_180475_a",
                "(Lnet/minecraft/scoreboard/ScoreObjective;Lnet/minecraft/client/gui/ScaledResolution;)V");
        int backgrounds = 0;
        for (AbstractInsnNode instruction : scoreboard.instructions.toArray()) {
            if (!(instruction instanceof MethodInsnNode)) {
                continue;
            }
            MethodInsnNode call = (MethodInsnNode) instruction;
            if (("drawRect".equals(call.name) || "func_73734_a".equals(call.name))
                    && "(IIIII)V".equals(call.desc)) {
                scoreboard.instructions.insertBefore(call, new MethodInsnNode(Opcodes.INVOKESTATIC,
                        CLIENT_OPTIONS, "textBackgroundColor", "(I)I", false));
                backgrounds++;
            }
        }
        require(backgrounds > 0, "Missing scoreboard text backgrounds");
        MethodNode vignette = findMethod(node, "renderVignette", "func_180480_a",
                "(FLnet/minecraft/client/gui/ScaledResolution;)V");
        for (AbstractInsnNode instruction : vignette.instructions.toArray()) {
            if (instruction.getOpcode() != Opcodes.PUTFIELD) continue;
            FieldInsnNode field = (FieldInsnNode) instruction;
            if (!"prevVignetteBrightness".equals(field.name) && !"field_73843_a".equals(field.name)) continue;
            vignette.instructions.insertBefore(field, list(
                    new VarInsnNode(Opcodes.ALOAD, 0),
                    new MethodInsnNode(Opcodes.INVOKESTATIC,
                            "xy177/farmersfuturedelight/client/ModernFogRendering", "frameVignetteBrightness",
                            "(FLnet/minecraft/client/gui/GuiIngame;)F", false)));
            break;
        }
        return write(node);
    }

    public static byte[] transformBeaconRenderDistance(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode render = findMethodOptional(node, "render", "func_180546_a",
                "(Lnet/minecraft/tileentity/TileEntity;FI)V");
        if (render == null) return basicClass;
        for (AbstractInsnNode instruction : render.instructions.toArray()) {
            if (instruction.getOpcode() != Opcodes.DCMPG) continue;
            AbstractInsnNode branch = nextReal(instruction);
            if (branch == null || branch.getOpcode() != Opcodes.IFGE) continue;
            InsnList distanceCheck = new InsnList();
            distanceCheck.add(new VarInsnNode(Opcodes.ALOAD, 1));
            distanceCheck.add(new VarInsnNode(Opcodes.ALOAD, 0));
            distanceCheck.add(new MethodInsnNode(Opcodes.INVOKESTATIC,
                    "xy177/farmersfuturedelight/client/render/RenderModernBeacon", "compareRenderDistance",
                    "(ILnet/minecraft/tileentity/TileEntity;Lnet/minecraft/client/renderer/tileentity/TileEntityRendererDispatcher;)I",
                    false));
            render.instructions.insert(instruction, distanceCheck);
            return write(node);
        }
        return basicClass;
    }

    public static byte[] transformWaterloggedViewpoint(byte[] basicClass) {
        ClassNode node = read(basicClass);
        String viewpoint = "(Lnet/minecraft/world/World;Lnet/minecraft/entity/Entity;F)Lnet/minecraft/block/state/IBlockState;";
        MethodNode method = findMethodOptional(node, "getBlockStateAtEntityViewpoint", "func_186703_a", viewpoint);
        if (method == null) return basicClass;
        for (AbstractInsnNode instruction : method.instructions.toArray()) {
            if (instruction.getOpcode() != Opcodes.ARETURN) continue;
            method.instructions.insertBefore(instruction, list(
                    new VarInsnNode(Opcodes.ALOAD, 0),
                    new VarInsnNode(Opcodes.ALOAD, 1),
                    new VarInsnNode(Opcodes.FLOAD, 2),
                    new MethodInsnNode(Opcodes.INVOKESTATIC, CLIENT_HOOKS, "waterloggedViewpointState",
                            "(Lnet/minecraft/block/state/IBlockState;" + viewpoint.substring(1), false)));
        }
        return write(node);
    }

    public static byte[] transformEntityRendererSwimmingCamera(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode method = findMethod(node, "orientCamera", "func_78467_g", "(F)V");
        int patched = 0;
        for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null;
                instruction = instruction.getNext()) {
            if (!(instruction instanceof MethodInsnNode)) {
                continue;
            }
            MethodInsnNode call = (MethodInsnNode) instruction;
            AbstractInsnNode entityLoad = previousReal(call);
            if (call.getOpcode() == Opcodes.INVOKESTATIC
                    && "me/paulf/wings/server/asm/WingsHooks".equals(call.owner)
                    && "onGetCameraEyeHeight".equals(call.name)
                    && "(Lnet/minecraft/entity/Entity;F)F".equals(call.desc)) {
                AbstractInsnNode partialTicksLoad = entityLoad;
                if (!(partialTicksLoad instanceof VarInsnNode) || partialTicksLoad.getOpcode() != Opcodes.FLOAD
                        || ((VarInsnNode) partialTicksLoad).var != 1) {
                    continue;
                }
                entityLoad = previousReal(partialTicksLoad);
            } else if (!("getEyeHeight".equals(call.name) || "func_70047_e".equals(call.name))
                    || !"()F".equals(call.desc)) {
                continue;
            }
            AbstractInsnNode eyeHeightStore = nextReal(call);
            if (!(entityLoad instanceof VarInsnNode) || entityLoad.getOpcode() != Opcodes.ALOAD
                    || !(eyeHeightStore instanceof VarInsnNode)
                    || eyeHeightStore.getOpcode() != Opcodes.FSTORE) {
                continue;
            }
            int entityLocal = ((VarInsnNode) entityLoad).var;
            int eyeHeightLocal = ((VarInsnNode) eyeHeightStore).var;
            method.instructions.insert(eyeHeightStore, list(
                    new VarInsnNode(Opcodes.ALOAD, entityLocal),
                    new VarInsnNode(Opcodes.FLOAD, eyeHeightLocal),
                    new VarInsnNode(Opcodes.FLOAD, 1),
                    new MethodInsnNode(Opcodes.INVOKESTATIC, CLIENT_SWIMMING_HOOKS,
                            "smoothCameraEyeHeight",
                            "(Lnet/minecraft/entity/Entity;FF)F", false),
                    new VarInsnNode(Opcodes.FSTORE, eyeHeightLocal)));
            patched++;
        }
        require(patched == 1, "Expected one camera eye-height lookup, patched " + patched);
        MethodNode worldPass = findMethod(node, "renderWorldPass", "func_175068_a", "(IFJ)V");
        int outlineChecks = 0;
        for (AbstractInsnNode instruction = worldPass.instructions.getFirst();
                instruction != null; instruction = instruction.getNext()) {
            if (!(instruction instanceof MethodInsnNode)) {
                continue;
            }
            MethodInsnNode call = (MethodInsnNode) instruction;
            if (("isInsideOfMaterial".equals(call.name) || "func_70055_a".equals(call.name))
                    && "(Lnet/minecraft/block/material/Material;)Z".equals(call.desc)) {
                if (!FFDCoreCompat.isFutureMcBlockOutlinePresent()) {
                    call.setOpcode(Opcodes.INVOKESTATIC);
                    call.owner = CLIENT_HOOKS;
                    call.name = "hideBlockOutlineInMaterial";
                    call.desc = "(Lnet/minecraft/entity/Entity;"
                            + "Lnet/minecraft/block/material/Material;)Z";
                    call.itf = false;
                }
                outlineChecks++;
            }
        }
        require(outlineChecks == 1 || (outlineChecks == 0 && hasExternalBlockOutline(worldPass)),
                "Expected one underwater block-outline check, patched " + outlineChecks);
        boolean actiniumRenderEvents = FFDCoreCompat.hasActiniumRenderEvents();
        patchModernFog(node, worldPass, actiniumRenderEvents);
        patchTransparencyBatches(findMethodOptional(node, "renderRainSnow", "func_78474_d", "(F)V"));
        patchTransparencyClouds(node, worldPass);
        MethodNode fov = findMethod(node, "getFOVModifier", "func_78481_a", "(FZ)F");
        int fovReturns = 0;
        for (AbstractInsnNode instruction = fov.instructions.getFirst();
                instruction != null; instruction = instruction.getNext()) {
            if (instruction.getOpcode() == Opcodes.FRETURN) {
                fov.instructions.insertBefore(instruction, list(
                        new VarInsnNode(Opcodes.ILOAD, 2),
                        new MethodInsnNode(Opcodes.INVOKESTATIC, CLIENT_HOOKS,
                                "refreshTerrainFov", "(FZ)F", false)));
                fovReturns++;
            }
        }
        require(fovReturns > 0, "Missing camera FOV return");
        MethodNode lightmap = findMethodOptional(node, "updateLightmap", "func_78472_g", "(F)V");
        if (lightmap != null) {
            patchConduitLightmap(node, lightmap);
            if (!actiniumRenderEvents) patchDarknessLightmap(node, lightmap);
        } else {
            LOGGER.warn("Skipped lightmap ASM patches: EntityRenderer.updateLightmap(F)V is absent");
        }
        patchLiveSpyglassOverlay(node);
        LOGGER.info("Patched first-person swimming camera transition");
        return writeWithFrames(node);
    }

    public static boolean patchTransparencyBatches(MethodNode method) {
        if (method == null) return false;
        boolean patched = false;
        for (AbstractInsnNode instruction : method.instructions.toArray()) {
            if (!(instruction instanceof MethodInsnNode)) continue;
            MethodInsnNode call = (MethodInsnNode) instruction;
            if ("net/minecraft/client/renderer/Tessellator".equals(call.owner)
                    && ("draw".equals(call.name) || "func_78381_a".equals(call.name))
                    && "()V".equals(call.desc)) {
                method.instructions.set(call, new MethodInsnNode(Opcodes.INVOKESTATIC,
                        "xy177/farmersfuturedelight/client/ModernTransparencyRendering", "drawEffectBatch",
                        "(Lnet/minecraft/client/renderer/Tessellator;)V", false));
                patched = true;
            }
        }
        return patched;
    }

    public static void patchTransparencyClouds(ClassNode node, MethodNode worldPass) {
        MethodNode clouds = findMethodOptional(node, "renderCloudsCheck", "func_180437_a",
                "(Lnet/minecraft/client/renderer/RenderGlobal;FIDDD)V");
        if (clouds == null) return;
        String rendering = "xy177/farmersfuturedelight/client/ModernTransparencyRendering";
        for (AbstractInsnNode instruction : worldPass.instructions.toArray()) {
            if (!(instruction instanceof MethodInsnNode)) continue;
            MethodInsnNode call = (MethodInsnNode) instruction;
            if (!call.name.equals(clouds.name) || !call.desc.equals(clouds.desc)) continue;
            for (AbstractInsnNode previous = previousReal(call); previous != null; previous = previousReal(previous)) {
                if (previous.getOpcode() == Opcodes.IFGE
                        && previousReal(previous).getOpcode() == Opcodes.DCMPG) {
                    worldPass.instructions.insertBefore(previous, new MethodInsnNode(Opcodes.INVOKESTATIC,
                            rendering, "cloudRenderOrder", "(I)I", false));
                    break;
                }
                if (previous.getOpcode() == Opcodes.INVOKESPECIAL) return;
            }
            break;
        }
        for (AbstractInsnNode instruction : clouds.instructions.toArray()) {
            if (!(instruction instanceof MethodInsnNode)) continue;
            MethodInsnNode call = (MethodInsnNode) instruction;
            if ("net/minecraft/client/renderer/RenderGlobal".equals(call.owner)
                    && ("renderClouds".equals(call.name) || "func_180447_b".equals(call.name))
                    && "(FIDDD)V".equals(call.desc)) {
                clouds.instructions.set(call, new MethodInsnNode(Opcodes.INVOKESTATIC, rendering, "renderClouds",
                        "(Lnet/minecraft/client/renderer/RenderGlobal;FIDDD)V", false));
            }
        }
    }

    public static void patchWaterloggedFogColor(ClassNode node) {
        MethodNode method = findMethodOptional(node, "updateFogColor", "func_78466_h", "(F)V");
        if (method == null) return;
        for (AbstractInsnNode instruction : method.instructions.toArray()) {
            if (!(instruction instanceof MethodInsnNode)) continue;
            MethodInsnNode call = (MethodInsnNode) instruction;
            if (!"getFogColor".equals(call.name) || !call.desc.startsWith("(Lnet/minecraft/world/World;")) continue;
            for (AbstractInsnNode previous = previousReal(call); previous != null; previous = previousReal(previous)) {
                if (!(previous instanceof MethodInsnNode)) continue;
                MethodInsnNode lookup = (MethodInsnNode) previous;
                if (!("getBlockState".equals(lookup.name) || "func_180495_p".equals(lookup.name))
                        || !"(Lnet/minecraft/util/math/BlockPos;)Lnet/minecraft/block/state/IBlockState;".equals(lookup.desc)) continue;
                method.instructions.insert(lookup, list(new VarInsnNode(Opcodes.FLOAD, 1),
                        new MethodInsnNode(Opcodes.INVOKESTATIC, CLIENT_HOOKS, "waterloggedFogColorState",
                                "(Lnet/minecraft/block/state/IBlockState;F)Lnet/minecraft/block/state/IBlockState;", false)));
                return;
            }
            return;
        }
    }

    public static void patchModernFog(ClassNode node, MethodNode worldPass, boolean actiniumRenderEvents) {
        String fog = "xy177/farmersfuturedelight/client/ModernFogRendering";
        patchWaterloggedFogColor(node);
        MethodNode setupFog = findMethodOptional(node, "setupFog", "func_78468_a", "(IF)V");
        FieldNode far = rendererField(node, "farPlaneDistance", "field_78530_s", "F");
        if (!actiniumRenderEvents && setupFog != null && far != null) {
            for (AbstractInsnNode instruction : setupFog.instructions.toArray()) {
                if (instruction.getOpcode() != Opcodes.RETURN) continue;
                setupFog.instructions.insertBefore(instruction, list(
                        new VarInsnNode(Opcodes.ILOAD, 1),
                        new VarInsnNode(Opcodes.FLOAD, 2),
                        new VarInsnNode(Opcodes.ALOAD, 0),
                        new FieldInsnNode(Opcodes.GETFIELD, node.name, far.name, far.desc),
                        new MethodInsnNode(Opcodes.INVOKESTATIC, fog, "setupDarknessFog", "(IFF)V", false)));
            }
        }
        worldPass.instructions.insert(new MethodInsnNode(Opcodes.INVOKESTATIC, fog, "beginWorldPass", "()V", false));
        boolean actiniumIris = FFDCoreCompat.hasActiniumIrisMixins();
        boolean capturedSky = false;
        for (AbstractInsnNode instruction : worldPass.instructions.toArray()) {
            if (!(instruction instanceof MethodInsnNode)) continue;
            MethodInsnNode call = (MethodInsnNode) instruction;
            if (!capturedSky && ("setupFog".equals(call.name) || "func_78468_a".equals(call.name))
                    && "(IF)V".equals(call.desc)) {
                AbstractInsnNode mode = previousReal(previousReal(call));
                if (mode != null && mode.getOpcode() == Opcodes.ICONST_0) {
                    worldPass.instructions.insertBefore(mode, list(
                            new VarInsnNode(Opcodes.FLOAD, 2),
                            new MethodInsnNode(Opcodes.INVOKESTATIC, fog, "captureSky", "(F)V", false)));
                    capturedSky = true;
                }
            }
            if (actiniumIris || !"net/minecraft/client/renderer/RenderGlobal".equals(call.owner)) continue;
            if (("renderSky".equals(call.name) || "func_174976_a".equals(call.name)) && "(FI)V".equals(call.desc)) {
                worldPass.instructions.set(call, new MethodInsnNode(Opcodes.INVOKESTATIC,
                        "xy177/farmersfuturedelight/client/DarknessClientEffects", "renderSky",
                        "(Lnet/minecraft/client/renderer/RenderGlobal;FI)V", false));
            } else if (("renderBlockLayer".equals(call.name) || "func_174977_a".equals(call.name))
                    && "(Lnet/minecraft/util/BlockRenderLayer;DILnet/minecraft/entity/Entity;)I".equals(call.desc)) {
                call.setOpcode(Opcodes.INVOKESTATIC);
                call.owner = fog;
                call.name = "renderLayer";
                call.desc = "(Lnet/minecraft/client/renderer/RenderGlobal;"
                        + "Lnet/minecraft/util/BlockRenderLayer;DILnet/minecraft/entity/Entity;)I";
                call.itf = false;
            }
        }
        if (actiniumIris) return;
        MethodNode renderHand = findMethodOptional(node, "renderHand", "func_78476_b", "(FI)V");
        if (renderHand == null) return;
        for (AbstractInsnNode instruction : renderHand.instructions.toArray()) {
            if (!(instruction instanceof MethodInsnNode)) continue;
            MethodInsnNode call = (MethodInsnNode) instruction;
            if ("net/minecraft/client/renderer/ItemRenderer".equals(call.owner)
                    && ("renderItemInFirstPerson".equals(call.name) || "func_78440_a".equals(call.name))
                    && "(F)V".equals(call.desc)) {
                call.setOpcode(Opcodes.INVOKESTATIC);
                call.owner = fog;
                call.name = "renderHand";
                call.desc = "(Lnet/minecraft/client/renderer/ItemRenderer;F)V";
                call.itf = false;
            }
        }
    }

    public static void patchLiveSpyglassOverlay(ClassNode node) {
        if (!FFDCoreCompat.isGnetumPresent()) return;
        MethodNode render = findMethod(node, "updateCameraAndRender", "func_181560_a", "(FJ)V");
        for (AbstractInsnNode instruction : render.instructions.toArray()) {
            if (!(instruction instanceof MethodInsnNode)) continue;
            MethodInsnNode call = (MethodInsnNode) instruction;
            if ("net/minecraft/client/gui/GuiIngame".equals(call.owner)
                    && ("renderGameOverlay".equals(call.name) || "func_175180_a".equals(call.name))
                    && "(F)V".equals(call.desc)) {
                // Gnetum composites its cached HUD inside this call.
                render.instructions.insert(call, new MethodInsnNode(Opcodes.INVOKESTATIC,
                        "xy177/farmersfuturedelight/client/ClientEventHandler",
                        "renderSpyglassAfterCachedHud", "()V", false));
                FFDCoreCompat.gnetumSpyglassHookInstalled = true;
                LOGGER.info("Patched live spyglass overlay for Gnetum");
                return;
            }
        }
        LOGGER.warn("Skipped live spyglass overlay: EntityRenderer has no HUD render call");
    }

    public static void patchConduitLightmap(ClassNode node, MethodNode lightmap) {
        MethodNode brightness = findMethodOptional(node, "getNightVisionBrightness", "func_180438_a",
                "(Lnet/minecraft/entity/EntityLivingBase;F)F");
        if (brightness == null || (brightness.access & Opcodes.ACC_STATIC) != 0) {
            LOGGER.warn("Skipped conduit-power lightmap patch: no compatible EntityRenderer.getNightVisionBrightness method");
            return;
        }
        String waterRenderer = "xy177/farmersfuturedelight/client/ModernWaterRendering";
        int patched = 0;
        for (AbstractInsnNode instruction = lightmap.instructions.getFirst();
                instruction != null; instruction = instruction.getNext()) {
            if (!(instruction instanceof MethodInsnNode)) {
                continue;
            }
            MethodInsnNode call = (MethodInsnNode) instruction;
            AbstractInsnNode potion = previousReal(call);
            if (call.getOpcode() == Opcodes.INVOKEVIRTUAL
                    && ("isPotionActive".equals(call.name) || "func_70644_a".equals(call.name))
                    && "(Lnet/minecraft/potion/Potion;)Z".equals(call.desc)
                    && potion instanceof FieldInsnNode && potion.getOpcode() == Opcodes.GETSTATIC
                    && "Lnet/minecraft/potion/Potion;".equals(((FieldInsnNode) potion).desc)
                    && ("NIGHT_VISION".equals(((FieldInsnNode) potion).name)
                    || "field_76439_r".equals(((FieldInsnNode) potion).name))) {
                AbstractInsnNode test = nextReal(call);
                if (!(test instanceof JumpInsnNode) || test.getOpcode() != Opcodes.IFEQ) {
                    continue;
                }
                JumpInsnNode nightVisionCheck = (JumpInsnNode) test;
                LabelNode skipVision = nightVisionCheck.label;
                LabelNode checkConduit = new LabelNode();
                LabelNode applyVision = new LabelNode();
                int playerLocal = lightmap.maxLocals++;
                lightmap.instructions.insertBefore(potion, list(
                        new InsnNode(Opcodes.DUP),
                        new VarInsnNode(Opcodes.ASTORE, playerLocal)));
                nightVisionCheck.label = checkConduit;
                lightmap.instructions.insert(nightVisionCheck, applyVision);
                lightmap.instructions.insertBefore(skipVision, list(
                        new JumpInsnNode(Opcodes.GOTO, skipVision),
                        checkConduit,
                        new VarInsnNode(Opcodes.ALOAD, playerLocal),
                        new MethodInsnNode(Opcodes.INVOKESTATIC, waterRenderer, "conduitLightmapVision",
                                "(Lnet/minecraft/entity/EntityLivingBase;)F", false),
                        new InsnNode(Opcodes.FCONST_0),
                        new InsnNode(Opcodes.FCMPL),
                        new JumpInsnNode(Opcodes.IFGT, applyVision)));
                patched++;
            }
        }
        if (patched == 0) {
            LOGGER.warn("Skipped conduit-power lightmap patch: no compatible night-vision check in EntityRenderer.updateLightmap");
            return;
        }
        boolean named = "getNightVisionBrightness".equals(brightness.name);
        LabelNode vanilla = new LabelNode();
        brightness.instructions.insert(list(
                new VarInsnNode(Opcodes.ALOAD, 1),
                new FieldInsnNode(Opcodes.GETSTATIC, "net/minecraft/init/MobEffects",
                        named ? "NIGHT_VISION" : "field_76439_r",
                        "Lnet/minecraft/potion/Potion;"),
                new MethodInsnNode(Opcodes.INVOKEVIRTUAL, "net/minecraft/entity/EntityLivingBase",
                        named ? "isPotionActive" : "func_70644_a",
                        "(Lnet/minecraft/potion/Potion;)Z", false),
                new JumpInsnNode(Opcodes.IFNE, vanilla),
                new VarInsnNode(Opcodes.ALOAD, 1),
                new MethodInsnNode(Opcodes.INVOKESTATIC, waterRenderer, "conduitLightmapVision",
                        "(Lnet/minecraft/entity/EntityLivingBase;)F", false),
                new InsnNode(Opcodes.FRETURN),
                vanilla));
        LOGGER.info("Patched conduit-power lightmap vision");
    }

    public static void patchDarknessLightmap(ClassNode node, MethodNode lightmap) {
        FieldNode colors = rendererField(node, "lightmapColors", "field_78504_Q", "[I");
        FieldNode flicker = rendererField(node, "torchFlickerX", "field_78514_e", "F");
        FieldNode bossPrevious = rendererField(node, "bossColorModifierPrev", "field_82832_V", "F");
        FieldNode bossCurrent = rendererField(node, "bossColorModifier", "field_82831_U", "F");
        if (colors == null || flicker == null || bossPrevious == null || bossCurrent == null) return;
        for (AbstractInsnNode instruction = lightmap.instructions.getFirst(); instruction != null; instruction = instruction.getNext()) {
            if (!(instruction instanceof MethodInsnNode)) continue;
            MethodInsnNode call = (MethodInsnNode) instruction;
            if (!"net/minecraft/client/renderer/texture/DynamicTexture".equals(call.owner) || !"()V".equals(call.desc)
                    || !("updateDynamicTexture".equals(call.name) || "func_110564_a".equals(call.name))) continue;
            lightmap.instructions.insertBefore(call, list(
                    new VarInsnNode(Opcodes.ALOAD, 0),
                    new FieldInsnNode(Opcodes.GETFIELD, node.name, colors.name, colors.desc),
                    new VarInsnNode(Opcodes.FLOAD, 1),
                    new VarInsnNode(Opcodes.ALOAD, 0),
                    new FieldInsnNode(Opcodes.GETFIELD, node.name, flicker.name, flicker.desc),
                    new VarInsnNode(Opcodes.ALOAD, 0),
                    new FieldInsnNode(Opcodes.GETFIELD, node.name, bossPrevious.name, bossPrevious.desc),
                    new VarInsnNode(Opcodes.ALOAD, 0),
                    new FieldInsnNode(Opcodes.GETFIELD, node.name, bossCurrent.name, bossCurrent.desc),
                    new MethodInsnNode(Opcodes.INVOKESTATIC, "xy177/farmersfuturedelight/client/DarknessClientEffects",
                            "updateLightmap", "([IFFFF)V", false)));
            LOGGER.info("Patched darkness lightmap intensity");
        }
    }

    public static FieldNode rendererField(ClassNode node, String name, String srg, String descriptor) {
        for (FieldNode field : node.fields) {
            if (descriptor.equals(field.desc) && (name.equals(field.name) || srg.equals(field.name))) return field;
        }
        return null;
    }

    public static byte[] transformMoBendsItemActions(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode action = findMethod(node, "getAction", "getAction",
                "(Lnet/minecraft/entity/EntityLivingBase;Lnet/minecraft/item/ItemStack;)"
                        + "Lnet/minecraft/client/model/ModelBiped$ArmPose;");
        replaceMoBendsItemUseActions(action);
        MethodNode method = findMethod(node, "perform", "perform",
                "(Lgoblinbob/mobends/standard/data/BipedEntityData;Lnet/minecraft/util/EnumHandSide;"
                        + "Lnet/minecraft/item/ItemStack;Lnet/minecraft/item/ItemStack;Lnet/minecraft/item/Item;)V");
        LabelNode original = new LabelNode();
        InsnList hook = list(new VarInsnNode(Opcodes.ALOAD, 1), new VarInsnNode(Opcodes.ALOAD, 1),
                new MethodInsnNode(Opcodes.INVOKEVIRTUAL,
                        "goblinbob/mobends/standard/data/BipedEntityData", "getEntity",
                        "()Lnet/minecraft/entity/EntityLivingBase;", false),
                new MethodInsnNode(Opcodes.INVOKESTATIC, MO_BENDS_COMPAT, "hasCustomPose",
                        "(Ljava/lang/Object;Lnet/minecraft/entity/EntityLivingBase;)Z", false),
                new JumpInsnNode(Opcodes.IFEQ, original), new VarInsnNode(Opcodes.ALOAD, 0),
                new MethodInsnNode(Opcodes.INVOKEVIRTUAL, node.name, "clearAction", "()V", false));
        String[] fields = {"currentUseActionType", "currentAttackActionType", "actionBit"};
        for (String name : fields) {
            FieldNode field = node.fields.stream().filter(candidate -> name.equals(candidate.name))
                    .findFirst().orElseThrow(() -> new IllegalStateException("Missing Mo' Bends field " + name));
            hook.add(list(new VarInsnNode(Opcodes.ALOAD, 0), new InsnNode(Opcodes.ACONST_NULL),
                    new FieldInsnNode(Opcodes.PUTFIELD, node.name, field.name, field.desc)));
        }
        hook.add(new InsnNode(Opcodes.RETURN));
        hook.add(original);
        method.instructions.insert(hook);
        LOGGER.info("Patched Mo' Bends modern item actions");
        return writeWithFrames(node);
    }

    public static byte[] transformMoBendsBowChecks(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode method = findMethod(node, "isDrawingBow", "isDrawingBow", "()Z");
        replaceMoBendsItemUseActions(method);
        LOGGER.info("Patched Mo' Bends modern item bow checks");
        return write(node);
    }

    public static void replaceMoBendsItemUseActions(MethodNode method) {
        int patched = 0;
        for (AbstractInsnNode instruction : method.instructions.toArray()) {
            if (!(instruction instanceof MethodInsnNode)) continue;
            MethodInsnNode call = (MethodInsnNode) instruction;
            if ("net/minecraft/item/ItemStack".equals(call.owner)
                    && ("getItemUseAction".equals(call.name) || "func_77975_n".equals(call.name))
                    && "()Lnet/minecraft/item/EnumAction;".equals(call.desc)) {
                call.setOpcode(Opcodes.INVOKESTATIC);
                call.owner = MO_BENDS_COMPAT;
                call.name = "getItemUseAction";
                call.desc = "(Lnet/minecraft/item/ItemStack;)Lnet/minecraft/item/EnumAction;";
                call.itf = false;
                patched++;
            }
        }
        require(patched > 0, "Missing Mo' Bends item use action in " + method.name);
    }

    public static byte[] transformMoBendsAnimations(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode method = findMethodOptional(node, "performAnimations", "performAnimations",
                "(Lgoblinbob/mobends/core/data/LivingEntityData;Ljava/lang/String;"
                        + "Lnet/minecraft/client/renderer/entity/RenderLivingBase;F)V");
        if (method == null) return basicClass;
        int patched = insertBeforeReturns(method, list(new VarInsnNode(Opcodes.ALOAD, 1),
                new VarInsnNode(Opcodes.ALOAD, 1),
                new MethodInsnNode(Opcodes.INVOKEVIRTUAL, "goblinbob/mobends/core/data/LivingEntityData",
                        "getEntity", "()Lnet/minecraft/entity/EntityLivingBase;", false),
                new VarInsnNode(Opcodes.FLOAD, 4),
                new MethodInsnNode(Opcodes.INVOKESTATIC, MO_BENDS_COMPAT, "applyPose",
                        "(Ljava/lang/Object;Lnet/minecraft/entity/EntityLivingBase;F)V", false)));
        require(patched > 0, "Missing Mo' Bends animation return");
        LOGGER.info("Patched Mo' Bends player pose integration");
        return write(node);
    }

    public static byte[] transformMoBendsEntityRendering(byte[] basicClass) {
        ClassNode node = read(basicClass);
        for (String name : new String[] {"beforeLivingRender", "afterLivingRender"}) {
            String event = "beforeLivingRender".equals(name) ? "Pre" : "Post";
            String eventType = "net/minecraftforge/client/event/RenderLivingEvent$" + event;
            MethodNode method = findMethod(node, name, name, "(L" + eventType + ";)V");
            prependConditionBranch(method, list(new VarInsnNode(Opcodes.ALOAD, 1),
                    new MethodInsnNode(Opcodes.INVOKEVIRTUAL, eventType, "getEntity",
                            "()Lnet/minecraft/entity/EntityLivingBase;", false),
                    new MethodInsnNode(Opcodes.INVOKESTATIC, MO_BENDS_COMPAT, "isRenderingModern",
                            "(Lnet/minecraft/entity/EntityLivingBase;)Z", false)),
                    list(new InsnNode(Opcodes.RETURN)));
        }
        LOGGER.info("Patched Mo' Bends modern entity render handoff");
        return write(node);
    }

    public static byte[] transformMoBendsSwimming(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode method = findMethod(node, "perform", "perform",
                "(Lgoblinbob/mobends/standard/data/PlayerData;)Ljava/util/Collection;");
        int patched = 0;
        for (AbstractInsnNode instruction : method.instructions.toArray()) {
            if (!(instruction instanceof MethodInsnNode)) continue;
            MethodInsnNode call = (MethodInsnNode) instruction;
            if (("getTicksElytraFlying".equals(call.name) || "func_184599_cB".equals(call.name))
                    && "()I".equals(call.desc)) {
                call.setOpcode(Opcodes.INVOKESTATIC);
                call.owner = MO_BENDS_COMPAT;
                call.name = "getElytraFlyingTicks";
                call.desc = "(Lnet/minecraft/entity/EntityLivingBase;)I";
                call.itf = false;
                patched++;
            }
        }
        require(patched == 1, "Expected one Mo' Bends elytra check, patched " + patched);
        LOGGER.info("Patched Mo' Bends swimming pose priority");
        return write(node);
    }

    public static byte[] transformItemRenderer(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode method = findMethod(node, "updateEquippedItem", "func_78441_a", "()V");
        for (AbstractInsnNode instruction : method.instructions.toArray()) {
            if (!(instruction instanceof MethodInsnNode)) continue;
            MethodInsnNode call = (MethodInsnNode) instruction;
            if (!"(F)F".equals(call.desc)
                    || !("getCooledAttackStrength".equals(call.name) || "func_184825_o".equals(call.name))) continue;
            method.instructions.set(call, new MethodInsnNode(Opcodes.INVOKESTATIC,
                    "xy177/farmersfuturedelight/client/SpearClientEffects", "equipStrength",
                    "(Lnet/minecraft/entity/player/EntityPlayer;F)F", false));
            return write(node);
        }
        throw new IllegalStateException("Missing first-person equipped item cooldown");
    }

    public static byte[] transformModelBiped(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode method = findMethod(node, "setRotationAngles", "func_78087_a",
                "(FFFFFFLnet/minecraft/entity/Entity;)V");
        int limbSwingLocal = method.maxLocals;
        int limbSwingAmountLocal = limbSwingLocal + 1;
        int ageInTicksLocal = limbSwingLocal + 2;
        int entityLocal = limbSwingLocal + 3;
        method.maxLocals += 4;
        InsnList savedArguments = list(
                new VarInsnNode(Opcodes.FLOAD, 1),
                new VarInsnNode(Opcodes.FSTORE, limbSwingLocal),
                new VarInsnNode(Opcodes.FLOAD, 2),
                new VarInsnNode(Opcodes.FSTORE, limbSwingAmountLocal),
                new VarInsnNode(Opcodes.FLOAD, 3),
                new VarInsnNode(Opcodes.FSTORE, ageInTicksLocal),
                new VarInsnNode(Opcodes.ALOAD, 7),
                new VarInsnNode(Opcodes.ASTORE, entityLocal));
        AbstractInsnNode insertionPoint = method.instructions.getFirst();
        while (insertionPoint instanceof LabelNode
                || insertionPoint instanceof LineNumberNode
                || insertionPoint instanceof FrameNode) {
            insertionPoint = insertionPoint.getNext();
        }
        if (insertionPoint == null) {
            method.instructions.add(savedArguments);
        } else {
            method.instructions.insertBefore(insertionPoint, savedArguments);
        }
        for (AbstractInsnNode instruction : method.instructions.toArray()) {
            if (!(instruction instanceof FieldInsnNode) || instruction.getOpcode() != Opcodes.GETFIELD) continue;
            FieldInsnNode field = (FieldInsnNode) instruction;
            if (!"F".equals(field.desc)
                    || !("swingProgress".equals(field.name) || "field_78095_p".equals(field.name))) continue;
            method.instructions.insert(field, list(new VarInsnNode(Opcodes.ALOAD, entityLocal),
                    new MethodInsnNode(Opcodes.INVOKESTATIC,
                            "xy177/farmersfuturedelight/client/SpearClientEffects", "legacySwingProgress",
                            "(FLnet/minecraft/entity/Entity;)F", false)));
            break;
        }
        int patched = insertBeforeReturns(method, list(
                 new VarInsnNode(Opcodes.ALOAD, 0),
                 new VarInsnNode(Opcodes.FLOAD, limbSwingLocal),
                 new VarInsnNode(Opcodes.FLOAD, limbSwingAmountLocal),
                 new VarInsnNode(Opcodes.FLOAD, ageInTicksLocal),
                 new VarInsnNode(Opcodes.ALOAD, entityLocal),
                 new MethodInsnNode(Opcodes.INVOKESTATIC, CLIENT_SWIMMING_HOOKS,
                         "applyModelPose",
                         "(Lnet/minecraft/client/model/ModelBiped;FFFLnet/minecraft/entity/Entity;)V", false),
                 new VarInsnNode(Opcodes.ALOAD, 0),
                 new VarInsnNode(Opcodes.FLOAD, ageInTicksLocal),
                 new VarInsnNode(Opcodes.ALOAD, entityLocal),
                 new MethodInsnNode(Opcodes.INVOKESTATIC, "xy177/farmersfuturedelight/client/SpearClientEffects",
                         "poseArms", "(Lnet/minecraft/client/model/ModelBiped;FLnet/minecraft/entity/Entity;)V", false)));
        require(patched > 0, "Missing ModelBiped setRotationAngles return");
        LOGGER.info("Patched player swimming model animation");
        return writeWithFrames(node);
    }

    public static byte[] transformModelZombie(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode method = findMethod(node, "setRotationAngles", "func_78087_a",
                "(FFFFFFLnet/minecraft/entity/Entity;)V");
        for (AbstractInsnNode instruction : method.instructions.toArray()) {
            if (!(instruction instanceof MethodInsnNode) || instruction.getOpcode() != Opcodes.INVOKESPECIAL) continue;
            MethodInsnNode call = (MethodInsnNode) instruction;
            if (!"net/minecraft/client/model/ModelBiped".equals(call.owner) || !method.desc.equals(call.desc)) continue;
            LabelNode defaultPose = new LabelNode();
            method.instructions.insert(call, list(
                    new VarInsnNode(Opcodes.ALOAD, 0),
                    new VarInsnNode(Opcodes.FLOAD, 3),
                    new VarInsnNode(Opcodes.ALOAD, 7),
                    new MethodInsnNode(Opcodes.INVOKESTATIC, "xy177/farmersfuturedelight/client/SpearClientEffects",
                            "poseZombieArms", "(Lnet/minecraft/client/model/ModelBiped;FLnet/minecraft/entity/Entity;)Z", false),
                    new JumpInsnNode(Opcodes.IFEQ, defaultPose), new InsnNode(Opcodes.RETURN), defaultPose));
            return writeWithFrames(node);
        }
        throw new IllegalStateException("Missing ModelZombie biped pose call");
    }

    public static byte[] transformRenderPlayerSwimming(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode visibility = findMethod(node, "setModelVisibilities", "func_177137_d",
                "(Lnet/minecraft/client/entity/AbstractClientPlayer;)V");
        int crouchingChecksPatched = 0;
        for (AbstractInsnNode instruction : visibility.instructions.toArray()) {
            if (!(instruction instanceof MethodInsnNode)) {
                continue;
            }
            MethodInsnNode call = (MethodInsnNode) instruction;
            if (("isSneaking".equals(call.name) || "func_70093_af".equals(call.name))
                    && "()Z".equals(call.desc)) {
                visibility.instructions.insert(call, list(new VarInsnNode(Opcodes.ALOAD, 1),
                        new MethodInsnNode(Opcodes.INVOKESTATIC, GAMEPLAY_HOOKS,
                                "shouldUseCrouchingModelPose", "(ZLnet/minecraft/entity/Entity;)Z", false)));
                crouchingChecksPatched++;
            }
        }
        require(crouchingChecksPatched == 1,
                "Expected one player model crouching check, patched " + crouchingChecksPatched);
        MethodNode rotations = findMethod(node, "applyRotations", "func_77043_a",
                "(Lnet/minecraft/client/entity/AbstractClientPlayer;FFF)V");
        int elytraChecksPatched = 0;
        for (AbstractInsnNode instruction : rotations.instructions.toArray()) {
            if (!(instruction instanceof MethodInsnNode)) continue;
            MethodInsnNode call = (MethodInsnNode) instruction;
            if (("isElytraFlying".equals(call.name) || "func_184613_cA".equals(call.name))
                    && "()Z".equals(call.desc)) {
                rotations.instructions.insert(call, list(new VarInsnNode(Opcodes.ALOAD, 1),
                        new MethodInsnNode(Opcodes.INVOKESTATIC, GAMEPLAY_HOOKS, "shouldUseElytraPose",
                                "(ZLnet/minecraft/entity/EntityLivingBase;)Z", false)));
                elytraChecksPatched++;
            }
        }
        require(elytraChecksPatched == 1,
                "Expected one player elytra-pose check, patched " + elytraChecksPatched);
        int rotationPatched = insertBeforeReturns(rotations, list(
                new VarInsnNode(Opcodes.ALOAD, 1),
                new VarInsnNode(Opcodes.FLOAD, 4),
                new MethodInsnNode(Opcodes.INVOKESTATIC, CLIENT_SWIMMING_HOOKS,
                        "applyPlayerRotations",
                        "(Lnet/minecraft/client/entity/AbstractClientPlayer;F)V", false)));
        require(rotationPatched > 0, "Missing RenderPlayer applyRotations return");

        int armMethods = 0;
        String[] names = {"renderRightArm", "renderLeftArm"};
        String[] srgNames = {"func_177138_b", "func_177139_c"};
        for (int index = 0; index < names.length; index++) {
            MethodNode arm = findMethod(node, names[index], srgNames[index],
                    "(Lnet/minecraft/client/entity/AbstractClientPlayer;)V");
            arm.instructions.insertBefore(arm.instructions.getFirst(), list(
                    new MethodInsnNode(Opcodes.INVOKESTATIC, CLIENT_SWIMMING_HOOKS,
                            "beginFirstPersonArm", "()V", false)));
            int returns = insertBeforeReturns(arm, list(
                    new MethodInsnNode(Opcodes.INVOKESTATIC, CLIENT_SWIMMING_HOOKS,
                            "endFirstPersonArm", "()V", false)));
            require(returns > 0, "Missing RenderPlayer arm-render return");
            armMethods++;
        }
        require(armMethods == 2, "Expected two RenderPlayer arm methods");
        LOGGER.info("Patched player swimming body rotation and first-person arms");
        return write(node);
    }

    public static byte[] transformHeldSpyglass(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode method = findMethod(node, "renderHeldItem", "func_188358_a",
                "(Lnet/minecraft/entity/EntityLivingBase;Lnet/minecraft/item/ItemStack;"
                        + "Lnet/minecraft/client/renderer/block/model/ItemCameraTransforms$TransformType;"
                        + "Lnet/minecraft/util/EnumHandSide;)V");
        FieldNode renderer = null;
        for (FieldNode field : node.fields) {
            if ("Lnet/minecraft/client/renderer/entity/RenderLivingBase;".equals(field.desc)) {
                renderer = field;
                break;
            }
        }
        require(renderer != null, "Missing held item layer renderer");
        LabelNode vanilla = new LabelNode();
        method.instructions.insert(list(
                new VarInsnNode(Opcodes.ALOAD, 0),
                new FieldInsnNode(Opcodes.GETFIELD, node.name, renderer.name, renderer.desc),
                new VarInsnNode(Opcodes.ALOAD, 1),
                new VarInsnNode(Opcodes.ALOAD, 2),
                new VarInsnNode(Opcodes.ALOAD, 4),
                new MethodInsnNode(Opcodes.INVOKESTATIC,
                        "xy177/farmersfuturedelight/client/FFDClientSpyglassHooks", "renderHeldToEye",
                        "(Lnet/minecraft/client/renderer/entity/RenderLivingBase;"
                                + "Lnet/minecraft/entity/EntityLivingBase;Lnet/minecraft/item/ItemStack;"
                                + "Lnet/minecraft/util/EnumHandSide;)Z", false),
                new JumpInsnNode(Opcodes.IFEQ, vanilla),
                new InsnNode(Opcodes.RETURN),
                vanilla));

        String itemRenderDescriptor = "(Lnet/minecraft/entity/EntityLivingBase;Lnet/minecraft/item/ItemStack;"
                + "Lnet/minecraft/client/renderer/block/model/ItemCameraTransforms$TransformType;Z)V";
        int spearTransforms = 0;
        for (AbstractInsnNode instruction : method.instructions.toArray()) {
            if (!(instruction instanceof MethodInsnNode)) continue;
            MethodInsnNode call = (MethodInsnNode) instruction;
            if (!itemRenderDescriptor.equals(call.desc)
                    || !"net/minecraft/client/renderer/ItemRenderer".equals(
                            FMLDeobfuscatingRemapper.INSTANCE.map(call.owner))) continue;
            method.instructions.insertBefore(call, list(
                    new VarInsnNode(Opcodes.ALOAD, 1),
                    new VarInsnNode(Opcodes.ALOAD, 2),
                    new VarInsnNode(Opcodes.ALOAD, 3),
                    new VarInsnNode(Opcodes.ALOAD, 4),
                    new MethodInsnNode(Opcodes.INVOKESTATIC,
                            "xy177/farmersfuturedelight/client/SpearClientEffects", "applyThirdPersonItemPose",
                            "(Lnet/minecraft/entity/EntityLivingBase;Lnet/minecraft/item/ItemStack;"
                                    + "Lnet/minecraft/client/renderer/block/model/ItemCameraTransforms$TransformType;"
                                    + "Lnet/minecraft/util/EnumHandSide;)V", false)));
            spearTransforms++;
        }
        boolean vanillaLayer = LAYER_HELD_ITEM_CLASS.contains(
                FMLDeobfuscatingRemapper.INSTANCE.map(node.name).replace('/', '.'));
        require(spearTransforms == 1 || !vanillaLayer,
                "Expected one held item render call for third-person spear poses, found " + spearTransforms);
        LOGGER.info("Patched third-person spyglass held-to-eye rendering");
        if (spearTransforms > 0) LOGGER.info("Patched third-person spear item poses");
        return writeWithFrames(node);
    }

    public static boolean hasExternalBlockOutline(MethodNode method) {
        boolean fluidloggedRenderer = FFDCoreCompat.isFluidloggedEntityRendererPluginPresent();
        if (!FFDCoreCompat.isFutureMcBlockOutlinePresent() && !fluidloggedRenderer) {
            return false;
        }
        for (AbstractInsnNode instruction = method.instructions.getFirst();
                instruction != null; instruction = instruction.getNext()) {
            if (!(instruction instanceof JumpInsnNode) || instruction.getOpcode() != Opcodes.IFNULL) {
                continue;
            }
            AbstractInsnNode hit = previousReal(instruction);
            AbstractInsnNode entity = nextReal(instruction);
            if (fluidloggedRenderer && isIntConstant(entity, 0)) {
                AbstractInsnNode materialBranch = nextReal(entity);
                if (!(materialBranch instanceof JumpInsnNode)
                        || materialBranch.getOpcode() != Opcodes.IFNE
                        || ((JumpInsnNode) materialBranch).label
                                != ((JumpInsnNode) instruction).label) {
                    continue;
                }
                entity = nextReal(materialBranch);
            }
            AbstractInsnNode cast = nextReal(entity);
            if (!(hit instanceof FieldInsnNode) || hit.getOpcode() != Opcodes.GETFIELD
                    || !"Lnet/minecraft/util/math/RayTraceResult;".equals(((FieldInsnNode) hit).desc)
                    || !("objectMouseOver".equals(((FieldInsnNode) hit).name)
                            || "field_71476_x".equals(((FieldInsnNode) hit).name))
                    || !(entity instanceof VarInsnNode) || entity.getOpcode() != Opcodes.ALOAD
                    || !(cast instanceof TypeInsnNode)
                    || cast.getOpcode() != Opcodes.CHECKCAST
                    || !"net/minecraft/entity/player/EntityPlayer"
                            .equals(((TypeInsnNode) cast).desc)) {
                continue;
            }
            for (AbstractInsnNode cursor = cast.getNext();
                    cursor != null && cursor != ((JumpInsnNode) instruction).label;
                    cursor = cursor.getNext()) {
                if (cursor instanceof MethodInsnNode) {
                    MethodInsnNode call = (MethodInsnNode) cursor;
                    if (call.getOpcode() == Opcodes.INVOKEVIRTUAL
                            && "net/minecraft/client/renderer/RenderGlobal".equals(call.owner)
                            && ("drawSelectionBox".equals(call.name) || "func_72731_b".equals(call.name))
                            && "(Lnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/util/math/RayTraceResult;IF)V"
                                    .equals(call.desc)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    public static byte[] transformEntityBat(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode method = findMethod(node, "updateAITasks", "func_70619_bc", "()V");
        int patched = 0;
        for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null;
                instruction = instruction.getNext()) {
            if (!(instruction instanceof MethodInsnNode)) {
                continue;
            }
            MethodInsnNode call = (MethodInsnNode) instruction;
            if (call.getOpcode() != Opcodes.INVOKEVIRTUAL
                    || !"net/minecraft/util/math/BlockPos".equals(call.owner)
                    || !("getY".equals(call.name) || "func_177956_o".equals(call.name))
                    || !"()I".equals(call.desc)) {
                continue;
            }
            AbstractInsnNode one = nextReal(call);
            AbstractInsnNode branch = nextReal(one);
            if (!isIntConstant(one, 1) || !(branch instanceof JumpInsnNode)
                    || branch.getOpcode() != Opcodes.IF_ICMPGE) {
                continue;
            }
            method.instructions.insertBefore(one, list(
                    new VarInsnNode(Opcodes.ALOAD, 0),
                    new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "batFlightMinTargetY",
                            "(Lnet/minecraft/entity/Entity;)I", false)));
            method.instructions.remove(one);
            patched++;
        }
        require(patched == 1, "Expected one bat flight-target lower bound, patched " + patched);
        MethodNode spawn = findMethod(node, "getCanSpawnHere", "func_70601_bi", "()Z");
        LabelNode checkGround = new LabelNode();
        replace(spawn, list(new VarInsnNode(Opcodes.ALOAD, 0), new MethodInsnNode(Opcodes.INVOKESTATIC,
                        GAMEPLAY_HOOKS, "canBatSpawn", "(Lnet/minecraft/entity/passive/EntityBat;)Z", false),
                new JumpInsnNode(Opcodes.IFNE, checkGround), new InsnNode(Opcodes.ICONST_0),
                new InsnNode(Opcodes.IRETURN), checkGround, new FrameNode(Opcodes.F_SAME, 0, null, 0, null),
                new VarInsnNode(Opcodes.ALOAD, 0),
                new MethodInsnNode(Opcodes.INVOKESPECIAL, node.superName, spawn.name, "()Z", false),
                new InsnNode(Opcodes.IRETURN)));
        LOGGER.info("Patched bat flight and spawn height bounds");
        return write(node);
    }

    public static byte[] transformEntitySlime(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode spawn = findMethod(node, "getCanSpawnHere", "func_70601_bi", "()Z");
        int patched = 0;
        for (AbstractInsnNode instruction : spawn.instructions.toArray()) {
            if (!(instruction instanceof FieldInsnNode) || instruction.getOpcode() != Opcodes.GETSTATIC) {
                continue;
            }
            FieldInsnNode field = (FieldInsnNode) instruction;
            AbstractInsnNode branch = nextReal(field);
            if (!"net/minecraft/init/Biomes".equals(field.owner)
                    || !"Lnet/minecraft/world/biome/Biome;".equals(field.desc)
                    || !("SWAMPLAND".equals(field.name) || "field_76780_h".equals(field.name))
                    || !(branch instanceof JumpInsnNode) || branch.getOpcode() != Opcodes.IF_ACMPNE) {
                continue;
            }
            spawn.instructions.set(field, new MethodInsnNode(Opcodes.INVOKESTATIC, GAMEPLAY_HOOKS,
                    "isSurfaceSlimeBiome", "(Lnet/minecraft/world/biome/Biome;)Z", false));
            ((JumpInsnNode) branch).setOpcode(Opcodes.IFEQ);
            patched++;
        }
        require(patched == 1, "Expected one surface slime biome check, patched " + patched);
        LOGGER.info("Patched surface slime biome check");
        return write(node);
    }

    public static void patchPowderSnowJump(ClassNode node) {
        MethodNode method = findMethod(node, "onLivingUpdate", "func_70636_d", "()V");
        AbstractInsnNode jumpSection = null;
        for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null;
             instruction = instruction.getNext()) {
            if (instruction instanceof LdcInsnNode
                    && "jump".equals(((LdcInsnNode) instruction).cst)) {
                jumpSection = instruction;
                break;
            }
        }
        require(jumpSection != null, "Could not find EntityLivingBase jump profiler section");

        FieldInsnNode jumpingField = null;
        for (AbstractInsnNode instruction = jumpSection.getNext(); instruction != null;
             instruction = instruction.getNext()) {
            if (instruction instanceof LdcInsnNode
                    && "travel".equals(((LdcInsnNode) instruction).cst)) {
                break;
            }
            if (instruction instanceof FieldInsnNode
                    && instruction.getOpcode() == Opcodes.GETFIELD
                    && "Z".equals(((FieldInsnNode) instruction).desc)) {
                jumpingField = (FieldInsnNode) instruction;
                break;
            }
        }
        require(jumpingField != null, "Could not find EntityLivingBase jumping field");
        AbstractInsnNode entityLoad = previousReal(jumpingField);
        require(entityLoad instanceof VarInsnNode && entityLoad.getOpcode() == Opcodes.ALOAD
                        && ((VarInsnNode) entityLoad).var == 0,
                "Unexpected EntityLivingBase jumping-field load pattern");
        AbstractInsnNode falseJump = nextReal(jumpingField);
        require(falseJump instanceof JumpInsnNode
                        && falseJump.getOpcode() == Opcodes.IFEQ,
                "Unexpected EntityLivingBase jumping branch pattern");
        method.instructions.insert(falseJump, list(
                new VarInsnNode(Opcodes.ALOAD, 0),
                new MethodInsnNode(Opcodes.INVOKESTATIC, GAMEPLAY_HOOKS,
                        "handlePowderSnowJump",
                        "(Lnet/minecraft/entity/EntityLivingBase;)V", false)));
    }

    public static byte[] transformEntityArrow(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode method = findMethod(node, "onUpdate", "func_70071_h_", "()V");
        require(patchProjectileFire(method) == 1, "Expected one arrow fire-path hook");
        int patched = 0;
        for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null;
             instruction = instruction.getNext()) {
            if (!(instruction instanceof MethodInsnNode)) {
                continue;
            }
            MethodInsnNode call = (MethodInsnNode) instruction;
            if (call.getOpcode() == Opcodes.INVOKEVIRTUAL
                    && "(Lnet/minecraft/util/math/RayTraceResult;)V".equals(call.desc)
                    && ("onHit".equals(call.name) || "func_184549_a".equals(call.name))) {
                method.instructions.insertBefore(call, list(
                        new InsnNode(Opcodes.DUP2),
                        new MethodInsnNode(Opcodes.INVOKESTATIC, GAMEPLAY_HOOKS,
                                "onArrowImpact", "(Lnet/minecraft/entity/projectile/EntityArrow;"
                                        + "Lnet/minecraft/util/math/RayTraceResult;)V", false)));
                patched++;
            }
        }
        if (patched == 0) {
            LOGGER.warn("Skipped candle ignition arrow-impact hook because no compatible EntityArrow.onHit call was found");
        } else {
            require(patched == 1, "Expected one accepted arrow-impact hook, patched " + patched);
            LOGGER.info("Patched candle ignition after arrow-impact event cancellation");
        }
        MethodNode clinit = findMethod(node, "<clinit>", "<clinit>", "()V");
        insertBeforeReturns(clinit, list(new MethodInsnNode(Opcodes.INVOKESTATIC,
                CROSSBOW_ARROW_HOOKS, "initialize", "()V", false)));
        MethodNode init = findMethod(node, "entityInit", "func_70088_a", "()V");
        insertBeforeReturns(init, list(new VarInsnNode(Opcodes.ALOAD, 0),
                new MethodInsnNode(Opcodes.INVOKESTATIC, CROSSBOW_ARROW_HOOKS, "register",
                        "(Lnet/minecraft/entity/projectile/EntityArrow;)V", false)));
        method.instructions.insert(list(new VarInsnNode(Opcodes.ALOAD, 0),
                new MethodInsnNode(Opcodes.INVOKESTATIC, CROSSBOW_ARROW_HOOKS, "tick",
                        "(Lnet/minecraft/entity/projectile/EntityArrow;)V", false)));
        String[] mcpNames = {"writeEntityToNBT", "readEntityFromNBT"};
        String[] srgNames = {"func_70014_b", "func_70037_a"};
        String[] hooks = {"write", "read"};
        for (int index = 0; index < hooks.length; index++) {
            MethodNode data = findMethod(node, mcpNames[index], srgNames[index],
                    "(Lnet/minecraft/nbt/NBTTagCompound;)V");
            insertBeforeReturns(data, list(new VarInsnNode(Opcodes.ALOAD, 0),
                    new VarInsnNode(Opcodes.ALOAD, 1),
                    new MethodInsnNode(Opcodes.INVOKESTATIC, CROSSBOW_ARROW_HOOKS, hooks[index],
                            "(Lnet/minecraft/entity/projectile/EntityArrow;"
                                    + "Lnet/minecraft/nbt/NBTTagCompound;)V", false)));
        }
        MethodNode find = findMethod(node, "findEntityOnPath", "func_184551_a",
                "(Lnet/minecraft/util/math/Vec3d;Lnet/minecraft/util/math/Vec3d;)Lnet/minecraft/entity/Entity;");
        int targetLists = 0;
        for (AbstractInsnNode instruction : find.instructions.toArray()) {
            if (!(instruction instanceof MethodInsnNode)) continue;
            MethodInsnNode call = (MethodInsnNode) instruction;
            if (("getEntitiesInAABBexcluding".equals(call.name) || "func_175674_a".equals(call.name))
                    && call.desc.endsWith("Ljava/util/List;")) {
                find.instructions.insert(call, list(new VarInsnNode(Opcodes.ALOAD, 0),
                        new MethodInsnNode(Opcodes.INVOKESTATIC,
                                "xy177/farmersfuturedelight/common/entity/EntityParched", "filterMountedArrowTargets",
                                "(Ljava/util/List;Lnet/minecraft/entity/projectile/EntityArrow;)Ljava/util/List;", false),
                        new VarInsnNode(Opcodes.ALOAD, 0),
                        new MethodInsnNode(Opcodes.INVOKESTATIC, CROSSBOW_ARROW_HOOKS, "filterTargets",
                                "(Ljava/util/List;Lnet/minecraft/entity/projectile/EntityArrow;)Ljava/util/List;", false)));
                targetLists++;
            }
        }
        require(targetLists == 1, "Expected one native arrow target list, patched " + targetLists);
        MethodNode hit = findMethod(node, "onHit", "func_184549_a",
                "(Lnet/minecraft/util/math/RayTraceResult;)V");
        int discards = 0;
        int sounds = 0;
        for (AbstractInsnNode instruction : hit.instructions.toArray()) {
            if (!(instruction instanceof MethodInsnNode)) continue;
            MethodInsnNode call = (MethodInsnNode) instruction;
            if (("setDead".equals(call.name) || "func_70106_y".equals(call.name))
                    && "()V".equals(call.desc) && discards++ == 0) {
                AbstractInsnNode receiver = previousReal(call);
                AbstractInsnNode end = nextReal(call);
                if (receiver instanceof VarInsnNode && receiver.getOpcode() == Opcodes.ALOAD
                        && ((VarInsnNode) receiver).var == 0 && end instanceof JumpInsnNode
                        && end.getOpcode() == Opcodes.GOTO) {
                    hit.instructions.insertBefore(receiver, list(new VarInsnNode(Opcodes.ALOAD, 0),
                            new MethodInsnNode(Opcodes.INVOKESTATIC, CROSSBOW_ARROW_HOOKS,
                                    "keepAfterHit", "(Lnet/minecraft/entity/projectile/EntityArrow;)Z", false),
                            new JumpInsnNode(Opcodes.IFNE, ((JumpInsnNode) end).label)));
                } else {
                    hit.instructions.set(call, new MethodInsnNode(Opcodes.INVOKESTATIC, CROSSBOW_ARROW_HOOKS,
                            "discardAfterHit", "(Lnet/minecraft/entity/projectile/EntityArrow;)V", false));
                }
            } else if (("playSound".equals(call.name) || "func_184185_a".equals(call.name))
                    && "(Lnet/minecraft/util/SoundEvent;FF)V".equals(call.desc)) {
                int volume = hit.maxLocals++;
                int pitch = hit.maxLocals++;
                hit.instructions.insertBefore(call, list(new VarInsnNode(Opcodes.FSTORE, pitch),
                        new VarInsnNode(Opcodes.FSTORE, volume), new VarInsnNode(Opcodes.ALOAD, 0),
                        new MethodInsnNode(Opcodes.INVOKESTATIC, CROSSBOW_ARROW_HOOKS, "hitSound",
                                "(Lnet/minecraft/util/SoundEvent;Lnet/minecraft/entity/projectile/EntityArrow;)"
                                        + "Lnet/minecraft/util/SoundEvent;", false),
                        new VarInsnNode(Opcodes.FLOAD, volume), new VarInsnNode(Opcodes.FLOAD, pitch)));
                sounds++;
            }
        }
        require(discards == 2 && sounds == 2,
                "Unexpected native arrow impact calls: discards=" + discards + ", sounds=" + sounds);
        insertBeforeReturns(hit, list(new VarInsnNode(Opcodes.ALOAD, 0),
                new VarInsnNode(Opcodes.ALOAD, 1),
                new MethodInsnNode(Opcodes.INVOKESTATIC, CROSSBOW_ARROW_HOOKS, "finishHit",
                        "(Lnet/minecraft/entity/projectile/EntityArrow;"
                                + "Lnet/minecraft/util/math/RayTraceResult;)V", false)));
        LabelNode accepted = new LabelNode();
        hit.instructions.insert(list(new VarInsnNode(Opcodes.ALOAD, 0),
                new VarInsnNode(Opcodes.ALOAD, 1),
                new MethodInsnNode(Opcodes.INVOKESTATIC, CROSSBOW_ARROW_HOOKS, "beginHit",
                        "(Lnet/minecraft/entity/projectile/EntityArrow;"
                                + "Lnet/minecraft/util/math/RayTraceResult;)Z", false),
                new JumpInsnNode(Opcodes.IFNE, accepted), new InsnNode(Opcodes.RETURN),
                accepted, new FrameNode(Opcodes.F_SAME, 0, null, 0, null)));
        LOGGER.info("Patched native arrow crossbow metadata, piercing, sounds and saved state");
        return write(node);
    }

    public static int patchProjectileFire(MethodNode update) {
        int patched = 0;
        for (AbstractInsnNode instruction : update.instructions.toArray()) {
            if (!(instruction instanceof MethodInsnNode)) continue;
            MethodInsnNode call = (MethodInsnNode) instruction;
            if (!"net/minecraftforge/event/ForgeEventFactory".equals(call.owner)
                    || !"onProjectileImpact".equals(call.name)
                    || !call.desc.endsWith("Lnet/minecraft/util/math/RayTraceResult;)Z")) continue;
            AbstractInsnNode hit = previousReal(call);
            if (!(hit instanceof VarInsnNode) || hit.getOpcode() != Opcodes.ALOAD) break;
            int slot = ((VarInsnNode) hit).var;
            for (AbstractInsnNode cursor = previousReal(hit); cursor != null; cursor = previousReal(cursor)) {
                if (!(cursor instanceof JumpInsnNode) || cursor.getOpcode() != Opcodes.IFNULL) continue;
                JumpInsnNode guard = (JumpInsnNode) cursor;
                AbstractInsnNode load = previousReal(guard);
                if (load instanceof VarInsnNode && load.getOpcode() == Opcodes.ALOAD
                        && ((VarInsnNode) load).var == slot
                        && update.instructions.indexOf(guard.label) > update.instructions.indexOf(call)) {
                    update.instructions.insertBefore(load, list(
                            new VarInsnNode(Opcodes.ALOAD, 0),
                            new VarInsnNode(Opcodes.ALOAD, slot),
                            new MethodInsnNode(Opcodes.INVOKESTATIC, Type.getInternalName(FFDProjectileFire.class),
                                    "checkPath", "(Lnet/minecraft/entity/Entity;"
                                            + "Lnet/minecraft/util/math/RayTraceResult;)V", false)));
                    patched++;
                    break;
                }
            }
        }
        return patched;
    }

    public static byte[] transformEntitySpectralArrow(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode method = findMethod(node, "onUpdate", "func_70071_h_", "()V");
        int patched = 0;
        for (AbstractInsnNode instruction : method.instructions.toArray()) {
            if (!(instruction instanceof FieldInsnNode)) continue;
            FieldInsnNode field = (FieldInsnNode) instruction;
            if (field.getOpcode() == Opcodes.GETSTATIC
                    && "net/minecraft/util/EnumParticleTypes".equals(field.owner)
                    && "SPELL_INSTANT".equals(field.name)) {
                method.instructions.insert(field, list(new VarInsnNode(Opcodes.ALOAD, 0),
                        new InsnNode(Opcodes.SWAP),
                        new MethodInsnNode(Opcodes.INVOKESTATIC, CROSSBOW_ARROW_HOOKS, "spectralParticle",
                                "(Lnet/minecraft/entity/projectile/EntityArrow;"
                                        + "Lnet/minecraft/util/EnumParticleTypes;)Lnet/minecraft/util/EnumParticleTypes;", false)));
                patched++;
            }
        }
        require(patched == 1, "Expected one spectral arrow particle, patched " + patched);
        return write(node);
    }

    public static byte[] transformItemArrow(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode method = findMethod(node, "createArrow", "func_185052_a",
                "(Lnet/minecraft/world/World;Lnet/minecraft/item/ItemStack;"
                        + "Lnet/minecraft/entity/EntityLivingBase;)"
                        + "Lnet/minecraft/entity/projectile/EntityArrow;");
        int patched = 0;
        for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null;
             instruction = instruction.getNext()) {
            if (instruction.getOpcode() != Opcodes.ARETURN) {
                continue;
            }
            method.instructions.insertBefore(instruction, list(
                    new InsnNode(Opcodes.DUP),
                    new VarInsnNode(Opcodes.ALOAD, 2),
                    new MethodInsnNode(Opcodes.INVOKESTATIC, GAMEPLAY_HOOKS,
                            "captureProjectileCanDestroy",
                            "(Lnet/minecraft/entity/Entity;Lnet/minecraft/item/ItemStack;)V",
                            false)));
            patched++;
        }
        require(patched == 1, "Expected one ItemArrow.createArrow return, patched " + patched);
        LOGGER.info("Captured adventure block permissions from arrow ammunition");
        return write(node);
    }

    public static byte[] transformItemArrowSubtype(byte[] basicClass, String transformedName) {
        ClassNode node = read(basicClass);
        MethodNode method = findMethod(node, "createArrow", "func_185052_a",
                "(Lnet/minecraft/world/World;Lnet/minecraft/item/ItemStack;"
                        + "Lnet/minecraft/entity/EntityLivingBase;)"
                        + "Lnet/minecraft/entity/projectile/EntityArrow;");
        int patched = 0;
        for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null;
                instruction = instruction.getNext()) {
            if (instruction.getOpcode() != Opcodes.ARETURN) {
                continue;
            }
            method.instructions.insertBefore(instruction, list(
                    new InsnNode(Opcodes.DUP),
                    new VarInsnNode(Opcodes.ALOAD, 2),
                    new MethodInsnNode(Opcodes.INVOKESTATIC, GAMEPLAY_HOOKS,
                            "captureProjectileCanDestroy",
                            "(Lnet/minecraft/entity/Entity;Lnet/minecraft/item/ItemStack;)V",
                            false)));
            patched++;
        }
        require(patched == 1, "Expected one arrow factory return in " + transformedName
                + ", patched " + patched);
        LOGGER.info("Captured adventure block permissions from " + transformedName);
        return write(node);
    }

    public static byte[] transformItemFirework(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode method = findMethod(node, "onItemUse", "func_180614_a",
                "(Lnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/world/World;"
                        + "Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/util/EnumHand;"
                        + "Lnet/minecraft/util/EnumFacing;FFF)Lnet/minecraft/util/EnumActionResult;");
        int patched = 0;
        for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null;
                instruction = instruction.getNext()) {
            if (!(instruction instanceof MethodInsnNode)) {
                continue;
            }
            MethodInsnNode call = (MethodInsnNode) instruction;
            if (("spawnEntity".equals(call.name) || "func_72838_d".equals(call.name))
                    && "(Lnet/minecraft/entity/Entity;)Z".equals(call.desc)) {
                method.instructions.insertBefore(call, list(
                        new InsnNode(Opcodes.DUP),
                        new TypeInsnNode(Opcodes.CHECKCAST,
                                "net/minecraft/entity/item/EntityFireworkRocket"),
                        new VarInsnNode(Opcodes.ALOAD, 1),
                        new MethodInsnNode(Opcodes.INVOKESTATIC, FIREWORK_HOOKS, "setShooter",
                                "(Lnet/minecraft/entity/item/EntityFireworkRocket;"
                                        + "Lnet/minecraft/entity/EntityLivingBase;)V", false)));
                patched++;
            }
        }
        require(patched == 1, "Expected one placed firework spawn, patched " + patched);
        LOGGER.info("Captured player ownership for placed fireworks");
        return write(node);
    }

    public static byte[] transformShulker(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode method = findMethod(node, "attackEntityFrom", "func_70097_a",
                "(Lnet/minecraft/util/DamageSource;F)Z");
        LabelNode modernBulletPath = new LabelNode();
        int redirected = 0;
        for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null;
             instruction = instruction.getNext()) {
            if (!(instruction instanceof JumpInsnNode)
                    || (instruction.getOpcode() != Opcodes.IFGE
                            && instruction.getOpcode() != Opcodes.IFNE)) {
                continue;
            }
            ((JumpInsnNode) instruction).label = modernBulletPath;
            redirected++;
        }
        require(redirected == 2, "Expected two shulker teleport-skip branches, patched " + redirected);
        MethodNode teleport = findMethod(node, "tryTeleportToNewPosition", "func_184689_o", "()Z");
        int teleportPatched = patchEntityLowerBounds(teleport);
        require(teleportPatched == 1,
                "Expected one shulker teleport lower bound, patched " + teleportPatched);
        method.instructions.add(list(
                modernBulletPath,
                new FrameNode(Opcodes.F_SAME, 0, null, 0, null),
                new VarInsnNode(Opcodes.ALOAD, 0),
                new VarInsnNode(Opcodes.ALOAD, 1),
                new MethodInsnNode(Opcodes.INVOKESTATIC, GAMEPLAY_HOOKS,
                        "handleShulkerBulletHit",
                        "(Lnet/minecraft/entity/monster/EntityShulker;"
                                + "Lnet/minecraft/util/DamageSource;)V",
                        false),
                new InsnNode(Opcodes.ICONST_1),
                new InsnNode(Opcodes.IRETURN)));
        LOGGER.info("Patched shulker-bullet duplication");
        return write(node);
    }

    public static int patchEntityLowerBounds(MethodNode method) {
        int patched = 0;
        for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null;) {
            AbstractInsnNode next = instruction.getNext();
            if (instruction instanceof MethodInsnNode
                    && "net/minecraft/util/math/BlockPos".equals(((MethodInsnNode) instruction).owner)
                    && "()I".equals(((MethodInsnNode) instruction).desc)
                    && ("getY".equals(((MethodInsnNode) instruction).name)
                            || "func_177956_o".equals(((MethodInsnNode) instruction).name))) {
                AbstractInsnNode jump = nextReal(instruction);
                if (jump instanceof JumpInsnNode
                        && (jump.getOpcode() == Opcodes.IFLT || jump.getOpcode() == Opcodes.IFLE)) {
                    int opcode = jump.getOpcode() == Opcodes.IFLE
                            ? Opcodes.IF_ICMPLE : Opcodes.IF_ICMPLT;
                    method.instructions.insertBefore(jump, list(
                            new VarInsnNode(Opcodes.ALOAD, 0),
                            new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "minY",
                                    "(Lnet/minecraft/entity/Entity;)I", false)));
                    ((JumpInsnNode) jump).setOpcode(opcode);
                    patched++;
                }
            }
            instruction = next;
        }
        return patched;
    }

    public static byte[] transformExperienceOrb(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode update = findMethod(node, "onUpdate", "func_70071_h_", "()V");
        int updatePatched = 0;
        for (AbstractInsnNode instruction = update.instructions.getFirst(); instruction != null;
             instruction = instruction.getNext()) {
            if (!(instruction instanceof MethodInsnNode)) {
                continue;
            }
            MethodInsnNode call = (MethodInsnNode) instruction;
            if (call.getOpcode() != Opcodes.INVOKESPECIAL
                    || !"net/minecraft/entity/Entity".equals(call.owner)
                    || !"()V".equals(call.desc)
                    || !("onUpdate".equals(call.name) || "func_70071_h_".equals(call.name))) {
                continue;
            }
            update.instructions.insert(instruction, list(
                    new VarInsnNode(Opcodes.ALOAD, 0),
                    new MethodInsnNode(Opcodes.INVOKESTATIC, GAMEPLAY_HOOKS,
                            "mergeNearbyExperienceOrbs",
                            "(Lnet/minecraft/entity/item/EntityXPOrb;)V", false)));
            updatePatched++;
        }

        MethodNode pickup = findMethod(node, "onCollideWithPlayer", "func_70100_b_",
                "(Lnet/minecraft/entity/player/EntityPlayer;)V");
        int pickupPatched = 0;
        for (AbstractInsnNode instruction = pickup.instructions.getFirst(); instruction != null;) {
            AbstractInsnNode next = instruction.getNext();
            if (instruction instanceof MethodInsnNode) {
                MethodInsnNode call = (MethodInsnNode) instruction;
                if ("()V".equals(call.desc)
                        && ("setDead".equals(call.name) || "func_70106_y".equals(call.name))) {
                    AbstractInsnNode receiver = previousReal(call);
                    AbstractInsnNode end = nextReal(call);
                    LabelNode exit = null;
                    for (AbstractInsnNode marker = call.getNext(); marker != end; marker = marker.getNext()) {
                        if (marker instanceof LabelNode) exit = (LabelNode) marker;
                    }
                    if (receiver instanceof VarInsnNode && receiver.getOpcode() == Opcodes.ALOAD
                            && ((VarInsnNode) receiver).var == 0 && end != null
                            && end.getOpcode() == Opcodes.RETURN && exit != null) {
                        pickup.instructions.insertBefore(receiver, list(new VarInsnNode(Opcodes.ALOAD, 0),
                                new MethodInsnNode(Opcodes.INVOKESTATIC, GAMEPLAY_HOOKS, "retainExperienceOrb",
                                        "(Lnet/minecraft/entity/item/EntityXPOrb;)Z", false),
                                new JumpInsnNode(Opcodes.IFNE, exit)));
                    } else {
                        pickup.instructions.set(call, new MethodInsnNode(Opcodes.INVOKESTATIC,
                                GAMEPLAY_HOOKS, "finishExperienceOrbPickup",
                                "(Lnet/minecraft/entity/item/EntityXPOrb;)V", false));
                    }
                    pickupPatched++;
                }
            }
            instruction = next;
        }
        require(updatePatched == 1,
                "Expected one experience-orb update hook, patched " + updatePatched);
        require(pickupPatched == 1,
                "Expected one experience-orb pickup hook, patched " + pickupPatched);
        LOGGER.info("Patched experience-orb merging and counted pickup");
        return write(node);
    }

    public static byte[] transformHeightBoundedCommand(byte[] basicClass, int expectedBounds) {
        ClassNode node = read(basicClass);
        MethodNode method = findMethod(node, "execute", "func_184881_a",
                "(Lnet/minecraft/server/MinecraftServer;Lnet/minecraft/command/ICommandSender;[Ljava/lang/String;)V");
        int minPatched = 0;
        int maxPatched = 0;
        for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null;) {
            AbstractInsnNode next = instruction.getNext();
            if (instruction instanceof JumpInsnNode
                    && instruction.getOpcode() == Opcodes.IFLT
                    && isCommandHeightValue(previousReal(instruction), true)) {
                JumpInsnNode jump =
                        (JumpInsnNode) instruction;
                method.instructions.insertBefore(instruction, list(
                        new VarInsnNode(Opcodes.ALOAD, 2),
                        new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "minCommandY",
                                "(Lnet/minecraft/command/ICommandSender;)I", false),
                        new JumpInsnNode(Opcodes.IF_ICMPLT, jump.label)));
                method.instructions.remove(instruction);
                minPatched++;
            } else if (instruction instanceof IntInsnNode
                    && instruction.getOpcode() == Opcodes.SIPUSH
                    && ((IntInsnNode) instruction).operand == 256
                    && nextReal(instruction) instanceof JumpInsnNode
                    && (nextReal(instruction).getOpcode() == Opcodes.IF_ICMPGE
                            || nextReal(instruction).getOpcode() == Opcodes.IF_ICMPLT)
                    && isCommandHeightValue(previousReal(instruction), false)) {
                method.instructions.insertBefore(instruction, list(
                        new VarInsnNode(Opcodes.ALOAD, 2),
                        new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "maxCommandY",
                                "(Lnet/minecraft/command/ICommandSender;)I", false)));
                method.instructions.remove(instruction);
                maxPatched++;
            }
            instruction = next;
        }
        require(minPatched == expectedBounds && maxPatched == expectedBounds,
                "Expected " + expectedBounds + " command min/max height pairs, patched "
                        + minPatched + "/" + maxPatched + " in " + node.name);
        LOGGER.info("Patched {} command height bounds", node.name);
        return write(node);
    }

    public static boolean isCommandHeightValue(AbstractInsnNode instruction, boolean minimum) {
        if (instruction instanceof MethodInsnNode) {
            MethodInsnNode method = (MethodInsnNode) instruction;
            return "net/minecraft/util/math/BlockPos".equals(method.owner)
                    && "()I".equals(method.desc)
                    && ("getY".equals(method.name) || "func_177956_o".equals(method.name));
        }
        if (instruction instanceof FieldInsnNode) {
            FieldInsnNode field =
                    (FieldInsnNode) instruction;
            return "net/minecraft/world/gen/structure/StructureBoundingBox".equals(field.owner)
                    && "I".equals(field.desc)
                    && (minimum
                            ? "minY".equals(field.name) || "field_78895_b".equals(field.name)
                            : "maxY".equals(field.name) || "field_78894_e".equals(field.name));
        }
        return false;
    }

    public static void patchModernRawLightNeighbors(MethodNode method) {
        MethodInsnNode retain = null;
        int emission = -1;
        int opacity = -1;
        int facingLoops = 0;
        int neighborReads = 0;
        for (AbstractInsnNode instruction : method.instructions.toArray()) {
            if (!(instruction instanceof MethodInsnNode)) continue;
            MethodInsnNode call = (MethodInsnNode) instruction;
            AbstractInsnNode following = nextReal(call);
            if (GAMEPLAY_HOOKS.equals(call.owner) && "getFluidloggedLightValue".equals(call.name)
                    && following instanceof VarInsnNode && following.getOpcode() == Opcodes.ISTORE) {
                emission = ((VarInsnNode) following).var;
            }
            if ("net/minecraft/block/Block".equals(call.owner)
                    && ("getLightOpacity".equals(call.name) || "func_149717_k".equals(call.name))
                    && "(Lnet/minecraft/block/state/IBlockState;Lnet/minecraft/world/IBlockAccess;Lnet/minecraft/util/math/BlockPos;)I".equals(call.desc)
                    && following instanceof VarInsnNode && following.getOpcode() == Opcodes.ISTORE) {
                opacity = ((VarInsnNode) following).var;
            }
            if ("net/minecraft/util/math/BlockPos$PooledMutableBlockPos".equals(call.owner)
                    && "()Lnet/minecraft/util/math/BlockPos$PooledMutableBlockPos;".equals(call.desc)) {
                if (retain != null) return;
                retain = call;
            }
        }
        if (retain == null || emission < 0 || opacity < 0) return;
        for (AbstractInsnNode instruction = retain.getNext(); instruction != null;
                instruction = instruction.getNext()) {
            if (!(instruction instanceof MethodInsnNode)) continue;
            MethodInsnNode call = (MethodInsnNode) instruction;
            if ("net/minecraft/util/EnumFacing".equals(call.owner)
                    && "values".equals(call.name) && "()[Lnet/minecraft/util/EnumFacing;".equals(call.desc)) {
                facingLoops++;
            } else if ("net/minecraft/world/World".equals(call.owner)
                    && ("getLightFor".equals(call.name) || "func_175642_b".equals(call.name))
                    && "(Lnet/minecraft/world/EnumSkyBlock;Lnet/minecraft/util/math/BlockPos;)I".equals(call.desc)) {
                neighborReads++;
            } else if (!"net/minecraft/util/math/BlockPos$PooledMutableBlockPos".equals(call.owner)) {
                return;
            }
        }
        if (facingLoops != 1 || neighborReads != 1) return;
        LabelNode fallback = new LabelNode();
        method.instructions.insertBefore(retain, list(
                new VarInsnNode(Opcodes.ALOAD, 0),
                new VarInsnNode(Opcodes.ALOAD, 1),
                new VarInsnNode(Opcodes.ALOAD, 2),
                new VarInsnNode(Opcodes.ILOAD, emission),
                new VarInsnNode(Opcodes.ILOAD, opacity),
                new MethodInsnNode(Opcodes.INVOKESTATIC,
                        "xy177/farmersfuturedelight/common/world/modern/ModernLightAccess", "neighborLight",
                        "(Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/world/EnumSkyBlock;II)I", false),
                new InsnNode(Opcodes.DUP),
                new JumpInsnNode(Opcodes.IFLT, fallback),
                new InsnNode(Opcodes.IRETURN),
                fallback,
                new FrameNode(Opcodes.F_SAME1, 0, null, 1, new Object[] {Opcodes.INTEGER}),
                new InsnNode(Opcodes.POP)));
        LOGGER.info("Patched scoped World raw-light neighbor access");
    }

    public static void patchHappyGhastCollision(ClassNode node) {
        String entity = "Lnet/minecraft/entity/Entity;";
        String box = "Lnet/minecraft/util/math/AxisAlignedBB;";
        MethodNode collisions = findMethod(node, "getCollisionBoxes", "func_184144_a",
                "(" + entity + box + ")Ljava/util/List;");
        int patched = 0;
        for (AbstractInsnNode instruction : collisions.instructions.toArray()) {
            if (!(instruction instanceof MethodInsnNode)) continue;
            MethodInsnNode call = (MethodInsnNode) instruction;
            if (!"net/minecraft/entity/Entity".equals(call.owner)) continue;
            boolean target = ("getCollisionBoundingBox".equals(call.name) || "func_70046_E".equals(call.name))
                    && ("()" + box).equals(call.desc);
            boolean mover = ("getCollisionBox".equals(call.name) || "func_70114_g".equals(call.name))
                    && ("(" + entity + ")" + box).equals(call.desc);
            if (!target && !mover) continue;
            if (target) collisions.instructions.insertBefore(call, new VarInsnNode(Opcodes.ALOAD, 1));
            call.setOpcode(Opcodes.INVOKESTATIC);
            call.owner = "xy177/farmersfuturedelight/common/entity/EntityHappyGhast";
            call.name = target ? "collisionBounds" : "moverCollisionBounds";
            call.desc = "(" + entity + entity + ")" + box;
            call.itf = false;
            patched++;
        }
        require(patched == 2, "Expected two world entity collision paths, patched " + patched);
    }

    public static byte[] transformWorld(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode getBiome = findMethod(node, "getBiome", "func_180494_b",
                "(Lnet/minecraft/util/math/BlockPos;)Lnet/minecraft/world/biome/Biome;");
        for (AbstractInsnNode instruction : getBiome.instructions.toArray()) {
            if (instruction.getOpcode() != Opcodes.ARETURN) continue;
            getBiome.instructions.insertBefore(instruction, list(new VarInsnNode(Opcodes.ALOAD, 0),
                    new VarInsnNode(Opcodes.ALOAD, 1), new MethodInsnNode(Opcodes.INVOKESTATIC,
                            "xy177/farmersfuturedelight/common/world/biome/FFDVerticalBiomeManager", "applyBiomeOverride",
                            "(Lnet/minecraft/world/biome/Biome;Lnet/minecraft/world/World;"
                                    + "Lnet/minecraft/util/math/BlockPos;)Lnet/minecraft/world/biome/Biome;", false)));
        }
        patchHappyGhastCollision(node);
        MethodNode packedLight = findMethodOptional(node, "getCombinedLight", "func_175626_b",
                "(Lnet/minecraft/util/math/BlockPos;I)I");
        if (packedLight != null) {
            for (AbstractInsnNode instruction : packedLight.instructions.toArray()) {
                if (instruction.getOpcode() != Opcodes.IRETURN) continue;
                packedLight.instructions.insertBefore(instruction, list(new VarInsnNode(Opcodes.ALOAD, 0),
                        new VarInsnNode(Opcodes.ALOAD, 1), new MethodInsnNode(Opcodes.INVOKESTATIC,
                                HOOKS, "endFlashPackedLight",
                                "(ILnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;)I", false)));
            }
        }
        MethodNode mayPlace = findMethod(node, "mayPlace", "func_190527_a",
                "(Lnet/minecraft/block/Block;Lnet/minecraft/util/math/BlockPos;Z"
                        + "Lnet/minecraft/util/EnumFacing;Lnet/minecraft/entity/Entity;)Z");
        int replacementChecks = 0;
        for (AbstractInsnNode instruction = mayPlace.instructions.getFirst(); instruction != null;
                instruction = instruction.getNext()) {
            if (instruction.getOpcode() == Opcodes.IRETURN) {
                mayPlace.instructions.insertBefore(instruction, list(
                        new VarInsnNode(Opcodes.ALOAD, 0),
                        new VarInsnNode(Opcodes.ALOAD, 2),
                        new MethodInsnNode(Opcodes.INVOKESTATIC, GAMEPLAY_HOOKS,
                                "canReplaceFluidloggedBlock",
                                "(ZLnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;)Z",
                                false)));
                replacementChecks++;
            }
        }
        require(replacementChecks > 0, "Expected World block replacement checks");
        MethodNode checkLightFor = findMethod(node, "checkLightFor", "func_180500_c",
                "(Lnet/minecraft/world/EnumSkyBlock;Lnet/minecraft/util/math/BlockPos;)Z");
        for (AbstractInsnNode instruction : checkLightFor.instructions.toArray()) {
            if (instruction.getOpcode() != Opcodes.IRETURN) continue;
            AbstractInsnNode value = previousReal(instruction);
            if (value == null || value.getOpcode() != Opcodes.ICONST_0) continue;
            checkLightFor.instructions.insertBefore(value, list(new VarInsnNode(Opcodes.ALOAD, 0),
                    new VarInsnNode(Opcodes.ALOAD, 1), new VarInsnNode(Opcodes.ALOAD, 2),
                    new MethodInsnNode(Opcodes.INVOKESTATIC,
                            "xy177/farmersfuturedelight/common/world/nether/NetherChunkLighting", "defer",
                            "(Lnet/minecraft/world/World;Lnet/minecraft/world/EnumSkyBlock;Lnet/minecraft/util/math/BlockPos;)V", false)));
        }
        MethodNode rawLight = findMethod(node, "getRawLight", "func_175638_a",
                "(Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/world/EnumSkyBlock;)I");
        int fluidloggedLightValues = 0;
        boolean externalFluidloggedLight = false;
        for (AbstractInsnNode instruction = rawLight.instructions.getFirst();
                instruction != null; instruction = instruction.getNext()) {
            if (!(instruction instanceof MethodInsnNode)) {
                continue;
            }
            MethodInsnNode call = (MethodInsnNode) instruction;
            if (call.getOpcode() == Opcodes.INVOKESTATIC
                    && "git/jbredwards/fluidlogged_api/mod/asm/plugins/vanilla/world/PluginWorld$Hooks"
                            .equals(call.owner)
                    && "getRawLight".equals(call.name)
                    && "(Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;"
                            .concat("Lnet/minecraft/world/EnumSkyBlock;)I").equals(call.desc)) {
                externalFluidloggedLight = true;
            }
            boolean blockLight = "net/minecraft/block/Block".equals(call.owner)
                    && "getLightValue".equals(call.name)
                    && ("(Lnet/minecraft/block/state/IBlockState;"
                            + "Lnet/minecraft/world/IBlockAccess;"
                            + "Lnet/minecraft/util/math/BlockPos;)I").equals(call.desc);
            boolean dynamicLight = call.getOpcode() == Opcodes.INVOKESTATIC
                    && "atomicstryker/dynamiclights/client/DynamicLights".equals(call.owner)
                    && "getLightValue".equals(call.name)
                    && ("(Lnet/minecraft/block/Block;"
                            + "Lnet/minecraft/block/state/IBlockState;"
                            + "Lnet/minecraft/world/IBlockAccess;"
                            + "Lnet/minecraft/util/math/BlockPos;)I").equals(call.desc);
            if (blockLight || dynamicLight) {
                rawLight.instructions.insert(call, list(
                        new VarInsnNode(Opcodes.ALOAD, 0),
                        new VarInsnNode(Opcodes.ALOAD, 1),
                        new MethodInsnNode(Opcodes.INVOKESTATIC, GAMEPLAY_HOOKS,
                                "getFluidloggedLightValue",
                                "(ILnet/minecraft/world/IBlockAccess;"
                                        + "Lnet/minecraft/util/math/BlockPos;)I", false)));
                fluidloggedLightValues++;
            }
        }
        if (externalFluidloggedLight && fluidloggedLightValues == 0) {
            LOGGER.info("Preserved Fluidlogged API World raw-light hook");
        } else {
            require(fluidloggedLightValues == 1,
                    "Expected one World fluidlogged light value, patched " + fluidloggedLightValues);
        }
        int scopedLightReads = 0;
        for (MethodNode lighting : new MethodNode[] {rawLight, checkLightFor}) {
            for (AbstractInsnNode instruction : lighting.instructions.toArray()) {
                if (!(instruction instanceof MethodInsnNode)) continue;
                MethodInsnNode call = (MethodInsnNode) instruction;
                if (call.getOpcode() != Opcodes.INVOKEVIRTUAL
                        || !"net/minecraft/world/World".equals(call.owner)) continue;
                boolean state = ("getBlockState".equals(call.name) || "func_180495_p".equals(call.name))
                        && "(Lnet/minecraft/util/math/BlockPos;)Lnet/minecraft/block/state/IBlockState;".equals(call.desc);
                boolean sky = ("canSeeSky".equals(call.name) || "func_175678_i".equals(call.name))
                        && "(Lnet/minecraft/util/math/BlockPos;)Z".equals(call.desc);
                if (!state && !sky) continue;
                call.setOpcode(Opcodes.INVOKESTATIC);
                call.owner = "xy177/farmersfuturedelight/common/world/modern/ModernLightAccess";
                call.name = state ? "state" : "skyVisible";
                call.desc = "(Lnet/minecraft/world/World;" + call.desc.substring(1);
                call.itf = false;
                scopedLightReads++;
            }
        }
        LOGGER.info("Patched {} scoped World block-state and sky reads", scopedLightReads);
        patchModernRawLightNeighbors(rawLight);
        MethodNode method = findMethod(node, "isOutsideBuildHeight", "func_189509_E",
                "(Lnet/minecraft/util/math/BlockPos;)Z");
        replace(method, list(
                new VarInsnNode(Opcodes.ALOAD, 0),
                new VarInsnNode(Opcodes.ALOAD, 1),
                new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "isOutsideBuildHeight",
                        "(Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;)Z", false),
                new InsnNode(Opcodes.IRETURN)));
        replace(findMethod(node, "isAreaLoaded", "func_175663_a", "(IIIIIIZ)Z"), list(
                new VarInsnNode(Opcodes.ALOAD, 0),
                new VarInsnNode(Opcodes.ILOAD, 1),
                new VarInsnNode(Opcodes.ILOAD, 2),
                new VarInsnNode(Opcodes.ILOAD, 3),
                new VarInsnNode(Opcodes.ILOAD, 4),
                new VarInsnNode(Opcodes.ILOAD, 5),
                new VarInsnNode(Opcodes.ILOAD, 6),
                new VarInsnNode(Opcodes.ILOAD, 7),
                new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "isAreaLoaded",
                        "(Lnet/minecraft/world/World;IIIIIIZ)Z", false),
                new InsnNode(Opcodes.IRETURN)));
        replace(findMethod(node, "getLight", "func_175699_k",
                "(Lnet/minecraft/util/math/BlockPos;)I"), list(
                new VarInsnNode(Opcodes.ALOAD, 0),
                new VarInsnNode(Opcodes.ALOAD, 1),
                new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "getWorldLight",
                        "(Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;)I", false),
                new InsnNode(Opcodes.IRETURN)));
        replace(findMethod(node, "getLight", "func_175721_c",
                "(Lnet/minecraft/util/math/BlockPos;Z)I"), list(
                new VarInsnNode(Opcodes.ALOAD, 0),
                new VarInsnNode(Opcodes.ALOAD, 1),
                new VarInsnNode(Opcodes.ILOAD, 2),
                new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "getWorldLight",
                        "(Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;Z)I", false),
                new InsnNode(Opcodes.IRETURN)));
        MethodNode neighborLight = findMethodOptional(node, "getLightFromNeighborsFor", "func_175705_a",
                "(Lnet/minecraft/world/EnumSkyBlock;Lnet/minecraft/util/math/BlockPos;)I");
        if (neighborLight != null) {
            replace(neighborLight, list(
                    new VarInsnNode(Opcodes.ALOAD, 0),
                    new VarInsnNode(Opcodes.ALOAD, 1),
                    new VarInsnNode(Opcodes.ALOAD, 2),
                    new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "getWorldLightFromNeighborsFor",
                            "(Lnet/minecraft/world/World;Lnet/minecraft/world/EnumSkyBlock;Lnet/minecraft/util/math/BlockPos;)I", false),
                    new InsnNode(Opcodes.IRETURN)));
        }
        replace(findMethod(node, "getLightFor", "func_175642_b",
                "(Lnet/minecraft/world/EnumSkyBlock;Lnet/minecraft/util/math/BlockPos;)I"), list(
                new VarInsnNode(Opcodes.ALOAD, 0),
                new VarInsnNode(Opcodes.ALOAD, 1),
                new VarInsnNode(Opcodes.ALOAD, 2),
                new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "getWorldLightFor",
                        "(Lnet/minecraft/world/World;Lnet/minecraft/world/EnumSkyBlock;Lnet/minecraft/util/math/BlockPos;)I", false),
                new InsnNode(Opcodes.IRETURN)));
        replace(findMethod(node, "getHeight", "func_189649_b", "(II)I"), list(
                new VarInsnNode(Opcodes.ALOAD, 0),
                new VarInsnNode(Opcodes.ILOAD, 1),
                new VarInsnNode(Opcodes.ILOAD, 2),
                new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "getWorldHeight",
                        "(Lnet/minecraft/world/World;II)I", false),
                new InsnNode(Opcodes.IRETURN)));
        replace(findMethod(node, "getChunksLowestHorizon", "func_82734_g", "(II)I"), list(
                new VarInsnNode(Opcodes.ALOAD, 0),
                new VarInsnNode(Opcodes.ILOAD, 1),
                new VarInsnNode(Opcodes.ILOAD, 2),
                new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "getChunksLowestHorizon",
                        "(Lnet/minecraft/world/World;II)I", false),
                new InsnNode(Opcodes.IRETURN)));
        replace(findMethod(node, "getTopSolidOrLiquidBlock", "func_175672_r",
                "(Lnet/minecraft/util/math/BlockPos;)Lnet/minecraft/util/math/BlockPos;"), list(
                new VarInsnNode(Opcodes.ALOAD, 0),
                new VarInsnNode(Opcodes.ALOAD, 1),
                new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "getTopSolidOrLiquidBlock",
                        "(Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;)Lnet/minecraft/util/math/BlockPos;", false),
                new InsnNode(Opcodes.ARETURN)));
        replace(findMethod(node, "canBlockFreezeBody", "canBlockFreezeBody",
                "(Lnet/minecraft/util/math/BlockPos;Z)Z"), list(
                new VarInsnNode(Opcodes.ALOAD, 0),
                new VarInsnNode(Opcodes.ALOAD, 1),
                new VarInsnNode(Opcodes.ILOAD, 2),
                new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "canBlockFreezeBody",
                        "(Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;Z)Z", false),
                new InsnNode(Opcodes.IRETURN)));
        replace(findMethod(node, "canSnowAtBody", "canSnowAtBody",
                "(Lnet/minecraft/util/math/BlockPos;Z)Z"), list(
                new VarInsnNode(Opcodes.ALOAD, 0),
                new VarInsnNode(Opcodes.ALOAD, 1),
                new VarInsnNode(Opcodes.ILOAD, 2),
                new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "canSnowAtBody",
                        "(Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;Z)Z", false),
                new InsnNode(Opcodes.IRETURN)));
        replace(findMethod(node, "getHeight", "func_72800_K", "()I"), list(
                new VarInsnNode(Opcodes.ALOAD, 0),
                new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "maxYExclusive",
                        "(Lnet/minecraft/world/World;)I", false),
                new InsnNode(Opcodes.IRETURN)));
        replace(findMethod(node, "getActualHeight", "func_72940_L", "()I"), list(
                new VarInsnNode(Opcodes.ALOAD, 0),
                new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "worldActualHeight",
                        "(Lnet/minecraft/world/World;)I", false),
                new InsnNode(Opcodes.IRETURN)));
        MethodNode materialAcceleration = findMethod(node, "handleMaterialAcceleration",
                "func_72918_a", "(Lnet/minecraft/util/math/AxisAlignedBB;"
                        + "Lnet/minecraft/block/material/Material;"
                        + "Lnet/minecraft/entity/Entity;)Z");
        int insideMaterialPatched = 0;
        int accelerationPatched = 0;
        if (!externalFluidloggedLight) {
            for (AbstractInsnNode instruction = materialAcceleration.instructions.getFirst();
                    instruction != null;) {
                AbstractInsnNode next = instruction.getNext();
                if (instruction instanceof MethodInsnNode) {
                    MethodInsnNode call = (MethodInsnNode) instruction;
                    if ("net/minecraft/block/Block".equals(call.owner)
                            && "isEntityInsideMaterial".equals(call.name)
                            && ("(Lnet/minecraft/world/IBlockAccess;"
                                    + "Lnet/minecraft/util/math/BlockPos;"
                                    + "Lnet/minecraft/block/state/IBlockState;"
                                    + "Lnet/minecraft/entity/Entity;D"
                                    + "Lnet/minecraft/block/material/Material;Z)"
                                    + "Ljava/lang/Boolean;").equals(call.desc)) {
                        materialAcceleration.instructions.insert(instruction, list(
                                new VarInsnNode(Opcodes.ALOAD, 16),
                                new VarInsnNode(Opcodes.ALOAD, 0),
                                new VarInsnNode(Opcodes.ALOAD, 12),
                                new VarInsnNode(Opcodes.ALOAD, 2),
                                new MethodInsnNode(Opcodes.INVOKESTATIC, GAMEPLAY_HOOKS,
                                        "isEntityInsideWaterloggedMaterial",
                                        "(Ljava/lang/Boolean;"
                                                + "Lnet/minecraft/block/state/IBlockState;"
                                                + "Lnet/minecraft/world/World;"
                                                + "Lnet/minecraft/util/math/BlockPos;"
                                                + "Lnet/minecraft/block/material/Material;)"
                                                + "Ljava/lang/Boolean;", false)));
                        insideMaterialPatched++;
                    } else if ("net/minecraft/block/Block".equals(call.owner)
                            && ("modifyAcceleration".equals(call.name)
                                    || "func_176197_a".equals(call.name))
                            && ("(Lnet/minecraft/world/World;"
                                    + "Lnet/minecraft/util/math/BlockPos;"
                                    + "Lnet/minecraft/entity/Entity;"
                                    + "Lnet/minecraft/util/math/Vec3d;)"
                                    + "Lnet/minecraft/util/math/Vec3d;").equals(call.desc)) {
                        materialAcceleration.instructions.insertBefore(instruction,
                                new VarInsnNode(Opcodes.ALOAD, 2));
                        call.setOpcode(Opcodes.INVOKESTATIC);
                        call.owner = GAMEPLAY_HOOKS;
                        call.name = "modifyWaterloggedAcceleration";
                        call.desc = "(Lnet/minecraft/block/Block;"
                                + "Lnet/minecraft/world/World;"
                                + "Lnet/minecraft/util/math/BlockPos;"
                                + "Lnet/minecraft/entity/Entity;"
                                + "Lnet/minecraft/util/math/Vec3d;"
                                + "Lnet/minecraft/block/material/Material;)"
                                + "Lnet/minecraft/util/math/Vec3d;";
                        call.itf = false;
                        accelerationPatched++;
                    }
                }
                instruction = next;
            }
        }
        if (externalFluidloggedLight) {
            LOGGER.info("Preserved Fluidlogged API material-collision hooks");
        } else {
            require(insideMaterialPatched == 1,
                    "Expected one World material-inside hook, patched " + insideMaterialPatched);
            require(accelerationPatched == 2,
                    "Expected two World material-acceleration hooks, patched " + accelerationPatched);
        }
        MethodNode materialInBox = findMethod(node, "isMaterialInBB", "func_72875_a",
                "(Lnet/minecraft/util/math/AxisAlignedBB;"
                        + "Lnet/minecraft/block/material/Material;)Z");
        int materialInBoxPatched = 0;
        if (!externalFluidloggedLight) {
            for (AbstractInsnNode instruction = materialInBox.instructions.getFirst();
                    instruction != null; instruction = instruction.getNext()) {
                if (!(instruction instanceof MethodInsnNode)) {
                    continue;
                }
                MethodInsnNode call = (MethodInsnNode) instruction;
                if (!"net/minecraft/block/Block".equals(call.owner)
                        || !"isAABBInsideMaterial".equals(call.name)
                        || !("(Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;"
                                + "Lnet/minecraft/util/math/AxisAlignedBB;"
                                + "Lnet/minecraft/block/material/Material;)Ljava/lang/Boolean;")
                                .equals(call.desc)) {
                    continue;
                }
                materialInBox.instructions.insert(instruction, list(
                        new VarInsnNode(Opcodes.ALOAD, 13),
                        new VarInsnNode(Opcodes.ALOAD, 0),
                        new VarInsnNode(Opcodes.ALOAD, 9),
                        new VarInsnNode(Opcodes.ALOAD, 2),
                        new MethodInsnNode(Opcodes.INVOKESTATIC, GAMEPLAY_HOOKS,
                                "isAABBInsideFluidloggedMaterial",
                                "(Ljava/lang/Boolean;Lnet/minecraft/block/state/IBlockState;"
                                        + "Lnet/minecraft/world/World;"
                                        + "Lnet/minecraft/util/math/BlockPos;"
                                        + "Lnet/minecraft/block/material/Material;)"
                                        + "Ljava/lang/Boolean;", false)));
                materialInBoxPatched++;
            }
        }
        if (!externalFluidloggedLight) {
            require(materialInBoxPatched == 1,
                    "Expected one World material-box hook, patched " + materialInBoxPatched);
        }
        MethodNode neighborChanged = findMethod(node, "neighborChanged", "func_190524_a",
                "(Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/Block;"
                        + "Lnet/minecraft/util/math/BlockPos;)V");
        int waterloggedNeighborChanges = 0;
        for (AbstractInsnNode instruction = neighborChanged.instructions.getFirst();
                instruction != null; instruction = instruction.getNext()) {
            if (!(instruction instanceof MethodInsnNode)) {
                continue;
            }
            MethodInsnNode call = (MethodInsnNode) instruction;
            if (("neighborChanged".equals(call.name) || "func_189546_a".equals(call.name))
                    && "(Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;"
                            .concat("Lnet/minecraft/block/Block;"
                                    + "Lnet/minecraft/util/math/BlockPos;)V")
                            .equals(call.desc)) {
                neighborChanged.instructions.insert(call, list(
                        new VarInsnNode(Opcodes.ALOAD, 0),
                        new VarInsnNode(Opcodes.ALOAD, 1),
                        new MethodInsnNode(Opcodes.INVOKESTATIC, GAMEPLAY_HOOKS,
                                "handleUniversalWaterloggedNeighborChanged",
                                "(Lnet/minecraft/world/World;"
                                        + "Lnet/minecraft/util/math/BlockPos;)V", false)));
                waterloggedNeighborChanges++;
            }
        }
        require(waterloggedNeighborChanges == 1,
                "Expected one World waterlogged-neighbor hook, patched "
                        + waterloggedNeighborChanges);
        addPublicBridgeCopy(node, checkLightFor, "ffd$checkLightFor");
        LOGGER.info("Patched World build-height and light bounds");
        return write(node);
    }

    public static byte[] transformDynamicLights(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode method = findMethodOptional(node, "getLightValue", "getLightValue",
                "(Lnet/minecraft/block/Block;"
                        + "Lnet/minecraft/block/state/IBlockState;"
                        + "Lnet/minecraft/world/IBlockAccess;"
                        + "Lnet/minecraft/util/math/BlockPos;)I");
        if (method == null) {
            return basicClass;
        }
        int patched = 0;
        for (AbstractInsnNode instruction = method.instructions.getFirst();
                instruction != null; instruction = instruction.getNext()) {
            if (!(instruction instanceof MethodInsnNode)) {
                continue;
            }
            MethodInsnNode call = (MethodInsnNode) instruction;
            if (!"net/minecraft/block/Block".equals(call.owner)
                    || !"getLightValue".equals(call.name)
                    || !("(Lnet/minecraft/block/state/IBlockState;"
                            + "Lnet/minecraft/world/IBlockAccess;"
                            + "Lnet/minecraft/util/math/BlockPos;)I").equals(call.desc)) {
                continue;
            }
            method.instructions.insert(call, list(
                    new VarInsnNode(Opcodes.ALOAD, 2),
                    new VarInsnNode(Opcodes.ALOAD, 3),
                    new MethodInsnNode(Opcodes.INVOKESTATIC, GAMEPLAY_HOOKS,
                            "getFluidloggedLightValue",
                            "(ILnet/minecraft/world/IBlockAccess;"
                                    + "Lnet/minecraft/util/math/BlockPos;)I", false)));
            patched++;
        }
        require(patched == 1, "Expected one Dynamic Lights block light value, patched " + patched);
        return write(node);
    }

    public static byte[] transformChunkCache(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode constructor = findMethod(node, "<init>", "<init>",
                "(Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/util/math/BlockPos;I)V");
        int chunkReads = 0;
        for (AbstractInsnNode instruction : constructor.instructions.toArray()) {
            if (!(instruction instanceof MethodInsnNode)) continue;
            MethodInsnNode call = (MethodInsnNode) instruction;
            if (("getChunkFromChunkCoords".equals(call.name) || "func_72964_e".equals(call.name)
                    || FMLDeobfuscatingRemapper.INSTANCE.mapMethodName(call.owner, "func_72964_e", call.desc)
                            .equals(call.name))
                    && "(II)Lnet/minecraft/world/chunk/Chunk;".equals(call.desc)) {
                constructor.instructions.set(call, new MethodInsnNode(Opcodes.INVOKESTATIC,
                        "xy177/farmersfuturedelight/common/world/modern/ModernGenerationLifecycle", "cachedChunk",
                        "(Lnet/minecraft/world/World;II)Lnet/minecraft/world/chunk/Chunk;", false));
                chunkReads++;
            }
        }
        require(chunkReads == 1, "Expected one ChunkCache chunk acquisition, patched " + chunkReads);
        String worldField = findField(node, "Lnet/minecraft/world/World;");
        String chunkArrayField = findField(node, "[[Lnet/minecraft/world/chunk/Chunk;");
        List<String> intFields = findFields(node, "I");
        require(intFields.size() == 2, "Expected two ChunkCache integer fields, found " + intFields.size());
        String chunkXField = intFields.get(0);
        String chunkZField = intFields.get(1);

        replace(findMethod(node, "getBlockState", "func_180495_p",
                "(Lnet/minecraft/util/math/BlockPos;)Lnet/minecraft/block/state/IBlockState;"), list(
                new VarInsnNode(Opcodes.ALOAD, 0),
                new FieldInsnNode(Opcodes.GETFIELD, node.name, worldField,
                        "Lnet/minecraft/world/World;"),
                new VarInsnNode(Opcodes.ALOAD, 0),
                new FieldInsnNode(Opcodes.GETFIELD, node.name, chunkXField, "I"),
                new VarInsnNode(Opcodes.ALOAD, 0),
                new FieldInsnNode(Opcodes.GETFIELD, node.name, chunkZField, "I"),
                new VarInsnNode(Opcodes.ALOAD, 0),
                new FieldInsnNode(Opcodes.GETFIELD, node.name, chunkArrayField,
                        "[[Lnet/minecraft/world/chunk/Chunk;"),
                new VarInsnNode(Opcodes.ALOAD, 1),
                new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "getChunkCacheBlockState",
                        "(Lnet/minecraft/world/World;II[[Lnet/minecraft/world/chunk/Chunk;Lnet/minecraft/util/math/BlockPos;)Lnet/minecraft/block/state/IBlockState;", false),
                new InsnNode(Opcodes.ARETURN)));
        MethodNode lightForExt = findMethodOptional(node, "getLightForExt", "func_175629_a",
                "(Lnet/minecraft/world/EnumSkyBlock;Lnet/minecraft/util/math/BlockPos;)I");
        if (lightForExt != null) {
            replace(lightForExt, list(
                    loadChunkCacheFields(node.name, worldField, chunkXField, chunkZField, chunkArrayField),
                    new VarInsnNode(Opcodes.ALOAD, 1),
                    new VarInsnNode(Opcodes.ALOAD, 2),
                    new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "getChunkCacheLightForExt",
                            "(Lnet/minecraft/world/World;II[[Lnet/minecraft/world/chunk/Chunk;Lnet/minecraft/world/EnumSkyBlock;Lnet/minecraft/util/math/BlockPos;)I", false),
                    new InsnNode(Opcodes.IRETURN)));
            addPublicBridgeCopy(node, lightForExt, "ffd$getLightForExt");
        }
        MethodNode lightFor = findMethodOptional(node, "getLightFor", "func_175628_b",
                "(Lnet/minecraft/world/EnumSkyBlock;Lnet/minecraft/util/math/BlockPos;)I");
        if (lightFor != null) {
            replace(lightFor, list(
                    loadChunkCacheFields(node.name, worldField, chunkXField, chunkZField, chunkArrayField),
                    new VarInsnNode(Opcodes.ALOAD, 1),
                    new VarInsnNode(Opcodes.ALOAD, 2),
                    new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "getChunkCacheLightFor",
                            "(Lnet/minecraft/world/World;II[[Lnet/minecraft/world/chunk/Chunk;Lnet/minecraft/world/EnumSkyBlock;Lnet/minecraft/util/math/BlockPos;)I", false),
                    new InsnNode(Opcodes.IRETURN)));
        }
        replace(findMethod(node, "isSideSolid", "isSideSolid",
                "(Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/util/EnumFacing;Z)Z"), list(
                loadChunkCacheFields(node.name, worldField, chunkXField, chunkZField, chunkArrayField),
                new VarInsnNode(Opcodes.ALOAD, 1),
                new VarInsnNode(Opcodes.ALOAD, 2),
                new VarInsnNode(Opcodes.ILOAD, 3),
                new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "isChunkCacheSideSolid",
                        "(Lnet/minecraft/world/World;II[[Lnet/minecraft/world/chunk/Chunk;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/util/EnumFacing;Z)Z", false),
                new InsnNode(Opcodes.IRETURN)));
        MethodNode isExtended = new MethodNode(Opcodes.ACC_PUBLIC | Opcodes.ACC_SYNTHETIC,
                "ffd$isExtended", "()Z", null, null);
        isExtended.instructions.add(new VarInsnNode(Opcodes.ALOAD, 0));
        isExtended.instructions.add(new FieldInsnNode(Opcodes.GETFIELD,
                node.name, worldField, "Lnet/minecraft/world/World;"));
        isExtended.instructions.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS,
                "isExtended", "(Lnet/minecraft/world/World;)Z", false));
        isExtended.instructions.add(new InsnNode(Opcodes.IRETURN));
        node.methods.add(isExtended);
        LOGGER.info("Patched ChunkCache for extended block and light access");
        return write(node);
    }

    public static byte[] transformPlayerChunkMapEntry(byte[] basicClass) {
        ClassNode node = read(basicClass);
        String changedBlocks = findField(node, "[S");
        String chunkField = findField(node, "Lnet/minecraft/world/chunk/Chunk;");

        for (FieldNode field : node.fields) {
            if (changedBlocks.equals(field.name)) {
                field.desc = "[I";
            }
        }
        for (MethodNode method : node.methods) {
            for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null;) {
                AbstractInsnNode next = instruction.getNext();
                if (instruction instanceof FieldInsnNode) {
                    FieldInsnNode field = (FieldInsnNode) instruction;
                    if (node.name.equals(field.owner) && changedBlocks.equals(field.name)) {
                        field.desc = "[I";
                    }
                } else if (instruction instanceof IntInsnNode && instruction.getOpcode() == Opcodes.NEWARRAY
                        && ((IntInsnNode) instruction).operand == Opcodes.T_SHORT) {
                    ((IntInsnNode) instruction).operand = Opcodes.T_INT;
                } else if (instruction.getOpcode() == Opcodes.SALOAD) {
                    method.instructions.set(instruction, new InsnNode(Opcodes.IALOAD));
                } else if (instruction.getOpcode() == Opcodes.SASTORE) {
                    method.instructions.set(instruction, new InsnNode(Opcodes.IASTORE));
                } else if (instruction instanceof MethodInsnNode) {
                    MethodInsnNode call = (MethodInsnNode) instruction;
                    if ("java/util/Arrays".equals(call.owner) && "copyOf".equals(call.name)
                            && "([SI)[S".equals(call.desc)) {
                        call.desc = "([II)[I";
                    } else if ("net/minecraft/network/play/server/SPacketMultiBlockChange".equals(call.owner)
                            && "<init>".equals(call.name)
                            && "(I[SLnet/minecraft/world/chunk/Chunk;)V".equals(call.desc)) {
                        call.desc = "(I[ILnet/minecraft/world/chunk/Chunk;)V";
                    }
                }
                instruction = next;
            }
        }

        MethodNode blockChanged = findMethod(node, "blockChanged", "func_187265_a", "(III)V");
        patchChangedSectionFilter(blockChanged, node.name, chunkField);
        patchPackedBlockChange(blockChanged);

        MethodNode update = findMethod(node, "update", "func_187280_d", "()V");
        patchPackedYReads(update);
        MethodNode provide = findMethod(node, "providePlayerChunk", "func_187268_a", "(Z)Z");
        int prepared = 0;
        for (AbstractInsnNode instruction : provide.instructions.toArray()) {
            if (!(instruction instanceof MethodInsnNode)) continue;
            MethodInsnNode call = (MethodInsnNode) instruction;
            if ("net/minecraft/world/gen/ChunkProviderServer".equals(call.owner)
                    && ("provideChunk".equals(call.name) || "func_186025_d".equals(call.name))
                    && "(II)Lnet/minecraft/world/chunk/Chunk;".equals(call.desc)) {
                provide.instructions.set(call, new MethodInsnNode(Opcodes.INVOKESTATIC,
                        "xy177/farmersfuturedelight/common/world/modern/ModernGenerationLifecycle",
                        "providePlayerChunk",
                        "(Lnet/minecraft/world/gen/ChunkProviderServer;II)Lnet/minecraft/world/chunk/Chunk;", false));
                prepared++;
            }
        }
        require(prepared == 1, "Expected one player chunk generation call, patched " + prepared);
        LOGGER.info("Patched PlayerChunkMapEntry for signed-height block changes");
        return write(node);
    }

    public static byte[] transformModernPlayerChunkMap(byte[] basicClass) {
        ClassNode node = read(basicClass);
        String worldField = findField(node, "Lnet/minecraft/world/WorldServer;");
        MethodNode tick = findMethod(node, "tick", "func_72693_b", "()V");
        MethodNode create = findMethod(node, "getOrCreateEntry", "func_187302_c",
                "(II)Lnet/minecraft/server/management/PlayerChunkMapEntry;");
        List<String> pendingFields = new ObjectArrayList<>(3);
        for (AbstractInsnNode instruction : create.instructions.toArray()) {
            if (!(instruction instanceof FieldInsnNode)) continue;
            FieldInsnNode field = (FieldInsnNode) instruction;
            if (field.getOpcode() == Opcodes.GETFIELD && "Ljava/util/List;".equals(field.desc)
                    && !pendingFields.contains(field.name)) pendingFields.add(field.name);
        }
        require(pendingFields.size() == 3, "Expected player entry and pending lists");
        tick.instructions.insert(list(new VarInsnNode(Opcodes.ALOAD, 0),
                new FieldInsnNode(Opcodes.GETFIELD, node.name,
                        worldField, "Lnet/minecraft/world/WorldServer;"),
                new VarInsnNode(Opcodes.ALOAD, 0),
                new FieldInsnNode(Opcodes.GETFIELD, node.name, pendingFields.get(1), "Ljava/util/List;"),
                new VarInsnNode(Opcodes.ALOAD, 0),
                new FieldInsnNode(Opcodes.GETFIELD, node.name, pendingFields.get(2), "Ljava/util/List;"),
                new MethodInsnNode(Opcodes.INVOKESTATIC,
                        "xy177/farmersfuturedelight/common/world/modern/ModernGenerationLifecycle",
                        "beginPlayerTick", "(Lnet/minecraft/world/WorldServer;Ljava/util/List;Ljava/util/List;)V", false)));
        LOGGER.info("Patched player chunk preparation for the modern generation scheduler");
        return write(node);
    }

    private static void patchNewWorldOptions(ClassNode node) {
        MethodNode load = findMethodOptional(node, "loadAllWorlds", "func_71247_a",
                "(Ljava/lang/String;Ljava/lang/String;JLnet/minecraft/world/WorldType;Ljava/lang/String;)V");
        if (load == null) return;
        for (AbstractInsnNode insn = load.instructions.getFirst(); insn != null; insn = insn.getNext()) {
            if (insn.getOpcode() != Opcodes.INVOKEVIRTUAL) continue;
            MethodInsnNode call = (MethodInsnNode) insn;
            if ("net/minecraft/world/WorldSettings".equals(call.owner)
                    && ("setGeneratorOptions".equals(call.name) || "func_82750_a".equals(call.name))
                    && "(Ljava/lang/String;)Lnet/minecraft/world/WorldSettings;".equals(call.desc)) {
                load.instructions.insertBefore(call, list(
                        new VarInsnNode(Opcodes.ALOAD, 5),
                        new VarInsnNode(Opcodes.ALOAD, 0),
                        new MethodInsnNode(Opcodes.INVOKESTATIC,
                                "xy177/farmersfuturedelight/common/world/modern/ModernGenerationSettings",
                                "newWorldOptions", "(Ljava/lang/String;Lnet/minecraft/world/WorldType;"
                                        + "Lnet/minecraft/server/MinecraftServer;)Ljava/lang/String;", false)));
                return;
            }
        }
        LOGGER.warn("No new-world generator options setter found in MinecraftServer.loadAllWorlds");
    }

    public static byte[] transformMinecraftServer(byte[] basicClass) {
        ClassNode node = read(basicClass);
        patchNewWorldOptions(node);
        MethodNode stop = findMethod(node, "stopServer", "func_71260_j", "()V");
        stop.instructions.insert(list(new VarInsnNode(Opcodes.ALOAD, 0),
                new MethodInsnNode(Opcodes.INVOKESTATIC,
                        "xy177/farmersfuturedelight/common/compat/FFDMekanismQIOCompat",
                        "stopRemainingServices", "(Lnet/minecraft/server/MinecraftServer;)V", false)));
        MethodNode prepare = findMethodOptional(node, "initialWorldChunkLoad", "func_71222_d", "()V");
        if (prepare == null) return write(node);
        LabelNode fallback = new LabelNode();
        prepare.instructions.insert(list(new VarInsnNode(Opcodes.ALOAD, 0),
                new MethodInsnNode(Opcodes.INVOKESTATIC,
                        "xy177/farmersfuturedelight/common/world/modern/ModernSpawnPreparation",
                        "prepare", "(Lnet/minecraft/server/MinecraftServer;)Z", false),
                new JumpInsnNode(Opcodes.IFEQ, fallback), new InsnNode(Opcodes.RETURN), fallback,
                new FrameNode(Opcodes.F_SAME, 0, null, 0, null)));
        LOGGER.info("Patched initial world loading for the modern generation scheduler");
        return write(node);
    }

    public static byte[] transformModernStrongholdPreparation(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode spawn = findMethod(node, "canSpawnStructureAtCoords", "func_75047_a", "(II)Z");
        MethodNode positions = findMethod(node, "generatePositions", "func_189104_c", "()V");
        FieldInsnNode worldField = null;
        for (AbstractInsnNode instruction : positions.instructions.toArray()) {
            if (instruction instanceof FieldInsnNode) {
                FieldInsnNode field = (FieldInsnNode) instruction;
                if (field.getOpcode() == Opcodes.GETFIELD && "Lnet/minecraft/world/World;".equals(field.desc)) {
                    worldField = field;
                    break;
                }
            }
        }
        require(worldField != null, "Expected the stronghold world field");
        String checkedField = findField(node, "Z");
        String distanceField = findField(node, "D");
        String coordinatesField = findField(node, "[Lnet/minecraft/util/math/ChunkPos;");
        String spreadField = findField(node, "I");
        LabelNode fallback = new LabelNode();
        spawn.instructions.insert(list(new VarInsnNode(Opcodes.ALOAD, 0),
                new VarInsnNode(Opcodes.ALOAD, 0),
                new FieldInsnNode(Opcodes.GETFIELD, worldField.owner,
                        worldField.name, worldField.desc),
                new VarInsnNode(Opcodes.ALOAD, 0),
                new FieldInsnNode(Opcodes.GETFIELD, node.name, checkedField, "Z"),
                new VarInsnNode(Opcodes.ALOAD, 0),
                new FieldInsnNode(Opcodes.GETFIELD, node.name, distanceField, "D"),
                new VarInsnNode(Opcodes.ALOAD, 0),
                new FieldInsnNode(Opcodes.GETFIELD, node.name, coordinatesField, "[Lnet/minecraft/util/math/ChunkPos;"),
                new InsnNode(Opcodes.ARRAYLENGTH),
                new VarInsnNode(Opcodes.ALOAD, 0),
                new FieldInsnNode(Opcodes.GETFIELD, node.name, spreadField, "I"),
                new VarInsnNode(Opcodes.ILOAD, 1), new VarInsnNode(Opcodes.ILOAD, 2),
                new MethodInsnNode(Opcodes.INVOKESTATIC,
                        "xy177/farmersfuturedelight/common/world/modern/ModernStructurePreparation",
                        "skipStronghold", "(Lnet/minecraft/world/gen/structure/MapGenStronghold;Lnet/minecraft/world/World;ZDIIII)Z", false),
                new JumpInsnNode(Opcodes.IFEQ, fallback), new InsnNode(Opcodes.ICONST_0),
                new InsnNode(Opcodes.IRETURN), fallback,
                new FrameNode(Opcodes.F_SAME, 0, null, 0, null)));
        FieldInsnNode structuresField = null;
        MethodInsnNode initialize = null;
        for (AbstractInsnNode instruction : positions.instructions.toArray()) {
            if (instruction instanceof FieldInsnNode) {
                FieldInsnNode field = (FieldInsnNode) instruction;
                if (field.getOpcode() == Opcodes.GETFIELD && field.desc.contains("Long2ObjectMap")) structuresField = field;
            } else if (instruction instanceof MethodInsnNode) {
                MethodInsnNode call = (MethodInsnNode) instruction;
                if ("(Lnet/minecraft/world/World;)V".equals(call.desc)) initialize = call;
            }
        }
        require(structuresField != null && initialize != null, "Expected stronghold saved-position initialization");
        LabelNode originalPositions = new LabelNode();
        positions.instructions.insert(initialize, list(new VarInsnNode(Opcodes.ALOAD, 0),
                new VarInsnNode(Opcodes.ALOAD, 0),
                new FieldInsnNode(Opcodes.GETFIELD, worldField.owner, worldField.name, worldField.desc),
                new VarInsnNode(Opcodes.ALOAD, 0),
                new FieldInsnNode(Opcodes.GETFIELD, node.name, coordinatesField, "[Lnet/minecraft/util/math/ChunkPos;"),
                new VarInsnNode(Opcodes.ALOAD, 0),
                new FieldInsnNode(Opcodes.GETFIELD, structuresField.owner, structuresField.name, structuresField.desc),
                new VarInsnNode(Opcodes.ALOAD, 0),
                new FieldInsnNode(Opcodes.GETFIELD, node.name, distanceField, "D"),
                new VarInsnNode(Opcodes.ALOAD, 0),
                new FieldInsnNode(Opcodes.GETFIELD, node.name, spreadField, "I"),
                new MethodInsnNode(Opcodes.INVOKESTATIC,
                        "xy177/farmersfuturedelight/common/world/modern/ModernStructurePreparation", "applyPositions",
                        "(Lnet/minecraft/world/gen/structure/MapGenStronghold;Lnet/minecraft/world/World;[Lnet/minecraft/util/math/ChunkPos;Lit/unimi/dsi/fastutil/longs/Long2ObjectMap;DI)Z", false),
                new JumpInsnNode(Opcodes.IFEQ, originalPositions), new InsnNode(Opcodes.RETURN), originalPositions,
                new FrameNode(Opcodes.F_SAME, 0, null, 0, null)));
        LOGGER.info("Patched stronghold preparation for the modern generation scheduler");
        return write(node);
    }

    public static byte[] transformNetherProvider(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode method = findMethod(node, "createChunkGenerator", "func_186060_c", "()Lnet/minecraft/world/gen/IChunkGenerator;");
        int replaced = 0;
        for (AbstractInsnNode instruction : method.instructions.toArray()) {
            if (instruction.getOpcode() == Opcodes.NEW && instruction instanceof TypeInsnNode
                    && "net/minecraft/world/gen/ChunkGeneratorHell".equals(((TypeInsnNode) instruction).desc)) {
                AbstractInsnNode duplicate = instruction.getNext();
                require(duplicate.getOpcode() == Opcodes.DUP, "Expected Nether generator constructor duplicate");
                method.instructions.remove(duplicate);
                method.instructions.remove(instruction);
            } else if (instruction instanceof MethodInsnNode) {
                MethodInsnNode call = (MethodInsnNode) instruction;
                if ("net/minecraft/world/gen/ChunkGeneratorHell".equals(call.owner) && "<init>".equals(call.name)) {
                    method.instructions.set(call, new MethodInsnNode(Opcodes.INVOKESTATIC,
                            "xy177/farmersfuturedelight/common/world/nether/NetherGeneration", "create",
                            "(Lnet/minecraft/world/World;ZJ)Lnet/minecraft/world/gen/IChunkGenerator;", false));
                    replaced++;
                }
            }
        }
        require(replaced == 1, "Expected one Nether generator factory, found " + replaced);
        return write(node);
    }

    public static byte[] transformWorldProvider(byte[] basicClass) {
        ClassNode node = read(basicClass);
        String worldField = findField(node, "Lnet/minecraft/world/World;");
        patchProviderHeightReturn(findMethod(node, "getHeight", "getHeight", "()I"), node.name,
                worldField);
        patchProviderHeightReturn(findMethod(node, "getActualHeight", "getActualHeight", "()I"),
                node.name, worldField);
        MethodNode cloudHeight = findMethodOptional(node, "getCloudHeight", "func_76571_f", "()F");
        if (cloudHeight != null) {
            patchProviderCloudHeightReturn(cloudHeight, node.name, worldField);
        }
        LOGGER.info("Patched WorldProvider height and optional cloud-height reporting");
        return write(node);
    }

    public static byte[] transformWorldProviderCloudOnly(byte[] basicClass) {
        ClassNode node = read(basicClass);
        String worldField = findField(node, "Lnet/minecraft/world/World;");
        MethodNode cloudHeight = findMethodOptional(node, "getCloudHeight", "func_76571_f", "()F");
        if (cloudHeight != null) {
            patchProviderCloudHeightReturn(cloudHeight, node.name, worldField);
        }
        LOGGER.info("Delegated WorldProvider height to CaveBiomesAPI and retained cloud-height configuration");
        return write(node);
    }

    public static void patchProviderHeightReturn(MethodNode method, String owner, String worldField) {
        for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null;
                instruction = instruction.getNext()) {
            if (instruction.getOpcode() != Opcodes.IRETURN) {
                continue;
            }
            method.instructions.insertBefore(instruction, list(
                    new VarInsnNode(Opcodes.ALOAD, 0),
                    new FieldInsnNode(Opcodes.GETFIELD, owner, worldField,
                            "Lnet/minecraft/world/World;"),
                    new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "adjustProviderHeight",
                            "(ILnet/minecraft/world/World;)I", false)));
        }
    }

    public static void patchProviderCloudHeightReturn(MethodNode method, String owner,
            String worldField) {
        for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null;
                instruction = instruction.getNext()) {
            if (instruction.getOpcode() != Opcodes.FRETURN) {
                continue;
            }
            method.instructions.insertBefore(instruction, list(
                    new VarInsnNode(Opcodes.ALOAD, 0),
                    new FieldInsnNode(Opcodes.GETFIELD, owner, worldField,
                            "Lnet/minecraft/world/World;"),
                    new MethodInsnNode(Opcodes.INVOKESTATIC, GAMEPLAY_HOOKS,
                            "adjustCloudHeight", "(FLnet/minecraft/world/World;)F", false)));
        }
    }

    public static byte[] transformWorldServer(byte[] basicClass) {
        ClassNode node = read(basicClass);
        replace(findMethod(node, "getPendingBlockUpdates", "func_72920_a",
                "(Lnet/minecraft/world/chunk/Chunk;Z)Ljava/util/List;"), list(
                new VarInsnNode(Opcodes.ALOAD, 0),
                new VarInsnNode(Opcodes.ALOAD, 1),
                new VarInsnNode(Opcodes.ILOAD, 2),
                new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "getPendingBlockUpdates",
                        "(Lnet/minecraft/world/WorldServer;Lnet/minecraft/world/chunk/Chunk;Z)Ljava/util/List;", false),
                new InsnNode(Opcodes.ARETURN)));
        patchWorldServerGameplay(node);
        LOGGER.info("Patched WorldServer pending ticks, sleeping percentage, and lightning behavior");
        return write(node);
    }

    public static byte[] transformWorldServerGameplayOnly(byte[] basicClass) {
        ClassNode node = read(basicClass);
        patchWorldServerGameplay(node);
        LOGGER.info("Delegated WorldServer height handling to CaveBiomesAPI and retained gameplay rules");
        return write(node);
    }

    public static void patchWorldServerGameplay(ClassNode node) {
        MethodNode constructor = findMethod(node, "<init>", "<init>",
                "(Lnet/minecraft/server/MinecraftServer;Lnet/minecraft/world/storage/ISaveHandler;"
                        + "Lnet/minecraft/world/storage/WorldInfo;ILnet/minecraft/profiler/Profiler;)V");
        int pendingTickSets = 0;
        for (AbstractInsnNode instruction : constructor.instructions.toArray()) {
            if (instruction.getOpcode() != Opcodes.PUTFIELD) continue;
            FieldInsnNode field = (FieldInsnNode) instruction;
            if (!node.name.equals(field.owner) || !"Ljava/util/Set;".equals(field.desc)
                    || !("pendingTickListEntriesHashSet".equals(field.name) || "field_73064_N".equals(field.name))) continue;
            constructor.instructions.insertBefore(field, list(new VarInsnNode(Opcodes.ALOAD, 0),
                    new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "selectPendingTickSet",
                            "(Ljava/util/Set;Lnet/minecraft/world/World;)Ljava/util/Set;", false)));
            pendingTickSets++;
        }
        require(pendingTickSets == 1, "Expected one WorldServer pending tick set, patched " + pendingTickSets);
        replace(findMethod(node, "areAllPlayersAsleep", "func_73056_e", "()Z"), list(
                new VarInsnNode(Opcodes.ALOAD, 0),
                new MethodInsnNode(Opcodes.INVOKESTATIC, GAMEPLAY_HOOKS,
                        "hasEnoughFullySleepingPlayers", "(Lnet/minecraft/world/WorldServer;)Z", false),
                new InsnNode(Opcodes.IRETURN)));
        replace(findMethod(node, "adjustPosToNearbyEntity", "func_175736_a",
                "(Lnet/minecraft/util/math/BlockPos;)Lnet/minecraft/util/math/BlockPos;"), list(
                new VarInsnNode(Opcodes.ALOAD, 0),
                new VarInsnNode(Opcodes.ALOAD, 1),
                new InsnNode(Opcodes.ICONST_M1),
                new MethodInsnNode(Opcodes.INVOKESTATIC, GAMEPLAY_HOOKS,
                        "findLightningTarget",
                         "(Lnet/minecraft/world/WorldServer;Lnet/minecraft/util/math/BlockPos;I)Lnet/minecraft/util/math/BlockPos;",
                         false),
                new InsnNode(Opcodes.ARETURN)));
        patchLightningRodSkeletonTrap(findMethod(node, "updateBlocks", "func_147456_g", "()V"));
        int waterloggedTicks = 0;
        for (MethodNode method : node.methods) {
            for (AbstractInsnNode instruction = method.instructions.getFirst();
                    instruction != null; instruction = instruction.getNext()) {
                if (!(instruction instanceof MethodInsnNode)) {
                    continue;
                }
                MethodInsnNode call = (MethodInsnNode) instruction;
                if ("net/minecraft/block/Block".equals(call.owner)
                        && ("updateTick".equals(call.name) || "func_180650_b".equals(call.name))
                        && "(Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;"
                                .concat("Lnet/minecraft/block/state/IBlockState;"
                                        + "Ljava/util/Random;)V")
                                .equals(call.desc)) {
                    call.setOpcode(Opcodes.INVOKESTATIC);
                    call.owner = GAMEPLAY_HOOKS;
                    call.name = "updateBlockTickWithWaterlogging";
                    call.desc = "(Lnet/minecraft/block/Block;Lnet/minecraft/world/World;"
                            + "Lnet/minecraft/util/math/BlockPos;"
                            + "Lnet/minecraft/block/state/IBlockState;Ljava/util/Random;)V";
                    call.itf = false;
                    waterloggedTicks++;
                }
            }
        }
        require(waterloggedTicks == 2,
                "Expected two WorldServer waterlogged tick calls, patched " + waterloggedTicks);
    }

    public static void patchLightningRodSkeletonTrap(MethodNode method) {
        int strikePosLocal = -1;
        AbstractInsnNode skeletonHorseNew = null;
        LabelNode normalLightningLabel = null;
        int lightningBoltNews = 0;

        for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null;
                instruction = instruction.getNext()) {
            if (instruction instanceof MethodInsnNode) {
                MethodInsnNode call = (MethodInsnNode) instruction;
                if (("adjustPosToNearbyEntity".equals(call.name) || "func_175736_a".equals(call.name))
                        && "(Lnet/minecraft/util/math/BlockPos;)Lnet/minecraft/util/math/BlockPos;"
                                .equals(call.desc)) {
                    AbstractInsnNode store = nextReal(instruction);
                    if (store instanceof VarInsnNode && store.getOpcode() == Opcodes.ASTORE) {
                        strikePosLocal = ((VarInsnNode) store).var;
                    }
                }
            }
            if (!(instruction instanceof TypeInsnNode)
                    || instruction.getOpcode() != Opcodes.NEW) {
                continue;
            }
            String desc = ((TypeInsnNode) instruction).desc;
            if ("net/minecraft/entity/passive/EntitySkeletonHorse".equals(desc)) {
                skeletonHorseNew = instruction;
            } else if (skeletonHorseNew != null
                    && "net/minecraft/entity/effect/EntityLightningBolt".equals(desc)
                    && ++lightningBoltNews == 2) {
                AbstractInsnNode cursor = instruction.getPrevious();
                while (cursor != null && !(cursor instanceof LabelNode)) {
                    cursor = cursor.getPrevious();
                }
                normalLightningLabel = (LabelNode) cursor;
                break;
            }
        }

        if (strikePosLocal < 0 || skeletonHorseNew == null || normalLightningLabel == null) {
            throw new IllegalStateException("Missing WorldServer lightning skeleton-trap pattern");
        }
        method.instructions.insertBefore(skeletonHorseNew, list(
                new VarInsnNode(Opcodes.ALOAD, 0),
                new VarInsnNode(Opcodes.ALOAD, strikePosLocal),
                new MethodInsnNode(Opcodes.INVOKESTATIC, GAMEPLAY_HOOKS,
                        "isLightningRodStrikeTarget",
                        "(Lnet/minecraft/world/WorldServer;Lnet/minecraft/util/math/BlockPos;)Z", false),
                new JumpInsnNode(Opcodes.IFNE, normalLightningLabel)));
    }

    public static byte[] transformBiomeCreatureTypeSwitch(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode method = findMethod(node, "getSpawnableList", "func_76747_a",
                "(Lnet/minecraft/entity/EnumCreatureType;)Ljava/util/List;");
        AbstractInsnNode arrayRead = null;
        for (AbstractInsnNode instruction = method.instructions.getFirst();
                instruction != null; instruction = instruction.getNext()) {
            if (instruction.getOpcode() != Opcodes.IALOAD) {
                continue;
            }
            AbstractInsnNode ordinal = previousReal(instruction);
            AbstractInsnNode branch = nextReal(instruction);
            if (!(ordinal instanceof MethodInsnNode)
                    || !"net/minecraft/entity/EnumCreatureType".equals(
                            ((MethodInsnNode) ordinal).owner)
                    || !"ordinal".equals(((MethodInsnNode) ordinal).name)
                    || !"()I".equals(((MethodInsnNode) ordinal).desc)
                    || !(branch instanceof TableSwitchInsnNode)) {
                continue;
            }
            TableSwitchInsnNode cases =
                    (TableSwitchInsnNode) branch;
            require(cases.min > 0 || cases.max < 0,
                    "Biome creature-type switch must reserve zero for the default branch");
            require(arrayRead == null, "Multiple biome creature-type switch array reads");
            arrayRead = instruction;
        }
        require(arrayRead != null, "Missing biome creature-type switch array read");
        method.instructions.set(arrayRead, new MethodInsnNode(Opcodes.INVOKESTATIC,
                GAMEPLAY_HOOKS, "biomeCreatureTypeSwitch", "([II)I", false));
        LOGGER.info("Patched biome spawn lists for late-added creature types");
        return write(node);
    }

    private static void skipMissingSpawnColumn(MethodNode method, MethodInsnNode sample) {
        for (AbstractInsnNode cursor = nextReal(sample); cursor != null; cursor = nextReal(cursor)) {
            if (!(cursor instanceof MethodInsnNode)) continue;
            MethodInsnNode call = (MethodInsnNode) cursor;
            if (!"net/minecraft/block/state/IBlockState".equals(call.owner)
                    || !("isNormalCube".equals(call.name) || "func_185915_l".equals(call.name))
                    || !"()Z".equals(call.desc)) continue;
            AbstractInsnNode branch = nextReal(call);
            require(branch instanceof JumpInsnNode && (branch.getOpcode() == Opcodes.IFNE
                    || branch.getOpcode() == Opcodes.IFEQ), "Missing natural-spawn solid block branch");
            LabelNode skip;
            if (branch.getOpcode() == Opcodes.IFNE) {
                skip = ((JumpInsnNode) branch).label;
            } else {
                skip = new LabelNode();
                method.instructions.insert(branch, skip);
            }
            LabelNode present = new LabelNode();
            method.instructions.insert(sample, list(
                    new InsnNode(Opcodes.DUP),
                    new JumpInsnNode(Opcodes.IFNONNULL, present),
                    new InsnNode(Opcodes.POP),
                    new JumpInsnNode(Opcodes.GOTO, skip),
                    present));
            return;
        }
        throw new IllegalStateException("Missing natural-spawn solid block check");
    }

    private static void guardOptifineSpawnColumn(MethodNode sampler) {
        MethodInsnNode lookup = new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "loadedSpawnColumn",
                "(Lnet/minecraft/world/World;II)Lnet/minecraft/world/chunk/Chunk;", false);
        LabelNode loaded = new LabelNode();
        AbstractInsnNode first = sampler.instructions.getFirst();
        while (first != null && first.getOpcode() < 0) first = first.getNext();
        AbstractInsnNode x = nextReal(first), z = nextReal(x), read = nextReal(z);
        if (first instanceof VarInsnNode && first.getOpcode() == Opcodes.ALOAD && ((VarInsnNode) first).var == 0
                && x instanceof VarInsnNode && x.getOpcode() == Opcodes.ILOAD && ((VarInsnNode) x).var == 1
                && z instanceof VarInsnNode && z.getOpcode() == Opcodes.ILOAD && ((VarInsnNode) z).var == 2
                && read instanceof MethodInsnNode && read.getOpcode() == Opcodes.INVOKEVIRTUAL) {
            MethodInsnNode call = (MethodInsnNode) read;
            if (("func_72964_e".equals(call.name) || "getChunkFromChunkCoords".equals(call.name)
                    || "getChunk".equals(call.name)) && "(II)Lnet/minecraft/world/chunk/Chunk;".equals(call.desc)) {
                sampler.instructions.set(call, lookup);
                sampler.instructions.insert(lookup, list(
                        new InsnNode(Opcodes.DUP),
                        new JumpInsnNode(Opcodes.IFNONNULL, loaded),
                        new InsnNode(Opcodes.POP),
                        new InsnNode(Opcodes.ACONST_NULL),
                        new InsnNode(Opcodes.ARETURN),
                        loaded));
                return;
            }
        }
        sampler.instructions.insert(list(
                new VarInsnNode(Opcodes.ALOAD, 0),
                new VarInsnNode(Opcodes.ILOAD, 1),
                new VarInsnNode(Opcodes.ILOAD, 2),
                lookup,
                new JumpInsnNode(Opcodes.IFNONNULL, loaded),
                new InsnNode(Opcodes.ACONST_NULL),
                new InsnNode(Opcodes.ARETURN),
                loaded));
    }

    public static byte[] transformWorldEntitySpawner(byte[] basicClass) {
        ClassNode node = read(basicClass);
        int spawnInitializers = 0;
        int worldgenSelections = 0;
        int worldgenChances = 0;
        String springAnimals = "xy177/farmersfuturedelight/common/entity/FFDSpringAnimals";
        String wolfVariants = "xy177/farmersfuturedelight/common/entity/FFDWolfVariants";
        String samplePosition = "(Lnet/minecraft/world/World;II)Lnet/minecraft/util/math/BlockPos;";
        String sampleMutable = "(Lnet/minecraft/world/World;IILnet/optifine/BlockPosM;)Lnet/optifine/BlockPosM;";
        for (MethodNode method : node.methods) {
            boolean worldgen = "(Lnet/minecraft/world/World;Lnet/minecraft/world/biome/Biome;IIIILjava/util/Random;)V"
                    .equals(method.desc) && ("performWorldGenSpawning".equals(method.name) || "func_77191_a".equals(method.name));
            String limits = "xy177/farmersfuturedelight/common/entity/WaterSpawnLimits";
            boolean natural = "(Lnet/minecraft/world/WorldServer;ZZZ)I".equals(method.desc);
            int limitsLocal = -1;
            if (natural) {
                limitsLocal = method.maxLocals++;
                method.instructions.insert(list(
                        new TypeInsnNode(Opcodes.NEW, limits),
                        new InsnNode(Opcodes.DUP),
                        new MethodInsnNode(Opcodes.INVOKESPECIAL, limits, "<init>", "()V", false),
                        new VarInsnNode(Opcodes.ASTORE, limitsLocal)));
            }
            int groupAttempts = -1;
            MethodInsnNode playerRange = null;
            for (AbstractInsnNode instruction : method.instructions.toArray()) {
                if (natural && instruction.getOpcode() == Opcodes.CHECKCAST
                        && "net/minecraft/util/math/ChunkPos".equals(((TypeInsnNode) instruction).desc)) {
                    method.instructions.insert(instruction, list(
                            new InsnNode(Opcodes.DUP),
                            new VarInsnNode(Opcodes.ALOAD, limitsLocal),
                            new InsnNode(Opcodes.SWAP),
                            new MethodInsnNode(Opcodes.INVOKEVIRTUAL, limits, "beginChunk",
                                    "(Lnet/minecraft/util/math/ChunkPos;)V", false)));
                }
                if (!(instruction instanceof MethodInsnNode)) {
                    continue;
                }
                MethodInsnNode call = (MethodInsnNode) instruction;
                if (natural) {
                    if (node.name.equals(call.owner)
                            && ("getRandomChunkPosition".equals(call.name) || "func_180621_a".equals(call.name))
                            && (samplePosition.equals(call.desc) || sampleMutable.equals(call.desc))) {
                        skipMissingSpawnColumn(method, call);
                        continue;
                    }
                    if (("isAnyPlayerWithinRangeAt".equals(call.name) || "func_175636_b".equals(call.name))
                            && "(DDDD)Z".equals(call.desc)) {
                        playerRange = call;
                    }
                    if ("net/minecraft/util/math/MathHelper".equals(call.owner) && "(D)I".equals(call.desc)
                            && ("ceil".equals(call.name) || "func_76143_f".equals(call.name))
                            && nextReal(call).getOpcode() == Opcodes.ISTORE) {
                        groupAttempts = ((VarInsnNode) nextReal(call)).var;
                    }
                    if ("net/minecraft/world/WorldServer".equals(call.owner)
                            && ("spawnEntity".equals(call.name) || "func_72838_d".equals(call.name))
                            && "(Lnet/minecraft/entity/Entity;)Z".equals(call.desc)) {
                        method.instructions.insertBefore(call, new VarInsnNode(Opcodes.ALOAD, limitsLocal));
                        method.instructions.set(call, new MethodInsnNode(Opcodes.INVOKESTATIC, limits, "spawn",
                                "(Lnet/minecraft/world/WorldServer;Lnet/minecraft/entity/Entity;L" + limits + ";)Z", false));
                        continue;
                    }
                    if ("net/minecraft/world/WorldServer".equals(call.owner)
                            && ("getSpawnListEntryForTypeAt".equals(call.name) || "func_175734_a".equals(call.name))) {
                        if (playerRange != null) {
                            AbstractInsnNode pos = previousReal(call);
                            require(pos instanceof VarInsnNode && pos.getOpcode() == Opcodes.ALOAD,
                                    "Missing natural-spawn group position");
                            method.instructions.insert(playerRange, list(
                                    new VarInsnNode(Opcodes.ALOAD, 1),
                                    new VarInsnNode(Opcodes.ALOAD, ((VarInsnNode) pos).var),
                                    new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "skipSpawnAttempt",
                                            "(ZLnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;)Z", false)));
                            playerRange = null;
                        }
                        method.instructions.insertBefore(call, new VarInsnNode(Opcodes.ALOAD, limitsLocal));
                        MethodInsnNode selection = new MethodInsnNode(Opcodes.INVOKESTATIC, limits, "select",
                                "(Lnet/minecraft/world/WorldServer;Lnet/minecraft/entity/EnumCreatureType;"
                                        + "Lnet/minecraft/util/math/BlockPos;L" + limits
                                        + ";)Lnet/minecraft/world/biome/Biome$SpawnListEntry;", false);
                        method.instructions.set(call, selection);
                        if (groupAttempts >= 0) {
                            method.instructions.insert(selection, list(
                                    new InsnNode(Opcodes.DUP),
                                    new VarInsnNode(Opcodes.ILOAD, groupAttempts),
                                    new VarInsnNode(Opcodes.ALOAD, 1),
                                    new MethodInsnNode(Opcodes.INVOKESTATIC, limits, "attempts",
                                            "(Lnet/minecraft/world/biome/Biome$SpawnListEntry;ILnet/minecraft/world/WorldServer;)I", false),
                                    new VarInsnNode(Opcodes.ISTORE, groupAttempts)));
                        }
                        continue;
                    }
                }
                if (worldgen && "net/minecraft/world/biome/Biome".equals(call.owner)
                        && "(Lnet/minecraft/entity/EnumCreatureType;)Ljava/util/List;".equals(call.desc)
                        && ("getSpawnableList".equals(call.name) || "func_76747_a".equals(call.name))) {
                    method.instructions.insertBefore(call, list(
                            new VarInsnNode(Opcodes.ALOAD, 0),
                            new VarInsnNode(Opcodes.ILOAD, 2),
                            new VarInsnNode(Opcodes.ILOAD, 3),
                            new VarInsnNode(Opcodes.ILOAD, 4),
                            new VarInsnNode(Opcodes.ILOAD, 5)));
                    method.instructions.set(call, new MethodInsnNode(Opcodes.INVOKESTATIC,
                            wolfVariants, "worldgenSpawns",
                            "(Lnet/minecraft/world/biome/Biome;Lnet/minecraft/entity/EnumCreatureType;"
                                    + "Lnet/minecraft/world/World;IIII)Ljava/util/List;", false));
                    continue;
                }
                if (worldgen && "net/minecraft/world/biome/Biome".equals(call.owner)
                        && "()F".equals(call.desc)
                        && ("getSpawningChance".equals(call.name) || "func_76741_f".equals(call.name))) {
                    method.instructions.insertBefore(call, list(
                            new VarInsnNode(Opcodes.ALOAD, 0),
                            new VarInsnNode(Opcodes.ILOAD, 2),
                            new VarInsnNode(Opcodes.ILOAD, 3),
                            new VarInsnNode(Opcodes.ILOAD, 4),
                            new VarInsnNode(Opcodes.ILOAD, 5)));
                    method.instructions.set(call, new MethodInsnNode(Opcodes.INVOKESTATIC,
                            wolfVariants, "worldgenSpawnChance",
                            "(Lnet/minecraft/world/biome/Biome;Lnet/minecraft/world/World;IIII)F", false));
                    worldgenChances++;
                    continue;
                }
                if (worldgen && "net/minecraft/util/WeightedRandom".equals(call.owner)
                        && "(Ljava/util/Random;Ljava/util/List;)Lnet/minecraft/util/WeightedRandom$Item;".equals(call.desc)) {
                    method.instructions.insertBefore(call, new VarInsnNode(Opcodes.ALOAD, 6));
                    method.instructions.set(call, new MethodInsnNode(Opcodes.INVOKESTATIC,
                            wolfVariants, "selectWorldgenSpawn",
                            "(Ljava/util/Random;Ljava/util/List;Ljava/util/Random;)"
                                    + "Lnet/minecraft/world/biome/Biome$SpawnListEntry;", false));
                    worldgenSelections++;
                    continue;
                }
                if (worldgen && "net/minecraft/world/WorldEntitySpawner".equals(call.owner)
                        && ("canCreatureTypeSpawnAtLocation".equals(call.name) || "func_180267_a".equals(call.name))) {
                    AbstractInsnNode position = call.getPrevious();
                    if (position instanceof VarInsnNode && position.getOpcode() == Opcodes.ALOAD) {
                        method.instructions.insert(call, list(
                                new VarInsnNode(Opcodes.ALOAD, 8),
                                new VarInsnNode(Opcodes.ALOAD, 0),
                                new VarInsnNode(Opcodes.ALOAD, ((VarInsnNode) position).var),
                                new MethodInsnNode(Opcodes.INVOKESTATIC,
                                        "xy177/farmersfuturedelight/common/entity/FFDWolfRules", "worldgenPlacement",
                                        "(ZLnet/minecraft/world/biome/Biome$SpawnListEntry;Lnet/minecraft/world/World;"
                                                + "Lnet/minecraft/util/math/BlockPos;)Z", false)));
                    }
                    continue;
                }
                if (worldgen && call.getOpcode() == Opcodes.INVOKEVIRTUAL
                        && "net/minecraft/world/World".equals(call.owner)
                        && ("spawnEntity".equals(call.name) || "func_72838_d".equals(call.name))
                        && "(Lnet/minecraft/entity/Entity;)Z".equals(call.desc)) {
                    method.instructions.set(call, new MethodInsnNode(Opcodes.INVOKESTATIC, springAnimals,
                            "spawnBeforeInitialization", "(Lnet/minecraft/world/World;Lnet/minecraft/entity/Entity;)Z", false));
                    continue;
                }
                if (call.getOpcode() != Opcodes.INVOKEVIRTUAL
                        || !"net/minecraft/entity/EntityLiving".equals(call.owner)
                        || !("onInitialSpawn".equals(call.name)
                                || "func_180482_a".equals(call.name))
                        || !("(Lnet/minecraft/world/DifficultyInstance;"
                                + "Lnet/minecraft/entity/IEntityLivingData;)"
                                + "Lnet/minecraft/entity/IEntityLivingData;").equals(call.desc)) {
                    continue;
                }
                int entityLocal = method.maxLocals++;
                int difficultyLocal = method.maxLocals++;
                int dataLocal = method.maxLocals++;
                method.instructions.insertBefore(call, list(
                        new VarInsnNode(Opcodes.ASTORE, dataLocal),
                        new VarInsnNode(Opcodes.ASTORE, difficultyLocal),
                        new VarInsnNode(Opcodes.ASTORE, entityLocal),
                        new VarInsnNode(Opcodes.ALOAD, entityLocal),
                        new VarInsnNode(Opcodes.ALOAD, difficultyLocal),
                        new VarInsnNode(Opcodes.ALOAD, dataLocal),
                        new MethodInsnNode(Opcodes.INVOKESTATIC, GAMEPLAY_HOOKS,
                                "prepareNaturalSpawnGroupData",
                                "(Lnet/minecraft/entity/IEntityLivingData;)"
                                        + "Lnet/minecraft/entity/IEntityLivingData;",
                                false)));
                InsnList finish = list(
                        new VarInsnNode(Opcodes.ALOAD, entityLocal),
                        new InsnNode(Opcodes.SWAP),
                        new VarInsnNode(Opcodes.ALOAD, dataLocal),
                        new MethodInsnNode(Opcodes.INVOKESTATIC, GAMEPLAY_HOOKS,
                                "finishNaturalSpawn",
                                "(Lnet/minecraft/entity/EntityLiving;"
                                        + "Lnet/minecraft/entity/IEntityLivingData;"
                                        + "Lnet/minecraft/entity/IEntityLivingData;)"
                                        + "Lnet/minecraft/entity/IEntityLivingData;",
                                false));
                if (worldgen) {
                    finish.add(new VarInsnNode(Opcodes.ALOAD, entityLocal));
                    finish.add(new InsnNode(Opcodes.SWAP));
                    finish.add(new MethodInsnNode(Opcodes.INVOKESTATIC, springAnimals, "spawnAfterInitialization",
                            "(Lnet/minecraft/entity/EntityLiving;Lnet/minecraft/entity/IEntityLivingData;)"
                                    + "Lnet/minecraft/entity/IEntityLivingData;", false));
                }
                method.instructions.insert(call, finish);
                spawnInitializers++;
            }
        }
        require(spawnInitializers == 2,
                "Expected two natural-spawn group initializers, patched " + spawnInitializers);
        require(worldgenChances == 1 && worldgenSelections == 1,
                "Expected one worldgen spawn chance and selection hook, patched "
                        + worldgenChances + " chances and " + worldgenSelections + " selections");
        replace(findMethod(node, "getRandomChunkPosition", "func_180621_a", samplePosition), list(
                new VarInsnNode(Opcodes.ALOAD, 0),
                new VarInsnNode(Opcodes.ILOAD, 1),
                new VarInsnNode(Opcodes.ILOAD, 2),
                new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "getRandomChunkPosition", samplePosition, false),
                new InsnNode(Opcodes.ARETURN)));
        MethodNode optifineRandomPosition = findMethodOptional(node, "getRandomChunkPosition", "func_180621_a", sampleMutable);
        if (optifineRandomPosition != null) {
            guardOptifineSpawnColumn(optifineRandomPosition);
            LabelNode sampled = new LabelNode();
            prependExtendedWorldBranch(optifineRandomPosition, list(
                    new VarInsnNode(Opcodes.ALOAD, 0)), list(
                    new VarInsnNode(Opcodes.ALOAD, 0),
                    new VarInsnNode(Opcodes.ILOAD, 1),
                    new VarInsnNode(Opcodes.ILOAD, 2),
                    new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "getRandomChunkPosition", samplePosition, false),
                    new VarInsnNode(Opcodes.ASTORE, 4),
                    new VarInsnNode(Opcodes.ALOAD, 4),
                    new JumpInsnNode(Opcodes.IFNONNULL, sampled),
                    new InsnNode(Opcodes.ACONST_NULL),
                    new InsnNode(Opcodes.ARETURN),
                    sampled,
                    new VarInsnNode(Opcodes.ALOAD, 3),
                    new VarInsnNode(Opcodes.ALOAD, 4),
                    new MethodInsnNode(Opcodes.INVOKEVIRTUAL, "net/minecraft/util/math/BlockPos",
                            "func_177958_n", "()I", false),
                    new VarInsnNode(Opcodes.ALOAD, 4),
                    new MethodInsnNode(Opcodes.INVOKEVIRTUAL, "net/minecraft/util/math/BlockPos",
                            "func_177956_o", "()I", false),
                    new VarInsnNode(Opcodes.ALOAD, 4),
                    new MethodInsnNode(Opcodes.INVOKEVIRTUAL, "net/minecraft/util/math/BlockPos",
                            "func_177952_p", "()I", false),
                    new MethodInsnNode(Opcodes.INVOKEVIRTUAL, "net/optifine/BlockPosM",
                            "setXyz", "(III)V", false),
                    new VarInsnNode(Opcodes.ALOAD, 3),
                    new InsnNode(Opcodes.ARETURN)));
        }
        LOGGER.info("Patched natural-spawn group ages and vertical range{}",
                optifineRandomPosition == null ? "" : " and OptiFine sampler");
        return writeWithFrames(node);
    }

    public static byte[] transformEmptyChunk(byte[] basicClass) {
        ClassNode node = read(basicClass);
        replace(findMethod(node, "getHeightValue", "func_76611_b", "(II)I"), list(
                new VarInsnNode(Opcodes.ALOAD, 0),
                new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "minY",
                        "(Lnet/minecraft/world/chunk/Chunk;)I", false),
                new InsnNode(Opcodes.IRETURN)));
        LOGGER.info("Patched EmptyChunk height floor");
        return write(node);
    }

    private static final String VANILLA_SPAWN_EGGS =
            "xy177/farmersfuturedelight/common/registry/FFDVanillaSpawnEggs";

    public static byte[] transformLegacySpawnEggStack(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode constructor = findMethod(node, "<init>", "<init>", "(Lnet/minecraft/nbt/NBTTagCompound;)V");
        constructor.instructions.insert(list(new VarInsnNode(Opcodes.ALOAD, 1),
                new MethodInsnNode(Opcodes.INVOKESTATIC, VANILLA_SPAWN_EGGS, "migrateStack",
                        "(Lnet/minecraft/nbt/NBTTagCompound;)Lnet/minecraft/nbt/NBTTagCompound;", false),
                new VarInsnNode(Opcodes.ASTORE, 1)));
        return write(node);
    }

    public static byte[] transformSpawnEggItem(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode creative = findMethod(node, "getSubItems", "func_150895_a",
                "(Lnet/minecraft/creativetab/CreativeTabs;Lnet/minecraft/util/NonNullList;)V");
        int listings = 0;
        for (AbstractInsnNode instruction : creative.instructions.toArray()) {
            if (!(instruction instanceof MethodInsnNode)) continue;
            MethodInsnNode call = (MethodInsnNode) instruction;
            if ("net/minecraft/util/NonNullList".equals(call.owner) && "add".equals(call.name)
                    && "(Ljava/lang/Object;)Z".equals(call.desc)) {
                creative.instructions.set(call, new MethodInsnNode(Opcodes.INVOKESTATIC,
                        VANILLA_SPAWN_EGGS, "addCreativeEgg",
                        "(Lnet/minecraft/util/NonNullList;Lnet/minecraft/item/ItemStack;)Z", false));
                listings++;
            }
        }
        require(listings == 1, "Expected one vanilla spawn egg creative listing");
        MethodNode name = findMethod(node, "getItemStackDisplayName", "func_77653_i",
                "(Lnet/minecraft/item/ItemStack;)Ljava/lang/String;");
        for (AbstractInsnNode instruction : name.instructions.toArray()) {
            if (instruction.getOpcode() == Opcodes.ARETURN) {
                name.instructions.insertBefore(instruction, list(new VarInsnNode(Opcodes.ALOAD, 1),
                        new MethodInsnNode(Opcodes.INVOKESTATIC, VANILLA_SPAWN_EGGS, "displayName",
                                "(Ljava/lang/String;Lnet/minecraft/item/ItemStack;)Ljava/lang/String;", false)));
            }
        }
        return write(node);
    }

    public static byte[] transformEntity(byte[] basicClass) {
        ClassNode node = read(basicClass);
        patchActorConstruction(node);
        patchTrialEffectRemoval(node);
        patchEntityPickResult(node);
        patchPowderSnowMovement(node);
        patchGhastlingCollisionOrder(node);
        patchLavaCurrent(node);
        patchEntityDoubleConstant(findMethod(node, "onEntityUpdate", "func_70030_z", "()V"),
                -64.0D, "outOfWorldThreshold");
        MethodNode prepareSpawn = findMethodOptional(node, "preparePlayerToSpawn", "func_70065_x", "()V");
        if (prepareSpawn != null) {
            replace(prepareSpawn, list(
                    new VarInsnNode(Opcodes.ALOAD, 0),
                    new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "prepareEntityToSpawn",
                            "(Lnet/minecraft/entity/Entity;)V", false),
                    new InsnNode(Opcodes.RETURN)));
        }
        LOGGER.info("Patched Entity void threshold and powder-snow movement");
        return write(node);
    }

    public static byte[] transformEntityGameplayOnly(byte[] basicClass) {
        ClassNode node = read(basicClass);
        patchActorConstruction(node);
        patchTrialEffectRemoval(node);
        patchEntityPickResult(node);
        patchPowderSnowMovement(node);
        patchGhastlingCollisionOrder(node);
        patchLavaCurrent(node);
        LOGGER.info("Patched Entity powder-snow movement while external height core owns bounds");
        return write(node);
    }

    private static void patchActorConstruction(ClassNode node) {
        String actors = "xy177/farmersfuturedelight/common/worldgen/FFDStructureActors";
        for (MethodNode method : node.methods) {
            if (!"(Lnet/minecraft/entity/Entity;Z)Z".equals(method.desc) && !"()V".equals(method.desc)) continue;
            for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null;
                    instruction = instruction.getNext()) {
                if (instruction.getOpcode() != Opcodes.INVOKESTATIC) continue;
                MethodInsnNode call = (MethodInsnNode) instruction;
                if ("net/minecraftforge/event/ForgeEventFactory".equals(call.owner) && "canMountEntity".equals(call.name)
                        && "(Lnet/minecraft/entity/Entity;Lnet/minecraft/entity/Entity;Z)Z".equals(call.desc)) {
                    call.owner = actors;
                }
            }
        }
        MethodNode constructor = findMethod(node, "<init>", "<init>", "(Lnet/minecraft/world/World;)V");
        for (AbstractInsnNode instruction = constructor.instructions.getFirst(); instruction != null;
                instruction = instruction.getNext()) {
            if (instruction.getOpcode() != Opcodes.INVOKEVIRTUAL) continue;
            MethodInsnNode call = (MethodInsnNode) instruction;
            if (!node.name.equals(call.owner) || !"()V".equals(call.desc)
                    || !("entityInit".equals(call.name) || "func_70088_a".equals(call.name))) continue;
            constructor.instructions.insertBefore(call, list(new InsnNode(Opcodes.DUP),
                    new MethodInsnNode(Opcodes.INVOKESTATIC, actors,
                            "constructing", "(Lnet/minecraft/entity/Entity;)V", false)));
            return;
        }
        LOGGER.warn("Entity initialization is unavailable for private structure actors");
    }

    public static void patchGhastlingCollisionOrder(ClassNode node) {
        MethodNode move = findMethod(node, "move", "func_70091_d", "(Lnet/minecraft/entity/MoverType;DDD)V");
        VarInsnNode collisions = null;
        JumpInsnNode gateX = null;
        JumpInsnNode gateZ = null;
        MethodInsnNode clipX = null;
        MethodInsnNode clipZ = null;
        boolean clippedY = false;
        String box = "net/minecraft/util/math/AxisAlignedBB";
        for (AbstractInsnNode instruction : move.instructions.toArray()) {
            if (instruction instanceof MethodInsnNode) {
                MethodInsnNode call = (MethodInsnNode) instruction;
                if (!clippedY && "net/minecraft/world/World".equals(call.owner)
                        && ("(Lnet/minecraft/entity/Entity;L" + box + ";)Ljava/util/List;").equals(call.desc)
                        && ("getCollisionBoxes".equals(call.name) || "func_184144_a".equals(call.name))) {
                    AbstractInsnNode store = nextReal(call);
                    if (store instanceof VarInsnNode && store.getOpcode() == Opcodes.ASTORE) {
                        collisions = (VarInsnNode) store;
                    }
                } else if (box.equals(call.owner) && ("(L" + box + ";D)D").equals(call.desc)) {
                    if ("calculateYOffset".equals(call.name) || "func_72323_b".equals(call.name)) {
                        clippedY = true;
                    } else if ("calculateXOffset".equals(call.name) || "func_72316_a".equals(call.name)) {
                        clipX = call;
                    } else if ("calculateZOffset".equals(call.name) || "func_72322_c".equals(call.name)) {
                        clipZ = call;
                        break;
                    }
                }
            } else if (clippedY && instruction.getOpcode() == Opcodes.IFEQ) {
                int axis = zeroMotionLocal(instruction);
                if (axis == 2 && clipX == null) {
                    gateX = (JumpInsnNode) instruction;
                } else if (axis == 6 && clipX != null) {
                    gateZ = (JumpInsnNode) instruction;
                }
            }
        }
        if (collisions == null || gateX == null || gateZ == null || clipZ == null
                || move.instructions.indexOf(gateX.label) <= move.instructions.indexOf(clipX)
                || move.instructions.indexOf(gateX.label) > move.instructions.indexOf(gateZ)
                || move.instructions.indexOf(gateZ.label) <= move.instructions.indexOf(clipZ)) {
            LOGGER.warn("Entity.move uses an unsupported collision layout. Ghastlings will use the installed movement logic.");
            return;
        }
        AbstractInsnNode startX = previousReal(previousReal(previousReal(gateX)));
        int result = move.maxLocals++;
        LabelNode legacy = new LabelNode();
        move.instructions.insertBefore(startX, list(
                new VarInsnNode(Opcodes.ALOAD, 0), new VarInsnNode(Opcodes.ALOAD, collisions.var),
                new VarInsnNode(Opcodes.DLOAD, 2), new VarInsnNode(Opcodes.DLOAD, 6),
                new MethodInsnNode(Opcodes.INVOKESTATIC,
                        "xy177/farmersfuturedelight/common/entity/EntityHappyGhast", "clipGhastlingHorizontalMovement",
                        "(Lnet/minecraft/entity/Entity;Ljava/util/List;DD)[D", false),
                new VarInsnNode(Opcodes.ASTORE, result), new VarInsnNode(Opcodes.ALOAD, result),
                new JumpInsnNode(Opcodes.IFNULL, legacy),
                new VarInsnNode(Opcodes.ALOAD, result), new InsnNode(Opcodes.ICONST_0),
                new InsnNode(Opcodes.DALOAD), new VarInsnNode(Opcodes.DSTORE, 2),
                new VarInsnNode(Opcodes.ALOAD, result), new InsnNode(Opcodes.ICONST_1),
                new InsnNode(Opcodes.DALOAD), new VarInsnNode(Opcodes.DSTORE, 6),
                new JumpInsnNode(Opcodes.GOTO, gateZ.label),
                legacy, new FrameNode(Opcodes.F_SAME, 0, null, 0, null)));
    }

    public static int zeroMotionLocal(AbstractInsnNode jump) {
        AbstractInsnNode compare = previousReal(jump);
        AbstractInsnNode zero = previousReal(compare);
        AbstractInsnNode load = previousReal(zero);
        if (compare != null && (compare.getOpcode() == Opcodes.DCMPL || compare.getOpcode() == Opcodes.DCMPG)
                && zero != null && zero.getOpcode() == Opcodes.DCONST_0
                && load instanceof VarInsnNode && load.getOpcode() == Opcodes.DLOAD) {
            return ((VarInsnNode) load).var;
        }
        return -1;
    }

    public static void patchTrialEffectRemoval(ClassNode node) {
        MethodNode dead = findMethod(node, "setDead", "func_70106_y", "()V");
        dead.instructions.insert(list(new VarInsnNode(Opcodes.ALOAD, 0),
                new MethodInsnNode(Opcodes.INVOKESTATIC,
                        "xy177/farmersfuturedelight/common/potion/FFDTrialEffects", "onRemoval",
                        "(Lnet/minecraft/entity/Entity;)V", false)));
    }

    public static void patchEntityPickResult(ClassNode node) {
        MethodNode method = findMethod(node, "getPickedResult", "getPickedResult",
                "(Lnet/minecraft/util/math/RayTraceResult;)Lnet/minecraft/item/ItemStack;");
        AbstractInsnNode result = method.instructions.getLast();
        while (result.getOpcode() < 0) {
            result = result.getPrevious();
        }
        AbstractInsnNode empty = previousReal(result);
        require(result.getOpcode() == Opcodes.ARETURN && empty instanceof FieldInsnNode
                && empty.getOpcode() == Opcodes.GETSTATIC, "Missing entity pick result fallback");
        FieldInsnNode field = (FieldInsnNode) empty;
        require("net/minecraft/item/ItemStack".equals(field.owner)
                && ("EMPTY".equals(field.name) || "field_190927_a".equals(field.name)),
                "Expected an empty entity pick result");
        method.instructions.insertBefore(empty, list(new VarInsnNode(Opcodes.ALOAD, 0),
                new VarInsnNode(Opcodes.ALOAD, 1), new MethodInsnNode(Opcodes.INVOKESTATIC,
                        VANILLA_SPAWN_EGGS, "pickDragonPart",
                        "(Lnet/minecraft/entity/Entity;Lnet/minecraft/util/math/RayTraceResult;)"
                                + "Lnet/minecraft/item/ItemStack;", false)));
        method.instructions.remove(empty);
    }

    public static void patchLavaCurrent(ClassNode node) {
        MethodNode method = findMethod(node, "onEntityUpdate", "func_70030_z", "()V");
        int patched = 0;
        for (AbstractInsnNode instruction : method.instructions.toArray()) {
            if (!(instruction instanceof MethodInsnNode)) continue;
            MethodInsnNode call = (MethodInsnNode) instruction;
            if (("handleWaterMovement".equals(call.name) || "func_70072_I".equals(call.name))
                    && "()Z".equals(call.desc)) {
                method.instructions.insert(call, list(new VarInsnNode(Opcodes.ALOAD, 0),
                        new MethodInsnNode(Opcodes.INVOKESTATIC, GAMEPLAY_HOOKS, "applyLavaCurrent",
                                "(Lnet/minecraft/entity/Entity;)V", false)));
                patched++;
            }
        }
        require(patched == 1, "Expected one entity lava-current hook, patched " + patched);
    }

    public static void patchPowderSnowMovement(ClassNode node) {
        MethodNode move = findMethod(node, "move", "func_70091_d",
                "(Lnet/minecraft/entity/MoverType;DDD)V");
        int climbingSteps = 0;
        int wadingSteps = 0;
        int groundedStepLocal = -1;
        int sneakingSteps = 0;
        for (AbstractInsnNode instruction : move.instructions.toArray()) {
            if (instruction instanceof MethodInsnNode) {
                MethodInsnNode call = (MethodInsnNode) instruction;
                if (("isInWater".equals(call.name) || "func_70090_H".equals(call.name)) && "()Z".equals(call.desc)
                        && nextReal(call) instanceof JumpInsnNode && nextReal(call).getOpcode() == Opcodes.IFEQ) {
                    LabelNode dry = ((JumpInsnNode) nextReal(call)).label;
                    AbstractInsnNode receiver = nextReal(dry);
                    AbstractInsnNode pos = nextReal(receiver);
                    AbstractInsnNode load = nextReal(pos);
                    if (receiver instanceof VarInsnNode && receiver.getOpcode() == Opcodes.ALOAD
                            && ((VarInsnNode) receiver).var == 0 && pos instanceof VarInsnNode && pos.getOpcode() == Opcodes.ALOAD
                            && load instanceof VarInsnNode && load.getOpcode() == Opcodes.ALOAD
                            && nextReal(load) instanceof MethodInsnNode) {
                        MethodInsnNode footstep = (MethodInsnNode) nextReal(load);
                        if ("playStepSound".equals(footstep.name) || "func_180429_a".equals(footstep.name)) {
                            AbstractInsnNode beforeWater = previousReal(call);
                            if (groundedStepLocal >= 0 && beforeWater instanceof VarInsnNode
                                    && beforeWater.getOpcode() == Opcodes.ALOAD && ((VarInsnNode) beforeWater).var == 0) {
                                move.instructions.insertBefore(beforeWater, list(new VarInsnNode(Opcodes.ALOAD, 0),
                                        new VarInsnNode(Opcodes.ILOAD, groundedStepLocal), new VarInsnNode(Opcodes.DLOAD, 4),
                                        new MethodInsnNode(Opcodes.INVOKESTATIC,
                                                "xy177/farmersfuturedelight/common/vibration/FFDVibrationEvents",
                                                "onSneakingMovementStep", "(Lnet/minecraft/entity/Entity;ZD)V", false)));
                                sneakingSteps++;
                            }
                            move.instructions.insert(call, list(new VarInsnNode(Opcodes.ALOAD, 0),
                                    new VarInsnNode(Opcodes.ALOAD, ((VarInsnNode) load).var),
                                    new MethodInsnNode(Opcodes.INVOKESTATIC,
                                            "xy177/farmersfuturedelight/common/entity/FFDHorseSounds", "useSwimSound",
                                            "(ZLnet/minecraft/entity/Entity;Lnet/minecraft/block/Block;)Z", false)));
                            AbstractInsnNode swimExit = previousReal(dry);
                            AbstractInsnNode sound = previousReal(swimExit);
                            if (swimExit != null && swimExit.getOpcode() == Opcodes.GOTO && sound instanceof MethodInsnNode) {
                                MethodInsnNode play = (MethodInsnNode) sound;
                                if (("playSound".equals(play.name) || "func_184185_a".equals(play.name))
                                        && "(Lnet/minecraft/util/SoundEvent;FF)V".equals(play.desc)) {
                                    move.instructions.insert(sound, list(new VarInsnNode(Opcodes.ALOAD, 0),
                                            new VarInsnNode(Opcodes.ALOAD, ((VarInsnNode) pos).var),
                                            new MethodInsnNode(Opcodes.INVOKESTATIC, TRAILS_RULES, "playMuffledWadingStep",
                                                    "(Lnet/minecraft/entity/Entity;Lnet/minecraft/util/math/BlockPos;)V", false)));
                                    wadingSteps++;
                                }
                            }
                        }
                    }
                }
            }
            if (instruction instanceof FieldInsnNode && instruction.getOpcode() == Opcodes.GETFIELD) {
                FieldInsnNode field = (FieldInsnNode) instruction;
                AbstractInsnNode after = nextReal(field);
                if (node.name.equals(field.owner) && ("stepHeight".equals(field.name) || "field_70138_W".equals(field.name))
                        && "F".equals(field.desc) && after != null && after.getOpcode() == Opcodes.FCONST_0) {
                    AbstractInsnNode store = previousReal(previousReal(field));
                    if (store instanceof VarInsnNode && store.getOpcode() == Opcodes.ISTORE) {
                        groundedStepLocal = ((VarInsnNode) store).var;
                    }
                }
            }
            if (instruction instanceof FieldInsnNode && instruction.getOpcode() == Opcodes.GETSTATIC) {
                FieldInsnNode field = (FieldInsnNode) instruction;
                if ("net/minecraft/init/Blocks".equals(field.owner)
                        && ("LADDER".equals(field.name) || "field_150468_ap".equals(field.name))) {
                    AbstractInsnNode branch = nextReal(field);
                    require(branch instanceof JumpInsnNode && branch.getOpcode() == Opcodes.IF_ACMPEQ,
                            "Unexpected climb step comparison");
                    move.instructions.insert(field, list(new VarInsnNode(Opcodes.ALOAD, 0),
                            new MethodInsnNode(Opcodes.INVOKESTATIC, GAMEPLAY_HOOKS, "isClimbableStep",
                                    "(Lnet/minecraft/block/Block;Lnet/minecraft/block/Block;"
                                            + "Lnet/minecraft/entity/Entity;)Z", false)));
                    ((JumpInsnNode) branch).setOpcode(Opcodes.IFNE);
                    climbingSteps++;
                }
            }
        }
        require(climbingSteps == 1, "Expected one climb step comparison, patched " + climbingSteps);
        if (wadingSteps != 1) LOGGER.warn("Expected one wading footstep hook, patched {}", wadingSteps);
        if (sneakingSteps != 1) LOGGER.warn("Expected one sneaking footstep hook, patched {}", sneakingSteps);
        MethodNode step = findMethod(node, "playStepSound", "func_180429_a",
                "(Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/Block;)V");
        LabelNode unlayered = new LabelNode();
        step.instructions.insert(list(new VarInsnNode(Opcodes.ALOAD, 0), new VarInsnNode(Opcodes.ALOAD, 1),
                new MethodInsnNode(Opcodes.INVOKESTATIC, "xy177/farmersfuturedelight/common/vibration/FFDVibrationEvents",
                        "onStep", "(Lnet/minecraft/entity/Entity;Lnet/minecraft/util/math/BlockPos;)V", false),
                new VarInsnNode(Opcodes.ALOAD, 0), new VarInsnNode(Opcodes.ALOAD, 1),
                new MethodInsnNode(Opcodes.INVOKESTATIC, TRAILS_RULES, "playLayeredStep",
                        "(Lnet/minecraft/entity/Entity;Lnet/minecraft/util/math/BlockPos;)Z", false),
                new JumpInsnNode(Opcodes.IFEQ, unlayered), new InsnNode(Opcodes.RETURN),
                unlayered, new FrameNode(Opcodes.F_SAME, 0, null, 0, null)));
        for (AbstractInsnNode instruction : step.instructions.toArray()) {
            if (instruction instanceof MethodInsnNode) {
                MethodInsnNode call = (MethodInsnNode) instruction;
                if ("getStepSound".equals(call.name) || "func_185844_d".equals(call.name)) {
                    step.instructions.insert(call, list(new VarInsnNode(Opcodes.ALOAD, 2),
                            new MethodInsnNode(Opcodes.INVOKESTATIC, GAMEPLAY_HOOKS, "climbingStepSound",
                                    "(Lnet/minecraft/util/SoundEvent;Lnet/minecraft/block/Block;)"
                                            + "Lnet/minecraft/util/SoundEvent;", false)));
                }
            }
        }
        int berryMultiplier = Math.max(move.maxLocals, 8);
        move.maxLocals = berryMultiplier + 2;
        int berryMovement = 0;
        for (AbstractInsnNode instruction : move.instructions.toArray()) {
            if (!(instruction instanceof FieldInsnNode)) {
                continue;
            }
            FieldInsnNode field = (FieldInsnNode) instruction;
            if (field.getOpcode() != Opcodes.GETFIELD
                    || !("isInWeb".equals(field.name) || "field_70134_J".equals(field.name))) {
                continue;
            }
            AbstractInsnNode webBranch = nextReal(field);
            if (webBranch instanceof JumpInsnNode) {
                LabelNode webEnd = ((JumpInsnNode) webBranch).label;
                for (AbstractInsnNode webInstruction = webBranch.getNext(); webInstruction != webEnd; webInstruction = webInstruction.getNext()) {
                    if (!(webInstruction instanceof LdcInsnNode)) continue;
                    Object value = ((LdcInsnNode) webInstruction).cst;
                    if (Double.valueOf(0.25D).equals(value) || Double.valueOf(0.05000000074505806D).equals(value)) {
                        move.instructions.insert(webInstruction, list(new VarInsnNode(Opcodes.ALOAD, 0),
                                new MethodInsnNode(Opcodes.INVOKESTATIC,
                                        "xy177/farmersfuturedelight/common/potion/FFDTrialEffects", "webMultiplier",
                                        "(DLnet/minecraft/entity/Entity;)D", false)));
                    }
                }
            }
            move.instructions.insertBefore(previousReal(field), list(
                    new VarInsnNode(Opcodes.ALOAD, 0),
                    new VarInsnNode(Opcodes.ALOAD, 1),
                    new MethodInsnNode(Opcodes.INVOKESTATIC, GAMEPLAY_HOOKS,
                            "consumeSweetBerrySlowdown",
                            "(Lnet/minecraft/entity/Entity;Lnet/minecraft/entity/MoverType;)D", false),
                    new VarInsnNode(Opcodes.DSTORE, berryMultiplier),
                    new VarInsnNode(Opcodes.DLOAD, 2),
                    new VarInsnNode(Opcodes.DLOAD, berryMultiplier),
                    new InsnNode(Opcodes.DMUL),
                    new VarInsnNode(Opcodes.DSTORE, 2),
                    new VarInsnNode(Opcodes.DLOAD, 4),
                    new VarInsnNode(Opcodes.DLOAD, berryMultiplier),
                    new MethodInsnNode(Opcodes.INVOKESTATIC, GAMEPLAY_HOOKS,
                            "sweetBerryVerticalMultiplier", "(D)D", false),
                    new InsnNode(Opcodes.DMUL),
                    new VarInsnNode(Opcodes.DSTORE, 4),
                    new VarInsnNode(Opcodes.DLOAD, 6),
                    new VarInsnNode(Opcodes.DLOAD, berryMultiplier),
                    new InsnNode(Opcodes.DMUL),
                    new VarInsnNode(Opcodes.DSTORE, 6)));
            berryMovement++;
        }
        require(berryMovement == 1, "Expected one berry movement entry, patched " + berryMovement);
        int multiplierLocal = Math.max(move.maxLocals, 8);
        move.maxLocals = multiplierLocal + 2;
        move.instructions.insertBefore(move.instructions.getFirst(), list(
                new VarInsnNode(Opcodes.ALOAD, 0),
                new VarInsnNode(Opcodes.ALOAD, 1),
                new MethodInsnNode(Opcodes.INVOKESTATIC, GAMEPLAY_HOOKS,
                        "powderSnowHorizontalMovementMultiplier",
                        "(Lnet/minecraft/entity/Entity;Lnet/minecraft/entity/MoverType;)D", false),
                new VarInsnNode(Opcodes.DSTORE, multiplierLocal),
                new VarInsnNode(Opcodes.DLOAD, 2),
                new VarInsnNode(Opcodes.DLOAD, multiplierLocal),
                new InsnNode(Opcodes.DMUL),
                new VarInsnNode(Opcodes.DSTORE, 2),
                new VarInsnNode(Opcodes.DLOAD, 4),
                new LdcInsnNode(6.0D),
                new LdcInsnNode(5.0D),
                new VarInsnNode(Opcodes.DLOAD, multiplierLocal),
                new InsnNode(Opcodes.DMUL),
                new InsnNode(Opcodes.DSUB),
                new InsnNode(Opcodes.DMUL),
                new VarInsnNode(Opcodes.DSTORE, 4),
                new VarInsnNode(Opcodes.DLOAD, 6),
                new VarInsnNode(Opcodes.DLOAD, multiplierLocal),
                new InsnNode(Opcodes.DMUL),
                new VarInsnNode(Opcodes.DSTORE, 6),
                new VarInsnNode(Opcodes.ALOAD, 0),
                new VarInsnNode(Opcodes.DLOAD, multiplierLocal),
                new MethodInsnNode(Opcodes.INVOKESTATIC, GAMEPLAY_HOOKS,
                        "finishPowderSnowMovement",
                        "(Lnet/minecraft/entity/Entity;D)V", false)));
    }

    public static byte[] transformMinecart(byte[] basicClass) {
        ClassNode node = read(basicClass);
        patchEntityDoubleConstant(findMethod(node, "onUpdate", "func_70071_h_", "()V"),
                -64.0D, "outOfWorldThreshold");
        LOGGER.info("Patched minecart void threshold");
        return write(node);
    }

    public static byte[] transformRealisticPhysicsChunk(byte[] basicClass) {
        ClassNode node = read(basicClass);
        String chunkField = findField(node, "Lnet/minecraft/world/chunk/Chunk;");
        MethodNode getSection = findMethod(node, "getSection", "getSection",
                "(I)Lxbigellx/realisticphysics/internal/level/chunk/RPChunkSectionAccessor;");
        getSection.instructions.insert(list(
                new VarInsnNode(Opcodes.ALOAD, 0),
                new FieldInsnNode(Opcodes.GETFIELD, node.name, chunkField,
                        "Lnet/minecraft/world/chunk/Chunk;"),
                new VarInsnNode(Opcodes.ILOAD, 1),
                new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS,
                        "realisticPhysicsStorageIndex",
                        "(Lnet/minecraft/world/chunk/Chunk;I)I", false),
                new VarInsnNode(Opcodes.ISTORE, 1)));
        MethodNode fromSection = findMethod(node, "getSectionIndexFromSectionY",
                "getSectionIndexFromSectionY", "(I)I");
        replace(fromSection, list(
                new VarInsnNode(Opcodes.ALOAD, 0),
                new FieldInsnNode(Opcodes.GETFIELD, node.name, chunkField,
                        "Lnet/minecraft/world/chunk/Chunk;"),
                new VarInsnNode(Opcodes.ILOAD, 1),
                new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "realisticPhysicsSectionIndex",
                        "(Lnet/minecraft/world/chunk/Chunk;I)I", false),
                new InsnNode(Opcodes.IRETURN)));
        MethodNode toSection = findMethod(node, "getSectionYFromSectionIndex",
                "getSectionYFromSectionIndex", "(I)I");
        replace(toSection, list(
                new VarInsnNode(Opcodes.ALOAD, 0),
                new FieldInsnNode(Opcodes.GETFIELD, node.name, chunkField,
                        "Lnet/minecraft/world/chunk/Chunk;"),
                new VarInsnNode(Opcodes.ILOAD, 1),
                new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "realisticPhysicsSectionY",
                        "(Lnet/minecraft/world/chunk/Chunk;I)I", false),
                new InsnNode(Opcodes.IRETURN)));
        replace(findMethod(node, "getMinSection", "getMinSection", "()I"), list(
                new VarInsnNode(Opcodes.ALOAD, 0),
                new FieldInsnNode(Opcodes.GETFIELD, node.name, chunkField,
                        "Lnet/minecraft/world/chunk/Chunk;"),
                new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS,
                        "realisticPhysicsMinSection",
                        "(Lnet/minecraft/world/chunk/Chunk;)I", false),
                new InsnNode(Opcodes.IRETURN)));
        replace(findMethod(node, "getMaxSection", "getMaxSection", "()I"), list(
                new VarInsnNode(Opcodes.ALOAD, 0),
                new FieldInsnNode(Opcodes.GETFIELD, node.name, chunkField,
                        "Lnet/minecraft/world/chunk/Chunk;"),
                new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS,
                        "realisticPhysicsMaxSection",
                        "(Lnet/minecraft/world/chunk/Chunk;)I", false),
                new InsnNode(Opcodes.IRETURN)));
        LOGGER.info("Patched Realistic Physics section coordinate mapping");
        return write(node);
    }

    public static byte[] transformRealisticPhysicsLevel(byte[] basicClass) {
        ClassNode node = read(basicClass);
        String worldField = findField(node, "Lnet/minecraft/world/World;");
        replace(findMethod(node, "getMinSection", "getMinSection", "()I"), list(
                new VarInsnNode(Opcodes.ALOAD, 0),
                new FieldInsnNode(Opcodes.GETFIELD, node.name, worldField,
                        "Lnet/minecraft/world/World;"),
                new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS,
                        "realisticPhysicsMinSection", "(Lnet/minecraft/world/World;)I", false),
                new InsnNode(Opcodes.IRETURN)));
        replace(findMethod(node, "getMaxSection", "getMaxSection", "()I"), list(
                new VarInsnNode(Opcodes.ALOAD, 0),
                new FieldInsnNode(Opcodes.GETFIELD, node.name, worldField,
                        "Lnet/minecraft/world/World;"),
                new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS,
                        "realisticPhysicsMaxSection", "(Lnet/minecraft/world/World;)I", false),
                new InsnNode(Opcodes.IRETURN)));
        MethodNode constructor = findMethod(node, "<init>", "<init>",
                "(Lnet/minecraft/world/World;"
                        + "Lxbigellx/realisticphysics/internal/level/chunk/RPChunkContainer;"
                        + "Lxbigellx/realisticphysics/internal/level/RPLevelPhysics;)V");
        int patched = 0;
        for (AbstractInsnNode instruction = constructor.instructions.getFirst(); instruction != null;
                instruction = instruction.getNext()) {
            if (!(instruction instanceof MethodInsnNode)) {
                continue;
            }
            MethodInsnNode height = (MethodInsnNode) instruction;
            if (height.getOpcode() != Opcodes.INVOKEVIRTUAL
                    || !"net/minecraft/world/World".equals(height.owner)
                    || !"()I".equals(height.desc)
                    || !("func_72940_L".equals(height.name) || "getHeight".equals(height.name))) {
                continue;
            }
            AbstractInsnNode loadWorldField = previousReal(height);
            AbstractInsnNode loadSelf = previousReal(loadWorldField);
            AbstractInsnNode one = nextReal(height);
            AbstractInsnNode subtract = nextReal(one);
            AbstractInsnNode min = previousReal(loadSelf);
            if (!(loadWorldField instanceof FieldInsnNode)
                    || loadWorldField.getOpcode() != Opcodes.GETFIELD
                    || !worldField.equals(((FieldInsnNode) loadWorldField).name)
                    || !(loadSelf instanceof VarInsnNode) || loadSelf.getOpcode() != Opcodes.ALOAD
                    || ((VarInsnNode) loadSelf).var != 0
                    || min == null || min.getOpcode() != Opcodes.ICONST_0
                    || one == null || one.getOpcode() != Opcodes.ICONST_1
                    || subtract == null || subtract.getOpcode() != Opcodes.ISUB) {
                continue;
            }
            constructor.instructions.insertBefore(min, list(
                    new VarInsnNode(Opcodes.ALOAD, 0),
                    new FieldInsnNode(Opcodes.GETFIELD, node.name, worldField,
                            "Lnet/minecraft/world/World;"),
                    new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS,
                            "realisticPhysicsMinY", "(Lnet/minecraft/world/World;)I", false)));
            constructor.instructions.remove(min);
            AbstractInsnNode after = subtract.getNext();
            constructor.instructions.insertBefore(loadSelf, list(
                    new VarInsnNode(Opcodes.ALOAD, 0),
                    new FieldInsnNode(Opcodes.GETFIELD, node.name, worldField,
                            "Lnet/minecraft/world/World;"),
                    new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS,
                            "realisticPhysicsMaxY", "(Lnet/minecraft/world/World;)I", false)));
            for (AbstractInsnNode remove = loadSelf; remove != after;) {
                AbstractInsnNode next = remove.getNext();
                constructor.instructions.remove(remove);
                remove = next;
            }
            patched++;
            break;
        }
        require(patched == 1, "Expected one Realistic Physics dimension height mapping, patched "
                + patched);
        LOGGER.info("Patched Realistic Physics level and dimension height mapping");
        return write(node);
    }

    public static byte[] transformRealisticPhysicsQueue(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode method = findMethod(node, "poll", "poll",
                "(Lnet/minecraft/entity/player/EntityPlayer;Z)Ljava/lang/Object;");
        AbstractInsnNode start = method.instructions.getFirst();
        AbstractInsnNode end = null;
        for (AbstractInsnNode instruction = start; instruction != null;
                instruction = instruction.getNext()) {
            if (instruction instanceof VarInsnNode && instruction.getOpcode() == Opcodes.ISTORE
                    && ((VarInsnNode) instruction).var == 3) {
                end = instruction;
                break;
            }
        }
        require(end != null, "Missing Realistic Physics player section local");
        AbstractInsnNode after = end.getNext();
        InsnList replacement = list(
                new VarInsnNode(Opcodes.ALOAD, 1),
                new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS,
                        "realisticPhysicsPlayerSectionIndex",
                        "(Lnet/minecraft/entity/player/EntityPlayer;)I", false),
                new VarInsnNode(Opcodes.ISTORE, 3));
        method.instructions.insertBefore(start, replacement);
        for (AbstractInsnNode instruction = start; instruction != after;) {
            AbstractInsnNode next = instruction.getNext();
            method.instructions.remove(instruction);
            instruction = next;
        }
        LOGGER.info("Patched Realistic Physics player queue priority mapping");
        return write(node);
    }

    public static byte[] transformRealisticPhysicsTask(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode method = findMethod(node, "chunkSection", "chunkSection", "()I");
        String levelOwner = "xbigellx/rbp/internal/physics/task/PhysicsTaskBase";
        replace(method, list(
                new VarInsnNode(Opcodes.ALOAD, 0),
                new FieldInsnNode(Opcodes.GETFIELD, levelOwner, "level",
                        "Lxbigellx/rbp/internal/level/RBPLevel;"),
                new VarInsnNode(Opcodes.ALOAD, 0),
                new FieldInsnNode(Opcodes.GETFIELD, node.name, "pos",
                        "Lnet/minecraft/util/math/BlockPos;"),
                new MethodInsnNode(Opcodes.INVOKEVIRTUAL, "xbigellx/rbp/internal/level/RBPLevel",
                        "getChunk", "(Lnet/minecraft/util/math/BlockPos;)"
                                + "Lxbigellx/realisticphysics/internal/level/chunk/RPChunkAccessor;",
                        false),
                new VarInsnNode(Opcodes.ALOAD, 0),
                new FieldInsnNode(Opcodes.GETFIELD, node.name, "pos",
                        "Lnet/minecraft/util/math/BlockPos;"),
                new MethodInsnNode(Opcodes.INVOKEINTERFACE,
                        "xbigellx/realisticphysics/internal/level/chunk/RPChunkAccessor",
                        "getSectionIndex", "(Lnet/minecraft/util/math/BlockPos;)I", true),
                new InsnNode(Opcodes.IRETURN)));
        LOGGER.info("Patched Realistic Block Physics task section mapping");
        return write(node);
    }

    public static byte[] transformRealisticPhysicsScheduler(byte[] basicClass) {
        ClassNode node = read(basicClass);
        int patched = 0;
        for (MethodNode method : node.methods) {
            for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null;
                    instruction = instruction.getNext()) {
            if (!(instruction instanceof MethodInsnNode)) {
                continue;
            }
            MethodInsnNode yCall = (MethodInsnNode) instruction;
            if (!"net/minecraft/util/math/BlockPos".equals(yCall.owner)
                    || !"()I".equals(yCall.desc)
                    || !("func_177956_o".equals(yCall.name) || "getY".equals(yCall.name))) {
                continue;
            }
            AbstractInsnNode shift = nextReal(yCall);
            AbstractInsnNode yStore = shift == null ? null : nextReal(shift);
            if (shift == null || shift.getOpcode() != Opcodes.ICONST_4
                    || yStore == null || yStore.getOpcode() != Opcodes.ISHR) {
                continue;
            }
            yStore = nextReal(yStore);
            if (!(yStore instanceof VarInsnNode) || yStore.getOpcode() != Opcodes.ISTORE) {
                continue;
            }
            AbstractInsnNode sectionYLoad = nextReal(yStore);
            AbstractInsnNode loadLevel = nextReal(sectionYLoad);
            AbstractInsnNode levelField = nextReal(loadLevel);
            AbstractInsnNode minCall = nextReal(levelField);
            AbstractInsnNode subtract = nextReal(minCall);
            AbstractInsnNode sectionStore = nextReal(subtract);
            if (!(sectionYLoad instanceof VarInsnNode) || sectionYLoad.getOpcode() != Opcodes.ILOAD
                    || ((VarInsnNode) sectionYLoad).var != ((VarInsnNode) yStore).var
                    || !(loadLevel instanceof VarInsnNode) || loadLevel.getOpcode() != Opcodes.ALOAD
                    || ((VarInsnNode) loadLevel).var != 0
                    || !(levelField instanceof FieldInsnNode)
                    || levelField.getOpcode() != Opcodes.GETFIELD
                    || !"level".equals(((FieldInsnNode) levelField).name)
                    || !(minCall instanceof MethodInsnNode)
                    || minCall.getOpcode() != Opcodes.INVOKEVIRTUAL
                    || !"getMinSection".equals(((MethodInsnNode) minCall).name)
                    || !"()I".equals(((MethodInsnNode) minCall).desc)
                    || subtract.getOpcode() != Opcodes.ISUB
                    || !(sectionStore instanceof VarInsnNode)
                    || sectionStore.getOpcode() != Opcodes.ISTORE) {
                continue;
            }
            AbstractInsnNode blockContextNode = previousReal(previousReal(yCall));
            MethodInsnNode blockContextCall = blockContextNode instanceof MethodInsnNode
                    ? (MethodInsnNode) blockContextNode : null;
            if (blockContextCall == null || blockContextCall.getOpcode() != Opcodes.INVOKESTATIC
                    || !blockContextCall.name.startsWith("access$000")) {
                continue;
            }
            AbstractInsnNode start = previousReal(blockContextCall);
            if (!(start instanceof VarInsnNode) || start.getOpcode() != Opcodes.ALOAD
                    || ((VarInsnNode) start).var != 16) {
                continue;
            }
            AbstractInsnNode after = sectionStore.getNext();
            InsnList replacement = list(
                    new VarInsnNode(Opcodes.ALOAD, 16),
                    new MethodInsnNode(Opcodes.INVOKESTATIC, blockContextCall.owner,
                            blockContextCall.name, blockContextCall.desc, false),
                    new MethodInsnNode(Opcodes.INVOKEVIRTUAL,
                            "xbigellx/realisticphysics/internal/level/block/RPBlockContext",
                            "pos", "()Lnet/minecraft/util/math/BlockPos;", false),
                    new MethodInsnNode(Opcodes.INVOKEVIRTUAL, "net/minecraft/util/math/BlockPos",
                            "func_177956_o", "()I", false),
                    new InsnNode(Opcodes.ICONST_4),
                    new InsnNode(Opcodes.ISHR),
                    new VarInsnNode(Opcodes.ISTORE, ((VarInsnNode) yStore).var),
                    new VarInsnNode(Opcodes.ALOAD, 0),
                    new FieldInsnNode(Opcodes.GETFIELD, node.name, "level",
                            "Lxbigellx/rbp/internal/level/RBPLevel;"),
                    new VarInsnNode(Opcodes.ALOAD, 16),
                    new MethodInsnNode(Opcodes.INVOKESTATIC, blockContextCall.owner,
                            blockContextCall.name, blockContextCall.desc, false),
                    new MethodInsnNode(Opcodes.INVOKEVIRTUAL,
                            "xbigellx/realisticphysics/internal/level/block/RPBlockContext",
                            "pos", "()Lnet/minecraft/util/math/BlockPos;", false),
                    new MethodInsnNode(Opcodes.INVOKEVIRTUAL,
                            "xbigellx/rbp/internal/level/RBPLevel", "getChunk",
                            "(Lnet/minecraft/util/math/BlockPos;)"
                                    + "Lxbigellx/realisticphysics/internal/level/chunk/RPChunkAccessor;",
                            false),
                    new VarInsnNode(Opcodes.ALOAD, 16),
                    new MethodInsnNode(Opcodes.INVOKESTATIC, blockContextCall.owner,
                            blockContextCall.name, blockContextCall.desc, false),
                    new MethodInsnNode(Opcodes.INVOKEVIRTUAL,
                            "xbigellx/realisticphysics/internal/level/block/RPBlockContext",
                            "pos", "()Lnet/minecraft/util/math/BlockPos;", false),
                    new MethodInsnNode(Opcodes.INVOKEINTERFACE,
                            "xbigellx/realisticphysics/internal/level/chunk/RPChunkAccessor",
                            "getSectionIndex", "(Lnet/minecraft/util/math/BlockPos;)I", true),
                    new VarInsnNode(Opcodes.ISTORE, ((VarInsnNode) sectionStore).var));
            method.instructions.insertBefore(start, replacement);
            for (AbstractInsnNode remove = start; remove != after;) {
                AbstractInsnNode next = remove.getNext();
                method.instructions.remove(remove);
                remove = next;
            }
            patched++;
            break;
        }
            if (patched > 0) {
                break;
            }
        }
        require(patched == 1, "Expected one Realistic Block Physics retry section mapping, patched "
                + patched);
        LOGGER.info("Patched Realistic Block Physics retry section mapping");
        return write(node);
    }

    public static byte[] transformFallingBlock(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode method = findMethod(node, "onUpdate", "func_70071_h_", "()V");
        int patchedMin = 0;
        int patchedMax = 0;
        ObjectArrayList<MethodInsnNode> yCalls = new ObjectArrayList<>();
        for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null;
                instruction = instruction.getNext()) {
            if (instruction instanceof MethodInsnNode
                    && "net/minecraft/util/math/BlockPos".equals(((MethodInsnNode) instruction).owner)
                    && "()I".equals(((MethodInsnNode) instruction).desc)) {
                yCalls.add((MethodInsnNode) instruction);
            }
        }
        Object[] yCallArray = yCalls.elements();
        int yCallCount = yCalls.size();
        for (int yCallIndex = 0; yCallIndex < yCallCount; yCallIndex++) {
            MethodInsnNode yCall = (MethodInsnNode) yCallArray[yCallIndex];
            AbstractInsnNode constant = nextReal(yCall);
            if (constant != null && constant.getOpcode() == Opcodes.ICONST_1) {
                method.instructions.insertBefore(constant, list(
                        new VarInsnNode(Opcodes.ALOAD, 0),
                        new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "fallingBlockMinY",
                                "(Lnet/minecraft/entity/Entity;)I", false)));
                method.instructions.remove(constant);
                patchedMin++;
            } else if (constant instanceof IntInsnNode && constant.getOpcode() == Opcodes.SIPUSH
                    && ((IntInsnNode) constant).operand == 256) {
                method.instructions.insertBefore(constant, list(
                        new VarInsnNode(Opcodes.ALOAD, 0),
                        new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "fallingBlockMaxY",
                                "(Lnet/minecraft/entity/Entity;)I", false)));
                method.instructions.remove(constant);
                patchedMax++;
            }
        }
        require(patchedMin == 1 && patchedMax == 1,
                "Expected falling-block min/max bounds, patched " + patchedMin + "/" + patchedMax);
        LOGGER.info("Patched falling-block vertical lifetime bounds");
        return write(node);
    }

    public static byte[] transformPlayerMP(byte[] basicClass) {
        ClassNode node = read(basicClass);
        int patched = 0;
        for (MethodNode method : node.methods) {
            if ("<init>".equals(method.name)) {
                patched += patchLoadedEntityDoubleConstant(method, 255.0D, "playerSpawnCeiling");
            }
        }
        require(patched == 1, "Expected one player spawn ceiling, patched " + patched);
        LOGGER.info("Patched player spawn collision ceiling");
        return write(node);
    }

    public static byte[] transformPlayerList(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode recreate = findMethod(node, "recreatePlayerEntity", "func_72368_a",
                "(Lnet/minecraft/entity/player/EntityPlayerMP;IZ)Lnet/minecraft/entity/player/EntityPlayerMP;");
        int patched = patchLoadedEntityDoubleConstant(recreate, 256.0D, "playerTransferCeiling");
        patchAnchorRespawn(recreate);
        for (MethodNode method : node.methods) {
            if ("moveToWorld".equals(method.name)
                    && "(Lnet/minecraft/entity/player/EntityPlayerMP;IZLorg/bukkit/Location;Z)"
                            .concat("Lnet/minecraft/entity/player/EntityPlayerMP;").equals(method.desc)) {
                patched += patchLoadedEntityDoubleConstant(method, 256.0D, "playerTransferCeiling");
            }
        }
        require(patched == 1 || patched == 2,
                "Expected one or two player transfer ceilings, patched " + patched);
        LOGGER.info("Patched player transfer collision ceiling");
        return write(node);
    }

    public static void patchAnchorRespawn(MethodNode method) {
        String bedHooks = Type.getInternalName(FFDBedHooks.class);
        for (AbstractInsnNode instruction : method.instructions.toArray()) {
            if (!(instruction instanceof MethodInsnNode)) continue;
            MethodInsnNode call = (MethodInsnNode) instruction;
            if ("getBedLocation".equals(call.name) && "(I)Lnet/minecraft/util/math/BlockPos;".equals(call.desc)) {
                InsnList select = new InsnList();
                select.add(new InsnNode(Opcodes.SWAP));
                select.add(new InsnNode(Opcodes.DUP_X1));
                select.add(new InsnNode(Opcodes.SWAP));
                select.add(new MethodInsnNode(Opcodes.INVOKESTATIC, bedHooks, "anchorRespawnDimension",
                        "(Lnet/minecraft/entity/player/EntityPlayerMP;I)I", false));
                select.add(new InsnNode(Opcodes.DUP));
                select.add(new VarInsnNode(Opcodes.ISTORE, 2));
                method.instructions.insertBefore(call, select);
                method.instructions.set(call, new MethodInsnNode(Opcodes.INVOKESTATIC, bedHooks, "respawnPosition",
                        "(Lnet/minecraft/entity/player/EntityPlayerMP;I)Lnet/minecraft/util/math/BlockPos;", false));
            } else if (("getBedSpawnLocation".equals(call.name) || "func_180467_0".equals(call.name)
                    || "func_180467_a".equals(call.name))
                    && "(Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;Z)Lnet/minecraft/util/math/BlockPos;".equals(call.desc)) {
                InsnList context = new InsnList();
                context.add(new VarInsnNode(Opcodes.ALOAD, 1));
                context.add(new VarInsnNode(Opcodes.ILOAD, 3));
                method.instructions.insertBefore(call, context);
                method.instructions.set(call, new MethodInsnNode(Opcodes.INVOKESTATIC, bedHooks, "findRespawn",
                        "(Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;ZLnet/minecraft/entity/player/EntityPlayerMP;Z)Lnet/minecraft/util/math/BlockPos;", false));
            } else if (("setLocationAndAngles".equals(call.name) || "func_70012_b".equals(call.name))
                    && "(DDDFF)V".equals(call.desc)) {
                method.instructions.insertBefore(call, new VarInsnNode(Opcodes.ALOAD, 1));
                method.instructions.set(call, new MethodInsnNode(Opcodes.INVOKESTATIC, bedHooks, "placeRespawn",
                        "(Lnet/minecraft/entity/player/EntityPlayerMP;DDDFFLnet/minecraft/entity/player/EntityPlayerMP;)V", false));
            }
        }
    }

    public static byte[] transformCompassBaseItem(byte[] basicClass) {
        ClassNode node = read(basicClass);
        FFDNetherUpdateTransformer.item(node);
        MethodNode lookup = findMethod(node, "getByNameOrId", "func_111206_d",
                "(Ljava/lang/String;)Lnet/minecraft/item/Item;");
        InsnList normalizeId = new InsnList();
        normalizeId.add(new VarInsnNode(Opcodes.ALOAD, 0));
        normalizeId.add(new MethodInsnNode(Opcodes.INVOKESTATIC,
                "xy177/farmersfuturedelight/common/registry/FFDLegacySmoothStoneSlabMigration",
                "normalizeItemId", "(Ljava/lang/String;)Ljava/lang/String;", false));
        normalizeId.add(new MethodInsnNode(Opcodes.INVOKESTATIC,
                "xy177/farmersfuturedelight/common/registry/FFDLegacyRoseGoldMigration",
                "normalizeItemId", "(Ljava/lang/String;)Ljava/lang/String;", false));
        normalizeId.add(new VarInsnNode(Opcodes.ASTORE, 0));
        lookup.instructions.insert(normalizeId);
        String hooks = Type.getInternalName(FFDLodestoneCompass.class);
        MethodNode name = findMethod(node, "getUnlocalizedName", "func_77667_c",
                "(Lnet/minecraft/item/ItemStack;)Ljava/lang/String;");
        MethodNode foil = findMethodOptional(node, "hasEffect", "func_77636_d", "(Lnet/minecraft/item/ItemStack;)Z");
        for (AbstractInsnNode instruction : name.instructions.toArray()) {
            if (instruction.getOpcode() != Opcodes.ARETURN) continue;
            InsnList hook = new InsnList();
            hook.add(new VarInsnNode(Opcodes.ALOAD, 1));
            hook.add(new MethodInsnNode(Opcodes.INVOKESTATIC, hooks, "name",
                    "(Ljava/lang/String;Lnet/minecraft/item/ItemStack;)Ljava/lang/String;", false));
            name.instructions.insertBefore(instruction, hook);
        }
        if (foil != null) for (AbstractInsnNode instruction : foil.instructions.toArray()) {
            if (instruction.getOpcode() != Opcodes.IRETURN) continue;
            InsnList hook = new InsnList();
            hook.add(new VarInsnNode(Opcodes.ALOAD, 1));
            hook.add(new MethodInsnNode(Opcodes.INVOKESTATIC, hooks, "foil", "(ZLnet/minecraft/item/ItemStack;)Z", false));
            foil.instructions.insertBefore(instruction, hook);
        }
        MethodNode update = findMethod(node, "onUpdate", "func_77663_a",
                "(Lnet/minecraft/item/ItemStack;Lnet/minecraft/world/World;Lnet/minecraft/entity/Entity;IZ)V");
        InsnList hook = new InsnList();
        hook.add(new VarInsnNode(Opcodes.ALOAD, 1));
        hook.add(new VarInsnNode(Opcodes.ALOAD, 2));
        hook.add(new VarInsnNode(Opcodes.ALOAD, 3));
        hook.add(new MethodInsnNode(Opcodes.INVOKESTATIC, hooks, "tick",
                "(Lnet/minecraft/item/ItemStack;Lnet/minecraft/world/World;Lnet/minecraft/entity/Entity;)V", false));
        update.instructions.insert(hook);
        return write(node);
    }

    public static byte[] transformTeleporter(byte[] basicClass) {
        ClassNode node = read(basicClass);
        String worldField = findField(node, "Lnet/minecraft/world/WorldServer;");
        MethodNode placeExisting = findMethodOptional(node, "findPortal", "findPortal",
                "(DDDI)Lnet/minecraft/util/math/BlockPos;");
        if (placeExisting == null) {
            placeExisting = findMethod(node, "placeInExistingPortal", "func_180620_b",
                    "(Lnet/minecraft/entity/Entity;F)Z");
        }
        patchBlockPosLowerBound(placeExisting, node.name, worldField);

        MethodNode makePortal = findMethodOptional(node, "createPortal", "createPortal", "(DDDI)Z");
        if (makePortal == null) {
            makePortal = findMethod(node, "makePortal", "func_85188_a",
                    "(Lnet/minecraft/entity/Entity;)Z");
        }
        patchPortalVerticalSearch(makePortal, node.name, worldField);
        int existingHeightCalls = patchPortalSearchHeight(placeExisting);
        int newPortalHeightCalls = patchPortalSearchHeight(makePortal);
        require(existingHeightCalls == 1 && newPortalHeightCalls == 3,
                "Unexpected portal height calls: existing=" + existingHeightCalls
                        + ", new=" + newPortalHeightCalls);
        LOGGER.info("Patched portal search for extended lower and dimension-specific upper height");
        return write(node);
    }

    public static int patchPortalSearchHeight(MethodNode method) {
        int patched = 0;
        for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null;) {
            AbstractInsnNode next = instruction.getNext();
            if (instruction instanceof MethodInsnNode) {
                MethodInsnNode call = (MethodInsnNode) instruction;
                if (("getActualHeight".equals(call.name) || "func_72940_L".equals(call.name))
                        && "()I".equals(call.desc)) {
                    method.instructions.set(call, new MethodInsnNode(Opcodes.INVOKESTATIC,
                            HOOKS, "portalSearchHeight", "(Lnet/minecraft/world/World;)I", false));
                    patched++;
                }
            }
            instruction = next;
        }
        return patched;
    }

    public static void patchEntityDoubleConstant(MethodNode method, double value, String hookName) {
        int patched = 0;
        for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null;) {
            AbstractInsnNode next = instruction.getNext();
            if (instruction instanceof LdcInsnNode
                    && Double.valueOf(value).equals(((LdcInsnNode) instruction).cst)) {
                method.instructions.insert(instruction, list(
                        new VarInsnNode(Opcodes.ALOAD, 0),
                        new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, hookName,
                                "(DLnet/minecraft/entity/Entity;)D", false)));
                patched++;
            }
            instruction = next;
        }
        require(patched == 1, "Expected one " + hookName + " constant, patched " + patched);
    }

    public static int patchLoadedEntityDoubleConstant(MethodNode method, double value, String hookName) {
        int patched = 0;
        for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null;) {
            AbstractInsnNode next = instruction.getNext();
            if (instruction instanceof LdcInsnNode
                    && Double.valueOf(value).equals(((LdcInsnNode) instruction).cst)) {
                AbstractInsnNode field = previousReal(instruction);
                AbstractInsnNode load = previousReal(field);
                require(field instanceof FieldInsnNode
                                && field.getOpcode() == Opcodes.GETFIELD
                                && load instanceof VarInsnNode && load.getOpcode() == Opcodes.ALOAD,
                        "Missing entity load before " + hookName);
                method.instructions.insertBefore(instruction, list(
                        new VarInsnNode(Opcodes.ALOAD, ((VarInsnNode) load).var),
                        new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, hookName,
                                "(Lnet/minecraft/entity/Entity;)D", false)));
                method.instructions.remove(instruction);
                patched++;
            }
            instruction = next;
        }
        return patched;
    }

    public static byte[] transformMultiBlockPacket(byte[] basicClass) {
        ClassNode node = read(basicClass);
        replaceFrameType(node, "[S", "[I");
        MethodNode constructor = findMethod(node, "<init>", "<init>",
                "(I[SLnet/minecraft/world/chunk/Chunk;)V");
        constructor.desc = "(I[ILnet/minecraft/world/chunk/Chunk;)V";

        MethodInsnNode readVarInt = null;
        MethodInsnNode writeVarInt = null;
        MethodNode read = findMethod(node, "readPacketData", "func_148837_a",
                "(Lnet/minecraft/network/PacketBuffer;)V");
        MethodNode write = findMethod(node, "writePacketData", "func_148840_b",
                "(Lnet/minecraft/network/PacketBuffer;)V");
        for (AbstractInsnNode instruction = read.instructions.getFirst(); instruction != null;
                instruction = instruction.getNext()) {
            if (instruction instanceof MethodInsnNode) {
                MethodInsnNode call = (MethodInsnNode) instruction;
                if ("net/minecraft/network/PacketBuffer".equals(call.owner)
                        && ("readVarInt".equals(call.name) || "func_150792_a".equals(call.name))) {
                    readVarInt = call;
                    break;
                }
            }
        }
        for (AbstractInsnNode instruction = write.instructions.getFirst(); instruction != null;
                instruction = instruction.getNext()) {
            if (instruction instanceof MethodInsnNode) {
                MethodInsnNode call = (MethodInsnNode) instruction;
                if ("net/minecraft/network/PacketBuffer".equals(call.owner)
                        && ("writeVarInt".equals(call.name) || "func_150787_b".equals(call.name))) {
                    writeVarInt = call;
                    break;
                }
            }
        }
        require(readVarInt != null, "Missing PacketBuffer.readVarInt call");
        require(writeVarInt != null, "Missing PacketBuffer.writeVarInt call");

        int arrayLoads = 0;
        int shortReads = 0;
        int shortWrites = 0;
        int constructorCalls = 0;
        int offsetCalls = 0;
        for (MethodNode method : node.methods) {
            for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null;) {
                AbstractInsnNode next = instruction.getNext();
                if (instruction.getOpcode() == Opcodes.SALOAD) {
                    method.instructions.set(instruction, new InsnNode(Opcodes.IALOAD));
                    arrayLoads++;
                } else if (instruction instanceof MethodInsnNode) {
                    MethodInsnNode call = (MethodInsnNode) instruction;
                    if ("net/minecraft/network/PacketBuffer".equals(call.owner) && "()S".equals(call.desc)) {
                        call.name = readVarInt.name;
                        call.desc = readVarInt.desc;
                        shortReads++;
                    } else if ("net/minecraft/network/PacketBuffer".equals(call.owner)
                        && "(I)Lio/netty/buffer/ByteBuf;".equals(call.desc)
                        && "writeShort".equals(call.name)) {
                        call.name = writeVarInt.name;
                        call.desc = writeVarInt.desc;
                        shortWrites++;
                    }
                    if ("net/minecraft/network/play/server/SPacketMultiBlockChange$BlockUpdateData".equals(call.owner)
                            && "<init>".equals(call.name) && call.desc.contains(";S")) {
                        call.desc = call.desc.replace(";S", ";I");
                        constructorCalls++;
                    } else if ("net/minecraft/network/play/server/SPacketMultiBlockChange$BlockUpdateData".equals(call.owner)
                            && "()S".equals(call.desc)) {
                        call.desc = "()I";
                        offsetCalls++;
                    }
                }
                instruction = next;
            }
        }
        require(arrayLoads == 1, "Expected one multi-block short array load, patched " + arrayLoads);
        require(shortReads == 1, "Expected one multi-block short read, patched " + shortReads);
        require(shortWrites == 1, "Expected one multi-block short write, patched " + shortWrites);
        require(constructorCalls == 2, "Expected two multi-block data constructors, patched " + constructorCalls);
        require(offsetCalls == 1, "Expected one multi-block offset getter, patched " + offsetCalls);
        LOGGER.info("Patched multi-block packet to VarInt offsets");
        return write(node);
    }

    public static byte[] transformMultiBlockData(byte[] basicClass) {
        ClassNode node = read(basicClass);
        String offsetField = findField(node, "S");
        for (FieldNode field : node.fields) {
            if (offsetField.equals(field.name)) {
                field.desc = "I";
            }
        }
        int constructors = 0;
        for (MethodNode method : node.methods) {
            if ("<init>".equals(method.name) && method.desc.contains(";S")) {
                method.desc = method.desc.replace(";S", ";I");
                constructors++;
            } else if (("getOffset".equals(method.name) || "func_180089_b".equals(method.name))
                    && "()S".equals(method.desc)) {
                method.desc = "()I";
            }
            for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null;
                    instruction = instruction.getNext()) {
                if (instruction instanceof FieldInsnNode) {
                    FieldInsnNode field = (FieldInsnNode) instruction;
                    if (node.name.equals(field.owner) && offsetField.equals(field.name)) {
                        field.desc = "I";
                    }
                }
            }
        }
        require(constructors == 2, "Expected two BlockUpdateData constructors, patched " + constructors);

        MethodNode getPos = findMethod(node, "getPos", "func_180090_a",
                "()Lnet/minecraft/util/math/BlockPos;");
        int offsetReads = 0;
        int yReads = 0;
        for (AbstractInsnNode instruction = getPos.instructions.getFirst(); instruction != null;) {
            AbstractInsnNode next = nextReal(instruction);
            if (instruction instanceof FieldInsnNode) {
                FieldInsnNode field = (FieldInsnNode) instruction;
                if (node.name.equals(field.owner) && offsetField.equals(field.name)) {
                    offsetReads++;
                    if (offsetReads == 2 && next instanceof IntInsnNode
                            && next.getOpcode() == Opcodes.SIPUSH
                            && ((IntInsnNode) next).operand == 255
                            && nextReal(next) != null && nextReal(next).getOpcode() == Opcodes.IAND) {
                        AbstractInsnNode and = nextReal(next);
                        AbstractInsnNode after = and.getNext();
                        getPos.instructions.insert(instruction, new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS,
                                "unpackLocalBlockY", "(I)I", false));
                        getPos.instructions.remove(and);
                        getPos.instructions.remove(next);
                        yReads++;
                        instruction = after;
                        continue;
                    }
                }
            }
            instruction = instruction.getNext();
        }
        require(yReads == 1, "Expected one BlockUpdateData Y decode, patched " + yReads);
        LOGGER.info("Patched BlockUpdateData for signed 12-bit Y");
        return write(node);
    }

    public static void patchChangedSectionFilter(MethodNode method, String owner, String chunkField) {
        int patched = 0;
        for (AbstractInsnNode shift : method.instructions.toArray()) {
            if (shift.getOpcode() != Opcodes.ISHR) continue;
            AbstractInsnNode amount = previousReal(shift);
            AbstractInsnNode y = amount == null ? null : previousReal(amount);
            AbstractInsnNode bit = y == null ? null : previousReal(y);
            AbstractInsnNode mask = nextReal(shift);
            AbstractInsnNode union = mask == null ? null : nextReal(mask);
            AbstractInsnNode write = union == null ? null : nextReal(union);
            if (!isIntConstant(amount, 4) || !(y instanceof VarInsnNode)
                    || y.getOpcode() != Opcodes.ILOAD || ((VarInsnNode) y).var != 2
                    || !isIntConstant(bit, 1) || mask == null || mask.getOpcode() != Opcodes.ISHL
                    || union == null || union.getOpcode() != Opcodes.IOR
                    || !(write instanceof FieldInsnNode) || write.getOpcode() != Opcodes.PUTFIELD) continue;
            FieldInsnNode filter = (FieldInsnNode) write;
            if (!owner.equals(filter.owner) || !"I".equals(filter.desc)) continue;
            method.instructions.insert(shift, list(
                    new VarInsnNode(Opcodes.ALOAD, 0),
                    new FieldInsnNode(Opcodes.GETFIELD, owner, chunkField, "Lnet/minecraft/world/chunk/Chunk;"),
                    new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "storageIndexForChunkSection",
                            "(ILnet/minecraft/world/chunk/Chunk;)I", false)));
            patched++;
        }
        require(patched > 0, "Missing changed-section mapping");
    }

    public static void patchPackedBlockChange(MethodNode method) {
        AbstractInsnNode end = null;
        for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null;
                instruction = instruction.getNext()) {
            if (instruction.getOpcode() == Opcodes.I2S) {
                end = instruction;
                break;
            }
        }
        require(end != null, "Missing packed block-change I2S");
        AbstractInsnNode start = end;
        for (int i = 0; i < 20 && start != null; i++) {
            if (start instanceof VarInsnNode && start.getOpcode() == Opcodes.ILOAD
                    && ((VarInsnNode) start).var == 1) {
                break;
            }
            start = start.getPrevious();
        }
        require(start != null && start.getOpcode() == Opcodes.ILOAD,
                "Missing packed block-change expression start");
        method.instructions.insertBefore(start, list(
                new VarInsnNode(Opcodes.ILOAD, 1),
                new VarInsnNode(Opcodes.ILOAD, 2),
                new VarInsnNode(Opcodes.ILOAD, 3),
                new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "packLocalBlockChange", "(III)I", false)));
        AbstractInsnNode cursor = start;
        while (cursor != null) {
            AbstractInsnNode next = cursor.getNext();
            method.instructions.remove(cursor);
            if (cursor == end) {
                break;
            }
            cursor = next;
        }
    }

    public static void patchPackedYReads(MethodNode method) {
        int patched = 0;
        for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null;) {
            AbstractInsnNode mask = nextReal(instruction);
            AbstractInsnNode and = nextReal(mask);
            if (instruction.getOpcode() == Opcodes.IALOAD && mask instanceof IntInsnNode
                    && mask.getOpcode() == Opcodes.SIPUSH && ((IntInsnNode) mask).operand == 255
                    && and != null && and.getOpcode() == Opcodes.IAND) {
                method.instructions.insert(instruction, new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS,
                        "unpackLocalBlockY", "(I)I", false));
                AbstractInsnNode after = and.getNext();
                method.instructions.remove(and);
                method.instructions.remove(mask);
                patched++;
                instruction = after;
                continue;
            }
            instruction = instruction.getNext();
        }
        require(patched == 2 || patched == 3,
                "Expected two or three PlayerChunkMapEntry Y decodes, patched " + patched);
    }

    public static byte[] transformChunk(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode setState = findMethod(node, "setBlockState", "func_177436_a",
                "(Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/state/IBlockState;)"
                        + "Lnet/minecraft/block/state/IBlockState;");
        for (AbstractInsnNode instruction = setState.instructions.getFirst(); instruction != null;
                instruction = instruction.getNext()) {
            if (instruction.getOpcode() == Opcodes.ARETURN) {
                setState.instructions.insertBefore(instruction, list(
                        new VarInsnNode(Opcodes.ALOAD, 0),
                        new VarInsnNode(Opcodes.ALOAD, 1),
                        new VarInsnNode(Opcodes.ALOAD, 2),
                        new MethodInsnNode(Opcodes.INVOKESTATIC, GAMEPLAY_HOOKS,
                                "onChunkBlockChanged", "(Lnet/minecraft/block/state/IBlockState;"
                                        + "Lnet/minecraft/world/chunk/Chunk;Lnet/minecraft/util/math/BlockPos;"
                                        + "Lnet/minecraft/block/state/IBlockState;)"
                                        + "Lnet/minecraft/block/state/IBlockState;", false)));
            }
        }
        patchChunkConstructor(node);
        MethodNode precipitationHeight = findMethod(node, "getPrecipitationHeight", "func_177440_h",
                "(Lnet/minecraft/util/math/BlockPos;)Lnet/minecraft/util/math/BlockPos;");
        String precipitationField = findReferencedField(precipitationHeight, node.name, "[I");
        MethodNode resetRelight = findMethod(node, "resetRelightChecks", "func_76613_n", "()V");
        String queuedLightChecksField = findReferencedField(resetRelight, node.name, "I");
        patchInitialRelightCheckCount(node, queuedLightChecksField);
        replace(findMethod(node, "getTopFilledSegment", "func_76625_h", "()I"), list(
                new VarInsnNode(Opcodes.ALOAD, 0),
                new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "getTopFilledSegment",
                        "(Lnet/minecraft/world/chunk/Chunk;)I", false),
                new InsnNode(Opcodes.IRETURN)));
        MethodNode clientHeightMap = findMethodOptional(node, "generateHeightMap", "func_76590_a", "()V");
        if (clientHeightMap != null) {
            replace(clientHeightMap, list(
                    new VarInsnNode(Opcodes.ALOAD, 0),
                    new VarInsnNode(Opcodes.ALOAD, 0),
                    new FieldInsnNode(Opcodes.GETFIELD, node.name, precipitationField, "[I"),
                    new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "generateHeightMap",
                            "(Lnet/minecraft/world/chunk/Chunk;[I)V", false),
                    new InsnNode(Opcodes.RETURN)));
        }
        replace(findMethod(node, "generateSkylightMap", "func_76603_b", "()V"), list(
                new VarInsnNode(Opcodes.ALOAD, 0),
                new VarInsnNode(Opcodes.ALOAD, 0),
                new FieldInsnNode(Opcodes.GETFIELD, node.name, precipitationField, "[I"),
                new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "generateSkylightMap",
                        "(Lnet/minecraft/world/chunk/Chunk;[I)V", false),
                new InsnNode(Opcodes.RETURN)));
        replace(findMethod(node, "relightBlock", "func_76615_h", "(III)V"), list(
                new VarInsnNode(Opcodes.ALOAD, 0),
                new VarInsnNode(Opcodes.ILOAD, 1),
                new VarInsnNode(Opcodes.ILOAD, 2),
                new VarInsnNode(Opcodes.ILOAD, 3),
                new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "relightBlock",
                        "(Lnet/minecraft/world/chunk/Chunk;III)V", false),
                new InsnNode(Opcodes.RETURN)));
        replace(findMethod(node, "getBlockState", "func_186032_a",
                "(III)Lnet/minecraft/block/state/IBlockState;"), list(
                new VarInsnNode(Opcodes.ALOAD, 0),
                new VarInsnNode(Opcodes.ILOAD, 1),
                new VarInsnNode(Opcodes.ILOAD, 2),
                new VarInsnNode(Opcodes.ILOAD, 3),
                new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "getBlockState",
                        "(Lnet/minecraft/world/chunk/Chunk;III)Lnet/minecraft/block/state/IBlockState;", false),
                new InsnNode(Opcodes.ARETURN)));
        replace(findMethod(node, "getLightFor", "func_177413_a",
                "(Lnet/minecraft/world/EnumSkyBlock;Lnet/minecraft/util/math/BlockPos;)I"), list(
                new VarInsnNode(Opcodes.ALOAD, 0),
                new VarInsnNode(Opcodes.ALOAD, 1),
                new VarInsnNode(Opcodes.ALOAD, 2),
                new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "getLightFor",
                        "(Lnet/minecraft/world/chunk/Chunk;Lnet/minecraft/world/EnumSkyBlock;Lnet/minecraft/util/math/BlockPos;)I", false),
                new InsnNode(Opcodes.IRETURN)));
        replace(findMethod(node, "setLightFor", "func_177431_a",
                "(Lnet/minecraft/world/EnumSkyBlock;Lnet/minecraft/util/math/BlockPos;I)V"), list(
                new VarInsnNode(Opcodes.ALOAD, 0),
                new VarInsnNode(Opcodes.ALOAD, 1),
                new VarInsnNode(Opcodes.ALOAD, 2),
                new VarInsnNode(Opcodes.ILOAD, 3),
                new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "setLightFor",
                        "(Lnet/minecraft/world/chunk/Chunk;Lnet/minecraft/world/EnumSkyBlock;Lnet/minecraft/util/math/BlockPos;I)V", false),
                new InsnNode(Opcodes.RETURN)));
        replace(findMethod(node, "getLightSubtracted", "func_177443_a",
                "(Lnet/minecraft/util/math/BlockPos;I)I"), list(
                new VarInsnNode(Opcodes.ALOAD, 0),
                new VarInsnNode(Opcodes.ALOAD, 1),
                new VarInsnNode(Opcodes.ILOAD, 2),
                new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "getLightSubtracted",
                        "(Lnet/minecraft/world/chunk/Chunk;Lnet/minecraft/util/math/BlockPos;I)I", false),
                new InsnNode(Opcodes.IRETURN)));
        replace(findMethod(node, "getLastExtendedBlockStorage", "func_186031_y",
                "()Lnet/minecraft/world/chunk/storage/ExtendedBlockStorage;"), list(
                new VarInsnNode(Opcodes.ALOAD, 0),
                new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "getTopStorage",
                        "(Lnet/minecraft/world/chunk/Chunk;)Lnet/minecraft/world/chunk/storage/ExtendedBlockStorage;", false),
                new InsnNode(Opcodes.ARETURN)));
        replace(precipitationHeight, list(
                new VarInsnNode(Opcodes.ALOAD, 0),
                new VarInsnNode(Opcodes.ALOAD, 0),
                new FieldInsnNode(Opcodes.GETFIELD, node.name, precipitationField, "[I"),
                new VarInsnNode(Opcodes.ALOAD, 1),
                new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "getPrecipitationHeight",
                        "(Lnet/minecraft/world/chunk/Chunk;[ILnet/minecraft/util/math/BlockPos;)Lnet/minecraft/util/math/BlockPos;", false),
                new InsnNode(Opcodes.ARETURN)));
        replace(findMethod(node, "isEmptyBetween", "func_76606_c", "(II)Z"), list(
                new VarInsnNode(Opcodes.ALOAD, 0),
                new VarInsnNode(Opcodes.ILOAD, 1),
                new VarInsnNode(Opcodes.ILOAD, 2),
                new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "isEmptyBetween",
                        "(Lnet/minecraft/world/chunk/Chunk;II)Z", false),
                new InsnNode(Opcodes.IRETURN)));
        replace(findMethod(node, "enqueueRelightChecks", "func_76594_o", "()V"), list(
                new VarInsnNode(Opcodes.ALOAD, 0),
                new VarInsnNode(Opcodes.ALOAD, 0),
                new VarInsnNode(Opcodes.ALOAD, 0),
                new FieldInsnNode(Opcodes.GETFIELD, node.name, queuedLightChecksField, "I"),
                new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "enqueueRelightChecks",
                        "(Lnet/minecraft/world/chunk/Chunk;I)I", false),
                new FieldInsnNode(Opcodes.PUTFIELD, node.name, queuedLightChecksField, "I"),
                new InsnNode(Opcodes.RETURN)));
        replace(findMethod(node, "checkLight", "func_150811_f", "(II)Z"), list(
                new VarInsnNode(Opcodes.ALOAD, 0),
                new VarInsnNode(Opcodes.ILOAD, 1),
                new VarInsnNode(Opcodes.ILOAD, 2),
                new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "checkChunkColumnLight",
                        "(Lnet/minecraft/world/chunk/Chunk;II)Z", false),
                new InsnNode(Opcodes.IRETURN)));
        patchChunkEntitySections(node);
        patchChunkPacketRead(node);
        patchStorageCoordinateIndices(node);
        patchLegacyWorldGeneratorHeight(node);
        MethodNode initialLight = findMethod(node, "checkLight", "func_150809_p", "()V");
        addPublicBridgeCopy(node, initialLight, "ffd$checkLight");
        node.interfaces.add("xy177/farmersfuturedelight/core/FFDChunkLightingAccess");
        replace(initialLight, list(
                new VarInsnNode(Opcodes.ALOAD, 0),
                new MethodInsnNode(Opcodes.INVOKESTATIC,
                        "xy177/farmersfuturedelight/common/world/modern/ModernChunkLighting",
                        "checkInitial", "(Lnet/minecraft/world/chunk/Chunk;)V", false),
                new InsnNode(Opcodes.RETURN)));
        addPublicBridgeCopy(node, findMethod(node, "recheckGaps", "func_150803_c", "(Z)V"),
                "ffd$recheckGaps");
        LOGGER.info("Patched Chunk section storage, height maps, precipitation, relighting and legacy worldgen height");
        return write(node);
    }

    public static byte[] transformChunkLegacyWorldgenOnly(byte[] basicClass) {
        ClassNode node = read(basicClass);
        patchLegacyWorldGeneratorHeight(node);
        LOGGER.info("Delegating chunk height storage to Depths Update while retaining the 0..255 Forge worldgen bridge");
        return write(node);
    }

    public static void patchLegacyWorldGeneratorHeight(ClassNode node) {
        String descriptor = "(IILnet/minecraft/world/World;Lnet/minecraft/world/gen/IChunkGenerator;"
                + "Lnet/minecraft/world/chunk/IChunkProvider;)V";
        boolean preserveForgeCall = FFDCoreCompat.hasBetterEndLakePopulationMixin();
        int patched = 0;
        int alreadyBridged = 0;
        for (MethodNode method : node.methods) {
            boolean scoped = false;
            for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null;
                    instruction = instruction.getNext()) {
                if (!(instruction instanceof MethodInsnNode)) {
                    continue;
                }
                MethodInsnNode call = (MethodInsnNode) instruction;
                if (call.getOpcode() == Opcodes.INVOKESTATIC && HOOKS.equals(call.owner)
                        && "enterLegacyWorldgenHeight".equals(call.name)) {
                    scoped = true;
                }
                if (call.getOpcode() == Opcodes.INVOKESTATIC
                        && HOOKS.equals(call.owner) && "generateLegacyWorld".equals(call.name)
                        && descriptor.equals(call.desc)) {
                    alreadyBridged++;
                    continue;
                }
                if (call.getOpcode() != Opcodes.INVOKESTATIC
                        || !"net/minecraftforge/fml/common/registry/GameRegistry".equals(call.owner)
                        || !"generateWorld".equals(call.name) || !descriptor.equals(call.desc)) {
                    continue;
                }
                if (scoped) {
                    alreadyBridged++;
                    continue;
                }
                if (preserveForgeCall) {
                    scopeLegacyWorldGeneratorCall(method, call);
                } else {
                    call.owner = HOOKS;
                    call.name = "generateLegacyWorld";
                    call.itf = false;
                }
                patched++;
            }
        }
        require(patched + alreadyBridged <= 1,
                "Expected at most one Forge world-generator bridge in Chunk, found "
                        + (patched + alreadyBridged));
        if (patched == 1) {
            LOGGER.info(preserveForgeCall
                    ? "Scoped the Forge worldgen call for Better End lake population compatibility"
                    : "Patched legacy worldgen bridge for Depths Update");
        } else if (alreadyBridged > 0) {
            LOGGER.info("Preserved existing legacy worldgen bridge for Depths Update");
        } else {
            LOGGER.warn("Skipped legacy worldgen bridge for Depths Update because the Chunk class has no canonical Forge world-generator call");
        }
    }

    public static void scopeLegacyWorldGeneratorCall(MethodNode method, MethodInsnNode call) {
        String scopeType = Type.getInternalName(FFDHeightHooks.WorldgenHeightScope.class);
        int scopeLocal = method.maxLocals++;
        LabelNode start = new LabelNode();
        LabelNode end = new LabelNode();
        LabelNode handler = new LabelNode();
        method.instructions.insertBefore(call, list(
                new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "enterLegacyWorldgenHeight",
                        "()L" + scopeType + ";", false),
                new VarInsnNode(Opcodes.ASTORE, scopeLocal),
                start));
        method.instructions.insert(call, list(
                end,
                new VarInsnNode(Opcodes.ALOAD, scopeLocal),
                new MethodInsnNode(Opcodes.INVOKEVIRTUAL, scopeType, "close", "()V", false)));

        Object[] handlerLocals = new Object[scopeLocal + 1];
        Arrays.fill(handlerLocals, Opcodes.TOP);
        handlerLocals[scopeLocal] = scopeType;
        method.instructions.add(list(
                handler,
                new FrameNode(Opcodes.F_FULL, handlerLocals.length, handlerLocals,
                        1, new Object[] {"java/lang/Throwable"}),
                new VarInsnNode(Opcodes.ALOAD, scopeLocal),
                new MethodInsnNode(Opcodes.INVOKEVIRTUAL, scopeType, "close", "()V", false),
                new InsnNode(Opcodes.ATHROW)));
        method.tryCatchBlocks.add(new TryCatchBlockNode(start, end, handler, null));
    }

    public static byte[] transformViewFrustum(byte[] basicClass) {
        ClassNode node = read(basicClass);
        String worldField = findField(node, "Lnet/minecraft/world/World;");
        patchViewFrustumCount(node, worldField);
        patchViewFrustumYPositions(node, worldField);
        patchViewFrustumSectionLookup(node, worldField);
        addViewFrustumAccessBridge(node);
        LOGGER.info("Patched ViewFrustum for 24 render sections");
        return write(node);
    }

    public static void addViewFrustumAccessBridge(ClassNode node) {
        if (!node.interfaces.contains(VIEW_FRUSTUM_ACCESS)) {
            node.interfaces.add(VIEW_FRUSTUM_ACCESS);
        }
        MethodNode target = findMethod(node, "getRenderChunk", "func_178161_a",
                "(Lnet/minecraft/util/math/BlockPos;)Lnet/minecraft/client/renderer/chunk/RenderChunk;");
        MethodNode bridge = new MethodNode(Opcodes.ACC_PUBLIC | Opcodes.ACC_SYNTHETIC,
                "ffd$getRenderChunk",
                "(Lnet/minecraft/util/math/BlockPos;)Lnet/minecraft/client/renderer/chunk/RenderChunk;",
                null, null);
        bridge.instructions.add(list(
                new VarInsnNode(Opcodes.ALOAD, 0),
                new VarInsnNode(Opcodes.ALOAD, 1),
                new MethodInsnNode(Opcodes.INVOKEVIRTUAL, node.name, target.name, target.desc, false),
                new InsnNode(Opcodes.ARETURN)));
        node.methods.add(bridge);
    }

    public static byte[] transformRenderGlobal(byte[] basicClass) {
        ClassNode node = read(basicClass);
        addRenderGlobalAccessBridge(node);
        MethodNode renderEntities = findMethod(node, "renderEntities", "func_180446_a",
                "(Lnet/minecraft/entity/Entity;Lnet/minecraft/client/renderer/culling/ICamera;F)V");
        patchRenderGlobalEntitySection(renderEntities);

        MethodNode notifyBlock = findMethod(node, "notifyBlockUpdate", "func_184376_a",
                "(Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;"
                        + "Lnet/minecraft/block/state/IBlockState;Lnet/minecraft/block/state/IBlockState;I)V");
        notifyBlock.instructions.insert(list(
                new VarInsnNode(Opcodes.ALOAD, 1),
                new VarInsnNode(Opcodes.ALOAD, 2),
                new VarInsnNode(Opcodes.ALOAD, 3),
                new VarInsnNode(Opcodes.ALOAD, 4),
                new MethodInsnNode(Opcodes.INVOKESTATIC,
                        "xy177/farmersfuturedelight/core/EndFlashLighting", "blockChanged",
                        "(Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;"
                                + "Lnet/minecraft/block/state/IBlockState;Lnet/minecraft/block/state/IBlockState;)V", false)));

        MethodNode getOffset = findMethodOptional(node, "getRenderChunkOffset", "func_181562_a",
                "(Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/client/renderer/chunk/RenderChunk;Lnet/minecraft/util/EnumFacing;)Lnet/minecraft/client/renderer/chunk/RenderChunk;");
        String worldField = findField(node, "Lnet/minecraft/client/multiplayer/WorldClient;");
        String viewFrustumField = findField(node, "Lnet/minecraft/client/renderer/ViewFrustum;");
        if (getOffset != null) {
            String renderDistanceField = findReferencedField(getOffset, node.name, "I");
            replace(getOffset, list(
                    new VarInsnNode(Opcodes.ALOAD, 0),
                    new FieldInsnNode(Opcodes.GETFIELD, node.name, worldField,
                            "Lnet/minecraft/client/multiplayer/WorldClient;"),
                    new VarInsnNode(Opcodes.ALOAD, 0),
                    new FieldInsnNode(Opcodes.GETFIELD, node.name, viewFrustumField,
                            "Lnet/minecraft/client/renderer/ViewFrustum;"),
                    new VarInsnNode(Opcodes.ALOAD, 0),
                    new FieldInsnNode(Opcodes.GETFIELD, node.name,
                            renderDistanceField, "I"),
                    new VarInsnNode(Opcodes.ALOAD, 1),
                    new VarInsnNode(Opcodes.ALOAD, 2),
                    new VarInsnNode(Opcodes.ALOAD, 3),
                    new MethodInsnNode(Opcodes.INVOKESTATIC, CLIENT_HOOKS, "getRenderChunkOffset",
                            "(Lnet/minecraft/world/World;Lnet/minecraft/client/renderer/ViewFrustum;ILnet/minecraft/util/math/BlockPos;Lnet/minecraft/client/renderer/chunk/RenderChunk;Lnet/minecraft/util/EnumFacing;)Lnet/minecraft/client/renderer/chunk/RenderChunk;", false),
                    new InsnNode(Opcodes.ARETURN)));
        } else {
            MethodNode optifineOffset = findMethodOptional(node, "getRenderChunkOffset", null,
                    "(Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/client/renderer/chunk/RenderChunk;Lnet/minecraft/util/EnumFacing;ZI)Lnet/minecraft/client/renderer/chunk/RenderChunk;");
            require(optifineOffset != null,
                    "Missing vanilla and OptiFine RenderGlobal getRenderChunkOffset methods");
            patchOptiFineRenderGlobalMaxChunkY(node, worldField);
            LOGGER.info("Preserving OptiFine RenderGlobal neighbor lookup; its height ceiling is patched in setupTerrain");
        }
        MethodNode markRange = findMethod(node, "markBlockRangeForRenderUpdate", "func_147585_a",
                "(IIIIII)V");
        replace(markRange, list(
                new VarInsnNode(Opcodes.ALOAD, 0),
                new FieldInsnNode(Opcodes.GETFIELD, node.name, worldField,
                        "Lnet/minecraft/client/multiplayer/WorldClient;"),
                new VarInsnNode(Opcodes.ALOAD, 0),
                new VarInsnNode(Opcodes.ALOAD, 0),
                new FieldInsnNode(Opcodes.GETFIELD, node.name, viewFrustumField,
                        "Lnet/minecraft/client/renderer/ViewFrustum;"),
                new VarInsnNode(Opcodes.ILOAD, 1),
                new VarInsnNode(Opcodes.ILOAD, 2),
                new VarInsnNode(Opcodes.ILOAD, 3),
                new VarInsnNode(Opcodes.ILOAD, 4),
                new VarInsnNode(Opcodes.ILOAD, 5),
                new VarInsnNode(Opcodes.ILOAD, 6),
                new MethodInsnNode(Opcodes.INVOKESTATIC, CLIENT_HOOKS, "markBlockRangeForRenderUpdate",
                        "(Lnet/minecraft/world/World;Lnet/minecraft/client/renderer/RenderGlobal;Lnet/minecraft/client/renderer/ViewFrustum;IIIIII)V", false),
                new InsnNode(Opcodes.RETURN)));
        patchRenderGlobalEntityHeightBounds(renderEntities, node.name, worldField);
        patchRenderGlobalFallbackLayers(node, worldField);
        patchWorldBorderHeight(node, worldField);
        patchSkyOcclusion(node);
        MethodNode playEvent = findMethod(node, "playEvent", "func_180439_a",
                "(Lnet/minecraft/entity/player/EntityPlayer;I"
                        + "Lnet/minecraft/util/math/BlockPos;I)V");
        FFDMaceTransformer.patchClientEvent(playEvent);
        LabelNode ordinaryCopperEvent = new LabelNode();
        playEvent.instructions.insert(list(new VarInsnNode(Opcodes.ILOAD, 2), new VarInsnNode(Opcodes.ALOAD, 3),
                new MethodInsnNode(Opcodes.INVOKESTATIC,
                        "xy177/farmersfuturedelight/client/particle/ParticleCopperInteraction", "handleWorldEvent",
                        "(ILnet/minecraft/util/math/BlockPos;)Z", false),
                new JumpInsnNode(Opcodes.IFEQ, ordinaryCopperEvent), new InsnNode(Opcodes.RETURN),
                ordinaryCopperEvent, new FrameNode(Opcodes.F_SAME, 0, null, 0, null)));
        LabelNode ordinaryTrialEvent = new LabelNode();
        playEvent.instructions.insert(list(new VarInsnNode(Opcodes.ILOAD, 2), new VarInsnNode(Opcodes.ALOAD, 3),
                new VarInsnNode(Opcodes.ILOAD, 4),
                new MethodInsnNode(Opcodes.INVOKESTATIC,
                        "xy177/farmersfuturedelight/client/particle/ParticleTrialEffect", "handleWorldEvent",
                        "(ILnet/minecraft/util/math/BlockPos;I)Z", false),
                new JumpInsnNode(Opcodes.IFEQ, ordinaryTrialEvent), new InsnNode(Opcodes.RETURN),
                ordinaryTrialEvent, new FrameNode(Opcodes.F_SAME, 0, null, 0, null)));
        LabelNode vanillaPlayEvent = new LabelNode();
        playEvent.instructions.insert(list(
                new VarInsnNode(Opcodes.ALOAD, 1),
                new VarInsnNode(Opcodes.ILOAD, 2),
                new VarInsnNode(Opcodes.ALOAD, 3),
                new VarInsnNode(Opcodes.ILOAD, 4),
                new MethodInsnNode(Opcodes.INVOKESTATIC, COMPOSTER_HOOKS,
                        "handleWorldEvent",
                        "(Lnet/minecraft/entity/player/EntityPlayer;I"
                                + "Lnet/minecraft/util/math/BlockPos;I)Z", false),
                new JumpInsnNode(Opcodes.IFEQ, vanillaPlayEvent),
                new InsnNode(Opcodes.RETURN),
                vanillaPlayEvent,
                new FrameNode(Opcodes.F_SAME, 0, null, 0, null)));
        int decodedDestroyStates = 0;
        int destroyParticles = 0;
        for (AbstractInsnNode instruction = playEvent.instructions.getFirst();
                instruction != null; instruction = instruction.getNext()) {
            if (!(instruction instanceof MethodInsnNode)) {
                continue;
            }
            MethodInsnNode call = (MethodInsnNode) instruction;
            if ("net/minecraft/block/Block".equals(call.owner)
                    && ("getStateFromMeta".equals(call.name)
                            || "func_176203_a".equals(call.name))
                    && "(I)Lnet/minecraft/block/state/IBlockState;".equals(call.desc)) {
                playEvent.instructions.insertBefore(call, new VarInsnNode(Opcodes.ILOAD, 4));
                call.setOpcode(Opcodes.INVOKESTATIC);
                call.owner = CLIENT_HOOKS;
                call.name = "waterloggedDestroyParticleState";
                call.desc = "(Lnet/minecraft/block/Block;II)"
                        + "Lnet/minecraft/block/state/IBlockState;";
                call.itf = false;
                decodedDestroyStates++;
                continue;
            }
            if ("net/minecraft/client/particle/ParticleManager".equals(call.owner)
                    && ("addBlockDestroyEffects".equals(call.name)
                            || "func_180533_a".equals(call.name))
                    && "(Lnet/minecraft/util/math/BlockPos;"
                            .concat("Lnet/minecraft/block/state/IBlockState;)V")
                            .equals(call.desc)) {
                playEvent.instructions.insertBefore(call, list(
                        new VarInsnNode(Opcodes.ILOAD, 4),
                        new MethodInsnNode(Opcodes.INVOKESTATIC, CLIENT_HOOKS,
                                "waterloggedDestroyParticleState",
                                "(Lnet/minecraft/block/state/IBlockState;I)"
                                        + "Lnet/minecraft/block/state/IBlockState;", false)));
                destroyParticles++;
            }
        }
        require(decodedDestroyStates == 1,
                "Expected one RenderGlobal destroy-particle decode, patched "
                        + decodedDestroyStates);
        require(destroyParticles == 1,
                "Expected one RenderGlobal destroy-particle state, patched " + destroyParticles);
        LOGGER.info("Patched RenderGlobal entity sections, traversal, invalidation, borders, "
                + "and waterlogged particles");
        return write(node);
    }

    public static void patchSkyOcclusion(ClassNode node) {
        MethodNode renderSky = findMethodOptional(node, "renderSky", "func_174976_a", "(FI)V");
        if (renderSky == null) {
            return;
        }
        for (AbstractInsnNode instruction : renderSky.instructions.toArray()) {
            if (!(instruction instanceof MethodInsnNode)) {
                continue;
            }
            MethodInsnNode call = (MethodInsnNode) instruction;
            if (!"()D".equals(call.desc)
                    || !("getHorizon".equals(call.name) || "func_72919_O".equals(call.name))) {
                continue;
            }
            AbstractInsnNode difference = nextReal(call);
            AbstractInsnNode store = nextReal(difference);
            AbstractInsnNode load = nextReal(store);
            AbstractInsnNode zero = nextReal(load);
            AbstractInsnNode compare = nextReal(zero);
            AbstractInsnNode branch = nextReal(compare);
            if (difference == null || difference.getOpcode() != Opcodes.DSUB
                    || !(store instanceof VarInsnNode) || store.getOpcode() != Opcodes.DSTORE
                    || !(load instanceof VarInsnNode) || load.getOpcode() != Opcodes.DLOAD
                    || ((VarInsnNode) store).var != ((VarInsnNode) load).var
                    || zero == null || zero.getOpcode() != Opcodes.DCONST_0
                    || compare == null || compare.getOpcode() != Opcodes.DCMPG
                    || !(branch instanceof JumpInsnNode) || branch.getOpcode() != Opcodes.IFGE) {
                continue;
            }
            renderSky.instructions.insert(branch, list(
                    new MethodInsnNode(Opcodes.INVOKESTATIC,
                            "xy177/farmersfuturedelight/client/ModernWaterRendering",
                            "isThirdPersonCameraUnderwater", "()Z", false),
                    new JumpInsnNode(Opcodes.IFNE, ((JumpInsnNode) branch).label)));
            for (AbstractInsnNode tail = ((JumpInsnNode) branch).label;
                    tail != null; tail = tail.getNext()) {
                if (!(tail instanceof MethodInsnNode)) {
                    continue;
                }
                MethodInsnNode texture = (MethodInsnNode) tail;
                if (texture.getOpcode() != Opcodes.INVOKESTATIC
                        || !"net/minecraft/client/renderer/GlStateManager".equals(texture.owner)
                        || !"()V".equals(texture.desc)
                        || !("enableTexture2D".equals(texture.name) || "func_179098_w".equals(texture.name))) {
                    continue;
                }
                LabelNode restoreState = new LabelNode();
                renderSky.instructions.insertBefore(texture, list(restoreState,
                        new FrameNode(Opcodes.F_SAME, 0, null, 0, null)));
                renderSky.instructions.insert(store, list(
                        new VarInsnNode(Opcodes.FLOAD, 1),
                        new MethodInsnNode(Opcodes.INVOKESTATIC,
                                "xy177/farmersfuturedelight/client/ModernSkyOcclusion",
                                "render", "(F)Z", false),
                        new JumpInsnNode(Opcodes.IFNE, restoreState)));
                LOGGER.info("Patched Overworld sky occlusion and underwater third-person sky darkening");
                return;
            }
            LOGGER.warn("Patched underwater sky darkening; no compatible sky cleanup for modern occlusion");
            return;
        }
        LOGGER.warn("Skipped underwater sky patch: no compatible RenderGlobal horizon branch");
    }

    public static void patchOptiFineRenderGlobalMaxChunkY(ClassNode node, String worldField) {
        MethodNode setupTerrain = findMethod(node, "setupTerrain", "func_174970_a",
                "(Lnet/minecraft/entity/Entity;DLnet/minecraft/client/renderer/culling/ICamera;IZ)V");
        MethodInsnNode dynamic = null;
        VarInsnNode dynamicStore = null;
        for (AbstractInsnNode instruction = setupTerrain.instructions.getFirst(); instruction != null;
                instruction = instruction.getNext()) {
            if (!(instruction instanceof MethodInsnNode)) {
                continue;
            }
            MethodInsnNode call = (MethodInsnNode) instruction;
            if (call.getOpcode() == Opcodes.INVOKESTATIC
                    && "net/optifine/render/ChunkVisibility".equals(call.owner)
                    && "getMaxChunkY".equals(call.name)
                    && "(Lnet/minecraft/world/World;Lnet/minecraft/entity/Entity;I)I".equals(call.desc)) {
                require(dynamic == null, "Multiple OptiFine dynamic chunk-height calls");
                AbstractInsnNode store = nextReal(call);
                require(store instanceof VarInsnNode && store.getOpcode() == Opcodes.ISTORE,
                        "Missing OptiFine dynamic chunk-height local");
                dynamic = call;
                dynamicStore = (VarInsnNode) store;
            }
        }
        require(dynamic != null && dynamicStore != null,
                "Missing OptiFine dynamic chunk-height call");

        AbstractInsnNode defaultHeight = null;
        for (AbstractInsnNode instruction = setupTerrain.instructions.getFirst(); instruction != dynamic;
                instruction = instruction.getNext()) {
            if (isIntConstant(instruction, 256)) {
                AbstractInsnNode store = nextReal(instruction);
                if (store instanceof VarInsnNode && store.getOpcode() == Opcodes.ISTORE
                        && ((VarInsnNode) store).var == dynamicStore.var) {
                    require(defaultHeight == null, "Multiple OptiFine default chunk heights");
                    defaultHeight = instruction;
                }
            }
        }
        require(defaultHeight != null, "Missing OptiFine default chunk height");

        setupTerrain.instructions.insert(defaultHeight, list(
                new VarInsnNode(Opcodes.ALOAD, 0),
                new FieldInsnNode(Opcodes.GETFIELD, node.name, worldField,
                        "Lnet/minecraft/client/multiplayer/WorldClient;"),
                new MethodInsnNode(Opcodes.INVOKESTATIC, CLIENT_HOOKS, "optiFineDefaultMaxChunkY",
                        "(ILnet/minecraft/world/World;)I", false)));
        setupTerrain.instructions.insert(dynamic, list(
                new VarInsnNode(Opcodes.ALOAD, 0),
                new FieldInsnNode(Opcodes.GETFIELD, node.name, worldField,
                        "Lnet/minecraft/client/multiplayer/WorldClient;"),
                new MethodInsnNode(Opcodes.INVOKESTATIC, CLIENT_HOOKS, "optiFineDynamicMaxChunkY",
                        "(ILnet/minecraft/world/World;)I", false)));
    }

    public static void addRenderGlobalAccessBridge(ClassNode node) {
        if (!node.interfaces.contains(RENDER_GLOBAL_ACCESS)) {
            node.interfaces.add(RENDER_GLOBAL_ACCESS);
        }
        MethodNode target = findMethod(node, "markBlocksForUpdate", "func_184385_a",
                "(IIIIIIZ)V");
        require(findMethodOptional(node, "ffd$markBlocksForUpdate", "ffd$markBlocksForUpdate",
                        target.desc) == null,
                "Duplicate RenderGlobal block-update bridge");
        MethodNode bridge = new MethodNode(Opcodes.ASM5,
                Opcodes.ACC_PUBLIC | Opcodes.ACC_SYNTHETIC,
                "ffd$markBlocksForUpdate", target.desc, null, null);
        bridge.instructions.add(new VarInsnNode(Opcodes.ALOAD, 0));
        for (int local = 1; local <= 7; local++) {
            bridge.instructions.add(new VarInsnNode(Opcodes.ILOAD, local));
        }
        bridge.instructions.add(new MethodInsnNode(Opcodes.INVOKESPECIAL,
                node.name, target.name, target.desc, false));
        bridge.instructions.add(new InsnNode(Opcodes.RETURN));
        node.methods.add(bridge);
    }

    public static byte[] transformMusicTicker(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode update = findMethod(node, "update", "func_73660_a", "()V");
        for (AbstractInsnNode instruction : update.instructions.toArray()) {
            if (!(instruction instanceof MethodInsnNode)) continue;
            MethodInsnNode call = (MethodInsnNode) instruction;
            if (!"equals".equals(call.name) || !"(Ljava/lang/Object;)Z".equals(call.desc)
                    || !"net/minecraft/util/ResourceLocation".equals(
                            FMLDeobfuscatingRemapper.INSTANCE.map(call.owner))) continue;
            int next = update.maxLocals++;
            int current = update.maxLocals++;
            update.instructions.insertBefore(call, list(new InsnNode(Opcodes.DUP2),
                    new VarInsnNode(Opcodes.ASTORE, current), new VarInsnNode(Opcodes.ASTORE, next)));
            update.instructions.insert(call, list(new VarInsnNode(Opcodes.ALOAD, next),
                    new VarInsnNode(Opcodes.ALOAD, current), new MethodInsnNode(Opcodes.INVOKESTATIC,
                            "xy177/farmersfuturedelight/client/OverworldBiomeMusic", "keepPlaying",
                            "(ZLnet/minecraft/util/ResourceLocation;Ljava/lang/Object;)Z", false)));
            break;
        }
        return writeWithFrames(node);
    }

    public static byte[] transformMinecraftClient(byte[] basicClass) {
        ClassNode node = read(basicClass);
        String musicType = "Lnet/minecraft/client/audio/MusicTicker$MusicType;";
        MethodNode ambientMusic = findMethod(node, "getAmbientMusicType", "func_147109_W", "()" + musicType);
        for (AbstractInsnNode instruction : ambientMusic.instructions.toArray()) {
            if (instruction.getOpcode() == Opcodes.ARETURN) {
                ambientMusic.instructions.insertBefore(instruction, new MethodInsnNode(Opcodes.INVOKESTATIC,
                        "xy177/farmersfuturedelight/client/OverworldBiomeMusic", "select", "(" + musicType + ")" + musicType, false));
            }
        }
        String itemUse = "xy177/farmersfuturedelight/client/ClientEventHandler";
        MethodNode attack = findMethod(node, "clickMouse", "func_147116_af", "()V");
        LabelNode ordinaryAttack = new LabelNode();
        attack.instructions.insert(list(new MethodInsnNode(Opcodes.INVOKESTATIC, itemUse,
                        "spearJab", "()Z", false), new JumpInsnNode(Opcodes.IFEQ, ordinaryAttack),
                new InsnNode(Opcodes.RETURN), ordinaryAttack, new FrameNode(Opcodes.F_SAME, 0, null, 0, null)));
        MethodNode use = findMethod(node, "rightClickMouse", "func_147121_ag", "()V");
        for (AbstractInsnNode instruction : use.instructions.toArray()) {
            if (!(instruction instanceof MethodInsnNode)) continue;
            MethodInsnNode call = (MethodInsnNode) instruction;
            if ((call.name.equals("processRightClick") || call.name.equals("func_187101_a"))
                    && call.owner.equals("net/minecraft/client/multiplayer/PlayerControllerMP")) {
                use.instructions.set(call, new MethodInsnNode(Opcodes.INVOKESTATIC, itemUse,
                        "useItemInAir", "(L" + call.owner + ";" + call.desc.substring(1), false));
            } else if ((call.name.equals("resetEquippedProgress") || call.name.equals("func_187460_a"))
                    && call.owner.equals("net/minecraft/client/renderer/ItemRenderer")) {
                use.instructions.set(call, new MethodInsnNode(Opcodes.INVOKESTATIC, itemUse,
                        "resetRightClickEquipProgress", "(L" + call.owner + ";" + call.desc.substring(1), false));
            } else if ((call.name.equals("swingArm") || call.name.equals("func_184609_a"))
                    && call.owner.equals("net/minecraft/client/entity/EntityPlayerSP")) {
                use.instructions.set(call, new MethodInsnNode(Opcodes.INVOKESTATIC, itemUse,
                        "swingRightClick", "(L" + call.owner + ";" + call.desc.substring(1), false));
            }
        }
        String gameModeSwitcher = "xy177/farmersfuturedelight/client/FFDGameModeSwitcher";
        MethodNode debugKey = findMethod(node, "processKeyF3", "func_184122_c", "(I)Z");
        LabelNode originalDebugKey = new LabelNode();
        debugKey.instructions.insert(list(new VarInsnNode(Opcodes.ILOAD, 1),
                new MethodInsnNode(Opcodes.INVOKESTATIC, gameModeSwitcher, "handleDebugKey", "(I)Z", false),
                new JumpInsnNode(Opcodes.IFEQ, originalDebugKey),
                new InsnNode(Opcodes.ICONST_1), new InsnNode(Opcodes.IRETURN),
                originalDebugKey, new FrameNode(Opcodes.F_SAME, 0, null, 0, null)));
        MethodNode keyboard = findMethod(node, "runTickKeyboard", "func_184118_az", "()V");
        String debugActionField = "field_184129_aV";
        for (FieldNode field : node.fields) {
            if (field.name.equals("actionKeyF3")) debugActionField = field.name;
        }
        int shaderCalls = 0;
        for (AbstractInsnNode instruction = keyboard.instructions.getFirst(); instruction != null;) {
            AbstractInsnNode next = instruction.getNext();
            if (instruction instanceof MethodInsnNode) {
                MethodInsnNode call = (MethodInsnNode) instruction;
                if (call.owner.equals("net/minecraft/client/renderer/EntityRenderer")
                        && (call.name.equals("switchUseShader") || call.name.equals("func_175071_c"))
                        && call.desc.equals("()V")) {
                    keyboard.instructions.set(call, new MethodInsnNode(Opcodes.INVOKESTATIC,
                            gameModeSwitcher, "toggleShader",
                            "(Lnet/minecraft/client/renderer/EntityRenderer;)V", false));
                    shaderCalls++;
                }
            }
            if (instruction.getOpcode() == Opcodes.RETURN) {
                LabelNode keepDebugAction = new LabelNode();
                keyboard.instructions.insertBefore(instruction, list(
                        new MethodInsnNode(Opcodes.INVOKESTATIC, gameModeSwitcher,
                                "consumeDebugRelease", "()Z", false),
                        new JumpInsnNode(Opcodes.IFEQ, keepDebugAction),
                        new VarInsnNode(Opcodes.ALOAD, 0), new InsnNode(Opcodes.ICONST_0),
                        new FieldInsnNode(Opcodes.PUTFIELD, node.name,
                                debugActionField, "Z"),
                        keepDebugAction, new FrameNode(Opcodes.F_SAME, 0, null, 0, null)));
            }
            instruction = next;
        }
        require(shaderCalls == 1, "Missing Minecraft F4 shader toggle");
        MethodNode launchIntegratedServer = findMethod(node, "launchIntegratedServer", "func_71371_a",
                "(Ljava/lang/String;Ljava/lang/String;Lnet/minecraft/world/WorldSettings;)V");
        LabelNode loadStart = new LabelNode();
        LabelNode loadEnd = new LabelNode();
        launchIntegratedServer.instructions.insertBefore(launchIntegratedServer.instructions.getFirst(), list(
                new VarInsnNode(Opcodes.ALOAD, 3),
                new MethodInsnNode(Opcodes.INVOKESTATIC, CLIENT_HOOKS, "prepareIntegratedConnection",
                        "(Lnet/minecraft/world/WorldSettings;)V", false),
                new VarInsnNode(Opcodes.ALOAD, 0),
                new VarInsnNode(Opcodes.ALOAD, 3),
                new MethodInsnNode(Opcodes.INVOKESTATIC, CLIENT_HOOKS, "beginIntegratedWorldLoad",
                        "(Lnet/minecraft/client/Minecraft;Lnet/minecraft/world/WorldSettings;)V", false), loadStart));
        int returns = 0;
        for (AbstractInsnNode instruction = launchIntegratedServer.instructions.getFirst(); instruction != null;) {
            AbstractInsnNode next = instruction.getNext();
            if (instruction instanceof MethodInsnNode) {
                MethodInsnNode call = (MethodInsnNode) instruction;
                if (call.owner.equals("java/lang/Thread") && call.name.equals("sleep")
                        && call.desc.equals("(J)V")) {
                    launchIntegratedServer.instructions.insertBefore(call,
                            new MethodInsnNode(Opcodes.INVOKESTATIC, CLIENT_HOOKS,
                                    "waitIntegratedWorldLoad", "(J)J", false));
                }
            }
            if (instruction.getOpcode() == Opcodes.RETURN) {
                launchIntegratedServer.instructions.insertBefore(instruction, list(
                        new VarInsnNode(Opcodes.ALOAD, 0),
                        new MethodInsnNode(Opcodes.INVOKESTATIC, CLIENT_HOOKS, "endIntegratedWorldLoad",
                                "(Lnet/minecraft/client/Minecraft;)V", false)));
                returns++;
            }
            instruction = next;
        }
        require(returns > 0, "Missing Minecraft integrated-world load return");
        int exceptionLocal = launchIntegratedServer.maxLocals++;
        launchIntegratedServer.instructions.add(list(
                loadEnd,
                new FrameNode(Opcodes.F_FULL, 4, new Object[] {node.name, "java/lang/String",
                        "java/lang/String", "net/minecraft/world/WorldSettings"},
                        1, new Object[] {"java/lang/Throwable"}),
                new VarInsnNode(Opcodes.ASTORE, exceptionLocal),
                new VarInsnNode(Opcodes.ALOAD, 0),
                new MethodInsnNode(Opcodes.INVOKESTATIC, CLIENT_HOOKS, "cancelIntegratedWorldLoad",
                        "(Lnet/minecraft/client/Minecraft;)V", false),
                new VarInsnNode(Opcodes.ALOAD, exceptionLocal),
                new InsnNode(Opcodes.ATHROW)));
        launchIntegratedServer.tryCatchBlocks.add(new TryCatchBlockNode(
                loadStart, loadEnd, loadEnd, null));
        MethodNode resize = findMethod(node, "resize", "func_71370_a", "(II)V");
        for (AbstractInsnNode instruction = resize.instructions.getFirst();
                instruction != null; instruction = instruction.getNext()) {
            if (instruction.getOpcode() == Opcodes.RETURN) {
                resize.instructions.insertBefore(instruction, list(
                        new VarInsnNode(Opcodes.ALOAD, 0),
                        new MethodInsnNode(Opcodes.INVOKESTATIC, CLIENT_HOOKS,
                                "resizeIntegratedWorldLoad", "(Lnet/minecraft/client/Minecraft;)V", false)));
            }
        }
        LOGGER.info("Scoped loading renderer to integrated-world loading");
        return write(node);
    }

    public static byte[] transformBlockRendererDispatcher(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode render = findMethod(node, "renderBlock", "func_175018_a",
                "(Lnet/minecraft/block/state/IBlockState;Lnet/minecraft/util/math/BlockPos;"
                        + "Lnet/minecraft/world/IBlockAccess;"
                        + "Lnet/minecraft/client/renderer/BufferBuilder;)Z");
        LabelNode normal = new LabelNode();
        render.instructions.insert(list(
                new VarInsnNode(Opcodes.ALOAD, 1),
                new VarInsnNode(Opcodes.ALOAD, 3),
                new VarInsnNode(Opcodes.ALOAD, 2),
                new MethodInsnNode(Opcodes.INVOKESTATIC, CLIENT_HOOKS,
                        "isWaterloggedSpecialRender", "(Lnet/minecraft/block/state/IBlockState;"
                                + "Lnet/minecraft/world/IBlockAccess;Lnet/minecraft/util/math/BlockPos;)Z",
                        false),
                new JumpInsnNode(Opcodes.IFEQ, normal),
                new VarInsnNode(Opcodes.ALOAD, 0),
                new VarInsnNode(Opcodes.ALOAD, 1),
                new VarInsnNode(Opcodes.ALOAD, 2),
                new VarInsnNode(Opcodes.ALOAD, 3),
                new VarInsnNode(Opcodes.ALOAD, 4),
                new MethodInsnNode(Opcodes.INVOKESTATIC, CLIENT_HOOKS,
                        "renderWaterloggedSpecial",
                        "(Lnet/minecraft/client/renderer/BlockRendererDispatcher;"
                                + "Lnet/minecraft/block/state/IBlockState;"
                                + "Lnet/minecraft/util/math/BlockPos;"
                                + "Lnet/minecraft/world/IBlockAccess;"
                                + "Lnet/minecraft/client/renderer/BufferBuilder;)Z", false),
                new InsnNode(Opcodes.IRETURN),
                normal,
                new FrameNode(Opcodes.F_SAME, 0, null, 0, null)));
        int extended = 0;
        for (AbstractInsnNode instruction = render.instructions.getFirst();
                instruction != null; instruction = instruction.getNext()) {
            if (!(instruction instanceof MethodInsnNode)) {
                continue;
            }
            MethodInsnNode call = (MethodInsnNode) instruction;
            if ("getExtendedState".equals(call.name)
                    && "(Lnet/minecraft/block/state/IBlockState;"
                            .concat("Lnet/minecraft/world/IBlockAccess;"
                                    + "Lnet/minecraft/util/math/BlockPos;)"
                                    + "Lnet/minecraft/block/state/IBlockState;").equals(call.desc)) {
                render.instructions.insertBefore(call, list(
                        new InsnNode(Opcodes.SWAP),
                        new VarInsnNode(Opcodes.ALOAD, 1),
                        new VarInsnNode(Opcodes.ALOAD, 2),
                        new MethodInsnNode(Opcodes.INVOKESTATIC, CLIENT_HOOKS,
                                "modeledLiquidRenderAccess", "(Lnet/minecraft/world/IBlockAccess;"
                                        + "Lnet/minecraft/block/state/IBlockState;Lnet/minecraft/util/math/BlockPos;)"
                                        + "Lnet/minecraft/world/IBlockAccess;", false),
                        new InsnNode(Opcodes.SWAP)));
                render.instructions.insert(call, list(
                        new VarInsnNode(Opcodes.ALOAD, 3),
                        new VarInsnNode(Opcodes.ALOAD, 2),
                        new MethodInsnNode(Opcodes.INVOKESTATIC, CLIENT_HOOKS,
                                "extendedWaterloggedRenderState",
                                "(Lnet/minecraft/block/state/IBlockState;"
                                        + "Lnet/minecraft/world/IBlockAccess;"
                                        + "Lnet/minecraft/util/math/BlockPos;)"
                                        + "Lnet/minecraft/block/state/IBlockState;", false)));
                extended++;
            }
        }
        require(extended == 1, "Expected one dispatcher extended-state call, found " + extended);
        MethodNode damage = findMethodOptional(node, "renderBlockDamage", "func_175020_a",
                "(Lnet/minecraft/block/state/IBlockState;Lnet/minecraft/util/math/BlockPos;"
                        + "Lnet/minecraft/client/renderer/texture/TextureAtlasSprite;Lnet/minecraft/world/IBlockAccess;)V");
        if (damage != null) {
            for (AbstractInsnNode instruction : damage.instructions.toArray()) {
                if (!(instruction instanceof MethodInsnNode)) continue;
                MethodInsnNode call = (MethodInsnNode) instruction;
                if (!"net/minecraftforge/client/ForgeHooksClient".equals(call.owner)
                        || !"getDamageModel".equals(call.name)) continue;
                damage.instructions.insert(call, list(
                        new VarInsnNode(Opcodes.ALOAD, 1),
                        new VarInsnNode(Opcodes.ALOAD, 3),
                        new MethodInsnNode(Opcodes.INVOKESTATIC,
                                "xy177/farmersfuturedelight/client/model/StrawBedDamageModel", "project",
                                "(Lnet/minecraft/client/renderer/block/model/IBakedModel;"
                                        + "Lnet/minecraft/block/state/IBlockState;"
                                        + "Lnet/minecraft/client/renderer/texture/TextureAtlasSprite;)"
                                        + "Lnet/minecraft/client/renderer/block/model/IBakedModel;", false)));
            }
        }
        return write(node);
    }

    public static byte[] transformSavedFluidStack(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode load = findMethod(node, "loadFluidStackFromNBT", "loadFluidStackFromNBT",
                "(Lnet/minecraft/nbt/NBTTagCompound;)Lnet/minecraftforge/fluids/FluidStack;");
        for (AbstractInsnNode instruction : load.instructions.toArray()) {
            if (instruction instanceof MethodInsnNode) {
                MethodInsnNode call = (MethodInsnNode) instruction;
                if ("net/minecraft/nbt/NBTTagCompound".equals(call.owner)
                        && "(Ljava/lang/String;)Ljava/lang/String;".equals(call.desc)) {
                    load.instructions.insert(call, new MethodInsnNode(Opcodes.INVOKESTATIC,
                            "xy177/farmersfuturedelight/common/registry/FFDLegacyRoseGoldMigration", "normalizeFluidName",
                            "(Ljava/lang/String;)Ljava/lang/String;", false));
                    return write(node);
                }
            }
        }
        return basicClass;
    }

    public static byte[] transformBlockFluidRenderer(byte[] basicClass) {
        ClassNode node = read(basicClass);
        String waterRenderer = "xy177/farmersfuturedelight/client/ModernWaterRendering";
        MethodNode sprites = findMethod(node, "initAtlasSprites", "func_178268_a", "()V");
        int spriteLookups = 0;
        for (AbstractInsnNode instruction : sprites.instructions.toArray()) {
            if (!(instruction instanceof MethodInsnNode)) {
                continue;
            }
            MethodInsnNode call = (MethodInsnNode) instruction;
            if (("getAtlasSprite".equals(call.name) || "func_110572_b".equals(call.name))
                    && "(Ljava/lang/String;)Lnet/minecraft/client/renderer/texture/TextureAtlasSprite;"
                            .equals(call.desc)) {
                sprites.instructions.insertBefore(call, new MethodInsnNode(Opcodes.INVOKESTATIC,
                        waterRenderer, "waterTexture", "(Ljava/lang/String;)Ljava/lang/String;", false));
                spriteLookups++;
            }
        }
        require(spriteLookups >= 4, "Missing fluid renderer atlas sprite lookups");
        boolean fluidloggedRenderer = FFDCoreCompat.isFluidloggedRendererPluginPresent();
        int fluidStateReads = 0;
        for (MethodNode method : node.methods) {
            for (AbstractInsnNode instruction = method.instructions.getFirst();
                    instruction != null; instruction = instruction.getNext()) {
                if (!(instruction instanceof MethodInsnNode)) {
                    continue;
                }
                MethodInsnNode call = (MethodInsnNode) instruction;
                if (("getBlockState".equals(call.name) || "func_180495_p".equals(call.name))
                        && "net/minecraft/world/IBlockAccess".equals(call.owner)
                        && "(Lnet/minecraft/util/math/BlockPos;)"
                                .concat("Lnet/minecraft/block/state/IBlockState;")
                                .equals(call.desc)) {
                    call.setOpcode(Opcodes.INVOKESTATIC);
                    call.owner = CLIENT_HOOKS;
                    call.name = "fluidRenderState";
                    call.desc = "(Lnet/minecraft/world/IBlockAccess;"
                            + "Lnet/minecraft/util/math/BlockPos;)"
                            + "Lnet/minecraft/block/state/IBlockState;";
                    call.itf = false;
                    fluidStateReads++;
                } else if (("getMaterial".equals(call.name)
                        || "func_185904_a".equals(call.name))
                        && "()Lnet/minecraft/block/material/Material;".equals(call.desc)
                        && !(fluidloggedRenderer && ("getFluidHeight".equals(method.name)
                                || "func_178269_a".equals(method.name)))) {
                    call.setOpcode(Opcodes.INVOKESTATIC);
                    call.owner = CLIENT_HOOKS;
                    call.name = "renderedFluidMaterial";
                    call.desc = "(Lnet/minecraft/block/state/IBlockState;)"
                            + "Lnet/minecraft/block/material/Material;";
                    call.itf = false;
                } else if (("getValue".equals(call.name) || "func_177229_b".equals(call.name))
                        && "(Lnet/minecraft/block/properties/IProperty;)Ljava/lang/Comparable;"
                                .equals(call.desc)) {
                    call.setOpcode(Opcodes.INVOKESTATIC);
                    call.owner = GAMEPLAY_HOOKS;
                    call.name = "getLiquidLevelValue";
                    call.desc = "(Lnet/minecraft/block/state/IBlockState;"
                            + "Lnet/minecraft/block/properties/IProperty;)Ljava/lang/Comparable;";
                    call.itf = false;
                }
            }
        }
        require(fluidStateReads >= 2,
                "Expected fluid renderer block-state reads, patched " + fluidStateReads);
        MethodNode renderFluid = findMethod(node, "renderFluid", "func_178270_a",
                "(Lnet/minecraft/world/IBlockAccess;Lnet/minecraft/block/state/IBlockState;"
                        + "Lnet/minecraft/util/math/BlockPos;"
                        + "Lnet/minecraft/client/renderer/BufferBuilder;)Z");
        patchWaterTopFaceOcclusion(node, renderFluid);
        int colorLocal = -1;
        boolean optiFineFluidColor = false;
        for (AbstractInsnNode instruction = renderFluid.instructions.getFirst(); instruction != null;
                instruction = instruction.getNext()) {
            if (!(instruction instanceof MethodInsnNode)) {
                continue;
            }
            MethodInsnNode call = (MethodInsnNode) instruction;
            if (call.getOpcode() == Opcodes.INVOKESTATIC
                    && "net/optifine/CustomColors".equals(call.owner)
                    && "getFluidColor".equals(call.name)
                    && ("(Lnet/minecraft/world/IBlockAccess;"
                            + "Lnet/minecraft/block/state/IBlockState;"
                            + "Lnet/minecraft/util/math/BlockPos;"
                            + "Lnet/optifine/render/RenderEnv;)I").equals(call.desc)) {
                require(!optiFineFluidColor, "Multiple OptiFine fluid color lookups");
                optiFineFluidColor = true;
                renderFluid.instructions.insert(call, list(
                        new VarInsnNode(Opcodes.ALOAD, 1),
                        new VarInsnNode(Opcodes.ALOAD, 2),
                        new VarInsnNode(Opcodes.ALOAD, 3),
                        new MethodInsnNode(Opcodes.INVOKESTATIC, waterRenderer,
                                "renderedWaterColor", "(ILnet/minecraft/world/IBlockAccess;"
                                        + "Lnet/minecraft/block/state/IBlockState;"
                                        + "Lnet/minecraft/util/math/BlockPos;)I", false)));
            }
            if (call.getOpcode() == Opcodes.INVOKEVIRTUAL
                    && "net/minecraft/client/renderer/color/BlockColors".equals(call.owner)
                    && ("colorMultiplier".equals(call.name) || "func_186724_a".equals(call.name))
                    && ("(Lnet/minecraft/block/state/IBlockState;"
                            + "Lnet/minecraft/world/IBlockAccess;"
                            + "Lnet/minecraft/util/math/BlockPos;I)I").equals(call.desc)) {
                AbstractInsnNode store = nextReal(call);
                require(store instanceof VarInsnNode && store.getOpcode() == Opcodes.ISTORE,
                        "Missing fluid color local");
                require(colorLocal < 0, "Multiple fluid color locals");
                colorLocal = ((VarInsnNode) store).var;
                renderFluid.instructions.insert(call, list(
                        new VarInsnNode(Opcodes.ALOAD, 1),
                        new VarInsnNode(Opcodes.ALOAD, 2),
                        new VarInsnNode(Opcodes.ALOAD, 3),
                        new MethodInsnNode(Opcodes.INVOKESTATIC, waterRenderer,
                                "renderedWaterColor", "(ILnet/minecraft/world/IBlockAccess;"
                                        + "Lnet/minecraft/block/state/IBlockState;"
                                        + "Lnet/minecraft/util/math/BlockPos;)I", false)));
            }
        }
        if (optiFineFluidColor) {
            require(colorLocal < 0, "Mixed vanilla and OptiFine fluid color lookups");
            LOGGER.info("Preserved OptiFine fluid face colors with waterlogged material support");
            return write(node);
        }
        require(colorLocal >= 0, "Missing fluid color multiplier");

        int patched = 0;
        for (AbstractInsnNode instruction = renderFluid.instructions.getFirst(); instruction != null;
                instruction = instruction.getNext()) {
            if (!(instruction instanceof MethodInsnNode)) {
                continue;
            }
            MethodInsnNode call = (MethodInsnNode) instruction;
            if (call.getOpcode() != Opcodes.INVOKEVIRTUAL
                    || !"net/minecraft/client/renderer/BufferBuilder".equals(call.owner)
                    || !("color".equals(call.name) || "func_181666_a".equals(call.name))
                    || !"(FFFF)Lnet/minecraft/client/renderer/BufferBuilder;".equals(call.desc)) {
                continue;
            }
            AbstractInsnNode alpha = previousReal(call);
            AbstractInsnNode blue = previousReal(alpha);
            AbstractInsnNode green = previousReal(blue);
            AbstractInsnNode red = previousReal(green);
            if (!isFloatConstant(red, 0.5F) || !isFloatConstant(green, 0.5F)
                    || !isFloatConstant(blue, 0.5F) || !isFloatConstant(alpha, 1.0F)) {
                continue;
            }
            renderFluid.instructions.insert(red, fluidBottomColorHook(colorLocal, 16));
            renderFluid.instructions.insert(green, fluidBottomColorHook(colorLocal, 8));
            renderFluid.instructions.insert(blue, fluidBottomColorHook(colorLocal, 0));
            patched++;
        }
        require(patched == 4, "Expected four fluid bottom-face colors, patched " + patched);
        LOGGER.info("Patched modern water color on fluid bottom faces");
        return write(node);
    }

    public static void patchWaterTopFaceOcclusion(ClassNode node, MethodNode renderFluid) {
        int topFaceLocal = -1;
        int[] cornerHeights = new int[4];
        int cornerCount = 0;
        for (AbstractInsnNode instruction : renderFluid.instructions.toArray()) {
            if (instruction instanceof MethodInsnNode) {
                MethodInsnNode call = (MethodInsnNode) instruction;
                AbstractInsnNode store = nextReal(call);
                if (("shouldSideBeRendered".equals(call.name) || "func_185894_c".equals(call.name))
                        && previousReal(call) instanceof FieldInsnNode
                        && store instanceof VarInsnNode && store.getOpcode() == Opcodes.ISTORE) {
                    FieldInsnNode face = (FieldInsnNode) previousReal(call);
                    if ("net/minecraft/util/EnumFacing".equals(face.owner) && "UP".equals(face.name)) {
                        topFaceLocal = ((VarInsnNode) store).var;
                    }
                } else if (node.name.equals(call.owner)
                        && ("getFluidHeight".equals(call.name) || "func_178269_a".equals(call.name))
                        && store instanceof VarInsnNode && store.getOpcode() == Opcodes.FSTORE
                        && cornerCount < cornerHeights.length) {
                    cornerHeights[cornerCount++] = ((VarInsnNode) store).var;
                }
            } else if (instruction.getOpcode() == Opcodes.IFEQ && topFaceLocal >= 0
                    && cornerCount == cornerHeights.length) {
                AbstractInsnNode load = previousReal(instruction);
                if (!(load instanceof VarInsnNode) || load.getOpcode() != Opcodes.ILOAD
                        || ((VarInsnNode) load).var != topFaceLocal) {
                    continue;
                }
                InsnList occlusion = list(new VarInsnNode(Opcodes.ALOAD, 1),
                        new VarInsnNode(Opcodes.ALOAD, 2), new VarInsnNode(Opcodes.ALOAD, 3));
                for (int cornerHeight : cornerHeights) {
                    occlusion.add(new VarInsnNode(Opcodes.FLOAD, cornerHeight));
                }
                occlusion.add(new MethodInsnNode(Opcodes.INVOKESTATIC, CLIENT_HOOKS,
                        "waterTopFaceVisible", "(ZLnet/minecraft/world/IBlockAccess;"
                                + "Lnet/minecraft/block/state/IBlockState;"
                                + "Lnet/minecraft/util/math/BlockPos;FFFF)Z", false));
                renderFluid.instructions.insertBefore(instruction, occlusion);
                LOGGER.info("Patched water top-face occlusion");
                return;
            }
        }
        LOGGER.warn("Could not locate the water top-face branch in the active fluid renderer");
    }

    public static InsnList fluidBottomColorHook(int colorLocal, int shift) {
        return list(
                new VarInsnNode(Opcodes.ILOAD, colorLocal),
                new IntInsnNode(Opcodes.BIPUSH, shift),
                new VarInsnNode(Opcodes.ALOAD, 2),
                new MethodInsnNode(Opcodes.INVOKESTATIC, CLIENT_HOOKS,
                        "fluidBottomColorComponent",
                        "(FIILnet/minecraft/block/state/IBlockState;)F", false));
    }

    public static byte[] transformOptiFineClearWater(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode update = findMethod(node, "updateWaterOpacity", "updateWaterOpacity",
                "(Lnet/minecraft/client/settings/GameSettings;Lnet/minecraft/world/World;)V");
        int patched = 0;
        for (AbstractInsnNode instruction = update.instructions.getFirst(); instruction != null;
                instruction = instruction.getNext()) {
            if (instruction.getOpcode() == Opcodes.ICONST_3
                    && nextReal(instruction) instanceof VarInsnNode
                    && nextReal(instruction).getOpcode() == Opcodes.ISTORE) {
                update.instructions.set(instruction, new InsnNode(Opcodes.ICONST_1));
                patched++;
                break;
            }
        }
        require(patched == 1, "Missing OptiFine legacy water opacity");
        LOGGER.info("Preserved modern water opacity across OptiFine clear-water updates");
        return write(node);
    }

    public static byte[] transformOptiFineRenderChunkUtils(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode countBlocks = null;
        for (MethodNode method : node.methods) {
            if ("getCountBlocks".equals(method.name) && method.desc.endsWith(")I")) {
                require(countBlocks == null, "Multiple OptiFine RenderChunkUtils getCountBlocks methods");
                countBlocks = method;
            }
        }
        require(countBlocks != null, "Missing OptiFine RenderChunkUtils getCountBlocks method");
        int found = 0;
        int patched = 0;
        for (AbstractInsnNode instruction = countBlocks.instructions.getFirst(); instruction != null;
                instruction = instruction.getNext()) {
            if (instruction.getOpcode() != Opcodes.ISHR) {
                continue;
            }
            AbstractInsnNode four = previousReal(instruction);
            AbstractInsnNode getter = previousReal(four);
            if (!isPushFour(four) || !isBlockPosCoordinateGetter(getter)) {
                continue;
            }
            found++;
            if (found == 1) {
                countBlocks.instructions.insert(instruction, list(
                        new MethodInsnNode(Opcodes.INVOKESTATIC, CLIENT_HOOKS,
                                "storageIndexForClientSectionY", "(I)I", false)));
                patched++;
            }
        }
        require(found == 1 && patched == 1,
                "Expected one OptiFine RenderChunkUtils section lookup, found " + found
                        + ", patched " + patched);
        LOGGER.info("Patched OptiFine RenderChunkUtils section lookup");
        return write(node);
    }

    public static byte[] transformOptiFineShaderVertexBuilder(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode pushEntity = null;
        for (MethodNode method : node.methods) {
            if (!"pushEntity".equals(method.name) || (method.access & Opcodes.ACC_STATIC) == 0
                    || !isOptiFineShaderEntityPushDescriptor(method.desc)) {
                continue;
            }
            require(pushEntity == null, "Multiple OptiFine shader entity-state methods");
            pushEntity = method;
        }
        require(pushEntity != null, "Missing OptiFine shader entity-state method");
        MethodInsnNode blockAliasCall = null;
        for (AbstractInsnNode instruction = pushEntity.instructions.getFirst(); instruction != null;
                instruction = instruction.getNext()) {
            if (!(instruction instanceof MethodInsnNode)) {
                continue;
            }
            MethodInsnNode call = (MethodInsnNode) instruction;
            if (call.getOpcode() == Opcodes.INVOKESTATIC
                    && "net/optifine/shaders/BlockAliases".equals(call.owner)
                    && "(II)I".equals(call.desc)
                    && ("getBlockAliasId".equals(call.name)
                            || "getMappedBlockId".equals(call.name))) {
                require(blockAliasCall == null, "Multiple OptiFine shader block-alias lookups");
                blockAliasCall = call;
            }
        }
        require(blockAliasCall != null, "Missing OptiFine shader block-alias lookup");
        pushEntity.instructions.insertBefore(pushEntity.instructions.getFirst(), list(
                new VarInsnNode(Opcodes.ALOAD, 0),
                new MethodInsnNode(Opcodes.INVOKESTATIC, CLIENT_HOOKS,
                        "shaderWaterloggedState",
                        "(Lnet/minecraft/block/state/IBlockState;)"
                                + "Lnet/minecraft/block/state/IBlockState;", false),
                new VarInsnNode(Opcodes.ASTORE, 0)));
        pushEntity.instructions.insert(blockAliasCall, list(
                new VarInsnNode(Opcodes.ALOAD, 0),
                new InsnNode(Opcodes.SWAP),
                new MethodInsnNode(Opcodes.INVOKESTATIC, CLIENT_HOOKS,
                        "shaderBlockAlias",
                        "(Lnet/minecraft/block/state/IBlockState;I)I", false)));
        LOGGER.info("Patched OptiFine shader material identity and modded block aliases");
        return write(node);
    }

    public static boolean isOptiFineShaderEntityPushDescriptor(String desc) {
        return "(Lawt;Let;Lamy;Lbuk;)V".equals(desc)
                || ("(Lnet/minecraft/block/state/IBlockState;"
                        + "Lnet/minecraft/util/math/BlockPos;"
                        + "Lnet/minecraft/world/IBlockAccess;"
                        + "Lnet/minecraft/client/renderer/BufferBuilder;)V").equals(desc);
    }

    public static byte[] transformHwylaBlockHud(byte[] basicClass) {
        ClassNode node = read(basicClass);
        require("mcp/mobius/waila/addons/core/HUDHandlerBlocks".equals(node.name),
                "Unexpected HWYLA block HUD class");
        String descriptor = "(Lnet/minecraft/item/ItemStack;Ljava/util/List;"
                + "Lmcp/mobius/waila/api/IWailaDataAccessor;"
                + "Lmcp/mobius/waila/api/IWailaConfigHandler;)Ljava/util/List;";
        patchHwylaLiquidCheck(findMethod(node, "getWailaHead", "getWailaHead", descriptor));
        patchHwylaLiquidCheck(findMethod(node, "getWailaTail", "getWailaTail", descriptor));
        MethodNode body = findMethod(node, "getWailaBody", "getWailaBody", descriptor);
        LabelNode vanilla = new LabelNode();
        body.instructions.insert(list(new VarInsnNode(Opcodes.ALOAD, 3),
                new MethodInsnNode(Opcodes.INVOKEINTERFACE, "mcp/mobius/waila/api/IWailaDataAccessor",
                        "getTileEntity", "()Lnet/minecraft/tileentity/TileEntity;", true),
                new TypeInsnNode(Opcodes.INSTANCEOF,
                        "xy177/farmersfuturedelight/common/tile/TileEntityBeehive"),
                new JumpInsnNode(Opcodes.IFEQ, vanilla), new VarInsnNode(Opcodes.ALOAD, 2),
                new VarInsnNode(Opcodes.ALOAD, 3),
                new MethodInsnNode(Opcodes.INVOKEINTERFACE, "mcp/mobius/waila/api/IWailaDataAccessor",
                        "getNBTData", "()Lnet/minecraft/nbt/NBTTagCompound;", true),
                new MethodInsnNode(Opcodes.INVOKESTATIC,
                        "xy177/farmersfuturedelight/common/compat/FFDProbeCompat", "wailaBeehive",
                        "(Ljava/util/List;Lnet/minecraft/nbt/NBTTagCompound;)Ljava/util/List;", false),
                new InsnNode(Opcodes.POP), vanilla, new FrameNode(Opcodes.F_SAME, 0, null, 0, null)));
        MethodNode nbt = new MethodNode(Opcodes.ACC_PUBLIC, "getNBTData",
                "(Lnet/minecraft/entity/player/EntityPlayerMP;Lnet/minecraft/tileentity/TileEntity;"
                        + "Lnet/minecraft/nbt/NBTTagCompound;Lnet/minecraft/world/World;"
                        + "Lnet/minecraft/util/math/BlockPos;)Lnet/minecraft/nbt/NBTTagCompound;", null, null);
        nbt.instructions.add(list(new VarInsnNode(Opcodes.ALOAD, 2), new VarInsnNode(Opcodes.ALOAD, 3),
                new MethodInsnNode(Opcodes.INVOKESTATIC,
                        "xy177/farmersfuturedelight/common/compat/FFDProbeCompat", "wailaBeehiveData",
                        "(Lnet/minecraft/tileentity/TileEntity;Lnet/minecraft/nbt/NBTTagCompound;)Lnet/minecraft/nbt/NBTTagCompound;", false),
                new InsnNode(Opcodes.ARETURN)));
        node.methods.add(nbt);
        LOGGER.info("Patched HWYLA labels for FFD waterlogged blocks and beehive information");
        return write(node);
    }

    public static void patchHwylaLiquidCheck(MethodNode method) {
        MethodInsnNode isLiquid = null;
        for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null;
                instruction = instruction.getNext()) {
            if (!(instruction instanceof MethodInsnNode)) {
                continue;
            }
            MethodInsnNode call = (MethodInsnNode) instruction;
            if (call.getOpcode() == Opcodes.INVOKEVIRTUAL
                    && "net/minecraft/block/material/Material".equals(call.owner)
                    && "()Z".equals(call.desc)
                    && ("isLiquid".equals(call.name) || "func_76224_d".equals(call.name))) {
                require(isLiquid == null, "Multiple HWYLA liquid checks in " + method.name);
                isLiquid = call;
            }
        }
        require(isLiquid != null, "Missing HWYLA liquid check in " + method.name);
        method.instructions.insert(isLiquid, list(
                new VarInsnNode(Opcodes.ALOAD, 3),
                new MethodInsnNode(Opcodes.INVOKEINTERFACE,
                        "mcp/mobius/waila/api/IWailaDataAccessor", "getBlockState",
                        "()Lnet/minecraft/block/state/IBlockState;", true),
                new MethodInsnNode(Opcodes.INVOKESTATIC, CLIENT_HOOKS,
                        "hwylaTreatAsLiquid",
                        "(ZLnet/minecraft/block/state/IBlockState;)Z", false)));
    }

    public static byte[] transformRenderChunk(byte[] basicClass) {
        ClassNode node = read(basicClass);
        patchChunkFade(node);
        for (MethodNode method : node.methods) {
            for (AbstractInsnNode instruction = method.instructions.getFirst();
                    instruction != null; instruction = instruction.getNext()) {
                if (!(instruction instanceof MethodInsnNode)) {
                    continue;
                }
                MethodInsnNode call = (MethodInsnNode) instruction;
                if ("canRenderInLayer".equals(call.name)
                        && "(Lnet/minecraft/block/state/IBlockState;"
                                .concat("Lnet/minecraft/util/BlockRenderLayer;)Z")
                                .equals(call.desc)) {
                    call.setOpcode(Opcodes.INVOKESTATIC);
                    call.owner = CLIENT_HOOKS;
                    call.name = "canRenderWaterloggedBlockLayer";
                    call.desc = "(Lnet/minecraft/block/Block;"
                            + "Lnet/minecraft/block/state/IBlockState;"
                            + "Lnet/minecraft/util/BlockRenderLayer;)Z";
                    call.itf = false;
                }
            }
        }
        MethodNode preRender = findMethodOptional(node, "preRenderBlocks", "func_178573_a",
                "(Lnet/minecraft/client/renderer/BufferBuilder;"
                        + "Lnet/minecraft/util/math/BlockPos;)V");
        if (preRender == null) {
            preRender = findMethodOptional(node, "a", "a", "(Lbuk;Let;)V");
        }
        if (preRender == null || !callsOptiFineRenderRegions(preRender)) {
            return write(node);
        }

        int alignedCoordinates = 0;
        int patchedY = 0;
        for (AbstractInsnNode instruction = preRender.instructions.getFirst(); instruction != null;
                instruction = instruction.getNext()) {
            if (instruction.getOpcode() != Opcodes.ISHL) {
                continue;
            }
            AbstractInsnNode shiftBits = previousReal(instruction);
            AbstractInsnNode shiftRight = previousReal(shiftBits);
            if (!(shiftBits instanceof VarInsnNode) || shiftBits.getOpcode() != Opcodes.ILOAD
                    || shiftRight == null || shiftRight.getOpcode() != Opcodes.ISHR) {
                continue;
            }
            alignedCoordinates++;
            if (alignedCoordinates == 2) {
                preRender.instructions.insert(instruction, list(
                        new InsnNode(Opcodes.POP),
                        new InsnNode(Opcodes.ICONST_0)));
                patchedY++;
            }
        }
        require(alignedCoordinates == 3 && patchedY == 1,
                "Expected three OptiFine render-region coordinate alignments, found "
                        + alignedCoordinates + ", patched Y " + patchedY);
        LOGGER.info("Patched OptiFine render-region Y origin for extended-height sections");
        return write(node);
    }

    public static void patchChunkFade(ClassNode node) {
        String fade = "xy177/farmersfuturedelight/client/ModernChunkFade";
        String field = "ffd$uploadTime";
        node.interfaces.add(fade + "$UploadTime");
        node.fields.add(new FieldNode(Opcodes.ACC_PRIVATE | Opcodes.ACC_VOLATILE, field, "J", null, null));

        MethodNode getter = new MethodNode(Opcodes.ACC_PUBLIC, "ffd$getUploadTime", "()J", null, null);
        getter.instructions.add(list(new VarInsnNode(Opcodes.ALOAD, 0),
                new FieldInsnNode(Opcodes.GETFIELD, node.name, field, "J"), new InsnNode(Opcodes.LRETURN)));
        node.methods.add(getter);

        MethodNode upload = findMethod(node, "setCompiledChunk", "func_178580_a",
                "(Lnet/minecraft/client/renderer/chunk/CompiledChunk;)V");
        for (AbstractInsnNode instruction : upload.instructions.toArray()) {
            if (instruction.getOpcode() == Opcodes.RETURN) {
                upload.instructions.insertBefore(instruction, list(new VarInsnNode(Opcodes.ALOAD, 0),
                        new InsnNode(Opcodes.DUP),
                        new FieldInsnNode(Opcodes.GETFIELD, node.name, field, "J"),
                        new MethodInsnNode(Opcodes.INVOKESTATIC, fade, "firstUpload", "(J)J", false),
                        new FieldInsnNode(Opcodes.PUTFIELD, node.name, field, "J")));
            }
        }
        MethodNode move = findMethod(node, "setPosition", "func_189562_a", "(III)V");
        MethodNode stop = findMethod(node, "stopCompileTask", "func_178585_h", "()V");
        for (AbstractInsnNode instruction : move.instructions.toArray()) {
            if (instruction instanceof MethodInsnNode && stop.name.equals(((MethodInsnNode) instruction).name)
                    && stop.desc.equals(((MethodInsnNode) instruction).desc)) {
                move.instructions.insert(instruction, list(new VarInsnNode(Opcodes.ALOAD, 0),
                        new InsnNode(Opcodes.LCONST_0), new FieldInsnNode(Opcodes.PUTFIELD, node.name, field, "J")));
                return;
            }
        }
        require(false, "Missing RenderChunk compile reset on position change");
    }

    public static boolean callsOptiFineRenderRegions(MethodNode method) {
        int calls = 0;
        for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null;
                instruction = instruction.getNext()) {
            if (!(instruction instanceof MethodInsnNode)) {
                continue;
            }
            MethodInsnNode call = (MethodInsnNode) instruction;
            if (call.getOpcode() == Opcodes.INVOKESTATIC && "Config".equals(call.owner)
                    && "isRenderRegions".equals(call.name) && "()Z".equals(call.desc)) {
                calls++;
            }
        }
        require(calls <= 1, "Multiple OptiFine render-region checks in " + method.name);
        return calls == 1;
    }

    public static void patchRenderGlobalEntityHeightBounds(MethodNode method, String owner,
            String worldField) {
        int minPatched = 0;
        int maxPatched = 0;
        for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null;) {
            AbstractInsnNode next = instruction.getNext();
            AbstractInsnNode previous = previousReal(instruction);
            if (instruction.getOpcode() == Opcodes.DCONST_0 && isEntityPosYField(previous)) {
                method.instructions.insertBefore(instruction, loadClientWorldAndCall(owner, worldField,
                        HOOKS, "minY", "(Lnet/minecraft/world/World;)I", Opcodes.I2D));
                method.instructions.remove(instruction);
                minPatched++;
            } else if (instruction instanceof LdcInsnNode
                    && Double.valueOf(256.0D).equals(((LdcInsnNode) instruction).cst)
                    && isEntityPosYField(previous)) {
                method.instructions.insertBefore(instruction, loadClientWorldAndCall(owner, worldField,
                        HOOKS, "maxYExclusive", "(Lnet/minecraft/world/World;)I", Opcodes.I2D));
                method.instructions.remove(instruction);
                maxPatched++;
            }
            instruction = next;
        }
        require(minPatched == 1 && maxPatched == 1,
                "Expected one RenderGlobal entity min/max height pair, patched "
                        + minPatched + "/" + maxPatched);
    }

    public static boolean isEntityPosYField(AbstractInsnNode instruction) {
        if (!(instruction instanceof FieldInsnNode)) {
            return false;
        }
        FieldInsnNode field =
                (FieldInsnNode) instruction;
        return field.getOpcode() == Opcodes.GETFIELD && "D".equals(field.desc)
                && ("posY".equals(field.name) || "field_70163_u".equals(field.name));
    }

    public static InsnList loadClientWorldAndCall(String owner, String worldField, String hookOwner,
            String hookName, String hookDesc, int conversionOpcode) {
        return list(
                new VarInsnNode(Opcodes.ALOAD, 0),
                new FieldInsnNode(Opcodes.GETFIELD, owner, worldField,
                        "Lnet/minecraft/client/multiplayer/WorldClient;"),
                new MethodInsnNode(Opcodes.INVOKESTATIC, hookOwner, hookName, hookDesc, false),
                new InsnNode(conversionOpcode));
    }

    public static void patchRenderGlobalFallbackLayers(ClassNode node, String worldField) {
        MethodNode setupTerrain = findMethod(node, "setupTerrain", "func_174970_a",
                "(Lnet/minecraft/entity/Entity;DLnet/minecraft/client/renderer/culling/ICamera;IZ)V");
        AbstractInsnNode top = null;
        for (AbstractInsnNode instruction = setupTerrain.instructions.getFirst(); instruction != null;
                instruction = instruction.getNext()) {
            if (instruction instanceof IntInsnNode && ((IntInsnNode) instruction).operand == 248) {
                require(top == null, "Multiple RenderGlobal fallback top constants");
                top = instruction;
            }
        }
        require(top != null, "Missing RenderGlobal fallback top constant");
        AbstractInsnNode bottom = nextReal(top);
        while (bottom != null && (!(bottom instanceof IntInsnNode)
                || ((IntInsnNode) bottom).operand != 8)) {
            bottom = nextReal(bottom);
        }
        require(bottom != null, "Missing RenderGlobal fallback bottom constant");
        setupTerrain.instructions.insertBefore(top, clientWorldHook(node.name, worldField,
                "topRenderSectionCenter", "(Lnet/minecraft/world/World;)I"));
        setupTerrain.instructions.remove(top);
        setupTerrain.instructions.insertBefore(bottom, clientWorldHook(node.name, worldField,
                "bottomRenderSectionCenter", "(Lnet/minecraft/world/World;)I"));
        setupTerrain.instructions.remove(bottom);
    }

    public static void patchWorldBorderHeight(ClassNode node, String worldField) {
        MethodNode method = findMethod(node, "renderWorldBorder", "func_180449_a",
                "(Lnet/minecraft/entity/Entity;F)V");
        int topPatched = 0;
        int bottomPatched = 0;
        int texturePatched = 0;
        for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null;) {
            AbstractInsnNode next = instruction.getNext();
            if (instruction instanceof LdcInsnNode
                    && Double.valueOf(256.0D).equals(((LdcInsnNode) instruction).cst)) {
                method.instructions.insertBefore(instruction, clientWorldHook(node.name, worldField,
                        "worldBorderTop", "(Lnet/minecraft/world/World;)D"));
                method.instructions.remove(instruction);
                topPatched++;
            } else if (instruction.getOpcode() == Opcodes.DCONST_0 && bottomPatched < 8) {
                method.instructions.insertBefore(instruction, clientWorldHook(node.name, worldField,
                        "worldBorderBottom", "(Lnet/minecraft/world/World;)D"));
                method.instructions.remove(instruction);
                bottomPatched++;
            } else if (instruction instanceof LdcInsnNode
                    && Float.valueOf(128.0F).equals(((LdcInsnNode) instruction).cst)) {
                method.instructions.insertBefore(instruction, clientWorldHook(node.name, worldField,
                        "worldBorderTextureSpan", "(Lnet/minecraft/world/World;)F"));
                method.instructions.remove(instruction);
                texturePatched++;
            }
            instruction = next;
        }
        require(topPatched == 8 && bottomPatched == 8 && texturePatched == 9,
                "Unexpected world-border height constants: top=" + topPatched + ", bottom="
                        + bottomPatched + ", texture=" + texturePatched);
    }

    public static InsnList clientWorldHook(String owner, String worldField, String hookName,
            String hookDesc) {
        return list(
                new VarInsnNode(Opcodes.ALOAD, 0),
                new FieldInsnNode(Opcodes.GETFIELD, owner, worldField,
                        "Lnet/minecraft/client/multiplayer/WorldClient;"),
                new MethodInsnNode(Opcodes.INVOKESTATIC, CLIENT_HOOKS, hookName, hookDesc, false));
    }

    public static void patchBlockPosLowerBound(MethodNode method, String owner, String worldField) {
        int patched = 0;
        for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null;
                instruction = instruction.getNext()) {
            if (!(instruction instanceof MethodInsnNode)) {
                continue;
            }
            MethodInsnNode call = (MethodInsnNode) instruction;
            if (!"net/minecraft/util/math/BlockPos".equals(call.owner)
                    || !"()I".equals(call.desc)
                    || !("getY".equals(call.name) || "func_177956_o".equals(call.name))) {
                continue;
            }
            AbstractInsnNode jumpNode = nextReal(instruction);
            if (!(jumpNode instanceof JumpInsnNode)
                    || jumpNode.getOpcode() != Opcodes.IFLT) {
                continue;
            }
            method.instructions.insertBefore(jumpNode, list(
                    new VarInsnNode(Opcodes.ALOAD, 0),
                    new FieldInsnNode(Opcodes.GETFIELD, owner, worldField,
                            "Lnet/minecraft/world/WorldServer;"),
                    new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "minY",
                            "(Lnet/minecraft/world/World;)I", false)));
            ((JumpInsnNode) jumpNode).setOpcode(Opcodes.IF_ICMPLT);
            patched++;
        }
        require(patched == 1, "Expected one portal BlockPos lower bound, patched " + patched);
    }

    public static void patchPortalVerticalSearch(MethodNode method, String owner, String worldField) {
        IntOpenHashSet heightLocals = new IntOpenHashSet(2);
        for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null;
                instruction = instruction.getNext()) {
            if (!(instruction instanceof MethodInsnNode)) {
                continue;
            }
            MethodInsnNode call = (MethodInsnNode) instruction;
            if (!("getActualHeight".equals(call.name) || "func_72940_L".equals(call.name))
                    || !"()I".equals(call.desc)) {
                continue;
            }
            AbstractInsnNode one = nextReal(instruction);
            AbstractInsnNode subtract = nextReal(one);
            AbstractInsnNode store = nextReal(subtract);
            if (one != null && one.getOpcode() == Opcodes.ICONST_1
                    && subtract != null && subtract.getOpcode() == Opcodes.ISUB
                    && store instanceof VarInsnNode && store.getOpcode() == Opcodes.ISTORE) {
                heightLocals.add(((VarInsnNode) store).var);
            }
        }
        require(!heightLocals.isEmpty() && heightLocals.size() <= 2,
                "Expected one or two reused portal vertical search locals, found "
                        + heightLocals.size());

        int patched = 0;
        for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null;
                instruction = instruction.getNext()) {
            if (!(instruction instanceof VarInsnNode) || instruction.getOpcode() != Opcodes.ILOAD
                    || !heightLocals.contains(((VarInsnNode) instruction).var)) {
                continue;
            }
            AbstractInsnNode jumpNode = nextReal(instruction);
            if (!(jumpNode instanceof JumpInsnNode)
                    || (jumpNode.getOpcode() != Opcodes.IFLT && jumpNode.getOpcode() != Opcodes.IFLE)) {
                continue;
            }
            int replacementOpcode = jumpNode.getOpcode() == Opcodes.IFLT
                    ? Opcodes.IF_ICMPLT : Opcodes.IF_ICMPLE;
            method.instructions.insertBefore(jumpNode, list(
                    new VarInsnNode(Opcodes.ALOAD, 0),
                    new FieldInsnNode(Opcodes.GETFIELD, owner, worldField,
                            "Lnet/minecraft/world/WorldServer;"),
                    new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "minY",
                            "(Lnet/minecraft/world/World;)I", false)));
            ((JumpInsnNode) jumpNode).setOpcode(replacementOpcode);
            patched++;
        }
        require(patched == 4, "Expected four portal lower-bound checks, patched " + patched);
    }

    public static void patchRenderGlobalEntitySection(MethodNode method) {
        int patched = 0;
        for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null;
                instruction = instruction.getNext()) {
            if (!(instruction instanceof MethodInsnNode)) {
                continue;
            }
            MethodInsnNode call = (MethodInsnNode) instruction;
            if (!"net/minecraft/world/chunk/Chunk".equals(call.owner)
                    || !"()[Lnet/minecraft/util/ClassInheritanceMultiMap;".equals(call.desc)) {
                continue;
            }
            AbstractInsnNode chunkLoad = previousReal(instruction);
            require(chunkLoad instanceof VarInsnNode && chunkLoad.getOpcode() == Opcodes.ALOAD,
                    "Missing RenderGlobal chunk local before entity-list access");
            int chunkVar = ((VarInsnNode) chunkLoad).var;
            for (AbstractInsnNode cursor = instruction.getNext(), end = advance(instruction, 14);
                    cursor != null && cursor != end; cursor = cursor.getNext()) {
                if (cursor.getOpcode() != Opcodes.IDIV) {
                    continue;
                }
                AbstractInsnNode divisor = previousReal(cursor);
                AbstractInsnNode after = nextReal(cursor);
                if (divisor instanceof IntInsnNode && divisor.getOpcode() == Opcodes.BIPUSH
                        && ((IntInsnNode) divisor).operand == 16
                        && after != null && after.getOpcode() == Opcodes.AALOAD) {
                    method.instructions.insert(cursor, list(
                            new VarInsnNode(Opcodes.ALOAD, chunkVar),
                            new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "entitySectionIndexForChunk",
                                    "(ILnet/minecraft/world/chunk/Chunk;)I", false)));
                    patched++;
                    break;
                }
            }
        }
        require(patched == 1, "Expected one RenderGlobal entity-section lookup, patched " + patched);
    }

    public static byte[] transformAnvilChunkLoader(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode method = findMethod(node, "readChunkFromNBT", "func_75823_a",
                "(Lnet/minecraft/world/World;Lnet/minecraft/nbt/NBTTagCompound;)Lnet/minecraft/world/chunk/Chunk;");
        int allocations = 0;
        int assignments = 0;
        for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null;) {
            AbstractInsnNode next = instruction.getNext();
            if (instruction instanceof IntInsnNode && instruction.getOpcode() == Opcodes.BIPUSH
                    && ((IntInsnNode) instruction).operand == 16 && next != null
                    && next.getOpcode() == Opcodes.ANEWARRAY
                    && STORAGE.equals(((TypeInsnNode) next).desc)) {
                InsnList replacement = new InsnList();
                replacement.add(new VarInsnNode(Opcodes.ALOAD, 1));
                replacement.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "sectionCount",
                        "(Lnet/minecraft/world/World;)I", false));
                method.instructions.insertBefore(instruction, replacement);
                method.instructions.remove(instruction);
                allocations++;
                instruction = next;
                continue;
            }
            if (instruction.getOpcode() == Opcodes.ILOAD && instruction instanceof VarInsnNode
                    && ((VarInsnNode) instruction).var == 12 && next != null
                    && next.getOpcode() == Opcodes.ALOAD && next instanceof VarInsnNode
                    && ((VarInsnNode) next).var == 13 && next.getNext() != null
                    && next.getNext().getOpcode() == Opcodes.AASTORE) {
                InsnList mapping = new InsnList();
                mapping.add(new VarInsnNode(Opcodes.ALOAD, 1));
                mapping.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "storageIndexForSectionY",
                        "(ILnet/minecraft/world/World;)I", false));
                method.instructions.insert(instruction, mapping);
                assignments++;
            }
            instruction = next;
        }
        require(allocations == 1, "Expected one Anvil section-array allocation, patched " + allocations);
        require(assignments == 1, "Expected one Anvil section assignment, patched " + assignments);
        LOGGER.info("Patched Anvil chunk section loading");
        return write(node);
    }

    public static byte[] transformChunkPacket(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode constructor = findMethod(node, "<init>", "<init>",
                "(Lnet/minecraft/world/chunk/Chunk;I)V");
        AbstractInsnNode superCall = null;
        for (AbstractInsnNode instruction = constructor.instructions.getFirst(); instruction != null;
                instruction = instruction.getNext()) {
            if (instruction.getOpcode() == Opcodes.INVOKESPECIAL
                    && instruction instanceof MethodInsnNode
                    && "java/lang/Object".equals(((MethodInsnNode) instruction).owner)
                    && "<init>".equals(((MethodInsnNode) instruction).name)) {
                superCall = instruction;
                break;
            }
        }
        require(superCall != null, "Missing SPacketChunkData super constructor call");
        InsnList normalize = list(
                new VarInsnNode(Opcodes.ALOAD, 1),
                new VarInsnNode(Opcodes.ILOAD, 2),
                new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "normalizeSectionMask",
                        "(Lnet/minecraft/world/chunk/Chunk;I)I", false),
                new VarInsnNode(Opcodes.ISTORE, 2));
        constructor.instructions.insert(superCall, normalize);

        int fullMasks = 0;
        int tileSections = 0;
        int chunkFrames = 0;
        int repairedChunkFrames = 0;
        for (AbstractInsnNode instruction = constructor.instructions.getFirst(); instruction != null;) {
            AbstractInsnNode next = instruction.getNext();
            if (instruction instanceof FrameNode) {
                FrameNode frame = (FrameNode) instruction;
                if (frame.type == Opcodes.F_FULL && frame.local != null && frame.local.size() >= 5
                        && node.name.equals(frame.local.get(0))
                        && "java/util/Iterator".equals(frame.local.get(4))) {
                    Object chunkLocal = frame.local.get(1);
                    require(Opcodes.TOP.equals(chunkLocal)
                                    || "net/minecraft/world/chunk/Chunk".equals(chunkLocal),
                            "Unexpected SPacketChunkData chunk-local frame " + chunkLocal);
                    if (Opcodes.TOP.equals(chunkLocal)) {
                        frame.local.set(1, "net/minecraft/world/chunk/Chunk");
                        repairedChunkFrames++;
                    }
                    chunkFrames++;
                }
            }
            if (instruction instanceof LdcInsnNode
                    && Integer.valueOf(65535).equals(((LdcInsnNode) instruction).cst)) {
                InsnList replacement = list(
                        new VarInsnNode(Opcodes.ALOAD, 1),
                        new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "fullSectionMask",
                                "(Lnet/minecraft/world/chunk/Chunk;)I", false));
                constructor.instructions.insertBefore(instruction, replacement);
                constructor.instructions.remove(instruction);
                fullMasks++;
                instruction = next;
                continue;
            }
            if (instruction.getOpcode() == Opcodes.ICONST_4 && next != null
                    && next.getOpcode() == Opcodes.ISHR) {
                AbstractInsnNode after = next.getNext();
                InsnList replacement = list(
                        new VarInsnNode(Opcodes.ALOAD, 1),
                        new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "storageIndexForChunk",
                                "(ILnet/minecraft/world/chunk/Chunk;)I", false));
                constructor.instructions.insertBefore(instruction, replacement);
                constructor.instructions.remove(next);
                constructor.instructions.remove(instruction);
                tileSections++;
                instruction = after;
                continue;
            }
            instruction = next;
        }
        require(fullMasks == 1, "Expected one SPacketChunkData full mask, patched " + fullMasks);
        require(tileSections == 1, "Expected one SPacketChunkData tile section, patched " + tileSections);
        require(chunkFrames >= 1,
                "Expected an SPacketChunkData chunk-local frame, found " + chunkFrames);
        require(repairedChunkFrames <= 1,
                "Expected at most one SPacketChunkData chunk-local repair, patched " + repairedChunkFrames);
        LOGGER.info("Patched full chunk packet for 24 sections");
        return write(node);
    }

    public static void patchChunkPacketRead(ClassNode node) {
        MethodNode method = findMethodOptional(node, "read", "func_186033_a",
                "(Lnet/minecraft/network/PacketBuffer;IZ)V");
        if (method == null) {
            return;
        }
        int patched = 0;
        for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null;) {
            AbstractInsnNode shift = instruction.getNext();
            AbstractInsnNode after = shift == null ? null : shift.getNext();
            if (instruction.getOpcode() == Opcodes.ICONST_4 && shift != null
                    && shift.getOpcode() == Opcodes.ISHL && after != null
                    && after.getOpcode() == Opcodes.ILOAD) {
                InsnList replacement = list(
                        new VarInsnNode(Opcodes.ALOAD, 0),
                        new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "sectionBaseYForChunkIndex",
                                "(ILnet/minecraft/world/chunk/Chunk;)I", false));
                method.instructions.insertBefore(instruction, replacement);
                method.instructions.remove(shift);
                method.instructions.remove(instruction);
                patched++;
                instruction = after;
                continue;
            }
            instruction = instruction.getNext();
        }
        require(patched == 1, "Expected one Chunk packet section base, patched " + patched);
    }

    public static void patchChunkEntitySections(ClassNode node) {
        MethodNode addEntity = findMethod(node, "addEntity", "func_76612_a",
                "(Lnet/minecraft/entity/Entity;)V");
        int floorCalls = 0;
        int mapped = 0;
        for (AbstractInsnNode instruction = addEntity.instructions.getFirst(); instruction != null;
                instruction = instruction.getNext()) {
            if (instruction.getOpcode() == Opcodes.INVOKESTATIC && instruction instanceof MethodInsnNode) {
                MethodInsnNode call = (MethodInsnNode) instruction;
                if ("net/minecraft/util/math/MathHelper".equals(call.owner)
                        && "(D)I".equals(call.desc)) {
                    floorCalls++;
                    if (floorCalls == 3) {
                        addEntity.instructions.insert(instruction, list(
                                new VarInsnNode(Opcodes.ALOAD, 0),
                                new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "entitySectionIndexForChunk",
                                        "(ILnet/minecraft/world/chunk/Chunk;)I", false)));
                        mapped++;
                    }
                }
            }
        }
        require(mapped == 1, "Expected one Chunk entity section mapping, patched " + mapped);

        replace(findMethod(node, "getEntitiesWithinAABBForEntity", "func_177414_a",
                "(Lnet/minecraft/entity/Entity;Lnet/minecraft/util/math/AxisAlignedBB;Ljava/util/List;Lcom/google/common/base/Predicate;)V"),
                list(
                        new VarInsnNode(Opcodes.ALOAD, 0),
                        new VarInsnNode(Opcodes.ALOAD, 1),
                        new VarInsnNode(Opcodes.ALOAD, 2),
                        new VarInsnNode(Opcodes.ALOAD, 3),
                        new VarInsnNode(Opcodes.ALOAD, 4),
                        new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "getEntitiesWithinAABBForEntity",
                                "(Lnet/minecraft/world/chunk/Chunk;Lnet/minecraft/entity/Entity;Lnet/minecraft/util/math/AxisAlignedBB;Ljava/util/List;Lcom/google/common/base/Predicate;)V",
                                false),
                        new InsnNode(Opcodes.RETURN)));
        patchEntityQuerySections(findMethod(node, "getEntitiesOfTypeWithinAABB", "func_177430_a",
                "(Ljava/lang/Class;Lnet/minecraft/util/math/AxisAlignedBB;Ljava/util/List;Lcom/google/common/base/Predicate;)V"),
                -1, 1);
    }

    public static byte[] transformUniversalTweaksEntityQuery(byte[] basicClass) {
        ClassNode node = read(basicClass);
        MethodNode method = findMethod(node, "getEntitiesWithinAABBForEntity", "getEntitiesWithinAABBForEntity",
                "(Lnet/minecraft/world/chunk/Chunk;Lnet/minecraft/entity/Entity;Lnet/minecraft/util/math/AxisAlignedBB;Ljava/util/List;Lcom/google/common/base/Predicate;D)V");
        for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null;
                instruction = instruction.getNext()) {
            if (instruction instanceof MethodInsnNode
                    && "()[Lnet/minecraft/util/ClassInheritanceMultiMap;".equals(((MethodInsnNode) instruction).desc)) {
                AbstractInsnNode store = nextReal(instruction);
                require(store instanceof VarInsnNode && store.getOpcode() == Opcodes.ASTORE,
                        "Expected Universal Tweaks entity-section array local");
                patchEntityQuerySections(method, ((VarInsnNode) store).var, 2);
                return write(node);
            }
        }
        throw new IllegalStateException("Missing Universal Tweaks entity-section array");
    }

    public static void patchEntityQuerySections(MethodNode method, int arrayLocal, int expectedArrayReads) {
        int clamps = 0;
        int arrayReads = 0;
        for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null;) {
            AbstractInsnNode next = instruction.getNext();
            if (instruction instanceof MethodInsnNode) {
                MethodInsnNode call = (MethodInsnNode) instruction;
                if (call.getOpcode() == Opcodes.INVOKESTATIC && "(III)I".equals(call.desc)
                        && "net/minecraft/util/math/MathHelper".equals(call.owner)
                        && ("clamp".equals(call.name) || "func_76125_a".equals(call.name))) {
                    method.instructions.insertBefore(call, new VarInsnNode(Opcodes.ALOAD, 0));
                    method.instructions.set(call, new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS,
                            "clampEntityQuerySection", "(IIILnet/minecraft/world/chunk/Chunk;)I", false));
                    clamps++;
                }
            } else if (instruction.getOpcode() == Opcodes.AALOAD) {
                AbstractInsnNode index = previousReal(instruction);
                AbstractInsnNode array = previousReal(index);
                boolean entityArray = arrayLocal < 0
                        ? array instanceof FieldInsnNode && array.getOpcode() == Opcodes.GETFIELD
                                && "[Lnet/minecraft/util/ClassInheritanceMultiMap;".equals(((FieldInsnNode) array).desc)
                        : array instanceof VarInsnNode && array.getOpcode() == Opcodes.ALOAD
                                && ((VarInsnNode) array).var == arrayLocal;
                if (entityArray && index instanceof VarInsnNode && index.getOpcode() == Opcodes.ILOAD) {
                    method.instructions.insertBefore(instruction, list(
                            new VarInsnNode(Opcodes.ALOAD, 0),
                            new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "entitySectionIndexForChunk",
                                    "(ILnet/minecraft/world/chunk/Chunk;)I", false)));
                    arrayReads++;
                }
            }
            instruction = next;
        }
        require(clamps == 2 && arrayReads == expectedArrayReads,
                "Expected two entity query clamps and " + expectedArrayReads + " section reads in "
                        + method.name + ", found " + clamps + " and " + arrayReads);
    }

    public static void patchViewFrustumCount(ClassNode node, String worldField) {
        MethodNode method = findMethod(node, "setCountChunksXYZ", "func_178159_a", "(I)V");
        int patched = 0;
        for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null;) {
            AbstractInsnNode next = instruction.getNext();
            if (instruction instanceof IntInsnNode && instruction.getOpcode() == Opcodes.BIPUSH
                    && ((IntInsnNode) instruction).operand == 16 && next instanceof FieldInsnNode
                    && next.getOpcode() == Opcodes.PUTFIELD) {
                InsnList replacement = list(
                        new VarInsnNode(Opcodes.ALOAD, 0),
                        new FieldInsnNode(Opcodes.GETFIELD, node.name, worldField,
                                "Lnet/minecraft/world/World;"),
                        new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "sectionCount",
                                "(Lnet/minecraft/world/World;)I", false));
                method.instructions.insertBefore(instruction, replacement);
                method.instructions.remove(instruction);
                patched++;
                instruction = next;
                continue;
            }
            instruction = next;
        }
        require(patched == 1, "Expected one ViewFrustum Y count, patched " + patched);
    }

    public static void patchViewFrustumYPositions(ClassNode node, String worldField) {
        MethodNode create = findMethod(node, "createRenderChunks", "func_178158_a",
                "(Lnet/minecraft/client/renderer/chunk/IRenderChunkFactory;)V");
        patchNthMultiplyBy16(create, node.name, worldField, 2);

        MethodNode update = findMethod(node, "updateChunkPositions", "func_178163_a", "(DD)V");
        patchNthMultiplyBy16(update, node.name, worldField, 2);
    }

    public static void patchNthMultiplyBy16(MethodNode method, String owner, String worldField, int ordinal) {
        int found = 0;
        int patched = 0;
        for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null;) {
            AbstractInsnNode next = instruction.getNext();
            if (instruction instanceof IntInsnNode && instruction.getOpcode() == Opcodes.BIPUSH
                    && ((IntInsnNode) instruction).operand == 16 && next != null
                    && next.getOpcode() == Opcodes.IMUL) {
                found++;
                if (found == ordinal) {
                    AbstractInsnNode after = next.getNext();
                    InsnList replacement = list(
                            new VarInsnNode(Opcodes.ALOAD, 0),
                            new FieldInsnNode(Opcodes.GETFIELD, owner, worldField,
                                    "Lnet/minecraft/world/World;"),
                            new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "sectionBaseYForStorageIndex",
                                    "(ILnet/minecraft/world/World;)I", false));
                    method.instructions.insertBefore(instruction, replacement);
                    method.instructions.remove(next);
                    method.instructions.remove(instruction);
                    patched++;
                    instruction = after;
                    continue;
                }
            }
            instruction = next;
        }
        require(patched == 1, "Expected one ViewFrustum Y position in " + method.name + ", patched " + patched);
    }

    public static void patchViewFrustumSectionLookup(ClassNode node, String worldField) {
        MethodNode getRenderChunk = findMethod(node, "getRenderChunk", "func_178161_a",
                "(Lnet/minecraft/util/math/BlockPos;)Lnet/minecraft/client/renderer/chunk/RenderChunk;");
        patchNthFloorDiv(getRenderChunk, node.name, worldField, 2);

        MethodNode mark = findMethod(node, "markBlocksForUpdate", "func_187474_a", "(IIIIIIZ)V");
        int remainders = 0;
        int patched = 0;
        for (AbstractInsnNode instruction = mark.instructions.getFirst(); instruction != null;) {
            AbstractInsnNode next = instruction.getNext();
            if (instruction.getOpcode() == Opcodes.IREM) {
                remainders++;
                if (remainders == 2) {
                    AbstractInsnNode countField = previousReal(instruction);
                    AbstractInsnNode loadThis = previousReal(countField);
                    require(countField != null && countField.getOpcode() == Opcodes.GETFIELD
                                    && loadThis != null && loadThis.getOpcode() == Opcodes.ALOAD,
                            "Unexpected ViewFrustum Y remainder shape");
                    InsnList replacement = list(
                            new VarInsnNode(Opcodes.ALOAD, 0),
                            new FieldInsnNode(Opcodes.GETFIELD, node.name, worldField,
                                    "Lnet/minecraft/world/World;"),
                            new MethodInsnNode(Opcodes.INVOKESTATIC, CLIENT_HOOKS, "renderSectionIndex",
                                    "(IILnet/minecraft/world/World;)I", false));
                    mark.instructions.insertBefore(instruction, replacement);
                    mark.instructions.remove(instruction);
                    patched++;
                    instruction = next;
                    continue;
                }
            }
            instruction = next;
        }
        require(patched == 1, "Expected one ViewFrustum update Y lookup, patched " + patched);
    }

    public static void patchNthFloorDiv(MethodNode method, String owner, String worldField, int ordinal) {
        int found = 0;
        int patched = 0;
        for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null;
                instruction = instruction.getNext()) {
            if (instruction.getOpcode() == Opcodes.INVOKESTATIC && instruction instanceof MethodInsnNode) {
                MethodInsnNode call = (MethodInsnNode) instruction;
                if (isFloorDivCall(call)) {
                    found++;
                    if (found == ordinal) {
                        method.instructions.insert(instruction, list(
                                new VarInsnNode(Opcodes.ALOAD, 0),
                                new FieldInsnNode(Opcodes.GETFIELD, owner, worldField,
                                        "Lnet/minecraft/world/World;"),
                                new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "storageIndexForSectionY",
                                        "(ILnet/minecraft/world/World;)I", false)));
                        patched++;
                    }
                }
            }
        }
        if (patched == 0 && found == 0) {
            patched = patchNthInlinedFloorDiv(method, owner, worldField, ordinal);
        }
        require(patched == 1, "Expected one ViewFrustum floor section lookup, patched " + patched);
    }

    public static int patchNthInlinedFloorDiv(MethodNode method, String owner, String worldField, int ordinal) {
        int found = 0;
        int patched = 0;
        for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null;
                instruction = instruction.getNext()) {
            if (instruction.getOpcode() != Opcodes.ISHR) {
                continue;
            }
            AbstractInsnNode four = previousReal(instruction);
            AbstractInsnNode getter = previousReal(four);
            if (!isPushFour(four) || !isBlockPosCoordinateGetter(getter)) {
                continue;
            }
            found++;
            if (found != ordinal) {
                continue;
            }
            method.instructions.insert(instruction, list(
                    new VarInsnNode(Opcodes.ALOAD, 0),
                    new FieldInsnNode(Opcodes.GETFIELD, owner, worldField,
                            "Lnet/minecraft/world/World;"),
                    new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "storageIndexForSectionY",
                            "(ILnet/minecraft/world/World;)I", false)));
            patched++;
        }
        return patched;
    }

    public static boolean isPushFour(AbstractInsnNode instruction) {
        return instruction != null && instruction.getOpcode() == Opcodes.ICONST_4;
    }

    public static boolean isIntConstant(AbstractInsnNode instruction, int value) {
        if (instruction == null) {
            return false;
        }
        int opcode = instruction.getOpcode();
        if (value >= -1 && value <= 5) {
            return opcode == Opcodes.ICONST_0 + value;
        }
        if (instruction instanceof IntInsnNode) {
            return ((IntInsnNode) instruction).operand == value;
        }
        return instruction instanceof LdcInsnNode
                && Integer.valueOf(value).equals(((LdcInsnNode) instruction).cst);
    }

    public static boolean isBlockPosCoordinateGetter(AbstractInsnNode instruction) {
        if (!(instruction instanceof MethodInsnNode)) {
            return false;
        }
        MethodInsnNode call = (MethodInsnNode) instruction;
        if (!"()I".equals(call.desc) || call.getOpcode() != Opcodes.INVOKEVIRTUAL) {
            return false;
        }
        boolean blockPosOwner = "net/minecraft/util/math/BlockPos".equals(call.owner)
                || call.owner.endsWith("/BlockPos") || "et".equals(call.owner) || "fq".equals(call.owner);
        return blockPosOwner && ("func_177958_n".equals(call.name)
                || "func_177956_o".equals(call.name)
                || "func_177952_p".equals(call.name)
                || "getX".equals(call.name)
                || "getY".equals(call.name)
                || "getZ".equals(call.name)
                || "p".equals(call.name)
                || "q".equals(call.name)
                || "r".equals(call.name));
    }

    public static boolean isFloorDivCall(MethodInsnNode call) {
        if (call.getOpcode() != Opcodes.INVOKESTATIC || !"(II)I".equals(call.desc)) {
            return false;
        }
        return "net/minecraft/util/math/MathHelper".equals(call.owner)
                || "rk".equals(call.owner)
                || call.owner.endsWith("/MathHelper");
    }

    public static AbstractInsnNode previousReal(AbstractInsnNode node) {
        AbstractInsnNode cursor = node == null ? null : node.getPrevious();
        while (cursor != null && cursor.getOpcode() < 0) {
            cursor = cursor.getPrevious();
        }
        return cursor;
    }

    public static AbstractInsnNode nextReal(AbstractInsnNode node) {
        AbstractInsnNode cursor = node == null ? null : node.getNext();
        while (cursor != null && cursor.getOpcode() < 0) {
            cursor = cursor.getNext();
        }
        return cursor;
    }

    public static int findNextIntStore(AbstractInsnNode node, int maximumInstructions) {
        AbstractInsnNode cursor = node;
        for (int i = 0; i < maximumInstructions; i++) {
            cursor = nextReal(cursor);
            if (cursor == null) {
                break;
            }
            if (cursor instanceof VarInsnNode && cursor.getOpcode() == Opcodes.ISTORE) {
                return ((VarInsnNode) cursor).var;
            }
        }
        return -1;
    }

    public static String findField(ClassNode node, String desc) {
        String result = null;
        for (FieldNode field : node.fields) {
            if (desc.equals(field.desc)) {
                require(result == null, "Multiple fields with descriptor " + desc + " in " + node.name);
                result = field.name;
            }
        }
        require(result != null, "Missing field with descriptor " + desc + " in " + node.name);
        return result;
    }

    public static List<String> findFields(ClassNode node, String desc) {
        List<String> result = new ObjectArrayList<>();
        for (FieldNode field : node.fields) {
            if (desc.equals(field.desc)) {
                result.add(field.name);
            }
        }
        return result;
    }

    public static InsnList loadChunkCacheFields(String owner, String worldField,
            String chunkXField, String chunkZField, String chunkArrayField) {
        return list(
                new VarInsnNode(Opcodes.ALOAD, 0),
                new FieldInsnNode(Opcodes.GETFIELD, owner, worldField,
                        "Lnet/minecraft/world/World;"),
                new VarInsnNode(Opcodes.ALOAD, 0),
                new FieldInsnNode(Opcodes.GETFIELD, owner, chunkXField, "I"),
                new VarInsnNode(Opcodes.ALOAD, 0),
                new FieldInsnNode(Opcodes.GETFIELD, owner, chunkZField, "I"),
                new VarInsnNode(Opcodes.ALOAD, 0),
                new FieldInsnNode(Opcodes.GETFIELD, owner, chunkArrayField,
                        "[[Lnet/minecraft/world/chunk/Chunk;"));
    }

    public static String findReferencedField(MethodNode method, String owner, String desc) {
        String result = null;
        for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null;
                instruction = instruction.getNext()) {
            if (!(instruction instanceof FieldInsnNode)) {
                continue;
            }
            FieldInsnNode field = (FieldInsnNode) instruction;
            if (!owner.equals(field.owner) || !desc.equals(field.desc)) {
                continue;
            }
            if (result == null) {
                result = field.name;
            } else {
                require(result.equals(field.name), "Multiple referenced fields with descriptor " + desc
                        + " in " + method.name);
            }
        }
        require(result != null, "Missing referenced field with descriptor " + desc + " in " + method.name);
        return result;
    }

    public static FieldInsnNode findReferencedFieldInstruction(
            MethodNode method, String desc) {
        FieldInsnNode result = null;
        for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null;
                instruction = instruction.getNext()) {
            if (!(instruction instanceof FieldInsnNode)) {
                continue;
            }
            FieldInsnNode field =
                    (FieldInsnNode) instruction;
            if (field.getOpcode() != Opcodes.GETFIELD || !desc.equals(field.desc)) {
                continue;
            }
            if (result == null) {
                result = field;
            } else {
                require(result.owner.equals(field.owner) && result.name.equals(field.name),
                        "Multiple referenced fields with descriptor " + desc
                                + " in " + method.name);
            }
        }
        require(result != null,
                "Missing referenced field with descriptor " + desc + " in " + method.name);
        return result;
    }

    public static void replaceFrameType(ClassNode node, String from, String to) {
        for (MethodNode method : node.methods) {
            for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null;
                    instruction = instruction.getNext()) {
                if (!(instruction instanceof FrameNode)) {
                    continue;
                }
                FrameNode frame = (FrameNode) instruction;
                replaceFrameEntries(frame.local, from, to);
                replaceFrameEntries(frame.stack, from, to);
            }
        }
    }

    public static void replaceFrameEntries(List<Object> entries, String from, String to) {
        if (entries == null) {
            return;
        }
        Object[] values = entries instanceof ObjectArrayList ? ((ObjectArrayList<?>) entries).elements() : null;
        for (int i = 0, limit = entries.size(); i < limit; i++) {
            if (from.equals(values == null ? entries.get(i) : values[i])) {
                entries.set(i, to);
            }
        }
    }

    public static void patchChunkConstructor(ClassNode node) {
        MethodNode constructor = findMethod(node, "<init>", "<init>",
                "(Lnet/minecraft/world/World;II)V");
        int patched = 0;
        for (AbstractInsnNode instruction = constructor.instructions.getFirst(); instruction != null;) {
            AbstractInsnNode following = instruction.getNext();
            if (!(instruction instanceof IntInsnNode) || instruction.getOpcode() != Opcodes.BIPUSH
                    || ((IntInsnNode) instruction).operand != 16) {
                instruction = following;
                continue;
            }
            AbstractInsnNode next = instruction.getNext();
            if (next == null || next.getOpcode() != Opcodes.ANEWARRAY) {
                instruction = following;
                continue;
            }
            String arrayType = ((TypeInsnNode) next).desc;
            if (!STORAGE.equals(arrayType)
                    && !"net/minecraft/util/ClassInheritanceMultiMap".equals(arrayType)) {
                instruction = following;
                continue;
            }
            InsnList replacement = new InsnList();
            replacement.add(new VarInsnNode(Opcodes.ALOAD, 1));
            replacement.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "sectionCount",
                    "(Lnet/minecraft/world/World;)I", false));
            constructor.instructions.insertBefore(instruction, replacement);
            constructor.instructions.remove(instruction);
            patched++;
            instruction = next;
        }
        require(patched == 2, "Expected two Chunk section-array allocations, patched " + patched);
    }

    public static void patchInitialRelightCheckCount(ClassNode node, String queuedLightChecksField) {
        MethodNode constructor = findMethod(node, "<init>", "<init>",
                "(Lnet/minecraft/world/World;II)V");
        int patched = 0;
        for (AbstractInsnNode instruction = constructor.instructions.getFirst(); instruction != null;) {
            AbstractInsnNode next = instruction.getNext();
            AbstractInsnNode following = nextReal(instruction);
            if (instruction instanceof IntInsnNode && instruction.getOpcode() == Opcodes.SIPUSH
                    && ((IntInsnNode) instruction).operand == 4096
                    && following instanceof FieldInsnNode) {
                FieldInsnNode field =
                        (FieldInsnNode) following;
                if (field.getOpcode() == Opcodes.PUTFIELD && node.name.equals(field.owner)
                        && queuedLightChecksField.equals(field.name)) {
                    constructor.instructions.insertBefore(instruction, list(
                            new VarInsnNode(Opcodes.ALOAD, 1),
                            new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "totalRelightChecks",
                                    "(Lnet/minecraft/world/World;)I", false)));
                    constructor.instructions.remove(instruction);
                    patched++;
                }
            }
            instruction = next;
        }
        require(patched == 1, "Expected one initial relight-check count, patched " + patched);
    }

    public static void patchStorageCoordinateIndices(ClassNode node) {
        int patched = 0;
        for (MethodNode method : node.methods) {
            if ("read".equals(method.name) || "func_186033_a".equals(method.name)) {
                continue;
            }
            for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null;) {
                AbstractInsnNode next = instruction.getNext();
                if (instruction.getOpcode() == Opcodes.ICONST_4 && next != null
                        && next.getOpcode() == Opcodes.ISHR && isStorageArrayIndex(next)) {
                    AbstractInsnNode after = next.getNext();
                    InsnList replacement = new InsnList();
                    replacement.add(new VarInsnNode(Opcodes.ALOAD, 0));
                    replacement.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "storageIndexForChunk",
                            "(ILnet/minecraft/world/chunk/Chunk;)I", false));
                    method.instructions.insertBefore(instruction, replacement);
                    method.instructions.remove(next);
                    method.instructions.remove(instruction);
                    patched++;
                    instruction = after;
                    continue;
                }
                instruction = next;
            }
        }
        require(patched == 2, "Expected two Chunk coordinate-to-section accesses, patched " + patched);
    }

    public static boolean isStorageArrayIndex(AbstractInsnNode shift) {
        for (AbstractInsnNode cursor = shift.getNext(), end = advance(shift, 6);
                cursor != null && cursor != end; cursor = cursor.getNext()) {
            int opcode = cursor.getOpcode();
            if (opcode == Opcodes.AALOAD || opcode == Opcodes.AASTORE) {
                return true;
            }
            if (opcode >= 0 && opcode != Opcodes.CHECKCAST && opcode != Opcodes.ALOAD) {
                return false;
            }
        }
        return false;
    }

    public static boolean isFloatConstant(AbstractInsnNode instruction, float value) {
        if (instruction == null) {
            return false;
        }
        if (instruction instanceof LdcInsnNode) {
            Object constant = ((LdcInsnNode) instruction).cst;
            return constant instanceof Float
                    && Float.compare((Float) constant, value) == 0;
        }
        switch (instruction.getOpcode()) {
            case Opcodes.FCONST_0:
                return Float.compare(value, 0.0F) == 0;
            case Opcodes.FCONST_1:
                return Float.compare(value, 1.0F) == 0;
            case Opcodes.FCONST_2:
                return Float.compare(value, 2.0F) == 0;
            default:
                return false;
        }
    }

    public static AbstractInsnNode advance(AbstractInsnNode node, int count) {
        AbstractInsnNode cursor = node;
        while (cursor != null && count-- > 0) {
            cursor = cursor.getNext();
        }
        return cursor;
    }

    public static InsnList loadMixinSelfAsWorld() {
        return list(
                new VarInsnNode(Opcodes.ALOAD, 0),
                new TypeInsnNode(Opcodes.CHECKCAST,
                        "net/minecraft/world/World"));
    }

    public static void prependExtendedWorldBranch(MethodNode method, InsnList worldLoad,
            InsnList extendedBody) {
        worldLoad.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "isExtended",
                "(Lnet/minecraft/world/World;)Z", false));
        prependConditionBranch(method, worldLoad, extendedBody);
    }

    public static void prependConditionBranch(MethodNode method, InsnList condition,
            InsnList trueBody) {
        LabelNode original = new LabelNode();
        InsnList prefix = new InsnList();
        prefix.add(condition);
        prefix.add(new JumpInsnNode(Opcodes.IFEQ, original));
        prefix.add(trueBody);
        prefix.add(original);
        prefix.add(new FrameNode(Opcodes.F_SAME, 0, null, 0, null));
        AbstractInsnNode first = method.instructions.getFirst();
        if (first == null) {
            method.instructions.add(prefix);
        } else {
            method.instructions.insertBefore(first, prefix);
        }
    }

    public static InsnList copy(InsnList source) {
        Map<LabelNode, LabelNode> labels = new Reference2ObjectOpenHashMap<>();
        for (AbstractInsnNode instruction = source.getFirst(); instruction != null;
                instruction = instruction.getNext()) {
            if (instruction instanceof LabelNode) {
                labels.put((LabelNode) instruction, new LabelNode());
            }
        }
        InsnList result = new InsnList();
        for (AbstractInsnNode instruction = source.getFirst(); instruction != null;
                instruction = instruction.getNext()) {
            result.add(instruction.clone(labels));
        }
        return result;
    }

    public static int insertBeforeReturns(MethodNode method, InsnList instructions) {
        int patched = 0;
        for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null;) {
            AbstractInsnNode next = instruction.getNext();
            if (instruction.getOpcode() == Opcodes.RETURN) {
                method.instructions.insertBefore(instruction, copy(instructions));
                patched++;
            }
            instruction = next;
        }
        return patched;
    }

    public static void setMixinAnnotationInt(MethodNode method, String desc, String key,
            int value) {
        AnnotationNode annotation = findAnnotation(method.visibleAnnotations, desc);
        if (annotation == null) {
            annotation = findAnnotation(method.invisibleAnnotations, desc);
        }
        require(annotation != null, "Missing annotation " + desc + " on " + method.name);
        if (annotation.values == null) {
            annotation.values = new ObjectArrayList<>();
        }
        Object[] fields = annotation.values instanceof ObjectArrayList
                ? ((ObjectArrayList<?>) annotation.values).elements() : null;
        for (int index = 0, limit = annotation.values.size(); index < limit; index += 2) {
            if (key.equals((fields == null ? annotation.values.get(index) : fields[index]))) {
                annotation.values.set(index + 1, value);
                return;
            }
        }
        annotation.values.add(key);
        annotation.values.add(value);
    }

    public static AnnotationNode findAnnotation(List<AnnotationNode> annotations, String desc) {
        if (annotations == null) {
            return null;
        }
        for (AnnotationNode annotation : annotations) {
            if (desc.equals(annotation.desc)) {
                return annotation;
            }
        }
        return null;
    }

    public static void addPublicBridgeCopy(ClassNode node, MethodNode source, String name) {
        require(findMethodOptional(node, name, name, source.desc) == null,
                "Duplicate bridge " + node.name + "." + name + source.desc);
        int access = source.access & ~(Opcodes.ACC_PRIVATE | Opcodes.ACC_PROTECTED
                | Opcodes.ACC_ABSTRACT | Opcodes.ACC_NATIVE);
        access |= Opcodes.ACC_PUBLIC | Opcodes.ACC_SYNTHETIC;
        MethodNode bridge = new MethodNode(Opcodes.ASM5, access, name, source.desc,
                source.signature, source.exceptions == null ? null
                        : source.exceptions.toArray(new String[0]));
        source.accept(bridge);
        node.methods.add(bridge);
    }

    public static byte[] transformTrialPaintingTexture(byte[] bytes) {
        ClassNode node = read(bytes);
        MethodNode texture = findMethod(node, "getEntityTexture", "func_110775_a",
                "(Lnet/minecraft/entity/item/EntityPainting;)Lnet/minecraft/util/ResourceLocation;");
        for (AbstractInsnNode instruction : texture.instructions.toArray()) {
            if (instruction.getOpcode() != Opcodes.ARETURN) continue;
            InsnList hook = new InsnList();
            hook.add(new VarInsnNode(Opcodes.ALOAD, 1));
            hook.add(new MethodInsnNode(Opcodes.INVOKESTATIC,
                    "xy177/farmersfuturedelight/common/registry/FFDPaintings", "texture",
                    "(Lnet/minecraft/util/ResourceLocation;Lnet/minecraft/entity/item/EntityPainting;)"
                            + "Lnet/minecraft/util/ResourceLocation;", false));
            texture.instructions.insertBefore(instruction, hook);
        }
        return write(node);
    }

    public static byte[] transformShelfComparator(byte[] bytes) {
        ClassNode node = read(bytes);
        MethodNode calculate = findMethod(node, "calculateInputStrength", "func_176397_f",
                "(Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/state/IBlockState;)I");
        for (AbstractInsnNode instruction : calculate.instructions.toArray()) {
            if (!(instruction instanceof MethodInsnNode)) continue;
            MethodInsnNode call = (MethodInsnNode) instruction;
            if (!"net/minecraft/block/state/IBlockState".equals(call.owner)
                    || !"(Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;)I".equals(call.desc)) continue;
            calculate.instructions.insertBefore(call, new VarInsnNode(Opcodes.ALOAD, 3));
            calculate.instructions.set(call, new MethodInsnNode(Opcodes.INVOKESTATIC,
                    "xy177/farmersfuturedelight/common/block/BlockDisplayShelf", "readComparatorInput",
                    "(Lnet/minecraft/block/state/IBlockState;Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/state/IBlockState;)I", false));
        }
        return write(node);
    }

    public static ClassNode read(byte[] bytes) {
        ClassNode node = new ClassNode(Opcodes.ASM5);
        new ClassReader(bytes).accept(node, 0);
        return node;
    }

    public static byte[] write(ClassNode node) {
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        node.accept(writer);
        return writer.toByteArray();
    }

    public static byte[] writeWithFrames(ClassNode node) {
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_FRAMES
                | ClassWriter.COMPUTE_MAXS);
        node.accept(writer);
        return writer.toByteArray();
    }

    public static MethodNode findMethod(ClassNode node, String mcpName, String srgName, String desc) {
        MethodNode method = findMethodOptional(node, mcpName, srgName, desc);
        if (method != null) {
            return method;
        }
        throw new IllegalStateException("Missing method " + node.name + "." + mcpName + desc);
    }

    public static MethodNode findMethodByName(ClassNode node, String name) {
        MethodNode result = null;
        for (MethodNode method : node.methods) {
            if (!name.equals(method.name)) {
                continue;
            }
            require(result == null, "Multiple methods named " + name + " in " + node.name);
            result = method;
        }
        require(result != null, "Missing method " + node.name + "." + name);
        return result;
    }

    public static MethodNode findMethodOptional(ClassNode node, String mcpName, String srgName, String desc) {
        for (MethodNode method : node.methods) {
            if (desc.equals(method.desc) && (mcpName.equals(method.name) || srgName.equals(method.name))) {
                return method;
            }
        }
        if (srgName == null) {
            return null;
        }
        String mappedName = FMLDeobfuscatingRemapper.INSTANCE.mapMethodName(node.name, srgName, desc);
        if (!srgName.equals(mappedName)) {
            for (MethodNode method : node.methods) {
                if (desc.equals(method.desc) && mappedName.equals(method.name)) {
                    return method;
                }
            }
        }
        return null;
    }

    public static void replace(MethodNode method, InsnList instructions) {
        method.instructions.clear();
        method.tryCatchBlocks.clear();
        method.localVariables = null;
        method.instructions.add(instructions);
    }

    public static InsnList list(AbstractInsnNode... nodes) {
        InsnList list = new InsnList();
        for (AbstractInsnNode node : nodes) {
            list.add(node);
        }
        return list;
    }

    public static InsnList list(InsnList prefix, AbstractInsnNode... nodes) {
        InsnList list = new InsnList();
        list.add(prefix);
        for (AbstractInsnNode node : nodes) {
            list.add(node);
        }
        return list;
    }

    public static void require(boolean condition, String message) {
        if (!condition) {
            throw new IllegalStateException(message);
        }
    }
}
