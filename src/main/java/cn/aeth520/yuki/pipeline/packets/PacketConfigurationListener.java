package cn.aeth520.yuki.pipeline.packets;

import cn.aeth520.yuki.check.util.handler.PayloadValidator;
import cn.aeth520.yuki.pipeline.packets.abstracts.AbstractPacketListener;
import cn.aeth520.yuki.player.PlayerSession;

import com.github.retrooper.packetevents.event.PacketListenerPriority;
import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.wrapper.configuration.client.WrapperConfigClientPluginMessage;

public final class PacketConfigurationListener extends AbstractPacketListener {
    public PacketConfigurationListener() {
        super(PacketListenerPriority.LOWEST);
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (event.getPacketType() == PacketType.Configuration.Client.PLUGIN_MESSAGE) {
            PlayerSession player = getData(event.getUser());
            if (player == null) return;

            WrapperConfigClientPluginMessage wrapper = new WrapperConfigClientPluginMessage(event);
            String channelName = wrapper.getChannelName();
            byte[] data = wrapper.getData();
            if (channelName.equalsIgnoreCase("minecraft:brand") || channelName.equals("MC|Brand")) {
                player.checkManager.getCheck(PayloadValidator.class).handle(channelName, data);
            }
        }
    }
}
