package cn.aeth520.yuki.check.combat.rotation;

import cn.aeth520.yuki.Yuki;
import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.RotationCheck;
import cn.aeth520.yuki.check.util.exempts.types.ExemptType;
import cn.aeth520.yuki.math.MathUtil;
import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.protocol.nms.vec.Vec2d;
import cn.aeth520.yuki.protocol.nms.vec.Vec2f;
import cn.aeth520.yuki.protocol.nms.vec.Vec2i;
import cn.aeth520.yuki.state.util.Pair;
import cn.aeth520.yuki.util.update.RotationUpdate;

import com.github.retrooper.packetevents.protocol.entity.type.EntityTypes;
import org.bukkit.Bukkit;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.stream.Collectors;

/**
 * Rotation entropy spiking above the human input range.
 */
@CheckData(
        name = "RotationEntropySpike",
        type = CheckType.ANALYSIS,
        configName = "RotationEntropySpike",
        description = "Rotation entropy spiking above the human input range",
        decay = 0.85,
        experimental = true
)
public final class RotationEntropySpike extends Check implements RotationCheck {
    private final List<Vec2f> rawRotations;
    private final List<Vec2i> normalizedRotations;
    private final List<Vec2d> kireikoGeneric;
    private long lastSpikeTime = 0;
    private int smallSpikeCount = 0;
    private List<Double> historySpikes;
    private double oldShannonYaw, oldShannonPitch;

    private int stabilityCheckCounter = 0;

    private double bufferStability;
    private double bufferVariation;
    private double bufferRatio;
    private double bufferChange;
    private double bufferLowCombo;

    private double bufferDistinct;
    private double bufferSpikes;
    private double bufferSpikesStd;
    private double bufferSpikesRatio;
    private double bufferSpikesRule;
    private double bufferSpikesRapid;
    private double bufferSpikesMega;
    private double bufferSpikesVariance;
    private double bufferSpikesOutlier;
    private double bufferSpikesDenseSmall;
    private double bufferSpikesStability;
    private double bufferMicroSpikes;

    public RotationEntropySpike(PlayerSession player) {
        super(player);
        this.rawRotations = new CopyOnWriteArrayList<>();
        this.normalizedRotations = new CopyOnWriteArrayList<>();
        this.kireikoGeneric = new CopyOnWriteArrayList<>();
        this.historySpikes = new ArrayList<>(5);
        this.oldShannonYaw = 0;
        this.oldShannonPitch = 0;
    }

    @Override
    public void process(RotationUpdate update) {
        if (!isInCombat() || hasExemptions() || !shouldModifyPackets()) {
            decayAllBuffers(0.95, 0.3);
            rawRotations.clear();
            normalizedRotations.clear();
            return;
        }

        if (player.getTarget() == null) {
            return;
        }

        if (hasExemptions()) {
            decayAllBuffers(0.95, 0.3);
            rawRotations.clear();
            normalizedRotations.clear();
            return;
        }

        if (player.standTicks > 5) {
            decayAllBuffers(0.85, 0.15);
            rawRotations.clear();
            normalizedRotations.clear();
        }

        if (player.getTarget() == null) {
            return;
        }

        Vec2f delta = update.getDelta();
        rawRotations.add(delta);

        double gcdValue = MathUtil.getGCDValue(0.5d) * 3;
        normalizedRotations.add(new Vec2i((int) (delta.getX() / gcdValue), (int) (delta.getY() / gcdValue)));

        if (normalizedRotations.size() >= 10) {
            checkSpikes();
        }
        if (rawRotations.size() >= 10) {
            checkRaw(update);
        }
    }

