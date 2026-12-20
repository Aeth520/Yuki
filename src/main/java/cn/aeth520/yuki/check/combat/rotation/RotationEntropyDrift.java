package cn.aeth520.yuki.check.combat.rotation;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.RotationCheck;
import cn.aeth520.yuki.check.util.exempts.types.ExemptType;
import cn.aeth520.yuki.check.util.processor.rotateprocessor.RotateProcessor;
import cn.aeth520.yuki.math.MathUtil;
import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.protocol.nms.vec.Vec2f;
import cn.aeth520.yuki.util.time.Watch;
import cn.aeth520.yuki.util.update.RotationUpdate;

import com.github.retrooper.packetevents.protocol.entity.type.EntityTypes;
import lombok.Setter;

import java.util.*;

/**
 * Rotation entropy drifting below the human input range.
 */
@CheckData(
        name = "RotationEntropyDrift",
        type = CheckType.ANALYSIS,
        configName = "RotationEntropyDrift",
        description = "Rotation entropy drifting below the human input range",
        decay = 0.85,
        experimental = true
)
public class RotationEntropyDrift extends Check implements RotationCheck {
    private static final long COMBAT_COOLDOWN_MS = 100;
    private final Watch timer = new Watch();
    private final List<Double> kurtosisHistory = new ArrayList<>();
    private final List<Float> yawEntropyHist = new ArrayList<>(), pitchEntropyHist = new ArrayList<>();
    private final List<Integer> dYHistory = new ArrayList<>(10);
    private List<Vec2f> rotation = new ArrayList<>();
    int counter = 0;
    private long lastFlag;
    private long lastConsistencyFlag;
    private long lastDriftFlag;
    private long lastOffsetFlag;
    private double kurtosisBuffer;
    private double basicVarianceBuffer;
    private double basicConsistencyBuffer;
    private double entropyBuffer;
    @Setter
    private List<Vec2f> rotations;
    private long lastCombatEndTime = 0;
    private long lastCombatTime = 0;

    public RotationEntropyDrift(PlayerSession player) {
        super(player);
    }

    @Override
    public void process(RotationUpdate rotationUpdate) {
        if (!player.hasAttackedSince(1400L)) {
            rotation.clear();
            return;
        }

        if (player.getTarget() == null) {
            rotation.clear();
            return;
        }

        if (player.getTarget().getType() != EntityTypes.PLAYER) return;
        if (Math.abs(rotationUpdate.getTo().getPitch()) >= 89.9F) return;
        if (isExempt(ExemptType.TELEPORT, ExemptType.VEHICLE, ExemptType.SERVER_SENT_PULLBACK, ExemptType.ELYTRA_FLYING))
            return;

        rotation.add(rotationUpdate.getDelta());
        // Rotations grow without bound during long fights, so trim to 100 while still satisfying the
        // >= 80 analysis threshold
        if (rotation.size() > 120) {
            rotation.subList(0, rotation.size() - 100).clear();
        }

        if (player.calculateSensitivity() < 40) {
            rotation.clear();
            setRotations(null);
            return;
        }

        if (rotation.size() > 50) {
            setRotations(rotation);
            checkForAimbot(rotationUpdate.getProcessor(), rotationUpdate);
        }
    }

    public void checkForAimbot(RotateProcessor processor, RotationUpdate update) {
        if (rotations == null) {
            return;
        }

        if (rotations.size() < 80
                || !timer.hasTimeElapsed(400)
        ) return;
        timer.reset();

        List<Float> yaws = new ArrayList<>(rotations.size());
        List<Float> pitches = new ArrayList<>(rotations.size());

        for (Vec2f rot : rotations) {
            yaws.add(rot.getX());
            pitches.add(rot.getY());
        }

        float avgYaw = processor.getAvgYaw();
        float avgPitch = processor.getAvgPitch();
        float maxYaw = processor.getMaxYaw();
        float maxPitch = processor.getMaxPitch();
        double sens = player.calculateSensitivity();

        if (sens < 35) {
            rotations.clear();
            return;
        }

        checkBasicPatterns(avgYaw);

        if (rotations.size() > 50) {
            checkDKS(update, yaws, pitches, avgYaw, maxYaw, avgPitch, maxPitch);
            if (update.isCinematicLocked()) {
                rotations.clear();
                return;
            }
            if (sens > 48) {
                checkEntropyPatterns(yaws, pitches, avgYaw, avgPitch);
                checkAdvancedPatterns(yaws, avgYaw);
            }
        }
    }

