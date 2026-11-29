package cn.aetheris.yuki.check.impl.player.multiactions;

import cn.aetheris.yuki.api.enums.CheckType;
import cn.aetheris.yuki.check.Check;
import cn.aetheris.yuki.check.CheckData;
import cn.aetheris.yuki.check.type.PacketCheck;
import cn.aetheris.yuki.player.PlayerData;
import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientPlayerFlying;

@CheckData(name = "MultiActionsC", type = CheckType.MULTIACTIONS, configName = "MultiActionsC", description = "Use + Place same tick")
public final class MultiActionsC extends Check implements PacketCheck {

    private long tickCount = 0;
    private long lastUseTick = -1;

    public MultiActionsC(PlayerData player) {
        super(player);
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (WrapperPlayClientPlayerFlying.isFlying(event.getPacketType())) {
            tickCount++;
            return;
        }

        // vanilla 右键的合法顺序: 先 PLAYER_BLOCK_PLACEMENT(USE_ITEM_ON),
        // 方块不可交互时同 tick 紧跟 USE_ITEM(使用手中物品), 因此 PLACE→USE 不判违规,
        // 只判 USE 先于 PLACE 的反常顺序
        if (event.getPacketType() == PacketType.Play.Client.USE_ITEM) {
            lastUseTick = tickCount;
        } else if (event.getPacketType() == PacketType.Play.Client.PLAYER_BLOCK_PLACEMENT) {
            if (lastUseTick == tickCount) {
                flagAndAlert("use+place");
            }
        }
    }
}
