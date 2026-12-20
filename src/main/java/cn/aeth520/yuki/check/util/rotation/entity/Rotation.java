package cn.aeth520.yuki.check.util.rotation.entity;

import cn.aeth520.yuki.math.Maths;

import lombok.Getter;
import lombok.Setter;

@Setter
@Getter
public class Rotation {
    float yaw, pitch;
    long timestamp;

    public Rotation(float yaw, float pitch) {
        this.yaw = Maths.wrapAngleTo180_float(yaw);
        this.pitch = Math.max(Math.min(pitch, 90), -90);
        this.timestamp = System.currentTimeMillis();
    }

    public Rotation(float[] rots) {
        this.yaw = Maths.wrapAngleTo180_float(rots[0]);
        this.pitch = Math.max(Math.min(rots[1], 90), -90);
        this.timestamp = System.currentTimeMillis();
    }

    public static float getAngleDifference(float a, float b) {
        return Maths.wrapAngleTo180_float(Maths.wrapAngleTo180_float(a) - Maths.wrapAngleTo180_float(b));
    }

    public static Rotation limitAngleChange(Rotation currentRotation, Rotation targetRotation, float turnSpeed) {
        final float yawDifference = getAngleDifference(targetRotation.getYaw(), currentRotation.getYaw());
        final float pitchDifference = getAngleDifference(targetRotation.getPitch(), currentRotation.getPitch());

        return new Rotation(
                currentRotation.getYaw() + (yawDifference > turnSpeed ? turnSpeed : Math.max(yawDifference, -turnSpeed)),
                currentRotation.getPitch() + (pitchDifference > turnSpeed ? turnSpeed : Math.max(pitchDifference, -turnSpeed))
        );
    }

    public static float limitAngleChange(float current, float intended,
                                         float maxChange) {
        maxChange = Math.abs(maxChange);
        float currentWrapped = Maths.wrapAngleTo180_float(current);
        float intendedWrapped = Maths.wrapAngleTo180_float(intended);

        float change = Maths.wrapAngleTo180_float(intendedWrapped - currentWrapped);
        change = Maths.clamp(change, -maxChange, maxChange);

        return Maths.wrapAngleTo180_float(currentWrapped + change);
    }

    public static Rotation wrapped(float yaw, float pitch) {
        return new Rotation(Maths.wrapAngleTo180_float(yaw),
                Maths.wrapAngleTo180_float(pitch));
    }

    public double getAngleTo(Rotation other) {
        float thisYaw = Maths.wrapAngleTo180_float(yaw);
        float otherYaw = Maths.wrapAngleTo180_float(other.yaw);
        float diffYaw = Maths.wrapAngleTo180_float(thisYaw - otherYaw);

        float thisPitch = Maths.wrapAngleTo180_float(pitch);
        float otherPitch = Maths.wrapAngleTo180_float(other.pitch);
        float diffPitch = Maths.wrapAngleTo180_float(thisPitch - otherPitch);

        return Math.sqrt(diffYaw * diffYaw + diffPitch * diffPitch);
    }

    public Rotation withYaw(float yaw) {
        return new Rotation(yaw, pitch);
    }

    public Rotation withPitch(float pitch) {
        return new Rotation(yaw, pitch);
    }

    public Rotation multi(float multiplier) {
        yaw *= multiplier;
        pitch *= multiplier;
        return this;
    }
}
