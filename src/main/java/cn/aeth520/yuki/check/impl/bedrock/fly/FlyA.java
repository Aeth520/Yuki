package cn.aeth520.yuki.check.impl.bedrock.fly;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.PacketCheck;
import cn.aeth520.yuki.player.PlayerData;
import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.event.PacketSendEvent;
import org.jetbrains.annotations.NotNull;

@CheckData(name = "FlyA (Air)", type = CheckType.BEDROCK, configName = "FlyA", decay = 1, experimental = true)
public class FlyA extends Check implements PacketCheck {

    public FlyA(@NotNull PlayerData player) {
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