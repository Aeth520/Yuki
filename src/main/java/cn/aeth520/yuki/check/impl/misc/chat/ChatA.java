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

@CheckData(name = "ChatA", configName = "ChatA", type = CheckType.CHAT, description = "Invalid Chat Message Length")
public final class ChatA extends Check implements PacketCheck {

    private int maxLength;

    public ChatA(PlayerData player) {
        super(player);
    }

    @Override
    public void reload() {
        super.reload();
        this.maxLength = getConfig().getIntElse(getConfigName() + ".max-length", 256);
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (event.getPacketType() != PacketType.Play.Client.CHAT_MESSAGE) return;

        if (isExempt(ExemptType.TELEPORT)) return;

        final WrapperPlayClientChatMessage message = new WrapperPlayClientChatMessage(event);
        final String msg = message.getMessage();

        if (msg.length() > maxLength) {
            if (flagAndAlert("length= " + msg.length())) {
                event.setCancelled(true);
                player.onPacketCancel();
                kickPlayer();
            }
        }
    }
}
