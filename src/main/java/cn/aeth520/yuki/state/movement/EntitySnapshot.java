package cn.aeth520.yuki.state.movement;

import com.github.retrooper.packetevents.protocol.entity.type.EntityType;
import lombok.Data;

@Data
public class EntitySnapshot {
    private double x, y, z;
    private float yaw, pitch;
    private EntityType entityType;
    private int lastTransactionHung;
    private int legacyPointEightMountedUpon;

    public EntitySnapshot(double x, double y, double z, float yaw, float pitch, EntityType entityType, int lastTransactionHung) {
        this.x = x;
        this.y = y;
        this.z = z;
        this.yaw = yaw;
        this.pitch = pitch;
        this.entityType = entityType;
        this.lastTransactionHung = lastTransactionHung;
    }
}
