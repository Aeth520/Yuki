package cn.aeth520.yuki.check.movement.noslow;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.PostPredictionCheck;
import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.util.enums.Pose;
import cn.aeth520.yuki.util.update.PredictionComplete;

import com.github.retrooper.packetevents.protocol.player.ClientVersion;

/**
 * Invalid Walk While Sneaking.
 */
@CheckData(
        name = "NoSlowSneakWalk",
        type = CheckType.NOSLOW,
        configName = "NoSlowSneakWalk",
        description = "Invalid Walk While Sneaking",
        setback = 12
)
public final class NoSlowSneakWalk extends Check implements PostPredictionCheck {
    private long lastFlag;

    public NoSlowSneakWalk(PlayerSession player) {
        super(player);
    }

    @Override
    public void onPredictionComplete(PredictionComplete predictionComplete) {
        if (!predictionComplete.isChecked()) return;

        if (player.isSlowMovement && player.sneakingSpeedMultiplier < 0.8f) {
            ClientVersion version = player.getClientVersion();

            if (version.isNewerThanOrEquals(ClientVersion.V_1_14_2) && version != ClientVersion.V_1_21_4) {
                return;
            }

            if (version.isNewerThanOrEquals(ClientVersion.V_1_14) && player.wasFlying && player.lastPose == Pose.FALL_FLYING && !player.isGliding) {
                return;
            }

            if (version == ClientVersion.V_1_21_4 && player.exemptOnGround()) {
                return;
            }

            if (player.isSprinting && (!player.wasTouchingWater || version.isOlderThan(ClientVersion.V_1_13))) {
                if (time() - lastFlag < 500L) {
                    return;
                }
                if (buffer++ > 3) {
                    if (reportViolation("s= " + player.sneakingSpeedMultiplier)) {
                        reportWithSetback();
                        lastFlag = time();
                        buffer = 0.0;
                    }
                }
            } else {
                decayBufferOrViolations();
            }
        }
    }
}
