package xy177.farmersfuturedelight.common.entity;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityList;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.ResourceLocation;
import xy177.farmersfuturedelight.FarmerFutureDelight;

final class FFDRidingAttachments {
    private FFDRidingAttachments() {}

    static double riderOffset(Entity rider) {
        if (rider instanceof EntityPlayer) return -0.6D;
        ResourceLocation type = EntityList.getKey(rider);
        if (type == null) return rider.getYOffset();
        switch (type.getResourceDomain()) {
            case "minecraft":
                switch (type.getResourcePath()) {
                    case "zombie":
                    case "husk":
                    case "zombie_villager":
                    case "zombie_pigman":
                        return zombieOffset((EntityZombie) rider);
                    case "skeleton":
                    case "stray": return -0.7D;
                    case "wither_skeleton": return -0.875D;
                    case "evocation_illager":
                    case "illusion_illager":
                    case "vindication_illager": return -0.6D;
                    case "ghast": return 0.5D;
                    case "giant": return -3.75D;
                    case "vex": return 0.04D;
                    default: return 0.0D;
                }
            case FarmerFutureDelight.MODID:
                switch (type.getResourcePath()) {
                    case "drowned": return zombieOffset((EntityZombie) rider);
                    case "bogged":
                    case "parched":
                    case "piglin":
                    case "piglin_brute": return -0.7D;
                    case "pillager": return -0.6D;
                    case "phantom": return -0.125D;
                    case "happy_ghast": return 0.5D;
                    case "allay": return 0.04D;
                    default: return 0.0D;
                }
            default: return rider.getYOffset();
        }
    }

    public static double zombieOffset(EntityZombie rider) {
        return rider.isChild() ? -0.1875D : -0.7D;
    }
}
