package xy177.farmersfuturedelight.common.registry;

import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.common.registry.GameRegistry;

import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.tile.TileEntityBeehive;
import xy177.farmersfuturedelight.common.tile.TileEntityBrushable;
import xy177.farmersfuturedelight.common.tile.TileEntityCaveVines;
import xy177.farmersfuturedelight.common.tile.TileEntityConduit;
import xy177.farmersfuturedelight.common.tile.TileEntityDecoratedPot;
import xy177.farmersfuturedelight.common.tile.TileEntityNetherVines;
import xy177.farmersfuturedelight.common.tile.TileEntitySculkCatalyst;
import xy177.farmersfuturedelight.common.tile.TileEntitySculkSensor;
import xy177.farmersfuturedelight.common.tile.TileEntitySculkShrieker;

public final class FFDTileEntities {
    private FFDTileEntities() {
    }

    public static void register() {
        GameRegistry.registerTileEntity(xy177.farmersfuturedelight.common.tile.TileEntityPotentSulfur.class,
                new ResourceLocation(FarmerFutureDelight.MODID, "potent_sulfur"));
        GameRegistry.registerTileEntity(xy177.farmersfuturedelight.common.tile.TileEntityCopperChest.class,
                new ResourceLocation(FarmerFutureDelight.MODID, "copper_chest"));
        GameRegistry.registerTileEntity(xy177.farmersfuturedelight.common.tile.TileEntityCopperGolemStatue.class,
                new ResourceLocation(FarmerFutureDelight.MODID, "copper_golem_statue"));
        GameRegistry.registerTileEntity(xy177.farmersfuturedelight.common.tile.TileEntityCreakingHeart.class,
                new ResourceLocation(FarmerFutureDelight.MODID, "creaking_heart"));
        GameRegistry.registerTileEntity(TileEntityBrushable.class,
                new ResourceLocation(FarmerFutureDelight.MODID, "brushable_block"));
        GameRegistry.registerTileEntity(TileEntityDecoratedPot.class,
                new ResourceLocation(FarmerFutureDelight.MODID, "decorated_pot"));
        GameRegistry.registerTileEntity(xy177.farmersfuturedelight.common.tile.TileEntityDisplayShelf.class,
                new ResourceLocation(FarmerFutureDelight.MODID, "shelf"));
        GameRegistry.registerTileEntity(xy177.farmersfuturedelight.common.tile.TileEntityChiseledBookshelf.class,
                new ResourceLocation(FarmerFutureDelight.MODID, "chiseled_bookshelf"));
        GameRegistry.registerTileEntity(xy177.farmersfuturedelight.common.tile.TileEntityPiglinHead.class,
                new ResourceLocation(FarmerFutureDelight.MODID, "piglin_head"));
        GameRegistry.registerTileEntity(xy177.farmersfuturedelight.common.tile.TileEntityHangingSign.class,
                new ResourceLocation(FarmerFutureDelight.MODID, "hanging_sign"));
        GameRegistry.registerTileEntity(TileEntitySculkCatalyst.class,
                new ResourceLocation(FarmerFutureDelight.MODID, "sculk_catalyst"));
        GameRegistry.registerTileEntity(TileEntitySculkSensor.class,
                new ResourceLocation(FarmerFutureDelight.MODID, "sculk_sensor"));
        GameRegistry.registerTileEntity(TileEntitySculkShrieker.class,
                new ResourceLocation(FarmerFutureDelight.MODID, "sculk_shrieker"));
        GameRegistry.registerTileEntity(xy177.farmersfuturedelight.common.tile.TileEntityJigsaw.class,
                new ResourceLocation(FarmerFutureDelight.MODID, "jigsaw"));
        GameRegistry.registerTileEntity(xy177.farmersfuturedelight.common.tile.TileEntityCampfire.class,
                new ResourceLocation(FarmerFutureDelight.MODID, "campfire"));
        GameRegistry.registerTileEntity(xy177.farmersfuturedelight.common.tile.TileEntityCookingFurnace.class,
                new ResourceLocation(FarmerFutureDelight.MODID, "cooking_furnace"));
        GameRegistry.registerTileEntity(xy177.farmersfuturedelight.common.tile.TileEntityComposter.class,
                new ResourceLocation(FarmerFutureDelight.MODID, "composter"));
        GameRegistry.registerTileEntity(xy177.farmersfuturedelight.common.tile.TileEntityBarrel.class,
                new ResourceLocation(FarmerFutureDelight.MODID, "barrel"));
        GameRegistry.registerTileEntity(xy177.farmersfuturedelight.common.tile.TileEntityStonecutter.class,
                new ResourceLocation(FarmerFutureDelight.MODID, "stonecutter"));
        GameRegistry.registerTileEntity(xy177.farmersfuturedelight.common.tile.TileEntityDriedGhast.class,
                new ResourceLocation(FarmerFutureDelight.MODID, "dried_ghast"));
        GameRegistry.registerTileEntity(xy177.farmersfuturedelight.common.tile.TileEntityCrafter.class,
                new ResourceLocation(FarmerFutureDelight.MODID, "crafter"));
        GameRegistry.registerTileEntity(xy177.farmersfuturedelight.common.tile.TileEntityTrialSpawner.class,
                new ResourceLocation(FarmerFutureDelight.MODID, "trial_spawner"));
        GameRegistry.registerTileEntity(xy177.farmersfuturedelight.common.tile.TileEntityVault.class,
                new ResourceLocation(FarmerFutureDelight.MODID, "vault"));
        GameRegistry.registerTileEntity(xy177.farmersfuturedelight.common.tile.TileEntityGrindstone.class,
                new ResourceLocation(FarmerFutureDelight.MODID, "grindstone"));
        GameRegistry.registerTileEntity(xy177.farmersfuturedelight.common.tile.TileEntityCartographyTable.class,
                new ResourceLocation(FarmerFutureDelight.MODID, "cartography_table"));
        GameRegistry.registerTileEntity(xy177.farmersfuturedelight.common.tile.TileEntityLectern.class,
                new ResourceLocation(FarmerFutureDelight.MODID, "lectern"));
        GameRegistry.registerTileEntity(xy177.farmersfuturedelight.common.tile.TileEntityBell.class,
                new ResourceLocation(FarmerFutureDelight.MODID, "bell"));
        GameRegistry.registerTileEntity(TileEntityBeehive.class,
                new ResourceLocation(FarmerFutureDelight.MODID, "beehive"));
        GameRegistry.registerTileEntity(TileEntityCaveVines.class,
                new ResourceLocation(FarmerFutureDelight.MODID, "cave_vines"));
        GameRegistry.registerTileEntity(TileEntityNetherVines.class,
                new ResourceLocation(FarmerFutureDelight.MODID, "nether_vines"));
        GameRegistry.registerTileEntity(TileEntityConduit.class,
                new ResourceLocation(FarmerFutureDelight.MODID, "conduit"));
    }
}
