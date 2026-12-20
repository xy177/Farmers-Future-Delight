package xy177.farmersfuturedelight.common.raid;

import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityList;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.monster.EntityVindicator;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.Enchantments;
import net.minecraft.init.Items;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.play.server.SPacketSoundEffect;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.WorldEntitySpawner;
import net.minecraft.world.WorldServer;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.fml.common.eventhandler.Event;
import xy177.farmersfuturedelight.api.raid.RaidEventDefinition.Participant;
import xy177.farmersfuturedelight.api.raid.RaidEventDefinition.Wave;
import xy177.farmersfuturedelight.api.raid.RaidScriptRules;
import xy177.farmersfuturedelight.common.entity.EntityPillager;
import xy177.farmersfuturedelight.common.registry.FFDEnchantments;
import xy177.farmersfuturedelight.common.registry.FFDItems;
import xy177.farmersfuturedelight.common.registry.FFDRaidContent;
import xy177.farmersfuturedelight.core.FFDHeightHooks;

final class RaidWaveSpawner {
    private RaidWaveSpawner() { }

    static final class ObstructedSpawn extends IllegalStateException {
        private ObstructedSpawn(String message) { super(message); }
    }

    static final class RejectedSpawn extends IllegalStateException {
        private RejectedSpawn(String message) { super(message); }
    }

    @Nullable
    static BlockPos findPosition(RaidInstance instance, int attempts) {
        return findPosition(instance, attempts, instance.cooldown() / 20);
    }

    @Nullable
    static BlockPos findPosition(RaidInstance instance, int attempts, int seconds) {
        WorldServer world = instance.world();
        RaidScriptRules rules = instance.definition.getScriptRules();
        if (rules != null && rules.hasGeometry()) {
            for (int attempt = 0; attempt < attempts; attempt++) {
                double radius = rules.size() / 2;
                int horizontalX = instance.center.getX() + MathHelper.floor((world.rand.nextDouble() * 2 - 1) * radius);
                int horizontalZ = instance.center.getZ() + MathHelper.floor((world.rand.nextDouble() * 2 - 1) * radius);
                BlockPos column = new BlockPos(horizontalX, instance.center.getY(), horizontalZ);
                if (!world.isBlockLoaded(column)) continue;
                if (!instance.builtIn) {
                    BlockPos position = findCustomGround(instance, column, rules.height());
                    if (position != null) return position;
                    continue;
                }
                BlockPos position = new BlockPos(horizontalX, world.getHeight(horizontalX, horizontalZ), horizontalZ);
                if (!instance.contains(position) || !world.getWorldBorder().contains(position)
                        || !world.isAreaLoaded(position.add(-1, 0, -1), position.add(1, 1, 1))
                        || !FFDRaidManager.isTicking(world, position)) continue;
                if (WorldEntitySpawner.canCreatureTypeSpawnAtLocation(EntityLiving.SpawnPlacementType.ON_GROUND, world, position)) return position;
            }
            return null;
        }
        float distance = Math.max(0.0F, 0.22F * seconds - 0.24F);
        float start = world.rand.nextFloat() * ((float) Math.PI * 2.0F);
        for (int attempt = 0; attempt < attempts; attempt++) {
            float angle = start + (float) Math.PI * attempt / 8.0F;
            int spread = seconds <= 2 ? 8 : 1 + MathHelper.ceil(distance * 2);
            int horizontalX = instance.center.getX() + MathHelper.floor(MathHelper.cos(angle) * 32.0F * distance)
                    + world.rand.nextInt(spread * 2 + 1) - spread;
            int horizontalZ = instance.center.getZ() + MathHelper.floor(MathHelper.sin(angle) * 32.0F * distance)
                    + world.rand.nextInt(spread * 2 + 1) - spread;
            BlockPos column = new BlockPos(horizontalX, instance.center.getY(), horizontalZ);
            if (!world.isAreaLoaded(column.add(-10, 0, -10), column.add(10, 0, 10))) continue;
            if (!instance.builtIn) {
                BlockPos position = findCustomGround(instance, column, instance.definition.getRadius());
                if (position != null && (seconds <= 7 || !RaidVillages.isVillage(world, position))) return position;
                continue;
            }
            BlockPos position = new BlockPos(horizontalX, world.getHeight(horizontalX, horizontalZ), horizontalZ);
            if (seconds > 7 && RaidVillages.isVillage(world, position)) continue;
            if (validVillagePosition(instance, position)) return position;
        }
        return null;
    }