    private void checkRaw(RotationUpdate update) {
        if (update.isCinematicLocked()) {
            rawRotations.clear();
            return;
        }

        List<Float> xList = new ArrayList<>();
        List<Float> yList = new ArrayList<>();
        for (Vec2f vec : rawRotations) {
            xList.add(vec.getX());
            yList.add(vec.getY());
        }

        final int sens = player.calculateSensitivity();
        final int sensTemp = update.getProcessor().totalSensitivityClient;
        final double avgYaw = MathUtil.getAverage(xList);
        final int distinctX = MathUtil.getDistinct(xList);
        final double shannonYaw = MathUtil.getShannonEntropy(xList);
        final double shannonPitch = MathUtil.getShannonEntropy(yList);
        final boolean invalidSensitivity = sens < 50;
        final boolean validSensitivity = sens >= 60 && sens <= 150 && sensTemp >= 60 && sensTemp < 150;
        final double deltaYaw = Math.abs(shannonYaw - oldShannonYaw);
        final double deltaPitch = Math.abs(shannonPitch - oldShannonPitch);

        if (validSensitivity && deltaYaw < 0.00015 && deltaPitch < 0.00015) {
            bufferStability = modifyBuffer(bufferStability, (shannonYaw > 3.0 && shannonPitch > 2.8) ? 0.8 : 1.2);
            if (bufferStability > 25.0) {
                if (alert("(Stability)\nsy= " + String.format("%.3f", shannonYaw) + "\npd= " + String.format("%.5f", Math.abs(shannonPitch - oldShannonPitch)) + "\nyd= " + String.format("%.5f", Math.abs(shannonYaw - oldShannonYaw)))) {
                    decayBuffer(bufferStability, 0.84, 0.25);
                    player.mitigateDamage();
                }
            } else {
                bufferStability *= 0.98;
            }
        }

        if (deltaYaw < 0.005 && shannonPitch < 0.1 && player.isOnGround()) {
            bufferChange = modifyBuffer(bufferChange, player.isSprinting() ? 1.3 : 0.9);
            if (bufferChange > 6) {
                if (reportViolation("(Change)\nsy= " + String.format("%.3f", shannonYaw))) {
                    bufferChange = decayBuffer(bufferChange, 0.85, 0.35);
                    player.mitigateDamage();
                }
            }
        }

        if (!invalidSensitivity) {
            if (shannonYaw > 3.1 && shannonPitch < 2.0 && player.getPitch() < 37.5 && avgYaw > 0.085) {
                bufferLowCombo = modifyBuffer(bufferLowCombo, 0.5);
                if (bufferLowCombo > 5.0) {
                    if (reportViolation(String.format("(LowCombo)\nsy= %.3f\nsp= %.3f", shannonYaw, shannonPitch) + "\nv= " + validSensitivity)) {
                        player.mitigateDamage();
                        decayBuffer(bufferLowCombo, 0.85, 0.25);
                    }
                } else {
                    decayBuffer(bufferLowCombo, 1.0, 0.15);
                }
            }

            double entropyRatio = shannonYaw / (shannonPitch + 1e-5);
            boolean isLowPitchSpike = shannonPitch < 1.8 && shannonYaw > 2.9;
            if ((entropyRatio > 1.7 || entropyRatio < 0.45) && !isLowPitchSpike) {
                double sensFactor = 1.0 + (100 - Math.min(sens, 100)) * 0.015;
                bufferRatio = modifyBuffer(bufferRatio, 1.1 * sensFactor);
                if (bufferRatio > 3.0) {
                    if (reportViolation(String.format("(Ratio)\nr= %.2f\nsy= %.3f\nsp= %.3f\nsens= %d", entropyRatio, shannonYaw, shannonPitch, sens))) {
                        bufferRatio = modifyBuffer(bufferRatio, -0.5);
                        player.mitigateDamage();
                    }
                } else {
                    decayBuffer(bufferRatio, 0.95, 0.15);
                }
            }

            if ((shannonYaw - oldShannonYaw) * (shannonPitch - oldShannonPitch) < -0.18 && Math.abs(shannonYaw - oldShannonYaw) > 0.25 && Math.abs(shannonPitch - oldShannonPitch) > 0.25) {
                bufferVariation = modifyBuffer(bufferVariation, (shannonYaw > 2.9 || shannonPitch > 2.8) ? 1.4 : 1.0);
                if (bufferVariation > 6.5) {
                    if (reportViolation(String.format("(Backward)\ny= %.3f\np= %.3f\nsy= %.3f\nsp= %.3f", deltaYaw, deltaPitch, shannonYaw, shannonPitch))) {
                        bufferVariation *= 0.7;
                        player.mitigateDamage();
                    }
                }
            }
        }

        if (distinctX < 8 && Math.abs(MathUtil.getAverage(xList)) > 2.5) {
            bufferDistinct = modifyBuffer(bufferDistinct, 1.7);
            if (bufferDistinct >= 4.0) {
                if (reportViolation("(Distinct)\ndistinct= " + distinctX + "\navg=" + MathUtil.getAverage(xList))) {
                    if (bufferDistinct >= 6) player.mitigateDamage();
                    bufferDistinct = modifyBuffer(bufferDistinct, -0.35);
                }
            }
        } else {
            bufferDistinct = modifyBuffer(bufferDistinct, -0.08);
        }

        oldShannonYaw = shannonYaw;
        oldShannonPitch = shannonPitch;
        rawRotations.clear();
    }

