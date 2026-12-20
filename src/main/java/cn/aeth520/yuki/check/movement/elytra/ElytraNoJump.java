package cn.aeth520.yuki.check.movement.elytra;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.PostPredictionCheck;
import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.util.update.PredictionComplete;

import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientEntityAction;

/**
 * Started gliding without jumping.
 */
@CheckData(
        name = "ElytraNoJump",
        type = CheckType.ELYTRA,
        configName = "ElytraNoJump",
        description = "Started gliding without jumping",
        experimental = true
)
public final class ElytraNoJump extends Check implements PostPredictionCheck {
    private boolean glide;
    private boolean setback;

    public ElytraNoJump(PlayerSession player) {
        super(player);
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (event.getPacketType() == PacketType.Play.Client.ENTITY_ACTION
                && new WrapperPlayClientEntityAction(event).getAction() == WrapperPlayClientEntityAction.Action.START_FLYING_WITH_ELYTRA
                && player.supportsEndTick()
        ) {
            if (player.packetState.inputSnapshot.jump()) {
                if (reportViolation("no release")) {
                    setback = true;
                    event.setCancelled(true);
                    player.onPacketCancel();
                    player.resyncPose();
                }
            } else {
                glide = true;
            }
        }

        if (isUpdate(event.getPacketType())) {
            if (glide && !player.packetState.inputSnapshot.jump() && reportViolation("no jump")) {
                setback = true;
            }

            glide = false;
        }
    }

    @Override
    public void onPredictionComplete(PredictionComplete predictionComplete) {
        if (setback) {
            setback = false;
            applySetbackIfOverThreshold();
        }
    }
}
