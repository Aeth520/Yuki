package cn.aeth520.yuki.block.collision.behaviour;

import cn.aeth520.yuki.block.collision.shape.VoxelShape;
import cn.aeth520.yuki.block.collision.shape.ShapeFactory;
import cn.aeth520.yuki.block.collision.shape.EmptyShape;
import cn.aeth520.yuki.block.collision.shape.CuboidShape;
import cn.aeth520.yuki.player.PlayerSession;

import com.github.retrooper.packetevents.protocol.player.ClientVersion;
import com.github.retrooper.packetevents.protocol.world.states.WrappedBlockState;
import com.github.retrooper.packetevents.protocol.world.states.enums.Half;

public final class TrapdoorShapes implements ShapeFactory {
    @Override
    public VoxelShape fetch(PlayerSession player, ClientVersion version, WrappedBlockState block, int x, int y, int z) {
        double trapHeight = 0.1875;

        if (block.isOpen()) {
            switch (block.getFacing()) {
                case SOUTH -> {
                    return new CuboidShape(0.0, 0.0, 0.0, 1.0, 1.0, trapHeight, false);
                }
                case NORTH -> {
                    return new CuboidShape(0.0, 0.0, 1.0 - trapHeight, 1.0, 1.0, 1.0, false);
                }
                case EAST -> {
                    return new CuboidShape(0.0, 0.0, 0.0, trapHeight, 1.0, 1.0, false);
                }
                case WEST -> {
                    return new CuboidShape(1.0 - trapHeight, 0.0, 0.0, 1.0, 1.0, 1.0, false);
                }
            }
        } else {
            if (block.getHalf() == Half.BOTTOM) {
                return new CuboidShape(0.0, 0.0, 0.0, 1.0, trapHeight, 1.0, false);
            } else {
                return new CuboidShape(0.0, 1.0 - trapHeight, 0.0, 1.0, 1.0, 1.0, false);

            }
        }

        return EmptyShape.INSTANCE;
    }
}
