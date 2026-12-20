package cn.aeth520.yuki.check.player.packet;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.PostPredictionCheck;
import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.util.update.PredictionComplete;

import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.player.DiggingAction;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientClientStatus;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientPlayerDigging;

import java.util.ArrayDeque;

/**
 * Sprint action packet inconsistent with the movement state.
 */
@CheckData(
        name = "PacketSprintAction",
        type = CheckType.BADPACKETS,
        configName = "PacketSprintAction",
        description = "Sprint action packet inconsistent with the movement state",
        decay = 1.0
)
public final class PacketSprintAction extends Check implements PostPredictionCheck {
    private final ArrayDeque<String> flags = new ArrayDeque<>();

    public PacketSprintAction(PlayerSession player) {
        super(player);
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (event.getPacketType() == PacketType.Play.Client.INTERACT_ENTITY
                || event.getPacketType() == PacketType.Play.Client.PLAYER_BLOCK_PLACEMENT
                || event.getPacketType() == PacketType.Play.Client.USE_ITEM
                || event.getPacketType() == PacketType.Play.Client.PICK_ITEM
                || event.getPacketType() == PacketType.Play.Client.PLAYER_DIGGING
                || (event.getPacketType() == PacketType.Play.Client.CLIENT_STATUS
                && new WrapperPlayClientClientStatus(event).getAction() == WrapperPlayClientClientStatus.Action.OPEN_INVENTORY_ACHIEVEMENT)
        ) if (player.packetActionProcessor.isSprinting()) {
            String verbose = "action= " + (event.getPacketType() == PacketType.Play.Client.INTERACT_ENTITY ? "interact"
                    : event.getPacketType() == PacketType.Play.Client.PLAYER_BLOCK_PLACEMENT ? "place"
                    : event.getPacketType() == PacketType.Play.Client.USE_ITEM ? "use"
                    : event.getPacketType() == PacketType.Play.Client.PICK_ITEM ? "pick"
                    : event.getPacketType() == PacketType.Play.Client.PLAYER_DIGGING ? "dig"
                    : ",openInventory")
                    + "\nisSprinting= " + player.packetActionProcessor.isSprinting()
                    + "\nsneaking= " + player.packetActionProcessor.isSneaking();
            if (!player.canSkipTicksPreVia() && !player.isClientACUser()) {
                if (buffer++ > 5) {
                    if (reportViolation(verbose)) {
                        if (event.getPacketType() == PacketType.Play.Client.PLAYER_DIGGING
                                && new WrapperPlayClientPlayerDigging(event).getAction() == DiggingAction.RELEASE_USE_ITEM
                        ) return;

                        event.setCancelled(true);
                        player.mitigateDamage();
                        player.onPacketCancel();
                    }
                }
            } else {
                flags.add(verbose);
                decayBufferOrViolations();
            }
        }
    }

    @Override
    public void onPredictionComplete(PredictionComplete predictionComplete) {
        if (!player.canSkipTicksPreVia()) return;

        if (player.isTickingReliablyFor(3)) {
            for (String verbose : flags) {
                if (buffer++ > 5) {
                    if (reportViolation(verbose)) {
                        player.mitigateDamage();
                    }
                }
            }
        }

        flags.clear();
    }
}
