package xy177.farmersfuturedelight.common.compat;

import java.lang.reflect.Method;
import java.util.Random;
import javax.annotation.Nullable;
import net.minecraft.block.Block;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

public final class FFDSculkBackportCompat {
    private static final String MOD = "wildupdatebackport";
    private static final ResourceLocation SHRIEKER = new ResourceLocation(MOD, "sculk_shrieker");
    private static final ResourceLocation SENSOR = new ResourceLocation(MOD, "sculk_sensor");
    private static final Logger LOGGER = LogManager.getLogger("FFD Sculk Backport Compat");

    private FFDSculkBackportCompat() {
    }

    public static boolean isExternalGrowth(Block block) {
        return block == Content.SHRIEKER_BLOCK || block == Content.SENSOR_BLOCK;
    }

    @Nullable
    public static IBlockState chooseShrieker(Random random, boolean natural) {
        PropertyBool canSummon = Content.CAN_SUMMON;
        if (canSummon == null || random.nextInt(11) != 0) return null;
        return Content.SHRIEKER_BLOCK.getDefaultState().withProperty(canSummon, natural);
    }

    public static void sensorActivated(World world, BlockPos pos, @Nullable Entity source) {
        if (Content.SHRIEKER_BLOCK == null || source == null) return;
        EventAccess access = BackportEvents.access;
        if (access == null) return;
        try {
            access.emit.invoke(null, world, access.clicking, pos, access.contextOf.invoke(null, source));
        } catch (ReflectiveOperationException | RuntimeException | LinkageError exception) {
            BackportEvents.access = null;
            LOGGER.warn("Unable to send sculk sensor activation to BackportCore", exception);
        }
    }

    private static final class Content {
        private static final Block SHRIEKER_BLOCK = registeredBlock(SHRIEKER);
        private static final Block SENSOR_BLOCK = registeredBlock(SENSOR);
        private static final PropertyBool CAN_SUMMON = findCanSummon();

        @Nullable
        private static Block registeredBlock(ResourceLocation name) {
            return ForgeRegistries.BLOCKS.containsKey(name) ? ForgeRegistries.BLOCKS.getValue(name) : null;
        }

        @Nullable
        private static PropertyBool findCanSummon() {
            if (SHRIEKER_BLOCK == null) return null;
            IProperty<?> property = SHRIEKER_BLOCK.getBlockState().getProperty("can_summon");
            return property instanceof PropertyBool ? (PropertyBool) property : null;
        }
    }

    private static final class BackportEvents {
        private static volatile EventAccess access = findAccess();

        @Nullable
        private static EventAccess findAccess() {
            if (!Loader.isModLoaded("backportcore")) return null;
            try {
                return new EventAccess();
            } catch (ReflectiveOperationException | RuntimeException | LinkageError exception) {
                LOGGER.warn("Unable to initialize BackportCore sculk events", exception);
                return null;
            }
        }
    }

    private static final class EventAccess {
        private final Object clicking;
        private final Method contextOf;
        private final Method emit;

        private EventAccess() throws ReflectiveOperationException {
            String namespace = "com.exiledradio.backportcore.gameevent.";
            Class<?> event = Class.forName(namespace + "GameEvent");
            Class<?> context = Class.forName(namespace + "GameEventContext");
            Class<?> events = Class.forName(namespace + "GameEvents");
            clicking = event.getField("SCULK_SENSOR_TENDRILS_CLICKING").get(null);
            contextOf = context.getMethod("of", Entity.class);
            emit = events.getMethod("emit", World.class, event, BlockPos.class, context);
        }
    }
}
