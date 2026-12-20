package cn.aeth520.yuki.protocol.nms;

import cn.aeth520.yuki.player.PlayerSession;

public final class CheckIfChunksLoaded {

    public static boolean isChunksUnloadedAt(PlayerSession player, int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
        if (maxY < player.clientWorld.getMinHeight() || minY >= player.clientWorld.getMaxHeight()) {
            return true;
        }

        int chunkMinX = minX >> 4;
        int chunkMinZ = minZ >> 4;
        int chunkMaxX = maxX >> 4;
        int chunkMaxZ = maxZ >> 4;

        for (int x = chunkMinX; x <= chunkMaxX; x++) {
            for (int z = chunkMinZ; z <= chunkMaxZ; z++) {
                if (player.clientWorld.getChunk(x, z) == null) {
                    return true;
                }
            }
        }
        return false;
    }
}
