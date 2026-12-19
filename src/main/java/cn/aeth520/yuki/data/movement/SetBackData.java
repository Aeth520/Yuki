package cn.aeth520.yuki.data.movement;

import cn.aeth520.yuki.math.vector.Vector3dm;

import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

@Getter
@Setter
@ToString
public class SetBackData {
    private TeleportData teleportData;
    float yaw, pitch;
    private Vector3dm velocity;
    boolean vehicle;
    boolean isComplete = false;

    boolean isPlugin = false;
    int ticksComplete = 0;

    public SetBackData(TeleportData teleportData, float yaw, float pitch, Vector3dm velocity, boolean vehicle, boolean isPlugin) {
        this.teleportData = teleportData;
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
