package cn.aeth520.yuki.protocol.nms.vec;

import lombok.Data;

@Data
public class Vec2f {
    private float x, y;

    public Vec2f(float x, float y) {
        this.x = x;
        this.y = y;
    }

    public Vec2f(Number x, Number y) {
        this.x = x.floatValue();
        this.y = y.floatValue();
    }

    public double distance(Vec2f other) {
        return Math.sqrt(Math.pow(this.x - other.x, 2) + Math.pow(this.y - other.y, 2));
    }

    public Vec2f add(Vec2f other) {
        return new Vec2f(this.x + other.x, this.y + other.y);
    }

    public Vec2f subtract(Vec2f other) {
        return new Vec2f(this.x - other.x, this.y - other.y);
    }

    public Vec2f scale(double factor) {
        return new Vec2f(this.x * factor, this.y * factor);
    }

    public boolean compare(Vec2f other) {
        return this.x == other.x && this.y == other.y;
    }
}
