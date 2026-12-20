package cn.aeth520.yuki.check.player.scaffold;

import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.BlockPlaceCheck;
import cn.aeth520.yuki.check.util.exempts.types.ExemptType;
import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.util.update.BlockPlace;
import cn.aeth520.yuki.util.update.RotationUpdate;

import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientPlayerFlying;
import org.jetbrains.annotations.NotNull;

/**
 * Invalid rotation like scaffold.
 */
@CheckData(
        name = "ScaffoldRotation",
        configName = "ScaffoldRotation",
        description = "Invalid rotation like scaffold",
        decay = 0.65
)
public class ScaffoldRotation extends BlockPlaceCheck {
    private boolean isBridging;
    private int placed;
    private int lastPlaced;

    private boolean cancel;

    public ScaffoldRotation(@NotNull PlayerSession player) {
        super(player);
    }

    @Override
    public void onBlockPlace(BlockPlace place) {
        if (place.isBlock()) {
            isBridging = isBridging(place);
            placed++;
            if (cancel) {
                place.setCancelled(true);
                cancel = false;
            }
        }
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (WrapperPlayClientPlayerFlying.isFlying(event.getPacketType())) {
            if (!isExempt(ExemptType.TELEPORT, ExemptType.RESPAWN)) {
                isBridging = false;
            }
        }
    }

    @Override
    public void process(RotationUpdate rotationUpdate) {
        if (!isBridging) {
            lastPlaced = 0;
            buffer = 0;
            return;
        }

        if (!player.isMoving()) {
            lastPlaced = 0;
            buffer = 0;
            return;
        }

        final double deltaYaw = rotationUpdate.getProcessor().getDeltaYaw();
        final double deltaPitch = rotationUpdate.getProcessor().getDeltaPitch();
        final boolean isSneaking = player.isSneaking();

        if (!isSneaking && deltaPitch > 0 && lastPlaced != placed) {
            if (deltaYaw == 0F) {
                buffer++;
                if (deltaPitch > 0.05F) buffer++;
                if (deltaPitch < 0.5F) buffer++;
            }

            lastPlaced = placed;
            if (buffer > 8) {
                if (reportViolation("placed= " + placed)) {
                    if (getViolations() > 4) cancel = true;
                    player.mitigateDamage();
                    decayBufferOrViolations();
                }
            }
        } else if (placed - lastPlaced > 10 && buffer > 0) {
            decayBufferOrViolations();
            lastPlaced = placed;
        }
    }
}
