package keystrokesmod.clickgui.components.impl;

import keystrokesmod.clickgui.ClickGuiTheme;
import keystrokesmod.module.setting.impl.ColorSetting;
import keystrokesmod.utility.RenderUtils;
import keystrokesmod.utility.Timer;
import keystrokesmod.utility.font.RavenFontRenderer;

import java.awt.Color;

/**
 * Colour row with an inline HSV picker. The row shows a swatch on the right;
 * clicking it expands the picker inside the card, clipped while it animates.
 */
public class ColorComponent extends SettingRow {
    public static final float ROW_HEIGHT = 21.0f;

    private static final float SQUARE = 60.0f;
    private static final float HUE_WIDTH = 9.0f;
    private static final float ALPHA_WIDTH = 9.0f;
    private static final float BAR_GAP = 5.0f;
    private static final float PICKER_TOP_PAD = 4.0f;
    private static final float PICKER_HEIGHT = SQUARE + PICKER_TOP_PAD + 2.0f;
    private static final int HUE_STEPS = 20;

    public ColorSetting colorSetting;
    public boolean expanded;

    private int dragMode;
    private float cachedHue;
    private float cachedSat;
    private float cachedBri;
    private boolean hovered;

    private Timer expandTimer;
    private float progress;
    private float animationStart;
    private float animationTarget;

    public ColorComponent(ColorSetting colorSetting, ModuleComponent moduleComponent, float o) {
        super(moduleComponent, o);
        this.colorSetting = colorSetting;
    }

    public float getExpandedHeight() {
        return ROW_HEIGHT + PICKER_HEIGHT;
    }

    public float getAnimationProgress() {
        if (this.expandTimer != null) {
            if (System.currentTimeMillis() - this.expandTimer.last >= 210L) {
                this.progress = this.animationTarget;
                this.animationStart = this.animationTarget;
                this.expandTimer = null;
            } else {
                this.progress = this.expandTimer.getValueFloat(this.animationStart, this.animationTarget, 1);
            }
        }
        return this.progress;
    }

    @Override
    public void render() {
        float left = left();
        float right = right();
        float top = top();

        if (this.hovered) {
            ClickGuiTheme.roundedRect(left - 6.0f, top, width() + 12.0f, ROW_HEIGHT - 2.0f, 4.0f, ClickGuiTheme.ROW_HOVER);
        }

        RavenFontRenderer renderer = ClickGuiTheme.label();
        renderer.drawString(this.colorSetting.getName(), left, ClickGuiTheme.textY(top, ROW_HEIGHT - 2.0f, renderer),
                ClickGuiTheme.TEXT, false);

        float swatchSize = 11.0f;
        float swatchX = right - swatchSize;
        float swatchY = top + (ROW_HEIGHT - swatchSize) / 2.0f - 1.0f;
        if (this.colorSetting.hasAlpha()) {
            drawCheckerboard(swatchX, swatchY, swatchSize, swatchSize, 2.0f);
        }
        ClickGuiTheme.roundedRect(swatchX, swatchY, swatchSize, swatchSize, 2.5f, this.colorSetting.getColor());
        ClickGuiTheme.roundedOutlineBox(swatchX - 0.5f, swatchY - 0.5f, swatchSize + 1.0f, swatchSize + 1.0f, 3.0f,
                0x00000000, 0x40FFFFFF);

        float currentProgress = getAnimationProgress();
        if (currentProgress <= 0.0f) {
            return;
        }

        float contentTop = top + ROW_HEIGHT;
        float revealHeight = PICKER_HEIGHT * currentProgress;
        RenderUtils.scissorPushGui(left - 2.0f, contentTop, 110.0f, revealHeight);
        renderPicker(left, contentTop + PICKER_TOP_PAD);
        RenderUtils.scissorPop();
    }