    private double avgVar(List<Float> hist, double current) {
        double sum = 0;
        long count = 0;
        for (Float v : hist) {
            double abs = Math.abs(v - current);
            sum += abs;
            count++;
        }
        return count > 0 ? sum / count : 0;
    }

    private void checkEntropyPatterns(List<Float> yaws, List<Float> pitches, float avgYaw, float avgPitch) {
        double yawEnt = MathUtil.calculateNEntropy(yaws), pitchEnt = MathUtil.calculateNEntropy(pitches);
        double similarScore = Math.abs(yawEnt - pitchEnt);

        yawEntropyHist.add((float) yawEnt);
        pitchEntropyHist.add((float) pitchEnt);
        int ENTROPY_HISTORY = 7;
        if (yawEntropyHist.size() > ENTROPY_HISTORY) {
            yawEntropyHist.remove(0);
            pitchEntropyHist.remove(0);
        }

        if (yawEntropyHist.size() >= ENTROPY_HISTORY) {
            double yawVar = avgVar(yawEntropyHist, yawEnt);
            double pitchVar = avgVar(pitchEntropyHist, pitchEnt);

            boolean isSuspicious = false;
            String reason = "";

            if (similarScore > 3) {
                isSuspicious = true;
                reason = String.format("[H] ss= %.3f", similarScore);
            } else if (similarScore < 0.01 && similarScore != 0 && avgPitch > 1 && avgYaw > 1) {
                isSuspicious = true;
                reason = String.format("[L] ss= %.3f", similarScore);
            } else if (((yawEnt < 1.0 && pitchEnt > 2.0) || (pitchEnt < 1.0 && yawEnt > 2.0)) && avgYaw > 2 && avgPitch > 2 && (yawEnt >= 0.01 && pitchEnt >= 0.01)) {
                isSuspicious = true;
                reason = String.format("[LOS] y= %.3f\np= %.3f", yawEnt, pitchEnt);
            } else if (yawEnt < 0.5 && pitchEnt < 0.5 && yawVar < 0.1 && pitchVar < 0.1 && avgYaw > 2 && avgPitch > 2 && (yawEnt >= 0.01 && pitchEnt >= 0.01)) {
                isSuspicious = true;
                reason = String.format("[BLS] y=%.3f\np= %.3f", yawEnt, pitchEnt);
            }

            if (isSuspicious) {
                entropyBuffer = modifyBuffer(entropyBuffer, 1.0);
                if (entropyBuffer > 4) {
                    if (reportViolation("(Entropy)\nMain= " + reason + "\ny= " + yawEnt + "\npe= " + pitchEnt + "\nyv= " + yawVar + "\npv= " + pitchVar)) {
                        player.mitigateDamage();
                        entropyBuffer = decayBuffer(entropyBuffer, 0.95, 1.0);
                    }
                }
            } else {
                entropyBuffer = decayBuffer(entropyBuffer, 0.85, 1.5);
            }
        }
    }

