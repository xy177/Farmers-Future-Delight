package xy177.farmersfuturedelight.common;

import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.entity.Entity;
import net.minecraft.entity.IProjectile;
import net.minecraft.entity.item.EntityBoat;
import net.minecraft.entity.item.EntityMinecart;
import net.minecraft.entity.projectile.EntityFireball;
import net.minecraft.entity.projectile.EntityFishHook;
import net.minecraft.entity.projectile.EntityShulkerBullet;
import net.minecraft.init.Items;
import net.minecraft.item.EnumRarity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemFood;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.border.WorldBorder;
import xy177.farmersfuturedelight.FarmerFutureDelight;

public final class FFDBraveryRules {
    private static final ThreadLocal<Map<Entity, BorderContact>> BORDER_CONTACTS =
            ThreadLocal.withInitial(IdentityHashMap::new);

    private FFDBraveryRules() {
    }

    public static boolean wolfFood(ItemFood food) {
        return wolfFood(food.isWolfsFavoriteMeat(), food);
    }

    public static boolean wolfFood(boolean original, ItemFood food) {
        return original || food == Items.FISH || food == Items.COOKED_FISH || food == Items.RABBIT_STEW;
    }

    public static int portalCooldown(int original, Entity entity) {
        if (entity instanceof EntityBoat || entity instanceof EntityMinecart) return 10;
        return hasProjectilePortalTiming(entity) ? 2 : original;
    }

    public static int portalEntryDelay(int original, Entity entity) {
        return hasProjectilePortalTiming(entity) ? 0 : original;
    }

    public static boolean hasProjectilePortalTiming(Entity entity) {
        return entity instanceof IProjectile || entity instanceof EntityFishHook
                || entity instanceof EntityFireball || entity instanceof EntityShulkerBullet;
    }

    public static void beforeProjectileTick(Entity projectile) {
        WorldBorder border = projectile.world.getWorldBorder();
        double x = projectile.posX;
        double z = projectile.posZ;
        double dx = projectile.motionX;
        double dz = projectile.motionZ;
        if (x < border.minX() || x >= border.maxX() || z < border.minZ() || z >= border.maxZ()) return;
        double edgeX = dx > 0.0D ? border.maxX() - x : x - border.minX();
        double edgeZ = dz > 0.0D ? border.maxZ() - z : z - border.minZ();
        double stepX = dx == 0.0D ? Double.POSITIVE_INFINITY : edgeX / Math.abs(dx);
        double stepZ = dz == 0.0D ? Double.POSITIVE_INFINITY : edgeZ / Math.abs(dz);
        double step = Math.min(stepX, stepZ);
        if (step > 1.0D) return;
        double fraction = Math.max(0.0D, step - 1.0E-5D / Math.max(Math.abs(dx), Math.abs(dz)));
        Vec3d clipped = new Vec3d(x + dx * fraction, projectile.posY + projectile.motionY * fraction, z + dz * fraction);
        BORDER_CONTACTS.get().put(projectile, new BorderContact(clipped, dx, projectile.motionY, dz,
                stepX <= stepZ, stepZ <= stepX));
        projectile.motionX *= fraction;
        projectile.motionY *= fraction;
        projectile.motionZ *= fraction;
    }

    public static void afterProjectileTick(Entity projectile) {
        BorderContact contact = BORDER_CONTACTS.get().remove(projectile);
        if (contact == null || projectile.isDead || projectile.getPositionVector().squareDistanceTo(contact.clipped) > 1.0E-5D) {
            return;
        }
        projectile.motionX = contact.reflectX ? -contact.dx * 0.2D : contact.dx * 0.8D;
        projectile.motionY = contact.dy * 0.8D;
        projectile.motionZ = contact.reflectZ ? -contact.dz * 0.2D : contact.dz * 0.8D;
    }

    public static EnumRarity rarity(EnumRarity original, ItemStack stack) {
        Item item = stack.getItem();
        if (FFDConfig.modernGoldenAppleRarity && item == Items.GOLDEN_APPLE) {
            return stack.getMetadata() == 1 ? EnumRarity.RARE : EnumRarity.COMMON;
        }
        if (item == Items.SKULL) {
            if (stack.getMetadata() == 1) return EnumRarity.RARE;
            if (stack.getMetadata() == 5) return EnumRarity.EPIC;
        }
        ResourceLocation name = item.getRegistryName();
        if (name == null) return original;
        String path = name.getResourcePath();
        if ("minecraft".equals(name.getResourceDomain())) {
            switch (path) {
                case "end_crystal": return EnumRarity.COMMON;
                case "nether_star": return EnumRarity.RARE;
                case "elytra": return EnumRarity.EPIC;
                case "nautilus_shell": return EnumRarity.UNCOMMON;
                default:
                    return path.startsWith("chainmail_") || path.startsWith("record_") ? EnumRarity.UNCOMMON : original;
            }
        }
        if (!FarmerFutureDelight.MODID.equals(name.getResourceDomain())) return original;
        switch (path) {
            case "trident":
            case "music_disc_otherside":
            case "music_disc_pigstep":
            case "skull_banner_pattern":
            case "mojang_banner_pattern":
            case "ward_armor_trim_smithing_template":
            case "eye_armor_trim_smithing_template":
            case "vex_armor_trim_smithing_template":
            case "spire_armor_trim_smithing_template": return EnumRarity.RARE;
            case "silence_armor_trim_smithing_template": return EnumRarity.EPIC;
            case "sniffer_egg":
            case "recovery_compass":
            case "disc_fragment_5":
            case "nautilus_shell":
            case "echo_shard":
            case "goat_horn":
            case "ominous_bottle":
            case "music_disc_relic":
            case "music_disc_5":
            case "netherite_upgrade_smithing_template": return EnumRarity.UNCOMMON;
            default:
                return path.endsWith("_pottery_sherd") || path.endsWith("_armor_trim_smithing_template")
                        ? EnumRarity.UNCOMMON : original;
        }
    }

    public static net.minecraftforge.common.IRarity forgeRarity(net.minecraftforge.common.IRarity original, ItemStack stack) {
        return original instanceof EnumRarity ? rarity((EnumRarity) original, stack) : original;
    }

    private static final class BorderContact {
        final Vec3d clipped;
        final double dx;
        final double dy;
        final double dz;
        final boolean reflectX;
        final boolean reflectZ;

        BorderContact(Vec3d clipped, double dx, double dy, double dz, boolean reflectX, boolean reflectZ) {
            this.clipped = clipped;
            this.dx = dx;
            this.dy = dy;
            this.dz = dz;
            this.reflectX = reflectX;
            this.reflectZ = reflectZ;
        }
    }
}
