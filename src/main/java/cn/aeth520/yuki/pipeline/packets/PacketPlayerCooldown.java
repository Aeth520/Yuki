package cn.aeth520.yuki.pipeline.packets;

import cn.aeth520.yuki.pipeline.packets.abstracts.SessionPacketBridge;
import cn.aeth520.yuki.player.PlayerSession;

import com.github.retrooper.packetevents.event.PacketListenerPriority;
import com.github.retrooper.packetevents.event.PacketSendEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSetCooldown;

public final class PacketPlayerCooldown extends SessionPacketBridge {
    public PacketPlayerCooldown() {
        super(PacketListenerPriority.HIGH);
    }

    @Override
    public void onPacketSend(PacketSendEvent event) {
        if (event.getPacketType() == PacketType.Play.Server.SET_COOLDOWN) {
            WrapperPlayServerSetCooldown cooldown = new WrapperPlayServerSetCooldown(event);

            PlayerSession player = getData(event.getUser());
            if (player == null) return;

            int lastTransactionSent = player.lastTransactionSent.get();

            if (cooldown.getCooldownTicks() == 0) {
                player.latencyTransactions.addRealTimeTask(lastTransactionSent + 1, () -> player.checkIndex.getCooldownTimeline().removeCooldown(cooldown.getCooldownGroup()));
            } else {
                player.latencyTransactions.addRealTimeTask(lastTransactionSent, () -> player.checkIndex.getCooldownTimeline().addCooldown(cooldown.getCooldownGroup(),
                        cooldown.getCooldownTicks(), lastTransactionSent));
            }
        }
    }
}
