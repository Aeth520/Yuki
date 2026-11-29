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

@CheckData(name = "MultiActionsE", type = CheckType.MULTIACTIONS, configName = "MultiActionsE", description = "Multiple attacks same tick")
public final class MultiActionsE extends Check implements PacketCheck {

    private long tickCount = 0;
    private long lastAttackTick = -1;
    private double multiAttackBuffer = 0;

    public MultiActionsE(PlayerData player) {
        super(player);
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (WrapperPlayClientPlayerFlying.isFlying(event.getPacketType())) {
            tickCount++;
            return;
        }

        // 只把真正攻击实体 (INTERACT_ENTITY + ATTACK) 计为攻击,
        // 挥臂动画 (ANIMATION) 在挖掘方块时每 tick 都会发送, 不能作为攻击依据
        if (event.getPacketType() == PacketType.Play.Client.INTERACT_ENTITY) {
            WrapperPlayClientInteractEntity wrapper = new WrapperPlayClientInteractEntity(event);
            if (wrapper.getAction() != WrapperPlayClientInteractEntity.InteractAction.ATTACK) return;

            if (lastAttackTick == tickCount) {
                // 偶发的同 tick 双击有合法来源(鼠标开关老化弹跳 5-30ms、快速连点落在同一 50ms 窗口),
                // 作弊特征是持续每 tick 多次攻击 → 用缓冲区分偶发与持续
                if (multiAttackBuffer++ > 4) {
                    flagAndAlert("multi-attack");
                    multiAttackBuffer = 3;
                }
            } else {
                lastAttackTick = tickCount;
                multiAttackBuffer = Math.max(0, multiAttackBuffer - 0.5);
            }
        }
    }
}
