package cn.aetheris.yuki.check.impl.movement.sprint;

import cn.aetheris.yuki.api.enums.CheckType;
import cn.aetheris.yuki.check.Check;
import cn.aetheris.yuki.check.CheckData;
import cn.aetheris.yuki.check.type.PostPredictionCheck;
import cn.aetheris.yuki.player.PlayerData;
import cn.aetheris.yuki.util.update.PredictionComplete;
import com.github.retrooper.packetevents.protocol.player.ClientVersion;

/**
 * 滑翔状态下保持冲刺。
 * <p>
 * 1.21.4 起客户端在开始滑翔时不再强制取消冲刺，原版会自行把冲刺状态清掉；
 * 因此"上一 tick 在滑翔且本 tick 仍在滑翔，同时 isSprinting 为真"只可能是伪造状态。
 */
@CheckData(name = "SprintC (Gliding)", type = CheckType.SPRINT, configName = "SprintC", setback = 5,
        description = "Sprinting while gliding", experimental = true)
public class SprintC extends Check implements PostPredictionCheck {

    public SprintC(PlayerData player) {
        super(player);
    }

    @Override
    public void onPredictionComplete(final PredictionComplete predictionComplete) {
        // 该行为只在 1.21.4 之后的客户端语义下成立，低版本客户端会自行取消冲刺
        if (player.getClientVersion().isOlderThan(ClientVersion.V_1_21_4)) return;
        if (!predictionComplete.isChecked()) return;

        if (player.wasGliding && player.isGliding) {
            if (player.isSprinting) {
                flagAndAlertWithSetback("gliding");
            } else {
                rewardBufferAndVL();
            }
        }
    }
}
