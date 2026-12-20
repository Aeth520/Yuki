package cn.aeth520.yuki.check.combat.rotation;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.RotationCheck;
import cn.aeth520.yuki.state.util.KeyedPair;
import cn.aeth520.yuki.math.MathUtil;
import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.util.lists.EvictingList;
import cn.aeth520.yuki.util.update.RotationUpdate;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Detect abnormal horizontal rotation patterns during attacks.
 */
@CheckData(
        name = "RotationVariancePolarity",
        type = CheckType.AIM,
        configName = "RotationVariancePolarity",
        description = "Detect abnormal horizontal rotation patterns during attacks",
        decay = 0.65
)
public final class RotationVariancePolarity extends Check implements RotationCheck {
    private final EvictingList<KeyedPair<Double, Double>> rotations = new EvictingList<>(10);
    private final EvictingList<KeyedPair<Integer, Integer>> rotationsG = new EvictingList<>(10);

    public RotationVariancePolarity(PlayerSession player) {
        super(player);
    }

    @Override
    public void process(RotationUpdate update) {
        if (player.hasAttackedSince(1200L)) {
            double deltaYaw = update.getProcessor().getDeltaYaw();
            double deltaPitch = update.getProcessor().getDeltaPitch();
            double gcdValue = MathUtil.getGCDValueStatistic(0.5) * 3;
            rotations.add(new KeyedPair<>(deltaYaw, deltaPitch));
            // The two components must stay distinct: feeding deltaYaw into both makes yG identical to
            // xG, equal variances, and a predicate that is never true.
            rotationsG.add(new KeyedPair<>((int) (deltaYaw / gcdValue), (int) (deltaPitch / gcdValue)));
            if (rotations.isFull()) {
                List<Double> x = new ArrayList<>(), y = new ArrayList<>();
                List<Integer> xG = new ArrayList<>(), yG = new ArrayList<>();
                for (KeyedPair<Double, Double> rotationSample : rotations) {
                    x.add(rotationSample.getX());
                    y.add(rotationSample.getY());
                }
                for (KeyedPair<Integer, Integer> rotationSample : rotationsG) {
                    xG.add(rotationSample.getX());
                    yG.add(rotationSample.getY());
                }

                double devX = MathUtil.getVariance(xG);
                double devY = MathUtil.getVariance(yG);
                double min = Math.min(devX, devY);
                double max = Math.max(devX, devY);
                if ((min < 0.09 && max > 35 && Collections.min(yG) != 0.0)) {
                    if (buffer++ > 4) {
                        if (reportViolation("low= " + min + "\nmax= " + max)) {
                            if (getViolations() > 5) player.mitigateDamage();
                        }
                    } else {
                        decayBufferOrViolations();
                    }
                }
            }
        }
    }
}
