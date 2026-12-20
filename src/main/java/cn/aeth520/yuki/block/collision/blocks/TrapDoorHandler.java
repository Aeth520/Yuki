package cn.aeth520.yuki.block.collision.blocks;

import cn.aeth520.yuki.block.collision.datatypes.VoxelShape;
import cn.aeth520.yuki.block.collision.datatypes.ShapeFactory;
import cn.aeth520.yuki.block.collision.datatypes.EmptyShape;
import cn.aeth520.yuki.block.collision.datatypes.CuboidShape;
import cn.aeth520.yuki.player.PlayerData;

import com.github.retrooper.packetevents.protocol.player.ClientVersion;
import com.github.retrooper.packetevents.protocol.world.states.WrappedBlockState;
import com.github.retrooper.packetevents.protocol.world.states.enums.Half;

public final class TrapDoorHandler implements ShapeFactory {
    @Override
    public VoxelShape fetch(PlayerData player, ClientVersion version, WrappedBlockState block, int x, int y, int z) {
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
