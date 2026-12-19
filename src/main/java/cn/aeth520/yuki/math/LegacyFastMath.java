package cn.aeth520.yuki.math;

public final class LegacyFastMath {
    private static final float[] SIN_TABLE_FAST = new float[4096];

    public LegacyFastMath() {
    }

    public static float sin(float angle) {
        return SIN_TABLE_FAST[(int) (angle * 651.8986F) & 4095];
    }

    public static float cos(float angle) {
        return SIN_TABLE_FAST[(int) ((angle + ((float) Math.PI / 2F)) * 651.8986F) & 4095];
    }

    public static void register() {
        for (int i = 0; i < 4096; ++i) {
            SIN_TABLE_FAST[i] = (float) Math.sin(((float) i + 0.5F) / 4096.0F * ((float) Math.PI * 2F));
        }

        for (int i = 0; i < 360; i += 90) {
            SIN_TABLE_FAST[(int) ((float) i * 11.377778F) & 4095] = (float) Math.sin((float) i * 0.017453292F);
        }
    }
}
