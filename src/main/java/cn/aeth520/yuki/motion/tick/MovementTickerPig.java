package cn.aeth520.yuki.motion.tick;

import cn.aeth520.yuki.entity.TrackedEntityRideable;
import cn.aeth520.yuki.math.vector.Vec3d;
import cn.aeth520.yuki.player.PlayerData;

import com.github.retrooper.packetevents.protocol.attribute.Attributes;

public final class MovementTickerPig extends MovementTickerRideable {
    public MovementTickerPig(PlayerData player) {
        super(player);
        movementInput = new Vec3d(0, 0, 1);
    }

    @Override
    public float getSteeringSpeed() {
        TrackedEntityRideable pig = (TrackedEntityRideable) player.clientEntities.getSelf().getRiding();
        return (float) pig.getAttributeValue(Attributes.MOVEMENT_SPEED) * 0.225f;
    }
}
