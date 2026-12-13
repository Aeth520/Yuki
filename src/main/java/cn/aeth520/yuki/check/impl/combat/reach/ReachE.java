package cn.aeth520.yuki.check.impl.combat.reach;

import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.PacketCheck;
import cn.aeth520.yuki.player.PlayerData;
import org.jetbrains.annotations.NotNull;

@CheckData(name = "ReachE (Raytrace)", configName = "ReachE", description = "Check for attack entity")
public class ReachE extends Check implements PacketCheck {

    public ReachE(@NotNull PlayerData player) {
        super(player);
    }
}
