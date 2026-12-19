package cn.aeth520.yuki.data.player;

import cn.aeth520.yuki.math.MathUtil;

import com.github.retrooper.packetevents.protocol.player.ClientVersion;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.ToString;
import org.jetbrains.annotations.Contract;

@Getter
@RequiredArgsConstructor
@EqualsAndHashCode
@ToString
public final class RotationData {
    private final float yaw;
    private final float pitch;
    private final int transaction;
    private boolean isAccepted;

    /**
     * Normalizes a server-sent PLAYER_ROTATION into "the angle the client ends up with" for the
     * client version.
     * <p>
     * Servers handle pitch differently across versions, so a uniform {@code pitch % 360} followed by
     * a clamp computes the wrong expectation on some versions and makes teleport confirmation
     * report a mismatch:
     * <ul>
     *     <li>Before 1.21.9: {@code setXRot} takes the remainder first and clamps afterwards, so
     *     {@code pitch % 360} must precede the clamp;</li>
     *     <li>Since 1.21.9: {@code calculateAbsolute} clamps first and then calls {@code setXRot};
     *     a remainder would undo the clamp, so **no** remainder may be applied.</li>
     * </ul>
     * The client accumulates relative angles on top of the current one, so relative values are
     * passed through unnormalized.
     */
    public static RotationData fromServer(ClientVersion version, float yaw, float pitch,
                                         boolean relativePitch, int transaction) {
        float normalizedPitch = pitch;
        if (!relativePitch) {
            if (version.isOlderThan(ClientVersion.V_1_21_9)) {
                normalizedPitch %= 360.0F;
            }
            normalizedPitch = MathUtil.clamp(normalizedPitch, -90.0F, 90.0F);
        }

        return new RotationData(yaw, normalizedPitch, transaction);
    }

    @Contract(mutates = "this")
    public void accept() {
        this.isAccepted = true;
    }
}
