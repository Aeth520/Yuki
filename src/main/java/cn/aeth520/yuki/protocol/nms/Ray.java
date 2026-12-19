package cn.aeth520.yuki.protocol.nms;

import cn.aeth520.yuki.Yuki;
import cn.aeth520.yuki.data.util.Pair;
import cn.aeth520.yuki.math.vector.Vector3dm;
import cn.aeth520.yuki.player.PlayerData;

import lombok.Getter;
import lombok.ToString;

import java.util.logging.Level;

@Getter
@ToString
public final class Ray implements Cloneable {
    private Vector3dm origin;
    private Vector3dm direction;

    public Ray(Vector3dm origin, Vector3dm direction) {
        this.origin = origin;
        this.direction = direction;
    }

    public Ray(PlayerData player, double x, double y, double z, float xRot, float yRot) {
        this.origin = new Vector3dm(x, y, z);
        this.direction = calculateDirection(player, xRot, yRot);
    }

    public static Vector3dm calculateDirection(PlayerData player, float xRot, float yRot) {
        float radX = (float) Math.toRadians(xRot);
        float radY = (float) Math.toRadians(yRot);
        double cosY = player.trigHandler.cos(radY);
        Vector3dm vector = new Vector3dm();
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

    public Vector3dm getPointAtDistance(double distance) {
        Vector3dm scaledDirection = direction.clone().multiply(distance);
        return origin.clone().add(scaledDirection);
    }

    public Pair<Vector3dm, Vector3dm> closestPointsBetweenLines(Ray other) {
        Vector3dm normalA = direction.clone().crossProduct(other.direction.clone().crossProduct(direction));
        Vector3dm normalB = other.direction.clone().crossProduct(direction.clone().crossProduct(other.direction));

        Vector3dm diff = other.origin.clone().subtract(origin);
        double factorA = diff.dot(normalB) / direction.dot(normalB);
        Vector3dm closestA = origin.clone().add(direction.clone().multiply(factorA));
        Vector3dm originDelta = origin.clone().subtract(other.origin);
        double factorB = originDelta.dot(normalA) / other.direction.dot(normalA);
        Vector3dm closestB = other.origin.clone().add(other.direction.clone().multiply(factorB));

        return new Pair<>(closestA, closestB);
    }

}
