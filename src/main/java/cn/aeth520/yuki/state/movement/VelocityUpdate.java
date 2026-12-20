package cn.aeth520.yuki.state.movement;

import cn.aeth520.yuki.math.vector.Vec3d;

public class VelocityUpdate {
    public final Vec3d vector;
    public final int entityID;
    public final int transaction;
    public double offset = Integer.MAX_VALUE;
    public boolean isSetback;

    public VelocityUpdate(int entityID, int transaction, boolean isSetback, Vec3d vector) {
        this.entityID = entityID;
        this.vector = vector;
        this.transaction = transaction;
        this.isSetback = isSetback;
    }

    public VelocityUpdate(int entityID, int transaction, Vec3d vector, boolean isSetback, double offset) {
        this.entityID = entityID;
        this.vector = vector;
        this.transaction = transaction;
        this.isSetback = isSetback;
        this.offset = offset;
    }
}
