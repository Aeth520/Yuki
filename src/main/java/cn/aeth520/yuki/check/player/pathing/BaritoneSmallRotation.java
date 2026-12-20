package cn.aeth520.yuki.check.player.pathing;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.PacketCheck;
import cn.aeth520.yuki.check.type.RotationCheck;
import cn.aeth520.yuki.check.util.exempts.types.ExemptType;
import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.util.update.RotationUpdate;

import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.player.DiggingAction;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientPlayerDigging;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientPlayerFlying;

/**
 * The player is using baritone (rotation).
 */
@CheckData(
        name = "BaritoneSmallRotation",
        type = CheckType.BARITONE,
        configName = "BaritoneSmallRotation",
        description = "The player is using baritone (rotation)",
        decay = 0.75,
        setback = 8
)
public final class BaritoneSmallRotation extends Check implements RotationCheck, PacketCheck {
    private boolean shouldCancel;
    private int breakTicks;

    public BaritoneSmallRotation(PlayerSession playerSession) {
        super(playerSession);
    }

    @Override
    public void process(RotationUpdate update) {
        if (breakTicks++ > 15) {
            return;
        }

        final float deltaYaw = update.getProcessor().getDeltaYaw();
        final float deltaPitch = update.getProcessor().getDeltaPitch();
        final boolean cinematic = update.isCinematicLocked() || update.isCinematic();
        final boolean invalid = deltaYaw < 0.005 && deltaPitch < 0.005 && deltaYaw > 0.0 && deltaPitch > 0.0 && !cinematic;
        if (invalid) {
            if (buffer++ > 3) {
                if (reportViolation("dy= " + deltaYaw + "\ndp= " + deltaPitch)) {
                    applySetbackIfOverThreshold();
                    shouldCancel = true;
                    breakTicks = 0;
                }
            }
        } else {
            decayBufferOrViolations();
            shouldCancel = false;
        }
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (WrapperPlayClientPlayerFlying.isFlying(event.getPacketType())) {
            if (isExempt(ExemptType.SWIMMING, ExemptType.LIQUID, ExemptType.TELEPORT)) {
                breakTicks = 0;
                shouldCancel = false;
            }
            if (player.isAttacking()) {
                breakTicks = 0;
                shouldCancel = false;
            }
        }
        if (event.getPacketType() == PacketType.Play.Client.PLAYER_DIGGING) {
            final WrapperPlayClientPlayerDigging dig = new WrapperPlayClientPlayerDigging(event);

            if (!event.isCancelled()) {
                event.setCancelled(shouldCancel);
            }

            if (dig.getAction() == DiggingAction.CANCELLED_DIGGING
                    || dig.getAction() == DiggingAction.FINISHED_DIGGING) {
                breakTicks = 0;
            }
        }
    }
}
