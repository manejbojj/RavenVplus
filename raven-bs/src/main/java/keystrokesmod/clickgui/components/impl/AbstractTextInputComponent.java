package keystrokesmod.clickgui.components.impl;

import keystrokesmod.clickgui.ClickGuiTheme;
import keystrokesmod.clickgui.components.FocusableTextComponent;
import keystrokesmod.utility.font.RavenFontRenderer;
import org.lwjgl.opengl.GL11;

/**
 * Base for text-entry settings. Each control is a label row followed by its
 * input box, drawn at full GUI scale with the new card metrics.
 */
public abstract class AbstractTextInputComponent extends SettingRow implements FocusableTextComponent {
    protected static final float ROW_HEIGHT = 20.0f;
    protected static final float TEXT_SCALE = 1.0f;
    protected static final int DEFAULT_TEXT_MAX_LENGTH = 128;

    public float xOffset;

    private final ClickGuiTextField textField;

    protected static final class Layout {
        float cx;
        float cy;
        float cw;
        float left;
        float right;
        float searchTop;
        float contentTop;
    }

    protected AbstractTextInputComponent(ModuleComponent moduleComponent, float o, String placeholder, int maxLength) {
        super(moduleComponent, o);
        this.textField = new ClickGuiTextField(placeholder, maxLength, TEXT_SCALE, true);
    }

    protected final ClickGuiTextField getTextField() {
        return this.textField;
    }

    protected final Layout layout(boolean useModuleY) {
        Layout layout = new Layout();
        layout.cx = module.categoryComponent.getX();
        layout.cy = module.categoryComponent.getModuleY();
        layout.cw = module.categoryComponent.getWidth();
        layout.left = left();
        layout.right = right();
        layout.searchTop = top() + ROW_HEIGHT;
        layout.contentTop = top() + ROW_HEIGHT * 2.0f + 2.0f;
        return layout;
    }

    protected final void renderTextInput(String label) {
        Layout layout = layout(false);
        renderLabel(layout, label);
        renderTextField(layout);
    }

    protected final void renderLabel(Layout layout, String label) {
        RavenFontRenderer renderer = ClickGuiTheme.label();
        renderer.drawString(label, layout.left, ClickGuiTheme.textY(top(), ROW_HEIGHT - 2.0f, renderer),
                ClickGuiTheme.TEXT, false);
    }

    protected final void renderTextField(Layout layout) {
        this.textField.render(layout.left, layout.searchTop, layout.right, layout.searchTop + ROW_HEIGHT - 2.0f);
    }

    protected final boolean isTextFieldClicked(int mouseX, int mouseY, Layout layout) {
        float boxTop = layout.searchTop;
        float boxBottom = layout.searchTop + ROW_HEIGHT - 2.0f;
        return this.textField.contains(mouseX, mouseY, layout.left, boxTop, layout.right, boxBottom);
    }

    protected final float getTextFieldTop(Layout layout) {
        return layout.searchTop;
    }

    protected final float getTextFieldBottom(Layout layout) {
        return layout.searchTop + ROW_HEIGHT - 2.0f;
    }

    protected final void setTextFieldFocused(boolean focused) {
        this.textField.setFocused(focused);
    }

    protected final boolean isTextFieldFocused() {
        return this.textField.isFocused();
    }

    @Override
    public void drawScreen(int mouseX, int mouseY) {
        this.textField.tickCursor();
    }

    @Override
    public float getHeightF() {
        return ROW_HEIGHT * 2.0f + 2.0f;
    }

    @Override
    public boolean isTextInputFocused() {
        return isTextFieldFocused();
    }

    @Override
    public boolean containsClick(int mouseX, int mouseY) {
        return isTextFieldClicked(mouseX, mouseY, layout(true));
    }

    @Override
    public void unfocusTextInput() {
        setTextFieldFocused(false);
    }

    @Override
    public void onGuiClosed() {
        setTextFieldFocused(false);
    }

    public void setXOffset(float xOffset) {
        this.xOffset = xOffset;
    }

    public abstract String getGroupName();

    protected static float centeredScaledTextY(float top, float height) {
        return centeredScaledTextY(top, height, TEXT_SCALE);
    }

    protected static float centeredScaledTextY(float top, float height, float scale) {
        RavenFontRenderer renderer = ClickGuiTheme.label();
        float textBoxHeight = Math.max(1.0f, (renderer.getTextBottomOffset() - renderer.getTextTopOffset()) * scale);
        return top + (height - textBoxHeight) / 2.0f - renderer.getTextTopOffset() * scale;
    }

    protected static void drawScaledText(String text, float x, float y, int color) {
        drawScaledText(text, x, y, color, TEXT_SCALE);
    }

    protected static void drawScaledText(String text, float x, float y, int color, float scale) {
        RavenFontRenderer renderer = ClickGuiTheme.label();
        GL11.glPushMatrix();
        GL11.glScaled(scale, scale, scale);
        renderer.drawString(text, x / scale, y / scale, color, false);
        GL11.glPopMatrix();
    }
}