    private void checkSpikes() {
        List<Integer> gcdYaw = new ArrayList<>();
        List<Integer> gcdPitch = new ArrayList<>();
        for (Vec2i vec : normalizedRotations) {
            gcdYaw.add(vec.getX());
            gcdPitch.add(vec.getY());
        }
        normalizedRotations.clear();
        if (gcdYaw.isEmpty()) {
            return;
        }

        final Pair<List<Double>, List<Double>> yawOutliers = MathUtil.getOutliers(gcdYaw);
        final List<Double> yawOutY = yawOutliers.second();

        double currentMax = Math.max(Math.abs(MathUtil.getMax(yawOutY)), Math.abs(MathUtil.getMin(yawOutY)));
        double currentMin = Math.min(Math.abs(MathUtil.getMax(yawOutY)), Math.abs(MathUtil.getMin(yawOutY)));

        Vec2d kireikoVec = new Vec2d(MathUtil.getKireikoGeneric(gcdYaw), MathUtil.getKireikoGeneric(gcdPitch));
        kireikoGeneric.add(kireikoVec);
        if (kireikoGeneric.size() >= 7) {
            List<Double> kireikoX = new ArrayList<>();
            List<Double> kireikoY = new ArrayList<>();
            for (Vec2d vec : kireikoGeneric) {
                kireikoX.add(vec.getX());
                kireikoY.add(vec.getY());
            }

            double stdDevX = MathUtil.stdDev(kireikoX);
            final double spikeMax = MathUtil.getMax(kireikoX);

            if (stdDevX > 5 && stdDevX < 22 && spikeMax < 50) {
                bufferSpikesRule = modifyBuffer(bufferSpikesRule, MathUtil.getAverage(kireikoX) < 6.0 ? 0 : (stdDevX < 10 ? 1.5 : 1.0));
                if (bufferSpikesRule > 7.0) {
                    if (alert("(Spike Rule) \nstdDevX=" + (int) stdDevX)) {
                        player.mitigateDamage();
                        Bukkit.getScheduler().runTaskLaterAsynchronously(Yuki.getInstance(), (Runnable) player::mitigateDamage, 20L);
                    }
                }
            }
        }

        if (historySpikes.size() >= 15) {
            historySpikes = new ArrayList<>(historySpikes.subList(Math.max(0, historySpikes.size() - 14), historySpikes.size()));
        }
        historySpikes.add(currentMax);

        if (currentMax > 35 && currentMax < 65) {
            smallSpikeCount = Math.min(smallSpikeCount + 1, 5);
        } else {
            smallSpikeCount = Math.max(0, smallSpikeCount - 2);
        }
        if (smallSpikeCount >= 3) {
            bufferSpikesDenseSmall = modifyBuffer(bufferSpikesDenseSmall, 1.3);
            if (bufferSpikesDenseSmall > 5.2) {
                if (reportViolation("(Dense Small)\ncount= " + smallSpikeCount)) {
                    player.mitigateDamage();
                    decayBuffer(bufferSpikesDenseSmall, 0.75, 0.25);
                }
            } else {
                decayBuffer(bufferSpikesDenseSmall, 0.95, 0.25);
            }
            smallSpikeCount = 0;
        }

        if (gcdYaw.size() > 8) {
            List<Double> recentEight = gcdYaw.stream().skip(gcdYaw.size() - 8).map(Integer::doubleValue).collect(Collectors.toList());
            double microEntropy = MathUtil.getMicroChangeEntropy(recentEight);
            double avgChange = MathUtil.getAverage(recentEight);

            if (microEntropy < 0.8 && avgChange > 28 && currentMax < 45 && MathUtil.getMax(recentEight) - MathUtil.getMin(recentEight) > 60) {
                bufferMicroSpikes = modifyBuffer(bufferMicroSpikes, 1.8);
                if (bufferMicroSpikes > 3.5) {
                    reportViolation("(Micro Spike)\nentropy=" + String.format("%.2f", microEntropy));
                }
            } else {
                decayBuffer(bufferMicroSpikes, 0.9, 0.2);
            }
        }

        if (gcdYaw.size() > 15 && stabilityCheckCounter++ % 3 == 0) {
            double stability = MathUtil.getStabilityIndex(gcdYaw);
            if (stability < 0.4 && currentMax > 45) {
                bufferSpikesStability = modifyBuffer(bufferSpikesStability, 1.6);
                if (bufferSpikesStability > 3.8) {
                    if (reportViolation("(Stability)\nstability= " + String.format("%.2f", stability))) {
                        player.mitigateDamage();
                        decayBuffer(bufferSpikesStability, 0.75, 0.25);
                    }
                } else {
                    decayBuffer(bufferSpikesStability, 0.95, 0.25);
                }
            }
        }

        double varianceX = MathUtil.getVariance(gcdYaw);
        double varianceY = MathUtil.getVariance(gcdPitch);
        double minVar = Math.min(varianceX, varianceY);
        double maxVar = Math.max(varianceX, varianceY);
        if (minVar < 0.09 && maxVar > 35 && MathUtil.getMin(gcdPitch) != 0.0) {
            bufferSpikesVariance = modifyBuffer(bufferSpikesVariance, 1.0);
            if (bufferSpikesVariance > 2.5) {
                if (reportViolation("(Variance)\nminVar= " + minVar + "\nmaxVar= " + maxVar + "\nminGcdPitch= " + MathUtil.getMin(gcdPitch))) {
                    decayBufferOrViolations();
                    player.mitigateDamage();
                }
            }
        } else {
            bufferSpikesVariance = modifyBuffer(bufferSpikesVariance, -0.4);
        }

        if (!yawOutY.isEmpty() && yawOutY.size() < 4) {
            if (currentMax > 150 && player.getRotateProcessor().getDeltaYaw() < 25) {
                bufferSpikesMega = modifyBuffer(bufferSpikesMega, 2.0);
                if (bufferSpikesMega > 5.5) {
                    if (alert("(Mega Spike)\nval= " + currentMax)) {
                        player.mitigateDamage();
                        decayBuffer(bufferSpikesMega, 0.75, 0.25);
                    }
                } else {
                    decayBuffer(bufferSpikesMega, 0.95, 0.15);
                }
            }

            if (currentMax > 60 && currentMax <= 150) {
                if (lastSpikeTime != 0 && time() - lastSpikeTime < 1200) {
                    bufferSpikesRapid = modifyBuffer(bufferSpikesRapid, 1.8);
                    if (bufferSpikesRapid > 3.5) {
                        if (reportViolation("(Rapid Spikes)\ncount= " + yawOutY.size())) {
                            player.mitigateDamage();
                            decayBuffer(bufferSpikesRapid, 0.85, 0.25);
                        }
                    } else {
                        decayBuffer(bufferSpikesRapid, 0.95, 0.15);
                    }
                    lastSpikeTime = time();
                }

                if (currentMin > 10 && currentMax / currentMin > 3.5) {
                    bufferSpikesRatio = modifyBuffer(bufferSpikesRatio, 1.2);
                    if (bufferSpikesRatio > 4.2) {
                        if (reportViolation("(Ratio Spike)\nmax/min= " + (currentMax / currentMin))) {
                            player.mitigateDamage();
                            decayBuffer(bufferSpikesRatio, 0.85, 0.25);
                        }
                    } else {
                        decayBuffer(bufferSpikesRatio, 0.95, 0.15);
                    }
                }
            }

            if (gcdYaw.size() > 10) {
                double rollingStd = MathUtil.getRollingStdDev(gcdYaw, 5);
                if (rollingStd > 45 && MathUtil.getAverage(gcdYaw) < 30) {
                    bufferSpikesStd = modifyBuffer(bufferSpikesStd, 1.5);
                    if (bufferSpikesStd > 3.0) {
                        if (reportViolation("(Std Surge)\nstd= " + rollingStd)) {
                            player.mitigateDamage();
                            decayBuffer(bufferSpikesStd, 0.85, 0.25);
                        }
                    } else {
                        decayBuffer(bufferSpikesStd, 0.95, 0.15);
                    }
                }
            }

            if (player.getRotateProcessor().getDeltaYaw() < 25) {
                double outlierMax = Math.max(Math.abs(MathUtil.getMax(yawOutY)), Math.abs(MathUtil.getMin(yawOutY)));
                double outlierMin = Math.min(Math.abs(MathUtil.getMax(yawOutY)), Math.abs(MathUtil.getMin(yawOutY)));

                // A single dominant outlier that dwarfs the opposite side, or a cluster whose spread
                // collapses to one value: both shapes are produced by snapping to a fixed step
                boolean collapsed = outlierMax > 55 && outlierMin == outlierMax;
                boolean lopsided = outlierMax > 60 && outlierMin < outlierMax / 3;
                if (collapsed || lopsided) {
                    bufferSpikesOutlier = modifyBuffer(bufferSpikesOutlier, 1.45);
                    if (bufferSpikesOutlier > 4.0) {
                        if (alert("(Spike Rough) \nOutX= " + yawOutliers.first())) {
                            bufferSpikesOutlier = modifyBuffer(bufferSpikesOutlier, -0.45);
                        }
                    }
                }
            }
        } else {
            bufferSpikesOutlier = modifyBuffer(bufferSpikesOutlier, -0.35);
        }
    }

