package keystrokesmod.module.impl.other;

import keystrokesmod.module.DelayStream;
import keystrokesmod.module.DynamicDelay;
import keystrokesmod.module.Module;
import keystrokesmod.module.ModuleManager;
import keystrokesmod.module.setting.impl.ButtonSetting;
import keystrokesmod.module.setting.impl.SliderSetting;
import keystrokesmod.utility.Utils;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Internal tester for modules whose delays are randomized. It reads the same
 * delay functions the modules use for real actions, then prints a compact
 * min/max/average summary to client-side chat.
 */
public class DelayTester extends Module {
    private final SliderSetting samples;

    public DelayTester() {
        super("Delay Tester", category.other);
        this.canBeEnabled = false;
        this.registerSetting(samples = new SliderSetting("Samples", 100.0D, 10.0D, 500.0D, 10.0D).resetWhenProfileKeyMissing());
        this.registerSetting(new ButtonSetting("Run test", this::runTest));
    }

    private void runTest() {
        if (!Utils.nullCheck()) {
            return;
        }

        int count = (int) samples.getInput();
        List<Module> targets = new ArrayList<>();
        for (Module module : ModuleManager.modules) {
            if (module instanceof DynamicDelay) {
                targets.add(module);
            }
        }
        targets.sort(Comparator.comparing(Module::getName));

        Utils.sendMessage("&7Dynamic delay test &8(&f" + count + " &7samples each&8)");
        if (targets.isEmpty()) {
            Utils.sendMessage("&7No dynamic-delay modules found.");
            return;
        }

        int testedModules = 0;
        int testedStreams = 0;
        for (Module module : targets) {
            DynamicDelay provider = (DynamicDelay) module;
            try {
                List<DelayStream> streams = provider.sampleDelays(count);
                if (streams == null || streams.isEmpty()) {
                    Utils.sendMessage("&c" + module.getName() + " &7returned no samples.");
                    continue;
                }

                boolean moduleTested = false;
                for (DelayStream stream : streams) {
                    if (stream == null) {
                        continue;
                    }
                    List<Long> values = stream.getValues();
                    if (values == null || values.isEmpty()) {
                        Utils.sendMessage("&c" + module.getName() + " &7" + stream.getLabel()
                                + " returned no samples.");
                        continue;
                    }

                    long min = Long.MAX_VALUE;
                    long max = Long.MIN_VALUE;
                    long total = 0L;
                    int valid = 0;
                    for (Long value : values) {
                        if (value == null) {
                            continue;
                        }
                        min = Math.min(min, value);
                        max = Math.max(max, value);
                        total += value;
                        valid++;
                    }
                    if (valid == 0) {
                        Utils.sendMessage("&c" + module.getName() + " &7" + stream.getLabel()
                                + " returned no samples.");
                        continue;
                    }

                    double average = (double) total / valid;
                    String state = module.isEnabled() ? "&a(on)" : "&7(off)";
                    Utils.sendMessage("&b" + module.getName() + " " + state + " &7" + stream.getLabel()
                            + ": &f" + min + "&7-&f" + max + " " + stream.getUnit()
                            + "&7, avg &f" + Utils.round(average, 1) + " " + stream.getUnit());
                    testedStreams++;
                    moduleTested = true;
                }
                if (moduleTested) {
                    testedModules++;
                }
            }
            catch (Exception exception) {
                Utils.sendMessage("&c" + module.getName() + " &7delay test failed (&f"
                        + exception.getClass().getSimpleName() + "&7).");
            }
        }
        Utils.sendMessage("&7Sampled &b" + testedStreams + " &7delay stream"
                + (testedStreams == 1 ? "" : "s") + " from &b" + testedModules + " &7module"
                + (testedModules == 1 ? "" : "s") + ".");
    }
}
