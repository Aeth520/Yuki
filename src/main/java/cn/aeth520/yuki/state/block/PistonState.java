package cn.aeth520.yuki.state.block;

import cn.aeth520.yuki.block.collision.shape.CuboidShape;

import com.github.retrooper.packetevents.protocol.world.BlockFace;

import java.util.List;

public final class PistonState {
    public final boolean isPush;
    public final boolean hasSlimeBlock;
    public final boolean hasHoneyBlock;
    public final BlockFace direction;
    public final int lastTransactionSent;

    public int ticksOfPistonBeingAlive = 0;

    public List<CuboidShape> boxes;

    public PistonState(BlockFace direction, List<CuboidShape> pushedBlocks, int lastTransactionSent, boolean isPush, boolean hasSlimeBlock, boolean hasHoneyBlock) {
        this.direction = direction;
        this.boxes = pushedBlocks;
        this.lastTransactionSent = lastTransactionSent;
        this.isPush = isPush;
        this.hasSlimeBlock = hasSlimeBlock;
        this.hasHoneyBlock = hasHoneyBlock;
    }

    public boolean tickIfGuaranteedFinished() {
        return ++ticksOfPistonBeingAlive >= 10;
    }
}
