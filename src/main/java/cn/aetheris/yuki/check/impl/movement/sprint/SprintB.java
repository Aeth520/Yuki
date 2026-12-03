package cn.aetheris.yuki.check.impl.movement.sprint;

import cn.aetheris.yuki.api.enums.CheckType;
import cn.aetheris.yuki.check.Check;
import cn.aetheris.yuki.check.CheckData;
import cn.aetheris.yuki.check.type.PostPredictionCheck;
import cn.aetheris.yuki.player.PlayerData;
import cn.aetheris.yuki.util.update.PredictionComplete;
import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.player.ClientVersion;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientEntityAction;

/**
 * 冲刺状态下撞击墙体。
 * <p>
 * 原版客户端在水平方向发生硬碰撞（horizontalCollision 为真且不是软碰撞）时会立即取消冲刺，
 * 因此"贴墙还在冲刺"是典型的 Sprint 作弊特征。
 */
@CheckData(name = "SprintB (Wall)", type = CheckType.SPRINT, configName = "SprintB", setback = 5,
        description = "Sprinting while colliding with a wall", experimental = true)
public class SprintB extends Check implements PostPredictionCheck {

    private boolean startedSprintingThisTick;
    private boolean wasHardHorizontalCollision;

    public SprintB(PlayerData player) {
        super(player);
    }

    @Override
    public void onPacketReceive(final PacketReceiveEvent event) {
        if (event.getPacketType() != PacketType.Play.Client.ENTITY_ACTION) return;

        final WrapperPlayClientEntityAction wrapper = new WrapperPlayClientEntityAction(event);
        if (wrapper.getAction() == WrapperPlayClientEntityAction.Action.START_SPRINTING) {
            startedSprintingThisTick = true;
        }
    }

    @Override
    public void onPredictionComplete(final PredictionComplete predictionComplete) {
        if (predictionComplete.isChecked()) {
            if (wasHardHorizontalCollision
                    && !startedSprintingThisTick
                    && !player.uncertaintyHandler.isNearGlitchyBlock
                    && !player.inVehicle()
                    && !player.uncertaintyHandler.lastVehicleSwitch.hasOccurredSince(0)
                    && (!player.wasTouchingWater || player.getClientVersion().isOlderThan(ClientVersion.V_1_13))
                    && player.wasLastPredictionCompleteChecked) {
                if (player.isSprinting) {
                    flagAndAlertWithSetback("wall");
                } else {
                    rewardBufferAndVL();
                }
            }
        }

        wasHardHorizontalCollision = player.horizontalCollision && !player.softHorizontalCollision
                && player.wasLastPredictionCompleteChecked;
        startedSprintingThisTick = false;
    }
}
