package cn.aeth520.yuki.check.misc.spam;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.PacketCheck;
import cn.aeth520.yuki.player.PlayerSession;

import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientChatMessage;

/**
 * Sent Invalid Client Message.
 */
@CheckData(
        name = "ClientMessageSpam",
        type = CheckType.SPAM,
        configName = "ClientMessageSpam",
        description = "Sent Invalid Client Message",
        decay = 1.0
)
public final class ClientMessageSpam extends Check implements PacketCheck {
    public ClientMessageSpam(PlayerSession player) {
        super(player);
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (event.getPacketType() != PacketType.Play.Client.CHAT_MESSAGE) return;

        final WrapperPlayClientChatMessage message = new WrapperPlayClientChatMessage(event);
        final String msg = message.getMessage();

        if (msg.contains("LiquidBounce Client | liquidbounce(.net) | CCBlueX on yt")) {
            punishment(event, "LiquidBounceClient" + "\nmessage= " + message.getMessage());
        } else if (msg.contains("Buy Minecraft Legit and stop using cracked servers") || msg.contains("get FDPClient")) {
            punishment(event, "FDPClient");
        } else if (msg.contains("SilenceFix Best The Config Free") || msg.contains("895367254")) {
            punishment(event, "SilenceFix");
        } else if (msg.equals("Meteor on Crack!")) {
            punishment(event, "Meteor");
        } else if (msg.contains("get Flux @Flux.today")) {
            punishment(event, "FluxClient" + "\nmessage= " + message.getMessage());
        } else if (msg.contains("[欣欣公益") && msg.contains("免费获取点击右边的代码")) {
            if (buffer++ > 2) {
                if (reportViolation("reason= " + message.getMessage())) {
                    event.setCancelled(true);
                    player.onPacketCancel();
                    kickPlayer();
                }
            } else {
                decayBufferOrViolations();
            }
        }
    }

    private void punishment(PacketReceiveEvent event, String reason) {
        if (reportViolation("reason= " + reason)) {
            event.setCancelled(true);
            player.onPacketCancel();
            kickPlayer();
        }
    }
}
