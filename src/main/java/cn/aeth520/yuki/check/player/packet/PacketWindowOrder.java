package cn.aeth520.yuki.check.player.packet;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.PostPredictionCheck;
import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.util.update.PredictionComplete;

import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientClientStatus;

import java.util.ArrayDeque;

/**
 * Window packets arriving out of the order the client produces.
 */
@CheckData(
        name = "PacketWindowOrder",
        type = CheckType.BADPACKETS,
        configName = "PacketWindowOrder",
        description = "Window packets arriving out of the order the client produces",
        decay = 0.75
)
public final class PacketWindowOrder extends Check implements PostPredictionCheck {
    private final ArrayDeque<String> flags = new ArrayDeque<>();

    public PacketWindowOrder(PlayerSession player) {
        super(player);
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (event.getPacketType() == PacketType.Play.Client.CLIENT_STATUS) {
            if (new WrapperPlayClientClientStatus(event).getAction() == WrapperPlayClientClientStatus.Action.OPEN_INVENTORY_ACHIEVEMENT) {
                if (player.packetActionProcessor.isClickingInInventory()
                        || player.packetActionProcessor.isClosingInventory()) {
                    String verbose = "(Opening)\nclicking=" + player.packetActionProcessor.isClickingInInventory() + "\nclosing=" + player.packetActionProcessor.isClosingInventory();
                    if (!player.canSkipTicksPreVia()) {
                        reportViolation(verbose);
                    } else {
                        flags.add(verbose);
                    }
                }
            }
        }

        if (event.getPacketType() == PacketType.Play.Client.CLICK_WINDOW
                || event.getPacketType() == PacketType.Play.Client.CLOSE_WINDOW) {
            if (player.packetActionProcessor.isOpeningInventory()) {
                String verbose = event.getPacketType() == PacketType.Play.Client.CLICK_WINDOW ? "click" : "close";
                if (!player.canSkipTicksPreVia()) {
                    if (reportViolation(verbose)) {
                        event.setCancelled(true);
                        player.onPacketCancel();
                    }
                } else {
                    flags.add(verbose);
                }
            }
        }
    }

    @Override
    public void onPredictionComplete(PredictionComplete predictionComplete) {
        if (!player.canSkipTicksPreVia()) return;

        if (player.isTickingReliablyFor(3)) {
            for (String verbose : flags) {
                reportViolation(verbose);
            }
        }

        flags.clear();
    }
}
