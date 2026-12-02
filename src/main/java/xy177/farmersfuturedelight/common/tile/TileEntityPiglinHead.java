package xy177.farmersfuturedelight.common.tile;

import net.minecraft.block.state.IBlockState;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.play.server.SPacketUpdateTileEntity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ITickable;
import net.minecraft.util.Mirror;
import net.minecraft.util.Rotation;

public final class TileEntityPiglinHead extends TileEntity implements ITickable {
    private int rotation;
    private int animationTicks;
    private boolean animating;

    public int getRotation() {
        return rotation;
    }

    public void setRotation(int rotation) {
        this.rotation = rotation & 15;
        markDirty();
        IBlockState state = world.getBlockState(pos);
        world.notifyBlockUpdate(pos, state, state, 2);
    }

    public float animationProgress(float partialTicks) {
        return animationTicks + (animating ? partialTicks : 0.0F);
    }

    @Override
    public void update() {
        if (world.isRemote) {
            animating = world.isBlockPowered(pos);
            if (animating) animationTicks++;
        }
    }

    @Override
    public void rotate(Rotation rotation) {
        this.rotation = rotation.rotate(this.rotation, 16);
    }

    @Override
    public void mirror(Mirror mirror) {
        rotation = mirror.mirrorRotation(rotation, 16);
    }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound tag) {
        super.writeToNBT(tag);
        tag.setByte("Rot", (byte) rotation);
        return tag;
    }

    @Override
    public void readFromNBT(NBTTagCompound tag) {
        super.readFromNBT(tag);
        rotation = tag.getByte("Rot") & 15;
    }

    @Override
    public NBTTagCompound getUpdateTag() {
        return writeToNBT(new NBTTagCompound());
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
