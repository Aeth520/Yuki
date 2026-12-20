package cn.aeth520.yuki.check.player.inventory;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.InventoryCheck;
import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.util.update.PredictionComplete;

import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.player.ClientVersion;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientClickWindow;

@CheckData(
        name = "InventorySlotAction",
        type = CheckType.INVENTORY,
        configName = "InventorySlotAction",
        description = "Slot action applied to a slot the window does not expose",
        decay = 0.95
)
public final class InventorySlotAction extends InventoryCheck {
    private int invalid;

    public InventorySlotAction(PlayerSession player) {
        super(player);
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (event.getPacketType() == PacketType.Play.Client.CLICK_WINDOW) {
            final WrapperPlayClientClickWindow.WindowClickType clickType = new WrapperPlayClientClickWindow(event).getWindowClickType();

            if ((clickType == WrapperPlayClientClickWindow.WindowClickType.PICKUP || clickType == WrapperPlayClientClickWindow.WindowClickType.PICKUP_ALL) && player.packetActionProcessor.isQuickMoveClicking() || clickType == WrapperPlayClientClickWindow.WindowClickType.QUICK_MOVE && player.packetActionProcessor.isPickUpClicking()) {
                if (player.getClientVersion().isOlderThanOrEquals(ClientVersion.V_1_8)) {
                    if (buffer++ > 5) {
                        if (reportViolation()) {
                            event.setCancelled(true);
                            closeInventory();
                            player.onPacketCancel();
                            player.getInventory().requiresRefresh = true;
                        }
                    } else {
                        invalid++;
                    }
                } else {
                    decayBufferOrViolations();
                }
            }
        }
    }

    @Override
    public void onPredictionComplete(PredictionComplete predictionComplete) {
        if (!player.canSkipTicks()) return;

        if (player.isTickingReliablyFor(3) && !player.uncertaintyWindow.lastVehicleSwitch.hasOccurredSince(0)) {
            for (; invalid >= 1; invalid--) {
                if (reportViolation()) {
                    player.mitigateDamage();
                }
            }
        }

        invalid = 0;
    }
}
