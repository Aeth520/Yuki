package cn.aeth520.yuki.motion.tick;

import cn.aeth520.yuki.entity.TrackedEntityHorse;
import cn.aeth520.yuki.math.vector.Vec3d;
import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.protocol.nms.Collisions;

import com.github.retrooper.packetevents.protocol.attribute.Attributes;
import com.github.retrooper.packetevents.protocol.player.ClientVersion;

public class MovementTickerHorse extends MovementTickerLivingVehicle {
    public MovementTickerHorse(PlayerSession player) {
        super(player);

        TrackedEntityHorse horsePacket = (TrackedEntityHorse) player.clientEntities.getSelf().getRiding();

        if (!horsePacket.hasSaddle) return;

        player.speed = horsePacket.getAttributeValue(Attributes.MOVEMENT_SPEED) + getExtraSpeed();

        float horizInput = player.vehicleFrame.vehicleHorizontal * 0.5F;
        float forwardsInput = player.vehicleFrame.vehicleForward;

        if (forwardsInput <= 0.0F) {
            forwardsInput *= 0.25F;
        }

        this.movementInput = new Vec3d(horizInput, 0, forwardsInput);
        if (movementInput.lengthSquared() > 1) movementInput.normalize();
    }

    public float getExtraSpeed() {
        return 0f;
    }

    @Override
    public void livingEntityAIStep() {
        super.livingEntityAIStep();
        if (player.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_17)) Collisions.handleInsideBlocks(player);
    }
}
