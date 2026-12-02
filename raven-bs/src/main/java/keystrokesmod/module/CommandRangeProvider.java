package keystrokesmod.module;

import keystrokesmod.module.setting.impl.SliderSetting;

/** A module that exposes a minimum/maximum slider pair to chat commands. */
public interface CommandRangeProvider {
    SliderSetting[] getCommandRange();
}
