package xy177.farmersfuturedelight.common.tile;

import com.google.gson.JsonObject;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityList;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.IEntityLivingData;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.JsonToNBT;
import net.minecraft.nbt.NBTException;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTUtil;
import net.minecraft.network.play.server.SPacketUpdateTileEntity;
import net.minecraft.potion.PotionEffect;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ITickable;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.storage.loot.LootContext;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.block.BlockTrialSpawner;
import xy177.farmersfuturedelight.common.block.BlockTrialSpawner.Stage;
import xy177.farmersfuturedelight.common.entity.EntityOminousItemSpawner;
import xy177.farmersfuturedelight.common.registry.FFDRaidContent;
import xy177.farmersfuturedelight.common.registry.FFDSounds;

public final class TileEntityTrialSpawner extends TileEntity implements ITickable {
    private static final int PLAYER_RANGE = 14;
    private static final int COOLDOWN = 36000;
    private final Set<UUID> players = new LinkedHashSet<>();
    private final Set<UUID> mobs = new LinkedHashSet<>();
    private String profile = "";
    private NBTTagCompound customMob = new NBTTagCompound();
    private int spawned;
    private int nextMob = -1;
    private long nextSpawn;
    private long nextOminousItem;
    private long cooldownEnd;
    private long nextReward;
    private String rewardTable = "";
    private Config cachedConfig;
    private List<ItemStack> ominousItems;
    private boolean cachedOminous;
    private Entity displayEntity;
    private double displayRotation;
    private double previousDisplayRotation;

    public void setProfile(String profile) {
        this.profile = profile;
        customMob = new NBTTagCompound();
        nextMob = -1;
        cachedConfig = null;
        displayEntity = null;
        sync();
    }

    public void setMob(ResourceLocation id) {
        profile = "";
        customMob = new NBTTagCompound();
        customMob.setString("id", id.toString());
        nextMob = -1;
        cachedConfig = null;
        displayEntity = null;
        sync();
    }

    public Entity getDisplayEntity() {
        if (displayEntity == null && world != null) {
            Config config = config(ominous());
            if (config != null) displayEntity = EntityList.createEntityFromNBT(config.mob(nextMob).entity.copy(), world);
        }
        return displayEntity;
    }

    public double getDisplayRotation(float partial) {
        return previousDisplayRotation + (displayRotation - previousDisplayRotation) * partial;
    }

    public boolean ominous() { return world.getBlockState(pos).getValue(BlockTrialSpawner.OMINOUS); }
    public Stage stage() { return world.getBlockState(pos).getValue(BlockTrialSpawner.STAGE); }

