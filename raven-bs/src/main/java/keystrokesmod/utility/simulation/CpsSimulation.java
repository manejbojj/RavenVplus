package keystrokesmod.utility.simulation;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * Generates CPS observations for the preview. This class is intentionally
 * independent of Minecraft and of the click GUI: it never clicks, never reads
 * mouse input and has no rendering code.
 *
 * Baseline observations use a triangular distribution inside the baseline
 * band. Occasional peaks are selected with a probability derived from the
 * variation level, and their distance from the baseline grows with the same
 * level, so the single variation control provides both frequency and
 * magnitude without being confused with the maximum CPS setting.
 */
public final class CpsSimulation {
    public static final int HISTORY_LIMIT = 60;
    public static final long OBSERVATION_INTERVAL_MS = 500L;
    public static final double MAX_PEAK_CHANCE = 0.30D;

    private static final long NO_OBSERVATION_TIME = Long.MIN_VALUE;
    private static final double PEAK_JITTER = 0.8D;
    private static final double CPS_STEP = 10.0D;

    private final Random random;
    private final List<Observation> history = new ArrayList<Observation>();
    private final List<Observation> historyView = Collections.unmodifiableList(history);

    private CpsSimulationConfig config = CpsSimulationConfig.defaults();
    private long lastObservationAt = NO_OBSERVATION_TIME;
    private long observationCount;
    private double sum;
    private double currentCps;
    private double highestCps;
    private double lowestCps;
    private boolean hasObservation;

    public CpsSimulation() {
        this(new Random());
    }

    public CpsSimulation(Random random) {
        this.random = random == null ? new Random() : random;
    }

    /**
     * Applies a validated configuration. Changing the configuration clears the
     * previous sample so the preview never mixes statistics from two setups.
     *
     * @return true when the configuration changed
     */
    public boolean configure(CpsSimulationConfig newConfig) {
        if (newConfig == null || newConfig.equals(this.config)) {
            return false;
        }
        this.config = newConfig;
        reset();
        return true;
    }

    public void reset() {
        history.clear();
        lastObservationAt = NO_OBSERVATION_TIME;
        observationCount = 0L;
        sum = 0.0D;
        currentCps = 0.0D;
        highestCps = 0.0D;
        lowestCps = 0.0D;
        hasObservation = false;
    }

    /**
     * Adds an observation when the configured interval has elapsed. The first
     * call after a reset/configuration change is immediate.
     *
     * @return true when a new observation was generated
     */
    public boolean tick(long now) {
        if (lastObservationAt != NO_OBSERVATION_TIME) {
            if (now >= lastObservationAt && now - lastObservationAt < OBSERVATION_INTERVAL_MS) {
                return false;
            }
            if (now < lastObservationAt) {
                // A wall-clock change should not freeze the preview; treat the
                // next call as a fresh observation.
                lastObservationAt = NO_OBSERVATION_TIME;
            }
        }
        generate(now);
        return true;
    }

    private void generate(long now) {
        double variation = config.getPeakVariation() / 100.0D;
        boolean peak = false;
        double value;

        if (variation > 0.0D && random.nextDouble() < variation * MAX_PEAK_CHANCE) {
            peak = true;
            double lowerTarget = interpolate(config.getBaselineMin(), config.getLowerPeak(), variation);
            double higherTarget = interpolate(config.getBaselineMax(), config.getHigherPeak(), variation);
            double target = random.nextBoolean() ? higherTarget : lowerTarget;
            value = target + (random.nextDouble() - 0.5D) * PEAK_JITTER * variation;
        }
        else {
            value = sampleBaseline();
        }

        value = roundCps(value);
        currentCps = value;
        sum += value;
        observationCount++;

        if (!hasObservation) {
            highestCps = value;
            lowestCps = value;
            hasObservation = true;
        }
        else {
            highestCps = Math.max(highestCps, value);
            lowestCps = Math.min(lowestCps, value);
        }

        history.add(new Observation(now, value, peak));
        while (history.size() > HISTORY_LIMIT) {
            history.remove(0);
        }
        lastObservationAt = now;
    }

    /**
     * Average of two uniform samples: a triangular distribution centred on the
     * middle of the baseline band, which looks more like natural click timing
     * than a flat random range.
     */
    private double sampleBaseline() {
        double span = config.getBaselineMax() - config.getBaselineMin();
        if (span <= 0.0D) {
            return config.getBaselineMin();
        }
        double unit = (random.nextDouble() + random.nextDouble()) * 0.5D;
        return config.getBaselineMin() + unit * span;
    }

    private static double interpolate(double from, double to, double amount) {
        return from + (to - from) * amount;
    }

    private static double roundCps(double value) {
        double bounded = Math.max(CpsSimulationConfig.MIN_CPS,
                Math.min(CpsSimulationConfig.MAX_CPS, value));
        return Math.round(bounded * CPS_STEP) / CPS_STEP;
    }

    public CpsSimulationConfig getConfig() {
        return config;
    }

    public List<Observation> getHistory() {
        return historyView;
    }

    public long getObservationCount() {
        return observationCount;
    }

    public double getCurrentCps() {
        return currentCps;
    }

    public double getAverageCps() {
        return observationCount == 0L ? 0.0D : sum / observationCount;
    }

    public double getHighestCps() {
        return highestCps;
    }

    public double getLowestCps() {
        return lowestCps;
    }

    /**
     * Effective peak-observation chance as a percentage. At 100% variation the
     * sampler uses 30% peaks and 70% baseline observations.
     */
    public double getPeakChancePercent() {
        return config.getPeakVariation() * MAX_PEAK_CHANCE;
    }

    /**
     * Effective lower peak observation at the current variation. This is the
     * value the preview should show so the configured target and the value the
     * simulator actually uses are not confused.
     */
    public double getEffectiveLowerPeak() {
        return effectivePeak(config.getBaselineMin(), config.getLowerPeak());
    }

    public double getEffectiveHigherPeak() {
        return effectivePeak(config.getBaselineMax(), config.getHigherPeak());
    }

    private double effectivePeak(double baselineEdge, double configuredPeak) {
        return interpolate(baselineEdge, configuredPeak, config.getPeakVariation() / 100.0D);
    }

    public static final class Observation {
        private final long time;
        private final double cps;
        private final boolean peak;

        Observation(long time, double cps, boolean peak) {
            this.time = time;
            this.cps = cps;
            this.peak = peak;
        }

        public long getTime() {
            return time;
        }

        public double getCps() {
            return cps;
        }

        public boolean isPeak() {
            return peak;
        }
    }
}
