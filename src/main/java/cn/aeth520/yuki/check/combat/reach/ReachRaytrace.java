package cn.aeth520.yuki.check.combat.reach;

import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.PacketCheck;
import cn.aeth520.yuki.player.PlayerSession;

import org.jetbrains.annotations.NotNull;

/**
 * Check for attack entity.
 */
@CheckData(
        name = "ReachRaytrace",
        configName = "ReachRaytrace",
        description = "Check for attack entity"
)
public class ReachRaytrace extends Check implements PacketCheck {
    public ReachRaytrace(@NotNull PlayerSession player) {
        super(player);
    }
}
