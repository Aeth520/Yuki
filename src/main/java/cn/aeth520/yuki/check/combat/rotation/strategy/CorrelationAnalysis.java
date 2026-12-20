package cn.aeth520.yuki.check.combat.rotation.strategy;

import cn.aeth520.yuki.check.util.rotation.DetectionContext;
import cn.aeth520.yuki.check.util.rotation.StatisticalDetectionStrategy;
import cn.aeth520.yuki.player.PlayerSession;

import java.util.ArrayDeque;
import java.util.Queue;

public class CorrelationAnalysis implements StatisticalDetectionStrategy {
    private final Queue<Double> yawVelocities = new ArrayDeque<>(50);
    private final Queue<Double> pitchVelocities = new ArrayDeque<>(50);
    double buffer = 0;
    private long lastTime = 0;

    @Override
    public void detect(PlayerSession profile, DetectionContext context) {
        double deltaYaw = context.getDeltaYaw();
        double deltaPitch = context.getDeltaPitch();

        // Elapsed real time since the previous sample; the absolute wall clock is never a time delta
        long now = System.currentTimeMillis();
        long deltaTime = lastTime == 0 ? 50L : now - lastTime;
        lastTime = now;
        if (deltaTime <= 0) deltaTime = 50L;

        double yawVelocity = deltaYaw / (deltaTime / 1000.0);
        double pitchVelocity = deltaPitch / (deltaTime / 1000.0);

        yawVelocities.add(yawVelocity);
        pitchVelocities.add(pitchVelocity);

        if (yawVelocities.size() < 50) return;

        double correlation = calculateCorrelation(yawVelocities.toArray(new Double[0]), pitchVelocities.toArray(new Double[0]));
        double acc = Math.abs(correlation);
        if (acc < 0.2 && isFastMovement()) {
            if (buffer++ > 5)
                context.flagDetection(this, String.format("p=%.3f", correlation));
        } else {
            buffer -= 0.6;
        }

        yawVelocities.poll();
        pitchVelocities.poll();
    }

    private double calculateCorrelation(Double[] x, Double[] y) {
        double sumX = 0, sumY = 0, sumXY = 0;
        double sumXSquared = 0, sumYSquared = 0;
        int n = x.length;

        for (int i = 0; i < n; i++) {
            sumX += x[i];
            sumY += y[i];
            sumXY += x[i] * y[i];
            sumXSquared += x[i] * x[i];
            sumYSquared += y[i] * y[i];
        }

        double numerator = sumXY - (sumX * sumY / n);
        double denominator = Math.sqrt((sumXSquared - sumX * sumX / n) * (sumYSquared - sumY * sumY / n));

        return denominator == 0 ? 0 : numerator / denominator;
    }

    private boolean isFastMovement() {
        double maxYaw = 0;
        for (Double yaw : yawVelocities) {
            if (Math.abs(yaw) > maxYaw) {
                maxYaw = Math.abs(yaw);
            }
        }
        return maxYaw > 3;
    }

    @Override
    public String getCheckName() {
        return "Cross Axis";
    }

    @Override
    public void changeTarget() {
    }

    @Override
    public void reset() {
        yawVelocities.clear();
        pitchVelocities.clear();
    }
}
