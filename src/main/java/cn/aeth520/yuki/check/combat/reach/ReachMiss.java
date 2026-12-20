package cn.aeth520.yuki.check.combat.reach;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.PacketCheck;
import cn.aeth520.yuki.player.PlayerSession;

/**
 * Check for miss attack.
 */
@CheckData(
        name = "ReachMiss",
        type = CheckType.REACH,
        configName = "ReachMiss",
        description = "Check for miss attack",
        decay = 1.0
)
public final class ReachMiss extends Check implements PacketCheck {
    public ReachMiss(PlayerSession player) {
        super(player);
    }
}
