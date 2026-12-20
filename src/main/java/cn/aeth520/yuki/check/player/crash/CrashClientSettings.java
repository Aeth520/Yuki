package cn.aeth520.yuki.check.player.crash;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.player.exploit.ExploitLog4j;
import cn.aeth520.yuki.check.type.PacketCheck;
import cn.aeth520.yuki.player.PlayerSession;

import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientSettings;

/**
 * Invalid ClientSettings.
 */
@CheckData(
        name = "CrashClientSettings",
        type = CheckType.CRASH,
        configName = "CrashClientSettings",
        description = "Invalid ClientSettings"
)
public final class CrashClientSettings extends Check implements PacketCheck {
    public CrashClientSettings(PlayerSession playerSession) {
        super(playerSession);
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (event.getPacketType() == PacketType.Play.Client.CLIENT_SETTINGS) {
            WrapperPlayClientSettings wrapper = new WrapperPlayClientSettings(event);

            int viewDistance = wrapper.getViewDistance();

            final ExploitLog4j exploitA = player.checkManager.getCheck(ExploitLog4j.class);

            boolean invalidLocale = exploitA.checkString(wrapper.getLocale());

            if (viewDistance < 2) {
                if (reportViolation("d= " + viewDistance) && shouldModifyPackets()) {
                    wrapper.setViewDistance(2);
                }
                if (invalidLocale) wrapper.setLocale("en_us");
            }
        }
    }
}
