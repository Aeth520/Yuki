package cn.aeth520.yuki.check.combat.clicker;

import cn.aeth520.yuki.Yuki;
import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.PacketCheck;
import cn.aeth520.yuki.check.util.exempts.types.ExemptType;
import cn.aeth520.yuki.math.MathUtil;
import cn.aeth520.yuki.player.PlayerSession;

import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.manager.server.ServerVersion;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientPlayerFlying;

import java.util.LinkedList;
import java.util.Queue;

/**
 * Poor randomization CPS.
 */
@CheckData(
        name = "ClickerPoorRandom",
        type = CheckType.AUTOCLICKER,
        configName = "ClickerPoorRandom",
        description = "Poor randomization CPS",
        decay = 0.75
)
public final class ClickerPoorRandom extends Check implements PacketCheck {
    private final Queue<Integer> delays = new LinkedList<>();
    private int delay = 0;
    private long lastFlag = 0;

    public ClickerPoorRandom(PlayerSession player) {
        super(player);
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (event.getPacketType() == PacketType.Play.Client.ANIMATION) {
            if (!isExempt(ExemptType.INTERACT)) {
                if (Yuki.getInstance().getPacketEventsManager().getServerVersion().isOlderThanOrEquals(ServerVersion.V_1_8)) {
                    if (delay > 10 && player.elapsedMS(event.getTimestamp(), player.lastFlying) <= 70L) {
                        delays.add(delay);
                    }
                } else {
                    if (delay >= 10) {
                        delays.add(delay);
                    }
                }
                if (delays.size() >= 150) {
                    double std = MathUtil.getStandardDeviation(delays);
                    double cps = 20.0 / MathUtil.getAverage(delays);

                    if (std < 0.445) {
                        if (time() - lastFlag < 500L) {
                            return;
                        }

                        if (buffer++ > 3) {
                            if (reportViolation("s= " + std + "\nc= " + cps)) {
                                buffer = 0.0;
                            }
                            lastFlag = time();
                        } else {
                            decayBufferOrViolations();
                        }
                    }

                    delays.clear();
                    decayBufferOrViolations();
                }

                delay = 0;
            }
        } else if (WrapperPlayClientPlayerFlying.isFlying(event.getPacketType())) {
            delay++;
        }
    }
}
