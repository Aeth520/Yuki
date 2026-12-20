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
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientInteractEntity;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientPlayerFlying;
import org.apache.commons.math3.stat.descriptive.moment.Skewness;
import org.apache.commons.math3.stat.descriptive.moment.StandardDeviation;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Bad randomization cps.
 */
@CheckData(
        name = "ClickerBadRandom",
        type = CheckType.AUTOCLICKER,
        configName = "ClickerBadRandom",
        description = "Bad randomization cps",
        decay = 0.254,
        experimental = true
)
public final class ClickerBadRandom extends Check implements PacketCheck {
    private final Deque<Integer> delays = new ArrayDeque<>();
    private final Deque<Double> samples = new ArrayDeque<>();
    private int delay;

    public ClickerBadRandom(PlayerSession player) {
        super(player);
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (event.getPacketType() == PacketType.Play.Client.INTERACT_ENTITY) {
            WrapperPlayClientInteractEntity interactType = new WrapperPlayClientInteractEntity(event);
            if (interactType.getAction() == WrapperPlayClientInteractEntity.InteractAction.ATTACK && !isExempt(ExemptType.INTERACT)) {
                if (delay <= 5 && delay > 0) {
                    delays.add(delay);
                }

                if (delays.size() >= 60) {
                    double skewness = new Skewness().evaluate(MathUtil.dequeTranslator(delays));
                    if (samples.add(skewness) && samples.size() >= 30) {
                        double avgSkewness = MathUtil.getAverage(samples);
                        double stdSkewness = new StandardDeviation().evaluate(MathUtil.dequeTranslator(samples));
                        double cps = player.getCps();
                        if (!(avgSkewness < 0.0) || !(stdSkewness < 2.0) || !(cps > 8.0)) {
                            decayBufferOrViolations();
                        } else if (buffer++ > 3) {
                            if (reportViolation("avg= " + avgSkewness + "\nstd = " + stdSkewness + "\ncps= " + cps)) {
                                decayBufferOrViolations();
                            }

                            samples.removeFirst();
                        }

                        delays.clear();
                    }
                }

                delay = 0;
            }
        } else if (WrapperPlayClientPlayerFlying.isFlying(event.getPacketType())) {
            ++delay;
        }
    }
}
