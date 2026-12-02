package keystrokesmod.clickgui.components.impl;

import keystrokesmod.clickgui.ClickGuiTheme;
import keystrokesmod.module.impl.client.Gui;
import keystrokesmod.utility.RenderUtils;
import keystrokesmod.utility.font.RavenFontRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiTextField;
import org.lwjgl.opengl.GL11;

/**
 * Styled text field used by every input in the click GUI. Can draw without its
 * own chrome so the sidebar search row can share the same editing behaviour.
 */
public class ClickGuiTextField {
    private static final float DEFAULT_TEXT_SCALE = 1.0f;

    private static int nextId;

    private final GuiTextField textField;
    private final String placeholder;
    private final float textScale;
    private final boolean chrome;

    private long lastCursorTick;
    private boolean cursorVisible;
    private int viewOffset;

    public ClickGuiTextField(String placeholder, int maxLength) {
        this(placeholder, maxLength, DEFAULT_TEXT_SCALE, true);
    }

    public ClickGuiTextField(String placeholder, int maxLength, float textScale) {
        this(placeholder, maxLength, textScale, true);
    }

    public ClickGuiTextField(String placeholder, int maxLength, float textScale, boolean chrome) {
        this.placeholder = placeholder == null ? "" : placeholder;
        this.textScale = textScale;
        this.chrome = chrome;
        this.textField = new GuiTextField(nextId++, Minecraft.getMinecraft().fontRendererObj, 0, 0, 100, 20);
        this.textField.setMaxStringLength(maxLength);
        this.textField.setEnableBackgroundDrawing(false);
        this.textField.setCanLoseFocus(true);
    }

    public void render(float left, float top, float right, float bottom) {
        float textLeft = left + 4.0f;
        float width = Math.max(0.0f, right - left - 8.0f);
        float backgroundBottom = bottom - 1.0f;
        float height = Math.max(0.0f, backgroundBottom - top);
        RavenFontRenderer renderer = Gui.getClickGuiSettingFontRenderer();

        String fullText = this.textField.getText();
        int cursorPosition = this.textField.getCursorPosition();
        int selectionEnd = this.textField.getSelectionEnd();
        int lineScrollOffset;
        if (isFocused()) {
            lineScrollOffset = updateViewOffset(fullText, cursorPosition, width, renderer);
        } else {
            this.viewOffset = 0;
            lineScrollOffset = 0;
        }
        String visibleText = getVisibleText(fullText, lineScrollOffset, width, renderer);
        int visibleStart = lineScrollOffset;
        int visibleEnd = visibleStart + visibleText.length();
        float textY = centeredScaledTextY(top, height, renderer);
        int textColor = ClickGuiTheme.TEXT;

        if (this.chrome) {
            ClickGuiTheme.roundedOutlineBox(left, top, right - left, backgroundBottom - top, 4.0f,
                    isFocused() ? ClickGuiTheme.INPUT_FOCUSED : ClickGuiTheme.INPUT,
                    isFocused() ? ClickGuiTheme.ACCENT : ClickGuiTheme.INPUT_BORDER);
        }

        if (!visibleText.isEmpty()) {
            drawSelection(textLeft, top, backgroundBottom, renderer, visibleText, cursorPosition, selectionEnd,
                    visibleStart, visibleEnd);
            drawScaledText(visibleText, textLeft, textY, textColor, renderer);
        } else if (!this.textField.isFocused() && !this.placeholder.isEmpty()) {
            drawScaledText(this.placeholder, textLeft, textY, ClickGuiTheme.TEXT_MUTED, renderer);
        }

        if (this.textField.isFocused() && this.cursorVisible) {
            drawCursor(textLeft, top, backgroundBottom, renderer, visibleText, cursorPosition, visibleStart, visibleEnd);
        }
    }

    public void tickCursor() {
        if (System.currentTimeMillis() - this.lastCursorTick >= 500L) {
            this.lastCursorTick = System.currentTimeMillis();
            this.cursorVisible = !this.cursorVisible;
        }
        this.textField.updateCursorCounter();
    }

    public boolean contains(int mouseX, int mouseY, float left, float top, float right, float bottom) {
        return mouseX >= left && mouseX <= right && mouseY >= top && mouseY <= bottom;
    }

    /** Maps a click in the rendered box to a caret index, like the native text box. */
    public void placeCaretAt(int mouseX, float left, float right) {
        RavenFontRenderer renderer = Gui.getClickGuiSettingFontRenderer();
        String fullText = this.textField.getText();
        float width = Math.max(0.0f, right - left - 8.0f);
        float maxScaledWidth = Math.max(1.0f, width / this.textScale);
        int start = this.viewOffset;

        if (start > 0 && renderer.getStringWidth(fullText) <= maxScaledWidth) {
            start = 0;
        }
        start = Math.max(0, Math.min(start, fullText.length()));
        String visibleText = getVisibleText(fullText, start, width, renderer);
        float localX = mouseX - (left + 4.0f);
        int index = 0;
        while (index < visibleText.length()
                && renderer.getStringWidth(visibleText.substring(0, index + 1)) * this.textScale <= localX) {
            index++;
        }

        int caret = Math.min(fullText.length(), start + index);
        this.textField.setCursorPosition(caret);
    }

