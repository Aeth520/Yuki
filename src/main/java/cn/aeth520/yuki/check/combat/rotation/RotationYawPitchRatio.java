package cn.aeth520.yuki.check.combat.rotation;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.RotationCheck;
import cn.aeth520.yuki.check.util.exempts.types.ExemptType;
import cn.aeth520.yuki.math.MathUtil;
import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.util.update.RotationUpdate;

import java.util.LinkedList;
import java.util.Queue;

/**
 * Yaw to pitch ratio fixed across a rotation sequence.
 */
@CheckData(
        name = "RotationYawPitchRatio",
        type = CheckType.AIM,
        configName = "RotationYawPitchRatio",
        description = "Yaw to pitch ratio fixed across a rotation sequence",
        decay = 0.845,
        experimental = true
)
public final class RotationYawPitchRatio extends Check implements RotationCheck {
    private final Queue<Double> ratioWindow = new LinkedList<>();
    private int maxBuffer;
    private double minDeltaX, maxDeltaY, ratioThreshold;
    private int windowSize;
    private double lastYaw, lastPitch;
    private long lastTick;

    public RotationYawPitchRatio(PlayerSession player) {
        super(player);
        lastTick = -1;
    }

    @Override
    public void process(RotationUpdate update) {
        long currentTick = update.getTick();

        if (lastTick == -1) {
            updateRotationData(currentTick, update.getTo().getYaw(), update.getTo().getPitch());
            return;
        }

        if (currentTick == lastTick) {
            return;
        }

        double currentYaw = update.getTo().getYaw();
        double currentPitch = update.getTo().getPitch();

        double deltaYaw = Math.abs(currentYaw - lastYaw);

        double deltaPitch = Math.abs(currentPitch - lastPitch);

        if (Math.abs(currentPitch) == 90) {
            updateRotationData(currentTick, currentYaw, currentPitch);
            ratioWindow.clear();
            return;
        }

        if (isExempt(
                ExemptType.TELEPORT,
                ExemptType.SERVER_SENT_PULLBACK,
                ExemptType.SERVER_SENT_ROTATE,
                ExemptType.ELYTRA_FLYING,
                ExemptType.VEHICLE)) {
            updateRotationData(currentTick, currentYaw, currentPitch);
            ratioWindow.clear();
            return;
        }

        if (player.hasAttackedSince(300L)) {
            if (deltaPitch < maxDeltaY && deltaYaw > minDeltaX) {
                double ratio = deltaYaw / (deltaPitch + 0.0001);
                ratioWindow.add(ratio);
                if (ratioWindow.size() > windowSize) {
                    ratioWindow.poll();
                }
                double avgRatio = MathUtil.getAverage(ratioWindow);
                if (ratioWindow.size() >= windowSize && avgRatio > ratioThreshold) {
                    if (++buffer > maxBuffer) {
                        if (reportViolation("avg= " + avgRatio +
                                "\ndy= " + deltaYaw +
                                "\ndp= " + deltaPitch)) {
                            buffer = 0;
                            if (getViolations() > 5) player.mitigateDamage();
                        }
                    }
                }
            } else {
                ratioWindow.clear();
                buffer = Math.max(buffer - 0.5, 0);
            }
        } else {
            ratioWindow.clear();
            decayBufferOrViolations();
        }

        updateRotationData(currentTick, currentYaw, currentPitch);
    }

    private void updateRotationData(long tick, double yaw, double pitch) {
        lastTick = tick;
        lastYaw = yaw;
        lastPitch = pitch;
    }

    @Override
    public void reload() {
        super.reload();
        maxBuffer = getConfig().getIntElse(getConfigName() + ".buffer", 7);
        minDeltaX = getConfig().getDoubleElse(getConfigName() + ".min-deltaX", 1.0D);
        maxDeltaY = getConfig().getDoubleElse(getConfigName() + ".max-deltaY", 0.0001D);
        ratioThreshold = getConfig().getDoubleElse(getConfigName() + ".ratio-threshold", 1000.0D);
        windowSize = getConfig().getIntElse(getConfigName() + ".window-size", 5);
    }
}
