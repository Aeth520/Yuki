package cn.aeth520.yuki.check.movement.sprint;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.PostPredictionCheck;
import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.util.update.PredictionComplete;

import com.github.retrooper.packetevents.protocol.player.ClientVersion;

/**
 * Sprinting while gliding.
 * <p>
 * Since 1.21.4 the client no longer cancels sprinting when gliding begins; vanilla clears the
 * sprint state itself, so "gliding on the previous tick, gliding on this tick and isSprinting
 * true" can only be a forged state.
 */
@CheckData(
        name = "SprintGliding",
        type = CheckType.SPRINT,
        configName = "SprintGliding",
        description = "Sprinting while gliding",
        setback = 5,
        experimental = true
)
public class SprintGliding extends Check implements PostPredictionCheck {
    public SprintGliding(PlayerSession player) {
        super(player);
    }

    @Override
    public void onPredictionComplete(PredictionComplete predictionComplete) {
        // Only valid under client semantics from 1.21.4 onward; older clients cancel sprinting
        // themselves when gliding starts
        if (player.getClientVersion().isOlderThan(ClientVersion.V_1_21_4)) return;
        if (!predictionComplete.isChecked()) return;

        if (player.wasGliding && player.isGliding) {
            if (player.isSprinting) {
                reportAndSetback("gliding");
            } else {
                decayBufferOrViolations();
            }
        }
    }
}
