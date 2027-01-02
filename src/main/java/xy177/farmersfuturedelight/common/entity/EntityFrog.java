package xy177.farmersfuturedelight.common.entity;

import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import xy177.farmersfuturedelight.common.FFDConfig;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import javax.annotation.Nullable;

import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityAgeable;
import net.minecraft.entity.IEntityLivingData;
import net.minecraft.entity.MoverType;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.entity.ai.EntityAILookIdle;
import net.minecraft.entity.ai.EntityAIPanic;
import net.minecraft.entity.ai.EntityAITempt;
import net.minecraft.entity.ai.EntityAIWander;
import net.minecraft.entity.item.EntityXPOrb;
import net.minecraft.entity.monster.EntitySlime;
import net.minecraft.entity.passive.EntityAnimal;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.pathfinding.PathNavigate;
import net.minecraft.pathfinding.PathNavigateGround;
import net.minecraft.stats.StatList;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.BiomeMesa;
import net.minecraftforge.common.BiomeDictionary;
import xy177.farmersfuturedelight.api.biome.VerticalBiomeDefinition;
import xy177.farmersfuturedelight.common.registry.FFDBlocks;
import xy177.farmersfuturedelight.common.FFDEntityLootTables;
import xy177.farmersfuturedelight.common.registry.FFDSounds;
import xy177.farmersfuturedelight.common.world.biome.FFDBiomeCompatibility;
import xy177.farmersfuturedelight.common.world.biome.FFDVerticalBiome;

public final class EntityFrog extends EntityAnimal {
    public static final int IDLE = 0;
    public static final int CROAK = 1;
    public static final int TONGUE = 2;
    public static final int JUMP = 3;
    private static final DataParameter<Byte> VARIANT = EntityDataManager.createKey(EntityFrog.class, DataSerializers.BYTE);
    private static final DataParameter<Byte> ACTION = EntityDataManager.createKey(EntityFrog.class, DataSerializers.BYTE);
    private static final DataParameter<String> EXTERNAL_VARIANT =
            EntityDataManager.createKey(EntityFrog.class, DataSerializers.STRING);
    private static final Set<String> COLD_BIOMES = new ObjectOpenHashSet<>(Arrays.asList("ice_flats", "ice_mountains", "mutated_ice_flats",
            "cold_beach", "taiga_cold", "taiga_cold_hills", "mutated_taiga_cold", "frozen_river", "frozen_ocean",
            "snowy_plains", "snowy_taiga", "ice_spikes", "snowy_beach", "deep_frozen_ocean", "snowy_slopes",
            "frozen_peaks", "jagged_peaks", "grove", "deep_dark", "ice_caves"));
    private boolean pregnant;
    private int actionUntil;
    private int animationStart;
    private int idleSwimStart = -1;
    private int jumpCooldown;

    public EntityFrog(World world) {
        super(world);
        setSize(0.5F, 0.5F);
        stepHeight = 1.0F;
        jumpCooldown = 100 + rand.nextInt(41);
    }