    private void checkBasicPatterns(float avgYaw) {
        double var = variation(), cons = consistency();

        if (var < 0.08 && avgYaw > 1) {
            if (time() - lastFlag < 800L) {
                return;
            }
            basicVarianceBuffer = modifyBuffer(basicVarianceBuffer, 1.0);
            if (basicVarianceBuffer > 4) {
                if (reportViolation("(Basic)\nvar= " + var)) {
                    player.mitigateDamage();
                    basicVarianceBuffer = decayBuffer(basicVarianceBuffer, 0.75, 1.0);
                }
            }
            lastFlag = time();
        } else {
            basicVarianceBuffer = decayBuffer(basicVarianceBuffer, 0.85, 2.0);
        }
        if (cons > 0.85) {
            if (time() - lastConsistencyFlag < 500L) {
                return;
            }
            basicConsistencyBuffer = modifyBuffer(basicConsistencyBuffer, 1.0);
            if (basicConsistencyBuffer > 4) {
                if (reportViolation("(Basic)\nc= " + cons)) {
                    player.mitigateDamage();
                    basicConsistencyBuffer = decayBuffer(basicConsistencyBuffer, 0.75, 1.5);
                }
            }
            lastConsistencyFlag = time();
        } else {
            basicConsistencyBuffer = decayBuffer(basicConsistencyBuffer, 0.95, 2.0);
        }
    }

    private double calculateFourthKurtosis(List<Float> samples) {
        if (samples.size() < 10) return 0;

        double mean = MathUtil.getAverage(samples);
        double stdDev = stdDev(samples);
        if (stdDev < 0.01) return 0;

        double n = samples.size();
        double sum = 0;

        for (float value : samples) {
            double diff = (value - mean) / stdDev;
            sum += Math.pow(diff, 4);
        }

        double kurtosis = (n * (n + 1) * sum) / ((n - 1) * (n - 2) * (n - 3));
        kurtosis -= (3 * Math.pow(n - 1, 2)) / ((n - 2) * (n - 3));

        return kurtosis;
    }

    private boolean isLegitPattern(int dY, double kurtosis, double pearson, int spikes) {
        if (dY > 30 && dY < 80 &&
                Math.abs(kurtosis) < 3.0 &&
                pearson > 0.1 && pearson < 0.7) {
            return true;
        }

        if (kurtosis > 15 && kurtosisHistory.stream().noneMatch(k -> k > 10) &&
                dY > 20 && spikes < 15) {
            return true;
        }

        if (!dYHistory.isEmpty()) {
            double growthRate = (double) dY / dYHistory.get(dYHistory.size() - 1);
            return growthRate > 1.2 && growthRate < 2.5 &&
                    dY > 15 && kurtosis < 5.0;
        }

        return false;
    }

    private void checkDKS(RotationUpdate update, List<Float> yaws, List<Float> pitches, float avgYaw, float maxYaw, float avgPitch, float maxPitch) {
        if (time() - lastCombatEndTime < COMBAT_COOLDOWN_MS) {
            return;
        }

        int combatStarts = counter;

        int distinctYaw = distinct(yaws);
        int spikes = detectOutliers(yaws).size() + detectOutliers(pitches).size();
        double kurtosis = kurtosis(yaws), pearson = pearson(yaws, pitches);

        if (dYHistory.size() >= 10) {
            dYHistory.remove(0);
        }
        dYHistory.add(distinctYaw);

        double stillnessDuration = calculateStillnessDuration(update);
        double movementAfterStillness = calculateMovementAfterStillness();

        boolean isLegit = isLegitPattern(distinctYaw, kurtosis, pearson, spikes);

        boolean isSuspicious = false;
        String patternType = "Normal";
        if (!isLegit) {
            if (distinctYaw < 20 && kurtosis > 15 && pearson < 0.5 && avgYaw > 0.5) {
                isSuspicious = combatStarts > 1;
                patternType = "Pattern1";
            } else if (kurtosis > 4 && kurtosis < 15 && spikes > 15 && pearson < 0.3 && maxYaw < 30 && avgYaw > 0.5 && avgPitch > 0.5 && maxPitch < 5) {
                isSuspicious = spikes > 16;
                patternType = "Pattern2";
            } else if (kurtosis > 20 && kurtosisHistory.stream().anyMatch(k -> k > 15) && spikes > 90 && pearson < 0.475) {
                isSuspicious = kurtosisHistory.stream().filter(k -> k > 15).count() > 2;
                patternType = "Pattern3";
            }
        }

        if (isSuspicious) {
            double bufferIncrement = (combatStarts < 3 || movementAfterStillness > 0) ? 0.3 : 0.5;
            double bufferThreshold = combatStarts < 3 ? 1.7 : 1.5;

            buffer = modifyBuffer(buffer, bufferIncrement);

            if (time() - lastDriftFlag < 1000L) {
                return;
            }

            if (buffer >= bufferThreshold) {
                if (reportViolation("(Mix)\nt= " + patternType
                        + "\ndy= " + distinctYaw
                        + "\nk= " + kurtosis
                        + "\np= " + pearson
                        + "\ns= " + spikes
                        + "\nst= " + stillnessDuration
                        + "\nmas= " + movementAfterStillness
                        + "\nb= " + buffer)) {
                    player.mitigateDamage();
                }
                lastDriftFlag = time();
            }
        } else {
            buffer = decayBuffer(buffer, 0.2, 1.0);
        }

        if (player.hasAttackedSince(1200L)) {
            counter++;
            lastCombatTime = time();
        } else {
            lastCombatEndTime = time();
            if (time() - lastCombatTime > 5000) {
                counter = 0;
            }
        }

        kurtosisHistory.add(kurtosis);
        if (kurtosisHistory.size() > 10) kurtosisHistory.remove(0);
    }

