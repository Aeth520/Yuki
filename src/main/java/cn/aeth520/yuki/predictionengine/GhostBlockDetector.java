package cn.aeth520.yuki.predictionengine;

import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.PostPredictionCheck;
import cn.aeth520.yuki.player.PlayerData;
import cn.aeth520.yuki.util.ghostblock.GhostBlockUtil;
import cn.aeth520.yuki.util.message.LogUtils;
import cn.aeth520.yuki.util.update.PredictionComplete;

/**
 * Detects client-side ghost blocks from block change traffic.
 */
@CheckData(
        utilityClass = true,
        description = "Detects client-side ghost blocks from block change traffic"
)
public final class GhostBlockDetector extends Check implements PostPredictionCheck {
    boolean ghostSync;

    public GhostBlockDetector(PlayerData player) {
        super(player);
    }

    public void onPredictionComplete(PredictionComplete predictionComplete) {

        if (predictionComplete.getOffset() < 0.001 && (player.clientClaimsLastOnGround == player.onGround || player.inVehicle()))
            return;

        if (!ghostSync) {
            return;
        }

        boolean shouldResync = GhostBlockUtil.isGhostBlock(player);

        if (shouldResync) {
            if (player.clientClaimsLastOnGround != player.onGround) {

                player.onGround = player.clientClaimsLastOnGround;
            }

            predictionComplete.setOffset(0);
            player.getSetbackTeleportUtil().executeForceResync();
            LogUtils.sync("&b" + player.getName() + "&7 ForceResync for ghost block");
        }
    }
}
