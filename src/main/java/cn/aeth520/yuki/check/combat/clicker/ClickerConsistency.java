package cn.aeth520.yuki.check.combat.clicker;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.PacketCheck;
import cn.aeth520.yuki.check.util.exempts.types.ExemptType;
import cn.aeth520.yuki.math.MathUtil;
import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.util.lists.EvictingList;
import cn.aeth520.yuki.util.time.Watch;

import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;

/**
 * Impossible consistency.
 */
@CheckData(
        name = "ClickerConsistency",
        type = CheckType.AUTOCLICKER,
        configName = "ClickerConsistency",
        description = "Impossible consistency"
)
public final class ClickerConsistency extends Check implements PacketCheck {
    private final Watch dbc = new Watch();
    private final EvictingList<Long> samples;
    private long lastFlag;
    private int dc = 0;

    public ClickerConsistency(PlayerSession player) {
        super(player);
        samples = new EvictingList<>(30);
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (event.getPacketType() == PacketType.Play.Client.ANIMATION && !isExempt(ExemptType.INTERACT)) {
            long delay = player.clickProcessor.getDelay();

            if (!dbc.hasTimeElapsed(30)) {
                dc++;
            }
            dbc.reset();

            samples.add(delay);
            if (samples.isFull()) {
                long count = samples.stream().filter(l -> l > 150L).count();
                int outliers = (int) count;
                double cps = player.getCps();
                double average = MathUtil.getAverage(samples);
                if (outliers == 0 && cps > 7.5 && dc < 7) {
                    if (time() - lastFlag < 700L) {
                        return;
                    }
                    if (buffer++ > 15) {
                        if (reportViolation("avg= " + average
                                + "\nol= " + outliers)) {
                            buffer = 0.0;
                        }
                        lastFlag = time();
                    }
                } else {
                    decayBufferOrViolations();
                }
                samples.clear();
            }
        }
    }
}
