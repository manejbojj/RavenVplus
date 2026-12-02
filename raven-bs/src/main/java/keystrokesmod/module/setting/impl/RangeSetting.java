package keystrokesmod.module.setting.impl;

import com.google.gson.JsonObject;
import keystrokesmod.module.setting.Setting;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * A single setting with two independently draggable endpoints.
 *
 * The lower endpoint can never exceed the upper endpoint; dragging one across
 * the other clamps it at the current opposite value. Values are rounded to the
 * configured interval and clamped to the supported range.
 */
public class RangeSetting extends Setting {
    private final double defaultValueLower;
    private final double defaultValueUpper;
    private final double minValue;
    private final double maxValue;
    private final double interval;
    private final String suffix;
    private final String lowerLabel;
    private final String upperLabel;

    private double lower;
    private double upper;

    public RangeSetting(String settingName, String suffix, double defaultLower, double defaultUpper,
                        double min, double max, double interval) {
        this(settingName, suffix, defaultLower, defaultUpper, min, max, interval, "MIN", "MAX");
    }

    public RangeSetting(String settingName, String suffix, double defaultLower, double defaultUpper,
                        double min, double max, double interval, String lowerLabel, String upperLabel) {
        super(settingName);
        double safeMin = finite(min, 0.0D);
        double safeMax = finite(max, 30.0D);
        this.minValue = Math.min(safeMin, safeMax);
        this.maxValue = Math.max(safeMin, safeMax);
        this.interval = interval > 0.0D && !Double.isInfinite(interval) ? interval : 0.1D;
        this.suffix = suffix == null ? "" : suffix;
        this.lowerLabel = lowerLabel == null || lowerLabel.isEmpty() ? "MIN" : lowerLabel;
        this.upperLabel = upperLabel == null || upperLabel.isEmpty() ? "MAX" : upperLabel;

        double lowerDefault = snap(defaultLower);
        double upperDefault = snap(defaultUpper);
        if (lowerDefault > upperDefault) {
            double swap = lowerDefault;
            lowerDefault = upperDefault;
            upperDefault = swap;
        }
        this.defaultValueLower = lowerDefault;
        this.defaultValueUpper = upperDefault;
        this.lower = lowerDefault;
        this.upper = upperDefault;
    }

    public double getLower() {
        return lower;
    }

    public double getUpper() {
        return upper;
    }

    public double getMin() {
        return minValue;
    }

    public double getMax() {
        return maxValue;
    }

    public String getSuffix() {
        return suffix;
    }

    public String getLowerLabel() {
        return lowerLabel;
    }

    public String getUpperLabel() {
        return upperLabel;
    }

    public void setLower(double value) {
        double corrected = snap(value);
        this.lower = Math.min(corrected, this.upper);
    }

    public void setUpper(double value) {
        double corrected = snap(value);
        this.upper = Math.max(corrected, this.lower);
    }

    /**
     * Sets both endpoints at once. Reversed input is ordered rather than
     * rejected, which makes profile loading tolerant of hand-edited data.
     */
    public void setRange(double lower, double upper) {
        double first = snap(lower);
        double second = snap(upper);
        this.lower = Math.min(first, second);
        this.upper = Math.max(first, second);
    }

    public void reset() {
        this.lower = defaultValueLower;
        this.upper = defaultValueUpper;
    }

    /** The compact comma-separated form used by the profile JSON. */
    public String toProfileValue() {
        return Double.toString(lower) + "," + Double.toString(upper);
    }

    private double snap(double value) {
        if (Double.isNaN(value)) {
            return minValue;
        }
        if (value == Double.POSITIVE_INFINITY) {
            return maxValue;
        }
        if (value == Double.NEGATIVE_INFINITY) {
            return minValue;
        }
        double bounded = Math.max(minValue, Math.min(maxValue, value));
        double steps = 1.0D / interval;
        double rounded = Math.round(bounded * steps) / steps;
        BigDecimal clean = BigDecimal.valueOf(rounded).setScale(4, RoundingMode.HALF_UP);
        return Math.max(minValue, Math.min(maxValue, clean.doubleValue()));
    }

    private static double finite(double value, double fallback) {
        return Double.isNaN(value) || Double.isInfinite(value) ? fallback : value;
    }

    @Override
    public void loadProfile(JsonObject data) {
        String key = getProfileKey();
        if (!data.has(key) || !data.get(key).isJsonPrimitive()) {
            return;
        }
        String raw;
        try {
            raw = data.get(key).getAsString();
        }
        catch (Exception ignored) {
            return;
        }
        if (raw == null) {
            return;
        }

        String[] parts = raw.split(",");
        if (parts.length != 2) {
            return;
        }
        try {
            double lowerValue = Double.parseDouble(parts[0].trim());
            double upperValue = Double.parseDouble(parts[1].trim());
            if (Double.isNaN(lowerValue) || Double.isInfinite(lowerValue)
                    || Double.isNaN(upperValue) || Double.isInfinite(upperValue)) {
                return;
            }
            setRange(lowerValue, upperValue);
        }
        catch (NumberFormatException ignored) {
        }
    }
}
