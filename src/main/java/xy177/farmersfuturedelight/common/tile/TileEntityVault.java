package xy177.farmersfuturedelight.common.tile;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.play.server.SPacketUpdateTileEntity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumHand;
import net.minecraft.util.ITickable;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.storage.loot.LootContext;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.block.BlockVault;
import xy177.farmersfuturedelight.common.block.BlockVault.Stage;
import xy177.farmersfuturedelight.common.registry.FFDItems;
import xy177.farmersfuturedelight.common.registry.FFDSounds;

public final class TileEntityVault extends TileEntity implements ITickable {
    private static final Stage[] STAGES = Stage.values();
    private static final int MAX_REWARDED_PLAYERS = 128;
    private static final double ACTIVATION_RANGE = 4.0;
    public static final double CONNECTION_RANGE = 4.5;
    private final Set<UUID> rewarded = new LinkedHashSet<>();
    private final Set<UUID> connected = new LinkedHashSet<>();
    private final List<ItemStack> rewards = new ArrayList<>();
    private Stage stage = Stage.INACTIVE;
    private ItemStack display = ItemStack.EMPTY;
    private long nextAction;
    private long nextDisplay;
    private int rewardCount;
    private long lastInsertFail = -15;

    public Stage getStage() { return stage; }
    public ItemStack getDisplay() { return display; }
    public Iterable<UUID> getConnectedPlayers() { return connected; }

    public boolean ominous() { return world.getBlockState(pos).getValue(BlockVault.OMINOUS); }

    public boolean useKey(EntityPlayer player, EnumHand hand) {
        ItemStack stack = player.getHeldItem(hand);
        if (stack.isEmpty()) return false;
        Item key = ominous() ? FFDItems.OMINOUS_TRIAL_KEY : FFDItems.TRIAL_KEY;
        if (stage == Stage.UNLOCKING || stage == Stage.EJECTING || stage == Stage.INACTIVE) return false;
        if (stack.getItem() != key) {
            playInsertFail(FFDSounds.VAULT_INSERT_ITEM_FAIL);
            return false;
        }
        if (rewarded.contains(player.getUniqueID())) {
            playInsertFail(FFDSounds.VAULT_REJECT_REWARDED_PLAYER);
            return true;
        }
        List<ItemStack> loot = generateRewards(player);
        if (loot.isEmpty()) return false;
        if (!player.capabilities.isCreativeMode) stack.shrink(1);
        rewarded.add(player.getUniqueID());
        if (rewarded.size() > MAX_REWARDED_PLAYERS) rewarded.remove(rewarded.iterator().next());
        rewards.clear();
        rewards.addAll(loot);
        rewardCount = rewards.size();
        display = rewards.get(rewards.size() - 1);
        refreshConnectedPlayers(CONNECTION_RANGE);
        nextAction = world.getTotalWorldTime() + 14;
        play(FFDSounds.VAULT_INSERT_ITEM, 1);
        transition(Stage.UNLOCKING);
        return true;
    }

    @Override public void update() {
        IBlockState state = world.getBlockState(pos);
        if (!(state.getBlock() instanceof BlockVault)) return;
        if (world.isRemote) {
            FarmerFutureDelight.proxy.tickVaultEffects(this, state);
            return;
        }
        long now = world.getTotalWorldTime();
        if (stage == Stage.INACTIVE || stage == Stage.ACTIVE) {
            if (now >= nextAction) updateConnectedState(stage == Stage.INACTIVE ? ACTIVATION_RANGE : CONNECTION_RANGE);
            if (stage == Stage.ACTIVE && now >= nextDisplay) {
                cycleDisplay(now);
                sync();
            }
        } else if (now >= nextAction) {
            if (stage == Stage.UNLOCKING) {
                nextAction = now + 20;
                transition(Stage.EJECTING);
                play(FFDSounds.VAULT_OPEN_SHUTTER, 1);
            } else if (!rewards.isEmpty()) {
                ItemStack reward = rewards.remove(rewards.size() - 1);
                EntityItem entity = new EntityItem(world, pos.getX() + 0.5, pos.getY() + 1.2, pos.getZ() + 0.5, reward);
                entity.motionY = 0.2D;
                world.spawnEntity(entity);
                world.playEvent(3017, pos, 0);
                play(FFDSounds.VAULT_EJECT_ITEM, 0.8F + 0.4F * (1 - rewards.size() / (float)rewardCount));
                display = rewards.isEmpty() ? ItemStack.EMPTY : rewards.get(rewards.size() - 1);
                nextAction = now + 20;
                sync();
            } else {
                play(FFDSounds.VAULT_CLOSE_SHUTTER, 1);
                display = ItemStack.EMPTY;
                updateConnectedState(CONNECTION_RANGE);
            }
        }
    }

    public void updateConnectedState(double range) {
        nextAction = world.getTotalWorldTime() + 20;
        boolean changed = refreshConnectedPlayers(range);
        Stage next = connected.isEmpty() ? Stage.INACTIVE : Stage.ACTIVE;
        if (stage != next) {
            if (next == Stage.INACTIVE) display = ItemStack.EMPTY;
            else if (display.isEmpty()) cycleDisplay(world.getTotalWorldTime());
            transition(next);
            world.playEvent(next == Stage.ACTIVE ? 3015 : 3016, pos, ominous() ? 1 : 0);
        } else if (changed) {
            sync();
        }
    }

