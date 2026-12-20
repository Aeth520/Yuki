package cn.aeth520.yuki.check.player.interaction;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.PacketCheck;
import cn.aeth520.yuki.player.PlayerSession;

import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientPlayerFlying;

/**
 * Use + Place same tick.
 */
@CheckData(
        name = "MultiActionUsePlace",
        type = CheckType.MULTIACTIONS,
        configName = "MultiActionUsePlace",
        description = "Use + Place same tick"
)
public final class MultiActionUsePlace extends Check implements PacketCheck {
    private long tickCount = 0;
    private long lastUseTick = -1;

    public MultiActionUsePlace(PlayerSession player) {
        super(player);
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (WrapperPlayClientPlayerFlying.isFlying(event.getPacketType())) {
            tickCount++;
            return;
        }

        // The legal order for a vanilla right click is PLAYER_BLOCK_PLACEMENT (USE_ITEM_ON) first;
        // when the block is not interactable, USE_ITEM (use the held item) follows on the same tick.
        // PLACE -> USE is therefore legal and only the reversed order, USE before PLACE, is flagged.
        if (event.getPacketType() == PacketType.Play.Client.USE_ITEM) {
            lastUseTick = tickCount;
        } else if (event.getPacketType() == PacketType.Play.Client.PLAYER_BLOCK_PLACEMENT) {
            if (lastUseTick == tickCount) {
                reportViolation("use+place");
            }
        }
    }
}
