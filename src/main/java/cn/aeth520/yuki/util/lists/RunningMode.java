package cn.aeth520.yuki.util.lists;

import cn.aeth520.yuki.state.util.Pair;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;

/**
 * Tracks the most frequently occurring value in a sliding window of samples.
 *
 * <p>Rotation analysis needs the dominant divisor the client is snapping to. Values that differ by
 * less than {@link #CLUSTER_TOLERANCE} are treated as the same value, so floating-point noise from
 * the client does not split one divisor into a dozen near-identical buckets. The window is bounded:
 * adding past capacity drops the oldest sample and decrements its bucket, keeping the counts in
 * step with the window.
 */
public final class RunningMode {

    /** Values closer than this are considered the same observation. */
    private static final double CLUSTER_TOLERANCE = 1e-3;

    private final int maxSize;
    private final Deque<Double> window;
    private final Map<Double, Integer> counts;

    public RunningMode(int maxSize) {
        if (maxSize <= 0) throw new IllegalArgumentException("window size must be positive: " + maxSize);
        this.maxSize = maxSize;
        this.window = new ArrayDeque<>(maxSize);
        this.counts = new HashMap<>();
    }

    public int getMaxSize() {
        return maxSize;
    }

    public int size() {
        return window.size();
    }

    public void add(double value) {
        if (window.size() >= maxSize) {
            removeOldest();
        }

        Double bucket = findBucket(value);
        if (bucket == null) {
            bucket = value;
            counts.put(bucket, 0);
        }
        counts.merge(bucket, 1, Integer::sum);
        window.addLast(bucket);
    }

    /** The most frequent value and how many times it occurred, or {@code (null, 0)} when empty. */
    public Pair<Double, Integer> getMode() {
        Double mode = null;
        int frequency = 0;
        for (Map.Entry<Double, Integer> entry : counts.entrySet()) {
            if (entry.getValue() > frequency) {
                frequency = entry.getValue();
                mode = entry.getKey();
            }
        }
        return new Pair<>(mode, frequency);
    }

    private Double findBucket(double value) {
        for (Double existing : counts.keySet()) {
            if (Math.abs(existing - value) < CLUSTER_TOLERANCE) {
                return existing;
            }
        }
        return null;
    }

    private void removeOldest() {
        Double oldest = window.pollFirst();
        if (oldest == null) return;

        int remaining = counts.getOrDefault(oldest, 0) - 1;
        if (remaining <= 0) {
            counts.remove(oldest);
        } else {
            counts.put(oldest, remaining);
        }
    }
}
