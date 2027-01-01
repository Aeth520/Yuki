package cn.aeth520.yuki.math;

/**
 * OptiFine 在 1.21.11 之后使用的三角函数表。
 */
public final class V1_21_11OptifineFastMath {
    private static final float[] SIN = new float[4096];

    static {
        for (int i = 0; i < SIN.length; i++) {
            SIN[i] = OptifineFastMath.roundToFloat(StrictMath.sin(i * Math.PI * 2D / 4096D));
        }
    }

    private V1_21_11OptifineFastMath() {
    }

    public static float sin(double value) {
        return SIN[(int) (value * 651.8986F) & 4095];
    }

    public static float cos(double value) {
        return SIN[(int) (value * 651.8986F + 1024.0) & 4095];
    }
}
