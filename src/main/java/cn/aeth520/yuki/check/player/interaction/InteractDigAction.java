package cn.aeth520.yuki.check.player.interaction;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.BlockBreakCheck;
import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.util.update.BlockBreak;

import com.github.retrooper.packetevents.protocol.player.ClientVersion;
import com.github.retrooper.packetevents.protocol.player.DiggingAction;
import com.github.retrooper.packetevents.protocol.player.InteractionHand;

import static cn.aeth520.yuki.pipeline.packets.patch.WorldResync.resyncPosition;

/**
 * Invalid Dig Action.
 */
@CheckData(
        name = "InteractDigAction",
        type = CheckType.INTERACT,
        configName = "InteractDigAction",
        description = "Invalid Dig Action",
        decay = 0.55
)
public final class InteractDigAction extends Check implements BlockBreakCheck {
    double maxBuffer;
    long lastFlag;

    public InteractDigAction(PlayerSession player) {
        super(player);
    }

    @Override
    public void onBlockBreak(BlockBreak blockBreak) {
        if (player.packetState.isSlowedByUsingItem()
                && (player.packetState.lastSlotSelected
                == player.packetState.getSlowedByUsingItemSlot()
                || player.packetState.eatingHand == InteractionHand.OFF_HAND)) {
            if (player.getClientVersion().isOlderThanOrEquals(ClientVersion.V_1_7_10)) return;

            if (player.packetState.getSlowedByUsingItemSlot() != player.getLastServerChangeSlot()) {
                return;
            }

            if (blockBreak.action == DiggingAction.START_DIGGING
                    || blockBreak.action == DiggingAction.CANCELLED_DIGGING
                    || blockBreak.action == DiggingAction.FINISHED_DIGGING) {

                if (time() - lastFlag < 500L) {
                    return;
                }

                if (buffer++ > maxBuffer) {
                    if (reportViolation("type= " + blockBreak.action)) {
                        blockBreak.cancel();
                        player.onPacketCancel();
                        resyncPosition(player, blockBreak.position);
                        buffer = 0;
                    }
                }
            } else {
                decayBufferOrViolations();
            }
        }
    }

    @Override
    public void reload() {
        super.reload();
        maxBuffer = getConfig().getDoubleElse("Interacts.buffer.a", 6);
    }
}
