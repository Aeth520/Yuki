package cn.aeth520.yuki.check.combat.rotation;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.combat.rotation.strategy.*;
import cn.aeth520.yuki.check.type.PacketCheck;
import cn.aeth520.yuki.check.util.rotation.RotationDetectionStrategy;
import cn.aeth520.yuki.check.util.rotation.DetectionContext;
import cn.aeth520.yuki.check.util.rotation.entity.Rotation;
import cn.aeth520.yuki.player.PlayerSession;

import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.protocol.entity.type.EntityTypes;

import java.util.ArrayList;
import java.util.List;

/**
 * Chained rotation strategies producing a synthetic aim path.
 */
@CheckData(
        name = "RotationStrategyChain",
        type = CheckType.ANALYSIS,
        configName = "RotationStrategyChain",
        description = "Chained rotation strategies producing a synthetic aim path",
        decay = 0.85,
        experimental = true
)
public class RotationStrategyChain extends Check implements PacketCheck {
    private final DetectionContext context;
    private final List<RotationDetectionStrategy> detectionStrategies;
    public ArrayList<Rotation> rotations = new ArrayList<>();

    public RotationStrategyChain(PlayerSession player) {
        super(player);
        detectionStrategies = initializeDetectionStrategies();
        context = new DetectionContext(player);
    }

    private List<RotationDetectionStrategy> initializeDetectionStrategies() {
        return List.of(
                new AccelerationDetection(),
                new RotationPathAnalysis(),
                new CorrelationAnalysis(),
                new CoordinationDetection(),
                new FrictionDetection()
        );
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (!isFlying(event.getPacketType())) return;
        if (player.isTeleporting()) {
            resetDetectionStrategies();
            return;
        }

        if (!shouldModifyPackets()) {
            return;
        }

        final float movedYaw = player.getYaw() - player.getLastYaw();
        final float movedPitch = player.getPitch() - player.getLastPitch();
        rotations.add(new Rotation(movedYaw, movedPitch));
        if (rotations.size() > 100) {
            rotations.remove(0);
        }
        if (!player.hasAttackedSince(2000)) {
            resetDetectionStrategies();
            return;
        }

        if (player.target == null) {
            resetDetectionStrategiesChangeTarget();
            return;
        }

        if (player.lastTarget != player.target) {
            resetDetectionStrategiesChangeTarget();
            return;
        }

        if (player.target.getType() != EntityTypes.PLAYER) {
            resetDetectionStrategiesChangeTarget();
            return;
        }

        updateDetectionContext(player);
        executeDetectionStrategies(player);
        saveLastRotationValues();
    }

    private void updateDetectionContext(PlayerSession profile) {
        context.setRotations(rotations);
        context.setDeltaYaw(profile.getRotationTracker().deltaYaw % 360F);
        context.setDeltaPitch(profile.getRotationTracker().deltaPitch);

        if (profile.getTarget() != null) {
            context.setOptimalYaw(player.getRotationTracker().optimalYaw);
        }
        final float movedYaw = player.getYaw() - player.getLastYaw();
        final float movedPitch = player.getPitch() - player.getLastPitch();

        context.updateMovementData(
                profile.getYaw(),
                profile.getPitch(),
                time()
        );
        context.updateRotation(new Rotation(
                profile.getYaw(),
                profile.getPitch()
        ));
        context.updateRotationDelta(new Rotation(
                movedYaw,
                movedPitch
        ));
    }

    private void executeDetectionStrategies(PlayerSession profile) {
        for (RotationDetectionStrategy strategy : detectionStrategies) {
            strategy.detect(profile, context);
        }
    }

    private void resetDetectionStrategies() {
        for (RotationDetectionStrategy strategy : detectionStrategies) {
            strategy.reset();
        }
    }

    private void resetDetectionStrategiesChangeTarget() {
        for (RotationDetectionStrategy strategy : detectionStrategies) {
            strategy.changeTarget();
        }
    }

    private void saveLastRotationValues() {
        context.setLastDeltaYaw(context.getDeltaYaw());
        context.setLastDeltaPitch(context.getDeltaPitch());
        context.setLastOptimalYaw(context.getOptimalYaw());
    }
}
