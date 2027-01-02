package xy177.farmersfuturedelight.common.network;

import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.EntityZombieVillager;
import net.minecraft.entity.passive.EntityMooshroom;
import net.minecraft.entity.passive.EntityVillager;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.biome.Biome;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import net.minecraftforge.fml.relauncher.Side;
import xy177.farmersfuturedelight.common.world.biome.FFDVerticalBiomeData;

import javax.annotation.Nullable;

public final class FFDNetwork {
    private static final SimpleNetworkWrapper CHANNEL =
            NetworkRegistry.INSTANCE.newSimpleChannel("ffd_biomes");
    private static final StoredFluidSync STORED_FLUIDS = new StoredFluidSync(CHANNEL::sendTo);

    private FFDNetwork() {
    }

    public static void requestSpearJab() {
        CHANNEL.sendToServer(new PacketSpearJab());
    }

    public static void init() {
        CHANNEL.registerMessage(PacketVerticalBiomes.Handler.class,
                PacketVerticalBiomes.class, 0, Side.CLIENT);
        CHANNEL.registerMessage(PacketDripstoneParticle.Handler.class,
                PacketDripstoneParticle.class, 1, Side.CLIENT);
        CHANNEL.registerMessage(PacketRiptideState.Handler.class,
                PacketRiptideState.class, 2, Side.CLIENT);
        CHANNEL.registerMessage(PacketFluidloggedChunk.Handler.class,
                PacketFluidloggedChunk.class, 3, Side.CLIENT);
        CHANNEL.registerMessage(PacketFluidloggedUpdate.Handler.class,
                PacketFluidloggedUpdate.class, 4, Side.CLIENT);
        CHANNEL.registerMessage(PacketStoredFluidChunk.Handler.class,
                PacketStoredFluidChunk.class, 5, Side.CLIENT);
        CHANNEL.registerMessage(PacketFluidMigration.ClientHandler.class,
                PacketFluidMigration.class, 6, Side.CLIENT);
        CHANNEL.registerMessage(PacketFluidMigration.ServerHandler.class,
                PacketFluidMigration.class, 7, Side.SERVER);
        CHANNEL.registerMessage(PacketDrownedConverting.Handler.class,
                PacketDrownedConverting.class, 8, Side.CLIENT);
        CHANNEL.registerMessage(PacketMooshroomState.Handler.class,
                PacketMooshroomState.class, 9, Side.CLIENT);
        CHANNEL.registerMessage(PacketSignText.Handler.class,
                PacketSignText.class, 10, Side.SERVER);
        CHANNEL.registerMessage(PacketMerchantState.Handler.class,
                PacketMerchantState.class, 11, Side.CLIENT);
        CHANNEL.registerMessage(PacketMerchantSelect.Handler.class,
                PacketMerchantSelect.class, 12, Side.SERVER);
        CHANNEL.registerMessage(PacketVillagerState.Handler.class,
                PacketVillagerState.class, 13, Side.CLIENT);
        CHANNEL.registerMessage(PacketJigsawEdit.Handler.class,
                PacketJigsawEdit.class, 14, Side.SERVER);
        CHANNEL.registerMessage(PacketMapDecorations.Handler.class,
                PacketMapDecorations.class, 15, Side.CLIENT);
        CHANNEL.registerMessage(PacketImmediateRespawnRule.Handler.class,
                PacketImmediateRespawnRule.class, 16, Side.CLIENT);
        CHANNEL.registerMessage(PacketCookingBook.ClientHandler.class,
                PacketCookingBook.class, 17, Side.CLIENT);
        CHANNEL.registerMessage(PacketCookingBook.ServerHandler.class,
                PacketCookingBook.class, 18, Side.SERVER);
        CHANNEL.registerMessage(PacketRedstoneDots.Handler.class, PacketRedstoneDots.class, 20, Side.CLIENT);
        CHANNEL.registerMessage(PacketAgeLockState.Handler.class,
                PacketAgeLockState.class, 19, Side.CLIENT);
        CHANNEL.registerMessage(PacketChestBoatInventory.Handler.class, PacketChestBoatInventory.class, 21, Side.SERVER);
        CHANNEL.registerMessage(PacketVibration.Handler.class, PacketVibration.class, 22, Side.CLIENT);
        CHANNEL.registerMessage(PacketSculkParticles.Handler.class, PacketSculkParticles.class, 23, Side.CLIENT);
        CHANNEL.registerMessage(PacketLastDeathLocation.Handler.class, PacketLastDeathLocation.class, 24, Side.CLIENT);
        CHANNEL.registerMessage(PacketSonicBoom.Handler.class, PacketSonicBoom.class, 25, Side.CLIENT);
        CHANNEL.registerMessage(PacketBundleScroll.Handler.class, PacketBundleScroll.class, 26, Side.SERVER);
        CHANNEL.registerMessage(PacketFarmAnimalVariant.Handler.class, PacketFarmAnimalVariant.class, 27, Side.CLIENT);
        CHANNEL.registerMessage(PacketPaleTrail.Handler.class, PacketPaleTrail.class, 28, Side.CLIENT);
        CHANNEL.registerMessage(PacketLocatorBar.Handler.class, PacketLocatorBar.class, 29, Side.CLIENT);
        CHANNEL.registerMessage(PacketWindGust.Handler.class, PacketWindGust.class, 30, Side.CLIENT);
        CHANNEL.registerMessage(PacketSpearJab.Handler.class, PacketSpearJab.class, 31, Side.SERVER);
        CHANNEL.registerMessage(PacketEndBiome.Handler.class, PacketEndBiome.class, 32, Side.CLIENT);
        MinecraftForge.EVENT_BUS.register(STORED_FLUIDS);
    }

