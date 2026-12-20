package cn.aeth520.yuki.block.collision.datatypes;

import java.util.List;

public final class EmptyShape implements VoxelShape {
    public static final EmptyShape INSTANCE = new EmptyShape();

    private EmptyShape() {
    }

    @Override
    public VoxelShape union(CuboidShape other) {
        return other;
    }

    @Override
    public boolean isCollided(CuboidShape other) {
        return false;
    }

    @Override
    public boolean isIntersected(CuboidShape other) {
        return false;
    }

    @Override
    public VoxelShape offset(double x, double y, double z) {
        return this;
    }

    @Override
    public void downCast(List<CuboidShape> list) {  }

    @Override
    public int downCast(CuboidShape[] list) {
        return 0;
    }

    @Override
    public boolean isNull() {
        return true;
    }

    @Override
    public boolean isFullBlock() {
        return false;
    }

    @Override
    public VoxelShape copy() {
        return this;
    }
}
