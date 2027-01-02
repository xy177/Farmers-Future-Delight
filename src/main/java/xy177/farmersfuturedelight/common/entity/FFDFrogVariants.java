package xy177.farmersfuturedelight.common.entity;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.BiPredicate;
import javax.annotation.Nullable;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.event.entity.living.LivingSpawnEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.Event;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import xy177.farmersfuturedelight.FarmerFutureDelight;

@Mod.EventBusSubscriber(modid = FarmerFutureDelight.MODID)
public final class FFDFrogVariants {
    private static volatile Map<ResourceLocation, Definition> variants = Collections.emptyMap();

    private FFDFrogVariants() { }

    public static synchronized void register(ResourceLocation id, ResourceLocation texture,
                                             BiPredicate<World, BlockPos> matches,
                                             BiPredicate<World, BlockPos> spawnAllowed) {
        Objects.requireNonNull(id, "id");
        for (int i = 0; i < EntityFrog.Variant.COUNT; i++) {
            EntityFrog.Variant builtin = EntityFrog.Variant.byOrdinal(i);
            if (builtin.getRegistryName().equals(id)) {
                throw new IllegalArgumentException("Reserved frog variant ID: " + id);
            }
        }
        if (variants.containsKey(id)) throw new IllegalArgumentException("Duplicate frog variant ID: " + id);
        Definition definition = new Definition(id, Objects.requireNonNull(texture, "texture"),
                Objects.requireNonNull(matches, "matches"), Objects.requireNonNull(spawnAllowed, "spawnAllowed"));
        Map<ResourceLocation, Definition> updated = new LinkedHashMap<>(variants);
        updated.put(id, definition);
        variants = Collections.unmodifiableMap(updated);
    }

    @Nullable
    static Definition match(World world, BlockPos pos) {
        for (Definition variant : variants.values()) {
            if (variant.matches.test(world, pos)) return variant;
        }
        return null;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onNaturalSpawn(LivingSpawnEvent.CheckSpawn event) {
        if (!(event.getEntityLiving() instanceof EntityFrog) || event.isSpawner()
                || event.getWorld().isRemote || event.getResult() != Event.Result.DEFAULT) return;
        BlockPos pos = new BlockPos(event.getX(), event.getY(), event.getZ());
        Definition variant = match(event.getWorld(), pos);
        if (variant != null && !variant.spawnAllowed.test(event.getWorld(), pos)) {
            event.setResult(Event.Result.DENY);
        }
    }

    @Nullable
    public static ResourceLocation getTexture(ResourceLocation id) {
        Definition variant = variants.get(id);
        return variant == null ? null : variant.texture;
    }

    static final class Definition {
        final ResourceLocation id;
        final ResourceLocation texture;
        final BiPredicate<World, BlockPos> matches;
        final BiPredicate<World, BlockPos> spawnAllowed;

        private Definition(ResourceLocation id, ResourceLocation texture,
                           BiPredicate<World, BlockPos> matches, BiPredicate<World, BlockPos> spawnAllowed) {
            this.id = id;
            this.texture = texture;
            this.matches = matches;
            this.spawnAllowed = spawnAllowed;
        }
    }
}