    private void renderPicker(float left, float top) {
        float squareRight = left + SQUARE;
        float squareBottom = top + SQUARE;

        float bri = this.dragMode != 0 ? this.cachedBri : this.colorSetting.getBrightness();
        float sat = this.dragMode != 0 ? this.cachedSat : this.colorSetting.getSaturation();
        boolean isBlack = bri < 0.001f;
        boolean isGrey = sat < 0.001f;
        if (this.dragMode == 0 && !isBlack) {
            this.cachedBri = bri;
            this.cachedSat = this.colorSetting.getSaturation();
            if (!isGrey) {
                this.cachedHue = this.colorSetting.getHue();
            }
        }
        boolean useCached = this.dragMode != 0 || isBlack || isGrey;
        float hue = (useCached ? this.cachedHue : this.colorSetting.getHue()) / 360.0f;
        float effectiveSat = this.dragMode != 0 || isBlack ? this.cachedSat : sat;

        int hueRgb = Color.HSBtoRGB(hue, 1.0f, 1.0f) | 0xFF000000;
        RenderUtils.drawRect(left, top, squareRight, squareBottom, hueRgb);
        RenderUtils.drawHorizontalGradientRect(left, top, squareRight, squareBottom, 0xFFFFFFFF, 0x00FFFFFF);
        RenderUtils.drawVerticalGradientRect(left, top, squareRight, squareBottom, 0x00000000, 0xFF000000);
        RenderUtils.drawOutline(left - 1.0f, top - 1.0f, squareRight + 1.0f, squareBottom + 1.0f, 1.0f, ClickGuiTheme.INPUT_BORDER);

        float indicatorX = left + effectiveSat * SQUARE;
        float indicatorY = top + (1.0f - bri) * SQUARE;
        RenderUtils.drawRect(indicatorX - 2.0f, indicatorY, indicatorX + 3.0f, indicatorY + 1.0f, 0xFFFFFFFF);
        RenderUtils.drawRect(indicatorX, indicatorY - 2.0f, indicatorX + 1.0f, indicatorY + 3.0f, 0xFFFFFFFF);

        float hueLeft = squareRight + BAR_GAP;
        float hueRight = hueLeft + HUE_WIDTH;
        float stepHeight = SQUARE / HUE_STEPS;
        for (int i = 0; i < HUE_STEPS; i++) {
            float h1 = (float) i / HUE_STEPS;
            float h2 = (float) (i + 1) / HUE_STEPS;
            int c1 = Color.HSBtoRGB(h1, 1.0f, 1.0f) | 0xFF000000;
            int c2 = Color.HSBtoRGB(h2, 1.0f, 1.0f) | 0xFF000000;
            RenderUtils.drawVerticalGradientRect(hueLeft, top + i * stepHeight,
                    hueRight, top + (i + 1) * stepHeight, c1, c2);
        }
        RenderUtils.drawOutline(hueLeft - 1.0f, top - 1.0f, hueRight + 1.0f, squareBottom + 1.0f, 1.0f, ClickGuiTheme.INPUT_BORDER);
        float hueIndicatorY = top + Math.max(0.0f, Math.min(1.0f, hue)) * SQUARE;
        RenderUtils.drawRect(hueLeft - 1.0f, hueIndicatorY - 1.0f, hueRight + 1.0f, hueIndicatorY + 2.0f, 0xFFFFFFFF);

        if (this.colorSetting.hasAlpha()) {
            float alphaLeft = hueRight + BAR_GAP;
            float alphaRight = alphaLeft + ALPHA_WIDTH;
            drawCheckerboard(alphaLeft, top, ALPHA_WIDTH, SQUARE, 3.0f);
            int rgb = this.colorSetting.getRGB();
            RenderUtils.drawVerticalGradientRect(alphaLeft, top, alphaRight, squareBottom,
                    rgb & 0x00FFFFFF, rgb | 0xFF000000);
            RenderUtils.drawOutline(alphaLeft - 1.0f, top - 1.0f, alphaRight + 1.0f, squareBottom + 1.0f, 1.0f, ClickGuiTheme.INPUT_BORDER);
            float alphaIndicatorY = top + (this.colorSetting.getAlpha() / 255.0f) * SQUARE;
            RenderUtils.drawRect(alphaLeft - 1.0f, alphaIndicatorY - 1.0f, alphaRight + 1.0f, alphaIndicatorY + 2.0f, 0xFFFFFFFF);
        }
    }

    private void drawCheckerboard(float x, float y, float width, float height, float cell) {
        for (float px = x; px < x + width; px += cell) {
            for (float py = y; py < y + height; py += cell) {
                int index = (int) ((px - x) / cell) + (int) ((py - y) / cell);
                int color = index % 2 == 0 ? 0xFF4A4A4A : 0xFF2A2A2A;
                RenderUtils.drawRect(px, py, Math.min(px + cell, x + width), Math.min(py + cell, y + height), color);
            }
        }
    }

