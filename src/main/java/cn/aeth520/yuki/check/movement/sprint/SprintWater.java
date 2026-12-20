package cn.aeth520.yuki.check.movement.sprint;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.PostPredictionCheck;
import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.util.update.PredictionComplete;

import com.github.retrooper.packetevents.protocol.player.ClientVersion;

/**
 * Sprinting while in water.
 */
@CheckData(
        name = "SprintWater",
        type = CheckType.SPRINT,
        configName = "SprintWater",
        description = "Sprinting while in water",
        experimental = true
)
public class SprintWater extends Check implements PostPredictionCheck {
    private boolean lastChecked;

    public SprintWater(PlayerSession player) {
        super(player);
    }

    @Override
    public void onPredictionComplete(PredictionComplete predictionComplete) {
        if (player.wasTouchingWater && player.wasWasTouchingWater && player.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_13) && lastChecked && predictionComplete.isChecked()) {
            if (player.isSprinting() && !player.isSwimming) {
                if (buffer++ > 3) {
                    if (reportViolation("")) {
                        player.mitigateDamage();
                    }
                }
            } else {
                decayBufferOrViolations();
            }
        }

        lastChecked = predictionComplete.isChecked();
    }
}
