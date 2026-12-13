package cn.aeth520.yuki.check.impl.movement.sprint;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.PostPredictionCheck;
import cn.aeth520.yuki.player.PlayerData;
import cn.aeth520.yuki.util.update.PredictionComplete;
import com.github.retrooper.packetevents.protocol.player.ClientVersion;

@CheckData(name = "SprintA (Water)", type = CheckType.SPRINT, configName = "SprintA", description = "Sprinting while in water", experimental = true)
public class SprintA extends Check implements PostPredictionCheck {
    private boolean lastChecked;

    public SprintA(PlayerData player) {
        super(player);
    }

    @Override
    public void onPredictionComplete(final PredictionComplete predictionComplete) {
        if (player.wasTouchingWater && player.wasWasTouchingWater && player.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_13) && lastChecked && predictionComplete.isChecked()) {
            if (player.isSprinting() && !player.isSwimming) {
                if (buffer++ > 3) {
                    if (flagAndAlert("")) {
                        player.mitigateDamage();
                    }
                }
            } else {
                rewardBufferAndVL();
            }
        }

        lastChecked = predictionComplete.isChecked();
    }
}