package cn.aeth520.yuki.predictionengine.movementtick;

import cn.aeth520.yuki.entity.PacketEntityRideable;
import cn.aeth520.yuki.math.vector.Vector3dm;
import cn.aeth520.yuki.player.PlayerData;

import com.github.retrooper.packetevents.protocol.attribute.Attributes;

public final class MovementTickerPig extends MovementTickerRideable {
    public MovementTickerPig(PlayerData player) {
        super(player);
        movementInput = new Vector3dm(0, 0, 1);
    }

    @Override
    public float getSteeringSpeed() {
        PacketEntityRideable pig = (PacketEntityRideable) player.compensatedEntities.getSelf().getRiding();
        return (float) pig.getAttributeValue(Attributes.MOVEMENT_SPEED) * 0.225f;
    }
}
