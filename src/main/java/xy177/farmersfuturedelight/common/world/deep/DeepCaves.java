package xy177.farmersfuturedelight.common.world.deep;

import java.io.File;
import javax.annotation.Nullable;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.DimensionType;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.DimensionManager;
import net.minecraftforge.common.config.Configuration;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.Event;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import org.apache.logging.log4j.LogManager;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.FFDConfig;
import xy177.farmersfuturedelight.common.world.modern.ModernProtoChunk;
import xy177.farmersfuturedelight.core.FFDHeightHooks;

@Mod.EventBusSubscriber(modid = FarmerFutureDelight.MODID)
public final class DeepCaves {
    public static final int OFFSET = ModernProtoChunk.DEEP_CAVES_OFFSET;
    public static final int ROOF = ModernProtoChunk.DEEP_CAVES_ROOF + OFFSET;
    public static final int TOP = ModernProtoChunk.DEEP_CAVES_TOP + OFFSET;
    public static final BlockPos ENTRANCE = new BlockPos(8, ROOF - 2, 8);
    private static final String RETURN_POS = "FFDDeepCavesReturn";
    private static final String NON_CAVES_AND_CLIFFS = "NON_CAVES_AND_CLIFFS";
    private static final String ALL_WORLD_TYPES = "ALL";
    private static DimensionType dimensionType;
    private static boolean bedrockEntryEnabled;
    private static boolean allowAllWorldTypes;

    private DeepCaves() { }

    public static void register(File configDirectory) {
        File directory = new File(new File(configDirectory, FarmerFutureDelight.MODID), "deep_caves");
        Configuration enabledConfig = new Configuration(new File(directory, "enabled.cfg"));
        boolean enabled = enabledConfig.getBoolean("enabled", Configuration.CATEGORY_GENERAL, true,
                "启用深洞维度。客户端和服务端使用相同值，重启后生效。\n"
                        + "Enable the Deep Caves dimension. Use the same value on the client and server. Restart to apply.");
        bedrockEntryEnabled = enabledConfig.getBoolean("bedrockEntryEnabled", Configuration.CATEGORY_GENERAL, true,
                "潜行右击主世界底层基岩可进入深洞。重启后生效。\n"
                        + "Allow players to enter the Deep Caves by sneak-right-clicking bottom Overworld bedrock. Restart to apply.");
        if (enabledConfig.hasChanged()) enabledConfig.save();

        Configuration worldTypesConfig = new Configuration(new File(directory, "world_types.cfg"));
        String scope = worldTypesConfig.getString("scope", Configuration.CATEGORY_GENERAL, NON_CAVES_AND_CLIFFS,
                "深洞入口适用的主世界类型。NON_CAVES_AND_CLIFFS 仅非洞穴与山崖，ALL 全部世界类型。重启后生效。\n"
                        + "Overworld types eligible for Deep Caves entry. NON_CAVES_AND_CLIFFS allows all types "
                        + "except Caves & Cliffs. ALL allows every Overworld type. Restart to apply.",
                new String[] { NON_CAVES_AND_CLIFFS, ALL_WORLD_TYPES });
        allowAllWorldTypes = ALL_WORLD_TYPES.equals(scope);
        if (worldTypesConfig.hasChanged()) worldTypesConfig.save();

        if (!enabled) return;
        int id = FFDConfig.deepCavesDimensionId;
        if (DimensionManager.isDimensionRegistered(id)) {
            LogManager.getLogger("FFD Deep Caves").error(
                    "Dimension ID {} is occupied. Set deepCavesDimensionId to a free ID and restart.", id);
            return;
        }
        dimensionType = DimensionType.register(FarmerFutureDelight.MODID + ":deep_caves",
                "_ffd_deep_caves", id, WorldProviderDeepCaves.class, false);
        DimensionManager.registerDimension(id, dimensionType);
    }

    static DimensionType type() {
        return dimensionType;
    }

