package cn.aeth520.yuki.check.combat.clicker;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.PacketCheck;
import cn.aeth520.yuki.check.util.exempts.types.ExemptType;
import cn.aeth520.yuki.math.MathUtil;
import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.util.lists.EvictingList;

import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;

/**
 * Too low average deviation.
 */
@CheckData(
        name = "ClickerLowDeviation",
        type = CheckType.AUTOCLICKER,
        configName = "ClickerLowDeviation",
        description = "Too low average deviation.",
        decay = 0.8,
        experimental = true
)
public final class ClickerLowDeviation extends Check implements PacketCheck {
    final EvictingList<Long> samples = new EvictingList(40);
    double lastDeviation;

    public ClickerLowDeviation(PlayerSession player) {
        super(player);
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (event.getPacketType() == PacketType.Play.Client.ANIMATION && !isExempt(ExemptType.INTERACT, ExemptType.CLIENT_VERSION)) {
            long delay = player.clickProcessor.getDelay();
            if (delay > 5000L) {
                samples.clear();
                return;
            }
            samples.add(delay);
            if (samples.isFull()) {
                final double deviation = MathUtil.getSDeviation(this.samples);
                final double difference = Math.abs(deviation - this.lastDeviation);
                final double average = Math.abs(deviation + this.lastDeviation) / 2.0;
                if (difference < 3.0 && average < 150.0) {
                    if (++buffer < 8.0) {
                        if (reportViolation("d= " + difference
                                + "\na= " + average)) {
                            player.mitigateDamage();
                        }
                    }
                } else {
                    decayBufferOrViolations();
                }
                this.lastDeviation = deviation;
            }

        }
    }

}
