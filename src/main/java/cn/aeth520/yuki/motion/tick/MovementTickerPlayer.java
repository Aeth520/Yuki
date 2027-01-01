package cn.aeth520.yuki.motion.tick;

import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.motion.engine.PredictionEngineLava;
import cn.aeth520.yuki.motion.engine.PredictionEngineNormal;
import cn.aeth520.yuki.motion.engine.PredictionEngineWater;
import cn.aeth520.yuki.motion.engine.PredictionEngineWaterLegacy;
import cn.aeth520.yuki.protocol.nms.BlockProperties;

import com.github.retrooper.packetevents.protocol.player.ClientVersion;

public final class MovementTickerPlayer extends MovementTicker {
    public MovementTickerPlayer(PlayerSession player) {
        super(player);
    }

    @Override
    public void doWaterMove(float swimSpeed, boolean isFalling, float swimFriction) {
        if (player.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_13)) {
            new PredictionEngineWater().guessBestMovement(swimSpeed, player, isFalling, player.gravity, swimFriction);
        } else {
            new PredictionEngineWaterLegacy().guessBestMovement(swimSpeed, player, swimFriction);
        }
    }

    @Override
    public void doLavaMove() {
        new PredictionEngineLava().guessBestMovement(0.02F, player);
    }

    @Override
    public void doNormalMove(float blockFriction) {
        new PredictionEngineNormal(blockFriction).guessBestMovement(BlockProperties.getFrictionInfluencedSpeed(blockFriction, player), player);
    }
}
