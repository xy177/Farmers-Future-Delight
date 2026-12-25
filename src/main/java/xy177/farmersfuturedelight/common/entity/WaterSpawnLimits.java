package xy177.farmersfuturedelight.common.entity;

import it.unimi.dsi.fastutil.objects.ObjectIterator;
import it.unimi.dsi.fastutil.objects.Reference2IntMap;
import it.unimi.dsi.fastutil.objects.Reference2IntOpenHashMap;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EnumCreatureType;
import net.minecraft.entity.passive.EntitySquid;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.WorldServer;
import net.minecraft.world.biome.Biome;

public final class WaterSpawnLimits {
    private Reference2IntOpenHashMap<EntityPlayer> counts;
    private ChunkPos chunk;
    private boolean checked;
    private boolean allowed;

    public void beginChunk(ChunkPos chunk) {
        this.chunk = chunk;
        checked = false;
    }

    public static boolean inRange(EntityPlayer player, int x, int z) {
        double dx = player.posX - (x * 16.0D + 8.0D);
        double dz = player.posZ - (z * 16.0D + 8.0D);
        return dx * dx + dz * dz < 128.0D * 128.0D;
    }

    public void count(Entity entity) {
        if (entity.isDead || !entity.isCreatureType(EnumCreatureType.WATER_CREATURE, true)) return;
        ObjectIterator<Reference2IntMap.Entry<EntityPlayer>> it = counts.reference2IntEntrySet().fastIterator();
        while (it.hasNext()) {
            Reference2IntMap.Entry<EntityPlayer> entry = it.next();
            if (inRange(entry.getKey(), entity.chunkCoordX, entity.chunkCoordZ)) {
                entry.setValue(entry.getIntValue() + 1);
            }
        }
    }

    public boolean hasRoom(WorldServer world) {
        if (checked) return allowed;
        if (counts == null) {
            counts = new Reference2IntOpenHashMap<>();
            for (EntityPlayer player : world.playerEntities) {
                if (!player.isSpectator()) counts.put(player, 0);
            }
            for (Entity entity : world.loadedEntityList) count(entity);
        }
        int limit = EnumCreatureType.WATER_CREATURE.getMaxNumberOfCreature();
        checked = true;
        allowed = false;
        ObjectIterator<Reference2IntMap.Entry<EntityPlayer>> it = counts.reference2IntEntrySet().fastIterator();
        while (it.hasNext()) {
            Reference2IntMap.Entry<EntityPlayer> entry = it.next();
            if (entry.getIntValue() < limit && inRange(entry.getKey(), chunk.x, chunk.z)) {
                allowed = true;
                break;
            }
        }
        return allowed;
    }

    public static boolean managed(Biome.SpawnListEntry entry) {
        return entry != null && (entry.entityClass == EntityNautilus.class
                || entry.entityClass == EntitySquid.class || entry.entityClass == EntityDolphin.class);
    }

    public static Biome.SpawnListEntry select(WorldServer world, EnumCreatureType type, BlockPos pos,
                                               WaterSpawnLimits limits) {
        Biome.SpawnListEntry entry = world.getSpawnListEntryForTypeAt(type, pos);
        if (type == EnumCreatureType.WATER_CREATURE && managed(entry) && !limits.hasRoom(world)) return null;
        return entry;
    }

    public static int attempts(Biome.SpawnListEntry entry, int original, WorldServer world) {
        if (!managed(entry) || entry.minGroupCount < 1 || entry.maxGroupCount < entry.minGroupCount) return original;
        if (entry.minGroupCount == entry.maxGroupCount) return entry.minGroupCount;
        return entry.minGroupCount + world.rand.nextInt(entry.maxGroupCount - entry.minGroupCount + 1);
    }

    public static boolean spawn(WorldServer world, Entity entity, WaterSpawnLimits limits) {
        boolean added = world.spawnEntity(entity);
        if (added && limits.counts != null) limits.count(entity);
        return added;
    }
}
