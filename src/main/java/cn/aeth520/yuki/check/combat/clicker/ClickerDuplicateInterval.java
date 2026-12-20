package cn.aeth520.yuki.check.combat.clicker;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.PacketCheck;
import cn.aeth520.yuki.check.util.exempts.types.ExemptType;
import cn.aeth520.yuki.player.PlayerSession;

import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;

import java.util.Deque;
import java.util.LinkedList;

/**
 * Duplicate cps line.
 */
@CheckData(
        name = "ClickerDuplicateInterval",
        type = CheckType.AUTOCLICKER,
        configName = "ClickerDuplicateInterval",
        description = "Duplicate cps line",
        decay = 0.55,
        experimental = true
)
public final class ClickerDuplicateInterval extends Check implements PacketCheck {
    private final Deque<Long> samples;
    private long lastArmAnimation;
    private long lastDelay;
    private long lastFlag;

    public ClickerDuplicateInterval(PlayerSession player) {
        super(player);
        this.samples = new LinkedList<>();
        this.lastArmAnimation = time();
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (event.getPacketType() != PacketType.Play.Client.ANIMATION) {
            return;
        }

        if (isExempt(ExemptType.CLIENT_VERSION)) {
            return;
        }

        long now = time();
        long delay = now - lastArmAnimation;
        double cps = player.getCps();

        if (delay > 1L && delay < 140L && !isExempt(ExemptType.INTERACT, ExemptType.TELEPORT)) {
            final long acceleration = Math.abs(delay - lastDelay);
            samples.add(acceleration);
        }

        if (samples.size() >= 20) {
            long distinctCount = samples.stream().distinct().count();
            long duplicates = samples.size() - distinctCount;

            if (duplicates == 0L || duplicates == 20L) {
                if (++buffer > 3) {
                    if (time() - lastFlag < 150L) {
                        return;
                    }
                    if (reportViolation("c= " + cps + "\nd= " + duplicates)) {
                        lastFlag = time();
                        player.mitigateDamage();
                    }
                } else {
                    buffer = Math.max(buffer - 0.5, 0);
                    decayViolations();
                }
            }

            samples.clear();
        }
        lastDelay = delay;
        lastArmAnimation = now;
    }
}
