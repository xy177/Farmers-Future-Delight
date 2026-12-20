package xy177.farmersfuturedelight.common.item;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.DamageSource;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.eventhandler.Event;
import net.minecraftforge.fml.common.Loader;

public final class FFDRLCombatCompat {
    private static final String PRE_EVENT = "bettercombat.mod.event.RLCombatModifyDamageEvent$Pre";
    private static final String POST_EVENT = "bettercombat.mod.event.RLCombatModifyDamageEvent$Post";

    private FFDRLCombatCompat() {
    }

    public static SpearDamage modifySpearDamage(EntityPlayer attacker, Entity target, ItemStack stack,
                                                 float baseDamage, float enchantmentDamage,
                                                 DamageSource source, boolean offhand) {
        if (!Loader.isModLoaded("bettercombatmod")) {
            return new SpearDamage(baseDamage + enchantmentDamage, source, false);
        }
        try {
            EventApi api = EventApi.INSTANCE;
            float cooledStrength = attacker.getCooledAttackStrength(0.5F);
            Object pre = api.preConstructor.newInstance(attacker, target, offhand, stack, baseDamage,
                    cooledStrength, attacker.motionX, attacker.motionY, attacker.motionZ);
            boolean preCanceled = MinecraftForge.EVENT_BUS.post((Event) pre);
            if (preCanceled) return new SpearDamage(baseDamage + enchantmentDamage, source, true);
            float damage = baseDamage + (float) api.getDamageModifier.invoke(pre) + enchantmentDamage;
            Object post = api.postConstructor.newInstance(attacker, target, offhand, stack, damage,
                    cooledStrength, attacker.motionX, attacker.motionY, attacker.motionZ, source);
            boolean canceled = MinecraftForge.EVENT_BUS.post((Event) post);
            damage += (float) api.getDamageModifier.invoke(post);
            source = (DamageSource) api.getDamageSource.invoke(post);
            return new SpearDamage(damage, source, canceled);
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException("Could not apply RLCombat damage events to a spear hit", exception);
        }
    }

    public static final class SpearDamage {
        public final float damage;
        public final DamageSource source;
        public final boolean canceled;

        private SpearDamage(float damage, DamageSource source, boolean canceled) {
            this.damage = damage;
            this.source = source;
            this.canceled = canceled;
        }
    }

    private static final class EventApi {
        private static final EventApi INSTANCE = new EventApi();

        private final Constructor<?> preConstructor;
        private final Constructor<?> postConstructor;
        private final Method getDamageModifier;
        private final Method getDamageSource;

        private EventApi() {
            try {
                Class<?> preEvent = Class.forName(PRE_EVENT);
                Class<?> postEvent = Class.forName(POST_EVENT);
                Class<?>[] arguments = {
                        EntityPlayer.class, Entity.class, boolean.class, ItemStack.class, float.class, float.class,
                        double.class, double.class, double.class
                };
                preConstructor = preEvent.getConstructor(arguments);
                postConstructor = postEvent.getConstructor(EntityPlayer.class, Entity.class, boolean.class,
                        ItemStack.class, float.class, float.class, double.class, double.class, double.class,
                        DamageSource.class);
                getDamageModifier = preEvent.getMethod("getDamageModifier");
                getDamageSource = postEvent.getMethod("getDamageSource");
            } catch (ReflectiveOperationException exception) {
                throw new ExceptionInInitializerError(exception);
            }
        }
    }
}
