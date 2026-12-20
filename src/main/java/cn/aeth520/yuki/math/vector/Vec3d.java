package cn.aeth520.yuki.math.vector;

import com.github.retrooper.packetevents.util.Vector3d;
import com.github.retrooper.packetevents.util.Vector3f;
import lombok.Getter;
import lombok.ToString;
import org.jetbrains.annotations.NotNull;

import java.io.Serial;
import java.io.Serializable;
import java.util.Random;

@Getter
@ToString
public class Vec3d implements Cloneable, Serializable {
    @Serial
    private static final long serialVersionUID = -2657651106777219169L;
    private static final Random RANDOM = new Random();
    private static final double EPSILON = 1e-6;
    private IVector delegate;

    public Vec3d() {
        this(0.0, 0.0, 0.0);
    }

    public Vec3d(int x, int y, int z) {
        this(x, y, (double) z);
    }

    public Vec3d(double x, double y, double z) {
        this.delegate = VecFactory.vecWith(x, y, z);
    }

    public Vec3d(@NotNull IVector delegate) {
        this.delegate = delegate;
    }

    public Vec3d(float x, float y, float z) {
        this(x, y, (double) z);
    }

    public static double getEpsilon() {
        return EPSILON;
    }

    public static @NotNull Vec3d getRandom() {
        return new Vec3d(RANDOM.nextDouble(), RANDOM.nextDouble(), RANDOM.nextDouble());
    }

    public double getX() {
        return delegate.getX();
    }

    public @NotNull Vec3d setX(double x) {
        this.delegate.setX(x);
        return this;
    }

    public double getY() {
        return delegate.getY();
    }

    public @NotNull Vec3d setY(double y) {
        this.delegate.setY(y);
        return this;
    }

    public double getZ() {
        return delegate.getZ();
    }

    public @NotNull Vec3d setZ(double z) {
        this.delegate.setZ(z);
        return this;
    }

    public @NotNull Vec3d add(@NotNull Vec3d vec) {
        this.delegate.add(vec.delegate);
        return this;
    }

    public @NotNull Vec3d subtract(@NotNull Vec3d vec) {
        this.delegate.subtract(vec.delegate);
        return this;
    }

    public @NotNull Vec3d multiply(@NotNull Vec3d vec) {
        this.delegate.multiply(vec.delegate);
        return this;
    }

    public @NotNull Vec3d divide(@NotNull Vec3d vec) {
        this.delegate.divide(vec.delegate);
        return this;
    }

    public @NotNull Vec3d copy(@NotNull Vec3d vec) {
        this.delegate.copy(vec.delegate);
        return this;
    }

    public double lengthSquared() {
        return delegate.lengthSquared();
    }

    public double length() {
        return delegate.length();
    }

    public double distance(@NotNull Vec3d o) {
        return delegate.distance(o.delegate);
    }

    public double distanceSquared(@NotNull Vec3d o) {
        return delegate.distanceSquared(o.delegate);
    }

    public @NotNull Vec3d midpoint(@NotNull Vec3d other) {
        this.delegate.midpoint(other.delegate);
        return this;
    }

    public @NotNull Vec3d getMidpoint(@NotNull Vec3d other) {
        return new Vec3d(this.delegate.premidpoint(other.delegate));
    }

    public @NotNull Vec3d multiply(int m) {
        return multiply((double) m);
    }

    public @NotNull Vec3d multiply(float m) {
        return multiply((double) m);
    }

    public @NotNull Vec3d multiply(double m) {
        this.delegate.multiply(m);
        return this;
    }

    public double dot(@NotNull Vec3d other) {
        return delegate.dot(other.delegate);
    }

    public @NotNull Vec3d crossProduct(@NotNull Vec3d o) {
        this.delegate.crossProduct(o.delegate);
        return this;
    }

    public @NotNull Vec3d getCrossProduct(@NotNull Vec3d o) {
        return new Vec3d(
                this.delegate.getCrossProduct(o.delegate));
    }

    public @NotNull Vec3d normalize() {
        this.delegate.normalize();
        return this;
    }

    public @NotNull Vec3d zero() {
        this.delegate.zero();
        return this;
    }

    public boolean isZero() {
        return delegate.isZero();
    }

    @NotNull Vec3d normalizeZeros() {
        this.delegate.normalizeZeros();
        return this;
    }

    public boolean isInAABB(@NotNull Vec3d min, @NotNull Vec3d max) {
        return this.delegate.isInAABB(min.delegate, max.delegate);
    }

    public boolean isInSphere(@NotNull Vec3d origin, double radius) {
        return this.delegate.isInSphere(origin.delegate, radius);
    }

    public boolean isNormalized() {
        return delegate.isNormalized();
    }

    public int getBlockX() {
        return this.delegate.getBlockX();
    }

    public int getBlockY() {
        return this.delegate.getBlockY();
    }

    public int getBlockZ() {
        return this.delegate.getBlockZ();
    }

    @Override
    public boolean equals(Object obj) {
        if (!(obj instanceof Vec3d other)) return false;
        return this.delegate.equals(other.delegate);
    }

    @Override
    public int hashCode() {
        return this.delegate.hashCode();
    }

    @Override
    public @NotNull Vec3d clone() {
        return new Vec3d(this.delegate.clone());
    }

    public @NotNull Vector3f toVector3f() {
        return this.delegate.toVector3f();
    }

    public @NotNull Vector3d toVector3d() {
        return this.delegate.toVector3d();
    }
}
