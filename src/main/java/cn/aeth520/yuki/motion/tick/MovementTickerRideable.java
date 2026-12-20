package cn.aeth520.yuki.motion.tick;

import cn.aeth520.yuki.entity.TrackedEntityRideable;
import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.protocol.nms.Collisions;

import com.github.retrooper.packetevents.protocol.player.ClientVersion;

public class MovementTickerRideable extends MovementTickerLivingVehicle {
    public MovementTickerRideable(PlayerSession player) {
        super(player);

        float f = getSteeringSpeed();

        TrackedEntityRideable boost = ((TrackedEntityRideable) player.clientEntities.getSelf().getRiding());

        if (boost.currentBoostTime++ < boost.boostTimeMax) {
            f += f * 1.15F * player.trigHandler.sin((float) boost.currentBoostTime / (float) boost.boostTimeMax * (float) Math.PI);
        }

        player.speed = f;

    }

    public float getSteeringSpeed() {
        throw new IllegalStateException("Not implemented");
    }

    @Override
    public void livingEntityTravel() {
        super.livingEntityTravel();
        if (player.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_17)) Collisions.handleInsideBlocks(player);
    }
}
