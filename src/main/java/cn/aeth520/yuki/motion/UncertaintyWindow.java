package cn.aeth520.yuki.motion;

import cn.aeth520.yuki.block.collision.shape.CuboidShape;
import cn.aeth520.yuki.state.movement.MovementFrame;
import cn.aeth520.yuki.state.util.InstanceStamp;
import cn.aeth520.yuki.entity.TrackedEntity;
import cn.aeth520.yuki.entity.TrackedEntityRideable;
import cn.aeth520.yuki.entity.TrackedEntityStrider;
import cn.aeth520.yuki.math.vector.Vec3d;
import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.protocol.nms.BoundingBoxSize;
import cn.aeth520.yuki.protocol.nms.ReachGeometry;
import cn.aeth520.yuki.util.lists.EvictingQueue;

import com.github.retrooper.packetevents.protocol.attribute.Attributes;
import com.github.retrooper.packetevents.protocol.entity.type.EntityTypes;
import com.github.retrooper.packetevents.protocol.world.BlockFace;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

public final class UncertaintyWindow {
    private final PlayerSession player;

    public EvictingQueue<Double> pistonX = new EvictingQueue<>(5);
    public EvictingQueue<Double> pistonY = new EvictingQueue<>(5);
    public EvictingQueue<Double> pistonZ = new EvictingQueue<>(5);

    public boolean isStepMovement;

    public HashSet<BlockFace> slimePistonBounces;

    public double xNegativeUncertainty = 0;
    public double xPositiveUncertainty = 0;
    public double zNegativeUncertainty = 0;
    public double zPositiveUncertainty = 0;
    public double yNegativeUncertainty = 0;
    public double yPositiveUncertainty = 0;

    public double thisTickSlimeBlockUncertainty = 0;
    public double nextTickSlimeBlockUncertainty = 0;

    public boolean onGroundUncertain = false;

    public boolean lastPacketWasGroundPacket = false;

    public boolean isSteppingOnSlime = false;
    public boolean wasWasWasSteppingOnSlime = false;
    public boolean wasWasSteppingOnSlime = false;
    public boolean wasSteppingOnSlime = false;
    public boolean isSteppingOnIce = false;
    public boolean isSteppingOnHoney = false;
    public boolean isSteppingOnFarmland = false;
    public boolean isSteppingOnFence = false;
    public boolean isSteppingOnCarpet = false;
    public boolean wasSteppingOnBouncyBlock = false;
    public boolean isSteppingOnBouncyBlock = false;
    public boolean isSteppingNearBubbleColumn = false;
    public boolean isSteppingNearScaffolding = false;
    public boolean isSteppingNearShulker = false;
    public boolean isNearGlitchyBlock = false;
    public boolean isOrWasNearGlitchyBlock = false;

    public boolean claimingLeftStuckSpeed = false;

    public boolean lastMovementWasZeroPointZeroThree = false;

    public boolean lastMovementWasUnknown003VectorReset = false;

    public boolean wasZeroPointThreeVertically = false;

    public EvictingQueue<Integer> collidingEntities = new EvictingQueue<>(3);

    public EvictingQueue<Integer> riptideEntities = new EvictingQueue<>(3);

    public List<Integer> fishingRodPulls = new ArrayList<>();
    public CuboidShape fireworksBox = null;
    public CuboidShape fishingRodPullBox = null;

    public InstanceStamp lastFlyingTicks;
    public InstanceStamp lastFlyingStatusChange;
    public InstanceStamp lastUnderwaterFlyingHack;
    public InstanceStamp lastStuckSpeedMultiplier;
    public InstanceStamp lastHardCollidingLerpingEntity;
    public InstanceStamp lastThirtyMillionHardBorder;
    public InstanceStamp lastTeleportTicks;
    public InstanceStamp lastPointThree;
    public InstanceStamp stuckOnEdge;
    public InstanceStamp lastStuckNorth;
    public InstanceStamp lastStuckSouth;
    public InstanceStamp lastStuckWest;
    public InstanceStamp lastStuckEast;
    public InstanceStamp lastVehicleSwitch;
    public double lastHorizontalOffset = 0;
    public double lastVerticalOffset = 0;