    @Nullable
    static BlockPos findCustomGround(RaidInstance instance, BlockPos column, double verticalRange) {
        WorldServer world = instance.world();
        if (!instance.contains(column) || !world.getWorldBorder().contains(column) || !FFDRaidManager.isTicking(world, column)
                || !world.isAreaLoaded(column.add(-1, 0, -1), column.add(1, 0, 1), false)) return null;
        int top = world.getHeight(column.getX(), column.getZ());
        int minimum = Math.max(FFDHeightHooks.minY(world) + 1, MathHelper.ceil(column.getY() - verticalRange));
        int maximum = Math.min(FFDHeightHooks.maxYExclusive(world) - 2, MathHelper.floor(column.getY() + verticalRange));
        BlockPos.MutableBlockPos candidate = new BlockPos.MutableBlockPos(column.getX(), top, column.getZ());
        if (top >= minimum && top <= maximum && validCustomGround(instance, candidate)) return candidate.toImmutable();

        maximum = Math.min(maximum, top - 1);
        if (minimum > maximum) return null;
        int origin = MathHelper.clamp(column.getY(), minimum, maximum);
        int distance = Math.max(origin - minimum, maximum - origin);
        for (int offset = 0; offset <= distance; offset++) {
            int lower = origin - offset;
            if (lower >= minimum && validCustomGround(instance, candidate.setPos(column.getX(), lower, column.getZ()))) {
                return candidate.toImmutable();
            }
            int upper = origin + offset;
            if (offset != 0 && upper <= maximum && validCustomGround(instance, candidate.setPos(column.getX(), upper, column.getZ()))) {
                return candidate.toImmutable();
            }
        }
        return null;
    }

    private static boolean validCustomGround(RaidInstance instance, BlockPos position) {
        return instance.contains(position) && !instance.world().getBlockState(position).isNormalCube()
                && WorldEntitySpawner.canCreatureTypeSpawnAtLocation(EntityLiving.SpawnPlacementType.ON_GROUND, instance.world(), position);
    }

    static boolean validateScriptedPosition(RaidInstance instance) {
        BlockPos position = instance.scriptedSpawnPosition;
        WorldServer world = instance.world();
        String reason;
        if (FFDHeightHooks.isOutsideBuildHeight(world, position)) reason = "outside build height";
        else if (!world.getWorldBorder().contains(position)) reason = "outside world border";
        else if (!instance.contains(position)) reason = "outside raid range";
        else if (!world.isAreaLoaded(position.add(-1, 0, -1), position.add(1, 0, 1), false)) reason = "area is not loaded";
        else return true;
        FFDRaidManager.LOGGER.warn("Raid {} / {} rejected scripted spawn {} in dimension {}: {}",
                instance.definition.getId(), instance.id, position, world.provider.getDimension(), reason);
        return false;
    }

    static boolean validVillagePosition(RaidInstance instance, BlockPos position) {
        WorldServer world = instance.world();
        return Math.abs(position.getY() - instance.center.getY()) <= 96
                && world.getWorldBorder().contains(position) && FFDRaidManager.isTicking(world, position)
                && (WorldEntitySpawner.canCreatureTypeSpawnAtLocation(EntityLiving.SpawnPlacementType.ON_GROUND, world, position)
                || world.getBlockState(position.down()).getBlock() == Blocks.SNOW_LAYER && world.isAirBlock(position));
    }

