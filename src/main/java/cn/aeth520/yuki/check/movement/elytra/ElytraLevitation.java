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
import com.github.retrooper.packetevents.protocol.potion.PotionTypes;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientEntityAction;

/**
 * Started gliding with levitation.
 */
@CheckData(
        name = "ElytraLevitation",
        type = CheckType.ELYTRA,
        configName = "ElytraLevitation",
        description = "Started gliding with levitation"
)
public final class ElytraLevitation extends Check implements PostPredictionCheck {
    private boolean setback;

    public ElytraLevitation(PlayerSession player) {
        super(player);
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (event.getPacketType() == PacketType.Play.Client.ENTITY_ACTION
                && new WrapperPlayClientEntityAction(event).getAction() == WrapperPlayClientEntityAction.Action.START_FLYING_WITH_ELYTRA
                && player.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_16)
                && player.clientEntities.getSelf().hasPotionEffect(PotionTypes.LEVITATION)
                && reportViolation()
        ) {
            event.setCancelled(true);
            player.onPacketCancel();
            player.resyncPose();
            setback = true;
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