    private boolean isInCombat() {
        return player.hasAttackedSince(800L);
    }

    private boolean hasExemptions() {
        return isExempt(ExemptType.TELEPORT, ExemptType.SERVER_SENT_PULLBACK, ExemptType.SERVER_SENT_ROTATE, ExemptType.ELYTRA_FLYING, ExemptType.VEHICLE) || player.packetState.horseInteractCausedForcedRotation || player.getTarget().getType() != EntityTypes.PLAYER || (player.getLastTarget() != null && !player.getTarget().getUuid().equals(player.getLastTarget().getUuid()));
    }

    private void decayAllBuffers(double factor, double threshold) {
        bufferSpikesOutlier = decayBuffer(bufferSpikesOutlier, factor, threshold);
        bufferStability = decayBuffer(bufferStability, factor, threshold);
        bufferVariation = decayBuffer(bufferVariation, factor, threshold);
        bufferRatio = decayBuffer(bufferRatio, factor, threshold);
        bufferChange = decayBuffer(bufferChange, factor, threshold);
        bufferLowCombo = decayBuffer(bufferLowCombo, factor, threshold);

        bufferDistinct = decayBuffer(bufferDistinct, factor, threshold);
        bufferSpikes = decayBuffer(bufferSpikes, factor, threshold);
        bufferSpikesStd = decayBuffer(bufferSpikesStd, factor, threshold);
        bufferSpikesRatio = decayBuffer(bufferSpikesRatio, factor, threshold);
        bufferSpikesRule = decayBuffer(bufferSpikesRule, factor, threshold);
        bufferSpikesRapid = decayBuffer(bufferSpikesRapid, factor, threshold);
        bufferSpikesMega = decayBuffer(bufferSpikesMega, factor, threshold);
        bufferSpikesVariance = decayBuffer(bufferSpikesVariance, factor, threshold);
        bufferMicroSpikes = decayBuffer(bufferMicroSpikes, factor, threshold);
        decayViolations();
    }

    private double decayBuffer(double buffer, double factor, double threshold) {
        buffer *= factor;
        if (buffer < threshold) {
            buffer = 0;
        }
        return buffer;
    }

    private double modifyBuffer(double buffer, double amount) {
        buffer += amount;
        return Math.max(buffer, 0);
    }
}
