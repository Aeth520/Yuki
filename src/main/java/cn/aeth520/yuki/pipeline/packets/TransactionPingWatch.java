package cn.aeth520.yuki.pipeline.packets;

import cn.aeth520.yuki.PluginLoader;
import cn.aeth520.yuki.check.player.packet.PacketKeepAliveEcho;
import cn.aeth520.yuki.check.util.exempts.types.ExemptType;
import cn.aeth520.yuki.state.util.Pair;
import cn.aeth520.yuki.pipeline.packets.abstracts.SessionPacketBridge;
import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.util.message.Colors;

import com.github.retrooper.packetevents.event.PacketListenerPriority;
import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.event.PacketSendEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientPong;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientWindowConfirmation;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerPing;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerWindowConfirmation;
import net.kyori.adventure.text.Component;

import java.text.DecimalFormat;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class TransactionPingWatch extends SessionPacketBridge {
    private static final Map<String, Long> playerPingExceededTime = new ConcurrentHashMap<>();

    public TransactionPingWatch() {
        super(PacketListenerPriority.LOWEST);
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (event.getPacketType() == PacketType.Play.Client.WINDOW_CONFIRMATION) {
            WrapperPlayClientWindowConfirmation transaction = new WrapperPlayClientWindowConfirmation(event);
            short id = transaction.getActionId();

            PlayerSession data = getData(event.getUser());
            if (data == null) return;
            data.packetState.lastTransactionPacketWasValid = false;

            if (id <= 0 && data.addTransactionResponse(id)) {
                data.packetState.lastTransactionPacketWasValid = true;
                event.setCancelled(true);
            }

            if (!transaction.isAccepted()) {
                if (data.checkIndex.getCheck(PacketKeepAliveEcho.class).reportViolation("id= " + id)) {
                    event.setCancelled(true);
                    return;
                }
            }
            executeHighPingKick(data);
        }

        if (event.getPacketType() == PacketType.Play.Client.PONG) {
            WrapperPlayClientPong pong = new WrapperPlayClientPong(event);
            PlayerSession data = getData(event.getUser());
            if (data == null) return;
            data.packetState.lastTransactionPacketWasValid = false;
            data.vehicleTicks = data.clientEntities.getSelf().getRiding() != null ? data.vehicleTicks + 1 : 0;

            int id = pong.getId();

            if (id == (short) id) {
                short shortID = ((short) id);
                if (data.addTransactionResponse(shortID)) {
                    data.packetState.lastTransactionPacketWasValid = true;

                    event.setCancelled(true);
                }
            }
            executeHighPingKick(data);
        }
    }

    @Override
    public void onPacketSend(PacketSendEvent event) {
        if (event.getPacketType() == PacketType.Play.Server.WINDOW_CONFIRMATION) {
            WrapperPlayServerWindowConfirmation confirmation = new WrapperPlayServerWindowConfirmation(event);
            short id = confirmation.getActionId();
            PlayerSession data = getData(event.getUser());
            if (data == null) return;
            data.packetState.lastServerTransWasValid = false;

            if (id <= 0) {
                if (data.didWeSendThatTrans.remove(id)) {
                    data.packetState.lastServerTransWasValid = true;
                    data.transactionsSent.add(new Pair<>(id, System.nanoTime()));
                    data.lastTransactionSent.getAndIncrement();
                    data.lastTransSent = System.currentTimeMillis();
                }
            }
        }

        if (event.getPacketType() == PacketType.Play.Server.PING) {
            WrapperPlayServerPing pong = new WrapperPlayServerPing(event);
            int id = pong.getId();
            PlayerSession player = getData(event.getUser());
            if (player == null) return;
            player.packetState.lastServerTransWasValid = false;

            if (id == (short) id) {
                Short shortID = ((short) id);
                if (player.didWeSendThatTrans.remove(shortID)) {
                    player.packetState.lastServerTransWasValid = true;
                    player.transactionsSent.add(new Pair<>(shortID, System.nanoTime()));
                    player.lastTransactionSent.getAndIncrement();
                    player.lastTransSent = System.currentTimeMillis();
                }
            }
        }
    }

    private void executeHighPingKick(PlayerSession data) {
        if (!data.isBypass()
                && !(data.getBukkitPlayer() != null && data.getBukkitPlayer().hasPermission("yuki.exempt.highpingkick"))
                && PluginLoader.INSTANCE.getPluginSettings().isHighPingKick()) {
            if (data.getExemptions().isExempt(ExemptType.JOIN)) {
                return;
            }

            long currentPing = data.getTransactionPing();
            double maxPing = PluginLoader.INSTANCE.getPluginSettings().getHighPingThreshold();

            if (currentPing > maxPing) {
                long currentTime = System.currentTimeMillis();
                playerPingExceededTime.putIfAbsent(data.getName(), currentTime);

                long lastExceededTime = playerPingExceededTime.get(data.getName());
                long diff = currentTime - lastExceededTime;
                DecimalFormat df = new DecimalFormat("#.#");
                String formatted = df.format(diff);
                if (diff >= (PluginLoader.INSTANCE.getPluginSettings().getHighPingDuration() * 1000L)) {
                    data.disconnect(Component.text(Colors.color(PluginLoader.INSTANCE.getTranslations().i18nWithoutPrefix("kick.invalid-ping")
                            .replace("%ping%", data.getTransactionPing() + "")
                            .replace("%duration%", formatted))));
                }
            } else {
                playerPingExceededTime.remove(data.getName());
            }
        }
    }
}
