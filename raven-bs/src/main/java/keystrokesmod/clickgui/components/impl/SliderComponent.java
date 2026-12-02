package keystrokesmod.clickgui.components.impl;

import keystrokesmod.Raven;
import keystrokesmod.clickgui.ClickGuiTheme;
import keystrokesmod.module.ModuleManager;
import keystrokesmod.module.impl.client.Gui;
import keystrokesmod.module.setting.impl.SliderSetting;
import keystrokesmod.utility.RenderUtils;
import keystrokesmod.utility.Utils;
import keystrokesmod.utility.font.RavenFontRenderer;

/**
 * Rise-style slider: name on the left, live value on the right, a thin track
 * underneath with a small round knob. The whole row is draggable.
 */
public class SliderComponent extends SettingRow {
    public static final float ROW_HEIGHT = 21.0f;
    private static final float TRACK_Y = 16.0f;
    private static final float TRACK_HEIGHT = 2.5f;

    public SliderSetting sliderSetting;
    public boolean heldDown;
    public float xOffset;

    private boolean hovered;
    private double pendingValue;

    public SliderComponent(SliderSetting sliderSetting, ModuleComponent moduleComponent, float o) {
        super(moduleComponent, o);
        this.sliderSetting = sliderSetting;
        this.pendingValue = sliderSetting.getInput();
    }

    @Override
    public void render() {
        float left = left();
        float right = right();
        float top = top();
        float width = Math.max(1.0f, right - left);

        if (hovered || heldDown) {
            ClickGuiTheme.roundedRect(left - 6.0f, top, width + 12.0f, ROW_HEIGHT - 2.0f, 4.0f, ClickGuiTheme.ROW_HOVER);
        }

        RavenFontRenderer renderer = ClickGuiTheme.label();
        float textY = ClickGuiTheme.textY(top, 18.0f, renderer);
        renderer.drawString(this.sliderSetting.getName(), left, textY, ClickGuiTheme.TEXT, false);

        double input = getDisplayInput();
        boolean disabled = input == -1 && this.sliderSetting.canBeDisabled;
        String valueText = getValueText(input);
        int valueColor = disabled ? ClickGuiTheme.DANGER : ClickGuiTheme.ACCENT;
        float valueX = right - renderer.getStringWidth(valueText);
        renderer.drawString(valueText, valueX, textY, valueColor, false);

        float trackY = top + TRACK_Y;
        ClickGuiTheme.roundedRect(left, trackY, width, TRACK_HEIGHT, 1.25f,
                disabled ? ClickGuiTheme.TRACK : ClickGuiTheme.TRACK);
        float fraction = getFraction(input);
        float fillWidth = fraction * width;
        if (fillWidth > 0.5f) {
            ClickGuiTheme.roundedRect(left, trackY, Math.max(fillWidth, 2.0f), TRACK_HEIGHT, 1.25f,
                    disabled ? ClickGuiTheme.TEXT_DIM : ClickGuiTheme.ACCENT);
        }
        if (!disabled) {
            float knobX = left + fraction * width;
            ClickGuiTheme.roundedRect(knobX - 2.5f, trackY - 1.25f, 5.0f, 5.0f, 2.5f,
                    this.heldDown || this.hovered ? 0xFFFFFFFF : ClickGuiTheme.ACCENT);
        }
    }

    @Override
    public void drawScreen(int mouseX, int mouseY) {
        this.hovered = mouseX >= left() - 6.0f && mouseX <= right() + 6.0f
                && mouseY >= top() && mouseY <= top() + ROW_HEIGHT - 2.0f;

        if (this.hovered && !this.heldDown && interactive()) {
            drawSettingTooltip(mouseX, mouseY, this.sliderSetting.getTooltip());
        }

        if (!this.heldDown || !interactive()) {
            return;
        }

        float width = Math.max(1.0f, right() - left());
        double raw = this.sliderSetting.getMin()
                + ((mouseX - left()) / width) * (this.sliderSetting.getMax() - this.sliderSetting.getMin());
        if (this.sliderSetting.canBeDisabled && mouseX <= left() + 2.0f) {
            this.pendingValue = -1;
        } else {
            this.pendingValue = Math.max(this.sliderSetting.getMin(),
                    Math.min(this.sliderSetting.getMax(), raw));
        }

        if (!commitOnRelease()) {
            applyPending();
        } else {
            this.sliderSetting.setValueRaw(roundToInterval(this.pendingValue, 4));
        }

        if (this.sliderSetting.getInput() != this.sliderSetting.getMin()
                && ModuleManager.hud != null && ModuleManager.hud.isEnabled()
                && !ModuleManager.organizedModules.isEmpty()) {
            ModuleManager.sort();
        }
        markUnsaved();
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

        this.heldDown = true;
        this.pendingValue = this.sliderSetting.getInput();
        updateValueAt(mouseX);
        return true;
    }

