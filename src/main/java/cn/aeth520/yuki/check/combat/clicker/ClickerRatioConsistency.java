package cn.aeth520.yuki.check.combat.clicker;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.PacketCheck;
import cn.aeth520.yuki.math.MathUtil;
import cn.aeth520.yuki.player.PlayerSession;

import com.github.retrooper.packetevents.event.PacketReceiveEvent;

import java.util.ArrayList;
import java.util.List;

/**
 * Impossible ratio consistency.
 */
@CheckData(
        name = "ClickerRatioConsistency",
        type = CheckType.AUTOCLICKER,
        configName = "ClickerRatioConsistency",
        description = "Impossible ratio consistency",
        decay = 1.0,
        experimental = true
)
public final class ClickerRatioConsistency extends Check implements PacketCheck {
    private final List<Double> samples = new ArrayList<>(100);
    private int cpsSpikeBuffer = 0;
    private long lastFlag;

    public ClickerRatioConsistency(PlayerSession player) {
        super(player);
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (!isFlying(event.getPacketType())) {
            return;
        }

        if (!player.hasAttackedSince(2000L)) {
            return;
        }

        double cps = player.getCps();
        if (cps <= 12) {
            return;
        }

        samples.add(cps);
        if (samples.size() > 100) {
            samples.remove(0);
        }

        double cpsAverage = MathUtil.getAverage(samples);

        double ratio = cpsAverage > 0 ? cps / cpsAverage : 0;

        if (cpsAverage >= 10) {
            if (ratio > 1.25) {
                if (time() - lastFlag < 1000L) {
                    return;
                }
                if (++cpsSpikeBuffer > 5) {
                    if (reportViolation("cpsSpikeBuffer= " + cpsSpikeBuffer + "\nratio= " + ratio + "\ncps= " + cps + "\nav= " + cpsAverage)) {
                        decayBufferOrViolations();
                        if (getViolations() > 8) player.mitigateDamage();
                    }
                    lastFlag = time();
                }
            } else {
                decayBufferOrViolations();
            }
        }
    }
}
