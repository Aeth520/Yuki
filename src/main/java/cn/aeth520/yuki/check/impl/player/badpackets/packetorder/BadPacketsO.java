package cn.aeth520.yuki.check.impl.player.badpackets.packetorder;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.PacketCheck;
import cn.aeth520.yuki.player.PlayerData;
import cn.aeth520.yuki.util.message.LogUtils;

@CheckData(name = "BadPacketsO", description = "Invalid Transaction Order", experimental = true, type = CheckType.BADPACKETS)
public final class BadPacketsO extends Check implements PacketCheck {

    public BadPacketsO(PlayerData player) {
        super(player);
    }

    public void startFlag(String flag, int skips) {
        if (flagAndAlert(flag)) {
            LogUtils.consolePrefixed("&f" + player.getName() + " Skipped &b" + skips + " transaction!");
        }
    }
}