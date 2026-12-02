package xy177.farmersfuturedelight.common.block;

import xy177.farmersfuturedelight.common.registry.FFDBlocks;
import xy177.farmersfuturedelight.common.registry.FFDSounds;

public class BlockAzaleaLeaves extends BlockModernLeaves {
    public BlockAzaleaLeaves(boolean flowering) {
        super(flowering ? "flowering_azalea_leaves" : "azalea_leaves", FFDSounds.AZALEA_LEAVES,
                () -> flowering ? FFDBlocks.FLOWERING_AZALEA : FFDBlocks.AZALEA);
    }
}
