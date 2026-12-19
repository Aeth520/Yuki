package cn.aeth520.yuki.check.player.packet;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.PacketCheck;
import cn.aeth520.yuki.player.PlayerData;

/**
 * Keep-alive echoed without the round trip the ping implies.
 */
@CheckData(
        name = "PacketKeepAliveEcho",
        type = CheckType.BADPACKETS,
        description = "Keep-alive echoed without the round trip the ping implies"
)
public final class PacketKeepAliveEcho extends Check implements PacketCheck {
    public PacketKeepAliveEcho(PlayerData player) {
        super(player);
    }

}
