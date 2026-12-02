package keystrokesmod.module;

import java.util.ArrayList;
import java.util.List;
import java.util.function.LongSupplier;

/** One named delay stream sampled from a module. */
public final class DelayStream {
    private final String label;
    private final String unit;
    private final List<Long> values;

    private DelayStream(String label, String unit, List<Long> values) {
        this.label = label;
        this.unit = unit;
        this.values = values;
    }

    /** Samples {@code count} values from the supplier and packages them. */
    public static DelayStream sample(String label, String unit, int count, LongSupplier supplier) {
        int sampleCount = Math.max(0, count);
        List<Long> values = new ArrayList<>(sampleCount);
        for (int i = 0; i < sampleCount; i++) {
            values.add(supplier.getAsLong());
        }
        return new DelayStream(label, unit, values);
    }

    public String getLabel() {
        return label;
    }

    public String getUnit() {
        return unit;
    }

    public List<Long> getValues() {
        return values;
    }
}
