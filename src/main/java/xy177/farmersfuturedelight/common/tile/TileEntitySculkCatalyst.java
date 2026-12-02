package xy177.farmersfuturedelight.common.tile;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.block.state.IBlockState;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ITickable;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.common.util.Constants;
import xy177.farmersfuturedelight.common.block.BlockSculkCatalyst;
import xy177.farmersfuturedelight.common.network.FFDNetwork;
import xy177.farmersfuturedelight.common.registry.FFDBlocks;
import xy177.farmersfuturedelight.common.registry.FFDSounds;
import xy177.farmersfuturedelight.common.vibration.FFDSculkEvents;
import xy177.farmersfuturedelight.common.vibration.SculkSpread;
import xy177.farmersfuturedelight.common.vibration.SculkSpread.Cursor;

public final class TileEntitySculkCatalyst extends TileEntity implements ITickable {
    private static final int MAX_CURSORS = 32;
    private final List<Cursor> cursors = new ArrayList<>();

    @Override
    public boolean shouldRefresh(World world, BlockPos pos, IBlockState oldState, IBlockState newState) {
        return oldState.getBlock() != newState.getBlock();
    }

    @Override
    public void onLoad() {
        FFDSculkEvents.track(world, this);
    }

    @Override
    public void invalidate() {
        FFDSculkEvents.untrack(world, this);
        super.invalidate();
    }

    @Override
    public void onChunkUnload() {
        FFDSculkEvents.untrack(world, this);
    }

    public void bloom(BlockPos source, int reward) {
        IBlockState state = world.getBlockState(pos);
        if (state.getBlock() != FFDBlocks.SCULK_CATALYST) return;
        while (reward > 0 && cursors.size() < MAX_CURSORS) {
            int charge = Math.min(reward, SculkSpread.MAX_CHARGE);
            cursors.add(new Cursor(source, charge));
            reward -= charge;
        }
        world.setBlockState(pos, state.withProperty(BlockSculkCatalyst.BLOOM, true), 3);
        world.scheduleUpdate(pos, state.getBlock(), BlockSculkCatalyst.BLOOM_TICKS);
        FFDNetwork.sendSculkParticles(world, pos, -1);
        world.playSound(null, pos, FFDSounds.SCULK_BLOOM, SoundCategory.BLOCKS, 2.0F, 0.6F + world.rand.nextFloat() * 0.4F);
        markDirty();
    }

    @Override
    public void update() {
        if (world.isRemote || cursors.isEmpty()) return;
        Map<BlockPos, Cursor> mergeable = new HashMap<>();
        Map<BlockPos, Integer> charges = new HashMap<>();
        List<Cursor> remaining = new ArrayList<>(cursors.size());
        for (Cursor cursor : cursors) {
            cursor.update(world, pos);
            if (cursor.charge <= 0) {
                FFDNetwork.sendSculkParticles(world, cursor.pos, 0);
                continue;
            }
            charges.merge(cursor.pos, cursor.charge, Integer::sum);
            Cursor other = mergeable.putIfAbsent(cursor.pos, cursor);
            if (other != null && other.charge + cursor.charge <= SculkSpread.MAX_CHARGE) {
                other.absorb(cursor);
            } else {
                remaining.add(cursor);
                if (other != null && cursor.charge < other.charge) mergeable.put(cursor.pos, cursor);
            }
        }
        cursors.clear();
        cursors.addAll(remaining);
        charges.forEach((position, charge) -> {
            int faces = mergeable.get(position).faces;
            if (faces >= 0 && world.isBlockLoaded(position, false)) {
                int count = (int) (Math.log1p(charge) / 2.3F) + 1;
                FFDNetwork.sendSculkParticles(world, position, count << 6 | faces);
            }
        });
        markDirty();
    }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound tag) {
        super.writeToNBT(tag);
        NBTTagList saved = new NBTTagList();
        for (Cursor cursor : cursors) saved.appendTag(cursor.write());
        tag.setTag("Cursors", saved);
        return tag;
    }

    @Override
    public void readFromNBT(NBTTagCompound tag) {
        super.readFromNBT(tag);
        cursors.clear();
        NBTTagList saved = tag.getTagList("Cursors", Constants.NBT.TAG_COMPOUND);
        for (int index = 0; index < Math.min(saved.tagCount(), MAX_CURSORS); ++index) {
            Cursor cursor = Cursor.read(saved.getCompoundTagAt(index));
            if (cursor != null) cursors.add(cursor);
        }
    }
}
