package xy177.farmersfuturedelight.common.block;

import net.minecraft.block.Block;
import net.minecraft.block.material.EnumPushReaction;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.Entity;
import net.minecraft.entity.boss.EntityDragon;
import net.minecraft.entity.boss.EntityWither;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.MobEffects;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.NonNullList;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.event.ForgeEventFactory;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.common.FFDCreativeTab;
import xy177.farmersfuturedelight.common.registry.FFDSounds;

public final class BlockReinforcedDeepslate extends Block {
    private static final float[] FATIGUE = {0.3F, 0.09F, 0.0027F, 0.00081F};

    public BlockReinforcedDeepslate() {
        super(Material.ROCK, MapColor.GRAY);
        setRegistryName(FarmerFutureDelight.MODID, "reinforced_deepslate");
        setUnlocalizedName(FarmerFutureDelight.MODID + ".reinforced_deepslate");
        setCreativeTab(FFDCreativeTab.INSTANCE);
        setHardness(55.0F);
        setResistance(2000.0F);
        setSoundType(FFDSounds.DEEPSLATE);
    }

    @Override
    public float getPlayerRelativeBlockHardness(IBlockState state, EntityPlayer player, World world, BlockPos pos) {
        float speed = 1.0F;
        PotionEffect haste = player.getActivePotionEffect(MobEffects.HASTE);
        PotionEffect fatigue = player.getActivePotionEffect(MobEffects.MINING_FATIGUE);
        if (haste != null) speed *= 1.0F + 0.2F * (haste.getAmplifier() + 1);
        if (fatigue != null) speed *= FATIGUE[Math.min(FATIGUE.length - 1, fatigue.getAmplifier())];
        if (player.isInsideOfMaterial(Material.WATER) && !EnchantmentHelper.getAquaAffinityModifier(player)) speed /= 5.0F;
        if (!player.onGround) speed /= 5.0F;
        return Math.max(0.0F, ForgeEventFactory.getBreakSpeed(player, state, speed, pos)) / 55.0F / 30.0F;
    }

    @Override
    public void getDrops(NonNullList<ItemStack> drops, IBlockAccess world, BlockPos pos, IBlockState state, int fortune) {
    }

    @Override
    public boolean canSilkHarvest(World world, BlockPos pos, IBlockState state, EntityPlayer player) {
        return false;
    }

    @Override
    public EnumPushReaction getMobilityFlag(IBlockState state) {
        return EnumPushReaction.BLOCK;
    }

    @Override
    public boolean canEntityDestroy(IBlockState state, IBlockAccess world, BlockPos pos, Entity entity) {
        return !(entity instanceof EntityWither || entity instanceof EntityDragon)
                && super.canEntityDestroy(state, world, pos, entity);
    }
}
