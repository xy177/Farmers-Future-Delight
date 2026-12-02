package xy177.farmersfuturedelight.client.chat;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.lwjgl.input.Keyboard;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.network.play.client.CPacketTabComplete;
import net.minecraft.util.text.TextFormatting;
import net.minecraftforge.client.ClientCommandHandler;
import net.minecraftforge.fml.relauncher.ReflectionHelper;

public final class FFDChatAutocomplete {
    private static final Pattern WHITESPACE = Pattern.compile("\\s+");
    private static final int MAX_VISIBLE = 10;
    private static final int ROW_HEIGHT = 12;
    private static final Field SCROLL_START = ReflectionHelper.findField(GuiTextField.class,
            new String[] {"lineScrollOffset", "field_146225_q"});

    private final Minecraft minecraft;
    private final GuiTextField textField;
    private final List<String> completions = new ArrayList<>();
    private int selected;
    private int offset;
    private int visibleRows = MAX_VISIBLE;
    private boolean tabCycles;
    private boolean hidden;
    private int lastMouseX = Integer.MIN_VALUE;
    private int lastMouseY = Integer.MIN_VALUE;
    private String lastText;
    private int lastCursor = -1;
    private Request displayedRequest;
    private Request pendingRequest;
    private Request queuedRequest;
    private Request tabRequest;
    private int tabOffset;
    private ClickBox clickBox = new ClickBox(0, 0, 0, 0);

    public FFDChatAutocomplete(GuiTextField textField) {
        this.minecraft = Minecraft.getMinecraft();
        this.textField = textField;
    }

    public boolean onKeyPress(int keyCode) {
        if (keyCode == Keyboard.KEY_TAB) {
            return complete(Keyboard.isKeyDown(Keyboard.KEY_LSHIFT)
                    || Keyboard.isKeyDown(Keyboard.KEY_RSHIFT));
        }
        if (completions.isEmpty() || hidden) {
            return false;
        }
        if (keyCode == Keyboard.KEY_ESCAPE) {
            hidden = true;
            clickBox = new ClickBox(0, 0, 0, 0);
            return true;
        }
        if (keyCode == Keyboard.KEY_UP || keyCode == Keyboard.KEY_DOWN) {
            cycle(keyCode == Keyboard.KEY_UP ? -1 : 1);
            tabCycles = false;
            return true;
        }
        return false;
    }

    private boolean complete(boolean reverse) {
        if (completions.isEmpty()) {
            Request request = queuedRequest != null ? queuedRequest : pendingRequest;
            if (request == null || !request.matches(textField)) {
                return false;
            }
            if (tabRequest != request) {
                tabRequest = request;
                tabOffset = 0;
            } else {
                tabOffset += reverse ? -1 : 1;
            }
            return true;
        }
        if (hidden) {
            hidden = false;
            tabCycles = false;
        } else {
            if (tabCycles) cycle(reverse ? -1 : 1);
            applySelected();
        }
        return true;
    }

    public boolean onClick(int mouseX, int mouseY) {
        if (!clickBox.contains(mouseX, mouseY)) {
            return false;
        }
        int index = offset + (mouseY - clickBox.y) / ROW_HEIGHT;
        if (index >= 0 && index < completions.size()) {
            selected = index;
            applySelected();
        }
        return true;
    }

    public boolean onScroll(int mouseX, int mouseY, int scroll) {
        if (!clickBox.contains(mouseX, mouseY)) {
            return false;
        }
        offset = Math.max(0, Math.min(offset + scroll,
                Math.max(0, completions.size() - visibleRows)));
        return true;
    }