    static List<Spawned> spawn(RaidInstance instance, Wave wave, BlockPos position) {
        List<Spawned> entities = new ArrayList<>();
        WorldServer world = instance.world();
        try {
            for (Participant participant : wave.getParticipants()) create(instance, participant, position, null, entities);
            for (Spawned spawned : entities) {
                if (instance.manager.owns(spawned.entity.getUniqueID())) throw new IllegalStateException("Duplicate raid participant UUID");
                FFDRaidCaptains.markToroQuestRaidOrPatrol(spawned.entity);
                if (!world.spawnEntity(spawned.entity)) throw new RejectedSpawn("Raid entity join was rejected: "
                        + EntityList.getKey(spawned.entity) + " at " + position);
            }
            return entities;
        } catch (RuntimeException exception) {
            for (Spawned spawned : entities) {
                spawned.entity.dismountRidingEntity();
                spawned.entity.setDead();
                world.removeEntity(spawned.entity);
            }
            throw exception;
        }
    }

    public static void create(RaidInstance instance, Participant participant, BlockPos position,
                               @Nullable EntityLiving vehicle, List<Spawned> entities) {
        WorldServer world = instance.world();
        for (int count = 0; count < participant.getCount(); count++) {
            Entity created = EntityList.createEntityByIDFromName(participant.getEntity(), world);
            if (!(created instanceof EntityLiving)) throw new IllegalArgumentException("Cannot instantiate raid mob " + participant.getEntity());
            EntityLiving entity = (EntityLiving) created;
            entities.add(new Spawned(entity, participant.isLeader()));
            double spawnY = position.getY() + (instance.builtIn ? 1.0D : 0.0D);
            entity.setLocationAndAngles(position.getX() + 0.5D, spawnY, position.getZ() + 0.5D, 0.0F, 0.0F);
            if (instance.scriptedSpawnPosition != null) validateEntitySpace(entity, world, participant);
            FFDRaidCaptains.prepareSpawn(entity, "event");
            Event.Result allowed = ForgeEventFactory.canEntitySpawn(entity, world, (float) entity.posX, (float) entity.posY, (float) entity.posZ, null);
            if (allowed == Event.Result.DENY) {
                throw new RejectedSpawn("Forge CheckSpawn denied " + participant.getEntity() + " at " + position);
            }
            if (!ForgeEventFactory.doSpecialSpawn(entity, world, (float) entity.posX, (float) entity.posY, (float) entity.posZ, null)) {
                entity.onInitialSpawn(world.getDifficultyForLocation(position), null);
            }
            if (instance.builtIn) buffs(instance, entity);
            NBTTagCompound nbt = entity.writeToNBT(new NBTTagCompound());
            nbt.merge(participant.getNbt());
            entity.readFromNBT(nbt);
            if (!entity.isEntityAlive() || !Float.isFinite(entity.getHealth())) throw new IllegalArgumentException("Raid NBT produced invalid health " + participant.getEntity());
            if (instance.scriptedSpawnPosition != null) {
                entity.setLocationAndAngles(position.getX() + 0.5D, spawnY, position.getZ() + 0.5D, entity.rotationYaw, entity.rotationPitch);
                validateEntitySpace(entity, world, participant);
            }
            if (!entity.isNotColliding()) throw new ObstructedSpawn("Raid spawn has insufficient space for "
                    + participant.getEntity() + " at " + entity.getPosition());
            entity.onGround = instance.scriptedSpawnPosition == null
                    || !world.getCollisionBoxes(entity, entity.getEntityBoundingBox().offset(0, -0.01D, 0)).isEmpty();
            if (participant.isLeader()) FFDRaidCaptains.setLeader(entity, true);
            if (vehicle != null && !entity.startRiding(vehicle, true)) throw new IllegalArgumentException("Raid passenger could not mount its vehicle");
            for (Participant passenger : participant.getPassengers()) create(instance, passenger, position, entity, entities);
        }
    }

