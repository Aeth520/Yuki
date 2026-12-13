package cn.aeth520.yuki.check.impl.movement.vehicle.nosaddle;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.PostPredictionCheck;
import cn.aeth520.yuki.player.PlayerData;

@CheckData(name = "NoSaddleB", type = CheckType.ENTITY)
public final class NoSaddleB extends Check implements PostPredictionCheck {
    public NoSaddleB(PlayerData player) {
        super(player);
    }

    public void rewardPlayer() {
        rewardVL();
    }
}
