package xy177.farmersfuturedelight.common.tile;

import java.util.List;
import java.util.Random;
import javax.annotation.Nullable;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.play.server.SPacketUpdateTileEntity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.storage.loot.LootContext;
import xy177.farmersfuturedelight.common.advancement.FFDAdvancements;
import xy177.farmersfuturedelight.common.block.BlockSuspiciousSediment;

public final class TileEntityBrushable extends TileEntity {
    private static final int BRUSH_COOLDOWN = 10;
    private static final int RESET_DELAY = 40;
    private static final int RETRACTION_INTERVAL = 4;
    private static final int STROKES_TO_COMPLETE = 10;
    private int strokes;
    private long nextStroke;
    private long retractAt;
    private ItemStack item = ItemStack.EMPTY;
    @Nullable private ResourceLocation lootTable;
    private long lootSeed;
    @Nullable private EnumFacing face;

    public void setLootTable(ResourceLocation table, long seed) {
        lootTable = table;
        lootSeed = seed;
        item = ItemStack.EMPTY;
        markDirty();
    }

    public boolean brush(EntityPlayer player, EnumFacing hitFace) {
        if (!(world instanceof WorldServer)) return false;
        IBlockState state = world.getBlockState(pos);
        if (!(state.getBlock() instanceof BlockSuspiciousSediment)) return false;
        long now = world.getTotalWorldTime();
        retractAt = now + RESET_DELAY;
        if (now < nextStroke) return false;
        nextStroke = now + BRUSH_COOLDOWN;
        boolean firstStroke = face == null;
        if (firstStroke) face = hitFace;
        unpackLoot((WorldServer) world, player);
        if (++strokes >= STROKES_TO_COMPLETE) {
            finish((WorldServer) world, (BlockSuspiciousSediment) state.getBlock(), state);
            return true;
        }
        if (!updateDust(state) && firstStroke) world.notifyBlockUpdate(pos, state, state, 2);
        world.scheduleUpdate(pos, state.getBlock(), 2);
        return false;
    }

    private void unpackLoot(WorldServer server, EntityPlayer player) {
        ResourceLocation table = lootTable;
        if (table == null) return;
        Random random = lootSeed == 0L ? server.rand : new Random(lootSeed);
        LootContext context = new LootContext.Builder(server).withPlayer(player).withLuck(player.getLuck()).build();
        List<ItemStack> drops = server.getLootTableManager().getLootTableFromLocation(table)
                .generateLootForPools(random, context);
        item = drops.isEmpty() ? ItemStack.EMPTY : drops.get(0);
        lootTable = null;
        lootSeed = 0;
        markDirty();
        if (player instanceof EntityPlayerMP && !player.isSpectator()) {
            FFDAdvancements.BRUSH_LOOT.trigger((EntityPlayerMP) player, table.toString());
        }
    }

    private void finish(WorldServer server, BlockSuspiciousSediment block, IBlockState state) {
        if (!item.isEmpty()) {
            BlockPos exit = pos.offset(face == null ? EnumFacing.UP : face);
            ItemStack drop = item.splitStack(10 + server.rand.nextInt(21));
            item = ItemStack.EMPTY;
            EntityItem found = new EntityItem(server, exit.getX() + 0.5D, exit.getY() + 0.625D,
                    exit.getZ() + 0.5D, drop);
            found.motionX = 0;
            found.motionY = 0;
            found.motionZ = 0;
            server.spawnEntity(found);
        }
        server.playSound(null, pos, block.completedSound(), SoundCategory.BLOCKS, 1.0F, 1.0F);
        server.spawnParticle(EnumParticleTypes.BLOCK_CRACK, pos.getX() + 0.5D, pos.getY() + 0.5D,
                pos.getZ() + 0.5D, 32, 0.4D, 0.4D, 0.4D, 0.1D, Block.getStateId(state));
        server.setBlockState(pos, block.finishedState(), 3);
    }

    public void retract() {
        if (strokes == 0) return;
        IBlockState state = world.getBlockState(pos);
        if (!(state.getBlock() instanceof BlockSuspiciousSediment)) return;
        long now = world.getTotalWorldTime();
        if (now >= retractAt) {
            strokes = Math.max(0, strokes - 2);
            retractAt = now + RETRACTION_INTERVAL;
            if (strokes == 0) {
                face = null;
                nextStroke = 0;
                retractAt = 0;
            }
            updateDust(state);
        }
        if (strokes != 0) world.scheduleUpdate(pos, state.getBlock(), 2);
    }

    private boolean updateDust(IBlockState state) {
        int dusted = strokes == 0 ? 0 : strokes < 3 ? 1 : strokes < 6 ? 2 : 3;
        if (state.getValue(BlockSuspiciousSediment.DUSTED) != dusted) {
            return world.setBlockState(pos, state.withProperty(BlockSuspiciousSediment.DUSTED, dusted), 3);
        }
        return false;
    }

    @Override
    public boolean shouldRefresh(World world, BlockPos pos, IBlockState previous, IBlockState replacement) {
        return previous.getBlock() != replacement.getBlock();
    }

    @Nullable
    public EnumFacing visibleFace() {
        return face;
    }

    public ItemStack visibleItem() {
        return item;
    }

    @Override
    public void readFromNBT(NBTTagCompound tag) {
        super.readFromNBT(tag);
        lootTable = tag.hasKey("LootTable", 8) ? new ResourceLocation(tag.getString("LootTable")) : null;
        lootSeed = tag.getLong("LootTableSeed");
        item = lootTable == null ? new ItemStack(tag.getCompoundTag("item")) : ItemStack.EMPTY;
    }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound tag) {
        super.writeToNBT(tag);
        if (lootTable != null) {
            tag.setString("LootTable", lootTable.toString());
            if (lootSeed != 0L) tag.setLong("LootTableSeed", lootSeed);
        } else if (!item.isEmpty()) {
            tag.setTag("item", item.writeToNBT(new NBTTagCompound()));
        }
        return tag;
    }

    @Override
    public NBTTagCompound getUpdateTag() {
        NBTTagCompound tag = super.writeToNBT(new NBTTagCompound());
        if (face != null) {
            tag.setByte("hit_direction", (byte) face.getIndex());
            if (!item.isEmpty()) tag.setTag("item", item.writeToNBT(new NBTTagCompound()));
        }
        return tag;
    }

    @Override
    public void handleUpdateTag(NBTTagCompound tag) {
        readFromNBT(tag);
        face = tag.hasKey("hit_direction", 99) ? EnumFacing.getFront(tag.getByte("hit_direction")) : null;
    }

    @Override
    public SPacketUpdateTileEntity getUpdatePacket() {
        return new SPacketUpdateTileEntity(pos, 0, getUpdateTag());
    }

    @Override
    public void onDataPacket(NetworkManager network, SPacketUpdateTileEntity packet) {
        handleUpdateTag(packet.getNbtCompound());
    }
}
