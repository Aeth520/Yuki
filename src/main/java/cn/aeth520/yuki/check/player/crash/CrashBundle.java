package cn.aeth520.yuki.check.player.crash;

import cn.aeth520.yuki.Yuki;
import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.PacketCheck;
import cn.aeth520.yuki.player.PlayerSession;

import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.manager.server.ServerVersion;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientSelectBundleItem;

/**
 * Bundle crash.
 */
@CheckData(
        name = "CrashBundle",
        type = CheckType.CRASH,
        configName = "CrashBundle",
        description = "Bundle crash"
)
public class CrashBundle extends Check implements PacketCheck {
    public CrashBundle(PlayerSession player) {
        super(player);
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (event.getPacketType() != PacketType.Play.Client.SELECT_BUNDLE_ITEM) {
            return;
        }

        if (Yuki.getInstance().getPacketEventsManager()
                .getServerVersion().isOlderThanOrEquals(ServerVersion.V_1_17)) {
            return;
        }

        final WrapperPlayClientSelectBundleItem selectBundleItem = new WrapperPlayClientSelectBundleItem(event);
        final int selIndex = selectBundleItem.getSelectedItemIndex();

        if (selIndex >= -1) {
            return;
        }

        if (reportViolation("s= " + selectBundleItem.getSelectedItemIndex())) {
            event.setCancelled(true);
            player.getSetbackTeleportUtil().executeNonSimulatingSetback();
            kickPlayer();
        }
    }
}
