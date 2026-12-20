package cn.aeth520.yuki.block.collision.datatypes;

import cn.aeth520.yuki.math.vector.Vec3d;

public final class FloatBounds {
    public final float minX, minY, minZ, maxX, maxY, maxZ;

    public FloatBounds(float minX, float minY, float minZ, float maxX, float maxY, float maxZ) {
        this.minX = minX;
        this.minY = minY;
        this.minZ = minZ;
        this.maxX = maxX;
        this.maxY = maxY;
        this.maxZ = maxZ;
    }

    public FloatBounds(Vec3d min, Vec3d max) {
        this.minX = (float) Math.min(min.getX(), max.getX());
        this.minY = (float) Math.min(min.getY(), max.getY());
        this.minZ = (float) Math.min(min.getZ(), max.getZ());
        this.maxX = (float) Math.max(min.getX(), max.getX());
        this.maxY = (float) Math.max(min.getY(), max.getY());
        this.maxZ = (float) Math.max(min.getZ(), max.getZ());
    }

    public FloatBounds(FloatBounds one, FloatBounds two) {
        this.minX = Math.min(one.minX, two.minX);
        this.minY = Math.min(one.minY, two.minY);
        this.minZ = Math.min(one.minZ, two.minZ);
        this.maxX = Math.max(one.maxX, two.maxX);
        this.maxY = Math.max(one.maxY, two.maxY);
        this.maxZ = Math.max(one.maxZ, two.maxZ);
    }

    public FloatBounds add(float x, float y, float z) {
        float newMinX = minX + x;
        float newMaxX = maxX + x;
        float newMinY = minY + y;
        float newMaxY = maxY + y;
        float newMinZ = minZ + z;
        float newMaxZ = maxZ + z;

        return new FloatBounds(newMinX, newMinY, newMinZ, newMaxX, newMaxY, newMaxZ);
    }

    public FloatBounds add(Vec3d vector) {
        float x = (float) vector.getX(), y = (float) vector.getY(), z = (float) vector.getZ();

        float newMinX = minX + x;
        float newMaxX = maxX + x;
        float newMinY = minY + y;
        float newMaxY = maxY + y;
        float newMinZ = minZ + z;
        float newMaxZ = maxZ + z;

        return new FloatBounds(newMinX, newMinY, newMinZ, newMaxX, newMaxY, newMaxZ);
    }

    public FloatBounds grow(float x, float y, float z) {
        float newMinX = minX - x;
        float newMaxX = maxX + x;
        float newMinY = minY - y;
        float newMaxY = maxY + y;
        float newMinZ = minZ - z;
        float newMaxZ = maxZ + z;

        return new FloatBounds(newMinX, newMinY, newMinZ, newMaxX, newMaxY, newMaxZ);
    }

    public FloatBounds shrink(float x, float y, float z) {
        float newMinX = minX + x;
        float newMaxX = maxX - x;
        float newMinY = minY + y;
        float newMaxY = maxY - y;
        float newMinZ = minZ + z;
        float newMaxZ = maxZ - z;

        return new FloatBounds(newMinX, newMinY, newMinZ, newMaxX, newMaxY, newMaxZ);
    }

    public FloatBounds add(float minX, float minY, float minZ, float maxX, float maxY, float maxZ) {
        return new FloatBounds(this.minX + minX, this.minY + minY, this.minZ + minZ, this.maxX + maxX, this.maxY + maxY, this.maxZ + maxZ);
    }

    public FloatBounds subtract(float minX, float minY, float minZ, float maxX, float maxY, float maxZ) {
        return new FloatBounds(this.minX - minX, this.minY - minY, this.minZ - minZ, this.maxX - maxX, this.maxY - maxY, this.maxZ - maxZ);
    }

    public boolean intersectsWithBox(Vec3d vector) {
        return (vector.getX() > this.minX && vector.getX() < this.maxX) && ((vector.getY() > this.minY && vector.getY() < this.maxY) && (vector.getZ() > this.minZ && vector.getZ() < this.maxZ));
    }

