package keystrokesmod.clickgui.components.impl;

import keystrokesmod.Raven;
import keystrokesmod.clickgui.ClickGuiTheme;
import keystrokesmod.module.Module;
import keystrokesmod.module.setting.impl.ButtonSetting;
import keystrokesmod.utility.font.RavenFontRenderer;

/**
 * A setting row with a Rise-style toggle on the right, or a full-width action
 * pill for method buttons such as "Reset" and "Save profile".
 */
public class ButtonComponent extends SettingRow {
    public static final float ROW_HEIGHT = 21.0f;

    public ButtonSetting buttonSetting;
    private final Module mod;
    private boolean hovered;

    public ButtonComponent(Module mod, ButtonSetting buttonSetting, ModuleComponent moduleComponent, float o) {
        super(moduleComponent, o);
        this.mod = mod;
        this.buttonSetting = buttonSetting;
    }

    @Override
    public void render() {
        float left = left();
        float right = right();
        float top = top();
        RavenFontRenderer renderer = ClickGuiTheme.label();
        float textY = ClickGuiTheme.textY(top, 18.0f, renderer);

        if (this.buttonSetting.isMethodButton) {
            ClickGuiTheme.roundedOutlineBox(left - 2.0f, top + 1.0f, width() + 4.0f, 18.0f, 4.0f,
                    this.hovered ? ClickGuiTheme.CARD_HOVER : ClickGuiTheme.INPUT,
                    this.hovered ? ClickGuiTheme.ACCENT_SOFT : ClickGuiTheme.INPUT_BORDER);
            String label = this.buttonSetting.getName();
            float x = left + (width() - renderer.getStringWidth(label)) / 2.0f - 2.0f;
            renderer.drawString(label, x, textY, this.hovered ? ClickGuiTheme.ACCENT : ClickGuiTheme.TEXT, false);
            return;
        }

        if (this.hovered) {
            ClickGuiTheme.roundedRect(left - 6.0f, top, width() + 12.0f, ROW_HEIGHT - 2.0f, 4.0f, ClickGuiTheme.ROW_HOVER);
        }
        renderer.drawString(this.buttonSetting.getName(), left, textY, ClickGuiTheme.TEXT, false);

        float toggleWidth = 14.0f;
        float toggleHeight = 8.0f;
        float toggleX = right - toggleWidth;
        float toggleY = top + (ROW_HEIGHT - toggleHeight) / 2.0f - 1.0f;
        boolean enabled = this.buttonSetting.isToggled();
        ClickGuiTheme.roundedRect(toggleX, toggleY, toggleWidth, toggleHeight, toggleHeight / 2.0f,
                enabled ? ClickGuiTheme.ACCENT : ClickGuiTheme.TRACK);
        float knobSize = 5.0f;
        float knobX = enabled ? toggleX + toggleWidth - knobSize - 1.5f : toggleX + 1.5f;
        ClickGuiTheme.roundedRect(knobX, toggleY + 1.5f, knobSize, knobSize, knobSize / 2.0f,
                enabled ? 0xFFFFFFFF : ClickGuiTheme.TEXT_DIM);
    }

    @Override
    public void drawScreen(int mouseX, int mouseY) {
        this.hovered = mouseX >= left() - 6.0f && mouseX <= right() + 6.0f
                && mouseY >= top() && mouseY <= top() + ROW_HEIGHT - 2.0f;

        if (this.hovered && interactive()) {
            drawSettingTooltip(mouseX, mouseY, this.buttonSetting.getTooltip());
        }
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

        if (this.buttonSetting.isMethodButton) {
            this.buttonSetting.runMethod();
            return true;
        }

        this.buttonSetting.toggle();
        if (this.mod != null) {
            this.mod.guiButtonToggled(this.buttonSetting);
            if (Raven.currentProfile != null && !this.mod.ignoreOnSave) {
                Raven.currentProfile.getModule().saved = false;
            }
        }
        return true;
    }

    @Override
    public float getHeightF() {
        return ROW_HEIGHT;
    }

    @Override
    public boolean isBaseVisible() {
        return this.buttonSetting.visible;
    }

    @Override
    public String getGroupName() {
        return this.buttonSetting.group == null ? "" : this.buttonSetting.group.getName();
    }
}
