package cn.aeth520.yuki.predictionengine.movementtick;

import cn.aeth520.yuki.math.vector.Vec3d;
import cn.aeth520.yuki.player.PlayerData;
import cn.aeth520.yuki.predictionengine.predictions.rideable.PredictionEngineRideableLava;
import cn.aeth520.yuki.predictionengine.predictions.rideable.PredictionEngineRideableNormal;
import cn.aeth520.yuki.predictionengine.predictions.rideable.PredictionEngineRideableWater;
import cn.aeth520.yuki.predictionengine.predictions.rideable.PredictionEngineRideableWaterLegacy;
import cn.aeth520.yuki.protocol.nms.BlockProperties;

import com.github.retrooper.packetevents.protocol.player.ClientVersion;

public class MovementTickerLivingVehicle extends MovementTicker {
    protected Vec3d movementInput = new Vec3d();

    public MovementTickerLivingVehicle(PlayerData player) {
        super(player);
    }

    @Override
    public void doWaterMove(float swimSpeed, boolean isFalling, float swimFriction) {
        if (player.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_13)) {
            new PredictionEngineRideableWater(movementInput).guessBestMovement(swimSpeed, player, isFalling, player.gravity, swimFriction);
        } else {
            new PredictionEngineRideableWaterLegacy(movementInput).guessBestMovement(swimSpeed, player, swimFriction);
        }
    }

    @Override
    public void doLavaMove() {
        new PredictionEngineRideableLava(movementInput).guessBestMovement(0.02F, player);
    }

    @Override
    public void doNormalMove(float blockFriction) {
        new PredictionEngineRideableNormal(movementInput).guessBestMovement(BlockProperties.getFrictionInfluencedSpeed(blockFriction, player), player);
    }
}