    @Override
    protected void entityInit() {
        super.entityInit();
        dataManager.register(VARIANT, (byte) Variant.TEMPERATE.ordinal());
        dataManager.register(ACTION, (byte) IDLE);
        dataManager.register(EXTERNAL_VARIANT, "");
    }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(10.0D);
        getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.25D);
    }

    @Override
    protected void initEntityAI() {
        tasks.addTask(0, new EntityAIPanic(this, 1.6D));
        tasks.addTask(1, new MateGoal());
        tasks.addTask(2, new LaySpawnGoal());
        tasks.addTask(3, new EntityAITempt(this, 1.25D, Items.SLIME_BALL, false));
        tasks.addTask(4, new HuntGoal());
        tasks.addTask(5, new LongJumpGoal());
        tasks.addTask(6, new EntityAIWander(this, 1.0D));
        tasks.addTask(7, new EntityAILookIdle(this));
    }

    @Override
    protected PathNavigate createNavigator(World world) {
        PathNavigateGround navigator = new PathNavigateGround(this, world);
        navigator.setCanSwim(true);
        return navigator;
    }

    @Override
    public void travel(float strafe, float vertical, float forward) {
        if (isServerWorld() && isInWater()) {
            moveRelative(strafe, vertical, forward, 0.025F);
            move(MoverType.SELF, motionX, motionY, motionZ);
            motionX *= 0.9D;
            motionY *= 0.9D;
            motionZ *= 0.9D;
        } else {
            super.travel(strafe, vertical, forward);
        }
    }

    @Override
    public void onLivingUpdate() {
        super.onLivingUpdate();
        if (world.isRemote) {
            if (isInWater() && limbSwingAmount <= 1.0E-5F) {
                if (idleSwimStart < 0) idleSwimStart = ticksExisted;
            } else {
                idleSwimStart = -1;
            }
            return;
        }
        if (jumpCooldown > 0 && onGround && !isInWater()) {
            jumpCooldown--;
        }
        if (getFrogAction() != IDLE && ticksExisted >= actionUntil) {
            dataManager.set(ACTION, (byte) IDLE);
        } else if (getFrogAction() == JUMP && (onGround || isInWater())
                && ticksExisted - animationStart > 3) {
            dataManager.set(ACTION, (byte) IDLE);
            playSound(FFDSounds.FROG_STEP, 1.0F, 1.0F);
        }
    }

    @Override
    public boolean canBreatheUnderwater() {
        return true;
    }

    @Override
    public void fall(float distance, float multiplier) {
        super.fall(Math.max(0.0F, distance - 5.0F), multiplier);
    }

    @Override
    public float getEyeHeight() {
        return 0.375F;
    }

    @Override
    public boolean isBreedingItem(ItemStack stack) {
        return stack.getItem() == Items.SLIME_BALL;
    }

    @Override
    public boolean canMateWith(EntityAnimal other) {
        return !pregnant && other instanceof EntityFrog && !((EntityFrog) other).pregnant && super.canMateWith(other);
    }

    @Override
    public EntityFrog createChild(EntityAgeable mate) {
        return null;
    }

    @Override
    public boolean getCanSpawnHere() {
        BlockPos feet = new BlockPos(posX, posY, posZ);
        FFDFrogVariants.Definition external = FFDFrogVariants.match(world, feet);
        if (external != null) return external.spawnAllowed.test(world, feet);
        BlockPos pos = getPosition();
        Block floor = world.getBlockState(pos.down()).getBlock();
        return (floor == Blocks.GRASS || floor == FFDBlocks.MUD || floor == FFDBlocks.MANGROVE_ROOTS
                || floor == FFDBlocks.MUDDY_MANGROVE_ROOTS) && world.getLight(pos) > 8;
    }

    @Nullable
    @Override
    public IEntityLivingData onInitialSpawn(DifficultyInstance difficulty, @Nullable IEntityLivingData spawnData) {
        FFDFrogVariants.Definition external = FFDFrogVariants.match(world, new BlockPos(posX, posY, posZ));
        if (external == null) {
            setVariant(Variant.forPosition(world, getPosition()));
        } else {
            setVariant(Variant.TEMPERATE);
            dataManager.set(EXTERNAL_VARIANT, external.id.toString());
        }
        return super.onInitialSpawn(difficulty, spawnData);
    }

    @Override
    public void notifyDataManagerChange(DataParameter<?> parameter) {
        super.notifyDataManagerChange(parameter);
        if (ACTION.equals(parameter)) {
            animationStart = ticksExisted;
        }
    }

    public void startAction(int action, int duration) {
        actionUntil = ticksExisted + duration;
        dataManager.set(ACTION, (byte) action);
    }

    public int getFrogAction() {
        return dataManager.get(ACTION);
    }

    public float getActionTicks(float partialTicks) {
        return ticksExisted - animationStart + partialTicks;
    }

    public float getIdleSwimTicks(float partialTicks) {
        return idleSwimStart < 0 ? -1.0F : ticksExisted - idleSwimStart + partialTicks;
    }

    public Variant getVariant() {
        return Variant.byOrdinal(dataManager.get(VARIANT));
    }

    public ResourceLocation getVariantId() {
        String external = dataManager.get(EXTERNAL_VARIANT);
        return external.isEmpty() ? getVariant().getRegistryName() : new ResourceLocation(external);
    }

    public void setVariant(Variant variant) {
        dataManager.set(VARIANT, (byte) variant.ordinal());
        dataManager.set(EXTERNAL_VARIANT, "");
    }

    @Override
    public void writeEntityToNBT(NBTTagCompound data) {
        super.writeEntityToNBT(data);
        String external = dataManager.get(EXTERNAL_VARIANT);
        data.setString("Variant", external.isEmpty() ? getVariant().id : external);
        data.setBoolean("IsPregnant", pregnant);
    }

    @Override
    public void readEntityFromNBT(NBTTagCompound data) {
        super.readEntityFromNBT(data);
        String name = data.getString("Variant");
        Variant builtin = Variant.byName(name);
        setVariant(builtin == null ? Variant.TEMPERATE : builtin);
        if (builtin == null && name.indexOf(':') >= 0) dataManager.set(EXTERNAL_VARIANT, name);
        pregnant = data.getBoolean("IsPregnant");
    }

    @Override
    protected ResourceLocation getLootTable() {
        return FFDEntityLootTables.FROG;
    }

    @Override
    public void playLivingSound() {
        if (!isInWater() && onGround && getFrogAction() == IDLE && getNavigator().noPath()) {
            startAction(CROAK, 60);
            super.playLivingSound();
        }
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return FFDSounds.FROG_AMBIENT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return FFDSounds.FROG_DEATH;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return FFDSounds.FROG_HURT;
    }

    @Override
    protected void playStepSound(BlockPos pos, Block block) {
        playSound(FFDSounds.FROG_STEP, 0.15F, 1.0F);
    }

    public enum Variant {
        TEMPERATE("temperate"), WARM("warm"), COLD("cold");

        private static final Variant[] VALUES = values();
        public static final int COUNT = VALUES.length;

        public final String id;
        private final ResourceLocation registryName;

        public static Variant byOrdinal(int ordinal) {
            return VALUES[ordinal];
        }

        Variant(String id) {
            this.id = id;
            registryName = new ResourceLocation("minecraft", id);
        }

        public ResourceLocation getRegistryName() {
            return registryName;
        }

        @Nullable
        public static Variant byName(String name) {
            for (Variant variant : VALUES) {
                if (variant.id.equals(name) || variant.registryName.toString().equals(name)) return variant;
            }
            return null;
        }

        public static Variant forPosition(World world, BlockPos pos) {
            Biome surface = world.getBiome(pos);
            FFDVerticalBiome vertical = FFDBiomeCompatibility.getEffectiveVerticalBiome(world, pos, surface);
            if (vertical == FFDVerticalBiome.NONE) return forBiome(surface);
            if (COLD_BIOMES.contains(vertical.registryPath())) return COLD;
            return vertical.definition().getCategory() == VerticalBiomeDefinition.Category.NETHER ? WARM : TEMPERATE;
        }

        public static Variant forBiome(Biome biome) {
            String name = biome.getRegistryName() == null ? "" : biome.getRegistryName().getResourcePath();
            Set<BiomeDictionary.Type> types = BiomeDictionary.getTypes(biome);
            if (COLD_BIOMES.contains(name) || types.contains(BiomeDictionary.Type.END)) {
                return COLD;
            }
            if ("mangrove_swamp".equals(name) || "warm_ocean".equals(name) || "desert".equals(name)
                    || "desert_hills".equals(name) || "mutated_desert".equals(name)
                    || biome instanceof BiomeMesa || types.contains(BiomeDictionary.Type.MESA)
                    || types.contains(BiomeDictionary.Type.JUNGLE)
                    || types.contains(BiomeDictionary.Type.SAVANNA) || types.contains(BiomeDictionary.Type.NETHER)) {
                return WARM;
            }
            return TEMPERATE;
        }
    }

    private final class MateGoal extends EntityAIBase {
        private EntityFrog mate;
        private int courtship;

        private MateGoal() {
            setMutexBits(3);
        }

        @Override
        public boolean shouldExecute() {
            if (!isInLove() || pregnant) return false;
            mate = world.getEntitiesWithinAABB(EntityFrog.class, getEntityBoundingBox().grow(8.0D), EntityFrog.this::canMateWith)
                    .stream().min(Comparator.comparingDouble(EntityFrog.this::getDistanceSq)).orElse(null);
            return mate != null;
        }

        @Override
        public boolean shouldContinueExecuting() {
            return mate.isEntityAlive() && canMateWith(mate) && courtship < 60;
        }

        @Override
        public void updateTask() {
            getLookHelper().setLookPositionWithEntity(mate, 30.0F, 30.0F);
            getNavigator().tryMoveToEntityLiving(mate, 1.0D);
            if (++courtship == 60 && getDistanceSq(mate) < 9.0D) {
                EntityPlayerMP player = getLoveCause() == null ? mate.getLoveCause() : getLoveCause();
                if (player != null) {
                    player.addStat(StatList.ANIMALS_BRED);
                }
                pregnant = true;
                resetInLove();
                mate.resetInLove();
                setGrowingAge(6000);
                mate.setGrowingAge(6000);
                ((WorldServer) world).spawnParticle(EnumParticleTypes.HEART, posX, posY + height, posZ, 7,
                        width / 2.0D, height / 2.0D, width / 2.0D, 0.0D);
                if (world.getGameRules().getBoolean("doMobLoot")) {
                    world.spawnEntity(new EntityXPOrb(world, posX, posY, posZ, 1 + rand.nextInt(7)));
                }
            }
        }

        @Override
        public void resetTask() {
            mate = null;
            courtship = 0;
        }
    }

    private final class LaySpawnGoal extends EntityAIBase {
        private BlockPos spawn;
        private int retryAt;
        private int time;

        private LaySpawnGoal() {
            setMutexBits(3);
        }

        @Override
        public boolean shouldExecute() {
            if (!pregnant || ticksExisted < retryAt) return false;
            retryAt = ticksExisted + 40;
            double bestDistance = Double.MAX_VALUE;
            BlockPos origin = getPosition();
            BlockPos shore = null;
            for (BlockPos candidate : BlockPos.getAllInBoxMutable(origin.add(-8, -2, -8), origin.add(8, 2, 8))) {
                double distance = origin.distanceSq(candidate);
                if (distance >= bestDistance || !world.isBlockLoaded(candidate) || !world.isAirBlock(candidate)
                        || !world.isSideSolid(candidate.down(), EnumFacing.UP)) continue;
                BlockPos eggs = findEggPosition(candidate);
                if (eggs != null) {
                    bestDistance = distance;
                    shore = candidate.toImmutable();
                    spawn = eggs;
                }
            }
            return shore != null && (origin.equals(shore)
                    || getNavigator().tryMoveToXYZ(shore.getX() + 0.5D, shore.getY(), shore.getZ() + 0.5D, 1.0D));
        }

        @Nullable
        public BlockPos findEggPosition(BlockPos feet) {
            for (EnumFacing side : EnumFacing.HORIZONTALS) {
                BlockPos eggs = feet.offset(side);
                if (!FFDConfig.isContentEnabled("frogspawn") || !world.isBlockLoaded(eggs) || !FFDBlocks.FROGSPAWN.canPlaceBlockAt(world, eggs)) continue;
                BlockPos water = eggs.down();
                AxisAlignedBB collision = world.getBlockState(water).getCollisionBoundingBox(world, water);
                if (collision == Block.NULL_AABB || collision.maxY < 1.0D) return eggs;
            }
            return null;
        }

        @Override
        public boolean shouldContinueExecuting() {
            return pregnant && time < 160 && FFDBlocks.FROGSPAWN.canPlaceBlockAt(world, spawn);
        }

        @Override
        public void updateTask() {
            time++;
            if (onGround && !isInWater()) {
                BlockPos eggs = findEggPosition(getPosition());
                if (eggs != null && world.setBlockState(eggs, FFDBlocks.FROGSPAWN.getDefaultState(), 3)) {
                    pregnant = false;
                    world.playSound(null, posX, posY, posZ, FFDSounds.FROG_LAY_SPAWN, SoundCategory.BLOCKS, 1.0F, 1.0F);
                }
            }
        }

        @Override
        public void resetTask() {
            getNavigator().clearPath();
            time = 0;
        }
    }

    private final class HuntGoal extends EntityAIBase {
        private EntitySlime prey;
        private int cooldown;
        private int time;
        private int tongueTicks;

        private HuntGoal() {
            setMutexBits(3);
        }

        @Override
        public boolean shouldExecute() {
            if (ticksExisted < cooldown || isInLove() || pregnant) return false;
            cooldown = ticksExisted + 20;
            List<EntitySlime> candidates = world.getEntitiesWithinAABB(EntitySlime.class,
                    getEntityBoundingBox().grow(10.0D), target -> target.isEntityAlive()
                            && target.getSlimeSize() == 1 && getDistanceSq(target) <= 100.0D && canEntityBeSeen(target));
            prey = candidates.stream().min(Comparator.comparingDouble(EntityFrog.this::getDistanceSq)).orElse(null);
            return prey != null;
        }

        @Override
        public boolean shouldContinueExecuting() {
            return time < 100 && (tongueTicks > 0 ? tongueTicks < 12 : prey.isEntityAlive() && prey.getSlimeSize() == 1);
        }

        @Override
        public void updateTask() {
            time++;
            if (tongueTicks == 0) {
                getLookHelper().setLookPositionWithEntity(prey, 45.0F, 45.0F);
                if (getDistanceSq(prey) < 3.0625D && canEntityBeSeen(prey)) {
                    getNavigator().clearPath();
                    startAction(TONGUE, 12);
                    playSound(FFDSounds.FROG_TONGUE, 2.0F, 1.0F);
                    tongueTicks = 1;
                    Vec3d pull = new Vec3d(posX - prey.posX, posY - prey.posY, posZ - prey.posZ).normalize();
                    prey.motionX = pull.x * 0.75D;
                    prey.motionY = pull.y * 0.75D;
                    prey.motionZ = pull.z * 0.75D;
                } else if (time % 10 == 1) {
                    getNavigator().tryMoveToEntityLiving(prey, 1.25D);
                }
                return;
            }
            if (++tongueTicks == 8 && prey.isEntityAlive()) {
                playSound(FFDSounds.FROG_EAT, 2.0F, 1.0F);
                prey.attackEntityFrom(DamageSource.causeMobDamage(EntityFrog.this), 10.0F);
                if (!prey.isEntityAlive()) prey.setDead();
            }
        }

        @Override
        public void resetTask() {
            cooldown = ticksExisted + 100;
            time = 0;
            tongueTicks = 0;
            prey = null;
            getNavigator().clearPath();
        }
    }

    private final class LongJumpGoal extends EntityAIBase {
        private Vec3d launch;

        private LongJumpGoal() {
            setMutexBits(3);
        }

        @Override
        public boolean shouldExecute() {
            if (jumpCooldown > 0 || !onGround || isInWater() || isInLava() || isInLove() || pregnant
                    || getFrogAction() == TONGUE || world.getBlockState(getPosition().down()).getBlock() == FFDBlocks.HONEY_BLOCK) {
                return false;
            }
            jumpCooldown = 100 + rand.nextInt(41);
            BlockPos origin = getPosition();
            for (int attempt = 0; attempt < 16; attempt++) {
                BlockPos landing = origin.add(rand.nextInt(9) - 4, rand.nextInt(5) - 2, rand.nextInt(9) - 4);
                if (origin.distanceSq(landing) < 4 || !world.isBlockLoaded(landing) || !world.isAirBlock(landing)
                        || !world.isSideSolid(landing.down(), EnumFacing.UP)) continue;
                double vertical = landing.getY() - posY;
                double rise = Math.max(1.2D, vertical + 0.6D);
                double velocity = Math.sqrt(rise * 0.16D);
                double duration = (velocity + Math.sqrt(velocity * velocity - 0.16D * vertical)) / 0.08D;
                double horizontalX = (landing.getX() + 0.5D - posX) / duration;
                double horizontalZ = (landing.getZ() + 0.5D - posZ) / duration;
                AxisAlignedBB bounds = getEntityBoundingBox();
                boolean clear = true;
                for (int frame = 1; frame < duration; frame++) {
                    if (!world.getCollisionBoxes(EntityFrog.this, bounds.offset(horizontalX * frame,
                            velocity * frame - 0.04D * frame * frame, horizontalZ * frame)).isEmpty()) {
                        clear = false;
                        break;
                    }
                }
                if (!clear) continue;
                launch = new Vec3d(horizontalX * 1.12D, velocity, horizontalZ * 1.12D);
                return true;
            }
            return false;
        }

        @Override
        public void startExecuting() {
            getNavigator().clearPath();
            rotationYaw = (float) Math.toDegrees(MathHelper.atan2(-launch.x, launch.z));
            renderYawOffset = rotationYaw;
            rotationYawHead = rotationYaw;
            motionX = launch.x;
            motionY = launch.y;
            motionZ = launch.z;
            isAirBorne = true;
            startAction(JUMP, 40);
            playSound(FFDSounds.FROG_LONG_JUMP, 1.0F, 1.0F);
        }

        @Override
        public boolean shouldContinueExecuting() {
            return getFrogAction() == JUMP;
        }
    }
}
