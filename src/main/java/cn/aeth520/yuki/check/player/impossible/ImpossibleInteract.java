package cn.aeth520.yuki.check.player.impossible;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.PacketCheck;
import cn.aeth520.yuki.player.PlayerSession;

import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.packettype.PacketTypeCommon;

import java.util.Set;

/**
 * Check interact when player died.
 */
@CheckData(
        name = "ImpossibleInteract",
        type = CheckType.IMPOSSIBLE,
        configName = "ImpossibleInteract",
        description = "Check interact when player died",
        decay = 0.85
)

public final class ImpossibleInteract extends Check implements PacketCheck {
    private static final Set<PacketTypeCommon> PACKET_TYPES = Set.of(
            PacketType.Play.Client.INTERACT_ENTITY,
            PacketType.Play.Client.PLAYER_DIGGING,
            PacketType.Play.Client.PLAYER_BLOCK_PLACEMENT,
            PacketType.Play.Client.HELD_ITEM_CHANGE,
            PacketType.Play.Client.CLICK_WINDOW,
            PacketType.Play.Client.CLOSE_WINDOW,
            PacketType.Play.Client.PLAYER_POSITION
    );
    private int deathTick;

    public ImpossibleInteract(PlayerSession player) {
        super(player);
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (!player.clientEntities.getSelf().isDead) {
            deathTick = 0;
            return;
        }

        if (PACKET_TYPES.contains(event.getPacketType())) {
            deathTick++;
        }

        if (deathTick > 60 && buffer++ > 5) {
            if (alert("ticks= " + deathTick)) {
                player.getSetbackTeleportUtil().executeNonSimulatingSetback();
                player.onPacketCancel();
            }
        } else {
            decayBufferOrViolations();
        }
    }
}
