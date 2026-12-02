package keystrokesmod.module.impl.combat;

import keystrokesmod.module.CommandRangeProvider;
import keystrokesmod.module.Module;
import keystrokesmod.module.ModuleManager;
import keystrokesmod.module.setting.impl.SliderSetting;
import keystrokesmod.utility.Utils;
import net.minecraftforge.client.event.MouseEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/**
 * Reach variant that keeps the configured minimum most of the time and only
 * rolls a higher value when the chance slider succeeds.
 *
 * Reach stands down while this module is enabled so only one module changes
 * {@code objectMouseOver} for a click.
 */
public class ReachChance extends Module implements CommandRangeProvider {
    public static SliderSetting min;
    public static SliderSetting max;
    public static SliderSetting chance;

    public ReachChance() {
        super("Chance of above lowest reach", category.combat, 0);
        this.registerSetting(min = new SliderSetting("Min reach", 3.0D, 3.0D, 6.0D, 0.05D).resetWhenProfileKeyMissing());
        this.registerSetting(max = new SliderSetting("Max reach", 3.3D, 3.0D, 6.0D, 0.05D).resetWhenProfileKeyMissing());
        this.registerSetting(chance = new SliderSetting("Chance above lowest", "%", 50.0D, 0.0D, 100.0D, 1.0D).resetWhenProfileKeyMissing());
        this.closetModule = true;
    }

    @Override
    public void guiUpdate() {
        Utils.correctValue(min, max);
    }

    @Override
    public SliderSetting[] getCommandRange() {
        return new SliderSetting[]{min, max};
    }

    @SubscribeEvent
    public void onMouse(MouseEvent event) {
        if (event.button >= 0 && event.buttonstate && Utils.nullCheck()) {
            call();
        }
    }

    /**
     * Applies a sampled reach to the current click. The block check mirrors
     * Reach's default: the module does not target through the block under the
     * crosshair.
     */
    public static boolean call() {
        if (!Utils.nullCheck()
                || ModuleManager.reachChance == null
                || !ModuleManager.reachChance.isEnabled()) {
            return false;
        }
        if (Reach.isLookingAtBlock()) {
            return false;
        }
        return Reach.applyReach(sampleReach());
    }

    /**
     * Returns the minimum reach unless the chance roll succeeds, in which case
     * it returns a value at least one slider step above the minimum.
     */
    public static double sampleReach() {
        return Reach.sampleChanceReach(min.getInput(), max.getInput(), chance.getInput());
    }

    @Override
    public String getInfo() {
        return (int) chance.getInput() + "%";
    }

    @Override
    public String getNameInHud() {
        double lowest = Math.min(min.getInput(), max.getInput());
        return "Chance of above " + formatReach(lowest) + " reach";
    }

    private static String formatReach(double value) {
        double rounded = Utils.round(value, 2);
        if (rounded == Math.rint(rounded)) {
            return Integer.toString((int) rounded);
        }
        return Double.toString(rounded);
    }
}
