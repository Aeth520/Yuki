package cn.aeth520.yuki.util.ghostblock;

import cn.aeth520.yuki.block.collision.shape.CuboidShape;
import cn.aeth520.yuki.entity.TrackedEntity;
import cn.aeth520.yuki.player.PlayerSession;

import com.github.retrooper.packetevents.protocol.player.ClientVersion;

public final class GhostBlocks {
    public static boolean isGhostBlock(PlayerSession player) {
        if (player.uncertaintyWindow.isOrWasNearGlitchyBlock) {
            return true;
        }

        if (player.getClientVersion().isOlderThan(ClientVersion.V_1_9)) {
            CuboidShape largeExpandedBB = player.boundingBox.copy().expand(12, 0.5, 12);

            for (TrackedEntity entity : player.clientEntities.entityMap.values()) {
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