    private static void validateEntitySpace(EntityLiving entity, WorldServer world, Participant participant) {
        AxisAlignedBB box = entity.getEntityBoundingBox();
        BlockPos minimum = new BlockPos(box.minX, box.minY, box.minZ);
        BlockPos maximum = new BlockPos(box.maxX, Math.nextDown(box.maxY), box.maxZ);
        if (FFDHeightHooks.isOutsideBuildHeight(world, minimum) || FFDHeightHooks.isOutsideBuildHeight(world, maximum)
                || !world.getWorldBorder().contains(minimum) || !world.getWorldBorder().contains(maximum)) {
            throw new RejectedSpawn("Raid spawn outside world bounds for " + participant.getEntity() + " at " + entity.getPosition());
        }
        if (!world.isAreaLoaded(minimum.add(-1, 0, -1), maximum.add(1, 0, 1), false)) {
            throw new RejectedSpawn("Raid spawn area is not loaded for " + participant.getEntity() + " at " + entity.getPosition());
        }
    }

    public static void buffs(RaidInstance instance, EntityLiving entity) {
        float odds = instance.omenLevel >= 5 ? 0.75F : instance.omenLevel == 4 ? 0.5F
                : instance.omenLevel == 3 ? 0.25F : instance.omenLevel == 2 ? 0.1F : 0.0F;
        int wave = instance.wave + 1;
        if (entity instanceof EntityPillager || RaidDefaults.isPillager(entity)) {
            if (entity.getRNG().nextFloat() <= odds && wave > 3) {
                ItemStack crossbow = FFDItems.effectiveStack(FFDItems.CROSSBOW);
                if (crossbow.isEmpty()) return;
                net.minecraft.enchantment.Enchantment enchantment =
                        net.minecraftforge.fml.common.registry.ForgeRegistries.ENCHANTMENTS.getValue(FFDEnchantments.QUICK_CHARGE.getRegistryName());
                if (enchantment == null) enchantment = net.minecraftforge.fml.common.registry.ForgeRegistries.ENCHANTMENTS
                        .getValue(new net.minecraft.util.ResourceLocation("futuremc:quick_charge"));
                if (enchantment != null) crossbow.addEnchantment(enchantment, wave > 5 ? 2 : 1);
                entity.setItemStackToSlot(EntityEquipmentSlot.MAINHAND, crossbow);
            }
        } else if (entity instanceof EntityVindicator) {
            ItemStack axe = new ItemStack(Items.IRON_AXE);
            if (entity.getRNG().nextFloat() <= odds) axe.addEnchantment(Enchantments.SHARPNESS, wave > 5 ? 2 : 1);
            entity.setItemStackToSlot(EntityEquipmentSlot.MAINHAND, axe);
        }
    }

    static void horn(RaidInstance instance, BlockPos position) {
        WorldServer world = instance.world();
        for (EntityPlayerMP player : world.getPlayers(EntityPlayerMP.class, candidate -> true)) {
            double horizontalX = position.getX() + 0.5D - player.posX;
            double horizontalZ = position.getZ() + 0.5D - player.posZ;
            double distance = Math.sqrt(horizontalX * horizontalX + horizontalZ * horizontalZ);
            if (distance > 64.0D && instance.manager.nearby(player.getPosition(), null, true) != instance) continue;
            double soundX = distance == 0.0D ? player.posX : player.posX + 13.0D * horizontalX / distance;
            double soundZ = distance == 0.0D ? player.posZ : player.posZ + 13.0D * horizontalZ / distance;
            player.connection.sendPacket(new SPacketSoundEffect(FFDRaidContent.RAID_HORN, SoundCategory.NEUTRAL,
                    soundX, player.posY, soundZ, 64.0F, 1.0F));
        }
    }

    static final class Spawned {
        final EntityLiving entity;
        final boolean leader;

        Spawned(EntityLiving entity, boolean leader) {
            this.entity = entity;
            this.leader = leader;
        }
    }
}
