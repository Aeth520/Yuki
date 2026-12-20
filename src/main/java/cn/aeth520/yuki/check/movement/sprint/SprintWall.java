package cn.aeth520.yuki.check.movement.sprint;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.PostPredictionCheck;
import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.util.update.PredictionComplete;

import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.player.ClientVersion;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientEntityAction;

/**
 * Sprinting into a wall.
 * <p>
 * The vanilla client cancels sprinting as soon as a hard horizontal collision occurs
 * (horizontalCollision true and not a soft collision), so "still sprinting while pressed against
 * a wall" is a characteristic sprint cheat pattern.
 */
@CheckData(
        name = "SprintWall",
        type = CheckType.SPRINT,
        configName = "SprintWall",
        description = "Sprinting while colliding with a wall",
        setback = 5,
        experimental = true
)
public class SprintWall extends Check implements PostPredictionCheck {
    private boolean startedSprintingThisTick;
    private boolean wasHardHorizontalCollision;

    public SprintWall(PlayerSession player) {
        super(player);
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (event.getPacketType() != PacketType.Play.Client.ENTITY_ACTION) return;

        final WrapperPlayClientEntityAction wrapper = new WrapperPlayClientEntityAction(event);
        if (wrapper.getAction() == WrapperPlayClientEntityAction.Action.START_SPRINTING) {
            startedSprintingThisTick = true;
        }
    }

    @Override
    public void onPredictionComplete(PredictionComplete predictionComplete) {
        if (predictionComplete.isChecked()) {
            if (wasHardHorizontalCollision
                    && !startedSprintingThisTick
                    && !player.uncertaintyWindow.isNearGlitchyBlock
                    && !player.inVehicle()
                    && !player.uncertaintyWindow.lastVehicleSwitch.hasOccurredSince(0)
                    && (!player.wasTouchingWater || player.getClientVersion().isOlderThan(ClientVersion.V_1_13))
                    && player.wasLastPredictionCompleteChecked) {
                if (player.isSprinting) {
                    reportAndSetback("wall");
                } else {
                    decayBufferOrViolations();
                }
            }
        }

        wasHardHorizontalCollision = player.horizontalCollision && !player.softHorizontalCollision
                && player.wasLastPredictionCompleteChecked;
        startedSprintingThisTick = false;
    }
}
