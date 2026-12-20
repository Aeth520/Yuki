package cn.aeth520.yuki.check.player.timer;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.PacketCheck;
import cn.aeth520.yuki.check.util.exempts.types.ExemptType;
import cn.aeth520.yuki.math.MathUtil;
import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.util.lists.EvictingList;

import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientPlayerFlying;

/**
 * Checks for slow down game timer.
 */
@CheckData(
        name = "TimerSlowdown",
        type = CheckType.TIMER,
        configName = "TimerSlowdown",
        description = "Checks for slow down game timer",
        decay = 0.25,
        experimental = true
)
public final class TimerSlowdown extends Check implements PacketCheck {
    private final EvictingList<Long> samples;
    private long lastFlying;

    public TimerSlowdown(PlayerSession player) {
        super(player);
        samples = new EvictingList<>(40);
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (WrapperPlayClientPlayerFlying.isFlying(event.getPacketType())) {
            if (isExempt(ExemptType.JOIN, ExemptType.TELEPORT, ExemptType.FLYING, ExemptType.DIED, ExemptType.VEHICLE, ExemptType.VOID))
                return;

            if (player.getSetbackTeleportUtil().insideUnloadedChunk() || player.uncertaintyWindow.lastPointThree.hasOccurredSince(2))
                return;

            if (lastFlying != 0L && player.deltaXZ > 0.0) {
                long delta = time() - lastFlying;
                samples.add(delta);
                if (samples.isFull()) {
                    double average = MathUtil.getAverage(samples);
                    double speed = 50.0 / average;
                    double deviation = MathUtil.getStandardDeviation(samples);
                    if (speed <= 0.75 && deviation < 50.0) {
                        if (buffer++ > 4) {
                            if (reportViolation("s= " + speed
                                    + "\nstd= " + deviation)) {
                                decayBufferOrViolations();
                                player.mitigateDamage();
                            }
                        }
                    }
                } else {
                    decayViolations();
                }
            }
            lastFlying = time();
        }
    }
}
