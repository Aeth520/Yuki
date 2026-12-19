package cn.aeth520.yuki.check.movement.vehicle;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.PacketCheck;
import cn.aeth520.yuki.check.util.exempts.types.ExemptType;
import cn.aeth520.yuki.player.PlayerData;
import cn.aeth520.yuki.protocol.nms.PaperUtils;
import cn.aeth520.yuki.util.location.PacketLocation;

import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.protocol.potion.PotionTypes;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientPlayerFlying;

import java.util.Collections;
import java.util.OptionalInt;

/**
 * Abnormal movement around the vehicle.
 */
@CheckData(
        name = "VehicleFlyDrift",
        type = CheckType.VEHICLE,
        configName = "VehicleFlyDrift",
        description = "Abnormal movement around the vehicle",
        decay = 0.25,
        setback = 12,
        experimental = true
)
public final class VehicleFlyDrift extends Check implements PacketCheck {
    private int leavingVehicleTick;

    public VehicleFlyDrift(PlayerData player) {
        super(player);
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (WrapperPlayClientPlayerFlying.isFlying(event.getPacketType())) {
            final double accel = player.acceleration;
            final double deltaXZ = player.deltaXZ;
            final double deltaY = player.deltaY;
            final double lastDeltaY = player.lastDeltaY;
            final double lastDeltaXZ = player.lastDeltaXZ;
            final boolean shouldCheck = player.uncertaintyHandler.lastHardCollidingLerpingEntity.hasOccurredSince(3);
            final boolean isVehicle = player.inVehicle();
            final boolean serverGround = player.isClientClaimsLastOnGround();

            leavingVehicleTick = isVehicle ? 0 : leavingVehicleTick + 1;

            if (isExempt(ExemptType.TELEPORT,
                    ExemptType.RESPAWN,
                    ExemptType.ELYTRA_FLYING,
                    ExemptType.GSIT_ACTION,
                    ExemptType.INVALID_GAMEMODE,
                    ExemptType.MOVE_LAGGING,
                    ExemptType.LIQUID) || leavingVehicleTick < 5 || exempt()) {
                return;
            }

            if (player.predictedVelocity.isExplosion() || player.predictedVelocity.isKnockback()) {
                return;
            }

            if (player.isFireworkBoost()) {
                return;
            }

            final OptionalInt levitation = player.compensatedEntities.getPotionLevelForPlayer(PotionTypes.LEVITATION);
            final OptionalInt speed = player.compensatedEntities.getPotionLevelForPlayer(PotionTypes.SPEED);
            final OptionalInt jump = player.compensatedEntities.getPotionLevelForPlayer(PotionTypes.JUMP_BOOST);

            if (speed.isPresent() && speed.getAsInt() < 2) {
                return;
            }

            if (levitation.isPresent()) {
                return;
            }

            if (player.getBukkitPlayer() == null) {
                return;
            }

            if (serverGround || isVehicle) {
                return;
            }

            if (!shouldCheck) {
                return;
            }

            final PacketLocation location = player.getLocationData();
            if (deltaXZ > 0.425 && deltaXZ == lastDeltaXZ) {
                if (reportViolation("(SmoothXZ)\ndx= " + deltaXZ)) {
                    applySetbackIfOverThreshold();
                }
            }

            if (deltaXZ > 0.63 && deltaY > 0.659) {
                if (reportViolation("(ChangeXYZ)\ndy= " + deltaY + "\ndx= " + deltaXZ)) {
                    applySetbackIfOverThreshold();
                    PaperUtils.teleport(player.bukkitPlayer, location.toLocation(player.bukkitPlayer));
                }
            }
            if (deltaXZ > 0.958) {
                if (reportViolation("(ChangeXZ)\ndy= " + deltaY + "\ndx= " + deltaXZ)) {
                    applySetbackIfOverThreshold();
                    PaperUtils.teleport(player.bukkitPlayer, location.toLocation(player.bukkitPlayer));
                }
            }
            // A player jump peaks at 0.42 + 0.1 per Jump Boost level, so deltaY above 0.85 requires
            // Jump Boost VI (amplifier 5) or higher to be legitimate
            if (deltaY > 0.85 && (!jump.isPresent() || jump.getAsInt() < 5)) {
                if (reportViolation("(ChangeY)\ndy= " + deltaY)) {
                    applySetbackIfOverThreshold();
                    PaperUtils.teleport(player.bukkitPlayer, location.toLocation(player.bukkitPlayer));
                }
            }
            // Two consecutive ticks with exactly equal deltaY indicate hovering or a straight climb;
            // a real parabola always decays
            if (deltaY > 0.45 && deltaY == lastDeltaY) {
                if (reportViolation("(SmoothY)\ndy= " + deltaY)) {
                    applySetbackIfOverThreshold();
                    PaperUtils.teleport(player.bukkitPlayer, location.toLocation(player.bukkitPlayer));
                }
            }
            if (accel > 0.85 && deltaXZ > 0.15 && deltaXZ == lastDeltaXZ) {
                if (reportViolation("(SmoothXZ2)\ndx= " + deltaXZ + "\naccel= " + accel)) {
                    applySetbackIfOverThreshold();
                }
            }
            if (accel < 0.2 && deltaXZ > 0.5 && deltaY > 0.601) {
                if (reportViolation("(ChangeXYZ2)\ndx= " + deltaXZ + "\naccel= " + accel + "\ndy= " + deltaY)) {
                    applySetbackIfOverThreshold();
                }
            }
            if (accel > 6.0 && deltaXZ < 0.85 && deltaXZ != 0) {
                if (reportViolation("(ChangeXZ2)\ndx= " + deltaXZ + "\naccel= " + accel)) {
                    applySetbackIfOverThreshold();
                }
            }
            if (accel > 0.5 && accel < 1.5 && deltaXZ > 0.65 && deltaY > 0.49) {
                if (reportViolation("(ChangeXZ3)\ndx= " + deltaXZ + "\ndy= " + deltaY + "\naccel= " + accel)) {
                    applySetbackIfOverThreshold();
                    PaperUtils.teleport(player.bukkitPlayer, location.toLocation(player.bukkitPlayer));
                }
            }
        }
    }

    private boolean exempt() {
        return Collections.max(player.uncertaintyHandler.pistonX) != 0
                || Collections.max(player.uncertaintyHandler.pistonY) != 0
                || Collections.max(player.uncertaintyHandler.pistonZ) != 0
                || player.uncertaintyHandler.isStepMovement
                || player.isFlying
                || player.canFly
                || player.uncertaintyHandler.isSteppingNearShulker
                || player.uncertaintyHandler.isSteppingOnFence
                || player.compensatedEntities.getSelf().isDead
                || player.isInBed
                || player.lastInBed
                || player.uncertaintyHandler.lastFlyingStatusChange.hasOccurredSince(30);
    }
}
