package cn.aetheris.yuki.check.impl.player.multiactions;

import cn.aetheris.yuki.api.enums.CheckType;
import cn.aetheris.yuki.check.Check;
import cn.aetheris.yuki.check.CheckData;
import cn.aetheris.yuki.check.type.PacketCheck;
import cn.aetheris.yuki.player.PlayerData;
import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientInteractEntity;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientPlayerFlying;

@CheckData(name = "MultiActionsB", type = CheckType.MULTIACTIONS, configName = "MultiActionsB", description = "Attack + Switch same tick")
public final class MultiActionsB extends Check implements PacketCheck {

    private long tickCount = 0;
    private long lastAttackTick = -1;
    private long lastSwitchTick = -1;

    public MultiActionsB(PlayerData player) {
        super(player);
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (WrapperPlayClientPlayerFlying.isFlying(event.getPacketType())) {
            tickCount++;
            return;
        }

        // 只把真正攻击实体 (INTERACT_ENTITY + ATTACK) 计为攻击,
        // 挥臂动画 (ANIMATION) 会伴随物品使用(如扔雪球)发送, 不能作为攻击依据
        if (event.getPacketType() == PacketType.Play.Client.INTERACT_ENTITY) {
            WrapperPlayClientInteractEntity wrapper = new WrapperPlayClientInteractEntity(event);
            if (wrapper.getAction() != WrapperPlayClientInteractEntity.InteractAction.ATTACK) return;

            if (lastSwitchTick == tickCount) {
                flagAndAlert("attack+switch");
            }
            lastAttackTick = tickCount;
        } else if (event.getPacketType() == PacketType.Play.Client.HELD_ITEM_CHANGE) {
            if (lastAttackTick == tickCount) {
                flagAndAlert("attack+switch");
            }
            lastSwitchTick = tickCount;
        }
    }
}
