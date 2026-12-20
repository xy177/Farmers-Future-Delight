package xy177.farmersfuturedelight.common.registry;

/**
 * Initializes the entity classes that participate in the nautilus jockey network
 * before either side can receive an entity spawn packet.  Forge 1.12 assigns
 * synchronized data ids while classes are initialized, so both sides must run
 * this small common bootstrap in the same order.
 */
public final class FFDDataParameterBootstrap {
    private static boolean initialized;

    private FFDDataParameterBootstrap() {
    }

    public static void initializeNautilusHierarchy() {
        if (initialized) {
            return;
        }
        initialized = true;
        initialize("net.minecraft.entity.EntityAgeable");
        initialize("net.minecraft.entity.monster.EntityZombie");
        initialize("xy177.farmersfuturedelight.common.entity.EntityNautilus");
        initialize("xy177.farmersfuturedelight.common.entity.EntityZombieNautilus");
    }

    public static void initialize(String className) {
        try {
            Class.forName(className, true, FFDDataParameterBootstrap.class.getClassLoader());
        } catch (ClassNotFoundException error) {
            throw new IllegalStateException("Unable to initialize entity data parameters for " + className, error);
        }
    }
}
