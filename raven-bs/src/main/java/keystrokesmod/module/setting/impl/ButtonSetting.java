package keystrokesmod.module.setting.impl;

import com.google.gson.JsonObject;
import keystrokesmod.module.setting.Setting;

public class ButtonSetting extends Setting {
    private String name;
    private boolean isEnabled;
    public boolean isMethodButton;
    private Runnable method;
    public GroupSetting group;
    private final String[] legacyProfileKeys;
    private final boolean initialDefault;
    private boolean resetWhenProfileKeyMissing;

    public ButtonSetting(String name, boolean isEnabled) {
        super(name);
        this.name = name;
        this.isEnabled = isEnabled;
        this.initialDefault = isEnabled;
        this.isMethodButton = false;
        this.legacyProfileKeys = new String[0];
    }

    public ButtonSetting(String name, boolean isEnabled, String... legacyProfileKeys) {
        super(name);
        this.name = name;
        this.isEnabled = isEnabled;
        this.initialDefault = isEnabled;
        this.isMethodButton = false;
        this.legacyProfileKeys = legacyProfileKeys != null ? legacyProfileKeys : new String[0];
    }

    public ButtonSetting(GroupSetting group, String name, boolean isEnabled) {
        super(name);
        this.group = group;
        this.name = name;
        this.isEnabled = isEnabled;
        this.initialDefault = isEnabled;
        this.isMethodButton = false;
        this.legacyProfileKeys = new String[0];
    }

    public ButtonSetting(GroupSetting group, String name, boolean isEnabled, String... legacyProfileKeys) {
        super(name);
        this.group = group;
        this.name = name;
        this.isEnabled = isEnabled;
        this.initialDefault = isEnabled;
        this.isMethodButton = false;
        this.legacyProfileKeys = legacyProfileKeys != null ? legacyProfileKeys : new String[0];
    }

    public ButtonSetting(String name, Runnable method) {
        super(name);
        this.name = name;
        this.isEnabled = false;
        this.initialDefault = false;
        this.isMethodButton = true;
        this.method = method;
        this.legacyProfileKeys = new String[0];
    }

    /**
     * New settings did not exist in older profiles. Resetting them to their
     * constructor default when a profile has no key prevents values from a
     * previously loaded profile leaking into an older configuration.
     */
    public ButtonSetting resetWhenProfileKeyMissing() {
        this.resetWhenProfileKeyMissing = true;
        return this;
    }

    public void runMethod() {
        if (method != null) {
            method.run();
        }
    }

    public String getName() {
        return this.name;
    }

    @Override
    public String getProfileKey() {
        return group == null ? getName() : group.getName() + "." + getName();
    }

    public boolean isToggled() {
        return this.isEnabled;
    }

    public void toggle() {
        this.isEnabled = !this.isEnabled;
    }

    public void enable() {
        this.isEnabled = true;
    }

    public void disable() {
        this.isEnabled = false;
    }

    public void setEnabled(boolean b) {
        this.isEnabled = b;
    }

    @Override
    public void loadProfile(JsonObject data) {
        String profileKey = getProfileKey();
        String legacyKey = getName();
        String key = null;
        if (data.has(profileKey)) {
            key = profileKey;
        }
        else if (data.has(legacyKey)) {
            key = legacyKey;
        }
        else {
            for (String legacyProfileKey : legacyProfileKeys) {
                if (data.has(legacyProfileKey)) {
                    key = legacyProfileKey;
                    break;
                }
            }
        }
        if (key == null || this.isMethodButton || !data.get(key).isJsonPrimitive()) {
            resetToDefaultIfNeeded();
            return;
        }

        boolean booleanValue;
        try {
            booleanValue = data.getAsJsonPrimitive(key).getAsBoolean();
        }
        catch (Exception e) {
            resetToDefaultIfNeeded();
            return;
        }
        setEnabled(booleanValue);
    }

    @Override
    public void resetForMissingProfile() {
        resetToDefaultIfNeeded();
    }

    private void resetToDefaultIfNeeded() {
        if (resetWhenProfileKeyMissing) {
            setEnabled(initialDefault);
        }
    }
}