    public Vec3d getMinimum() {
        return new Vec3d(minX, minY, minZ);
    }

    public Vec3d getMaximum() {
        return new Vec3d(maxX, maxY, maxZ);
    }

    public boolean collides(Vec3d vector) {
        return (vector.getX() >= this.minX && vector.getX() <= this.maxX) && ((vector.getY() >= this.minY && vector.getY() <= this.maxY) && (vector.getZ() >= this.minZ && vector.getZ() <= this.maxZ));
    }

    public boolean collidesHorizontally(Vec3d vector) {
        return (vector.getX() >= this.minX && vector.getX() <= this.maxX) && ((vector.getY() > this.minY && vector.getY() < this.maxY) && (vector.getZ() >= this.minZ && vector.getZ() <= this.maxZ));
    }

    public boolean collidesVertically(Vec3d vector) {
        return (vector.getX() > this.minX && vector.getX() < this.maxX) && ((vector.getY() >= this.minY && vector.getY() <= this.maxY) && (vector.getZ() > this.minZ && vector.getZ() < this.maxZ));
    }

    public double calculateXOffset(FloatBounds other, double offsetX) {
        if (other.maxY > this.minY && other.minY < this.maxY && other.maxZ > this.minZ && other.minZ < this.maxZ) {
            if (offsetX > 0.0D && other.maxX <= this.minX) {
                double minDistance = this.minX - other.maxX;

                if (minDistance < offsetX) {
                    offsetX = minDistance;
                }
            } else if (offsetX < 0.0D && other.minX >= this.maxX) {
                double maxDistance = this.maxX - other.minX;

                if (maxDistance > offsetX) {
                    offsetX = maxDistance;
                }
            }

            return offsetX;
        } else {
            return offsetX;
        }
    }

    public double calculateYOffset(FloatBounds other, double offsetY) {
        if (other.maxX > this.minX && other.minX < this.maxX && other.maxZ > this.minZ && other.minZ < this.maxZ) {
            if (offsetY > 0.0D && other.maxY <= this.minY) {
                double minDistance = this.minY - other.maxY;

                if (minDistance < offsetY) {
                    offsetY = minDistance;
                }
            } else if (offsetY < 0.0D && other.minY >= this.maxY) {
                double maxDistance = this.maxY - other.minY;

                if (maxDistance > offsetY) {
                    offsetY = maxDistance;
                }
            }

        }
        return offsetY;
    }

    public double calculateZOffset(FloatBounds other, double offsetZ) {
        if (other.maxX > this.minX && other.minX < this.maxX && other.maxY > this.minY && other.minY < this.maxY) {
            if (offsetZ > 0.0D && other.maxZ <= this.minZ) {
                double minDistance = this.minZ - other.maxZ;

                if (minDistance < offsetZ) {
                    offsetZ = minDistance;
                }
            } else if (offsetZ < 0.0D && other.minZ >= this.maxZ) {
                double maxDistance = this.maxZ - other.minZ;

                if (maxDistance > offsetZ) {
                    offsetZ = maxDistance;
                }
            }

        }
        return offsetZ;
    }

    public FloatBounds addCoord(float x, float y, float z) {
        float lowX = this.minX;
        float lowY = this.minY;
        float lowZ = this.minZ;
        float highX = this.maxX;
        float highY = this.maxY;
        float highZ = this.maxZ;

        if (x < 0.0D) {
            lowX += x;
        } else if (x > 0.0D) {
            highX += x;
        }

        if (y < 0.0D) {
            lowY += y;
        } else if (y > 0.0D) {
            highY += y;
        }

        if (z < 0.0D) {
            lowZ += z;
        } else if (z > 0.0D) {
            highZ += z;
        }

        return new FloatBounds(lowX, lowY, lowZ, highX, highY, highZ);
    }

    public CuboidShape toCollisionBox() {
        return new CuboidShape(minX, minY, minZ, maxX, maxY, maxZ);
    }

    public String toString() {
        return "box[" + minX + ", " + minY + ", " + minZ + ", " + maxX + ", " + maxY + ", " + maxZ + "]";
    }
}
