package keystrokesmod.utility.simulation;

/**
 * Immutable, validated configuration for {@link CpsSimulation}.
 *
 * The baseline is the normal CPS band. Peak targets are the extreme lower and
 * higher observations that become reachable as the variation level rises.
 *
 * A target inside the baseline would make an "outside" peak impossible, so it
 * is clamped to the nearest baseline edge. The flag returned by
 * {@link #isPeakTargetsClamped()} lets the preview explain that adjustment.
 */
public final class CpsSimulationConfig {
    public static final double MIN_CPS = 0.0D;
    public static final double MAX_CPS = 30.0D;

    private static final double DEFAULT_BASELINE_MIN = 10.0D;
    private static final double DEFAULT_BASELINE_MAX = 14.0D;
    private static final double DEFAULT_PEAK_VARIATION = 35.0D;
    private static final double DEFAULT_LOWER_PEAK = 6.0D;
    private static final double DEFAULT_HIGHER_PEAK = 18.0D;

    private final double baselineMin;
    private final double baselineMax;
    private final double peakVariation;
    private final double lowerPeak;
    private final double higherPeak;
    private final boolean peakTargetsClamped;

    private CpsSimulationConfig(double baselineMin, double baselineMax, double peakVariation,
                                double lowerPeak, double higherPeak, boolean peakTargetsClamped) {
        this.baselineMin = baselineMin;
        this.baselineMax = baselineMax;
        this.peakVariation = peakVariation;
        this.lowerPeak = lowerPeak;
        this.higherPeak = higherPeak;
        this.peakTargetsClamped = peakTargetsClamped;
    }

    /**
     * Sanitises user input: non-finite numbers fall back to defaults, every
     * bound is clamped to the supported CPS range, and reversed ranges are
     * ordered instead of being allowed to corrupt the sampler.
     */
    public static CpsSimulationConfig of(double baselineMin, double baselineMax, double peakVariation,
                                         double lowerPeak, double higherPeak) {
        double min = clamp(finite(baselineMin, DEFAULT_BASELINE_MIN), MIN_CPS, MAX_CPS);
        double max = clamp(finite(baselineMax, DEFAULT_BASELINE_MAX), MIN_CPS, MAX_CPS);
        if (min > max) {
            double swap = min;
            min = max;
            max = swap;
        }

        double variation = clamp(finite(peakVariation, DEFAULT_PEAK_VARIATION), 0.0D, 100.0D);
        double lower = clamp(finite(lowerPeak, DEFAULT_LOWER_PEAK), MIN_CPS, MAX_CPS);
        double higher = clamp(finite(higherPeak, DEFAULT_HIGHER_PEAK), MIN_CPS, MAX_CPS);
        if (lower > higher) {
            double swap = lower;
            lower = higher;
            higher = swap;
        }

        boolean clamped = false;
        if (lower > min) {
            lower = min;
            clamped = true;
        }
        if (higher < max) {
            higher = max;
            clamped = true;
        }

        return new CpsSimulationConfig(min, max, variation, lower, higher, clamped);
    }

    public static CpsSimulationConfig defaults() {
        return of(DEFAULT_BASELINE_MIN, DEFAULT_BASELINE_MAX, DEFAULT_PEAK_VARIATION,
                DEFAULT_LOWER_PEAK, DEFAULT_HIGHER_PEAK);
    }

    public double getBaselineMin() {
        return baselineMin;
    }

    public double getBaselineMax() {
        return baselineMax;
    }

    public double getPeakVariation() {
        return peakVariation;
    }

    public double getLowerPeak() {
        return lowerPeak;
    }

    public double getHigherPeak() {
        return higherPeak;
    }

    public boolean isPeakTargetsClamped() {
        return peakTargetsClamped;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof CpsSimulationConfig)) {
            return false;
        }
        CpsSimulationConfig that = (CpsSimulationConfig) other;
        return Double.compare(baselineMin, that.baselineMin) == 0
                && Double.compare(baselineMax, that.baselineMax) == 0
                && Double.compare(peakVariation, that.peakVariation) == 0
                && Double.compare(lowerPeak, that.lowerPeak) == 0
                && Double.compare(higherPeak, that.higherPeak) == 0
                && peakTargetsClamped == that.peakTargetsClamped;
    }

    @Override
    public int hashCode() {
        int result = 1;
        result = 31 * result + hash(baselineMin);
        result = 31 * result + hash(baselineMax);
        result = 31 * result + hash(peakVariation);
        result = 31 * result + hash(lowerPeak);
        result = 31 * result + hash(higherPeak);
        result = 31 * result + (peakTargetsClamped ? 1 : 0);
        return result;
    }

    private static int hash(double value) {
        long bits = Double.doubleToLongBits(value);
        return (int) (bits ^ (bits >>> 32));
    }

    private static double finite(double value, double fallback) {
        return Double.isNaN(value) || Double.isInfinite(value) ? fallback : value;
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }
}
