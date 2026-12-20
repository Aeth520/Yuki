package cn.aeth520.yuki.check.combat.clicker;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.PacketCheck;
import cn.aeth520.yuki.check.util.exempts.types.ExemptType;
import cn.aeth520.yuki.player.PlayerSession;

import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;

/**
 * Click timing sampled only on flying packets, exposing a synthetic generator.
 */
@CheckData(
        name = "ClickerFlyingSample",
        type = CheckType.AUTOCLICKER,
        configName = "ClickerFlyingSample",
        description = "Click timing sampled only on flying packets, exposing a synthetic generator",
        decay = 0.65,
        experimental = true
)
public final class ClickerFlyingSample extends Check implements PacketCheck {
    int swings;
    int movements;
    int buffer;
    long lastSwing;

    public ClickerFlyingSample(PlayerSession player) {
        super(player);
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (isFlying(event.getPacketType())) {
            if (isExempt(ExemptType.SERVER_VERSION)) return;

            ++movements;
            if (movements == 20) {
                if (swings > 20) {
                    if (buffer++ > 1) {
                        reportViolation("s= " + swings + "\nm= " + movements);
                    } else {
                        decayBufferOrViolations();
                    }
                }
                if (time() - lastSwing <= 350L) {
                    movements = 0;
                    swings = 0;
                }
            } else if (event.getPacketType() == PacketType.Play.Client.ANIMATION) {
                if (time() - player.getLastDelayedMovePacket() > 110L
                        && time() - player.getLastDelayedMovePacket() < 110L
                        && !isExempt(ExemptType.INTERACT)) {
                    ++swings;
                    lastSwing = time();
                }
            }
        }
    }
}
