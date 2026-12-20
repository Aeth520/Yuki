package cn.aeth520.yuki.check.combat.clicker;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.PacketCheck;
import cn.aeth520.yuki.player.PlayerSession;

import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientInteractEntity;

/**
 * Invalid totaltick.
 */
@CheckData(
        name = "ClickerTickMismatch",
        type = CheckType.AUTOCLICKER,
        configName = "ClickerTickMismatch",
        description = "Invalid totaltick",
        decay = 0.05,
        experimental = true
)
public final class ClickerTickMismatch extends Check implements PacketCheck {
    int ticks;
    int lastTicks;
    int totalTicks;
    int buffer;
    int streak;

    public ClickerTickMismatch(PlayerSession player) {
        super(player);
        ticks = 0;
        lastTicks = 0;
        totalTicks = 0;
        buffer = 0;
        streak = 0;
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (event.getPacketType() == PacketType.Play.Client.INTERACT_ENTITY) {
            WrapperPlayClientInteractEntity interact = new WrapperPlayClientInteractEntity(event);

            if (interact.getAction() == WrapperPlayClientInteractEntity.InteractAction.ATTACK) {
                boolean proper = ticks < 4 && lastTicks < 4;

                if (proper) {
                    boolean invalid = ticks == lastTicks;

                    if (invalid) {
                        ++buffer;
                    }

                    if (++totalTicks == 25) {
                        if (buffer > 22) {
                            reportViolation("b=" + buffer);
                        }

                        if (++buffer > 15) {
                            if (++streak > 2) {
                                reportViolation("s=" + streak);
                            }
                        } else {
                            streak = 0;
                            decayViolations();
                        }

                        totalTicks = 0;
                    }
                }
                this.lastTicks = ticks;
            }
        } else if (isFlying(event.getPacketType())) {
            ++ticks;
        }
    }
}
