package keystrokesmod.module.setting.impl;

import com.google.gson.JsonObject;
import keystrokesmod.module.setting.Setting;
import keystrokesmod.utility.simulation.CpsSimulation;

import java.util.function.Supplier;

/**
 * Marker setting that reserves a row in a module card for the CPS preview.
 * The row contains no persisted configuration; the preview reads live state
 * through the supplied simulation.
 */
public class CpsPreviewSetting extends Setting {
    private final Supplier<CpsSimulation> simulationSupplier;

    public CpsPreviewSetting(String settingName, Supplier<CpsSimulation> simulationSupplier) {
        super(settingName);
        this.simulationSupplier = simulationSupplier;
    }

    public CpsSimulation getSimulation() {
        return this.simulationSupplier == null ? null : this.simulationSupplier.get();
    }

    @Override
    public void loadProfile(JsonObject data) {
        // Live preview state is intentionally not part of a profile.
    }
}
