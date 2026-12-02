package keystrokesmod.clickgui.components.impl;

import keystrokesmod.clickgui.ClickGuiTheme;
import keystrokesmod.module.setting.impl.RangeSetting;
import keystrokesmod.utility.Utils;
import keystrokesmod.utility.font.RavenFontRenderer;

/**
 * Two-ended slider for a {@link RangeSetting}. Both endpoints are independently
 * draggable, the lower handle cannot pass the upper handle, and both values are
 * shown together on the right side of the row.
 */
public class RangeSliderComponent extends SettingRow {
    public static final float ROW_HEIGHT = 33.0f;

    private static final float TRACK_Y = 23.0f;
    private static final float TRACK_HEIGHT = 2.5f;
    private static final float HANDLE_SIZE = 6.0f;
    private static final int LOWER_HANDLE = 0;
    private static final int UPPER_HANDLE = 1;

    public RangeSetting rangeSetting;

    private boolean heldDown;
    private int activeHandle = -1;
    private boolean hovered;

    public RangeSliderComponent(RangeSetting rangeSetting, ModuleComponent moduleComponent, float o) {
        super(moduleComponent, o);
        this.rangeSetting = rangeSetting;
    }

    @Override
    public void render() {
        float left = left();
        float right = right();
        float top = top();
        float width = Math.max(1.0f, right - left);

        if (hovered || heldDown) {
            ClickGuiTheme.roundedRect(left - 6.0f, top, width + 12.0f, ROW_HEIGHT - 2.0f,
                    4.0f, ClickGuiTheme.ROW_HOVER);
        }

        RavenFontRenderer renderer = ClickGuiTheme.label();
        float textY = ClickGuiTheme.textY(top, 15.0f, renderer);
        String valueText = fullValueText();
        if (renderer.getStringWidth(valueText) > width - 8.0f) {
            valueText = compactValueText();
        }
        if (renderer.getStringWidth(valueText) > width - 8.0f) {
            valueText = numericValueText();
        }

        float valueWidth = renderer.getStringWidth(valueText);
        if (valueWidth > width - 1.0f) {
            ClickGuiTheme.drawTrimmed(renderer, valueText, left, textY,
                    ClickGuiTheme.ACCENT, width);
            return;
        }

        float valueX = right - valueWidth;
        float labelWidth = width - valueWidth - 8.0f;
        if (labelWidth > 2.0f) {
            ClickGuiTheme.drawTrimmed(renderer, rangeSetting.getName(), left, textY,
                    ClickGuiTheme.TEXT, labelWidth);
        }
        renderer.drawString(valueText, valueX, textY, ClickGuiTheme.ACCENT, false);

        float trackY = top + TRACK_Y;
        ClickGuiTheme.roundedRect(left, trackY, width, TRACK_HEIGHT, 1.25f, ClickGuiTheme.TRACK);

        float lowerX = valueToX(rangeSetting.getLower(), left, width);
        float upperX = valueToX(rangeSetting.getUpper(), left, width);
        if (upperX > lowerX) {
            ClickGuiTheme.roundedRect(lowerX, trackY, upperX - lowerX, TRACK_HEIGHT, 1.25f,
                    ClickGuiTheme.ACCENT);
        }

        boolean overlapping = Math.abs(upperX - lowerX) < HANDLE_SIZE - 1.0f;
        float lowerDrawX = overlapping ? lowerX - HANDLE_SIZE / 2.0f : lowerX;
        float upperDrawX = overlapping ? upperX + HANDLE_SIZE / 2.0f : upperX;
        drawHandle(lowerDrawX, trackY, activeHandle == LOWER_HANDLE && heldDown);
        drawHandle(upperDrawX, trackY, activeHandle == UPPER_HANDLE && heldDown);
    }

    private void drawHandle(float centerX, float trackY, boolean active) {
        float handleY = trackY + TRACK_HEIGHT / 2.0f - HANDLE_SIZE / 2.0f;
        int color = active ? 0xFFFFFFFF : ClickGuiTheme.ACCENT;
        ClickGuiTheme.roundedRect(centerX - HANDLE_SIZE / 2.0f, handleY, HANDLE_SIZE, HANDLE_SIZE,
                HANDLE_SIZE / 2.0f, color);
    }

    @Override
    public void drawScreen(int mouseX, int mouseY) {
        this.hovered = mouseX >= left() - 6.0f && mouseX <= right() + 6.0f
                && mouseY >= top() && mouseY <= top() + ROW_HEIGHT - 2.0f;

        if (!this.heldDown || !interactive()) {
            return;
        }
        updateFromMouse(mouseX);
    }

    @Override
    public boolean onClick(int mouseX, int mouseY, int button) {
        if (!interactive() || button != 0) {
            return false;
        }
        if (mouseX < left() - 6.0f || mouseX > right() + 6.0f
                || mouseY < top() || mouseY > top() + ROW_HEIGHT) {
            return false;
        }

        float lowerX = valueToX(rangeSetting.getLower(), left(), width());
        float upperX = valueToX(rangeSetting.getUpper(), left(), width());
        if (Math.abs(lowerX - upperX) < 0.5f) {
            this.activeHandle = mouseX < upperX ? LOWER_HANDLE : UPPER_HANDLE;
        }
        else {
            this.activeHandle = Math.abs(mouseX - lowerX) <= Math.abs(mouseX - upperX)
                    ? LOWER_HANDLE : UPPER_HANDLE;
        }

        this.heldDown = true;
        updateFromMouse(mouseX);
        return true;
    }

    private void updateFromMouse(int mouseX) {
        float width = Math.max(1.0f, right() - left());
        double raw = rangeSetting.getMin()
                + ((mouseX - left()) / width) * (rangeSetting.getMax() - rangeSetting.getMin());
        if (this.activeHandle == LOWER_HANDLE) {
            rangeSetting.setLower(raw);
        }
        else if (this.activeHandle == UPPER_HANDLE) {
            rangeSetting.setUpper(raw);
        }
        markUnsaved();
    }

    private float valueToX(double value, float left, float width) {
        double range = rangeSetting.getMax() - rangeSetting.getMin();
        if (range <= 0.0D) {
            return left;
        }
        double fraction = (value - rangeSetting.getMin()) / range;
        fraction = Math.max(0.0D, Math.min(1.0D, fraction));
        return left + (float) fraction * width;
    }

    private String fullValueText() {
        return rangeSetting.getLowerLabel() + " " + formatValue(rangeSetting.getLower())
                + " - " + rangeSetting.getUpperLabel() + " "
                + formatValue(rangeSetting.getUpper()) + rangeSetting.getSuffix();
    }

    private String compactValueText() {
        return formatValue(rangeSetting.getLower()) + " - "
                + formatValue(rangeSetting.getUpper()) + rangeSetting.getSuffix();
    }

    private String numericValueText() {
        return formatValue(rangeSetting.getLower()) + " - " + formatValue(rangeSetting.getUpper());
    }

    private static String formatValue(double value) {
        return Utils.asWholeNum(Utils.round(value, 1));
    }

    @Override
    public void mouseReleased(int mouseX, int mouseY, int button) {
        this.heldDown = false;
        this.activeHandle = -1;
    }

    @Override
    public void onGuiClosed() {
        this.heldDown = false;
        this.activeHandle = -1;
    }

    @Override
    public float getHeightF() {
        return ROW_HEIGHT;
    }

    @Override
    public boolean isBaseVisible() {
        return this.rangeSetting.visible;
    }
}
