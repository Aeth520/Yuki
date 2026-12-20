package cn.aeth520.yuki.block.collision.datatypes;

import java.util.Arrays;
import java.util.List;

public final class CompositeShape implements VoxelShape {

    public static int DEFAULT_MAX_SHAPES = 15;
    private final CuboidShape[] boxes;
    private int currentLength;

    public CompositeShape(CuboidShape... boxes) {
        this(DEFAULT_MAX_SHAPES, boxes);
    }

    public CompositeShape(int maxIndex) {
        this.boxes = new CuboidShape[maxIndex];
    }

    public CompositeShape(int maxIndex, CuboidShape... boxes) {
        this.boxes = new CuboidShape[maxIndex];
        currentLength = Math.min(maxIndex, boxes.length);
        System.arraycopy(boxes, 0, this.boxes, 0, this.currentLength);
    }

    public boolean add(CuboidShape collisionBox) {
        boxes[currentLength] = collisionBox;
        currentLength++;
        return currentLength <= boxes.length;
    }

    @Override
    public VoxelShape union(CuboidShape other) {
        add(other);
        return this;
    }

    @Override
    public boolean isCollided(CuboidShape other) {
        for (int i = 0; i < currentLength; i++) {
            if (boxes[i].isCollided(other)) return true;
        }
        return false;
    }

    @Override
    public boolean isIntersected(CuboidShape other) {
        for (int i = 0; i < currentLength; i++) {
            if (boxes[i].isIntersected(other)) return true;
        }
        return false;
    }

    @Override
    public VoxelShape copy() {
        CompositeShape copy = new CompositeShape(boxes.length);
        for (int i = 0; i < currentLength; i++) {
            copy.boxes[i] = boxes[i].copy();
        }
        copy.currentLength = this.currentLength;
        return copy;
    }

    @Override
    public VoxelShape offset(double x, double y, double z) {
        for (int i = 0; i < currentLength; i++) {
            boxes[i].offset(x, y, z);
        }
        return this;
    }

    @Override
    public void downCast(List<CuboidShape> list) {
        list.addAll(Arrays.asList(boxes).subList(0, currentLength));
    }

    @Override
    public int downCast(CuboidShape[] list) {
        System.arraycopy(boxes, 0, list, 0, currentLength);
        return currentLength;
    }

    @Override
    public boolean isNull() {
        for (int i = 0; i < currentLength; i++) {
            if (!boxes[i].isNull()) return false;
        }
        return true;
    }

    public int size() {
        int size = 0;
        for (CuboidShape box : boxes) {
            if (box != null) ++size;
        }
        return size;
    }

    @Override
    public boolean isFullBlock() {
        return false;
    }
}
