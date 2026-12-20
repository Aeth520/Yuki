package cn.aeth520.yuki.block.collision.behaviour;

import cn.aeth520.yuki.block.collision.shape.VoxelShape;
import cn.aeth520.yuki.block.collision.shape.ShapeFactory;
import cn.aeth520.yuki.block.collision.shape.SixteenthShape;
import cn.aeth520.yuki.block.collision.shape.CuboidShape;
import cn.aeth520.yuki.player.PlayerSession;

import com.github.retrooper.packetevents.protocol.player.ClientVersion;
import com.github.retrooper.packetevents.protocol.world.states.WrappedBlockState;

public final class PistonBaseCollision implements ShapeFactory {
    @Override
    public VoxelShape fetch(PlayerSession player, ClientVersion version, WrappedBlockState block, int x, int y, int z) {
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
