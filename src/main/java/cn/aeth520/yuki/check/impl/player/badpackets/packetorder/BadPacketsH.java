package cn.aeth520.yuki.check.impl.player.badpackets.packetorder;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.PacketCheck;
import cn.aeth520.yuki.player.PlayerData;

@CheckData(name = "BadPacketsH (Interact)", type = CheckType.BADPACKETS, configName = "BadPacketsH", description = "Spoofed Interact (ViaForge)", experimental = true)
public final class BadPacketsH extends Check implements PacketCheck {
    public BadPacketsH(final PlayerData player) {
        super(player);
    }
}
