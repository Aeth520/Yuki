package cn.aeth520.yuki.check.impl.player.badpackets;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.PacketCheck;
import cn.aeth520.yuki.player.PlayerData;

@CheckData(name = "BadPacketsK", type = CheckType.BADPACKETS)
public final class BadPacketsK extends Check implements PacketCheck {

    public BadPacketsK(PlayerData player) {
        super(player);
    }

}
