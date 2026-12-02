package keystrokesmod.module.impl.other;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import keystrokesmod.Raven;
import keystrokesmod.module.Module;
import keystrokesmod.module.setting.impl.ButtonSetting;
import keystrokesmod.module.setting.impl.CpsPreviewSetting;
import keystrokesmod.module.setting.impl.DescriptionSetting;
import keystrokesmod.module.setting.impl.RangeSetting;
import keystrokesmod.module.setting.impl.SliderSetting;
import keystrokesmod.utility.simulation.CpsSimulation;
import keystrokesmod.utility.simulation.CpsSimulationConfig;

import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;

/**
 * Configurable click-pattern simulator.
 *
 * IMPORTANT: this module only generates CPS observations for its preview. It
 * never clicks, moves the mouse or otherwise interacts with the game. The
 * simulation logic lives in {@link CpsSimulation}; this class only owns the
 * settings and connects them to the preview.
 *
 * Settings are mirrored automatically to
 * {@code keystrokes/click-pattern-simulator.json} so they survive a restart,
 * and they also remain part of the normal profile save/load flow.
 */
public class ClickPatternSimulator extends Module {
    private static final String SETTINGS_DIRECTORY = "keystrokes";
    private static final String SETTINGS_FILE = "click-pattern-simulator.json";
    private static final long PERSIST_DEBOUNCE_MS = 500L;

    private final CpsSimulationConfig defaults = CpsSimulationConfig.defaults();
    private final RangeSetting cpsRange;
    private final SliderSetting peakVariation;
    private final RangeSetting peakRange;
    private final CpsSimulation simulation = new CpsSimulation();

    private String lastPersistedSignature;
    private long lastPersistAt;
    private boolean persistenceFailureReported;

    public ClickPatternSimulator() {
        super("Click Pattern Simulator", category.other);
        // Settings/preview card only: it has no in-game effect, so it cannot be
        // toggled on and never participates in the game loop.
        this.canBeEnabled = false;

        this.registerSetting(new DescriptionSetting("Preview only. This never clicks for you."));
        this.registerSetting(cpsRange = new RangeSetting("CPS range", " CPS",
                defaults.getBaselineMin(), defaults.getBaselineMax(),
                CpsSimulationConfig.MIN_CPS, CpsSimulationConfig.MAX_CPS, 0.1D));
        this.registerSetting(peakVariation = new SliderSetting("Peak variation", "%",
                defaults.getPeakVariation(), 0.0D, 100.0D, 1.0D));
        this.registerSetting(peakRange = new RangeSetting("Peak targets", " CPS",
                defaults.getLowerPeak(), defaults.getHigherPeak(),
                CpsSimulationConfig.MIN_CPS, CpsSimulationConfig.MAX_CPS, 0.1D,
                "LOW", "HIGH"));
        this.registerSetting(new CpsPreviewSetting("CPS PREVIEW", this::getSimulation));
        this.registerSetting(new ButtonSetting("Reset defaults", this::resetDefaults));

        loadStoredSettings();
        this.lastPersistedSignature = settingsSignature();
        Runtime.getRuntime().addShutdownHook(new Thread(this::persistNow,
                "ClickPatternSimulator-save"));
    }

    @Override
    public void guiUpdate() {
        tickSimulation();
    }

    /**
     * Called from the click GUI tick while the GUI is open. The simulator is a
     * preview-only card, so it does not run in the background.
     */
    private void tickSimulation() {
        CpsSimulationConfig config = CpsSimulationConfig.of(
                cpsRange.getLower(), cpsRange.getUpper(),
                peakVariation.getInput(),
                peakRange.getLower(), peakRange.getUpper());
        simulation.configure(config);
        simulation.tick(System.currentTimeMillis());
        persistIfChanged();
    }

    public void resetDefaults() {
        cpsRange.reset();
        peakRange.reset();
        peakVariation.setValue(defaults.getPeakVariation());
        simulation.reset();
        tickSimulation();
        persistNow();
        if (Raven.currentProfile != null) {
            Raven.currentProfile.getModule().saved = false;
        }
    }

