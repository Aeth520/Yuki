package cn.aeth520.yuki.check.player.packet;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.BlockPlaceCheck;
import cn.aeth520.yuki.check.util.exempts.types.ExemptType;
import cn.aeth520.yuki.math.MathUtil;
import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.util.update.BlockPlace;

/**
 * Small pitch and high Yaw.
 */
@CheckData(
        name = "PacketRotationRatio",
        type = CheckType.BADPACKETS,
        configName = "PacketRotationRatio",
        description = "small pitch and high Yaw",
        decay = 0.65
)
public final class PacketRotationRatio extends BlockPlaceCheck {
    private double lastDiffYaw;
    private double lastLastDiffYaw;

    public PacketRotationRatio(PlayerSession player) {
        super(player);
    }

    @Override
    public void onBlockPlace(BlockPlace place) {
        if (isExempt(ExemptType.CLIENT_ANTICHEAT, ExemptType.TELEPORT)) return;
        double diffYaw = MathUtil.getDistanceBetweenAngles(player.lastYaw, player.yaw);
        double diffPitch = MathUtil.getDistanceBetweenAngles(player.lastPitch, player.pitch);

        if (diffPitch > 1.5 && diffYaw > 30.0) {
            if (Math.abs(player.getDeltaX()) > 0.15 || Math.abs(player.getDeltaZ()) > 0.2) {
                if (lastDiffYaw > 30.0 && lastLastDiffYaw > 30.0) {
                    if (player.onGround && (double) (place.getPlacedBlockPos().y + 1) != player.getY()) {
                        return;
                    }
                    if (place.getFace().getFaceValue() == 1) {
                        return;
                    }
                    if (buffer++ > 4) {
                        if (reportViolation("diffYaw= " + diffYaw + "\ndiffP= " + diffPitch + "\nDX= " + player.getDeltaX() + "\nDY= " + player.getDeltaY() + "\nDZ= " + player.getDeltaZ())) {
                            decayBufferOrViolations();
                            if (violations > 5) place.setCancelled(true);
                            if (violations > 8) player.getSetbackTeleportUtil().executeViolationSetback();
                            player.mitigateDamage();

                        }
                    }
                } else {
                    decayBufferOrViolations();
                }
            }
        }
        lastLastDiffYaw = lastDiffYaw;
        lastDiffYaw = diffYaw;
    }
}
