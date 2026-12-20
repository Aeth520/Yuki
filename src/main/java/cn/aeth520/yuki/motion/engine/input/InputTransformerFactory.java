package cn.aeth520.yuki.motion.engine.input;

import cn.aeth520.yuki.player.PlayerSession;

import com.github.retrooper.packetevents.protocol.player.ClientVersion;

public final class InputTransformerFactory {
    private InputTransformerFactory() {
    }

    public static InputTransformer create(PlayerSession player) {
        if (player.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_21_5)) {
            return new ModernInputTransformer();
        }
        return new FloatInputTransformer();
    }
}
