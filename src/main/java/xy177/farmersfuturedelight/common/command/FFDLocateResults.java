package xy177.farmersfuturedelight.common.command;

import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.util.text.event.ClickEvent;
import net.minecraft.util.text.event.HoverEvent;

public final class FFDLocateResults {
    private FFDLocateResults() {
    }

    public static ITextComponent structure(ITextComponent message) {
        if (!(message instanceof TextComponentTranslation)) return message;
        TextComponentTranslation translation = (TextComponentTranslation) message;
        if (!"commands.locate.success".equals(translation.getKey())) return message;
        Object[] args = translation.getFormatArgs();
        return new TextComponentTranslation("commands.farmers_future_delight.locate.success", args[0],
                coordinates((int) args[1], "~", (int) args[2]));
    }

    static ITextComponent coordinates(int x, String y, int z) {
        ITextComponent coordinates = new TextComponentString("[" + x + ", " + y + ", " + z + "]");
        coordinates.getStyle().setColor(TextFormatting.GREEN)
                .setClickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, "/tp @s " + x + " " + y + " " + z))
                .setHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT,
                        new TextComponentTranslation("commands.farmers_future_delight.locate.teleport")));
        return coordinates;
    }
}
