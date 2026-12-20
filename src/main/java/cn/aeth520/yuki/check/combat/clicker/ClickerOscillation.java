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

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Alternating long and short click intervals from a periodic generator.
 */
@CheckData(
        name = "ClickerOscillation",
        type = CheckType.AUTOCLICKER,
        configName = "ClickerOscillation",
        description = "Alternating long and short click intervals from a periodic generator",
        decay = 0.75,
        experimental = true
)
public final class ClickerOscillation extends Check implements PacketCheck {
    private final Deque<Integer> delays = new ArrayDeque<>();
    private final Deque<Integer> oscillationDelays = new ArrayDeque<>();
    private long lastFlag;
    private int delay;

    public ClickerOscillation(PlayerSession player) {
        super(player);
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (event.getPacketType() == PacketType.Play.Client.ANIMATION) {
            boolean valid = !isExempt(ExemptType.INTERACT);
            if (player.getClientVersion().isNewerThan(ClientVersion.V_1_8)) {
                if (delay < 10 && valid && player.elapsedMS(event.getTimestamp(), player.getLastFlying()) <= 70L) {
                    delays.add(delay);
                }
            } else if (delay < 10 && valid) {
                delays.add(delay);
            }

            if (delays.size() == 50) {
                int osc = (int) MathUtil.getOscillation(delays);
                oscillationDelays.add(osc);
                if (oscillationDelays.size() == 8) {
                    double std = MathUtil.getStandardDeviation(oscillationDelays);
                    double cps = 20.0 / MathUtil.getAverage(delays);
                    if (cps > 6.5 && std < 0.3) {
                        if (time() - lastFlag < 500L) {
                            return;
                        }
                        if (buffer++ > 4) {
                            if (reportViolation("c= " + cps + "\nstd= " + std)) {
                                player.mitigateDamage();
                                decayBufferOrViolations();
                            }
                            lastFlag = time();
                        }
                    }

                    oscillationDelays.clear();
                }

                delays.clear();
            }

            delay = 0;
        } else if (WrapperPlayClientPlayerFlying.isFlying(event.getPacketType())) {
            ++delay;
        }

    }
}
