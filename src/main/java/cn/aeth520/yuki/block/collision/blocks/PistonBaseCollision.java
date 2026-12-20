package cn.aeth520.yuki.block.collision.blocks;

import cn.aeth520.yuki.block.collision.datatypes.VoxelShape;
import cn.aeth520.yuki.block.collision.datatypes.ShapeFactory;
import cn.aeth520.yuki.block.collision.datatypes.SixteenthShape;
import cn.aeth520.yuki.block.collision.datatypes.CuboidShape;
import cn.aeth520.yuki.player.PlayerData;

import com.github.retrooper.packetevents.protocol.player.ClientVersion;
import com.github.retrooper.packetevents.protocol.world.states.WrappedBlockState;

public final class PistonBaseCollision implements ShapeFactory {
    @Override
    public VoxelShape fetch(PlayerData player, ClientVersion version, WrappedBlockState block, int x, int y, int z) {
        if (!block.isExtended()) return new CuboidShape(0, 0, 0, 1, 1, 1, true);

        return switch (block.getFacing()) {
            case UP -> new SixteenthShape(0, 0, 0, 16, 12, 16);
            case NORTH -> new SixteenthShape(0, 0, 4, 16, 16, 16);
            case SOUTH -> new SixteenthShape(0, 0, 0, 16, 16, 12);
            case WEST -> new SixteenthShape(4, 0, 0, 16, 16, 16);
            case EAST -> new SixteenthShape(0, 0, 0, 12, 16, 16);
            default -> new SixteenthShape(0, 4, 0, 16, 16, 16);
        };
    }
}
