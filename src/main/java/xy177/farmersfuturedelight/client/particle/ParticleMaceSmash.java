package xy177.farmersfuturedelight.client.particle;

import java.util.Random;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.ParticleDigging;
import net.minecraft.util.EnumBlockRenderType;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import xy177.farmersfuturedelight.common.item.ItemMace;

public final class ParticleMaceSmash extends ParticleDigging {
    private ParticleMaceSmash(World world, BlockPos pos, IBlockState state,
                              double x, double y, double z, double rise) {
        super(world, x, y, z, 0.0D, rise, 0.0D, state);
        setBlockPos(pos);
        Random random = world.rand;
        motionX = random.nextGaussian() / 30.0D;
        motionY = rise + random.nextGaussian() / 2.0D;
        motionZ = random.nextGaussian() / 30.0D;
        particleMaxAge = 20 + random.nextInt(20);
    }

    public static boolean handleEvent(int event, BlockPos pos, int count) {
        if (event != ItemMace.SMASH_EVENT) return false;
        Minecraft minecraft = Minecraft.getMinecraft();
        World world = minecraft.world;
        if (world == null) return true;
        IBlockState state = world.getBlockState(pos);
        if (state.getRenderType() == EnumBlockRenderType.INVISIBLE) return true;
        addParticles(minecraft, world, pos, state, count / 3.0F, 0.0D, 0.2F);
        addParticles(minecraft, world, pos, state, count / 1.5F, 3.5D, 0.05F);
        return true;
    }

    public static void addParticles(Minecraft minecraft, World world, BlockPos pos, IBlockState state,
                                     float count, double radius, float speed) {
        Random random = world.rand;
        for (int i = 0; i < count; ++i) {
            double x = pos.getX() + 0.5D + radius * Math.cos(i) + random.nextGaussian() / 2.0D;
            double z = pos.getZ() + 0.5D + radius * Math.sin(i) + random.nextGaussian() / 2.0D;
            minecraft.effectRenderer.addEffect(new ParticleMaceSmash(world, pos, state,
                    x, pos.getY() + 1.0D, z, random.nextGaussian() * speed));
        }
    }
}
