package xy177.farmersfuturedelight.common.worldgen;

import java.util.Random;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.gen.structure.StructureBoundingBox;
import net.minecraft.world.gen.structure.StructureComponentTemplate;
import net.minecraft.world.gen.structure.WoodlandMansionPieces;
import net.minecraft.world.gen.structure.template.PlacementSettings;
import net.minecraft.world.gen.structure.template.Template;
import net.minecraftforge.fml.common.registry.EntityEntry;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import xy177.farmersfuturedelight.common.FFDCompat;
import xy177.farmersfuturedelight.common.FFDConfig;
import xy177.farmersfuturedelight.common.registry.FFDEntities;

public final class FFDMansionAllayHooks {
    private static final String ALLAY_GROUP_MARKER = "Group of Allays";
    private static final BlockPos PRISON_SIZE = new BlockPos(15, 8, 15);
    private static final BlockPos[] PRISON_CELLS = {
            new BlockPos(2, 2, 8), new BlockPos(4, 2, 2),
            new BlockPos(5, 2, 12), new BlockPos(12, 2, 12)
    };

    private FFDMansionAllayHooks() {
    }

    public static void onDataMarker(String marker, BlockPos position, World world, Random random) {
        if (world.isRemote || !ALLAY_GROUP_MARKER.equals(marker)
                || getAllayEntry() == null) {
            return;
        }
        spawnGroup(world, position, random);
    }

    public static void onTemplatePlaced(StructureComponentTemplate piece, World world,
                                        StructureBoundingBox bounds, Template template,
                                        BlockPos origin, PlacementSettings settings) {
        if (piece.getClass() != WoodlandMansionPieces.MansionTemplate.class || world.isRemote
                || !PRISON_SIZE.equals(template.getSize()) || getAllayEntry() == null
                || !"2x2_a1".equals(piece.createStructureBaseNBT().getString("Template"))
                || template.getDataBlocks(origin, settings.copy().setBoundingBox(null))
                        .containsValue(ALLAY_GROUP_MARKER)) {
            return;
        }
        for (BlockPos cell : PRISON_CELLS) {
            BlockPos position = Template.transformedBlockPos(settings, cell).add(origin);
            if (bounds.isVecInside(position) && world.isAirBlock(position)) {
                spawnGroup(world, position, new Random(world.getSeed() ^ position.toLong()));
            }
        }
    }

    private static void spawnGroup(World world, BlockPos position, Random random) {
        EntityEntry entry = getAllayEntry();
        if (entry == null) {
            return;
        }
        int count = random.nextInt(3) + 1;
        for (int index = 0; index < count; index++) {
            Entity allay = entry.newInstance(world);
            if (!(allay instanceof EntityLiving)) {
                continue;
            }
            double angle = Math.PI * 2.0D * index / count;
            double radius = count == 1 ? 0.0D : 0.22D;
            allay.setLocationAndAngles(position.getX() + 0.5D + Math.cos(angle) * radius,
                    position.getY(), position.getZ() + 0.5D + Math.sin(angle) * radius,
                    random.nextFloat() * 360.0F, 0.0F);
            ((EntityLiving) allay).enablePersistence();
            world.spawnEntity(allay);
        }
    }

    private static EntityEntry getAllayEntry() {
        if (FFDEntities.isLocalAllayEnabled()) {
            return ForgeRegistries.ENTITIES.getValue(FFDEntities.ALLAY_ID);
        }
        if (FFDConfig.allayMode != FFDConfig.FeatureMode.AUTO) {
            return null;
        }
        return FFDCompat.getExternalEntityEntry(FFDCompat.Feature.ALLAY, "allay");
    }
}
