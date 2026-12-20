package cn.aeth520.yuki.block.collision.shape;

import cn.aeth520.yuki.player.PlayerSession;

import com.github.retrooper.packetevents.protocol.player.ClientVersion;
import com.github.retrooper.packetevents.protocol.world.states.WrappedBlockState;
import lombok.Getter;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
public final class DeferredShape implements VoxelShape {
    private final PlayerSession player;
    private final ShapeFactory box;
    private ClientVersion version;
    private WrappedBlockState block;
    private int x, y, z;

    public DeferredShape(PlayerSession player, ClientVersion version, ShapeFactory box, WrappedBlockState block) {
        this.player = player;
        this.version = version;
        this.box = box;
        this.block = block;
    }

    public VoxelShape union(CuboidShape other) {
        VoxelShape dynamicBox = box.fetch(player, version, block, x, y, z).offset(x, y, z);
        return dynamicBox.union(other);
    }

    @Override
    public boolean isCollided(CuboidShape other) {
        return box.fetch(player, version, block, x, y, z).offset(x, y, z).isCollided(other);
    }

    @Override
    public boolean isIntersected(CuboidShape other) {
        return box.fetch(player, version, block, x, y, z).offset(x, y, z).isIntersected(other);
    }

    @Override
    public VoxelShape copy() {
        return new DeferredShape(player, version, box, block).offset(x, y, z);
    }

    @Override
    public VoxelShape offset(double x, double y, double z) {
        this.x += x;
        this.y += y;
        this.z += z;
        return this;
    }

    @Override
    public int downCast(CuboidShape[] list) {
        return box.fetch(player, version, block, x, y, z).offset(x, y, z).downCast(list);
    }

    @Override
    public void downCast(List<CuboidShape> list) {
        box.fetch(player, version, block, x, y, z).offset(x, y, z).downCast(list);
    }

    @Override
    public boolean isNull() {
        return box.fetch(player, version, block, x, y, z).isNull();
    }

    @Override
    public boolean isFullBlock() {
        return box.fetch(player, version, block, x, y, z).offset(x, y, z).isFullBlock();
    }
}
