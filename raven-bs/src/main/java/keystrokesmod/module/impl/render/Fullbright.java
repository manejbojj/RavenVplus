package keystrokesmod.module.impl.render;

import keystrokesmod.module.Module;
import keystrokesmod.module.setting.impl.DescriptionSetting;
import keystrokesmod.module.setting.impl.SliderSetting;

public class Fullbright extends Module {
    private final SliderSetting gamma;
    private float originalGamma = -1.0f;

    public Fullbright() {
        super("Fullbright", category.render);
        registerSetting(new DescriptionSetting("Changes local display brightness only."));
        registerSetting(gamma = new SliderSetting("Gamma", 100, 1, 100, 1));
    }

    @Override
    public void onEnable() {
        if (mc.gameSettings != null) {
            originalGamma = mc.gameSettings.gammaSetting;
        }
    }

    @Override
    public void onUpdate() {
        if (originalGamma >= 0.0f && mc.gameSettings != null) {
            mc.gameSettings.gammaSetting = (float) gamma.getInput();
        }
    }

    @Override
    public void onDisable() {
        if (originalGamma >= 0.0f && mc.gameSettings != null) {
            mc.gameSettings.gammaSetting = originalGamma;
        }
        originalGamma = -1.0f;
    }
}