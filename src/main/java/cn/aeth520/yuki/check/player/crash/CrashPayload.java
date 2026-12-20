package cn.aeth520.yuki.check.player.crash;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.PacketCheck;
import cn.aeth520.yuki.player.PlayerSession;

import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientPlayerFlying;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientPluginMessage;

import java.util.Set;

/**
 * Sent invalid payload.
 */
@CheckData(
        name = "CrashPayload",
        type = CheckType.CRASH,
        configName = "CrashPayload",
        description = "sent invalid payload"
)
public final class CrashPayload extends Check implements PacketCheck {
    private final Set<String> CHANNEL_NAMES = Set.of("MC|BOpen", "MC|BEdit", "MC|BSign");

    public CrashPayload(PlayerSession player) {
        super(player);
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (event.getPacketType() == PacketType.Play.Client.PLUGIN_MESSAGE) {
            WrapperPlayClientPluginMessage packet = new WrapperPlayClientPluginMessage(event);
            String channelName = packet.getChannelName();

            if (CHANNEL_NAMES.contains(channelName)) {
                buffer += 2;
                if (buffer > 4) {
                    if (reportViolation("c= " + channelName) && shouldModifyPackets()) {
                        kickPlayer();
                        player.onPacketCancel();
                        event.setCancelled(true);
                    }
                }
            } else if (WrapperPlayClientPlayerFlying.isFlying(event.getPacketType())) {
                buffer -= Math.min(buffer, 1);
            }
        }
    }
}
