package cn.aeth520.yuki.state.player;

import cn.aeth520.yuki.math.vector.Vec3d;

import com.github.retrooper.packetevents.protocol.world.BlockFace;
import com.github.retrooper.packetevents.protocol.world.states.WrappedBlockState;
import com.github.retrooper.packetevents.util.Vector3d;
import com.github.retrooper.packetevents.util.Vector3i;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

@Getter
@Setter
@ToString
public final class BlockHit {
    private final Vector3i position;
    private final Vec3d blockHitLocation;
    private final BlockFace closestDirection;
    private final WrappedBlockState state;

    public BlockHit(
            Vector3i position,
            Vec3d blockHitLocation,
            BlockFace closestDirection,
            WrappedBlockState state
    ) {
        this.position = position;
        this.blockHitLocation = blockHitLocation;
        this.closestDirection = closestDirection;
        this.state = state;
    }

    public Vector3d getRelativeBlockHitLocation() {
        return new Vector3d(blockHitLocation.getX() - position.getX(), blockHitLocation.getY() - position.getY(), blockHitLocation.getZ() - position.getZ());
    }

    public Vector3i position() {
        return position;
    }

    public Vec3d blockHitLocation() {
        return blockHitLocation;
    }

    public BlockFace closestDirection() {
        return closestDirection;
    }

    public WrappedBlockState state() {
        return state;
    }
}
