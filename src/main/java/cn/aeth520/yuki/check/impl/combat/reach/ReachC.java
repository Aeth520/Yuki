package cn.aeth520.yuki.check.impl.combat.reach;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.PacketCheck;
import cn.aeth520.yuki.player.PlayerData;

@CheckData(name = "ReachC (Miss)", type = CheckType.REACH, configName = "ReachC", description = "Check for miss attack", decay = 1.0)
public final class ReachC extends Check implements PacketCheck {
    public ReachC(PlayerData player) {
        super(player);
    }
}
