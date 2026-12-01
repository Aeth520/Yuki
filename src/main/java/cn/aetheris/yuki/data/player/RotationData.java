package cn.aetheris.yuki.data.player;

import cn.aetheris.yuki.math.MathUtil;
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
     * 按客户端版本把服务端下发的 PLAYER_ROTATION 归一化成「客户端最终会得到什么角度」。
     * <p>
     * 各版本服务端对 pitch 的处理并不一致，直接统一做 {@code pitch % 360} 再 clamp 会在部分版本上
     * 算错期望值，导致传送确认被误判为不匹配：
     * <ul>
     *     <li>1.21.9 之前：{@code setXRot} 里先取余再 clamp，所以要 {@code pitch % 360} 后再 clamp；</li>
     *     <li>1.21.9 起：{@code calculateAbsolute} 先 clamp 再 {@code setXRot}，取余会破坏 clamp 的结果，
     *     因此**不能**再取余。</li>
     * </ul>
     * 相对角（relative）由客户端在原角度上累加，这里不做归一化，原样保留。
     */
    public static RotationData fromServer(final ClientVersion version, final float yaw, final float pitch,
                                         final boolean relativePitch, final int transaction) {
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
