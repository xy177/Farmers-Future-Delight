package xy177.farmersfuturedelight.client.friends;

import java.util.UUID;
import net.minecraftforge.common.config.Configuration;
import xy177.farmersfuturedelight.common.FFDConfig;
import xy177.farmersfuturedelight.common.FFDConfiguration;

public final class FFDFriendsPreferences {

    private FFDFriendsPreferences() { }

    public static Configuration config() {
        return FFDConfig.configuration();
    }

    public static boolean allowed(UUID id) {
        return id != null && config().hasKey("internal.friend_accounts", id.toString())
                && config().get("internal.friend_accounts", id.toString(), false).getBoolean();
    }

    public static void allow(UUID id, boolean enabled) {
        if (id == null) return;
        config().get("internal.friend_accounts", id.toString(), false).set(enabled);
        config().save();
    }

    public static boolean notifications() {
        return config().getBoolean("notifications", FFDConfiguration.FRIENDS, false, "");
    }

    public static void notifications(boolean enabled) {
        config().get(FFDConfiguration.FRIENDS, "notifications", false).set(enabled);
        config().save();
    }

    public static int sharing() {
        return config().getInt("sharePresence", FFDConfiguration.FRIENDS, 2, 0, 2, "");
    }

    public static void sharing(int value) {
        config().get(FFDConfiguration.FRIENDS, "sharePresence", 2).set(Math.max(0, Math.min(2, value)));
        config().save();
    }
}
