package keystrokesmod.clickgui.components.impl;

import keystrokesmod.Raven;
import keystrokesmod.clickgui.ClickGuiTheme;
import keystrokesmod.module.Module;
import keystrokesmod.module.impl.client.Gui;
import keystrokesmod.module.setting.impl.KeySetting;
import keystrokesmod.utility.RenderUtils;
import keystrokesmod.utility.font.RavenFontRenderer;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.input.Keyboard;

/**
 * Keybind row: "Bind" plus a small key chip. The row added automatically for
 * module binds also exposes the hide-module eye toggle.
 */
public class BindComponent extends SettingRow {
    public static final float ROW_HEIGHT = 21.0f;
    private static final String EYE_ICON_PATH = "/assets/keystrokesmod/textures/gui/eye.png";
    private static final String EYE_OFF_ICON_PATH = "/assets/keystrokesmod/textures/gui/eye_off.png";

    public boolean isBinding;
    public KeySetting keySetting;

    private boolean hovered;

    public BindComponent(ModuleComponent moduleComponent, float o) {
        super(moduleComponent, o);
    }

    public BindComponent(ModuleComponent moduleComponent, KeySetting keySetting, float o) {
        super(moduleComponent, o);
        this.keySetting = keySetting;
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
        String label = this.keySetting == null ? "Bind" : this.keySetting.getName();
        renderer.drawString(label, left, ClickGuiTheme.textY(top, 18.0f, renderer), ClickGuiTheme.TEXT, false);

        boolean moduleBind = this.keySetting == null;
        float eyeSpace = moduleBind ? 15.0f : 0.0f;
        String keyText = this.isBinding ? "..." : getKeyAsStr(!moduleBind);
        if (keyText == null || keyText.isEmpty()) {
            keyText = "None";
        }

        float chipRight = right - eyeSpace;
        float chipWidth = Math.max(18.0f, renderer.getStringWidth(keyText) + 10.0f);
        float chipLeft = chipRight - chipWidth;
        ClickGuiTheme.roundedOutlineBox(chipLeft, top + 4.0f, chipWidth, 13.0f, 3.0f,
                this.isBinding ? ClickGuiTheme.ACCENT_DIM : ClickGuiTheme.INPUT,
                this.isBinding ? ClickGuiTheme.ACCENT : ClickGuiTheme.INPUT_BORDER);
        renderer.drawString(keyText,
                chipLeft + (chipWidth - renderer.getStringWidth(keyText)) / 2.0f,
                ClickGuiTheme.textY(top + 4.0f, 13.0f, renderer),
                this.isBinding ? ClickGuiTheme.ACCENT : ClickGuiTheme.TEXT_VALUE, false);

        if (moduleBind) {
            ResourceLocation icon = RenderUtils.getIcon(moduleComponent.mod != null && moduleComponent.mod.isHidden()
                    ? EYE_OFF_ICON_PATH : EYE_ICON_PATH);
            if (icon != null) {
                int color = moduleComponent.mod != null && moduleComponent.mod.isHidden()
                        ? ClickGuiTheme.DANGER : ClickGuiTheme.TEXT_MUTED;
                RenderUtils.drawIcon(icon, right - 9.0f, top + 6.0f, 8, color);
            }
        }
    }

    @Override
    public void drawScreen(int mouseX, int mouseY) {
        this.hovered = mouseX >= left() - 6.0f && mouseX <= right() + 6.0f
                && mouseY >= top() && mouseY <= top() + ROW_HEIGHT - 2.0f;
    }

    @Override
    public boolean onClick(int mouseX, int mouseY, int button) {
        if (!interactive()) {
            return false;
        }
        if (mouseX < left() - 6.0f || mouseX > right() + 6.0f
                || mouseY < top() || mouseY > top() + ROW_HEIGHT) {
            return false;
        }

        boolean moduleBind = this.keySetting == null;
        if (moduleBind && button == 0 && mouseX >= right() - 14.0f && moduleComponent.mod != null
                && moduleComponent.mod.moduleCategory() != Module.category.profiles) {
            moduleComponent.mod.setHidden(!moduleComponent.mod.isHidden());
            markUnsaved();
            return true;
        }

        if (this.keySetting == null && (moduleComponent.mod == null || !moduleComponent.mod.canBeEnabled())) {
            return false;
        }

        if (button == 0) {
            this.isBinding = !this.isBinding;
            return true;
        }

        if (button > 1 && this.isBinding) {
            setBind(button + 1000);
            return true;
        }
        return false;
    }

    private void setBind(int key) {
        if (this.keySetting != null) {
            this.keySetting.setKey(key);
        } else if (moduleComponent.mod != null) {
            moduleComponent.mod.setBind(key);
        }
        markUnsaved();
        this.isBinding = false;
    }

    @Override
    public void keyTyped(char typedChar, int keyCode) {
        if (!this.isBinding) {
            return;
        }
        if (keyCode == Keyboard.KEY_ESCAPE) {
            if (moduleComponent.mod instanceof Gui) {
                setBind(54);
            } else {
                setBind(0);
            }
        } else {
            setBind(keyCode);
        }
    }

    @Override
    public void onScroll(int scroll) {
        if (!this.isBinding || scroll == 0) {
            return;
        }
        setBind(scroll > 0 ? 1069 : 1070);
    }

    @Override
    public void onGuiClosed() {
        this.isBinding = false;
    }

    @Override
    public float getHeightF() {
        return ROW_HEIGHT;
    }

    @Override
    public boolean isBaseVisible() {
        return this.keySetting == null || this.keySetting.visible;
    }

    @Override
    public String getGroupName() {
        return this.keySetting == null || this.keySetting.group == null ? "" : this.keySetting.group.getName();
    }

    public String getKeyAsStr(boolean isSettingKey) {
        int key = isSettingKey ? this.keySetting.getKey()
                : (moduleComponent.mod == null ? 0 : moduleComponent.mod.getKeycode());
        if (key >= 1000) {
            if (key == 1069) {
                return "MScrollUp";
            }
            if (key == 1070) {
                return "MScrollDown";
            }
            return "M" + (key - 1000);
        }
        return Keyboard.getKeyName(key);
    }
}
