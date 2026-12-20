package cn.aeth520.yuki.check.player.impossible;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.PacketCheck;
import cn.aeth520.yuki.player.PlayerSession;

import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.player.ClientVersion;
import com.github.retrooper.packetevents.protocol.player.DiggingAction;
import com.github.retrooper.packetevents.protocol.world.BlockFace;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientPlayerDigging;

import java.util.Locale;

/**
 * Checks for invalid release use item packet.
 */
@CheckData(
        name = "ImpossibleUseItem",
        type = CheckType.IMPOSSIBLE,
        configName = "ImpossibleUseItem",
        description = "Checks for invalid release use item packet"
)
public class ImpossibleUseItem extends Check implements PacketCheck {
    public ImpossibleUseItem(PlayerSession player) {
        super(player);
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (event.getPacketType() == PacketType.Play.Client.PLAYER_DIGGING) {
            final WrapperPlayClientPlayerDigging packet = new WrapperPlayClientPlayerDigging(event);

            if (packet.getAction() == DiggingAction.START_DIGGING
                    || packet.getAction() == DiggingAction.FINISHED_DIGGING
                    || packet.getAction() == DiggingAction.CANCELLED_DIGGING) {
                return;
            }

            final BlockFace expectedFace = player.getClientVersion().isOlderThanOrEquals(ClientVersion.V_1_7_10) && packet.getAction() == DiggingAction.RELEASE_USE_ITEM
                    ? BlockFace.SOUTH : BlockFace.DOWN;

            if (packet.getBlockFace() != expectedFace
                    || packet.getBlockPosition().getX() != 0
                    || packet.getBlockPosition().getY() != 0
                    || packet.getBlockPosition().getZ() != 0
                    || packet.getSequence() != 0) {
                if (packet.getAction() == DiggingAction.RELEASE_USE_ITEM) return;

                if (buffer++ > 4) {
                    if (reportViolation("p= " + packet.getBlockPosition().getX() + " | " + packet.getBlockPosition().getY() + " | " + packet.getBlockPosition().getZ()
                            + "\ns= " + packet.getSequence()
                            + "\na= " + packet.getAction().toString().toLowerCase(Locale.ROOT)
                    )) {
                        event.setCancelled(true);
                        player.onPacketCancel();
                    }
                } else {
                    decayBufferOrViolations();
                }
            }
        }
    }
}
