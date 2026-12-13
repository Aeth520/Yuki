package cn.aeth520.yuki.check.impl.combat.reach;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.PacketCheck;
import cn.aeth520.yuki.player.PlayerData;

@CheckData(name = "ReachB (Entity)", type = CheckType.REACH, configName = "ReachB", decay = 0.95, description = "Check for attack entity")
public final class ReachB extends Check implements PacketCheck {
    public ReachB(PlayerData player) {
        super(player);
    }
}
