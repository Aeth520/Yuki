package cn.aeth520.yuki.check.player.breaking;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.BlockBreakCheck;
import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.util.update.BlockBreak;

import com.github.retrooper.packetevents.protocol.player.ClientVersion;
import com.github.retrooper.packetevents.protocol.player.DiggingAction;
import org.jetbrains.annotations.NotNull;

/**
 * Block break aimed at a position the client never looked at.
 */
@CheckData(
        name = "BreakTarget",
        type = CheckType.BREAK,
        configName = "BreakTarget",
        description = "Block break aimed at a position the client never looked at",
        decay = 0.25
)
public final class BreakTarget extends Check implements BlockBreakCheck {
    public BreakTarget(@NotNull PlayerSession player) {
        super(player);
    }

    @Override
    public void onBlockBreak(BlockBreak blockBreak) {
        if (blockBreak.faceId == 255 && blockBreak.action == DiggingAction.CANCELLED_DIGGING && player.getClientVersion().isOlderThanOrEquals(ClientVersion.V_1_7_10)) {
            return;
        }

        if (blockBreak.faceId < 0 || blockBreak.faceId > 5) {
            if (reportViolation("face= " + blockBreak.faceId + "\naction= " + blockBreak.action) && shouldModifyPackets()) {
                blockBreak.cancel();
            }
        }
    }
}
