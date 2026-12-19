package cn.aeth520.yuki.check.player.packet;

import cn.aeth520.yuki.Yuki;
import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.PostPredictionCheck;
import cn.aeth520.yuki.check.util.exempts.types.ExemptType;
import cn.aeth520.yuki.data.player.HeadRotation;
import cn.aeth520.yuki.player.PlayerData;

import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.manager.server.ServerVersion;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.player.ClientVersion;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientUseItem;

import java.util.LinkedList;
import java.util.List;

/**
 * Rotation in use item packet did not match tick rotation.
 */
@CheckData(
        name = "PacketUseItemRotation",
        type = CheckType.BADPACKETS,
        configName = "PacketUseItemRotation",
        description = "Rotation in use item packet did not match tick rotation",
        decay = 0.76,
        experimental = true
)
public final class PacketUseItemRotation extends Check implements PostPredictionCheck {
    private final List<HeadRotation> rotations = new LinkedList<>();

    public PacketUseItemRotation(PlayerData player) {
        super(player);
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (isExempt(ExemptType.INVALID_GAMEMODE)) {
            rotations.clear();
            return;
        }

        if (event.getPacketType() == PacketType.Play.Client.USE_ITEM && player.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_21)
                && Yuki.getInstance().getPacketEventsManager().getServerVersion().isNewerThanOrEquals(ServerVersion.V_1_21)) {
            WrapperPlayClientUseItem packet = new WrapperPlayClientUseItem(event);
            rotations.add(new HeadRotation(packet.getYaw(), packet.getPitch()));
        }

        if (isTickPacket(event.getPacketType())) {
            boolean allowLast = player.canSkipTicksPreVia() && (event.getPacketType() == PacketType.Play.Client.PLAYER_POSITION_AND_ROTATION || event.getPacketType() == PacketType.Play.Client.PLAYER_ROTATION);
            for (HeadRotation rotation : rotations) {
                if (rotation.getYaw() == player.yaw && rotation.getPitch() == player.pitch) {
                    allowLast = false;
                    continue;
                }

                if (rotation.getYaw() == player.lastYaw && rotation.getPitch() == player.lastPitch && allowLast) {
                    continue;
                }

                if (reportViolation()) {
                    player.mitigateDamage();
                }
            }

            rotations.clear();
        }
    }
}
