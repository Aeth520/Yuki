package cn.aeth520.yuki.protocol.nms;

import cn.aeth520.yuki.math.vector.Vec3d;
import cn.aeth520.yuki.player.PlayerSession;

import com.github.retrooper.packetevents.protocol.attribute.Attributes;
import com.github.retrooper.packetevents.protocol.player.ClientVersion;
import com.github.retrooper.packetevents.protocol.potion.PotionTypes;
import com.github.retrooper.packetevents.util.Vector3d;

import java.util.OptionalInt;

public final class JumpPower {
    public static void jumpFromGround(PlayerSession player, Vec3d vector) {
        float jumpPower = getJumpPower(player);

        final OptionalInt jumpBoost = player.clientEntities.getPotionLevelForPlayer(PotionTypes.JUMP_BOOST);
        if (jumpBoost.isPresent()) {
            jumpPower += 0.1f * (jumpBoost.getAsInt() + 1);
        }

        if (player.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_20_5) && jumpPower <= 1.0E-5F) return;

        vector.setY(player.getClientVersion().isOlderThan(ClientVersion.V_1_21_2) ? jumpPower : Math.max(jumpPower, vector.getY()));

        if (player.isSprinting) {
            float radRotation = player.yaw * ((float) Math.PI / 180);
            vector.add(new Vec3d(-player.trigHandler.sin(radRotation) * 0.2, 0.0, player.trigHandler.cos(radRotation) * 0.2));
        }
    }

    public static float getJumpPower(PlayerSession player) {
        return (float) player.clientEntities.getSelf().getAttributeValue(Attributes.JUMP_STRENGTH) * getPlayerJumpFactor(player);
    }

    public static float getPlayerJumpFactor(PlayerSession player) {
        return BlockProperties.onHoneyBlock(player, player.supportBlock, new Vector3d(player.lastX, player.lastY, player.lastZ)) ? 0.5f : 1f;
    }
}
