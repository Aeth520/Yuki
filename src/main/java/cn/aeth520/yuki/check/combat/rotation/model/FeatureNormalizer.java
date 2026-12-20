package cn.aeth520.yuki.check.combat.rotation.model;

import cn.aeth520.yuki.math.MathUtil;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Standardises raw feature values against a rolling per-feature window.
 *
 * <p>Each feature keeps its own bounded window of recent raw values. On every call the new value
 * is appended and returned as a z-score relative to that window, so downstream model inference
 * compares like with like even when features have wildly different units. A window that is still
 * warming up (fewer than two samples) or effectively constant returns {@code 0.0} rather than
 * dividing by a near-zero standard deviation.
 */
public final class FeatureNormalizer {

    private static final double MIN_STD = 1e-6;

    private final int featureCount;
    private final int windowSize;
    private final Deque<Double>[] windows;

    @SuppressWarnings("unchecked")
    public FeatureNormalizer(int featureCount, int windowSize) {
        this.featureCount = featureCount;
        this.windowSize = windowSize;
        this.windows = new Deque[featureCount];
        for (int i = 0; i < featureCount; i++) {
            windows[i] = new ArrayDeque<>(windowSize);
        }
    }

    public double[] normalize(FeatureVector vector) {
        double[] raw = vector.toArray();
        double[] normalized = new double[featureCount];
        for (int i = 0; i < featureCount; i++) {
            Deque<Double> window = windows[i];
            window.addLast(raw[i]);
            while (window.size() > windowSize) {
                window.removeFirst();
            }
            normalized[i] = zScore(window, raw[i]);
        }
        return normalized;
    }

    private double zScore(Deque<Double> window, double value) {
        if (window.size() < 2) return 0.0;
        double mean = MathUtil.mean(window);
        double std = MathUtil.stdDev(window, mean);
        return std > MIN_STD ? (value - mean) / std : 0.0;
    }

    public int sampleCount() {
        return windows[0].size();
    }

    public void reset() {
        for (Deque<Double> window : windows) {
            window.clear();
        }
    }

    public int getFeatureCount() {
        return featureCount;
    }

    public int getWindowSize() {
        return windowSize;
    }
}
