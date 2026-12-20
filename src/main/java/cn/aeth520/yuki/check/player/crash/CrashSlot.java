package cn.aeth520.yuki.check.player.crash;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.PacketCheck;
import cn.aeth520.yuki.player.PlayerSession;

import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientClickWindow;

/**
 * Invalid Slot.
 */
@CheckData(
        name = "CrashSlot",
        type = CheckType.CRASH,
        configName = "CrashSlot",
        description = "Invalid Slot"
)
public final class CrashSlot extends Check implements PacketCheck {
    public CrashSlot(PlayerSession playerSession) {
        super(playerSession);
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (event.getPacketType() == PacketType.Play.Client.CLICK_WINDOW) {
            WrapperPlayClientClickWindow click = new WrapperPlayClientClickWindow(event);

            final WrapperPlayClientClickWindow.WindowClickType clickType = click.getWindowClickType();
            final int button = click.getButton();
            final int windowId = click.getWindowId();
            final int slot = click.getSlot();

            if ((clickType == WrapperPlayClientClickWindow.WindowClickType.QUICK_MOVE || clickType == WrapperPlayClientClickWindow.WindowClickType.SWAP) && windowId >= 0 && button < 0) {
                if (reportViolation("clickType=" + clickType + "\nbutton=" + button)) {
                    event.setCancelled(true);
                    player.onPacketCancel();
                }
            } else if (windowId >= 0 && clickType == WrapperPlayClientClickWindow.WindowClickType.SWAP && slot < 0) {
                if (reportViolation("clickType=" + clickType + "\nbutton=" + button + "\nslot=" + slot)) {
                    event.setCancelled(true);
                    player.onPacketCancel();
                }
            }

        }
    }

}
