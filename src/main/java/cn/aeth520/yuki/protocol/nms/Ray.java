package cn.aeth520.yuki.protocol.nms;

import cn.aeth520.yuki.Yuki;
import cn.aeth520.yuki.state.util.Pair;
import cn.aeth520.yuki.math.vector.Vec3d;
import cn.aeth520.yuki.player.PlayerSession;

import lombok.Getter;
import lombok.ToString;

import java.util.logging.Level;

@Getter
@ToString
public final class Ray implements Cloneable {
    private Vec3d origin;
    private Vec3d direction;

    public Ray(Vec3d origin, Vec3d direction) {
        this.origin = origin;
        this.direction = direction;
    }

    public Ray(PlayerSession player, double x, double y, double z, float xRot, float yRot) {
        this.origin = new Vec3d(x, y, z);
        this.direction = calculateDirection(player, xRot, yRot);
    }

    public static Vec3d calculateDirection(PlayerSession player, float xRot, float yRot) {
        float radX = (float) Math.toRadians(xRot);
        float radY = (float) Math.toRadians(yRot);
        double cosY = player.trigHandler.cos(radY);
        Vec3d vector = new Vec3d();
        vector.setY(-player.trigHandler.sin(radY));
        vector.setX(-cosY * player.trigHandler.sin(radX));
        vector.setZ(cosY * player.trigHandler.cos(radX));
        return vector;
    }

    @Override
    public Ray clone() {
        try {
            Ray cloned = (Ray) super.clone();
            cloned.origin = this.origin.clone();
            cloned.direction = this.direction.clone();
            return cloned;
        } catch (CloneNotSupportedException e) {
            Yuki.getInstance().getLogger().log(Level.SEVERE, "Failed to clone Ray", e);
        }
        return null;
    }

    public Vec3d getPointAtDistance(double distance) {
        Vec3d scaledDirection = direction.clone().multiply(distance);
        return origin.clone().add(scaledDirection);
    }

    public Pair<Vec3d, Vec3d> closestPointsBetweenLines(Ray other) {
        Vec3d normalA = direction.clone().crossProduct(other.direction.clone().crossProduct(direction));
        Vec3d normalB = other.direction.clone().crossProduct(direction.clone().crossProduct(other.direction));

        Vec3d diff = other.origin.clone().subtract(origin);
        double factorA = diff.dot(normalB) / direction.dot(normalB);
        Vec3d closestA = origin.clone().add(direction.clone().multiply(factorA));
        Vec3d originDelta = origin.clone().subtract(other.origin);
        double factorB = originDelta.dot(normalA) / other.direction.dot(normalA);
        Vec3d closestB = other.origin.clone().add(other.direction.clone().multiply(factorB));

        return new Pair<>(closestA, closestB);
    }

}
