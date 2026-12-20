package xy177.farmersfuturedelight.api.biome;

import java.util.function.Consumer;
import java.util.function.Predicate;
import net.minecraftforge.fml.common.eventhandler.Event;
import xy177.farmersfuturedelight.common.world.modern.StructureDecorationStage;

public final class VerticalBiomeRegistrationEvent extends Event {
    public VerticalBiomeDefinition register(VerticalBiomeDefinition definition) {
        return VerticalBiomeRegistry.register(definition);
    }

    public void registerStructureDecoration(Predicate<StructureDecorationContext.ChunkInfo> matches,
                                            Consumer<StructureDecorationContext> decorate) {
        StructureDecorationStage.register(matches, decorate);
    }

    public void registerDecorationTerrain(Predicate<StructureDecorationContext.ChunkInfo> matches) {
        StructureDecorationStage.registerTerrain(matches);
    }

    public void registerDecorationTerrain(Predicate<StructureDecorationContext.ChunkInfo> matches,
                                          VerticalBiomeDefinition.Stage... stages) {
        StructureDecorationStage.registerTerrain(matches, stages);
    }

    public void registerStructureDecoration(Predicate<StructureDecorationContext.ChunkInfo> matches,
                                            Consumer<StructureDecorationContext> decorate,
                                            Consumer<StructureDecorationContext> preview) {
        StructureDecorationStage.register(matches, decorate, preview);
    }
}