    public UncertaintyWindow(PlayerSession player) {
        this.player = player;
        this.lastFlyingTicks = new InstanceStamp(player);
        this.lastFlyingStatusChange = new InstanceStamp(player);
        this.lastUnderwaterFlyingHack = new InstanceStamp(player);
        this.lastStuckSpeedMultiplier = new InstanceStamp(player);
        this.lastHardCollidingLerpingEntity = new InstanceStamp(player);
        this.lastThirtyMillionHardBorder = new InstanceStamp(player);
        this.lastTeleportTicks = new InstanceStamp(player);
        this.lastPointThree = new InstanceStamp(player);
        this.stuckOnEdge = new InstanceStamp(player);
        this.lastStuckNorth = new InstanceStamp(player);
        this.lastStuckSouth = new InstanceStamp(player);
        this.lastStuckWest = new InstanceStamp(player);
        this.lastStuckEast = new InstanceStamp(player);
        this.lastVehicleSwitch = new InstanceStamp(player);
        tick();

        this.riptideEntities.add(0);
        this.collidingEntities.add(0);
    }

    public void tick() {
        pistonX.add(0d);
        pistonY.add(0d);
        pistonZ.add(0d);
        isStepMovement = false;
        isSteppingOnCarpet = false;
        isSteppingOnFence = false;
        isSteppingOnFarmland = false;
        isSteppingNearShulker = false;
        wasSteppingOnBouncyBlock = isSteppingOnBouncyBlock;
        wasWasWasSteppingOnSlime = wasWasSteppingOnSlime;
        wasWasSteppingOnSlime = wasSteppingOnSlime;
        wasSteppingOnSlime = isSteppingOnSlime;
        isSteppingOnSlime = false;
        isSteppingOnBouncyBlock = false;
        isSteppingOnIce = false;
        isSteppingOnHoney = false;
        isSteppingNearBubbleColumn = false;
        isSteppingNearScaffolding = false;

        slimePistonBounces = new HashSet<>();
        tickFireworksBox();
    }

    public boolean wasAffectedByStuckSpeed() {
        return lastStuckSpeedMultiplier.hasOccurredSince(5);
    }

    public void tickFireworksBox() {
        fishingRodPullBox = fishingRodPulls.isEmpty() ? null : new CuboidShape();
        fireworksBox = null;

        for (int owner : fishingRodPulls) {
            TrackedEntity entity = player.clientEntities.getEntity(owner);
            if (entity == null) continue;

            CuboidShape entityBox = entity.getPossibleCollisionBoxes();
            final float scale = (float) entity.getAttributeValue(Attributes.SCALE);
            float width = BoundingBoxSize.getWidth(player, entity) * scale;
            float height = BoundingBoxSize.getHeight(player, entity) * scale;

            entityBox.maxY -= height;
            entityBox.expand(-width / 2, 0, -width / 2);

            Vec3d maxLocation = new Vec3d(entityBox.maxX, entityBox.maxY, entityBox.maxZ);
            Vec3d minLocation = new Vec3d(entityBox.minX, entityBox.minY, entityBox.minZ);

            Vec3d diff = minLocation.subtract(new Vec3d(player.lastX, player.lastY + 0.8 * 1.8, player.lastZ)).multiply(0.1);
            fishingRodPullBox.minX = Math.min(0, diff.getX());
            fishingRodPullBox.minY = Math.min(0, diff.getY());
            fishingRodPullBox.minZ = Math.min(0, diff.getZ());

            diff = maxLocation.subtract(new Vec3d(player.lastX, player.lastY + 0.8 * 1.8, player.lastZ)).multiply(0.1);
            fishingRodPullBox.maxX = Math.max(0, diff.getX());
            fishingRodPullBox.maxY = Math.max(0, diff.getY());
            fishingRodPullBox.maxZ = Math.max(0, diff.getZ());
        }

        fishingRodPulls.clear();

        int maxFireworks = player.fireworkTracker.getMaxFireworksAppliedPossible() * 2;
        if (maxFireworks <= 0 || (!player.isGliding && !player.wasGliding)) {
            return;
        }

        fireworksBox = new CuboidShape();

        Vec3d currentLook = ReachGeometry.getLook(player, player.yaw, player.pitch);
        Vec3d lastLook = ReachGeometry.getLook(player, player.lastYaw, player.lastPitch);
        double antiTickSkipping = player.isPointThree() ? 0 : 0.05;

        double minX = Math.min(-antiTickSkipping, currentLook.getX()) + Math.min(-antiTickSkipping, lastLook.getX());
        double minY = Math.min(-antiTickSkipping, currentLook.getY()) + Math.min(-antiTickSkipping, lastLook.getY());
        double minZ = Math.min(-antiTickSkipping, currentLook.getZ()) + Math.min(-antiTickSkipping, lastLook.getZ());
        double maxX = Math.max(antiTickSkipping, currentLook.getX()) + Math.max(antiTickSkipping, lastLook.getX());
        double maxY = Math.max(antiTickSkipping, currentLook.getY()) + Math.max(antiTickSkipping, lastLook.getY());
        double maxZ = Math.max(antiTickSkipping, currentLook.getZ()) + Math.max(antiTickSkipping, lastLook.getZ());

        minX *= 1.7;
        minY *= 1.7;
        minZ *= 1.7;
        maxX *= 1.7;
        maxY *= 1.7;
        maxZ *= 1.7;

        minX = Math.max(-1.7, minX);
        minY = Math.max(-1.7, minY);
        minZ = Math.max(-1.7, minZ);
        maxX = Math.min(1.7, maxX);
        maxY = Math.min(1.7, maxY);
        maxZ = Math.min(1.7, maxZ);

        fireworksBox = new CuboidShape(minX, minY, minZ, maxX, maxY, maxZ);
    }

