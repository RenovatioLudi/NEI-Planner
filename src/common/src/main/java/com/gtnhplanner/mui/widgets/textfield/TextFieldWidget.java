package com.gtnhplanner.mui.widgets.textfield;

import com.gtnhplanner.compat.gl.Keyboard;
import com.gtnhplanner.compat.mc.ChatAllowedCharacters;
import com.gtnhplanner.compat.mc.FontRenderer;
import com.gtnhplanner.compat.mc.Gui;
import com.gtnhplanner.compat.mc.GuiScreen;
import com.gtnhplanner.compat.mc.Minecraft;
import com.gtnhplanner.mui.api.widget.IFocusedWidget;
import com.gtnhplanner.mui.api.widget.Interactable;
import com.gtnhplanner.mui.drawable.Stencil;
import com.gtnhplanner.mui.screen.viewport.ModularGuiContext;
import com.gtnhplanner.mui.theme.WidgetThemeEntry;
import com.gtnhplanner.mui.value.StringValue;
import com.gtnhplanner.mui.widget.Widget;

/**
 * A one-line text field in ModularUI's default look: black with a grey edge, white text, a grey hint. Enter, Esc and a
 * click elsewhere all keep what was typed, as ModularUI's default settings had it.
 */
public class TextFieldWidget extends Widget<TextFieldWidget> implements Interactable, IFocusedWidget {

    private static final int BACK = 0xFF000000, EDGE = 0xFF808080, HINT = 0xFF5F5F5F, MARKED = 0xFF2F72A8;
    private static final int PADDING = 4;
    /** ModularUI's most time between the clicks of a double or triple click. */
    private static final int DOUBLE_CLICK = 300;

    protected final Handler handler = new Handler();
    private StringValue value;
    private String hint;
    private int maxLength = 32767;
    private int textColor = 0xFFFFFFFF;
    private int scroll;
    private long focusedAt;
    private long clickedAt;
    private int clicks;
    /** A press has just put the cursor somewhere, so taking focus from it must not move it. */
    private boolean pressed;

    public TextFieldWidget() {
        width(56).height(18);
    }

    public TextFieldWidget value(final StringValue value) {
        this.value = value;
        handler.set(value.getStringValue());
        return this;
    }

    public TextFieldWidget hintText(final String hint) {
        this.hint = hint;
        return this;
    }

    public TextFieldWidget setTextColor(final int color) {
        this.textColor = color;
        return this;
    }

    public TextFieldWidget setMaxLength(final int length) {
        this.maxLength = length;
        return this;
    }

    public String getText() {
        return handler.text.toString();
    }

    public TextFieldWidget setText(final String text) {
        handler.set(text);
        return this;
    }

    @Override
    public void onUpdate() {
        super.onUpdate();
        if (!isFocused() && value != null) {
            final String v = value.getStringValue();
            if (!handler.text.toString()
                .equals(v)) handler.set(v);
        }
    }

    private void commit() {
        if (value != null) value.setStringValue(getText());
    }

    @Override
    public void onFocus(final ModularGuiContext context) {
        focusedAt = System.currentTimeMillis();
        if (!pressed) handler.cursor = handler.mark = handler.text.length();
        pressed = false;
    }

    @Override
    public void onRemoveFocus(final ModularGuiContext context) {
        commit();
        pressed = false;
        handler.cursor = handler.mark = 0;
        scroll = 0;
    }

    private static FontRenderer font() {
        return Minecraft.getMinecraft().fontRenderer;
    }

    @Override
    public void draw(final ModularGuiContext context, final WidgetThemeEntry<?> widgetTheme) {
        final int w = getArea().width, h = getArea().height;
        Gui.drawRect(0, 0, w, h, EDGE);
        Gui.drawRect(1, 1, w - 1, h - 1, BACK);
        final String text = getText();
        final int y = (h - 8) / 2;
        final boolean focused = isFocused();
        final int room = w - 2 * PADDING;
        final int cursorX = font().getStringWidth(text.substring(0, Math.min(handler.cursor, text.length())));
        if (!focused) scroll = 0;
        else if (cursorX - scroll > room) scroll = cursorX - room;
        else if (cursorX < scroll) scroll = cursorX;
        Stencil.apply(1, 1, w - 2, h - 2, context);
        final int x = PADDING - scroll;
        if (focused && handler.cursor != handler.mark) {
            final int a = font().getStringWidth(text.substring(0, Math.min(handler.cursor, handler.mark)));
            final int b = font().getStringWidth(text.substring(0, Math.max(handler.cursor, handler.mark)));
            Gui.drawRect(x + a, y - 1, x + b, y + 9, MARKED);
        }
        if (text.isEmpty() && hint != null) font().drawString(hint, x, y, HINT, false);
        else font().drawString(text, x, y, textColor, false);
        if (focused && (System.currentTimeMillis() - focusedAt) / 500 % 2 == 0)
            Gui.drawRect(x + cursorX, y - 1, x + cursorX + 1, y + 9, textColor);
        Stencil.remove();
    }

