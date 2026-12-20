package cn.aeth520.yuki.check.player.inventory;

import cn.aeth520.yuki.Yuki;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.InventoryCheck;
import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.util.enums.InventoryDesyncStatus;

import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.manager.server.ServerVersion;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.player.ClientVersion;

@CheckData(
        name = "InventoryUnopened",
        configName = "InventoryUnopened",
        description = "Sent a click window packet without a open inventory",
        setback = 8
)
public final class InventoryUnopened extends InventoryCheck {
    public InventoryUnopened(PlayerSession player) {
        super(player);
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (Yuki.getInstance().getPacketEventsManager().getServerVersion().isNewerThanOrEquals(ServerVersion.V_1_9)
                || player.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_9)) return;

        if (event.getPacketType() == PacketType.Play.Client.CLICK_WINDOW) {
            if (!player.hasInventoryOpen && player.inventoryDesyncStatus == InventoryDesyncStatus.NOT_DESYNCED) {
                if (buffer++ > 3) {
                    if (shouldModifyPackets() && reportViolation()) {
                        event.setCancelled(true);
                        applySetbackIfOverThreshold();
                        player.onPacketCancel();
                    }
                    closeInventory();
                    player.getInventory().requiresRefresh = true;
                }
            } else {
                decayBufferOrViolations();
            }
        }
    }
}
