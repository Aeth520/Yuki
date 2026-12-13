package cn.aeth520.yuki.check.impl.player.badpackets;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.PacketCheck;
import cn.aeth520.yuki.player.PlayerData;

@CheckData(name = "BadPacketsN (Attack)", type = CheckType.BADPACKETS, configName = "BadPacketsN", description = "Interacted with non-existent entity")
public final class BadPacketsN extends Check implements PacketCheck {
    public BadPacketsN(PlayerData player) {
        super(player);
    }
}
