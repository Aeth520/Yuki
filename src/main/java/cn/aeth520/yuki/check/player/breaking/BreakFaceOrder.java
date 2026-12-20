package cn.aeth520.yuki.check.player.breaking;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.BlockBreakCheck;
import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.util.update.BlockBreak;

import com.github.retrooper.packetevents.protocol.player.ClientVersion;
import com.github.retrooper.packetevents.protocol.player.DiggingAction;
import com.github.retrooper.packetevents.protocol.world.BlockFace;

/**
 * Invalid block face.
 */
@CheckData(
        name = "BreakFaceOrder",
        type = CheckType.BREAK,
        configName = "BreakFaceOrder",
        description = "Invalid block face",
        decay = 0.25,
        experimental = true
)
public final class BreakFaceOrder extends Check implements BlockBreakCheck {
    private final int releaseFace = player.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_8) ? 0 : 255;
    private BlockFace lastFace;

    public BreakFaceOrder(PlayerSession player) {
        super(player);
    }

    @Override
    public void onBlockBreak(BlockBreak blockBreak) {
        if (blockBreak.action == DiggingAction.START_DIGGING) {
            if (blockBreak.face == lastFace) {
                lastFace = null;
            }
        }

        if (lastFace != null) {
            reportViolation("lastFace= " + lastFace + "\naction= " + blockBreak.action);
        }

        if (blockBreak.action == DiggingAction.CANCELLED_DIGGING) {
            lastFace = blockBreak.faceId == releaseFace ? null : blockBreak.face;
        }
    }
}