    @Override
    public void drawScreen(int mouseX, int mouseY) {
        this.hovered = mouseX >= left() - 6.0f && mouseX <= right() + 6.0f
                && mouseY >= top() && mouseY <= top() + ROW_HEIGHT - 2.0f;

        if (this.dragMode == 0 || getAnimationProgress() < 0.99f) {
            return;
        }

        float left = left();
        float top = top() + ROW_HEIGHT + PICKER_TOP_PAD;
        float squareRight = left + SQUARE;
        float squareBottom = top + SQUARE;
        float hueLeft = squareRight + BAR_GAP;
        float hueRight = hueLeft + HUE_WIDTH;

        if (this.dragMode == 1) {
            this.cachedSat = clamp01((mouseX - left) / SQUARE);
            this.cachedBri = clamp01(1.0f - (mouseY - top) / SQUARE);
            this.colorSetting.setFromHSB(this.cachedHue, this.cachedSat, this.cachedBri);
            markUnsaved();
        } else if (this.dragMode == 2) {
            this.cachedHue = Math.max(0.0f, Math.min(360.0f, (mouseY - top) / SQUARE * 360.0f));
            this.colorSetting.setFromHSB(this.cachedHue, this.cachedSat, this.cachedBri);
            markUnsaved();
        } else if (this.dragMode == 3 && this.colorSetting.hasAlpha()) {
            float alpha = clamp01((mouseY - top) / SQUARE);
            this.colorSetting.setAlpha((int) (alpha * 255.0f));
            markUnsaved();
        }
    }

    @Override
    public boolean onClick(int mouseX, int mouseY, int button) {
        if (!interactive()) {
            return false;
        }

        if (mouseX >= left() - 6.0f && mouseX <= right() + 6.0f
                && mouseY >= top() && mouseY <= top() + ROW_HEIGHT) {
            if (button == 0 || button == 1) {
                float current = getAnimationProgress();
                this.animationStart = current;
                this.expanded = !this.expanded;
                this.animationTarget = this.expanded ? 1.0f : 0.0f;
                this.expandTimer = new Timer(210.0f);
                this.expandTimer.start();
                moduleComponent.updateSettingPositions();
                return true;
            }
        }

        if (button != 0 || getAnimationProgress() < 0.99f) {
            return false;
        }

        float left = left();
        float top = top() + ROW_HEIGHT + PICKER_TOP_PAD;
        float squareRight = left + SQUARE;
        float squareBottom = top + SQUARE;
        float hueLeft = squareRight + BAR_GAP;
        float hueRight = hueLeft + HUE_WIDTH;

        if (mouseX >= left && mouseX <= squareRight && mouseY >= top && mouseY <= squareBottom) {
            cacheHsb();
            this.dragMode = 1;
            return true;
        }
        if (mouseX >= hueLeft - 2.0f && mouseX <= hueRight + 2.0f && mouseY >= top && mouseY <= squareBottom) {
            cacheHsb();
            this.dragMode = 2;
            return true;
        }
        if (this.colorSetting.hasAlpha()) {
            float alphaLeft = hueRight + BAR_GAP;
            float alphaRight = alphaLeft + ALPHA_WIDTH;
            if (mouseX >= alphaLeft - 2.0f && mouseX <= alphaRight + 2.0f && mouseY >= top && mouseY <= squareBottom) {
                cacheHsb();
                this.dragMode = 3;
                return true;
            }
        }
        return false;
    }

    private void cacheHsb() {
        this.cachedBri = this.colorSetting.getBrightness();
        float sat = this.colorSetting.getSaturation();
        this.cachedSat = sat;
        if (this.cachedBri >= 0.001f && sat >= 0.001f) {
            this.cachedHue = this.colorSetting.getHue();
        }
    }

    private static float clamp01(float value) {
        return Math.max(0.0f, Math.min(1.0f, value));
    }

    @Override
    public void mouseReleased(int mouseX, int mouseY, int button) {
        this.dragMode = 0;
    }

    @Override
    public void onGuiClosed() {
        this.dragMode = 0;
        this.expandTimer = null;
        this.progress = this.expanded ? 1.0f : 0.0f;
        this.animationStart = this.progress;
        this.animationTarget = this.progress;
    }

    @Override
    public float getHeightF() {
        return ROW_HEIGHT + PICKER_HEIGHT * getAnimationProgress();
    }

    @Override
    public boolean isBaseVisible() {
        return this.colorSetting.visible;
    }

    @Override
    public String getGroupName() {
        return this.colorSetting.groupSetting == null ? "" : this.colorSetting.groupSetting.getName();
    }

    public void restoreExpandedState(boolean expanded) {
        this.expanded = expanded;
        this.expandTimer = null;
        this.progress = expanded ? 1.0f : 0.0f;
        this.animationStart = this.progress;
        this.animationTarget = this.progress;
    }
}
