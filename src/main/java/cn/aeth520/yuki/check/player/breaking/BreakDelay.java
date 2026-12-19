package cn.aeth520.yuki.check.player.breaking;

import cn.aeth520.yuki.PluginLoader;
import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.BlockBreakCheck;
import cn.aeth520.yuki.math.MathUtil;
import cn.aeth520.yuki.player.PlayerData;
import cn.aeth520.yuki.util.message.LogUtils;
import cn.aeth520.yuki.util.update.BlockBreak;
import cn.aeth520.yuki.util.update.PredictionComplete;

import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.protocol.player.ClientVersion;
import com.github.retrooper.packetevents.protocol.player.DiggingAction;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientPlayerFlying;

/**
 * No break delay.
 */
@CheckData(
        name = "BreakDelay",
        type = CheckType.BREAK,
        configName = "BreakDelay",
        description = "No break delay",
        decay = 0.235,
        experimental = true
)
public final class BreakDelay extends Check implements BlockBreakCheck {
    private boolean hasFinished;
    private int flags;
    private int minTicks;
    private int ticks;

    public BreakDelay(PlayerData player) {
        super(player);
    }

    @Override
    public void onBlockBreak(BlockBreak blockBreak) {
        if (blockBreak.action == DiggingAction.START_DIGGING) {
            if (hasFinished) {
                if (player.getClientVersion().isOlderThanOrEquals(ClientVersion.V_1_8)) {
                    if (reportViolation()) {
                        blockBreak.cancel();
                    }
                } else {
                    flags++;
                }
            }
        }

        if (blockBreak.action == DiggingAction.FINISHED_DIGGING) {
            hasFinished = true;
            ticks = 0;
        }

        if (blockBreak.action == DiggingAction.START_DIGGING
                && player.getClientVersion().isOlderThanOrEquals(ClientVersion.V_1_8)
                && ticks < minTicks
                && PluginLoader.INSTANCE.getConfigManager().isMitigateInvalidBreak()) {
            blockBreak.cancel();
            LogUtils.mitigate("&b" + player.getName() + "&7 has been reset break (&b" + ticks + "&7)");
        }
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (WrapperPlayClientPlayerFlying.isFlying(event.getPacketType()) && !player.packetStateData.lastPacketWasTeleport && !player.packetStateData.lastPacketWasOnePointSeventeenDuplicate) {
            hasFinished = false;
            ticks++;
        }
    }

    @Override
    public void onPredictionComplete(PredictionComplete predictionComplete) {
        if (!player.skippedTickInActualMovement) {
            for (; flags > 0; flags--) {
                reportViolation();
            }
        }

        flags = 0;
    }

    @Override
    public void reload() {
        super.reload();
        minTicks = MathUtil.clamp(getConfig().getIntElse("mitigates.tick-break.min-delay", 3), 0, 6);
    }
}
