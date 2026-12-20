package cn.aeth520.yuki.check.combat.clicker;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.PacketCheck;
import cn.aeth520.yuki.check.util.exempts.types.ExemptType;
import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.util.time.Timestamps;

import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;

import java.util.Deque;
import java.util.LinkedList;

/**
 * Click intervals matching a square-root shaped macro curve.
 */
@CheckData(
        name = "ClickerSqrtFlow",
        type = CheckType.AUTOCLICKER,
        configName = "ClickerSqrtFlow",
        description = "Click intervals matching a square-root shaped macro curve",
        decay = 0.15
)
public final class ClickerSqrtFlow extends Check implements PacketCheck {
    final Deque<Long> clickSamples;
    long lastSwing;
    double lastDeviation;
    double lastAverage;

    public ClickerSqrtFlow(PlayerSession player) {
        super(player);
        clickSamples = new LinkedList<>();
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (event.getPacketType() == PacketType.Play.Client.ANIMATION) {
            long now = time();
            long delay = now - lastSwing;

            int cps = player.getCps();

            boolean valid = !Timestamps.elapsed(player.lastBlockDig, 250L) || isExempt(ExemptType.INTERACT);

            if (valid) {
                return;
            }

            if (delay > 1L
                    && cps > 6
                    && delay < 200L
                    && clickSamples.add(delay)
                    && clickSamples.size() == 30) {
                double average = clickSamples.stream().mapToDouble(Long::doubleValue).average().orElse(0.0);

                double stdDeviation = 0.0;

                for (Long click : clickSamples) {
                    stdDeviation += Math.pow(click.doubleValue() - average, 2);
                }

                stdDeviation /= clickSamples.size();

                double sqrtDeviation = Math.sqrt(stdDeviation);

                double deltaDeviation = Math.abs(sqrtDeviation - lastDeviation);
                double deltaAverage = Math.abs(average - lastAverage);

                double delta = Math.abs(deltaDeviation - deltaAverage);

                if (sqrtDeviation < 30.d
                        && deltaDeviation <= 4
                        && deltaAverage < 11.d
                        && delta > 0.5) {
                    if (++buffer > 3) {
                        if (reportViolation("sd= " + sqrtDeviation
                                + "\ndd= " + deltaDeviation
                                + "\nda= " + deltaAverage
                                + "\nv= " + valid)) {
                            decayBufferOrViolations();
                        }
                    }
                } else {
                    decayBufferOrViolations();
                }

                lastDeviation = sqrtDeviation;
                lastAverage = average;
                clickSamples.clear();
            }

            lastSwing = now;
        }
    }
}
