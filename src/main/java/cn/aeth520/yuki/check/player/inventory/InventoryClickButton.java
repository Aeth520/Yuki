package cn.aeth520.yuki.check.player.inventory;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.InventoryCheck;
import cn.aeth520.yuki.player.PlayerSession;

import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.event.PacketSendEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientClickWindow;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerOpenWindow;

@CheckData(
        name = "InventoryClickButton",
        type = CheckType.INVENTORY,
        configName = "InventoryClickButton",
        description = "Inventory click button outside the valid range for the window",
        decay = 0.6
)
public final class InventoryClickButton extends InventoryCheck {
    private int containerType = -1;
    private int containerId = -1;

    public InventoryClickButton(PlayerSession player) {
        super(player);
    }

    @Override
    public void onPacketSend(PacketSendEvent event) {
        if (event.getPacketType() == PacketType.Play.Server.OPEN_WINDOW) {
            WrapperPlayServerOpenWindow window = new WrapperPlayServerOpenWindow(event);
            this.containerType = window.getType();
            this.containerId = window.getContainerId();
        }
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (event.getPacketType() == PacketType.Play.Client.CLICK_WINDOW) {
            WrapperPlayClientClickWindow wrapper = new WrapperPlayClientClickWindow(event);
            WrapperPlayClientClickWindow.WindowClickType clickType = wrapper.getWindowClickType();
            int button = wrapper.getButton();

            boolean flag = switch (clickType) {
                case PICKUP, QUICK_MOVE, CLONE -> button > 2 || button < 0;
                case SWAP -> (button > 8 || button < 0) && button != 40;
                case THROW -> button != 0 && button != 1;
                case QUICK_CRAFT -> button == 3 || button == 7 || button > 10 || button < 0;
                case PICKUP_ALL -> button != 0;
                case UNKNOWN -> true;
            };

            if (flag) {
                if (buffer++ > 3) {
                    if (reportViolation("type= " + clickType.toString().toLowerCase() + "\nbutton= " + button + (wrapper.getWindowId() == containerId ? "\ncontainer= " + containerType : "")) && shouldModifyPackets()) {
                        event.setCancelled(true);
                        closeInventory();
                        player.onPacketCancel();
                    }
                }
            }
        } else {
            decayBufferOrViolations();
        }
    }
}
