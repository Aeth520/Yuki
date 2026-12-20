package cn.aeth520.yuki.check.movement.noslow;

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

import static com.github.retrooper.packetevents.protocol.potion.PotionTypes.BLINDNESS;

/**
 * Ignore Blindness Potion.
 */
@CheckData(
        name = "NoSlowBlindness",
        type = CheckType.NOSLOW,
        configName = "NoSlowBlindness",
        description = "Ignore Blindness Potion",
        decay = 0.18
)
public final class NoSlowBlindness extends Check implements PostPredictionCheck {
    public boolean startedSprintingBeforeBlind = false;

    public NoSlowBlindness(PlayerSession player) {
        super(player);
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (event.getPacketType() == PacketType.Play.Client.ENTITY_ACTION) {
            if (new WrapperPlayClientEntityAction(event).getAction() == WrapperPlayClientEntityAction.Action.START_SPRINTING) {
                startedSprintingBeforeBlind = false;
            }

        }
    }

    @Override
    public void onPredictionComplete(PredictionComplete predictionComplete) {
        if (!predictionComplete.isChecked()) {
            return;
        }

        if (player.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_17)) {
            return;
        }

        if (player.getRespawnTick() < 60L) {
            return;
        }

        if (predictionComplete.getData().isTeleport() || player.getSetbackTeleportUtil().shouldBlockMovement()) {
            return;
        }

        if (player.clientEntities.getSelf().hasPotionEffect(BLINDNESS)) {
            if (player.isSprinting && !startedSprintingBeforeBlind) {
                if (reportViolation("")) applySetbackIfOverThreshold();
            } else decayViolations();
        }
    }
}
