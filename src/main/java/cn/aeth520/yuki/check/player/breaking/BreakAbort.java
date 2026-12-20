package cn.aeth520.yuki.check.player.breaking;

import cn.aeth520.yuki.PluginLoader;
import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.BlockBreakCheck;
import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.util.update.BlockBreak;

import com.github.retrooper.packetevents.protocol.player.ClientVersion;
import com.github.retrooper.packetevents.protocol.player.DiggingAction;
import com.github.retrooper.packetevents.protocol.world.states.WrappedBlockState;
import com.github.retrooper.packetevents.util.Vector3i;

import static cn.aeth520.yuki.protocol.nms.BlockBreakSpeed.getBlockDamage;

/**
 * Abort Break.
 */
@CheckData(
        name = "BreakAbort",
        type = CheckType.BREAK,
        configName = "BreakAbort",
        description = "Abort Break",
        decay = 0.215,
        experimental = true
)
public final class BreakAbort extends Check implements BlockBreakCheck {

    private final int exemptedY = player.getClientVersion().isOlderThan(ClientVersion.V_1_8) ? 255 : (player.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_14) ? -1 : 4095);
    private boolean lastBlockWasInstantBreak = false;
    private Vector3i lastBlock, lastCancelledBlock, lastLastBlock = null;
    private long lastFlag;
    private long lastAbortFlag;

    public BreakAbort(PlayerSession player) {
        super(player);
    }

    private boolean shouldExempt(WrappedBlockState block, int yPos) {
        if (lastLastBlock != null || lastBlock == null)
            return false;

        if (player.getClientVersion().isOlderThan(ClientVersion.V_1_14_4) && yPos != exemptedY)
            return false;

        return player.getClientVersion().isOlderThan(ClientVersion.V_1_14_4) || getBlockDamage(player, block) < 1;
    }

    @Override
    public void onBlockBreak(BlockBreak blockBreak) {
        if (blockBreak.action == DiggingAction.START_DIGGING) {
            final Vector3i pos = blockBreak.position;

            lastBlockWasInstantBreak = getBlockDamage(player, blockBreak.block) >= 1;
            lastCancelledBlock = null;
            lastLastBlock = lastBlock;
            lastBlock = pos;
        }

        if (blockBreak.action == DiggingAction.CANCELLED_DIGGING) {
            final Vector3i pos = blockBreak.position;

            if (!shouldExempt(blockBreak.block, pos.y) && !pos.equals(lastBlock)) {
                if (time() - lastFlag < 400L) {
                    return;
                }

                if (player.getClientVersion().isOlderThan(ClientVersion.V_1_14_4) || (!lastBlockWasInstantBreak && pos.equals(lastCancelledBlock))) {
                    if (reportViolation("action= CANCELLED_DIGGING" + "\nlast= " + PluginLoader.INSTANCE.getTranslations().toUnlabeledString(lastBlock) + "\npos=" + PluginLoader.INSTANCE.getTranslations().toUnlabeledString(pos))) {
                        if (shouldModifyPackets()) {
                            blockBreak.cancel();
                            lastFlag = time();
                        }
                    }
                }
            }

            lastCancelledBlock = pos;
            lastLastBlock = null;
            lastBlock = null;
            return;
        }

        if (blockBreak.action == DiggingAction.FINISHED_DIGGING) {
            final Vector3i pos = blockBreak.position;

            if (!pos.equals(lastCancelledBlock) && (!lastBlockWasInstantBreak || player.getClientVersion().isOlderThan(ClientVersion.V_1_14_4)) && !pos.equals(lastBlock)) {
                if (time() - lastAbortFlag < 600L) {
                    return;
                }
                if (reportViolation("action= FINISHED_DIGGING" + "\nlast=" + PluginLoader.INSTANCE.getTranslations().toUnlabeledString(lastBlock) + "\npos=" + PluginLoader.INSTANCE.getTranslations().toUnlabeledString(pos))) {
                    if (shouldModifyPackets()) {
                        blockBreak.cancel();
                        lastAbortFlag = time();
                    }
                }
            }

            if (player.getClientVersion().isOlderThan(ClientVersion.V_1_14_4)) {
                lastCancelledBlock = null;
                lastLastBlock = null;
                lastBlock = null;
            }
        }
    }
}
