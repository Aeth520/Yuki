package cn.aeth520.yuki.check.combat.clicker;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.PacketCheck;
import cn.aeth520.yuki.check.util.exempts.types.ExemptType;
import cn.aeth520.yuki.math.MathUtil;
import cn.aeth520.yuki.player.PlayerSession;

import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.player.ClientVersion;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientPlayerFlying;
import org.apache.commons.math3.stat.descriptive.moment.StandardDeviation;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Standard consistency.
 */
@CheckData(
        name = "ClickerStdConsistency",
        type = CheckType.AUTOCLICKER,
        configName = "ClickerStdConsistency",
        description = "Standard consistency",
        decay = 0.35,
        experimental = true
)
public final class ClickerStdConsistency extends Check implements PacketCheck {
    private final Deque<Integer> samples = new ArrayDeque<>();
    private int flying;
    private double lastSTD;
    private boolean lastSet;

    public ClickerStdConsistency(PlayerSession player) {
        super(player);
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        // The version gate must come before sampling: on a 1.17+ client, sampling first and
        // returning afterwards would grow the samples window without ever draining it
        if (player.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_17)) {
            return;
        }

        if (event.getPacketType() == PacketType.Play.Client.ANIMATION) {
            if (flying < 10 && !isExempt(ExemptType.INTERACT)) {
                samples.add(flying);
            }

            if (samples.size() == 1000) {
                int outliers = MathUtil.getOutliers(samples);
                double std = new StandardDeviation().evaluate(MathUtil.dequeTranslator(samples));
                double sdd = Math.abs(std - lastSTD);
                double cps = 20.0 / MathUtil.getAverage(samples);
                if (std < 0.65 && sdd < 0.1) {
                    if (buffer++ > 3) {
                        reportViolation("std= " + std + " | " + sdd + "\no= " + outliers + "\nc= " + cps);
                    }
                } else {
                    decayBufferOrViolations();
                }

                samples.clear();
                lastSTD = std;
            }

            if (!lastSet && samples.size() == 500) {
                lastSTD = new StandardDeviation().evaluate(MathUtil.dequeTranslator(samples));
                lastSet = true;
            }

            flying = 0;
        } else if (WrapperPlayClientPlayerFlying.isFlying(event.getPacketType()) && !isExempt(ExemptType.TELEPORT)) {
            ++flying;
        }
    }
}