    public static boolean isDeepCaves(World world) {
        return world != null && world.provider instanceof WorldProviderDeepCaves;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onBedrockUse(PlayerInteractEvent.RightClickBlock event) {
        if (dimensionType == null || event.getHand() != EnumHand.MAIN_HAND || event.getUseBlock() == Event.Result.DENY
                || !(event.getEntityPlayer() instanceof EntityPlayerMP)) return;
        EntityPlayerMP player = (EntityPlayerMP) event.getEntityPlayer();
        BlockPos block = event.getPos();
        WorldServer source = player.getServerWorld();
        if (!player.isSneaking() || player.isSpectator() || !player.isEntityAlive()
                || player.timeUntilPortal > 0 || player.isRiding() || player.isBeingRidden()
                || source.getBlockState(block).getBlock() != Blocks.BEDROCK
                || !source.isBlockModifiable(player, block)) return;

        boolean returning = isDeepCaves(source);
        if (returning) {
            if (block.getY() != ROOF || event.getFace() != EnumFacing.DOWN) return;
        } else {
            if (!bedrockEntryEnabled) return;
            int floor = FFDHeightHooks.minY(source);
            if (source.provider.getDimension() != 0 || (!allowAllWorldTypes && FFDHeightHooks.isExtended(source))
                    || block.getY() < floor || block.getY() >= floor + 5) return;
        }

        event.setCancellationResult(EnumActionResult.SUCCESS);
        event.setCanceled(true);
        if (!transfer(player, block, returning)) {
            player.sendStatusMessage(new TextComponentTranslation("ffd.deep_caves.no_safe_landing"), true);
        }
    }

    private static boolean transfer(EntityPlayerMP player, BlockPos clicked, boolean returning) {
        MinecraftServer server = player.getServerWorld().getMinecraftServer();
        int targetId = returning ? 0 : dimensionType.getId();
        WorldServer target = server.getWorld(targetId);
        if (target == null) return false;

        NBTTagCompound entityData = player.getEntityData();
        NBTTagCompound persisted = entityData.getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG);
        BlockPos previous = player.getPosition();
        BlockPos landing;
        if (returning) {
            BlockPos origin = persisted.hasKey(RETURN_POS, 4)
                    ? BlockPos.fromLong(persisted.getLong(RETURN_POS)) : target.getSpawnPoint();
            target.getChunkFromBlockCoords(origin);
            landing = findLanding(target, origin, 8, origin.getY() - 4, origin.getY() + 8);
            if (landing == null) {
                BlockPos spawn = target.getSpawnPoint();
                target.getChunkFromBlockCoords(spawn);
                BlockPos surface = target.getTopSolidOrLiquidBlock(spawn);
                landing = findLanding(target, surface, 8, surface.getY() - 4, surface.getY() + 4);
            }
        } else {
            BlockPos belowRoof = new BlockPos(clicked.getX(), ROOF - 2, clicked.getZ());
            target.getChunkFromBlockCoords(belowRoof);
            landing = findLanding(target, belowRoof, 12, ROOF - 40, ROOF - 2);
            if (landing == null) {
                target.getChunkFromBlockCoords(ENTRANCE);
                landing = findLanding(target, ENTRANCE, 12, ROOF - 40, ROOF - 2);
            }
        }
        if (landing == null) return false;

        BlockPos destination = landing;
        player.changeDimension(targetId, (world, entity, yaw) -> {
            entity.setLocationAndAngles(destination.getX() + 0.5D, destination.getY(),
                    destination.getZ() + 0.5D, yaw, entity.rotationPitch);
            entity.motionX = 0.0D;
            entity.motionY = 0.0D;
            entity.motionZ = 0.0D;
            entity.fallDistance = 0.0F;
        });
        if (player.getServerWorld() != target) return false;
        if (returning) {
            persisted.removeTag(RETURN_POS);
        } else {
            persisted.setLong(RETURN_POS, previous.toLong());
            player.sendStatusMessage(new TextComponentTranslation("ffd.deep_caves.name"), true);
        }
        entityData.setTag(EntityPlayer.PERSISTED_NBT_TAG, persisted);
        player.timeUntilPortal = 20;
        return true;
    }

    @Nullable
    private static BlockPos findLanding(WorldServer world, BlockPos origin, int radius, int bottom, int top) {
        BlockPos best = null;
        int bestDistance = Integer.MAX_VALUE;
        BlockPos.MutableBlockPos feet = new BlockPos.MutableBlockPos();
        for (int offsetZ = -radius; offsetZ <= radius; offsetZ++) {
            for (int offsetX = -radius; offsetX <= radius; offsetX++) {
                int horizontalDistance = offsetX * offsetX + offsetZ * offsetZ;
                if (horizontalDistance > radius * radius || horizontalDistance >= bestDistance) continue;
                int blockX = origin.getX() + offsetX;
                int blockZ = origin.getZ() + offsetZ;
                if (!world.isBlockLoaded(feet.setPos(blockX, origin.getY(), blockZ), false)) continue;
                for (int height = top; height >= bottom; height--) {
                    int offsetY = height - origin.getY();
                    int distance = horizontalDistance + offsetY * offsetY;
                    if (distance >= bestDistance) continue;
                    feet.setPos(blockX, height, blockZ);
                    if (world.getWorldBorder().contains(feet) && safeFloor(world, feet.down())
                            && world.getBlockState(feet).getBlock() == Blocks.AIR
                            && world.getBlockState(feet.up()).getBlock() == Blocks.AIR) {
                        best = feet.toImmutable();
                        bestDistance = distance;
                    }
                }
            }
        }
        return best;
    }

    private static boolean safeFloor(World world, BlockPos pos) {
        net.minecraft.block.state.IBlockState floor = world.getBlockState(pos);
        return floor.isSideSolid(world, pos, EnumFacing.UP) && floor.getBlock() != Blocks.MAGMA
                && floor.getBlock() != Blocks.CACTUS;
    }
}
