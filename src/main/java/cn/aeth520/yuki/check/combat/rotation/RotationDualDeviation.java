package cn.aeth520.yuki.check.combat.rotation;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.RotationCheck;
import cn.aeth520.yuki.math.MathUtil;
import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.state.util.Pair;
import cn.aeth520.yuki.util.update.RotationUpdate;

import java.util.Deque;
import java.util.LinkedList;
import java.util.List;

/**
 * Deviation from the expected rotation on both axes at once.
 */
@CheckData(
        name = "RotationDualDeviation",
        type = CheckType.AIM,
        configName = "RotationDualDeviation",
        description = "Deviation from the expected rotation on both axes at once",
        decay = 0.75
)
public final class RotationDualDeviation extends Check implements RotationCheck {
    private final Deque<Float> samplesYaw;
    private final Deque<Float> samplesPitch;

    private double lastAverageYaw;
    private double lastAveragePitch;

    private double maxBuffer;

    public RotationDualDeviation(PlayerSession player) {
        super(player);
        lastAverageYaw = 0;
        lastAveragePitch = 0;
        samplesYaw = new LinkedList<>();
        samplesPitch = new LinkedList<>();
    }

    @Override
    public void process(RotationUpdate rotationUpdate) {
        final float deltaYaw = rotationUpdate.getProcessor().getDeltaYaw();
        final float deltaPitch = rotationUpdate.getProcessor().getDeltaPitch();

        final boolean attacking = player.hasAttackedSince(800L);

        if (deltaYaw == 0.0F || deltaPitch == 0.0F || deltaYaw > 30F || deltaPitch > 30F || !player.isMoving() || !attacking) {
            return;
        }

        samplesYaw.add(deltaYaw);
        samplesPitch.add(deltaPitch);

        if (samplesYaw.size() >= 20 && samplesPitch.size() >= 20) {
            final double deviationYaw = MathUtil.getStandardDeviation(samplesYaw);
            final double deviationPitch = MathUtil.getStandardDeviation(samplesPitch);

            final double averageYaw = MathUtil.getAverage(samplesYaw);
            final double averagePitch = MathUtil.getAverage(samplesPitch);

            final double differenceYaw = Math.abs(averageYaw - lastAverageYaw);
            final double differencePitch = Math.abs(averagePitch - lastAveragePitch);

            final Pair<List<Double>, List<Double>> outliersYaw = MathUtil.getOutliers(samplesYaw);
            final Pair<List<Double>, List<Double>> outliersPitch = MathUtil.getOutliers(samplesPitch);

            final int outlierCountYaw = outliersYaw.first().size() + outliersYaw.second().size();
            final int outlierCountPitch = outliersPitch.first().size() + outliersPitch.second().size();

            if (deviationYaw > 6.0 && deviationPitch > 6.0
                    && differenceYaw < 1.5 && differencePitch < 1.5
                    && outlierCountYaw < 15 && outlierCountPitch < 15) {
                buffer += 2.0;
                if (buffer > maxBuffer) {
                    if (reportViolation("devX= " + deviationYaw
                            + "\ndevY= " + deviationPitch
                            + "\nyDiff= " + differencePitch
                            + "\nxDiff= " + differenceYaw
                            + "\noX= " + outlierCountYaw
                            + "\noY= " + outlierCountPitch)) {
                        player.mitigateDamage();
                        buffer = 0;
                    }
                }
            } else {
                decayBufferOrViolations();
            }
            lastAverageYaw = averageYaw;
            lastAveragePitch = averagePitch;
            samplesYaw.clear();
            samplesPitch.clear();
        }
    }

    @Override
    public void reload() {
        super.reload();
        maxBuffer = getConfig().getDoubleElse(getConfigName() + ".buffer", 4);
    }
}