    public void render(int mouseX, int mouseY, FontRenderer font) {
        if (completions.isEmpty() || hidden) {
            clickBox = new ClickBox(0, 0, 0, 0);
            return;
        }
        int availableRows = Math.max(1, (textField.y - 4) / ROW_HEIGHT);
        visibleRows = Math.min(Math.min(MAX_VISIBLE, availableRows), completions.size());
        offset = Math.min(offset, completions.size() - visibleRows);
        String text = textField.getText();
        int cursor = textField.getCursorPosition();
        int start = displayedRequest.start;
        int textOrigin = textField.x + (textField.getEnableBackgroundDrawing() ? 4 : 0);
        int scrollStart = Math.min(textScrollStart(), text.length());
        int x = textOrigin + Math.min(font.getStringWidth(text.substring(scrollStart, Math.max(scrollStart, start))),
                Math.max(0, textField.getWidth() - 2));
        int width = 0;
        for (String completion : completions) {
            width = Math.max(width, font.getStringWidth(completion));
        }
        int screenWidth = minecraft.currentScreen == null ? textField.x + textField.getWidth()
                : minecraft.currentScreen.width;
        int left = Math.max(2, Math.min(x, screenWidth - width - 8));
        int top = Math.max(2, textField.y - visibleRows * ROW_HEIGHT - 3);
        int right = Math.min(screenWidth - 2, left + width + 6);
        int bottom = top + visibleRows * ROW_HEIGHT;
        int hovered = mouseX >= left && mouseX < right && mouseY >= top && mouseY < bottom
                ? offset + (mouseY - top) / ROW_HEIGHT : -1;
        if (hovered >= 0 && (mouseX != lastMouseX || mouseY != lastMouseY)) {
            selected = hovered;
        }
        lastMouseX = mouseX;
        lastMouseY = mouseY;
        String suggested = displayedRequest.apply(completions.get(selected));
        if (cursor == text.length() && suggested.startsWith(text) && suggested.length() > cursor) {
            int typedWidth = font.getStringWidth(text.substring(scrollStart));
            String suffix = font.trimStringToWidth(suggested.substring(cursor),
                    Math.max(0, textField.getWidth() - typedWidth));
            font.drawStringWithShadow(suffix, textOrigin + typedWidth, textField.y, 0xFF808080);
        }
        Gui.drawRect(left, top, right, bottom, 0xD0000000);
        for (int row = 0; row < visibleRows; row++) {
            int index = offset + row;
            String completion = font.trimStringToWidth(completions.get(index), Math.max(0, right - left - 6));
            font.drawStringWithShadow(completion, left + 3,
                    top + row * ROW_HEIGHT + 2, index == selected
                            ? 0xFFFFFF00 : 0xFFFFFFFF);
        }
        if (offset > 0) drawScrollEdge(left, right, top);
        if (offset + visibleRows < completions.size()) drawScrollEdge(left, right, bottom - 1);
        clickBox = new ClickBox(left, top, right - left, bottom - top);
    }

    private static void drawScrollEdge(int left, int right, int y) {
        for (int x = left; x < right; x += 2) {
            Gui.drawRect(x, y, x + 1, y + 1, 0xFFFFFFFF);
        }
    }

    private int textScrollStart() {
        try {
            return SCROLL_START.getInt(textField);
        } catch (IllegalAccessException exception) {
            throw new IllegalStateException(exception);
        }
    }

    public void requestUpdate() {
        if (minecraft.player == null || minecraft.player.connection == null) {
            pendingRequest = null;
            clear();
            return;
        }
        String text = textField.getText();
        int cursor = textField.getCursorPosition();
        if (cursor == lastCursor && text.equals(lastText)) return;
        lastText = text;
        lastCursor = cursor;
        if (cursor <= 0 || text.isEmpty()) {
            clear();
            return;
        }
        String prefix = text.substring(0, cursor);
        ClientCommandHandler.instance.autoComplete(prefix);
        String[] local = ClientCommandHandler.instance.latestAutoComplete;
        Request request = new Request(text, cursor, prefix,
                local == null ? new String[0] : local.clone());
        updateCompletions(request, null);
        tabRequest = null;
        tabOffset = 0;
        if (pendingRequest == null) {
            sendRequest(request);
        } else {
            queuedRequest = request;
        }
    }

    public void setCompletions(String[] serverCompletions) {
        Request request = pendingRequest;
        pendingRequest = null;
        if (request == null) {
            return;
        }
        boolean appliedInList = displayedRequest == request && lastCursor == textField.getCursorPosition()
                && textField.getText().equals(lastText);
        if (queuedRequest == null && !request.cancelled && (request.matches(textField) || appliedInList)) {
            boolean preserveSelection = displayedRequest == request && !completions.isEmpty();
            String previous = preserveSelection ? completions.get(selected) : null;
            boolean keepHidden = preserveSelection && hidden;
            boolean keepCycling = preserveSelection && tabCycles;
            updateCompletions(request, serverCompletions);
            hidden = keepHidden;
            tabCycles = keepCycling;
            if (previous != null) {
                cycle(Math.max(0, completions.indexOf(previous)));
            }
            if (tabRequest == request && !completions.isEmpty()) {
                cycle(tabOffset);
                applySelected();
            }
        }
        if (tabRequest == request) {
            tabRequest = null;
        }
        sendQueuedRequest();
    }

