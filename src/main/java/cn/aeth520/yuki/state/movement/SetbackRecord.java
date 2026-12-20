package cn.aeth520.yuki.state.movement;

import cn.aeth520.yuki.math.vector.Vec3d;

import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

@Getter
@Setter
@ToString
public class SetbackRecord {
    private TeleportSnapshot teleportSnapshot;
    float yaw, pitch;
    private Vec3d velocity;
    boolean vehicle;
    boolean isComplete = false;

    boolean isPlugin = false;
    int ticksComplete = 0;

    public SetbackRecord(TeleportSnapshot teleportSnapshot, float yaw, float pitch, Vec3d velocity, boolean vehicle, boolean isPlugin) {
        this.teleportSnapshot = teleportSnapshot;
        this.yaw = yaw;
        this.pitch = pitch;
        this.velocity = velocity;
        this.vehicle = vehicle;
        this.isPlugin = isPlugin;
    }

    public void tick() {
        if (isComplete) ticksComplete++;
    }
}