    private double calculateStillnessDuration(RotationUpdate update) {
        long stillnessStart = -1;
        long currentTime = time();

        for (int i = rotations.size() - 1; i >= 0; i--) {
            Vec2f rot = rotations.get(i);
            if (Math.abs(rot.getX()) > 0.1 || Math.abs(rot.getY()) > 0.1) {
                break;
            }
            stillnessStart = update.getTick();
        }

        return stillnessStart == -1 ? 0 : currentTime - stillnessStart;
    }

    private double calculateMovementAfterStillness() {
        if (rotations.size() < 2) return 0;

        for (int i = 1; i < rotations.size(); i++) {
            Vec2f prev = rotations.get(i - 1);
            Vec2f curr = rotations.get(i);

            if (Math.abs(prev.getX()) < 0.1 && Math.abs(prev.getY()) < 0.1) {
                if (Math.abs(curr.getX()) >= 0.1 || Math.abs(curr.getY()) >= 0.1) {
                    return Math.sqrt(
                            Math.pow(curr.getX() - prev.getX(), 2) +
                                    Math.pow(curr.getY() - prev.getY(), 2)
                    );
                }
            }
        }

        return 0;
    }

    private void checkAdvancedPatterns(List<Float> yaws, float avgYaw) {
        double kurtosis = kurtosis(yaws);

        if (Math.abs(kurtosis) > 3.0) {
            kurtosisHistory.add(kurtosis);
            if (kurtosisHistory.size() > 15) kurtosisHistory.remove(0);
        }

        kurtosisHistory.add(kurtosis);
        if (kurtosisHistory.size() > 8) kurtosisHistory.remove(0);

        double fKurtosis = calculateFourthKurtosis(yaws);
        double absKurtosis = Math.abs(fKurtosis);

        double kurtosisThreshold = 15 + (10 * Math.log10(yaws.size()));

        if (absKurtosis > kurtosisThreshold) {
            int similarCount = countSimilarKurtosis(fKurtosis);
            if (similarCount > 2 && avgYaw > 5) {
                if (time() - lastOffsetFlag < 500L) {
                    return;
                }
                kurtosisBuffer = modifyBuffer(kurtosisBuffer, 2);
                if (kurtosisBuffer > 8) {
                    if (reportViolation("(Basic)\nk= " + kurtosis)) {
                        player.mitigateDamage();
                    }
                }
                lastOffsetFlag = time();
            }
        }

        if (absKurtosis > 1.0) {
            kurtosisHistory.add(fKurtosis);
            if (kurtosisHistory.size() > 12) kurtosisHistory.remove(0);
        }
    }

    private int countSimilarKurtosis(double currentKurtosis) {
        return (int) kurtosisHistory.stream().filter(k -> Math.abs(k - currentKurtosis) < 2.0).count();
    }

    private double modifyBuffer(double buffer, double amount) {
        return Math.max(0, buffer + amount);
    }

