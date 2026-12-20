package cn.aeth520.yuki.check.player.inventory;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.InventoryCheck;
import cn.aeth520.yuki.player.PlayerSession;

import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.event.PacketSendEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;

@CheckData(
        name = "InventoryHeldSlot",
        type = CheckType.INVENTORY,
        configName = "InventoryHeldSlot",
        description = "Invalid held-item change",
        decay = 0.25,
        setback = 6
)
public final class InventoryHeldSlot extends InventoryCheck {
    private long lastTransaction = Long.MAX_VALUE;

    public InventoryHeldSlot(PlayerSession player) {
        super(player);
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        super.onPacketReceive(event);

        if (event.getPacketType() == PacketType.Play.Client.HELD_ITEM_CHANGE) {
            if (player.hasInventoryOpen) {
                if (buffer++ > 4) {
                    if (this.lastTransaction < player.lastTransactionReceived.get()) {
                        if (reportViolation()) {
                            event.setCancelled(true);
                            closeInventory();
                            player.onPacketCancel();
                            player.getInventory().requiresRefresh = true;
                        }
                    }
                }
            }
        } else {
            decayBufferOrViolations();
        }
    }

    @Override
    public void onPacketSend(PacketSendEvent event) {
        if (event.getPacketType() == PacketType.Play.Server.HELD_ITEM_CHANGE) {
            this.lastTransaction = player.lastTransactionSent.get();
        }
    }
}
