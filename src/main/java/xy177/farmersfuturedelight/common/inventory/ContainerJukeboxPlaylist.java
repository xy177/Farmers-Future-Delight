package xy177.farmersfuturedelight.common.inventory;

import javax.annotation.Nullable;
import net.minecraft.block.BlockJukebox.TileEntityJukebox;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.ContainerChest;
import net.minecraft.inventory.IContainerListener;
import net.minecraft.tileentity.TileEntityChest;
import xy177.farmersfuturedelight.common.FFDAllayJukeboxes;

public final class ContainerJukeboxPlaylist extends ContainerChest {
    private final TileEntityJukebox jukebox;
    private int position = -1;

    public ContainerJukeboxPlaylist(EntityPlayer player, TileEntityChest chest, @Nullable TileEntityJukebox jukebox) {
        super(player.inventory, chest, player);
        this.jukebox = jukebox;
    }

    @Override
    public void addListener(IContainerListener listener) {
        super.addListener(listener);
        listener.sendWindowProperty(this, 0, position);
    }

    @Override
    public void detectAndSendChanges() {
        super.detectAndSendChanges();
        if (jukebox == null) return;
        int current = FFDAllayJukeboxes.getPlaylistPosition(jukebox);
        if (current != position) {
            position = current;
            for (IContainerListener listener : listeners) listener.sendWindowProperty(this, 0, position);
        }
    }

    @Override
    public void updateProgressBar(int id, int data) {
        if (id == 0) position = data;
    }

    public int nextSlot() {
        return FFDAllayJukeboxes.findNextPlaylistPosition(getLowerChestInventory(), position);
    }
}
