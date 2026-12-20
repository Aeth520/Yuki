package cn.aeth520.yuki.check.combat.autoblock;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.PostPredictionCheck;
import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.util.update.PredictionComplete;

import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.player.DiggingAction;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientPlayerDigging;

import java.util.ArrayList;
import java.util.List;

import static cn.aeth520.yuki.pipeline.packets.patch.WorldResync.resyncPosition;

/**
 * Block break while an entity occupies the targeted position.
 */
@CheckData(
        name = "DiggingWhileEntity",
        type = CheckType.AUTOBLOCK,
        configName = "DiggingWhileEntity",
        description = "Block break while an entity occupies the targeted position",
        decay = 0.865,
        experimental = true
)
public final class DiggingWhileEntity extends Check implements PostPredictionCheck {
    private final List<String> flags = new ArrayList<>();
    boolean entity, block;

    public DiggingWhileEntity(PlayerSession player) {
        super(player);
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (event.getPacketType() == PacketType.Play.Client.PLAYER_DIGGING) {
            WrapperPlayClientPlayerDigging packet = new WrapperPlayClientPlayerDigging(event);
            if (packet.getAction() == DiggingAction.START_DIGGING || packet.getAction() == DiggingAction.FINISHED_DIGGING) {
                block = true;
                if (entity) {
                    if (!player.canSkipTicks()) {
                        if (buffer++ > 5) {
                            if (reportViolation("dig= true")) {
                                player.mitigateDamage();
                                player.onPacketCancel();
                                resyncPosition(player, packet.getBlockPosition());
                            }
                        }
                    } else {
                        flags.add("dig");
                        decayBufferOrViolations();
                    }
                }
            }
        }
    }

    @Override
    public void onPredictionComplete(PredictionComplete predictionComplete) {
        if (!player.canSkipTicks()) {
            if (!shouldModifyPackets()) return;

            if (player.isTickingReliablyFor(3)) {
                for (String verbose : flags) {
                    reportViolation(verbose);
                }
            }

            flags.clear();
        }
    }
}