    @Override
    public void onSettingsGuiClosed() {
        persistNow();
    }

    @Override
    public void onSettingsLoaded() {
        // Keep the automatic restart store in step with profile loads.
        persistNow();
    }

    public CpsSimulation getSimulation() {
        return simulation;
    }

    private synchronized void persistIfChanged() {
        String signature = settingsSignature();
        if (signature.equals(lastPersistedSignature)) {
            return;
        }
        long now = System.currentTimeMillis();
        if (now - lastPersistAt < PERSIST_DEBOUNCE_MS) {
            return;
        }
        writeSettings(signature);
    }

    private synchronized void persistNow() {
        String signature = settingsSignature();
        if (!signature.equals(lastPersistedSignature)) {
            writeSettings(signature);
        }
    }

    private String settingsSignature() {
        return cpsRange.toProfileValue() + "|" + peakVariation.getInput() + "|"
                + peakRange.toProfileValue();
    }

    private synchronized void writeSettings(String signature) {
        if (mc == null || mc.mcDataDir == null) {
            return;
        }
        File directory = new File(mc.mcDataDir, SETTINGS_DIRECTORY);
        if (!directory.exists() && !directory.mkdirs()) {
            return;
        }

        JsonObject data = new JsonObject();
        data.addProperty("baselineMin", cpsRange.getLower());
        data.addProperty("baselineMax", cpsRange.getUpper());
        data.addProperty("peakVariation", peakVariation.getInput());
        data.addProperty("lowerPeak", peakRange.getLower());
        data.addProperty("higherPeak", peakRange.getUpper());

        File target = new File(directory, SETTINGS_FILE);
        File temporary = new File(directory, SETTINGS_FILE + ".tmp");
        try {
            try (FileWriter writer = new FileWriter(temporary)) {
                new GsonBuilder().setPrettyPrinting().create().toJson(data, writer);
            }
            try {
                Files.move(temporary.toPath(), target.toPath(),
                        StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            }
            catch (Exception atomicFailure) {
                Files.move(temporary.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING);
            }
            this.lastPersistedSignature = signature;
            this.lastPersistAt = System.currentTimeMillis();
        }
        catch (Exception failure) {
            // A read-only game directory should not break the settings card.
            temporary.delete();
            if (!this.persistenceFailureReported) {
                this.persistenceFailureReported = true;
                System.out.println("[ClickPatternSimulator] Failed to save settings: " + failure);
            }
        }
    }

    private void loadStoredSettings() {
        if (mc == null || mc.mcDataDir == null) {
            return;
        }
        File file = new File(new File(mc.mcDataDir, SETTINGS_DIRECTORY), SETTINGS_FILE);
        if (!file.isFile()) {
            return;
        }

        try (FileReader reader = new FileReader(file)) {
            JsonObject data = new JsonParser().parse(reader).getAsJsonObject();
            if (data == null) {
                return;
            }
            cpsRange.setRange(
                    readDouble(data, "baselineMin", cpsRange.getLower()),
                    readDouble(data, "baselineMax", cpsRange.getUpper()));
            peakVariation.setValue(readDouble(data, "peakVariation", peakVariation.getInput()));
            peakRange.setRange(
                    readDouble(data, "lowerPeak", peakRange.getLower()),
                    readDouble(data, "higherPeak", peakRange.getUpper()));
        }
        catch (Exception ignored) {
            // Corrupt or partially written files fall back to defaults.
        }
    }

    private static double readDouble(JsonObject data, String key, double fallback) {
        if (!data.has(key) || !data.get(key).isJsonPrimitive()) {
            return fallback;
        }
        try {
            double value = data.get(key).getAsDouble();
            return Double.isNaN(value) || Double.isInfinite(value) ? fallback : value;
        }
        catch (Exception ignored) {
            return fallback;
        }
    }
}
