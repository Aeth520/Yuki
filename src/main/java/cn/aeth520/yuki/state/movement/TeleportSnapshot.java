package cn.aeth520.yuki.state.movement;

import cn.aeth520.yuki.player.PlayerSession;

import com.github.retrooper.packetevents.protocol.teleport.RelativeFlag;
import com.github.retrooper.packetevents.util.Vector3d;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;

@AllArgsConstructor
@Getter
public class TeleportSnapshot {
    private Vector3d location;
    private Vector3d velocity;
    private RelativeFlag flags;
    @Setter
    int transaction;
    @Setter
    int teleportId;

    public void modifyVector(PlayerSession player, cn.aeth520.yuki.math.vector.Vec3d vector) {
        final boolean isStupidTeleportSystem = player.supportsEndTick();
        if (!isStupidTeleportSystem) {
            if (!isRelativeX()) {
                vector.setX(0);
            }

            if (!isRelativeY()) {
                vector.setY(0);
                player.lastWasClimbing = 0;
                player.canSwimHop = false;
            }

            if (!isRelativeZ()) {
                vector.setZ(0);
            }
        }

        if (velocity != null && isStupidTeleportSystem) {
            if (isRelativeDeltaX()) {
                vector.setX(vector.getX() + velocity.getX());
            } else {
                vector.setX(velocity.getX());
            }

            if (isRelativeDeltaY()) {
                vector.setY(vector.getY() + velocity.getY());
            } else {
                vector.setY(velocity.getY());

                player.lastWasClimbing = 0;
                player.canSwimHop = false;
            }

            if (isRelativeDeltaZ()) {
                vector.setZ(vector.getZ() + velocity.getZ());
            } else {
                vector.setZ(velocity.getZ());
            }
        }
    }

    public boolean keepsVelocityX(PlayerSession player) {
        return player.supportsEndTick() ? velocity == null || isRelativeDeltaX() : isRelativeX();
    }

    public boolean keepsVelocityY(PlayerSession player) {
        return player.supportsEndTick() ? velocity == null || isRelativeDeltaY() : isRelativeY();
    }

    public boolean keepsVelocityZ(PlayerSession player) {
        return player.supportsEndTick() ? velocity == null || isRelativeDeltaZ() : isRelativeZ();
    }

    public boolean isRelativeVelocity() {
        return isRelativeDeltaX() || isRelativeDeltaY() || isRelativeDeltaZ();
    }

    public boolean isRelativeDeltaX() {
        return flags.has(RelativeFlag.DELTA_X);
    }

    public boolean isRelativeDeltaY() {
        return flags.has(RelativeFlag.DELTA_Y);
    }

    public boolean isRelativeDeltaZ() {
        return flags.has(RelativeFlag.DELTA_Z);
    }

    public boolean isRelativePos() {
        return isRelativeX() || isRelativeY() || isRelativeZ();
    }

    public boolean isRelativeX() {
        return flags.has(RelativeFlag.X.getMask());
    }

    public boolean isRelativeY() {
        return flags.has(RelativeFlag.Y.getMask());
    }

    public boolean isRelativeZ() {
        return flags.has(RelativeFlag.Z.getMask());
    }
}