    public static void sendWindGust(World world, Vec3d center, boolean large) {
        int dimension = world.provider.getDimension();
        CHANNEL.sendToAllAround(new PacketWindGust(dimension, center, large),
                new NetworkRegistry.TargetPoint(dimension, center.x, center.y, center.z, 64.0D));
    }

    public static void sendLocatorBar(EntityPlayerMP player, PacketLocatorBar packet) {
        CHANNEL.sendTo(packet, player);
    }

    public static void sendPaleTrail(World world, Vec3d origin, Vec3d target, int color, int duration) {
        int dimension = world.provider.getDimension();
        CHANNEL.sendToAllAround(new PacketPaleTrail(dimension, origin, target, color, duration),
                new NetworkRegistry.TargetPoint(dimension, origin.x, origin.y, origin.z, 32.0D));
    }

    public static void sendFarmAnimalVariant(EntityPlayerMP player, Entity entity, int variant) {
        CHANNEL.sendTo(new PacketFarmAnimalVariant(entity, variant), player);
    }

    public static void sendBundleScroll(int window, int slot, int selection) {
        CHANNEL.sendToServer(new PacketBundleScroll(window, slot, selection));
    }

    public static void sendLastDeathLocation(EntityPlayerMP player, int dimension, @Nullable BlockPos pos) {
        CHANNEL.sendTo(new PacketLastDeathLocation(dimension, pos), player);
    }

    public static void openChestBoatInventory() {
        CHANNEL.sendToServer(new PacketChestBoatInventory());
    }

    public static void sendRedstoneDots(EntityPlayerMP player, int chunkX, int chunkZ, long[] positions) {
        CHANNEL.sendTo(new PacketRedstoneDots(player.dimension, chunkX, chunkZ, positions), player);
    }

    public static void sendAgeLockState(EntityLivingBase entity) {
        CHANNEL.sendToAllTracking(new PacketAgeLockState(entity), entity);
    }

    public static void sendAgeLockState(EntityPlayerMP player, EntityLivingBase entity) {
        CHANNEL.sendTo(new PacketAgeLockState(entity), player);
    }