    public double getOffsetHorizontal(MovementFrame data) {
        double threshold = player.getMovementThreshold();

        boolean newVectorPointThree = player.couldSkipTick && data.isKnockback();
        boolean explicit003 = data.isZeroPointZeroThree() || lastMovementWasZeroPointZeroThree;
        boolean either003 = newVectorPointThree || explicit003;

        double pointThree = newVectorPointThree || lastMovementWasUnknown003VectorReset ? threshold : 0;

        if (explicit003) {
            pointThree = 0.91 * 0.6 * (threshold * 2) + threshold;
        }

        if (either003 && (influencedByBouncyBlock() || isSteppingOnHoney))
            pointThree = 0.91 * 0.8 * (threshold * 2) + threshold;

        if (either003 && isSteppingOnIce)
            pointThree = 0.91 * 0.989 * (threshold * 2) + threshold;

        if (pointThree > threshold)
            pointThree *= 0.91 * 0.989;

        if (either003 && (player.lastOnGround || player.isFlying))
            pointThree = 0.91 * (threshold * 2) + threshold;

        if (either003 && (player.isGliding || player.wasGliding)) {
            pointThree = (0.99 * (threshold * 2)) + threshold;
        }

        if (player.uncertaintyWindow.claimingLeftStuckSpeed)
            pointThree = 0.15;

        return pointThree;
    }

    public boolean influencedByBouncyBlock() {
        return isSteppingOnBouncyBlock || wasSteppingOnBouncyBlock;
    }

    public double getVerticalOffset(MovementFrame data) {
        if (player.uncertaintyWindow.claimingLeftStuckSpeed)
            return 0.06;

        if (player.uncertaintyWindow.wasSteppingOnBouncyBlock && (player.wasTouchingWater || player.wasTouchingLava))
            return 0.06;

        if ((lastFlyingTicks.hasOccurredSince(5)) && Math.abs(data.vector.getY()) < (4.5 * player.flySpeed - 0.25))
            return 0.06;

        double pointThree = player.getMovementThreshold();

        if (data.isTrident())
            return pointThree * 2;

        if (player.couldSkipTick && (data.isKnockback() || player.isClimbing) && !data.isZeroPointZeroThree())
            return pointThree;

        if (player.pointThreeEstimator.controlsVerticalMovement()) {
            if (data.isZeroPointZeroThree() || lastMovementWasZeroPointZeroThree)
                return pointThree * 2;
        }

        if (wasZeroPointThreeVertically || player.uncertaintyWindow.onGroundUncertain || player.uncertaintyWindow.lastPacketWasGroundPacket)
            return pointThree;

        return 0;
    }

