package cn.aeth520.yuki.check.combat.rotation.strategy;

import cn.aeth520.yuki.check.util.rotation.DetectionContext;
import cn.aeth520.yuki.check.util.rotation.StatisticalDetectionStrategy;
import cn.aeth520.yuki.check.util.rotation.entity.Rotation;
import cn.aeth520.yuki.player.PlayerSession;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Queue;

public class RotationPathAnalysis implements StatisticalDetectionStrategy {
    private final Queue<Rotation> rotationSamples = new ArrayDeque<>();
    float buffer = 0;

    @Override
    public void detect(PlayerSession profile, DetectionContext context) {
        rotationSamples.add(new Rotation(
                context.getDeltaYaw(),
                context.getDeltaPitch()
        ));

        if (rotationSamples.size() < 20) return;

        double smoothness = calculateSmoothness();
        double linearity = calculateLinearity();
        if (linearity > 0.7 && smoothness < -0.2) {
            buffer++;
            if (buffer > 13) {
                buffer--;
                context.flagDetection(this, String.format("Linearity Rotation, s=%.2f, l=%.2f", smoothness, linearity));
            }
        } else {
            buffer -= 2f;
            if (buffer < 0) {
                buffer = 0;
            }
        }
        if (smoothness > 0.85 && linearity > 0.9) {
            context.flagDetection(this, String.format("Invalid Path, s=%.2f, l=%.2f", smoothness, linearity));
        }

        rotationSamples.poll();
    }

    private double calculateSmoothness() {
        List<Double> accelerations = new ArrayList<>();
        Rotation prev = null;
        Rotation prevPrev = null;

        for (Rotation current : rotationSamples) {
            if (prev != null && prevPrev != null) {
                double accelYaw = current.getYaw() - 2 * prev.getYaw() + prevPrev.getYaw();
                double accelPitch = current.getPitch() - 2 * prev.getPitch() + prevPrev.getPitch();
                accelerations.add(Math.sqrt(accelYaw * accelYaw + accelPitch * accelPitch));
            }
            prevPrev = prev;
            prev = current;
        }

        return 1 - (calculateStdDev(accelerations) / calculateMean(accelerations));
    }

    private double calculateLinearity() {
        List<Double> x = new ArrayList<>();
        List<Double> y = new ArrayList<>();
        long startTime = 0;
        if (rotationSamples.peek() != null) {
            startTime = rotationSamples.peek().getTimestamp();
        }
        for (Rotation rot : rotationSamples) {
            x.add((double) (rot.getTimestamp() - startTime));
            y.add(Math.sqrt(rot.getYaw() * rot.getYaw() + rot.getPitch() * rot.getPitch()));
        }
        double n = x.size();
        double sumX = calculateMean(x) * n;
        double sumY = calculateMean(y) * n;
        double sumXY = 0, sumXSquared = 0;
        for (int i = 0; i < x.size(); i++) {
            sumXY += x.get(i) * y.get(i);
            sumXSquared += x.get(i) * x.get(i);
        }
        double slope = (n * sumXY - sumX * sumY) / (n * sumXSquared - sumX * sumX);
        double intercept = (sumY - slope * sumX) / n;
        double ssTot = 0, ssRes = 0;
        double meanY = sumY / n;
        for (int i = 0; i < x.size(); i++) {
            double pred = slope * x.get(i) + intercept;
            ssTot += Math.pow(y.get(i) - meanY, 2);
            ssRes += Math.pow(y.get(i) - pred, 2);
        }
        return 1 - (ssRes / ssTot);
    }

    @Override
    public String getCheckName() {
        return "Aim Path Analysis";
    }

    @Override
    public void changeTarget() {
    }

    @Override
    public void reset() {
        rotationSamples.clear();
    }
}
