package cn.aeth520.yuki.state.block;

import cn.aeth520.yuki.block.collision.shape.CuboidShape;
import cn.aeth520.yuki.entity.TrackedEntity;
import cn.aeth520.yuki.entity.TrackedEntityShulker;

import com.github.retrooper.packetevents.util.Vector3i;

import java.util.Objects;

public final class ShulkerState {
    public final int lastTransactionSent;
    public final boolean isClosing;

    public TrackedEntity entity = null;
    public Vector3i blockPos = null;

    private int ticksOfOpeningClosing = 0;

    public ShulkerState(Vector3i position, int lastTransactionSent, boolean isClosing) {
        this.lastTransactionSent = lastTransactionSent;
        this.isClosing = isClosing;
        this.blockPos = position;
    }

    public ShulkerState(TrackedEntityShulker entity, int lastTransactionSent, boolean isClosing) {
        this.lastTransactionSent = lastTransactionSent;
        this.isClosing = isClosing;
        this.entity = entity;
    }

    public boolean tickIfGuaranteedFinished() {
        return isClosing && ++ticksOfOpeningClosing >= 25;
    }

    public CuboidShape getCollision() {
        if (blockPos != null) {
            return new CuboidShape(blockPos);
        }
        return entity.getPossibleCollisionBoxes();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        ShulkerState that = (ShulkerState) o;
        return Objects.equals(entity, that.entity) && Objects.equals(blockPos, that.blockPos);
    }

    @Override
    public int hashCode() {
        return Objects.hash(entity, blockPos);
    }
}
