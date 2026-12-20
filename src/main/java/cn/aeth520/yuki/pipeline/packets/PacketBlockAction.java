package cn.aeth520.yuki.pipeline.packets;

import cn.aeth520.yuki.PluginLoader;
import cn.aeth520.yuki.state.block.ShulkerState;
import cn.aeth520.yuki.pipeline.packets.abstracts.SessionPacketBridge;
import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.util.materials.Materials;

import com.github.retrooper.packetevents.event.PacketListenerAbstract;
import com.github.retrooper.packetevents.event.PacketListenerPriority;
import com.github.retrooper.packetevents.event.PacketSendEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.world.states.WrappedBlockState;
import com.github.retrooper.packetevents.util.Vector3i;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerBlockAction;

public final class PacketBlockAction extends SessionPacketBridge {
    public PacketBlockAction() {
        super(PacketListenerPriority.HIGH);
    }

    @Override
    public void onPacketSend(PacketSendEvent event) {
        if (event.getPacketType() != PacketType.Play.Server.BLOCK_ACTION) return;

        PlayerSession player = getData(event.getUser());
        if (player == null) return;

        WrapperPlayServerBlockAction action = new WrapperPlayServerBlockAction(event);
        Vector3i pos = action.getBlockPosition();

        player.latencyTransactions.addRealTimeTask(player.lastTransactionSent.get(), () -> {
            WrappedBlockState state = player.clientWorld.getBlock(pos);
            if (!Materials.isShulker(state.getType())) return;

            boolean closing = action.getActionData() < 1;
            ShulkerState data = new ShulkerState(pos, player.lastTransactionSent.get(), closing);

            player.clientWorld.openShulkerBoxes.remove(data);
            player.clientWorld.openShulkerBoxes.add(data);
        });
    }
}
