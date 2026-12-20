package cn.aeth520.yuki.block.collision.shape;

import cn.aeth520.yuki.player.PlayerSession;

import com.github.retrooper.packetevents.protocol.player.ClientVersion;
import com.github.retrooper.packetevents.protocol.world.states.WrappedBlockState;

public interface ShapeFactory {
    VoxelShape fetch(PlayerSession player, ClientVersion version, WrappedBlockState block, int x, int y, int z);
}
