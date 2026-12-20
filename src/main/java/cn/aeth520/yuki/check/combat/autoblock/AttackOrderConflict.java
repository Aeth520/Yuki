package cn.aeth520.yuki.check.combat.autoblock;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.BlockBreakCheck;
import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.util.update.BlockBreak;

import com.github.retrooper.packetevents.protocol.player.ClientVersion;
import com.github.retrooper.packetevents.protocol.player.InteractionHand;

/**
 * Invalid attack order.
 */
@CheckData(
        name = "AttackOrderConflict",
        type = CheckType.AUTOBLOCK,
        configName = "AttackOrderConflict",
        description = "Invalid attack order.",
        decay = 0.15
)
public final class AttackOrderConflict extends Check implements BlockBreakCheck {
    public AttackOrderConflict(PlayerSession player) {
        super(player);
    }

    @Override
    public void onBlockBreak(BlockBreak blockBreak) {
        if (player.packetState.isSlowedByUsingItem()
                && (player.packetState.lastSlotSelected
                == player.packetState.getSlowedByUsingItemSlot()
                || player.packetState.eatingHand == InteractionHand.OFF_HAND)) {
            if (player.getClientVersion().isOlderThanOrEquals(ClientVersion.V_1_7_10)) {
                return;
            }

            if (reportViolation("action= " + blockBreak.action)) {
                blockBreak.cancel();
            }
        }
    }
}
