package cn.aeth520.yuki.check.combat.reach;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.PacketCheck;
import cn.aeth520.yuki.player.PlayerSession;

/**
 * Check for attack entity.
 */
@CheckData(
        name = "ReachEntity",
        type = CheckType.REACH,
        configName = "ReachEntity",
        description = "Check for attack entity",
        decay = 0.95
)
public final class ReachEntity extends Check implements PacketCheck {
    public ReachEntity(PlayerSession player) {
        super(player);
    }
}