    private void updateValueAt(int mouseX) {
        float width = Math.max(1.0f, right() - left());
        double raw = this.sliderSetting.getMin()
                + ((mouseX - left()) / width) * (this.sliderSetting.getMax() - this.sliderSetting.getMin());
        if (this.sliderSetting.canBeDisabled && mouseX <= left() + 2.0f) {
            this.pendingValue = -1;
        } else {
            this.pendingValue = Math.max(this.sliderSetting.getMin(),
                    Math.min(this.sliderSetting.getMax(), raw));
        }
        if (!commitOnRelease()) {
            applyPending();
        } else {
            this.sliderSetting.setValueRaw(roundToInterval(this.pendingValue, 4));
        }
        markUnsaved();
    }

    private void applyPending() {
        if (this.pendingValue == -1) {
            this.sliderSetting.setValueRaw(-1);
        } else {
            this.sliderSetting.setValue(this.pendingValue);
        }
        this.pendingValue = this.sliderSetting.getInput();
    }

    @Override
    public void mouseReleased(int mouseX, int mouseY, int button) {
        boolean wasHeld = this.heldDown;
        this.heldDown = false;
        if (button == 0 && wasHeld && commitOnRelease()) {
            applyPending();
            if (Raven.clickGui != null) {
                Raven.clickGui.requestScaleRefresh();
            }
        }
    }

    public void onSliderChange() {
        this.pendingValue = this.sliderSetting.getInput();
    }

    @Override
    public void onGuiClosed() {
        this.heldDown = false;
    }

    @Override
    public float getHeightF() {
        return ROW_HEIGHT;
    }

    @Override
    public boolean isBaseVisible() {
        return this.sliderSetting.visible;
    }

    @Override
    public String getGroupName() {
        return this.sliderSetting.groupSetting == null ? "" : this.sliderSetting.groupSetting.getName();
    }

    private boolean commitOnRelease() {
        return module.mod instanceof Gui && this.sliderSetting == Gui.guiScale;
    }

    private double getDisplayInput() {
        if (this.heldDown && commitOnRelease()) {
            return this.pendingValue;
        }
        return this.sliderSetting.getInput();
    }

    private float getFraction(double input) {
        if (input == -1 && this.sliderSetting.canBeDisabled) {
            return 0.0f;
        }
        double range = this.sliderSetting.getMax() - this.sliderSetting.getMin();
        if (range <= 0.0) {
            return 0.0f;
        }
        return (float) Math.max(0.0, Math.min(1.0, (input - this.sliderSetting.getMin()) / range));
    }

    private String getValueText(double input) {
        if (input == -1 && this.sliderSetting.canBeDisabled) {
            return "Disabled";
        }

        String suffix = this.sliderSetting.getSuffix();
        String value;
        if (this.sliderSetting.isString) {
            int index = (int) Math.round(input);
            index = Math.max(0, Math.min(index, this.sliderSetting.getOptions().length - 1));
            value = this.sliderSetting.getOptions()[index];
            suffix = "";
        } else {
            if (input != 1 && (suffix.equals(" second") || suffix.equals(" block") || suffix.equals(" tick"))
                    && module.mod.moduleCategory() != keystrokesmod.module.Module.category.scripts) {
                suffix += "s";
            }
            value = Utils.asWholeNum(input);
        }
        return value + suffix;
    }

    private static double roundToInterval(double value, int places) {
        return SliderSetting.roundToInterval(value, places);
    }

}
