package xy177.farmersfuturedelight.proxy;

import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import xy177.farmersfuturedelight.common.entity.EntityGlowSquid;
import xy177.farmersfuturedelight.common.entity.EntityRavager;
import net.minecraft.entity.passive.EntitySquid;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;

public class CommonProxy {
    public boolean isRedstoneDot(BlockPos pos) {
        return false;
    }

    public void handleRedstoneDots(int dimension, int chunkX, int chunkZ, long[] positions) {
    }

    public void handleAgeLockState(int dimension, int entityId, boolean locked, int timer) {
    }

    public void spawnAgeLockParticle(net.minecraft.entity.EntityLivingBase entity, boolean locked) {
    }

    public void handleCookingBook(net.minecraft.nbt.NBTTagCompound data) {
    }

    public void handleMapDecorations(String mapName, net.minecraft.nbt.NBTTagCompound decorations) {
    }

    public void openJigsaw(xy177.farmersfuturedelight.common.tile.TileEntityJigsaw tile) {
    }

    public void handleVillagerState(int dimension, int entityId,
                                    net.minecraft.nbt.NBTTagCompound state) {
    }

    public void handleMerchantState(xy177.farmersfuturedelight.common.network.PacketMerchantState state) {
    }

    public Object getWorkstationGui(int id, net.minecraft.entity.player.EntityPlayer player,
                                    World world, BlockPos pos) {
        return null;
    }

    public boolean isHoldingScaffolding() {
        return false;
    }

    public void preInit(FMLPreInitializationEvent event) {
    }

    public void init() {
    }

    public void refreshArmorTrimMaterials() {
    }

    public void spawnGlowParticle(EntityGlowSquid squid) {
    }

    public void spawnGlowInkParticles(EntityGlowSquid squid) {
    }

    public void spawnSquidInkParticles(EntitySquid squid) {
    }

    public void spawnSporeBlossomParticle(World world, double x, double y, double z,
                                          boolean ambient) {
    }

    public boolean isRiderJumping(net.minecraft.entity.player.EntityPlayer player) {
        return false;
    }

    public void spawnDriedGhastParticle(World world, double x, double y, double z, boolean wet, double speedY) {
    }

    public void spawnHoneyDripParticle(World world, double x, double y, double z) {
    }

    public void spawnFallingNectarParticle(World world, double x, double y, double z) {
    }

    public void spawnDripstoneParticle(World world, double x, double y, double z,
                                       boolean lava) {
    }

    public void spawnSulfurEffect(World world, BlockPos source, int depth, boolean eruption) {
    }

    public void spawnSulfurBubble(World world, double x, double y, double z) {
    }

    public void spawnSulfurCubeLanding(xy177.farmersfuturedelight.common.entity.EntitySulfurCube cube) {
    }

    public void spawnSmallFlameParticle(World world, double x, double y, double z) {
    }

    public void tickTrialSpawnerEffects(World world, BlockPos pos,
            xy177.farmersfuturedelight.common.block.BlockTrialSpawner.Stage stage, boolean ominous) {
    }

    public void tickVaultEffects(xy177.farmersfuturedelight.common.tile.TileEntityVault vault,
            net.minecraft.block.state.IBlockState state) {
    }

    public void spawnSoulFlameParticle(World world, double x, double y, double z) {
    }

    public void spawnCopperFlameParticle(World world, double x, double y, double z) {
    }

    public void spawnCryingObsidianParticle(World world, double x, double y, double z) {
    }

    public void spawnReversePortalParticle(World world, double x, double y, double z, double speed) {
    }

    public void spawnCampfireSmoke(World world, double x, double y, double z,
                                   boolean signalFire) {
    }

    public void crafterEffect(World world, BlockPos pos, int event, int data) {
    }

    public void spawnConduitParticle(World world, double x, double y, double z,
                                     double motionX, double motionY, double motionZ) {
    }

    public void spawnBubbleColumnParticle(World world, double x, double y, double z,
                                          double motionX, double motionY, double motionZ,
                                          boolean dragDown) {
    }

    public void handleDripstoneParticle(double x, double y, double z, boolean lava) {
    }

    public void handleVibration(int dimension, net.minecraft.util.math.Vec3d origin, BlockPos target, int ticks) {
    }

    public void handleSculkParticles(int dimension, BlockPos pos, int effect) {
    }

    public void handleWindGust(int dimension, Vec3d center, boolean large) {
    }

    public void handlePaleTrail(int dimension, Vec3d origin, Vec3d target, int color, int duration) {
    }

    public void handleSonicBoom(int dimension, Vec3d start, Vec3d direction) {
    }

    public void handleVerticalBiomes(int dimension, int chunkX, int chunkZ,
                                    xy177.farmersfuturedelight.common.world.biome.FFDVerticalBiomeData biomes) {
    }

    public void handleRiptideState(int entityId, int ticks) {
    }

    public void handleImmediateRespawnRule(boolean enabled) {
    }

    public void handleLocatorBar(xy177.farmersfuturedelight.common.network.PacketLocatorBar message) {
    }

    public void handleLastDeathLocation(int dimension, BlockPos pos) {
    }

    public void handleRavagerRoar(EntityRavager ravager) {
    }

    public void handleDrownedConverting(int dimension, int entityId, boolean converting) {
    }

    public void handleMooshroomState(int dimension, int entityId, boolean brown) {
    }

    public void handleFarmAnimalVariant(int dimension, int entityId, int variant) {
    }

    public void handleFluidloggedChunk(int dimension, int chunkX, int chunkZ,
                                       Long2ObjectMap<String> fluids) {
    }

    public void handleFluidloggedUpdate(int dimension, BlockPos pos, String fluidName) {
    }

    public World getClientWorld() {
        return null;
    }

    public void handleStoredFluidChunk(int dimension, int x, int z,
                                       net.minecraft.nbt.NBTTagCompound data, boolean replace) {}

    public void handleMigrationPrompt(String token, String host, String fluid, boolean convertible) {}

    public AxisAlignedBB getLightSelectionBox(IBlockAccess world, BlockPos pos) {
        return net.minecraft.block.Block.NULL_AABB;
    }

    public String getLanguageCode() {
        return "en_us";
    }

    public void spawnSoulParticle(net.minecraft.entity.EntityLivingBase entity) { }

    public void spawnTrialEffectParticle(World world, double x, double y, double z, int effect) { }

    public void spawnOminousItemParticles(xy177.farmersfuturedelight.common.entity.EntityOminousItemSpawner entity) { }
}