    private double decayBuffer(double buffer, double decay, double min) {
        return Math.max(min, buffer * decay);
    }

    private double variation() {
        double[] stats = rotations.stream()
                .filter(r -> Math.abs(r.getX()) >= 0.001 || Math.abs(r.getY()) >= 0.001)
                .collect(() -> new double[3], (a, r) -> {
                    a[0] += r.getX() + r.getY();
                    a[1] += Math.pow(r.getX(), 2) + Math.pow(r.getY(), 2);
                    a[2] += 2;
                }, (a, b) -> {
                    a[0] += b[0];
                    a[1] += b[1];
                    a[2] += b[2];
                });
        return stats[2] == 0 ? 0 : Math.sqrt((stats[1] / stats[2]) - Math.pow(stats[0] / stats[2], 2));
    }

    private double consistency() {
        Map<String, Integer> counts = new HashMap<>();
        int total = 0;
        int bound = rotations.size();
        for (int cursor = 1; cursor < bound; cursor++) {
            Vec2f prev = rotations.get(cursor - 1), curr = rotations.get(cursor);
            double yaw = Math.round((curr.getX() - prev.getX()) * 10) / 10.0;
            double pitch = Math.round((curr.getY() - prev.getY()) * 10) / 10.0;
            int changes = 0;
            if (Math.abs(yaw) >= 0.1) {
                counts.merge(String.valueOf(yaw), 1, Integer::sum);
                changes++;
            }
            if (Math.abs(pitch) >= 0.1) {
                counts.merge(String.valueOf(pitch), 1, Integer::sum);
                changes++;
            }
            int applyAsInt = changes;
            total += applyAsInt;
        }
        if (total == 0) {
            return 0;
        } else {
            boolean seen = false;
            Integer best = null;
            for (Integer i : counts.values()) {
                if (!seen || i > best) {
                    seen = true;
                    best = i;
                }
            }
            return (double) (seen ? best : 0) / total;
        }
    }

    private List<Double> detectOutliers(List<Float> data) {
        double mean = MathUtil.getAverage(data), std = stdDev(data);
        List<Double> list = new ArrayList<>();
        for (Float v : data) {
            double z = (Math.abs(v) - mean) / std;
            if (Math.abs(z) > (float) 1.0) {
                list.add(z);
            }
        }
        return list;
    }

    private int distinct(List<Float> data) {
        long count = 0L;
        Set<String> uniqueValues = new HashSet<>();
        for (Float v : data) {
            String format = String.format("%.2f", v);
            if (uniqueValues.add(format)) {
                count++;
            }
        }
        return (int) count;
    }

    private double kurtosis(List<Float> data) {
        double mean = MathUtil.getAverage(data), std = stdDev(data);
        if (std == 0) return 0;
        double sum = 0;
        long count = 0;
        for (Float v : data) {
            double pow = Math.pow((v - mean) / std, 4);
            sum += pow;
            count++;
        }
        return (count > 0 ? sum / count : 0) - 3;
    }

    private double pearson(List<Float> x, List<Float> y) {
        if (x.size() != y.size() || x.size() < 2) return 0;
        double meanX = MathUtil.getAverage(x), meanY = MathUtil.getAverage(y), cov = 0, varX = 0, varY = 0;
        // Deviations must be signed like the means they are subtracted from; pairing absolute
        // deviations with signed means corrupts the covariance
        for (int i = 0; i < x.size(); i++) {
            double dx = x.get(i) - meanX, dy = y.get(i) - meanY;
            cov += dx * dy;
            varX += dx * dx;
            varY += dy * dy;
        }
        return (varX == 0 || varY == 0) ? 0 : cov / (Math.sqrt(varX) * Math.sqrt(varY));
    }

    private double stdDev(List<Float> data) {
        double mean = MathUtil.getAverage(data);
        double sum = 0;
        long count = 0;
        for (Float v : data) {
            double pow = Math.pow(v - mean, 2);
            sum += pow;
            count++;
        }
        return Math.sqrt(count > 0 ? sum / count : 0);
    }

}