    @Override
    public Result onMousePressed(final int mouseButton) {
        if (!isHovering()) return Result.IGNORE;
        if (mouseButton == 1) {
            handler.set("");
        } else {
            pressed = !isFocused();
            final long now = System.currentTimeMillis();
            clicks = clicks < 3 && now - clickedAt < DOUBLE_CLICK ? clicks + 1 : 1;
            clickedAt = now;
            // A double click marks the line and a triple click the text, which in one line are the same.
            if (clicks > 1) handler.markAll();
            else {
                handler.cursor = under(getContext().getMouseX());
                if (!GuiScreen.isShiftKeyDown()) handler.mark = handler.cursor;
            }
        }
        return Result.SUCCESS;
    }

    @Override
    public void onMouseDrag(final int mouseButton, final long sinceClick) {
        if (isFocused() && mouseButton != 1) handler.cursor = under(getContext().getMouseX());
    }

    /** The place in the text under the mouse. */
    private int under(final int mouseX) {
        final int x = mouseX - PADDING + scroll;
        final String text = getText();
        int at = 0;
        while (at < text.length()
            && font().getStringWidth(text.substring(0, at)) + font().getStringWidth(text.substring(at, at + 1)) / 2 < x)
            at++;
        return at;
    }

    @Override
    public Result onKeyPressed(final char typedChar, final int keyCode) {
        if (!isFocused()) return Result.IGNORE;
        if (keyCode == Keyboard.KEY_RETURN || keyCode == Keyboard.KEY_NUMPADENTER) {
            getContext().removeFocus();
            return Result.SUCCESS;
        }
        if (keyCode == Keyboard.KEY_ESCAPE) {
            getContext().removeFocus();
            return Result.SUCCESS;
        }
        handler.key(typedChar, keyCode, maxLength);
        return Result.SUCCESS;
    }

    /** The text, the cursor and the other end of the selection. */
    public static final class Handler {

        private final StringBuilder text = new StringBuilder();
        private int cursor, mark;

        void set(final String s) {
            text.setLength(0);
            text.append(s == null ? "" : s);
            cursor = mark = text.length();
        }

        public void markAll() {
            mark = 0;
            cursor = text.length();
        }

        private void insert(final String s, final int maxLength) {
            delete();
            final int room = maxLength - text.length();
            final String in = s.length() > room ? s.substring(0, Math.max(0, room)) : s;
            text.insert(cursor, in);
            cursor += in.length();
            mark = cursor;
        }

        private boolean delete() {
            if (cursor == mark) return false;
            final int a = Math.min(cursor, mark), b = Math.max(cursor, mark);
            text.delete(a, b);
            cursor = mark = a;
            return true;
        }

        private void move(final int to) {
            cursor = Math.max(0, Math.min(text.length(), to));
            if (!GuiScreen.isShiftKeyDown()) mark = cursor;
        }

        private int word(final int step) {
            int i = cursor;
            while (step < 0 ? i > 0 && text.charAt(i - 1) == ' ' : i < text.length() && text.charAt(i) == ' ') i += step;
            while (step < 0 ? i > 0 && text.charAt(i - 1) != ' ' : i < text.length() && text.charAt(i) != ' ') i += step;
            return i;
        }

        void key(final char typedChar, final int keyCode, final int maxLength) {
            if (Interactable.isKeyComboCtrlA(keyCode)) {
                markAll();
            } else if (Interactable.isKeyComboCtrlC(keyCode) || Interactable.isKeyComboCtrlX(keyCode)) {
                if (cursor != mark) {
                    GuiScreen.setClipboardString(text.substring(Math.min(cursor, mark), Math.max(cursor, mark)));
                    if (keyCode == Keyboard.KEY_X) delete();
                }
            } else if (Interactable.isKeyComboCtrlV(keyCode)) {
                insert(ChatAllowedCharacters.filerAllowedCharacters(GuiScreen.getClipboardString()), maxLength);
            } else if (keyCode == Keyboard.KEY_BACK) {
                if (!delete() && cursor > 0) {
                    final int from = GuiScreen.isCtrlKeyDown() ? word(-1) : cursor - 1;
                    text.delete(from, cursor);
                    cursor = mark = from;
                }
            } else if (keyCode == Keyboard.KEY_DELETE) {
                if (!delete() && cursor < text.length()) {
                    text.delete(cursor, GuiScreen.isCtrlKeyDown() ? word(1) : cursor + 1);
                }
            } else if (keyCode == Keyboard.KEY_LEFT) {
                move(GuiScreen.isCtrlKeyDown() ? word(-1) : cursor - 1);
            } else if (keyCode == Keyboard.KEY_RIGHT) {
                move(GuiScreen.isCtrlKeyDown() ? word(1) : cursor + 1);
            } else if (keyCode == Keyboard.KEY_HOME) {
                move(0);
            } else if (keyCode == Keyboard.KEY_END) {
                move(text.length());
            } else if (ChatAllowedCharacters.isAllowedCharacter(typedChar)) {
                insert(String.valueOf(typedChar), maxLength);
            }
        }
    }
}
