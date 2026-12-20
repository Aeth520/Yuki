package cn.aeth520.yuki.check.player.packet;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.PacketCheck;
import cn.aeth520.yuki.player.PlayerSession;

/**
 * Interacted with non-existent entity.
 */
@CheckData(
        name = "PacketEntityExistence",
        type = CheckType.BADPACKETS,
        configName = "PacketEntityExistence",
        description = "Interacted with non-existent entity"
)
public final class PacketEntityExistence extends Check implements PacketCheck {
    public PacketEntityExistence(PlayerSession player) {
        super(player);
    }
}
