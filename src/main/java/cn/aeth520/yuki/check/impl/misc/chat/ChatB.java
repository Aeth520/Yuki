package cn.aeth520.yuki.check.impl.misc.chat;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.PacketCheck;
import cn.aeth520.yuki.check.util.exempts.types.ExemptType;
import cn.aeth520.yuki.player.PlayerData;
import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientChatMessage;

@CheckData(name = "ChatB", configName = "ChatB", type = CheckType.CHAT, description = "Chat Message Frequency")
public final class ChatB extends Check implements PacketCheck {

    private long minInterval;
    private long lastChatTime = -1L;

    public ChatB(PlayerData player) {
        super(player);
    }

    @Override
    public void reload() {
        super.reload();
        this.minInterval = getConfig().getIntElse(getConfigName() + ".min-interval", 200);
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (event.getPacketType() != PacketType.Play.Client.CHAT_MESSAGE) return;

        if (isExempt(ExemptType.TELEPORT)) return;

        final long now = System.currentTimeMillis();

        if (lastChatTime != -1L) {
            final long diff = now - lastChatTime;

            if (diff < minInterval) {
                if (flagAndAlert("interval= " + diff + "ms")) {
                    event.setCancelled(true);
                    player.onPacketCancel();
                }
            } else {
                rewardBufferAndVL();
            }
        }

        lastChatTime = now;
    }
}