    public void clear() {
        if (pendingRequest != null) {
            pendingRequest.cancelled = true;
        }
        queuedRequest = null;
        tabRequest = null;
        tabOffset = 0;
        completions.clear();
        selected = 0;
        offset = 0;
        tabCycles = false;
        hidden = false;
        displayedRequest = null;
        clickBox = new ClickBox(0, 0, 0, 0);
    }

    private void updateCompletions(Request request, String[] serverCompletions) {
        String query = request.prefix.substring(request.start);
        Set<String> merged = new LinkedHashSet<>();
        addMatches(merged, request.local, query, request.start == 1 && request.prefix.startsWith("/"));
        addMatches(merged, serverCompletions, query, request.start == 1 && request.prefix.startsWith("/"));
        completions.clear();
        completions.addAll(merged);
        completions.sort((left, right) -> {
            int result = Boolean.compare(right.regionMatches(true, 0, query, 0, query.length()),
                    left.regionMatches(true, 0, query, 0, query.length()));
            if (result == 0) result = left.compareToIgnoreCase(right);
            return result != 0 ? result : left.compareTo(right);
        });
        displayedRequest = request;
        selected = 0;
        offset = 0;
        tabCycles = false;
        hidden = false;
        clickBox = new ClickBox(0, 0, 0, 0);
    }

    private void addMatches(Set<String> output, String[] values, String query, boolean commandRoot) {
        if (values == null) {
            return;
        }
        for (String value : values) {
            if (value == null || value.isEmpty()) {
                continue;
            }
            value = TextFormatting.getTextWithoutFormattingCodes(value);
            if (commandRoot && value.startsWith("/")) {
                value = value.substring(1);
            }
            if (value.regionMatches(true, 0, query, 0, query.length())
                    || value.startsWith("minecraft:") && value.regionMatches(true, 10, query, 0, query.length())) {
                output.add(value);
            }
        }
    }

    private void cycle(int direction) {
        selected = Math.floorMod(selected + direction, completions.size());
        if (selected < offset) {
            offset = selected;
        } else if (selected >= offset + visibleRows) {
            offset = selected - visibleRows + 1;
        }
    }

    private void applySelected() {
        String completion = completions.get(selected);
        textField.setText(displayedRequest.apply(completion));
        textField.setCursorPosition(displayedRequest.start + completion.length());
        lastText = textField.getText();
        lastCursor = textField.getCursorPosition();
        tabCycles = true;
    }

    private void sendRequest(Request request) {
        pendingRequest = request;
        minecraft.player.connection.sendPacket(new CPacketTabComplete(request.prefix, null, false));
    }

    private void sendQueuedRequest() {
        if (queuedRequest != null && minecraft.player != null
                && minecraft.player.connection != null) {
            Request next = queuedRequest;
            queuedRequest = null;
            sendRequest(next);
        }
    }

    private static int replacementStart(String text, int cursor) {
        int start = wordStart(text, cursor);
        return start == 0 && text.startsWith("/") ? 1 : start;
    }

    private static int wordStart(String text, int cursor) {
        int end = Math.min(Math.max(cursor, 0), text.length());
        Matcher matcher = WHITESPACE.matcher(text.substring(0, end));
        int start = 0;
        while (matcher.find()) {
            start = matcher.end();
        }
        return start;
    }

    private static final class Request {
        private final String text;
        private final int cursor;
        private final int start;
        private final String prefix;
        private final String[] local;
        private boolean cancelled;

        private Request(String text, int cursor, String prefix, String[] local) {
            this.text = text;
            this.cursor = cursor;
            this.start = replacementStart(text, cursor);
            this.prefix = prefix;
            this.local = local;
        }

        private boolean matches(GuiTextField field) {
            return !cancelled && cursor == field.getCursorPosition()
                    && text.equals(field.getText());
        }

        private String apply(String completion) {
            return text.substring(0, start) + completion + text.substring(cursor);
        }
    }

    private static final class ClickBox {
        private final int x;
        private final int y;
        private final int width;
        private final int height;

        private ClickBox(int x, int y, int width, int height) {
            this.x = x;
            this.y = y;
            this.width = width;
            this.height = height;
        }

        private boolean contains(int mouseX, int mouseY) {
            return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
        }
    }
}
