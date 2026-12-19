package cn.aeth520.yuki.check.bedrock.fly;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.PacketCheck;
import cn.aeth520.yuki.player.PlayerData;

import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.event.PacketSendEvent;
import org.jetbrains.annotations.NotNull;

/**
 * Movement while in a boat or on a bed that the client reports as flying.
 */
@CheckData(
        name = "BedrockFly",
        type = CheckType.BEDROCK,
        configName = "BedrockFly",
        description = "Movement while in a boat or on a bed that the client reports as flying",
        decay = 1,
        experimental = true
)
public class BedrockFly extends Check implements PacketCheck {
    public BedrockFly(@NotNull PlayerData player) {
        super(player);
    }

    @Override
    public void onPacketSend(PacketSendEvent event) {
        if (!player.isBedrockPlayer) {
            return;
        }
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (!player.isBedrockPlayer) {
            return;
        }
    }
}
