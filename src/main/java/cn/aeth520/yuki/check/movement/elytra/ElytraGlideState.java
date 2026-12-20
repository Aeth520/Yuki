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
 * Elytra glide state inconsistent with the server-side firework state.
 */
@CheckData(
        name = "ElytraGlideState",
        type = CheckType.ELYTRA,
        configName = "ElytraGlideState",
        description = "Elytra glide state inconsistent with the server-side firework state",
        experimental = true
)
public final class ElytraGlideState extends Check implements PostPredictionCheck {
    private boolean setback;

    public ElytraGlideState(PlayerSession player) {
        super(player);
    }

    public void onStartGliding(PacketReceiveEvent event) {
        if (player.getClientVersion().isOlderThanOrEquals(ClientVersion.V_1_8)) {
            return;
        }

        if (player.isGliding && reportViolation()) {
            setback = true;
            event.setCancelled(true);
            player.onPacketCancel();
        } else if (player.wasGliding
                && player.isSprinting
                && player.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_21_4)) {
            if (shouldModifyPackets()) {
                event.setCancelled(true);
                player.onPacketCancel();
                player.resyncPose();
                setback = true;
            }
        }
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (player.getClientVersion().isOlderThan(ClientVersion.V_1_15) && event.getPacketType() == PacketType.Play.Client.ENTITY_ACTION
                && new WrapperPlayClientEntityAction(event).getAction() == WrapperPlayClientEntityAction.Action.START_FLYING_WITH_ELYTRA
        ) onStartGliding(event);
    }

    @Override
    public void onPredictionComplete(PredictionComplete predictionComplete) {
        if (setback) {
            applySetbackIfOverThreshold();
            setback = false;
        }
    }
}
