package keystrokesmod.utility;

/**
 * Exact rolling-window click counter.
 *
 * <p>Timestamps are supplied by the caller (normally {@link System#nanoTime()})
 * and are expected in non-decreasing order. {@link #count(long)} drops every
 * click that has left the window, so the result is the exact number of clicks
 * in the trailing window rather than a per-tick approximation.</p>
 *
 * <p>The buffer never allocates after construction, which keeps click
 * reporting out of the render path's garbage.</p>
 */
public final class CpsTracker {
    private final long windowNanos;
    private final long[] timestamps;
    private int head;
    private int size;

    public CpsTracker(int capacity, long windowNanos) {
        if (capacity < 1) {
            throw new IllegalArgumentException("capacity must be at least 1");
        }
        if (windowNanos < 1L) {
            throw new IllegalArgumentException("windowNanos must be at least 1");
        }
        this.timestamps = new long[capacity];
        this.windowNanos = windowNanos;
    }

    /** Records one click that happened at {@code timeNanos}. */
    public void add(long timeNanos) {
        if (size == timestamps.length) {
            // Only reachable with a sustained click rate above the buffer size.
            // Dropping the oldest sample keeps the newest window intact.
            head = (head + 1) % timestamps.length;
            size--;
        }
        int tail = (head + size) % timestamps.length;
        timestamps[tail] = timeNanos;
        size++;
    }

    /**
     * Returns how many recorded clicks are still inside the window ending at
     * {@code nowNanos}. Old samples are pruned, so repeated calls are cheap.
     */
    public int count(long nowNanos) {
        long cutoff = nowNanos - windowNanos;
        while (size > 0 && timestamps[head] <= cutoff) {
            head = (head + 1) % timestamps.length;
            size--;
        }
        return size;
    }

    public void clear() {
        head = 0;
        size = 0;
    }
}
