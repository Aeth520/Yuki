package cn.aeth520.yuki.check.player.packet;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.PacketCheck;
import cn.aeth520.yuki.player.PlayerSession;

/**
 * Spoofed Interact (ViaForge).
 */
@CheckData(
        name = "PacketInteractSpoof",
        type = CheckType.BADPACKETS,
        configName = "PacketInteractSpoof",
        description = "Spoofed Interact (ViaForge)",
        experimental = true
)
public final class PacketInteractSpoof extends Check implements PacketCheck {
    public PacketInteractSpoof(PlayerSession player) {
        super(player);
    }
}