    public boolean refreshConnectedPlayers(double range) {
        Set<UUID> eligible = new LinkedHashSet<>();
        Vec3d center = new Vec3d(pos).addVector(0.5, 0.5, 0.5);
        for (EntityPlayer player : world.playerEntities) {
            if (!player.isSpectator() && player.isEntityAlive() && !rewarded.contains(player.getUniqueID())
                    && player.getDistanceSq(center.x, center.y, center.z) <= range * range) {
                eligible.add(player.getUniqueID());
            }
        }
        boolean changed = !eligible.equals(connected);
        if (changed) {
            connected.clear();
            connected.addAll(eligible);
        }
        return changed;
    }

    public void cycleDisplay(long now) {
        List<ItemStack> possibilities = generateRewards(null);
        display = possibilities.isEmpty() ? ItemStack.EMPTY : possibilities.get(world.rand.nextInt(possibilities.size()));
        nextDisplay = now + 20;
    }

    public void playInsertFail(SoundEvent sound) {
        long now = world.getTotalWorldTime();
        if (now >= lastInsertFail + 15) {
            lastInsertFail = now;
            play(sound, 1);
        }
    }

    public List<ItemStack> generateRewards(EntityPlayer player) {
        WorldServer server = (WorldServer)world;
        LootContext.Builder context = new LootContext.Builder(server);
        if (player != null) context.withPlayer(player).withLuck(player.getLuck());
        ResourceLocation id = new ResourceLocation(FarmerFutureDelight.MODID,
                "chests/trial_chambers/reward" + (ominous() ? "_ominous" : ""));
        return server.getLootTableManager().getLootTableFromLocation(id).generateLootForPools(world.rand, context.build());
    }

    public void play(SoundEvent sound, float pitch) { world.playSound(null, pos, sound, SoundCategory.BLOCKS, 1, pitch); }
    public void transition(Stage next) {
        if (stage == next) return;
        stage = next;
        world.checkLight(pos);
        sync();
    }
    public void sync() {
        markDirty();
        if (world != null) world.notifyBlockUpdate(pos, world.getBlockState(pos), world.getBlockState(pos), 3);
    }
    @Override public boolean shouldRefresh(World world, net.minecraft.util.math.BlockPos pos, IBlockState oldState, IBlockState newState) {
        return oldState.getBlock() != newState.getBlock();
    }
    @Override public NBTTagCompound writeToNBT(NBTTagCompound tag) {
        super.writeToNBT(tag);
        writeVisual(tag);
        tag.setLong("NextAction", nextAction);
        tag.setLong("NextDisplay", nextDisplay);
        tag.setInteger("RewardCount", rewardCount);
        tag.setTag("RewardedPlayers", TileEntityTrialSpawner.writeIds(rewarded));
        NBTTagList items = new NBTTagList();
        for (ItemStack reward : rewards) items.appendTag(reward.writeToNBT(new NBTTagCompound()));
        tag.setTag("Rewards", items);
        return tag;
    }
    @Override public void readFromNBT(NBTTagCompound tag) {
        super.readFromNBT(tag);
        readVisual(tag);
        nextAction = tag.getLong("NextAction");
        nextDisplay = tag.getLong("NextDisplay");
        rewardCount = tag.getInteger("RewardCount");
        TileEntityTrialSpawner.readIds(tag.getTagList("RewardedPlayers", 10), rewarded);
        rewards.clear();
        NBTTagList items = tag.getTagList("Rewards", 10);
        for (int i = 0; i < items.tagCount(); i++) rewards.add(new ItemStack(items.getCompoundTagAt(i)));
    }
    public void writeVisual(NBTTagCompound tag) {
        tag.setInteger("Stage", stage.ordinal());
        tag.setTag("ConnectedPlayers", TileEntityTrialSpawner.writeIds(connected));
        tag.setTag("Display", display.writeToNBT(new NBTTagCompound()));
    }
    public void readVisual(NBTTagCompound tag) {
        stage = STAGES[Math.min(STAGES.length - 1, Math.max(0, tag.getInteger("Stage")))];
        display = new ItemStack(tag.getCompoundTag("Display"));
        TileEntityTrialSpawner.readIds(tag.getTagList("ConnectedPlayers", 10), connected);
    }
    @Override public NBTTagCompound getUpdateTag() {
        NBTTagCompound tag = super.writeToNBT(new NBTTagCompound());
        writeVisual(tag);
        return tag;
    }
    @Override public SPacketUpdateTileEntity getUpdatePacket() { return new SPacketUpdateTileEntity(pos, 0, getUpdateTag()); }
    @Override public void onDataPacket(NetworkManager net, SPacketUpdateTileEntity packet) {
        readVisual(packet.getNbtCompound());
        world.markBlockRangeForRenderUpdate(pos, pos);
        world.checkLight(pos);
    }
}
