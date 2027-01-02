package xy177.farmersfuturedelight.common.worldgen;

import net.minecraft.block.state.IBlockState;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldType;
import xy177.farmersfuturedelight.common.world.modern.ModernGenerationBridge.Height;

/**
 * A decoration's current native writer. All queries refer to the shared live
 * view, including earlier changes from this placement.
 */
final class FFDDirectPlacement implements FFDFeature.Editor {
    private final FFDFeature.View source;
    private final FFDFeature.Plan plan;
    private final int ordinal;
    private FFDFeature.ObjectPlan output;

    FFDDirectPlacement(FFDFeature.View source, FFDFeature.Plan plan, int ordinal) {
        this.source = source;
        this.plan = plan;
        this.ordinal = ordinal;
    }

    boolean changed() {
        return output != null;
    }

    private FFDFeature.ObjectPlan target() {
        if (output == null) output = plan.compose(ordinal);
        return output;
    }

    @Override
    public long seed() {
        return source.seed();
    }

    @Override
    public int chunkX() {
        return source.chunkX();
    }

    @Override
    public int chunkZ() {
        return source.chunkZ();
    }

    @Override
    public boolean containsColumn(int chunkX, int chunkZ) {
        return source.containsColumn(chunkX, chunkZ);
    }

    @Override
    public int minY() {
        return source.minY();
    }

    @Override
    public int maxYExclusive() {
        return source.maxYExclusive();
    }

    @Override
    public int surfaceBiomeId(int x, int z) {
        return source.surfaceBiomeId(x, z);
    }

    @Override
    public int verticalBiomeId(int x, int y, int z) {
        return source.verticalBiomeId(x, y, z);
    }

    @Override
    public boolean hasBlocks(int x, int z, int sectionY) {
        return source.hasBlocks(x, z, sectionY);
    }

    @Override
    public int height(Height kind, int x, int z) {
        return source.height(kind, x, z);
    }

    @Override
    public int legacyHeight(int x, int z) {
        return source.legacyHeight(x, z);
    }

    @Override
    public int waterBaseY(int x, int z) {
        return source.waterBaseY(x, z);
    }

    @Override
    public int waterTopY(int x, int z) {
        return source.waterTopY(x, z);
    }

    @Override
    public WorldType getWorldType() {
        return source.getWorldType();
    }

    @Override
    public IBlockState get(int x, int y, int z) {
        return source.get(x, y, z);
    }

    @Override
    public boolean hasFluid(int x, int y, int z) {
        return source.hasFluid(x, y, z);
    }

    @Override
    public IBlockState fluidReplacement(int x, int y, int z, IBlockState host) {
        return source.fluidReplacement(x, y, z, host);
    }

    @Override
    public boolean planPlantGrowth(FFDFeature.Editor area, BlockPos ground, BlockPos origin) {
        return source.planPlantGrowth(area, ground, origin);
    }

    @Override
    public void set(int x, int y, int z, IBlockState state) {
        if (y < minY() || y >= maxYExclusive()) throw new IndexOutOfBoundsException("Block outside terrain");
        IBlockState before = source.get(x, y, z);
        if (before == state) return;
        target().set(x, y, z, before, state);
    }

    @Override
    public void effect(String type, BlockPos pos, NBTTagCompound data) {
        int x = pos.getX(), y = pos.getY(), z = pos.getZ();
        FFDFeature.emitEffect(target(), plan.nextEffect(), type, x, y, z, source.get(x, y, z), data);
    }
}