    public static void sendCookingBook(EntityPlayerMP player, NBTTagCompound data) {
        CHANNEL.sendTo(new PacketCookingBook(data), player);
    }

    public static void updateCookingBook(NBTTagCompound data) {
        CHANNEL.sendToServer(new PacketCookingBook(data));
    }

    public static void sendMapDecorations(EntityPlayerMP player, String mapName,
                                          NBTTagCompound decorations) {
        CHANNEL.sendTo(new PacketMapDecorations(mapName, decorations), player);
    }

    public static void sendImmediateRespawnRule(EntityPlayerMP player, boolean enabled) {
        CHANNEL.sendTo(new PacketImmediateRespawnRule(enabled), player);
    }

    public static void editJigsaw(PacketJigsawEdit packet) {
        CHANNEL.sendToServer(packet);
    }

    public static void sendVillagerState(EntityVillager villager) {
        CHANNEL.sendToAllTracking(new PacketVillagerState(villager), villager);
    }

    public static void sendVillagerState(EntityPlayerMP player,
                                         EntityVillager villager) {
        CHANNEL.sendTo(new PacketVillagerState(villager), player);
    }

    public static void sendMerchantState(EntityPlayerMP player, PacketMerchantState packet) {
        CHANNEL.sendTo(packet, player);
    }

    public static void sendVillagerState(EntityZombieVillager zombie) {
        CHANNEL.sendToAllTracking(new PacketVillagerState(zombie), zombie);
    }

    public static void sendVillagerState(EntityPlayerMP player,
                                         EntityZombieVillager zombie) {
        CHANNEL.sendTo(new PacketVillagerState(zombie), player);
    }

    public static void selectMerchantTrade(int windowId, int selection) {
        CHANNEL.sendToServer(new PacketMerchantSelect(windowId, selection));
    }

    public static void sendSignText(PacketSignText packet) {
        CHANNEL.sendToServer(packet);
    }

    public static void sendEndBiome(EntityPlayerMP player, int dimension, int chunkX, int chunkZ, Biome biome) {
        CHANNEL.sendTo(new PacketEndBiome(dimension, chunkX, chunkZ, biome), player);
    }

    public static void sendVerticalBiomes(EntityPlayerMP player, int dimension,
                                          int chunkX, int chunkZ,
                                          FFDVerticalBiomeData data) {
        CHANNEL.sendTo(new PacketVerticalBiomes(dimension, chunkX, chunkZ, data), player);
    }

    public static void sendStoredFluidChunk(EntityPlayerMP player, int x, int z,
                                             NBTTagCompound data) {
        STORED_FLUIDS.sendChunk(player, x, z, data);
    }

    public static void sendStoredFluidChunk(World world, int x, int z,
                                             NBTTagCompound data) {
        if (!(world instanceof WorldServer)) return;
        WorldServer server = (WorldServer) world;
        for (EntityPlayerMP player : server.getMinecraftServer().getPlayerList().getPlayers()) {
            if (player.world == world && server.getPlayerChunkMap().isPlayerWatchingChunk(player, x, z))
                sendStoredFluidChunk(player, x, z, data);
        }
    }

    /**
     * Establish the remote world's policy before sending columns through an external transport.
     */
    public static void ensureFluidPolicy(EntityPlayerMP player) {
        STORED_FLUIDS.ensurePolicy(player);
    }

    public static void syncFluidPolicy(MinecraftServer server) {
        STORED_FLUIDS.sync(server.getPlayerList().getPlayers());
    }

    public static void sendMigrationPrompt(EntityPlayerMP player, String token, String host,
                                           String fluid, boolean convertible) {
        CHANNEL.sendTo(new PacketFluidMigration(token, host, fluid, convertible), player);
    }

    public static void answerMigration(String token, boolean convert) {
        CHANNEL.sendToServer(new PacketFluidMigration(token, "", "", convert));
    }

