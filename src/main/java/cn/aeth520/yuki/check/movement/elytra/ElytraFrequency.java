package cn.aeth520.yuki.check.movement.elytra;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.PostPredictionCheck;
import cn.aeth520.yuki.check.util.exempts.types.ExemptType;
import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.util.update.PredictionComplete;

import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.player.ClientVersion;
import com.github.retrooper.packetevents.protocol.player.GameMode;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientEntityAction;

/**
 * Started gliding too frequently.
 */
@CheckData(
        name = "ElytraFrequency",
        type = CheckType.ELYTRA,
        configName = "ElytraFrequency",
        description = "Started gliding too frequently"
)
public final class ElytraFrequency extends Check implements PostPredictionCheck {
    public boolean exempt;
    private boolean glideThisTick;
    private boolean glideLastTick;
    private boolean setback;
    private int flags;

    public ElytraFrequency(PlayerSession player) {
        super(player);
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (player.getClientVersion().isOlderThanOrEquals(ClientVersion.V_1_8)) {
            return;
        }

        if (player.gamemode == GameMode.SPECTATOR) {
            glideThisTick = glideLastTick = false;
        }

        if (isExempt(ExemptType.RESPAWN, ExemptType.TELEPORT)) {
            glideThisTick = glideLastTick = false;
        }

        if (event.getPacketType() == PacketType.Play.Client.ENTITY_ACTION && new WrapperPlayClientEntityAction(event).getAction() == WrapperPlayClientEntityAction.Action.START_FLYING_WITH_ELYTRA && !exempt) {
            if (glideThisTick || glideLastTick) {
                if (player.canSkipTicksPreVia()) {
                    flags++;
                } else {
                    if (reportViolation()) {
                        setback = true;
                        event.setCancelled(true);
                        player.onPacketCancel();
                        player.resyncPose();
                    }
                }
            }

            glideThisTick = true;
        }

        if (isTickPacket(event.getPacketType())) {
            glideLastTick = glideThisTick;
            glideThisTick = exempt = false;
        }
    }

    @Override
    public void onPredictionComplete(PredictionComplete predictionComplete) {
        if (player.canSkipTicksPreVia()) {
            if (player.isTickingReliablyFor(3)) {
                for (; flags > 0; flags--) {
                    reportViolation();
                }
            }

            flags = 0;
            setback = false;
        }

        if (setback) {
            setback = false;
            applySetbackIfOverThreshold();
        }
    }
}
