package keystrokesmod.module;

import keystrokesmod.module.setting.impl.ButtonSetting;
import keystrokesmod.module.setting.impl.SliderSetting;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Random;

/**
 * Shared occasional double-click scheduler for Auto Clicker and Right Clicker.
 *
 * <p>A successful roll adds one extra click and one matching normal-click skip,
 * so the configured long-term CPS is unchanged. The extra is normally queued a
 * short gap after the normal click; when no separate tick fits, it is emitted in
 * the same tick instead. Successful rolls can be grouped into a burst, and the
 * chance fades after a configurable continuous-clicking time.</p>
 */
public final class DoubleClickScheduler {
    /** Outcome of one double-click roll. */
    public enum DoubleClickResult {
        NONE,
        DELAYED,
        IMMEDIATE
    }

    private static final long TICK_MS = 50L;

    private final ButtonSetting enabled;
    private final SliderSetting chance;
    private final SliderSetting gap;
    private final ButtonSetting bursts;
    private final SliderSetting burstSize;
    private final SliderSetting falloffAfter;
    private final SliderSetting longClickChance;
    private final SliderSetting falloffTime;

    private final Random random = new Random();
    private final Deque<Long> pendingExtras = new ArrayDeque<Long>();

    private long clickStartTime;
    private int burstRemaining;
    private int pendingNormalSkips;

    public DoubleClickScheduler(Module module) {
        module.registerSetting(enabled = new ButtonSetting("Double click", false));
        enabled.resetWhenProfileKeyMissing();
        enabled.setTooltip("Occasionally adds a second click shortly after a normal click without changing the average CPS.");

        module.registerSetting(chance = new SliderSetting("Double-click chance", "%", 10.0, 1.0, 50.0, 1.0));
        chance.resetWhenProfileKeyMissing();
        chance.visible = false;
        chance.setTooltip("Chance to double each normal click before the long-click falloff.");

        module.registerSetting(gap = new SliderSetting("Double-click gap", "ms", 45.0, 20.0, 50.0, 5.0));
        gap.resetWhenProfileKeyMissing();
        gap.visible = false;
        gap.setTooltip("Delay between the normal click and its extra click. Ticks are 50 ms, so the real gap rounds up. If no separate tick fits before the next normal click, the extra is clicked in the same tick and the next normal click is skipped.");

        module.registerSetting(bursts = new ButtonSetting("Bursts", true));
        bursts.resetWhenProfileKeyMissing();
        bursts.visible = false;
        bursts.setTooltip("On: one successful roll starts several doubled clicks in a row. Off: every normal click rolls separately.");

        module.registerSetting(burstSize = new SliderSetting("Burst length", 3.0, 2.0, 6.0, 1.0));
        burstSize.resetWhenProfileKeyMissing();
        burstSize.visible = false;
        burstSize.setTooltip("How many normal clicks in a row are doubled once a burst starts.");

        module.registerSetting(falloffAfter = new SliderSetting("Falloff after", "s", 3.0, 0.5, 10.0, 0.5));
        falloffAfter.resetWhenProfileKeyMissing();
        falloffAfter.visible = false;
        falloffAfter.setTooltip("How long continuous clicking keeps the full double-click chance. Set Long-click chance to 100% to disable the falloff.");

        module.registerSetting(longClickChance = new SliderSetting("Long-click chance", "%", 30.0, 0.0, 100.0, 5.0));
        longClickChance.resetWhenProfileKeyMissing();
        longClickChance.visible = false;
        longClickChance.setTooltip("Percentage of the normal double-click chance kept after the falloff. 30% turns a 10% chance into 3%; 100% disables the falloff.");

        module.registerSetting(falloffTime = new SliderSetting("Falloff time", "s", 2.0, 0.0, 10.0, 0.5));
        falloffTime.resetWhenProfileKeyMissing();
        falloffTime.visible = false;
        falloffTime.setTooltip("How long the chance takes to fade from the normal chance to the long-click chance. 0 changes it immediately.");
    }

    public boolean isEnabled() {
        return enabled.isToggled();
    }

    public void updateVisibility(Module module) {
        boolean on = enabled.isToggled();
        chance.setVisible(on, module);
        gap.setVisible(on, module);
        bursts.setVisible(on, module);
        burstSize.setVisible(on && bursts.isToggled(), module);
        falloffAfter.setVisible(on, module);
        longClickChance.setVisible(on, module);
        falloffTime.setVisible(on, module);
    }