    public double reduceOffset(double offset) {

        if (player.uncertaintyWindow.lastHardCollidingLerpingEntity.hasOccurredSince(3)) {
            offset -= 0.85;
        }

        if (player.uncertaintyWindow.isOrWasNearGlitchyBlock) {
            offset -= 0.25;
        }

        if (player.uncertaintyWindow.wasAffectedByStuckSpeed() && (!player.isPointThree() || player.inVehicle())) {
            offset -= 0.01;
        }

        if (player.uncertaintyWindow.influencedByBouncyBlock() && (!player.isPointThree() || player.inVehicle())) {
            offset -= 0.03;
        }

        if ((player.uncertaintyWindow.wasWasSteppingOnSlime
                || player.uncertaintyWindow.wasWasWasSteppingOnSlime)
                && player.isLastOnGround()
                && !player.isOnGround()
                && !player.isServerOnGround()
        ) {
            player.getPredictedVelocity().vector.setY(0);
            player.getPredictedVelocity().vector.setX(player.getPredictedVelocity().vector.getX() - 0.0045);
            offset -= 0.09;
        }

        if (player.clientEntities.self.getRiding() instanceof TrackedEntityRideable vehicle) {
            if (vehicle.currentBoostTime < vehicle.boostTimeMax + 20)
                offset -= 0.01;
        }

        if (player.sinceChangeGamemodeTick < 8) {
            offset -= 1.35;
            player.getPredictedVelocity().vector.setX(0);
            player.getPredictedVelocity().vector.setZ(0);
        }

        if (System.currentTimeMillis() - player.cancelledBlockTicks < 8L & player.isMoving() && player.clientClaimsLastOnGround) {
            offset -= 0.65;
            player.getPredictedVelocity().vector.setX(0);
            player.getPredictedVelocity().vector.setZ(0);
        }

        return Math.max(0, offset);
    }

    public void checkForHardCollision() {
        if (hasHardCollision()) player.uncertaintyWindow.lastHardCollidingLerpingEntity.reset();
    }

    private boolean hasHardCollision() {

        CuboidShape expandedBB = player.boundingBox.copy().expand(1);
        return isSteppingNearShulker || regularHardCollision(expandedBB) || striderCollision(expandedBB) || boatCollision(expandedBB);
    }

    private boolean regularHardCollision(CuboidShape expandedBB) {
        final TrackedEntity riding = player.clientEntities.self.getRiding();
        for (TrackedEntity entity : player.clientEntities.entityMap.values()) {
            if ((entity.isBoat || entity.type == EntityTypes.SHULKER || entity.isHappyGhast) && entity != riding
                    && entity.getPossibleCollisionBoxes().isIntersected(expandedBB)) {
                return true;
            }
        }

        return false;
    }

    private boolean striderCollision(CuboidShape expandedBB) {
        if (player.clientEntities.self.getRiding() instanceof TrackedEntityStrider) {
            for (TrackedEntity entity : player.clientEntities.entityMap.values()) {
                if (entity.type == EntityTypes.STRIDER && entity != player.clientEntities.self.getRiding()
                        && !entity.hasPassenger(entity) && entity.getPossibleCollisionBoxes().isIntersected(expandedBB)) {
                    return true;
                }
            }
        }

        return false;
    }

    private boolean boatCollision(CuboidShape expandedBB) {
        final TrackedEntity riding = player.clientEntities.self.getRiding();
        if (riding == null || !riding.isBoat) return false;

        for (TrackedEntity entity : player.clientEntities.entityMap.values()) {
            if (entity != riding && entity.isPushable() && !riding.hasPassenger(entity)
                    && entity.getPossibleCollisionBoxes().isIntersected(expandedBB)) {
                return true;
            }
        }
        return false;
    }
}
