package cn.aeth520.yuki.check.impl.combat.reach;


import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.PacketCheck;
import cn.aeth520.yuki.player.PlayerData;

@CheckData(name = "ReachD (Entity)", configName = "ReachD", decay = 1.25, description = "Check for attack entity", experimental = true)
public final class ReachD extends Check implements PacketCheck {
    public ReachD(PlayerData player) {
        super(player);
    }
}
