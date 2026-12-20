package cn.aeth520.yuki.check.player.packet;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.PacketCheck;
import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.util.message.Logs;

/**
 * Invalid Transaction Order.
 */
@CheckData(
        name = "PacketTransactionOrder",
        type = CheckType.BADPACKETS,
        description = "Invalid Transaction Order",
        experimental = true
)
public final class PacketTransactionOrder extends Check implements PacketCheck {
    public PacketTransactionOrder(PlayerSession player) {
        super(player);
    }

    public void startFlag(String flag, int skips) {
        if (reportViolation(flag)) {
            Logs.consolePrefixed("&f" + player.getName() + " Skipped &b" + skips + " transaction!");
        }
    }
}
