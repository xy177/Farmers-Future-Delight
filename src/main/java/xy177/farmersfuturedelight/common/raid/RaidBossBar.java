package xy177.farmersfuturedelight.common.raid;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.BossInfoServer;
import xy177.farmersfuturedelight.api.raid.RaidEventDefinition;

final class RaidBossBar {
    private final RaidEventDefinition.BossBar style;
    private final Map<EntityPlayerMP, BossInfoServer> bars = new LinkedHashMap<>();
    private Function<String, ITextComponent> name;
    private boolean visible;
    private float percent = 1.0F;

    RaidBossBar(RaidEventDefinition.BossBar style) {
        this.style = style;
        name = language -> new TextComponentTranslation(style.getTitle());
    }

    public ITextComponent title(EntityPlayerMP player) {
        return name.apply(player.language);
    }

    void addPlayer(EntityPlayerMP player) {
        BossInfoServer bar = bars.get(player);
        if (bar != null) {
            bar.setName(title(player));
            return;
        }
        bar = new BossInfoServer(title(player), style.getColor(), style.getOverlay());
        bar.setPercent(percent);
        bar.setVisible(visible);
        bars.put(player, bar);
        bar.addPlayer(player);
    }

    void removePlayer(EntityPlayerMP player) {
        BossInfoServer bar = bars.remove(player);
        if (bar != null) bar.removePlayer(player);
    }

    Collection<EntityPlayerMP> getPlayers() { return Collections.unmodifiableSet(bars.keySet()); }

    void setVisible(boolean value) {
        if (visible == value) return;
        visible = value;
        for (BossInfoServer bar : bars.values()) bar.setVisible(value);
    }

    void setName(Function<String, ITextComponent> value) {
        name = value;
        for (Map.Entry<EntityPlayerMP, BossInfoServer> entry : bars.entrySet()) {
            entry.getValue().setName(title(entry.getKey()));
        }
    }

    void setPercent(float value) {
        if (percent == value) return;
        percent = value;
        for (BossInfoServer bar : bars.values()) bar.setPercent(value);
    }
}