    public static void sendDripstoneParticle(WorldServer world, double x, double y,
                                              double z, boolean lava) {
        CHANNEL.sendToAllAround(new PacketDripstoneParticle(x, y, z, lava),
                new NetworkRegistry.TargetPoint(world.provider.getDimension(), x, y, z, 32.0D));
    }

    public static void sendVibration(World world, Vec3d origin, BlockPos target, int ticks) {
        int dimension = world.provider.getDimension();
        CHANNEL.sendToAllAround(new PacketVibration(dimension, origin, target, ticks),
                new NetworkRegistry.TargetPoint(dimension, origin.x, origin.y, origin.z, 32.0D));
    }

    public static void sendVibration(EntityPlayerMP player, Vec3d origin, BlockPos target, int ticks) {
        CHANNEL.sendTo(new PacketVibration(player.world.provider.getDimension(), origin, target, ticks), player);
    }

    public static void sendSculkParticles(World world, BlockPos pos, int effect) {
        int dimension = world.provider.getDimension();
        CHANNEL.sendToAllAround(new PacketSculkParticles(dimension, pos, effect),
                new NetworkRegistry.TargetPoint(dimension, pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D, 64.0D));
    }

    public static void sendSculkParticles(EntityPlayerMP player, BlockPos pos, int effect) {
        CHANNEL.sendTo(new PacketSculkParticles(player.world.provider.getDimension(), pos, effect), player);
    }

    public static void sendSonicBoom(World world, Vec3d start, Vec3d direction) {
        int dimension = world.provider.getDimension();
        CHANNEL.sendToAllAround(new PacketSonicBoom(dimension, start, direction),
                new NetworkRegistry.TargetPoint(dimension, start.x, start.y, start.z, 64.0D));
    }

    public static void sendRiptideState(EntityPlayerMP player, int ticks) {
        PacketRiptideState packet = new PacketRiptideState(player.getEntityId(), ticks);
        CHANNEL.sendToAllTracking(packet, player);
        CHANNEL.sendTo(packet, player);
    }

    public static void sendDrownedConverting(EntityLivingBase entity,
                                             boolean converting) {
        PacketDrownedConverting packet = new PacketDrownedConverting(entity, converting);
        CHANNEL.sendToAllTracking(packet, entity);
        if (entity instanceof EntityPlayerMP) {
            CHANNEL.sendTo(packet, (EntityPlayerMP) entity);
        }
    }

    public static void sendDrownedConverting(EntityPlayerMP player,
                                             EntityLivingBase entity,
                                             boolean converting) {
        if (converting) {
            CHANNEL.sendTo(new PacketDrownedConverting(entity, true), player);
        }
    }

    public static void sendMooshroomState(
            EntityMooshroom entity, boolean brown) {
        CHANNEL.sendToAllTracking(new PacketMooshroomState(entity, brown), entity);
    }

    public static void sendMooshroomState(EntityPlayerMP player,
            EntityMooshroom entity, boolean brown) {
        CHANNEL.sendTo(new PacketMooshroomState(entity, brown), player);
    }

    public static void sendFluidloggedChunk(EntityPlayerMP player, World world,
                                            int chunkX, int chunkZ,
                                            Long2ObjectMap<String> fluids) {
        CHANNEL.sendTo(new PacketFluidloggedChunk(world.provider.getDimension(), chunkX, chunkZ,
                fluids), player);
    }

    public static void sendFluidloggedUpdate(World world, BlockPos pos, String fluidName) {
        CHANNEL.sendToAllAround(new PacketFluidloggedUpdate(world.provider.getDimension(), pos,
                        fluidName),
                new NetworkRegistry.TargetPoint(world.provider.getDimension(), pos.getX() + 0.5D,
                        pos.getY() + 0.5D, pos.getZ() + 0.5D, 256.0D));
    }
}
