package cn.aeth520.yuki.util.message;

import cn.aeth520.yuki.Yuki;

import com.github.retrooper.packetevents.manager.server.ServerVersion;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;

import java.awt.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class ColorUtils {
    private static final LegacyComponentSerializer LEGACY_AMPERSAND = LegacyComponentSerializer.legacyAmpersand();
    private static final LegacyComponentSerializer LEGACY_SECTION = LegacyComponentSerializer.legacySection();
    private static final PlainTextComponentSerializer PLAIN_TEXT = PlainTextComponentSerializer.plainText();

    public static Color blend(Color first, Color second, double ratio) {
        float r = (float) ratio;
        float ir = 1.0f - r;
        float[] firstComponents = new float[3];
        float[] secondComponents = new float[3];
        first.getColorComponents(firstComponents);
        second.getColorComponents(secondComponents);
        return new Color(firstComponents[0] * r + secondComponents[0] * ir, firstComponents[1] * r + secondComponents[1] * ir, firstComponents[2] * r + secondComponents[2] * ir, first.getAlpha() / 255f);
    }

    public static Color blend(Color first, Color second) {
        return ColorUtils.blend(first, second, 0.5);
    }

    public static Color getRainbow(int speed, float sat, int alpha, int index) {
        int angle = (int) ((System.currentTimeMillis() / speed + index) % 360);
        float hue = angle / 360f;
        Color second = new Color(Color.HSBtoRGB(hue, sat, 1.0f));
        return new Color(second.getRed(), second.getGreen(), second.getBlue(), alpha);
    }

    public static Color reAlpha(int color, float alpha) {
        return reAlpha(new Color(color), alpha);
    }

    public static Color reAlpha(int color, int alpha) {
        return reAlpha(new Color(color), alpha);
    }

    public static Color reAlpha(Color color, int alpha) {
        return new Color(color.getRed(), color.getGreen(), color.getBlue(), alpha);
    }

    public static Color reAlpha(Color color, float alpha) {
        return reAlpha(color, (int) (alpha * 255));
    }

    public static Color interpolateColorsBackAndForth(int speed, int index, Color start, Color end, boolean trueColor) {
        int angle = (int) (((System.currentTimeMillis()) / speed + index) % 360);
        angle = (angle >= 180 ? 360 - angle : angle) * 2;
        return trueColor ? interpolateColorHue(start, end, angle / 360f) : interpolateColor_(start, end, angle / 360f);
    }

    public static float interpolateFloat(float oldValue, float newValue, double interpolationValue) {
        return interpolate(oldValue, newValue, (float) interpolationValue).floatValue();
    }

    public static Double interpolate(double oldValue, double newValue, double interpolationValue) {
        return (oldValue + (newValue - oldValue) * interpolationValue);
    }

    public static int interpolateInt(int oldValue, int newValue, double interpolationValue) {
        return interpolate(oldValue, newValue, (float) interpolationValue).intValue();
    }

    public static Color interpolateColor_(Color first, Color second, float amount) {
        amount = Math.min(1, Math.max(0, amount));
        return new Color(interpolateInt(first.getRed(), second.getRed(), amount),
                interpolateInt(first.getGreen(), second.getGreen(), amount),
                interpolateInt(first.getBlue(), second.getBlue(), amount),
                interpolateInt(first.getAlpha(), second.getAlpha(), amount));
    }

    public static Color interpolateColorHue(Color first, Color second, float amount) {
        amount = Math.min(1, Math.max(0, amount));

        float[] firstHsb = Color.RGBtoHSB(first.getRed(), first.getGreen(), first.getBlue(), null);
        float[] secondHsb = Color.RGBtoHSB(second.getRed(), second.getGreen(), second.getBlue(), null);

        Color resultColor = Color.getHSBColor(interpolateFloat(firstHsb[0], secondHsb[0], amount),
                interpolateFloat(firstHsb[1], secondHsb[1], amount), interpolateFloat(firstHsb[2], secondHsb[2], amount));

        return reAlpha(resultColor, interpolateInt(first.getAlpha(), second.getAlpha(), amount) / 255f);
    }

    public static String color(String message) {
        if (Yuki.getInstance().getPacketEventsManager().getServerVersion().isNewerThanOrEquals(ServerVersion.V_1_16)) {
            message = translateHexCodes(message);
        }
        return LEGACY_SECTION.serialize(LEGACY_AMPERSAND.deserialize(message));
    }

    public static String stripColor(String message) {
        return PLAIN_TEXT.serialize(LEGACY_SECTION.deserialize(message));
    }

    public static String translateHexCodes(String message) {
        final String hexPattern = "#([A-Fa-f0-9]{6}|[A-Fa-f0-9]{8})";
        Matcher matcher = Pattern.compile(hexPattern).matcher(message);
        StringBuilder sb = new StringBuilder(message.length());
        while (matcher.find()) {
            String hex = matcher.group(1);
            TextColor color = TextColor.fromHexString("#" + hex);
            if (color != null) {
                String legacy = LEGACY_SECTION.serialize(Component.text("").color(color));
                matcher.appendReplacement(sb, Matcher.quoteReplacement(legacy));
            }
        }
        matcher.appendTail(sb);
        return sb.toString();
    }
}
