package keystrokesmod.module.setting;

import com.google.gson.JsonObject;
import keystrokesmod.Raven;
import keystrokesmod.clickgui.components.impl.CategoryComponent;
import keystrokesmod.clickgui.components.impl.ModuleComponent;
import keystrokesmod.module.Module;

public abstract class Setting {
    public String name;
    public boolean visible = true;
    private String tooltip;

    public Setting(String name) {
        this.name = name;
    }

    /** Optional hover text shown by controls that support tooltips. */
    public Setting setTooltip(String tooltip) {
        this.tooltip = tooltip;
        return this;
    }

    public String getTooltip() {
        return this.tooltip;
    }

    public void setVisible(boolean visible, Module module) {
        if (visible == this.visible) {
            return;
        }
        this.visible = visible;
        if (Raven.clickGui == null) {
            return;
        }
        for (CategoryComponent categoryComponent : Raven.clickGui.categories) {
            for (ModuleComponent moduleComponent : categoryComponent.modules) {
                if (moduleComponent.mod != null && moduleComponent.mod.getName().equals(module.getName())) {
                    moduleComponent.reloadSettings();
                    return;
                }
            }
        }
    }

    public String getName() {
        return this.name;
    }

    public String getProfileKey() {
        return this.name;
    }

    /**
     * Called when the loaded profile has no entry for this module at all.
     * Settings added after a profile was written override this to restore their
     * constructor defaults instead of keeping values from the previous profile.
     */
    public void resetForMissingProfile() {
    }

    public abstract void loadProfile(JsonObject data);
}
