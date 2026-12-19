package cn.aeth520.yuki.predictionengine.movementtick;

import cn.aeth520.yuki.player.PlayerData;
import cn.aeth520.yuki.predictionengine.predictions.PredictionEngineLava;
import cn.aeth520.yuki.predictionengine.predictions.PredictionEngineNormal;
import cn.aeth520.yuki.predictionengine.predictions.PredictionEngineWater;
import cn.aeth520.yuki.predictionengine.predictions.PredictionEngineWaterLegacy;
import cn.aeth520.yuki.protocol.nms.BlockProperties;

import com.github.retrooper.packetevents.protocol.player.ClientVersion;

public final class MovementTickerPlayer extends MovementTicker {
    public MovementTickerPlayer(PlayerData player) {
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
        new PredictionEngineNormal().guessBestMovement(BlockProperties.getFrictionInfluencedSpeed(blockFriction, player), player);
    }
}
