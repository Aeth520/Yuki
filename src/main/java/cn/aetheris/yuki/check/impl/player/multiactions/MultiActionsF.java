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

@CheckData(name = "MultiActionsF", type = CheckType.MULTIACTIONS, configName = "MultiActionsF", description = "Attack + Interact same tick")
public final class MultiActionsF extends Check implements PacketCheck {

    private long tickCount = 0;
    private long lastAttackTick = -1;
    private long lastInteractTick = -1;

    public MultiActionsF(PlayerData player) {
        super(player);
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (WrapperPlayClientPlayerFlying.isFlying(event.getPacketType())) {
            tickCount++;
            return;
        }

        if (event.getPacketType() == PacketType.Play.Client.INTERACT_ENTITY) {
            // 攻击实体时客户端会同时发送 INTERACT_ENTITY(ATTACK) + ANIMATION(挥臂),
            // 因此攻击与交互必须在 INTERACT_ENTITY 内部按动作区分, 不能用 ANIMATION 判定攻击
            WrapperPlayClientInteractEntity wrapper = new WrapperPlayClientInteractEntity(event);
            if (wrapper.getAction() == WrapperPlayClientInteractEntity.InteractAction.ATTACK) {
                if (lastInteractTick == tickCount) {
                    flagAndAlert("attack+interact");
                }
                lastAttackTick = tickCount;
            } else {
                // INTERACT / INTERACT_AT = 右键交互实体
                if (lastAttackTick == tickCount) {
                    flagAndAlert("attack+interact");
                }
                lastInteractTick = tickCount;
            }
        }
    }
}
