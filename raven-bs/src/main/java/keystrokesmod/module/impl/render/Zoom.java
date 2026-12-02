package keystrokesmod.module.impl.render;

import keystrokesmod.module.Module;
import keystrokesmod.module.setting.impl.DescriptionSetting;
import keystrokesmod.module.setting.impl.SliderSetting;

public class Zoom extends Module {
    private final SliderSetting zoomFactor;
    private final SliderSetting smoothing;
    private float originalFov = -1.0f;
    private float currentFov;
    private long lastUpdateTime;

    public Zoom() {
        super("Zoom", category.render);
        registerSetting(new DescriptionSetting("Client-side camera zoom; no packets are sent."));
        registerSetting(zoomFactor = new SliderSetting("Zoom", "x", 3.0, 1.5, 10.0, 0.5));
        registerSetting(smoothing = new SliderSetting("Smoothing", "%", 35, 1, 100, 1));
    }

    @Override
    public void onEnable() {
        if (mc.gameSettings == null) {
            return;
        }
        originalFov = mc.gameSettings.fovSetting;
        currentFov = originalFov;
        lastUpdateTime = System.currentTimeMillis();
    }

    @Override
    public void onUpdate() {
        if (originalFov <= 0.0f || mc.gameSettings == null) {
            return;
        }

        long now = System.currentTimeMillis();
        float elapsedMillis = Math.max(1.0f, Math.min(100.0f, now - lastUpdateTime));
        lastUpdateTime = now;

        float targetFov = originalFov / (float) zoomFactor.getInput();
        float progress = (float) Math.min(1.0, smoothing.getInput() / 100.0 * elapsedMillis / 50.0);
        currentFov += (targetFov - currentFov) * progress;
        if (Math.abs(targetFov - currentFov) < 0.05f) {
            currentFov = targetFov;
        }
        mc.gameSettings.fovSetting = currentFov;
    }

    @Override
    public void onDisable() {
        if (originalFov > 0.0f && mc.gameSettings != null) {
            mc.gameSettings.fovSetting = originalFov;
        }
        originalFov = -1.0f;
    }
}