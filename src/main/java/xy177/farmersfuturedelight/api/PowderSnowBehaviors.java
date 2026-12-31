package xy177.farmersfuturedelight.api;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityList;
import net.minecraft.util.ResourceLocation;

public final class PowderSnowBehaviors {
    private static final Set<ResourceLocation> WALKABLE = ConcurrentHashMap.newKeySet();
    private static final Set<ResourceLocation> FREEZE_IMMUNE = ConcurrentHashMap.newKeySet();
    private static final Set<ResourceLocation> MOVEMENT_IMMUNE = ConcurrentHashMap.newKeySet();
    private static volatile Predicate<Entity> walkable = entity -> false;
    private static volatile Predicate<Entity> freezeImmune = entity -> false;
    private static volatile Predicate<Entity> movementImmune = entity -> false;

    private PowderSnowBehaviors() {
    }

    public static void registerWalkable(ResourceLocation entityId) {
        WALKABLE.add(entityId);
    }

    public static synchronized void registerWalkable(Predicate<Entity> condition) {
        walkable = walkable.or(condition);
    }

    public static void registerFreezeImmune(ResourceLocation entityId) {
        FREEZE_IMMUNE.add(entityId);
    }

    public static synchronized void registerFreezeImmune(Predicate<Entity> condition) {
        freezeImmune = freezeImmune.or(condition);
    }

    public static void registerMovementImmune(ResourceLocation entityId) {
        MOVEMENT_IMMUNE.add(entityId);
    }

    public static synchronized void registerMovementImmune(Predicate<Entity> condition) {
        movementImmune = movementImmune.or(condition);
    }

    public static boolean isWalkable(ResourceLocation entityId) {
        return entityId != null && WALKABLE.contains(entityId);
    }

    public static boolean isFreezeImmune(ResourceLocation entityId) {
        return entityId != null && FREEZE_IMMUNE.contains(entityId);
    }

    public static boolean matchesWalkableCondition(Entity entity) {
        return walkable.test(entity);
    }

    public static boolean matchesFreezeImmuneCondition(Entity entity) {
        return freezeImmune.test(entity);
    }

    public static boolean isMovementImmune(Entity entity) {
        if (!MOVEMENT_IMMUNE.isEmpty()) {
            ResourceLocation id = EntityList.getKey(entity);
            if (id != null && MOVEMENT_IMMUNE.contains(id)) return true;
        }
        return movementImmune.test(entity);
    }
}
