package cn.aeth520.yuki.check.type;

import cn.aeth520.yuki.PluginLoader;
import cn.aeth520.yuki.Yuki;
import cn.aeth520.yuki.state.movement.MovementFrame;
import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.util.message.LogUtils;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.packettype.PacketTypeCommon;
import com.github.retrooper.packetevents.protocol.player.ClientVersion;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientCloseWindow;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerCloseWindow;
import org.bukkit.Bukkit;

public class InventoryCheck extends BlockPlaceCheck implements PacketCheck, BlockBreakCheck {
    protected static final long NONE = Long.MAX_VALUE;
    protected long closeTransaction = NONE;
    protected int closePacketsToSkip;

    public InventoryCheck(PlayerSession player) {
        super(player);
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        final PacketTypeCommon packetType = event.getPacketType();
        if (packetType == PacketType.Play.Client.CLICK_WINDOW) {
            final boolean shouldMitigate = PluginLoader.INSTANCE.getPluginSettings().isMitigateInventory();
            if (shouldMitigate && closeTransaction != NONE && !player.bypass && !player.noModifyPacketPermission && !isExempted()) {
                event.setCancelled(true);
                player.onPacketCancel();
                player.getInventory().requiresRefresh = true;
                LogUtils.debug("&b " + player.getName() + " has been closed inventory (&b"
                        + closeTransaction + "&7/&b" + NONE + "&7)");
            }
        } else if (packetType == PacketType.Play.Client.CLOSE_WINDOW) {
            if (closeTransaction != NONE && closePacketsToSkip-- <= 0) {
                closeTransaction = NONE;
            }
        }
    }

    private void packetClose() {
        if (closeTransaction != NONE) {
            return;
        }

        final int windowId = player.getInventory().openWindowID;
        player.user.writePacket(new WrapperPlayServerCloseWindow(windowId));
        closePacketsToSkip = 1;

        PacketEvents.getAPI().getProtocolManager().receivePacket(
                player.user.getChannel(), new WrapperPlayClientCloseWindow(windowId)
        );

        player.sendTransaction();
        final int transaction = player.lastTransactionSent.get();
        closeTransaction = transaction;

        player.latencyUtils.addRealTimeTask(transaction, () -> {
            if (closeTransaction == transaction) {
                closeTransaction = NONE;
            }
        });
        player.user.flushPackets();
    }

    public void closeInventory() {
        diffCloseType();
    }

    private void diffCloseType() {
        if (player.getClientVersion().isOlderThanOrEquals(ClientVersion.V_1_8)) {
            packetClose();
            return;
        }
        if (player.bukkitPlayer == null) {
            player.user.closeInventory();
        } else {
            Bukkit.getScheduler().runTask(Yuki.getInstance(),
                    () -> player.bukkitPlayer.closeInventory());
        }
    }

    public MovementFrame.MoveVectorData findMovement(MovementFrame movementFrame) {
        if (movementFrame instanceof MovementFrame.MoveVectorData) {
            return (MovementFrame.MoveVectorData) movementFrame;
        }
        while (movementFrame != null) {
            movementFrame = movementFrame.lastVector;
            if (movementFrame instanceof MovementFrame.MoveVectorData) {
                return (MovementFrame.MoveVectorData) movementFrame;
            }
        }
        return null;
    }
}
