package xy177.farmersfuturedelight.common.enchantment;

import com.google.common.collect.Iterators;
import com.google.common.collect.Lists;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Random;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.enchantment.EnumEnchantmentType;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.registry.RegistryNamespaced;
import xy177.farmersfuturedelight.FarmerFutureDelight;
import xy177.farmersfuturedelight.api.EnchantmentAvailability;
import xy177.farmersfuturedelight.common.registry.FFDEnchantments;

public final class EnchantmentSwiftSneak extends Enchantment {
    public EnchantmentSwiftSneak() {
        super(Rarity.VERY_RARE, EnumEnchantmentType.ARMOR_LEGS,
                new EntityEquipmentSlot[]{EntityEquipmentSlot.LEGS});
        setRegistryName(FarmerFutureDelight.MODID, "swift_sneak");
        setName(FarmerFutureDelight.MODID + ".swift_sneak");
    }

    @Override
    public int getMaxLevel() {
        return 3;
    }

    @Override
    public int getMinEnchantability(int level) {
        return 25 * level;
    }

    @Override
    public int getMaxEnchantability(int level) {
        return getMinEnchantability(level) + 50;
    }

    @Override
    public boolean isTreasureEnchantment() {
        return true;
    }

    public static Iterator<Enchantment> discoverable(RegistryNamespaced<ResourceLocation, Enchantment> registry) {
        return filter(registry, EnchantmentAvailability.discoverableOverrides());
    }

    private static Iterator<Enchantment> filter(RegistryNamespaced<ResourceLocation, Enchantment> registry,
                                                Map<ResourceLocation, Boolean> overrides) {
        return Iterators.filter(registry.iterator(), enchantment -> overrides.getOrDefault(
                enchantment.getRegistryName(), !(enchantment instanceof EnchantmentSwiftSneak)));
    }

    public static Object randomTrade(RegistryNamespaced<ResourceLocation, Enchantment> registry, Random random) {
        List<Enchantment> choices = Lists.newArrayList(filter(registry, EnchantmentAvailability.tradeableOverrides()));
        return choices.isEmpty() ? null : choices.get(random.nextInt(choices.size()));
    }

    public static float sneakingSpeed(EntityPlayer player) {
        int level = EnchantmentHelper.getEnchantmentLevel(FFDEnchantments.SWIFT_SNEAK,
                player.getItemStackFromSlot(EntityEquipmentSlot.LEGS));
        return MathHelper.clamp(0.3F + 0.15F * level, 0.0F, 1.0F);
    }
}
