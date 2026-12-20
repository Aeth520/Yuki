package cn.aeth520.yuki.check.player.crash;

import cn.aeth520.yuki.Yuki;
import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.PacketCheck;
import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.util.inventory.menu.MenuType;

import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.event.PacketSendEvent;
import com.github.retrooper.packetevents.manager.server.ServerVersion;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientClickWindow;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerOpenWindow;

/**
 * Invalid WindClick.
 */
@CheckData(
        name = "CrashWindowClick",
        type = CheckType.CRASH,
        configName = "CrashWindowClick",
        description = "Invalid WindClick"
)
public final class CrashWindowClick extends Check implements PacketCheck {
    private final boolean isSupportedVersion;
    private MenuType type;
    private int lecternId;

    public CrashWindowClick(PlayerSession playerSession) {
        super(playerSession);
        isSupportedVersion = Yuki.getInstance().getPacketEventsManager().getServerVersion().isNewerThanOrEquals(ServerVersion.V_1_14);
        lecternId = -1;
        type = MenuType.UNKNOWN;
    }

    @Override
    public void onPacketSend(PacketSendEvent event) {
        if (event.getPacketType() == PacketType.Play.Server.OPEN_WINDOW && isSupportedVersion) {
            WrapperPlayServerOpenWindow window = new WrapperPlayServerOpenWindow(event);
            this.type = MenuType.getMenuType(window.getType());
            if (type == MenuType.LECTERN) lecternId = window.getContainerId();
        }
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (event.getPacketType() == PacketType.Play.Client.CLICK_WINDOW && isSupportedVersion) {
            WrapperPlayClientClickWindow click = new WrapperPlayClientClickWindow(event);
            int clickType = click.getWindowClickType().ordinal();
            int button = click.getButton();
            int windowId = click.getWindowId();

            if (type == MenuType.LECTERN && windowId > 0 && windowId == lecternId) {
                if (reportViolation("clickType= " + clickType
                        + "\nbutton= " + button) && shouldModifyPackets()) {
                    event.setCancelled(true);
                    player.onPacketCancel();
                    kickPlayer();
                }
            }
        }
    }
}