    public Config config(boolean ominous) {
        if (cachedConfig != null && cachedOminous == ominous) return cachedConfig;
        cachedOminous = ominous;
        if (profile.isEmpty()) {
            cachedConfig = customMob.hasKey("id") ? new Config(java.util.Collections.singletonList(
                    new SpawnPotential(customMob, null, 0, 1)), 4, 6, 2, 2, 1, 40) : null;
            return cachedConfig;
        }
        String resource = "/assets/" + FarmerFutureDelight.MODID + "/trial_spawner/" + profile
                + (ominous ? "/ominous.json" : "/normal.json");
        try (InputStream stream = getClass().getResourceAsStream(resource)) {
            if (stream == null) return null;
            JsonObject json = new JsonParser().parse(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
            List<SpawnPotential> potentials = new ArrayList<>();
            for (JsonElement entry : json.getAsJsonArray("spawn_potentials")) {
                JsonObject potential = entry.getAsJsonObject();
                JsonObject data = potential.getAsJsonObject("data");
                NBTTagCompound mob = JsonToNBT.getTagFromJson(data.getAsJsonObject("entity").toString());
                String id = mob.getString("id");
                if ("minecraft:breeze".equals(id) || "minecraft:bogged".equals(id)) {
                    mob.setString("id", id.replace("minecraft:", FarmerFutureDelight.MODID + ":"));
                }
                JsonObject equipment = data.getAsJsonObject("equipment");
                ResourceLocation table = equipment == null ? null : new ResourceLocation(FarmerFutureDelight.MODID,
                        new ResourceLocation(equipment.get("loot_table").getAsString()).getResourcePath());
                float dropChance = equipment == null ? 0 : equipment.get("slot_drop_chances").getAsFloat();
                potentials.add(new SpawnPotential(mob, table, dropChance, number(potential, "weight", 1).intValue()));
            }
            cachedConfig = new Config(potentials, number(json, "spawn_range", 4).intValue(),
                    number(json, "total_mobs", 6).floatValue(), number(json, "simultaneous_mobs", 2).floatValue(),
                    number(json, "total_mobs_added_per_player", 2).floatValue(),
                    number(json, "simultaneous_mobs_added_per_player", 1).floatValue(),
                    number(json, "ticks_between_spawn", 40).intValue());
            return cachedConfig;
        } catch (java.io.IOException | NBTException e) {
            throw new IllegalStateException("Invalid trial spawner configuration " + profile, e);
        }
    }

    public static Number number(JsonObject json, String name, Number fallback) {
        return json.has(name) ? json.get(name).getAsNumber() : fallback;
    }

    @Override public void update() {
        IBlockState state = world.getBlockState(pos);
        if (!(state.getBlock() instanceof BlockTrialSpawner)) return;
        Stage stage = stage();
        if (world.isRemote) {
            tickClient(stage);
            return;
        }
        long now = world.getTotalWorldTime();
        Config config = config(ominous());
        if (config == null) {
            transition(Stage.INACTIVE);
            return;
        }
        if (stage == Stage.INACTIVE) {
            transition(Stage.WAITING_FOR_PLAYERS);
            return;
        }
        if (stage == Stage.WAITING_FOR_PLAYERS || stage == Stage.ACTIVE || stage == Stage.COOLDOWN) {
            if (world.getDifficulty() == EnumDifficulty.PEACEFUL || !world.getGameRules().getBoolean("doMobSpawning")) {
                if (stage == Stage.ACTIVE) { reset(); transition(Stage.WAITING_FOR_PLAYERS); }
                return;
            }
            if ((pos.toLong() + now) % 20 == 0) detectPlayers(now, stage);
            stage = stage();
        }
        if (stage == Stage.WAITING_FOR_PLAYERS && !players.isEmpty()) {
            transition(Stage.ACTIVE);
        } else if (stage == Stage.ACTIVE) {
            tickActive(now, config(ominous()));
        } else if (stage == Stage.WAITING_FOR_REWARD_EJECTION && now >= nextReward) {
            play(FFDSounds.TRIAL_SPAWNER_OPEN_SHUTTER);
            transition(Stage.EJECTING_REWARD);
        } else if (stage == Stage.EJECTING_REWARD && (now - (cooldownEnd - COOLDOWN)) % 30L == 0L) {
            if (players.isEmpty()) {
                play(FFDSounds.TRIAL_SPAWNER_CLOSE_SHUTTER);
                rewardTable = "";
                transition(Stage.COOLDOWN);
            } else {
                ejectReward();
                players.remove(players.iterator().next());
                markDirty();
            }
        } else if (stage == Stage.COOLDOWN) {
            if (!players.isEmpty()) transition(Stage.ACTIVE);
            else if (now >= cooldownEnd) {
                reset();
                setOminous(false);
                transition(Stage.WAITING_FOR_PLAYERS);
            }
        }
    }

    public void detectPlayers(long now, Stage stage) {
        if (stage == Stage.COOLDOWN && ominous()) return;
        Vec3d center = new Vec3d(pos).addVector(0.5, 0.5, 0.5);
        Set<EntityPlayer> nearby = new LinkedHashSet<>();
        Set<EntityPlayer> visible = new LinkedHashSet<>();
        for (EntityPlayer player : world.playerEntities) {
            if (player.isSpectator() || player.isCreative() || !player.isEntityAlive()
                    || player.getDistanceSq(center.x, center.y, center.z) > PLAYER_RANGE * PLAYER_RANGE) continue;
            nearby.add(player);
            RayTraceResult hit = world.rayTraceBlocks(player.getPositionEyes(1), center, false, true, false);
            if (hit == null || pos.equals(hit.getBlockPos())) visible.add(player);
        }
        boolean becameOminous = false;
        if (!ominous()) {
            EntityPlayer chosen = null;
            for (EntityPlayer player : visible) {
                if (player.isPotionActive(FFDRaidContent.TRIAL_OMEN)) { chosen = player; break; }
                if (player.isPotionActive(FFDRaidContent.BAD_OMEN)) chosen = player;
            }
            if (chosen != null) {
                PotionEffect badOmen = chosen.getActivePotionEffect(FFDRaidContent.BAD_OMEN);
                if (badOmen != null && !chosen.isPotionActive(FFDRaidContent.TRIAL_OMEN)) {
                    chosen.removePotionEffect(FFDRaidContent.BAD_OMEN);
                    chosen.addPotionEffect(new PotionEffect(FFDRaidContent.TRIAL_OMEN, 18000 * (badOmen.getAmplifier() + 1)));
                }
                world.playEvent(3020, new BlockPos(chosen.getPositionEyes(1)), 0);
                setOminous(true);
                world.playEvent(3020, pos, 1);
                for (UUID id : mobs) {
                    Entity mob = ((WorldServer)world).getEntityFromUuid(id);
                    if (mob != null) {
                        world.playEvent(3012, mob.getPosition(), 0);
                        mob.setDead();
                    }
                }
                mobs.clear();
                spawned = 0;
                cooldownEnd = 0;
                nextSpawn = now + config(true).delay;
                nextOminousItem = now + 160;
                becameOminous = true;
            } else if (stage == Stage.COOLDOWN) return;
        }
        boolean added = false;
        for (EntityPlayer player : players.isEmpty() ? visible : nearby) added |= players.add(player.getUniqueID());
        if (added) {
            nextSpawn = Math.max(now + 40, nextSpawn);
            if (!becameOminous) world.playEvent(ominous() ? 3019 : 3013, pos, players.size());
        }
        if (added || becameOminous) sync();
    }

    public void tickActive(long now, Config config) {
        WorldServer server = (WorldServer)world;
        if (mobs.removeIf(id -> {
            Entity mob = server.getEntityFromUuid(id);
            return mob == null || !mob.isEntityAlive() || mob.getDistanceSqToCenter(pos) > 47 * 47;
        })) {
            nextSpawn = Math.max(nextSpawn, now + config.delay);
            markDirty();
        }
        if (ominous() && now >= nextOminousItem && spawnOminousItem(server)) {
            nextOminousItem = now + 160;
            markDirty();
        }
        int extra = Math.max(0, players.size() - 1);
        int total = (int)Math.floor(config.total + extra * config.totalPerPlayer);
        int simultaneous = (int)Math.floor(config.simultaneous + extra * config.simultaneousPerPlayer);
        if (spawned >= total && mobs.isEmpty()) {
            cooldownEnd = now + COOLDOWN;
            nextReward = now + 40;
            spawned = 0;
            nextSpawn = 0;
            transition(Stage.WAITING_FOR_REWARD_EJECTION);
        } else if (spawned < total && mobs.size() < simultaneous && now >= nextSpawn) {
            if (spawn(config)) {
                spawned++;
                nextMob = config.pick(world.rand);
                nextSpawn = now + config.delay;
                sync();
            }
        }
    }

    public boolean spawn(Config config) {
        if (nextMob < 0) nextMob = config.pick(world.rand);
        SpawnPotential potential = config.mob(nextMob);
        Entity entity = EntityList.createEntityFromNBT(potential.entity.copy(), world);
        if (!(entity instanceof EntityLiving)) return false;
        EntityLiving mob = (EntityLiving)entity;
        double x = pos.getX() + 0.5 + (world.rand.nextDouble() - world.rand.nextDouble()) * config.range;
        double z = pos.getZ() + 0.5 + (world.rand.nextDouble() - world.rand.nextDouble()) * config.range;
        double y = pos.getY() + world.rand.nextInt(3) - 1;
        mob.setLocationAndAngles(x, y, z, world.rand.nextFloat() * 360, 0);
        if (!world.checkNoEntityCollision(mob.getEntityBoundingBox()) || !world.getCollisionBoxes(mob, mob.getEntityBoundingBox()).isEmpty()) return false;
        Vec3d target = new Vec3d(x, y + mob.height * 0.5, z);
        RayTraceResult hit = world.rayTraceBlocks(target, new Vec3d(pos).addVector(0.5, 0.5, 0.5), false, true, false);
        if (hit != null && !pos.equals(hit.getBlockPos())) return false;
        if (potential.entity.getSize() == 1) {
            mob.onInitialSpawn(world.getDifficultyForLocation(mob.getPosition()), (IEntityLivingData)null);
        }
        if (potential.equipment != null) equip(mob, potential);
        mob.enablePersistence();
        if (!world.spawnEntity(mob)) return false;
        mobs.add(mob.getUniqueID());
        int particle = ominous() ? 1 : 0;
        world.playEvent(3011, pos, particle);
        world.playEvent(3012, mob.getPosition(), particle);
        return true;
    }

    public void equip(EntityLiving mob, SpawnPotential potential) {
        WorldServer server = (WorldServer)world;
        for (ItemStack stack : server.getLootTableManager().getLootTableFromLocation(potential.equipment)
                .generateLootForPools(world.rand, new LootContext.Builder(server).build())) {
            EntityEquipmentSlot slot = EntityLiving.getSlotForItemStack(stack);
            mob.setItemStackToSlot(slot, stack);
            mob.setDropChance(slot, potential.dropChance == 0 ? -Float.MAX_VALUE : potential.dropChance);
        }
    }

    public boolean spawnOminousItem(WorldServer server) {
        List<Entity> participants = new ArrayList<>();
        for (EntityPlayer player : world.playerEntities) {
            if (players.contains(player.getUniqueID()) && !player.isSpectator() && !player.isCreative()
                    && player.isEntityAlive() && player.getDistanceSqToCenter(pos) <= PLAYER_RANGE * PLAYER_RANGE) {
                participants.add(player);
            }
        }
        if (participants.isEmpty()) return false;
        List<Entity> targets = participants;
        if (world.rand.nextBoolean()) {
            targets = new ArrayList<>();
            for (UUID id : mobs) {
                Entity mob = server.getEntityFromUuid(id);
                if (mob != null && mob.isEntityAlive() && mob.getDistanceSqToCenter(pos) <= PLAYER_RANGE * PLAYER_RANGE) {
                    targets.add(mob);
                }
            }
        }
        if (targets.isEmpty()) return false;
        Entity target = targets.get(world.rand.nextInt(targets.size()));
        Vec3d bottom = new Vec3d(target.posX, target.posY, target.posZ);
        Vec3d top = bottom.addVector(0, target.height + 2 + world.rand.nextInt(4), 0);
        RayTraceResult hit = world.rayTraceBlocks(bottom, top, false, true, false);
        BlockPos air = (hit == null ? new BlockPos(top) : hit.getBlockPos()).down();
        if (world.getBlockState(air).getCollisionBoundingBox(world, air) != null) return false;

        if (ominousItems == null) {
            long x = Math.floorDiv(pos.getX(), 30) & 0x3FFFFFFL;
            long y = Math.floorDiv(pos.getY(), 20) & 0xFFFL;
            long z = Math.floorDiv(pos.getZ(), 30) & 0x3FFFFFFL;
            Random random = new Random(world.getSeed() + (x << 38 | z << 12 | y));
            ResourceLocation table = new ResourceLocation(FarmerFutureDelight.MODID,
                    "spawners/trial_chamber/items_to_drop_when_ominous");
            ominousItems = server.getLootTableManager().getLootTableFromLocation(table)
                    .generateLootForPools(random, new LootContext.Builder(server).build());
        }
        int totalWeight = 0;
        for (ItemStack stack : ominousItems) totalWeight += stack.getCount();
        if (totalWeight == 0) return false;
        int roll = world.rand.nextInt(totalWeight);
        for (ItemStack stack : ominousItems) {
            roll -= stack.getCount();
            if (roll >= 0) continue;
            EntityOminousItemSpawner itemSpawner = new EntityOminousItemSpawner(world, air, stack);
            if (!world.spawnEntity(itemSpawner)) return false;
            world.playSound(null, air, FFDSounds.TRIAL_SPAWNER_SPAWN_ITEM_BEGIN, SoundCategory.BLOCKS, 1,
                    1 + (world.rand.nextFloat() - world.rand.nextFloat()) * 0.2F);
            return true;
        }
        return false;
    }

    public void ejectReward() {
        if (rewardTable.isEmpty()) {
            boolean ominous = ominous();
            boolean key = world.rand.nextInt(10) < (ominous ? 3 : 5);
            rewardTable = "spawners/" + (ominous ? "ominous/" : "") + "trial_chamber/" + (key ? "key" : "consumables");
        }
        WorldServer server = (WorldServer)world;
        for (ItemStack item : server.getLootTableManager().getLootTableFromLocation(new ResourceLocation(FarmerFutureDelight.MODID, rewardTable))
                .generateLootForPools(world.rand, new LootContext.Builder(server).build())) {
            EntityItem drop = new EntityItem(world, pos.getX() + 0.5, pos.getY() + 1.2, pos.getZ() + 0.5, item);
            drop.motionY = 0.2;
            world.spawnEntity(drop);
        }
        world.playEvent(3014, pos, 0);
    }

    public void tickClient(Stage stage) {
        FarmerFutureDelight.proxy.tickTrialSpawnerEffects(world, pos, stage, ominous());
        previousDisplayRotation = displayRotation;
        if (stage == Stage.WAITING_FOR_PLAYERS || stage == Stage.ACTIVE) {
            displayRotation += (stage == Stage.ACTIVE ? 1000.0 : 200.0)
                    / (200.0 + Math.max(0L, nextSpawn - world.getTotalWorldTime()));
            if (world.rand.nextFloat() <= 0.02F) {
                world.playSound(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                        ominous() ? FFDSounds.TRIAL_SPAWNER_AMBIENT_OMINOUS : FFDSounds.TRIAL_SPAWNER_AMBIENT,
                        SoundCategory.BLOCKS, 0.75F + world.rand.nextFloat() * 0.25F,
                        0.5F + world.rand.nextFloat(), false);
            }
        }
    }

    public void reset() { players.clear(); mobs.clear(); spawned = 0; nextMob = -1; nextSpawn = 0; nextOminousItem = 0; cooldownEnd = 0; }
    public void play(SoundEvent sound) { world.playSound(null, pos, sound, SoundCategory.BLOCKS, 1, 1); }
    public void setOminous(boolean value) {
        world.setBlockState(pos, world.getBlockState(pos).withProperty(BlockTrialSpawner.OMINOUS, value), 3);
        cachedConfig = null;
        nextMob = -1;
        sync();
    }
    public void transition(Stage stage) {
        if (stage == stage()) return;
        world.setBlockState(pos, world.getBlockState(pos).withProperty(BlockTrialSpawner.STAGE, stage), 3);
        sync();
    }
    public void sync() {
        markDirty();
        if (world != null) world.notifyBlockUpdate(pos, world.getBlockState(pos), world.getBlockState(pos), 3);
    }
    @Override public boolean shouldRefresh(World world, net.minecraft.util.math.BlockPos pos, IBlockState oldState, IBlockState newState) {
        return oldState.getBlock() != newState.getBlock();
    }
    public void writeDisplayMob(NBTTagCompound tag) {
        tag.setString("Profile", profile);
        tag.setTag("Mob", customMob);
        tag.setInteger("NextMob", nextMob);
    }
    @Override public NBTTagCompound writeToNBT(NBTTagCompound tag) {
        super.writeToNBT(tag);
        writeDisplayMob(tag);
        tag.setLong("NextSpawn", nextSpawn);
        tag.setInteger("Spawned", spawned);
        tag.setLong("NextOminousItem", nextOminousItem);
        tag.setLong("CooldownEnd", cooldownEnd);
        tag.setLong("NextReward", nextReward);
        tag.setString("RewardTable", rewardTable);
        tag.setTag("Players", writeIds(players));
        tag.setTag("Mobs", writeIds(mobs));
        return tag;
    }
    @Override public void readFromNBT(NBTTagCompound tag) {
        super.readFromNBT(tag);
        profile = tag.getString("Profile");
        customMob = tag.getCompoundTag("Mob");
        spawned = tag.getInteger("Spawned");
        nextMob = tag.hasKey("NextMob") ? tag.getInteger("NextMob") : -1;
        nextSpawn = tag.getLong("NextSpawn");
        nextOminousItem = tag.getLong("NextOminousItem");
        cooldownEnd = tag.getLong("CooldownEnd");
        nextReward = tag.getLong("NextReward");
        rewardTable = tag.getString("RewardTable");
        readIds(tag.getTagList("Players", 10), players);
        readIds(tag.getTagList("Mobs", 10), mobs);
        cachedConfig = null;
        displayEntity = null;
    }
    @Override public NBTTagCompound getUpdateTag() {
        NBTTagCompound tag = super.writeToNBT(new NBTTagCompound());
        writeDisplayMob(tag);
        if (world != null && stage() == Stage.ACTIVE) tag.setLong("NextSpawn", nextSpawn);
        return tag;
    }
    @Override public SPacketUpdateTileEntity getUpdatePacket() { return new SPacketUpdateTileEntity(pos, 0, getUpdateTag()); }
    @Override public void onDataPacket(net.minecraft.network.NetworkManager net, SPacketUpdateTileEntity packet) { readFromNBT(packet.getNbtCompound()); }

    static NBTTagList writeIds(Set<UUID> ids) {
        NBTTagList list = new NBTTagList();
        for (UUID id : ids) list.appendTag(NBTUtil.createUUIDTag(id));
        return list;
    }
    static void readIds(NBTTagList list, Set<UUID> ids) {
        ids.clear();
        for (int i = 0; i < list.tagCount(); i++) ids.add(NBTUtil.getUUIDFromTag(list.getCompoundTagAt(i)));
    }

    private static final class SpawnPotential {
        final NBTTagCompound entity;
        final ResourceLocation equipment;
        final float dropChance;
        final int weight;

        SpawnPotential(NBTTagCompound entity, ResourceLocation equipment, float dropChance, int weight) {
            this.entity = entity;
            this.equipment = equipment;
            this.dropChance = dropChance;
            this.weight = weight;
        }
    }

    private static final class Config {
        final List<SpawnPotential> potentials;
        final int range, delay;
        final float total, simultaneous, totalPerPlayer, simultaneousPerPlayer;
        Config(List<SpawnPotential> potentials, int range, float total, float simultaneous, float totalPerPlayer, float simultaneousPerPlayer, int delay) {
            this.potentials = potentials; this.range = range; this.total = total; this.simultaneous = simultaneous;
            this.totalPerPlayer = totalPerPlayer; this.simultaneousPerPlayer = simultaneousPerPlayer; this.delay = delay;
        }

        SpawnPotential mob(int index) {
            return potentials.get(Math.max(0, Math.min(index, potentials.size() - 1)));
        }

        int pick(Random random) {
            if (potentials.size() == 1) return 0;
            int totalWeight = 0;
            for (SpawnPotential potential : potentials) totalWeight += potential.weight;
            int roll = random.nextInt(totalWeight);
            for (int index = 0; index < potentials.size() - 1; index++) {
                roll -= potentials.get(index).weight;
                if (roll < 0) return index;
            }
            return potentials.size() - 1;
        }
    }
}
