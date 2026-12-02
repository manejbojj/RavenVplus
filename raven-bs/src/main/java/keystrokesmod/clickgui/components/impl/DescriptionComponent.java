package keystrokesmod.clickgui.components.impl;

import keystrokesmod.clickgui.components.Component;
import keystrokesmod.module.setting.impl.DescriptionSetting;

/**
 * Descriptions are shown in the module card header now, so the old inline
 * description row is intentionally invisible.
 */
public class DescriptionComponent extends Component {
    public DescriptionSetting desc;

    public DescriptionComponent(DescriptionSetting desc, ModuleComponent moduleComponent, float o) {
        this.desc = desc;
    }

    @Override
    public float getHeightF() {
        return 0.0f;
    }

    @Override
    public boolean isBaseVisible() {
        return false;
    }
}
