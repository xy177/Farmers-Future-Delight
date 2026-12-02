package xy177.farmersfuturedelight.common.compat;

import java.lang.reflect.Method;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraftforge.fml.common.Loader;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

public final class FFDWingsCompat {
    private static final Logger LOGGER = LogManager.getLogger("FFD Wings Compat");

    private FFDWingsCompat() {
    }

    public static boolean hasFlightPose(EntityPlayer player) {
        FlightAccess access = Wings.access;
        if (access == null) {
            return false;
        }
        try {
            Object flight = access.getFlight.invoke(null, player);
            return flight != null && ((Boolean) access.isFlying.invoke(flight)
                    || (Float) access.flyingAmount.invoke(flight, 0.0F) > 0.0F
                    || (Float) access.flyingAmount.invoke(flight, 1.0F) > 0.0F);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError exception) {
            Wings.access = null;
            LOGGER.warn("Unable to read Wings flight pose", exception);
            return false;
        }
    }

    private static final class Wings {
        private static volatile FlightAccess access = findFlightAccess();

        private static FlightAccess findFlightAccess() {
            if (!Loader.isModLoaded("wings")) {
                return null;
            }
            try {
                return new FlightAccess();
            } catch (ReflectiveOperationException | RuntimeException | LinkageError exception) {
                LOGGER.warn("Unable to initialize Wings flight pose compatibility", exception);
                return null;
            }
        }
    }

    private static final class FlightAccess {
        private final Method getFlight;
        private final Method isFlying;
        private final Method flyingAmount;

        private FlightAccess() throws ReflectiveOperationException {
            Class<?> flights = Class.forName("me.paulf.wings.server.flight.Flights");
            Class<?> flight = Class.forName("me.paulf.wings.server.flight.Flight");
            getFlight = flights.getMethod("get", EntityPlayer.class);
            isFlying = flight.getMethod("isFlying");
            flyingAmount = flight.getMethod("getFlyingAmount", float.class);
        }
    }
}
