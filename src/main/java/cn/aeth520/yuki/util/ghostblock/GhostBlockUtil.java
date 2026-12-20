package cn.aeth520.yuki.util.ghostblock;

import cn.aeth520.yuki.block.collision.datatypes.CuboidShape;
import cn.aeth520.yuki.entity.PacketEntity;
import cn.aeth520.yuki.player.PlayerData;

import com.github.retrooper.packetevents.protocol.player.ClientVersion;

public final class GhostBlockUtil {
    public static boolean isGhostBlock(PlayerData player) {
        if (player.uncertaintyHandler.isOrWasNearGlitchyBlock) {
            return true;
        }

        if (player.getClientVersion().isOlderThan(ClientVersion.V_1_9)) {
            CuboidShape largeExpandedBB = player.boundingBox.copy().expand(12, 0.5, 12);

            for (PacketEntity entity : player.clientEntities.entityMap.values()) {
                if (entity.isBoat()) {
                    if (entity.getPossibleCollisionBoxes().isIntersected(largeExpandedBB)) {
                        return true;
                    }
                }
            }
        }

        return false;
    }
}