    /**
     * Rolls for a double click. On success this always adds one normal-click
     * skip; the return value tells the caller whether the extra is queued for a
     * later tick or must be emitted immediately in the current tick. The caller
     * consumes the skip the next time a normal click is due, so the extra
     * replaces a normal click instead of increasing the overall CPS.
     *
     * @param normalInterval delay in milliseconds until the next normal click
     */
    public DoubleClickResult tryScheduleDoubleClick(long now, long normalInterval) {
        if (!enabled.isToggled()) {
            reset();
            return DoubleClickResult.NONE;
        }
        if (clickStartTime == 0L) {
            clickStartTime = now;
        }

        if (burstRemaining > 0 && !bursts.isToggled()) {
            burstRemaining = 0;
        }

        boolean roll;
        if (burstRemaining > 0) {
            burstRemaining--;
            roll = true;
        } else {
            double effectiveChance = effectiveChancePercent(now);
            roll = effectiveChance > 0.0 && random.nextDouble() * 100.0 < effectiveChance;
            if (roll && bursts.isToggled()) {
                burstRemaining = Math.max(0, (int) burstSize.getInput() - 1);
            }
        }
        if (!roll || normalInterval <= 0L) {
            return DoubleClickResult.NONE;
        }

        if (fitsBeforeNextClick(normalInterval)) {
            pendingExtras.addLast(now + (long) gap.getInput());
            pendingNormalSkips++;
            return DoubleClickResult.DELAYED;
        }

        // There is no separate tick between now and the next normal click.
        // Emit the second click in this tick and replace the next normal click.
        pendingNormalSkips++;
        return DoubleClickResult.IMMEDIATE;
    }

    /** Returns how many queued extra clicks are due at or before {@code now}. */
    public int pollDueExtras(long now) {
        if (!enabled.isToggled()) {
            reset();
            return 0;
        }

        int due = 0;
        while (!pendingExtras.isEmpty() && pendingExtras.peekFirst() <= now) {
            pendingExtras.removeFirst();
            due++;
        }
        return due;
    }

    /**
     * True once for each queued extra click. The caller skips that normal click,
     * so the extra replaces it instead of increasing the overall CPS.
     */
    public boolean consumeNormalSkip() {
        if (pendingNormalSkips <= 0) {
            return false;
        }
        pendingNormalSkips--;
        return true;
    }

    /**
     * Removes the skip belonging to extras that were polled but not emitted yet.
     * Right Clicker stages due extras until the fresh crosshair target is ready,
     * so it has to release both halves of the pair when that staged extra is
     * rejected.
     */
    public void cancelStagedExtras(int count) {
        if (count > 0) {
            pendingNormalSkips = Math.max(0, pendingNormalSkips - count);
        }
    }

    public void reset() {
        pendingExtras.clear();
        pendingNormalSkips = 0;
        burstRemaining = 0;
        clickStartTime = 0L;
    }

    private boolean fitsBeforeNextClick(long normalInterval) {
        // A queued extra is emitted on the first game tick at or after its due
        // time. Keeping it before the next normal click makes the pair a real
        // double click instead of colliding with the normal cadence.
        long extraTickDelay = (long) Math.ceil(gap.getInput() / (double) TICK_MS) * TICK_MS;
        return extraTickDelay > 0L && extraTickDelay < normalInterval;
    }

    private double effectiveChancePercent(long now) {
        double base = chance.getInput();
        if (base <= 0.0) {
            return 0.0;
        }

        long elapsed = now - clickStartTime;
        long falloffStart = (long) (falloffAfter.getInput() * 1000.0);
        if (elapsed <= falloffStart) {
            return base;
        }

        double lateMultiplier = Math.max(0.0, Math.min(1.0, longClickChance.getInput() / 100.0));
        long fade = (long) (falloffTime.getInput() * 1000.0);
        double multiplier;
        if (fade <= 0L) {
            multiplier = lateMultiplier;
        } else {
            double progress = (elapsed - falloffStart) / (double) fade;
            multiplier = 1.0 - Math.min(1.0, progress) * (1.0 - lateMultiplier);
        }
        return base * multiplier;
    }
}
