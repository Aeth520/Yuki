package cn.aeth520.yuki.check.movement.elytra;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.PostPredictionCheck;
import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.util.update.PredictionComplete;

import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.player.ClientVersion;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientEntityAction;

/**
 * Started gliding without an elytra.
 */
@CheckData(
        name = "ElytraNoItem",
        type = CheckType.ELYTRA,
        configName = "ElytraNoItem",
        description = "Started gliding without an elytra",
        decay = 0.46,
        experimental = true
)
public final class ElytraNoItem extends Check implements PostPredictionCheck {
    private boolean setback;

    public ElytraNoItem(PlayerSession player) {
        super(player);
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (player.getClientVersion().isOlderThanOrEquals(ClientVersion.V_1_8)) {
            return;
        }

        if (event.getPacketType() == PacketType.Play.Client.ENTITY_ACTION
                && new WrapperPlayClientEntityAction(event).getAction() == WrapperPlayClientEntityAction.Action.START_FLYING_WITH_ELYTRA
                && !player.canGlide()
        ) {
            if (buffer++ > 8) {
                if (reportViolation()) {
                    event.setCancelled(true);
                    player.onPacketCancel();
                    player.resyncPose();
                    setback = true;
                }
            }
        } else {
            decayBufferOrViolations();
        }
    }

    @Override
    public void onPredictionComplete(PredictionComplete predictionComplete) {
        if (setback) {
            applySetbackIfOverThreshold();
            setback = false;
        }
    }
}