    public boolean textboxKeyTyped(char typedChar, int keyCode) {
        return this.textField.textboxKeyTyped(typedChar, keyCode);
    }

    public String getText() {
        return this.textField.getText();
    }

    public void setText(String text) {
        this.textField.setText(text == null ? "" : text);
        this.viewOffset = 0;
    }

    /**
     * Keeps the caret inside the visible slice of the field. The native field's
     * own scroll offset is never updated because its text box is not drawn, so
     * the wrapper owns horizontal scrolling here.
     */
    private int updateViewOffset(String text, int cursor, float width, RavenFontRenderer renderer) {
        float maxScaledWidth = Math.max(1.0f, width / this.textScale);
        if (text.isEmpty() || renderer.getStringWidth(text) <= maxScaledWidth) {
            this.viewOffset = 0;
            return 0;
        }

        int start = Math.max(0, Math.min(this.viewOffset, text.length()));
        if (cursor < start) {
            start = cursor;
        }
        while (start < cursor && renderer.getStringWidth(text.substring(start, cursor)) > maxScaledWidth) {
            start++;
        }
        this.viewOffset = start;
        return start;
    }

    public boolean isFocused() {
        return this.textField.isFocused();
    }

    public void setFocused(boolean focused) {
        this.textField.setFocused(focused);
        if (focused) {
            this.cursorVisible = true;
            this.lastCursorTick = System.currentTimeMillis();
        } else {
            this.viewOffset = 0;
        }
    }

    private String getVisibleText(String text, int startIndex, float width, RavenFontRenderer renderer) {
        if (text == null || text.isEmpty() || width <= 0.0f) {
            return "";
        }

        float maxScaledWidth = width / this.textScale;
        String remaining = text.substring(startIndex);
        StringBuilder visible = new StringBuilder();
        for (int i = 0; i < remaining.length(); i++) {
            char character = remaining.charAt(i);
            String candidate = visible.toString() + character;
            if (renderer.getStringWidth(candidate) > maxScaledWidth) {
                break;
            }
            visible.append(character);
        }
        return visible.toString();
    }

    private void drawSelection(float textLeft, float top, float bottom, RavenFontRenderer renderer,
                               String visibleText, int cursorPosition, int selectionEnd,
                               int visibleStart, int visibleEnd) {
        int selectionStart = Math.min(cursorPosition, selectionEnd);
        int selectionStop = Math.max(cursorPosition, selectionEnd);
        if (selectionStart == selectionStop || selectionStop <= visibleStart || selectionStart >= visibleEnd) {
            return;
        }

        int localStart = Math.max(0, selectionStart - visibleStart);
        int localEnd = Math.min(visibleText.length(), selectionStop - visibleStart);
        float selectionLeft = textLeft + renderer.getStringWidth(visibleText.substring(0, localStart)) * this.textScale;
        float selectionRight = textLeft + renderer.getStringWidth(visibleText.substring(0, localEnd)) * this.textScale;
        if (selectionRight > selectionLeft) {
            RenderUtils.drawRect(selectionLeft, top + 1.0f, selectionRight, bottom - 1.0f, ClickGuiTheme.SELECTION);
        }
    }

    private void drawCursor(float textLeft, float top, float bottom, RavenFontRenderer renderer,
                            String visibleText, int cursorPosition, int visibleStart, int visibleEnd) {
        float cursorX;
        if (cursorPosition <= visibleStart) {
            cursorX = textLeft;
        } else if (cursorPosition >= visibleEnd) {
            cursorX = textLeft + renderer.getStringWidth(visibleText) * this.textScale;
        } else {
            cursorX = textLeft + renderer.getStringWidth(visibleText.substring(0, cursorPosition - visibleStart)) * this.textScale;
        }
        RenderUtils.drawRect(cursorX, top + 2.0f, cursorX + 1.0f, bottom - 2.0f, ClickGuiTheme.ACCENT);
    }

    private float centeredScaledTextY(float top, float height, RavenFontRenderer renderer) {
        float textBoxHeight = Math.max(1.0f, (renderer.getTextBottomOffset() - renderer.getTextTopOffset()) * this.textScale);
        return top + (height - textBoxHeight) / 2.0f - renderer.getTextTopOffset() * this.textScale;
    }

    private void drawScaledText(String text, float x, float y, int color, RavenFontRenderer renderer) {
        GL11.glPushMatrix();
        GL11.glScaled(this.textScale, this.textScale, this.textScale);
        renderer.drawString(text, x / this.textScale, y / this.textScale, color, false);
        GL11.glPopMatrix();
    }

}
