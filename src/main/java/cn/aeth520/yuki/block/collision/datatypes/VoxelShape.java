package cn.aeth520.yuki.block.collision.datatypes;

import com.github.retrooper.packetevents.protocol.world.BlockFace;

import java.util.List;

public interface VoxelShape {
    VoxelShape union(CuboidShape other);

    boolean isCollided(CuboidShape other);

    boolean isIntersected(CuboidShape other);

    VoxelShape copy();

    VoxelShape offset(double x, double y, double z);

    void downCast(List<CuboidShape> list);

    int downCast(CuboidShape[] list);

    boolean isNull();

    boolean isFullBlock();

    default boolean isSideFullBlock(BlockFace axis) {
        return isFullBlock();
    }
}
