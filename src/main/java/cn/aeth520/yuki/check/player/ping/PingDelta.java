package cn.aeth520.yuki.check.player.ping;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.PacketCheck;
import cn.aeth520.yuki.check.util.exempts.types.ExemptType;
import cn.aeth520.yuki.math.MathUtil;
import cn.aeth520.yuki.player.PlayerSession;

import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientPlayerFlying;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Advanced ping spoof detection with statistical methods.
 */
@CheckData(
        name = "PingDelta",
        type = CheckType.PINGSPOOF,
        configName = "PingDelta",
        description = "Advanced ping spoof detection with statistical methods",
        decay = 0.655,
        experimental = true
)
public final class PingDelta extends Check implements PacketCheck {
    private final Deque<Double> pingHistory = new ArrayDeque<>();
    private double baseThreshold;
    private double maxThreshold;
    private int maxBuffer;
    private int historySize;
    private double dynamicThreshold;
    private double historicalAverage;
    private long lastFlag;

    public PingDelta(PlayerSession player) {
        super(player);
        dynamicThreshold = baseThreshold = 100.0;
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (WrapperPlayClientPlayerFlying.isFlying(event.getPacketType())) {
            if (isExempt(ExemptType.JOIN, ExemptType.DIED, ExemptType.INVALID_GAMEMODE) ||
                    player.getSetbackTeleportUtil().shouldBlockMovement() ||
                    !player.isMoving()) {
                decayBufferOrViolations();
                return;
            }

            double keepAlivePing = player.getAveragePing();
            double transactionPing = player.getTransactionPing();
            double delta = Math.abs(keepAlivePing - transactionPing);
            double returnTime = time() - player.getTranDelay();

            if (returnTime < 20) {
                return;
            }

            double deltaThreshold = Math.max(dynamicThreshold, historicalAverage * 1.3);
            boolean deltaAnomaly = delta > deltaThreshold;

            if (deltaAnomaly) {
                if (time() - lastFlag >= 1000) {
                    if (buffer++ > maxBuffer) {
                        if (reportViolation(String.format(
                                "k= %.2f\nt= %.2f\nd= %.2f\nh= %.2f\na= %.2f\ns= %.2f\nb= %.2f\nl= %s",
                                keepAlivePing, transactionPing, delta, dynamicThreshold,
                                historicalAverage, MathUtil.stdDev(pingHistory), buffer, returnTime
                        )) && shouldModifyPackets()) {
                            dynamicThreshold = Math.min(dynamicThreshold * 1.15, maxThreshold);
                            if (player.hasAttackedSince(1200L)) {
                                player.mitigateDamage();
                            }
                        }
                        player.sendTransaction();
                        lastFlag = time();

                    } else {
                        dynamicThreshold *= 1.05;
                        decayBufferOrViolations();
                    }
                }
            }

            while (pingHistory.size() >= historySize) {
                pingHistory.pollFirst();
            }
            pingHistory.addLast(delta);

            double sum = 0;
            for (double value : pingHistory) sum += value;
            double avg = pingHistory.isEmpty() ? baseThreshold : sum / pingHistory.size();
            historicalAverage = historicalAverage * 0.7 + avg * 0.3;
            dynamicThreshold = Math.min(
                    Math.max(historicalAverage * 1.4, baseThreshold),
                    maxThreshold
            );
        }
    }

    @Override
    public void reload() {
        baseThreshold = getConfig().getDoubleElse("PingSpoof.threshold.base", 100.0);
        maxThreshold = getConfig().getDoubleElse("PingSpoof.threshold.max", 250.0);
        maxBuffer = getConfig().getIntElse("PingSpoof.buffer", 12);
        historySize = getConfig().getIntElse("PingSpoof.history-size", 20);
    }
}
