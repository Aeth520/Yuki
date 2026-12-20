package cn.aeth520.yuki.check.combat.reach;

import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.PacketCheck;
import cn.aeth520.yuki.player.PlayerSession;

/**
 * Check for attack entity.
 */
@CheckData(
        name = "ReachEntityRange",
        configName = "ReachEntityRange",
        description = "Check for attack entity",
        decay = 1.25,
        experimental = true
)
public final class ReachEntityRange extends Check implements PacketCheck {
    public ReachEntityRange(PlayerSession player) {
        super(player);
    }
}
