package cn.aeth520.yuki.motion.engine;

import cn.aeth520.yuki.block.collision.shape.CuboidShape;
import cn.aeth520.yuki.state.movement.MovementFrame;
import cn.aeth520.yuki.state.player.InputSnapshot;
import cn.aeth520.yuki.state.util.Pair;
import cn.aeth520.yuki.math.VectorBounds;
import cn.aeth520.yuki.math.vector.Vec3d;
import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.motion.SneakingEstimator;
import cn.aeth520.yuki.motion.tick.MovementTickerPlayer;
import cn.aeth520.yuki.motion.engine.input.InputTransforms;
import cn.aeth520.yuki.protocol.nms.Collisions;
import cn.aeth520.yuki.protocol.nms.GetBoundingBox;
import cn.aeth520.yuki.protocol.nms.JumpPower;
import cn.aeth520.yuki.protocol.nms.Riptide;
import cn.aeth520.yuki.protocol.nms.vec.Vec2;

import com.github.retrooper.packetevents.protocol.attribute.Attributes;
import com.github.retrooper.packetevents.protocol.player.ClientVersion;

import java.util.*;

public class PredictionEngine {
    public static Vec3d clampMovementToHardBorder(Vec3d outputVel) {
        return outputVel;
    }

    public static Vec3d transformInputsToVector(PlayerSession player, Vec3d theoreticalInput) {
        return InputTransforms.create(player).transform(player, theoreticalInput);
    }

    public static Vec2 modifyInput(PlayerSession player, Vec2 moveVector) {
        return InputTransforms.create(player).modifyInput(player, moveVector);
    }

    public void guessBestMovement(float speed, PlayerSession player) {
        Set<MovementFrame> init = fetchPossibleStartTickVectors(player);

        if (player.uncertaintyWindow.influencedByBouncyBlock()) {
            for (MovementFrame data : init) {
                Vec3d toZeroVec = new PredictionEngine().handleStartingVelocityUncertainty(player, data, new Vec3d(0, -1000000000, 0));

                player.uncertaintyWindow.nextTickSlimeBlockUncertainty = Math.max(Math.abs(toZeroVec.getY()), player.uncertaintyWindow.nextTickSlimeBlockUncertainty);
            }
        }

        player.updateVelocityMovementSkipping();
        player.couldSkipTick = player.couldSkipTick || player.pointThreeEstimator.determineCanSkipTick(speed, init);

        List<MovementFrame> possibleVelocities = applyInputsToVelocityPossibilities(player, init, speed);

        if (player.couldSkipTick) {
            addZeroPointThreeToPossibilities(speed, player, possibleVelocities);
        }

        doPredictions(player, possibleVelocities, speed);

        player.preMoveY = player.clientVelocity.getY();
        // 撞头时客户端会先把起跳速度压到 0，但慢速下落仍应按起跳前的 Y 判断
        if (player.pointThreeEstimator.isHeadHitter() && player.actualMovement.getY() == 0) {
            player.preMoveY = player.predictedVelocity.preUncertainty.vector.getY();
        }

        new MovementTickerPlayer(player).move(player.clientVelocity.clone(), player.predictedVelocity.vector);
        endOfTick(player, player.gravity);
    }

    private void doPredictions(PlayerSession player, List<MovementFrame> possibleVelocities, float speed) {
        possibleVelocities.sort((a, b) -> sortVectorData(a, b, player));

        player.checkIndex.getPostPredictionCheck(SneakingEstimator.class).storePossibleVelocities(possibleVelocities, speed);

        double bestInput = Double.MAX_VALUE;

        MovementFrame bestCollisionVel = null;
        Vec3d beforeCollisionMovement = null;
        Vec3d originalClientVel = player.clientVelocity.clone();

        CuboidShape originalBB = player.boundingBox;

        CuboidShape pointThreeThanksMojang = player.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_13)
                ? GetBoundingBox.getBoundingBoxFromPosAndSize(player, player.lastX, player.lastY, player.lastZ, 0.6f, 0.6f)
                : originalBB;

        player.skippedTickInActualMovement = false;

        for (MovementFrame clientVelAfterInput : possibleVelocities) {
            Vec3d primaryPushMovement = handleStartingVelocityUncertainty(player, clientVelAfterInput, player.actualMovement);

            Vec3d bestTheoreticalCollisionResult = VectorBounds.cutBoxToVector(player.actualMovement, new CuboidShape(0, Math.min(0, primaryPushMovement.getY()), 0, primaryPushMovement.getX(), Math.max(0.6, primaryPushMovement.getY()), primaryPushMovement.getZ()).sort());

            if (bestTheoreticalCollisionResult.distanceSquared(player.actualMovement) > bestInput && !clientVelAfterInput.isKnockback() && !clientVelAfterInput.isExplosion()) {
                continue;
            }

            if (clientVelAfterInput.isZeroPointZeroThree()) {
                player.boundingBox = pointThreeThanksMojang;
            } else {
                player.boundingBox = originalBB;
            }

            Pair<Vec3d, Vec3d> output = doSeekingWallCollisions(player, primaryPushMovement, originalClientVel, clientVelAfterInput);
            primaryPushMovement = output.first();
            Vec3d outputVel = clampMovementToHardBorder(output.second());

            double resultAccuracy = outputVel.distanceSquared(player.actualMovement);

            if (clientVelAfterInput.isZeroPointZeroThree() && resultAccuracy < 0.001 * 0.001) {
                player.skippedTickInActualMovement = true;
            }

            if (clientVelAfterInput.isKnockback()) {
                // reduceOffset takes a linear quantity, so the squared distance must be rooted first.
                // Subtracting on the squared distance would zero out every offset below ~0.1-0.17
                // linear, which makes knockback cheats immune while the uncertainty source is near.
                player.checkIndex.getKnockback().handlePredictionAnalysis(player.uncertaintyWindow.reduceOffset(Math.sqrt(resultAccuracy)));
            }

            if (clientVelAfterInput.isExplosion()) {
                player.checkIndex.getExplosion().handlePredictionAnalysis(player.uncertaintyWindow.reduceOffset(Math.sqrt(resultAccuracy)));
            }

            if ((clientVelAfterInput.isKnockback() || clientVelAfterInput.isExplosion()) && !clientVelAfterInput.isZeroPointZeroThree()) {
                boolean wasVelocityPointThree = player.pointThreeEstimator.determineCanSkipTick(speed, new HashSet<>(Collections.singletonList(clientVelAfterInput)));

                if (clientVelAfterInput.isKnockback()) {
                    player.checkIndex.getKnockback().setPointThree(wasVelocityPointThree);
                }
                if (clientVelAfterInput.isExplosion()) {
                    player.checkIndex.getExplosion().setPointThree(wasVelocityPointThree);
                }
            }

            if (player.packetState.isSlowedByUsingItem() && !clientVelAfterInput.isFlipItem()) {
                player.checkIndex.getNoSlow().handlePredictionAnalysis(player.uncertaintyWindow.reduceOffset(Math.sqrt(resultAccuracy)));
            }

            if (player.checkIndex.getKnockback().shouldIgnoreForPrediction(clientVelAfterInput) ||
                    player.checkIndex.getExplosion().shouldIgnoreForPrediction(clientVelAfterInput)) {
                continue;
            }

            if (resultAccuracy < bestInput) {
                bestCollisionVel = clientVelAfterInput.returnNewModified(outputVel, MovementFrame.FrameKind.BestVelPicked);
                bestCollisionVel.preUncertainty = clientVelAfterInput;
                beforeCollisionMovement = primaryPushMovement;

                if (player.wouldCollisionResultFlagGroundSpoof(primaryPushMovement.getY(), bestCollisionVel.vector.getY()))
                    resultAccuracy += 0.0001 * 0.0001;

                bestInput = resultAccuracy;
            }

            if (bestInput < 1e-5 * 1e-5 && !player.checkIndex.getKnockback().wouldFlag() && !player.checkIndex.getExplosion().wouldFlag()) {
                break;
            }
        }

        assert beforeCollisionMovement != null;

        player.clientVelocity = beforeCollisionMovement.clone();
        player.predictedVelocity = bestCollisionVel;
        player.boundingBox = originalBB;

        if (player.predictedVelocity.isZeroPointZeroThree()) {
            player.skippedTickInActualMovement = true;
        }
    }

    private Pair<Vec3d, Vec3d> doSeekingWallCollisions(PlayerSession player, Vec3d primaryPushMovement, Vec3d originalClientVel, MovementFrame clientVelAfterInput) {
        boolean vehicleKB = player.inVehicle() && clientVelAfterInput.isKnockback() && clientVelAfterInput.vector.getY() == 0;

        double xAdditional = Math.signum(primaryPushMovement.getX()) * CuboidShape.COLLISION_EPSILON;

        double yAdditional = vehicleKB ? 0 : (primaryPushMovement.getY() > 0 ? 1 : -1) * CuboidShape.COLLISION_EPSILON;
        double zAdditional = Math.signum(primaryPushMovement.getZ()) * CuboidShape.COLLISION_EPSILON;

        double testX = primaryPushMovement.getX() + xAdditional;
        double testY = primaryPushMovement.getY() + yAdditional;
        double testZ = primaryPushMovement.getZ() + zAdditional;
        primaryPushMovement = new Vec3d(testX, testY, testZ);

        Vec3d outputVel = Collisions.collide(player, primaryPushMovement.getX(), primaryPushMovement.getY(), primaryPushMovement.getZ(), originalClientVel.getY(), clientVelAfterInput);

        if (testX == outputVel.getX()) {
            primaryPushMovement.setX(primaryPushMovement.getX() - xAdditional);
            outputVel.setX(outputVel.getX() - xAdditional);
        }

        if (testY == outputVel.getY()) {
            primaryPushMovement.setY(primaryPushMovement.getY() - yAdditional);
            outputVel.setY(outputVel.getY() - yAdditional);
        }

        if (testZ == outputVel.getZ()) {
            primaryPushMovement.setZ(primaryPushMovement.getZ() - zAdditional);
            outputVel.setZ(outputVel.getZ() - zAdditional);
        }

        return new Pair<>(primaryPushMovement, outputVel);
    }

    private void addZeroPointThreeToPossibilities(float speed, PlayerSession player, List<MovementFrame> possibleVelocities) {
        Set<MovementFrame> pointThreePossibilities = new HashSet<>();

        Vec3d pointThreeVector = new Vec3d();

        if (!player.pointThreeEstimator.controlsVerticalMovement()) {
            pointThreeVector.setY(player.clientVelocity.getY());
        } else {
            pointThreePossibilities.add(new MovementFrame(new Vec3d(0, player.clientVelocity.getY(), 0), MovementFrame.FrameKind.ZeroPointZeroThree));
        }

        pointThreePossibilities.add(new MovementFrame(pointThreeVector, MovementFrame.FrameKind.ZeroPointZeroThree));

        if (player.pointThreeEstimator.isNearFluid && !Collisions.isEmpty(player, player.boundingBox.copy().expand(0.4, 0, 0.4)) && !player.onGround) {
            pointThreePossibilities.add(new MovementFrame(new Vec3d(0, 0.3, 0), MovementFrame.FrameKind.ZeroPointZeroThree));
        }

        if (player.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_13) && player.isSwimming) {
            pointThreePossibilities = PredictionEngineWater.transformSwimmingVectors(player, pointThreePossibilities);
        }

        if (player.pointThreeEstimator.isNearClimbable() && (player.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_14) || !Collisions.isEmpty(player, player.boundingBox.copy().expand(
                player.clientVelocity.getX(), 0, player.clientVelocity.getZ()).expand(0.5, -CuboidShape.COLLISION_EPSILON, 0.5)))) {

            Vec3d hackyClimbVector = new Vec3d(0, 0.2, 0);
            PredictionEngineNormal.staticVectorEndOfTick(player, hackyClimbVector, player.clientVelocity.getY());

            pointThreePossibilities.add(new MovementFrame(hackyClimbVector, MovementFrame.FrameKind.ZeroPointZeroThree));
        }

        addJumpsToPossibilities(player, pointThreePossibilities);
        addExplosionToPossibilities(player, pointThreePossibilities);

        if (player.packetState.tryingToRiptide) {
            Vec3d riptideAddition = Riptide.getRiptideVelocity(player);
            pointThreePossibilities.add(new MovementFrame(player.clientVelocity.clone().add(riptideAddition), new MovementFrame(new Vec3d(), MovementFrame.FrameKind.ZeroPointZeroThree), MovementFrame.FrameKind.Trident));
        }

        possibleVelocities.addAll(applyInputsToVelocityPossibilities(player, pointThreePossibilities, speed));
    }

    public List<MovementFrame> applyInputsToVelocityPossibilities(PlayerSession player, Set<MovementFrame> possibleVectors, float speed) {
        List<MovementFrame> returnVectors = new ArrayList<>();
        loopVectors(player, possibleVectors, speed, returnVectors);
        return returnVectors;
    }

    public void addFluidPushingToStartingVectors(PlayerSession player, Set<MovementFrame> data) {
        for (MovementFrame movementFrame : data) {
            if (movementFrame.isKnockback() && player.baseTickAddition.lengthSquared() != 0) {
                movementFrame.vector = movementFrame.vector.add(player.baseTickAddition);
            }

            if (movementFrame.isKnockback() && player.baseTickWaterPushing.lengthSquared() != 0) {
                if (player.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_13)) {
                    Vec3d waterPush = player.baseTickWaterPushing.clone();
                    if (Math.abs(movementFrame.vector.getX()) < 0.003 && Math.abs(movementFrame.vector.getZ()) < 0.003 && player.baseTickWaterPushing.length() < 0.0045000000000000005D) {
                        waterPush = waterPush.normalize().multiply(0.0045000000000000005);
                    }

                    movementFrame.vector = movementFrame.vector.add(waterPush);
                } else {
                    movementFrame.vector = movementFrame.vector.add(player.baseTickWaterPushing);
                }
            }
        }
    }

    public Set<MovementFrame> fetchPossibleStartTickVectors(PlayerSession player) {
        Set<MovementFrame> velocities = player.getPossibleVelocities();

        addExplosionToPossibilities(player, velocities);

        if (player.packetState.tryingToRiptide) {
            Vec3d riptideAddition = Riptide.getRiptideVelocity(player);
            velocities.add(new MovementFrame(player.clientVelocity.clone().add(riptideAddition), MovementFrame.FrameKind.Trident));
        }

        addFluidPushingToStartingVectors(player, velocities);

        addAttackSlowToPossibilities(player, velocities);

        addNonEffectiveAI(player, velocities);

        applyMovementThreshold(player, velocities);

        addJumpsToPossibilities(player, velocities);

        return velocities;
    }

    private void addNonEffectiveAI(PlayerSession player, Set<MovementFrame> data) {
        if (!player.inVehicle() || player.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_21_5)) return;

        for (MovementFrame movementFrame : data) {
            movementFrame.vector = movementFrame.vector.clone().multiply(0.98);
        }
    }

    private void addAttackSlowToPossibilities(PlayerSession player, Set<MovementFrame> velocities) {
        for (int x = 1; x <= Math.min(player.maxAttackSlow, 5); x++) {
            for (MovementFrame data : new HashSet<>(velocities)) {
                if (player.minAttackSlow > 0) {
                    data.vector.setX(data.vector.getX() * 0.6);
                    data.vector.setZ(data.vector.getZ() * 0.6);
                    data.addVectorType(MovementFrame.FrameKind.AttackSlow);
                } else {
                    velocities.add(data.returnNewModified(data.vector.clone().multiply(new Vec3d(0.6, 1, 0.6)), MovementFrame.FrameKind.AttackSlow));
                }
            }

            if (player.minAttackSlow > 0) {
                player.minAttackSlow--;
            }
        }
    }

    public void addJumpsToPossibilities(PlayerSession player, Set<MovementFrame> existingVelocities) {
    }

    public void applyMovementThreshold(PlayerSession player, Set<MovementFrame> velocities) {
        double minimumMovement = 0.003D;
        if (player.getClientVersion().isOlderThanOrEquals(ClientVersion.V_1_8)) {
            minimumMovement = 0.005D;
        }

        for (MovementFrame vector : velocities) {
            if (player.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_21_5) && !player.inVehicle()) {
                if (Collisions.getHorizontalDistanceSqr(vector.vector) < 9.0E-6) {
                    vector.vector.setX(0D);
                    vector.vector.setZ(0D);
                }
            } else {
                if (Math.abs(vector.vector.getX()) < minimumMovement) {
                    vector.vector.setX(0D);
                }

                if (Math.abs(vector.vector.getZ()) < minimumMovement) {
                    vector.vector.setZ(0D);
                }
            }

            if (Math.abs(vector.vector.getY()) < minimumMovement) {
                vector.vector.setY(0D);
            }
        }
    }

    public void addExplosionToPossibilities(PlayerSession player, Set<MovementFrame> existingVelocities) {
        for (MovementFrame vector : new HashSet<>(existingVelocities)) {
            if (player.likelyExplosions != null) {
                existingVelocities.add(new MovementFrame(vector.vector.clone().add(player.likelyExplosions.vector), vector, MovementFrame.FrameKind.Explosion));
            }

            if (player.firstBreadExplosion != null) {
                existingVelocities.add(new MovementFrame(vector.vector.clone().add(player.firstBreadExplosion.vector), vector, MovementFrame.FrameKind.Explosion)
                        .returnNewModified(vector.vector.clone().add(player.firstBreadExplosion.vector), MovementFrame.FrameKind.FirstBreadExplosion));
            }
        }
    }

    public int sortVectorData(MovementFrame a, MovementFrame b, PlayerSession player) {
        int aScore = 0;
        int bScore = 0;

        if (a.isExplosion())
            aScore -= 5;

        if (a.isKnockback())
            aScore -= 5;

        if (b.isExplosion())
            bScore -= 5;

        if (b.isKnockback())
            bScore -= 5;

        if (a.isFirstBreadExplosion())
            aScore += 1;

        if (b.isFirstBreadExplosion())
            bScore += 1;

        if (a.isFirstBreadKb())
            aScore += 1;

        if (b.isFirstBreadKb())
            bScore += 1;

        if (a.isFlipItem())
            aScore += 3;

        if (b.isFlipItem())
            bScore += 3;

        if (a.isZeroPointZeroThree())
            aScore -= 1;

        if (b.isZeroPointZeroThree())
            bScore -= 1;

        if ((player.inVehicle() ? player.clientControlledVerticalCollision : player.onGround) && a.vector.getY() >= 0)
            aScore += 2;

        if ((player.inVehicle() ? player.clientControlledVerticalCollision : player.onGround) && b.vector.getY() >= 0)
            bScore += 2;

        if (aScore != bScore)
            return Integer.compare(aScore, bScore);

        return Double.compare(a.vector.distanceSquared(player.actualMovement), b.vector.distanceSquared(player.actualMovement));
    }

    /**
     * Entity deviation widening factor used in performance mode.
     *
     * <p>When the entity count exceeds the threshold, the deviation compensation for unmodelled
     * entities is widened by this factor. With performance mode off, or the entity count below the
     * threshold, the factor stays at 1.0, which keeps the behaviour identical to the default.</p>
     */
    private static double entityUncertaintyFactor(PlayerSession player) {
        final cn.aeth520.yuki.runtime.PluginSettings pluginSettings =
                cn.aeth520.yuki.PluginLoader.INSTANCE.getPluginSettings();
        if (pluginSettings == null || !pluginSettings.isPerformanceMode()) {
            return 1.0;
        }
        final int maxEntities = pluginSettings.getPerformanceMaxEntities();
        if (maxEntities <= 0) {
            return 1.0;
        }
        final int visibleEntities = player.clientEntities.entityMap.size();
        if (visibleEntities <= maxEntities) {
            return 1.0;
        }
        return Math.max(1.0, pluginSettings.getPerformanceTolerance());
    }

    public Vec3d handleStartingVelocityUncertainty(PlayerSession player, MovementFrame vector, Vec3d targetVec) {
        double avgColliding = Collections.max(player.uncertaintyWindow.collidingEntities);

        double additionHorizontal = player.uncertaintyWindow.getOffsetHorizontal(vector);
        double additionVertical = player.uncertaintyWindow.getVerticalOffset(vector);

        double pistonX = Collections.max(player.uncertaintyWindow.pistonX);
        double pistonY = Collections.max(player.uncertaintyWindow.pistonY);
        double pistonZ = Collections.max(player.uncertaintyWindow.pistonZ);

        additionHorizontal += player.uncertaintyWindow.lastHorizontalOffset;
        additionVertical += player.uncertaintyWindow.lastVerticalOffset;

        MovementFrame originalVec = vector;
        while (originalVec.lastVector != null) {
            originalVec = originalVec.lastVector;
        }

        double bonusY = 0;
        if (player.uncertaintyWindow.lastFlyingStatusChange.hasOccurredSince(4)) {
            additionHorizontal += 0.3;
            bonusY += 0.3;
        }

        if (player.uncertaintyWindow.lastUnderwaterFlyingHack.hasOccurredSince(9)) {
            bonusY += 0.2;
        }

        if (player.uncertaintyWindow.lastHardCollidingLerpingEntity.hasOccurredSince(2)) {
            additionHorizontal += 0.1;
            bonusY += 0.1;
        }

        if (pistonX != 0 || pistonY != 0 || pistonZ != 0) {
            additionHorizontal += 0.1;
            bonusY += 0.1;
        }

        double horizontalFluid = player.pointThreeEstimator.getHorizontalFluidPushingUncertainty(vector);
        additionHorizontal += horizontalFluid;

        final double entityFactor = entityUncertaintyFactor(player);
        Vec3d uncertainty = new Vec3d(avgColliding * 0.08 * entityFactor, additionVertical, avgColliding * 0.08 * entityFactor);

        Vec3d min = new Vec3d(player.uncertaintyWindow.xNegativeUncertainty - additionHorizontal, -bonusY + player.uncertaintyWindow.yNegativeUncertainty, player.uncertaintyWindow.zNegativeUncertainty - additionHorizontal);
        Vec3d max = new Vec3d(player.uncertaintyWindow.xPositiveUncertainty + additionHorizontal, bonusY + player.uncertaintyWindow.yPositiveUncertainty, player.uncertaintyWindow.zPositiveUncertainty + additionHorizontal);

        Vec3d minVector = vector.vector.clone().add(min.subtract(uncertainty));
        Vec3d maxVector = vector.vector.clone().add(max.add(uncertainty));

        if (player.uncertaintyWindow.onGroundUncertain && vector.vector.getY() < 0) {
            maxVector.setY(0);
        }

        double gravityOffset = player.pointThreeEstimator.getAdditionalVerticalUncertainty(vector);
        if (gravityOffset > 0) {
            maxVector.setY(maxVector.getY() + gravityOffset);
        } else {
            minVector.setY(minVector.getY() + gravityOffset);
        }

        double verticalFluid = player.pointThreeEstimator.getVerticalFluidPushingUncertainty(vector);
        minVector.setY(minVector.getY() - verticalFluid);

        double bubbleFluid = player.pointThreeEstimator.getVerticalBubbleUncertainty(vector);
        maxVector.setY(maxVector.getY() + bubbleFluid);
        minVector.setY(minVector.getY() - bubbleFluid);

        if (!player.pointThreeEstimator.canPredictNextVerticalMovement()) {
            minVector.setY(minVector.getY() - player.clientEntities.self.getAttributeValue(Attributes.GRAVITY));
        }

        if (player.actualMovement.getY() >= 0 && player.uncertaintyWindow.influencedByBouncyBlock()) {
            if (player.uncertaintyWindow.thisTickSlimeBlockUncertainty != 0 && !vector.isJump()) {
                if (player.uncertaintyWindow.thisTickSlimeBlockUncertainty > maxVector.getY()) {
                    maxVector.setY(player.uncertaintyWindow.thisTickSlimeBlockUncertainty);
                }
                if (minVector.getY() > 0) minVector.setY(0);
            }
        }

        if (vector.isZeroPointZeroThree() && vector.isSwimHop()) {
            minVector.setY(minVector.getY() - 0.06);
        }

        CuboidShape box = new CuboidShape(minVector, maxVector);
        box.sort();

        double levitation = player.pointThreeEstimator.positiveLevitation(maxVector.getY());
        box.combineToMinimum(box.minX, levitation, box.minZ);
        levitation = player.pointThreeEstimator.positiveLevitation(minVector.getY());
        box.combineToMinimum(box.minX, levitation, box.minZ);
        levitation = player.pointThreeEstimator.negativeLevitation(maxVector.getY());
        box.combineToMinimum(box.minX, levitation, box.minZ);
        levitation = player.pointThreeEstimator.negativeLevitation(minVector.getY());
        box.combineToMinimum(box.minX, levitation, box.minZ);

        SneakingEstimator sneaking = player.checkIndex.getPostPredictionCheck(SneakingEstimator.class);
        box.minX += sneaking.getSneakingPotentialHiddenVelocity().minX;
        box.minZ += sneaking.getSneakingPotentialHiddenVelocity().minZ;
        box.maxX += sneaking.getSneakingPotentialHiddenVelocity().maxX;
        box.maxZ += sneaking.getSneakingPotentialHiddenVelocity().maxZ;

        if (player.uncertaintyWindow.fireworksBox != null) {
            double minXdiff = Math.min(0, player.uncertaintyWindow.fireworksBox.minX - originalVec.vector.getX());
            double minYdiff = Math.min(0, player.uncertaintyWindow.fireworksBox.minY - originalVec.vector.getY());
            double minZdiff = Math.min(0, player.uncertaintyWindow.fireworksBox.minZ - originalVec.vector.getZ());
            double maxXdiff = Math.max(0, player.uncertaintyWindow.fireworksBox.maxX - originalVec.vector.getX());
            double maxYdiff = Math.max(0, player.uncertaintyWindow.fireworksBox.maxY - originalVec.vector.getY());
            double maxZdiff = Math.max(0, player.uncertaintyWindow.fireworksBox.maxZ - originalVec.vector.getZ());

            box.expandMin(minXdiff, minYdiff, minZdiff);
            box.expandMax(maxXdiff, maxYdiff, maxZdiff);
        }

        CuboidShape rod = player.uncertaintyWindow.fishingRodPullBox;
        if (rod != null) {
            box.expandMin(rod.minX, rod.minY, rod.minZ);
            box.expandMax(rod.maxX, rod.maxY, rod.maxZ);
        }

        if (player.uncertaintyWindow.stuckOnEdge.hasOccurredSince(0) || player.uncertaintyWindow.isSteppingOnSlime) {
            box.expandToAbsoluteCoordinates(0, box.maxY, 0);
        }

        if (player.uncertaintyWindow.lastVehicleSwitch.hasOccurredSince(0) || player.uncertaintyWindow.lastHardCollidingLerpingEntity.hasOccurredSince(3) || (player.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_13) && vector.vector.getY() > 0 && vector.isZeroPointZeroThree() && !Collisions.isEmpty(player, GetBoundingBox.getBoundingBoxFromPosAndSize(player, player.lastX, vector.vector.getY() + player.lastY + 0.6, player.lastZ, 0.6f, 1.26f)))) {
            box.expandToAbsoluteCoordinates(0, 0, 0);
        }

        if (player.uncertaintyWindow.lastVehicleSwitch.hasOccurredSince(1)) {
            double trueFriction = player.lastOnGround ? player.friction * 0.91 : 0.91;
            if (player.wasTouchingLava) trueFriction = 0.5;
            if (player.wasTouchingWater) trueFriction = 0.96;

            double maxY = Math.max(box.maxY, box.maxY + ((box.maxY - player.gravity) * 0.91));
            double minY = Math.min(box.minY, box.minY + ((box.minY - player.gravity) * 0.91));
            double minX = Math.min(box.minX, box.minX + (-player.speed * trueFriction));
            double minZ = Math.min(box.minZ, box.minZ + (-player.speed * trueFriction));
            double maxX = Math.max(box.maxX, box.maxX + (player.speed * trueFriction));
            double maxZ = Math.max(box.maxZ, box.maxZ + (player.speed * trueFriction));

            box = new CuboidShape(minX, minY, minZ, maxX, maxY, maxZ);
            box.expand(0.05, 0, 0.05);
        }

        if (player.uncertaintyWindow.lastVehicleSwitch.hasOccurredSince(10)) {
            box.expand(0.001);
        }

        minVector = box.min();
        maxVector = box.max();

        if (pistonX != 0) {
            minVector.setX(Math.min(minVector.getX() - pistonX, pistonX));
            maxVector.setX(Math.max(maxVector.getX() + pistonX, pistonX));
        }
        if (pistonY != 0) {
            minVector.setY(Math.min(minVector.getY() - pistonY, pistonY));
            maxVector.setY(Math.max(maxVector.getY() + pistonY, pistonY));
        }
        if (pistonZ != 0) {
            minVector.setZ(Math.min(minVector.getZ() - pistonZ, pistonZ));
            maxVector.setZ(Math.max(maxVector.getZ() + pistonZ, pistonZ));
        }
        return VectorBounds.cutBoxToVector(targetVec, minVector, maxVector);
    }

    public void endOfTick(PlayerSession player, double d) {
        player.canSwimHop = canSwimHop(player);
        player.lastWasClimbing = 0;
    }

    protected void loopVectors(PlayerSession player, Set<MovementFrame> possibleVectors, float speed, List<MovementFrame> returnVectors) {

        int forwardMin = player.isSprinting && !player.isSwimming ? 1 : -1;
        int forwardMax = 1;
        int strafeMin = -1;
        int strafeMax = 1;

        if (player.supportsEndTickPreVia()) {
            forwardMin = forwardMax = strafeMin = strafeMax = 0;

            final InputSnapshot inputSnapshot = player.packetState.inputSnapshot;
            if (inputSnapshot.forward() || player.isSprinting && !player.isSwimming) {
                forwardMax++;
                forwardMin++;
            }

            if (inputSnapshot.backward() && (!player.isSprinting || player.isSwimming)) {
                forwardMax--;
                forwardMin--;
            }

            if (inputSnapshot.left()) {
                strafeMax++;
                strafeMin++;
            }

            if (inputSnapshot.right()) {
                strafeMax--;
                strafeMin--;
            }
        }

        for (int loopSlowed = 0; loopSlowed <= 1; loopSlowed++) {

            for (int loopUsingItem = 0; loopUsingItem <= 1; loopUsingItem++) {
                for (MovementFrame possibleLastTickOutput : possibleVectors) {
                    if (loopSlowed == 1 && !possibleLastTickOutput.isZeroPointZeroThree() && player.isForceSlowMovement())
                        continue;
                    for (int strafe = strafeMin; strafe <= strafeMax; strafe++) {
                        for (int forward = forwardMin; forward <= forwardMax; forward++) {
                            for (int applyStuckSpeed = 1; applyStuckSpeed >= 0; applyStuckSpeed--) {
                                if (applyStuckSpeed == 0 && player.isForceStuckSpeed()) break;

                                Vec3d input = transformInputsToVector(player, new Vec3d(strafe, 0, forward));
                                MovementFrame result = new MovementFrame.MoveVectorData(possibleLastTickOutput.vector.clone()
                                        .add(getMovementResultFromInput(player, input, speed, player.yaw)),
                                        possibleLastTickOutput, MovementFrame.FrameKind.InputResult, forward, strafe);
                                result.input = input;
                                if (applyStuckSpeed != 0) {
                                    result = result.returnNewModified(result.vector.clone().multiply(player.stuckSpeedMultiplier), MovementFrame.FrameKind.StuckMultiplier);
                                }
                                result = result.returnNewModified(handleOnClimbable(result.vector.clone(), player), MovementFrame.FrameKind.Climbable);

                                if (loopUsingItem == 1)
                                    result = result.returnNewModified(MovementFrame.FrameKind.Flip_Use_Item);
                                returnVectors.add(result);
                            }
                        }
                    }
                }

                player.packetState.setSlowedByUsingItem(!player.packetState.isSlowedByUsingItem());
            }

            player.isSlowMovement = !player.isSlowMovement;
        }
    }

    public boolean canSwimHop(PlayerSession player) {
        if (player.inVehicle() && player.clientEntities.self.getRiding().isBoat)
            return false;

        CuboidShape oldBox = player.inVehicle() ? GetBoundingBox.getCollisionBoxForPlayer(player, player.lastX, player.lastY, player.lastZ) :
                GetBoundingBox.getBoundingBoxFromPosAndSize(player, player.lastX, player.lastY, player.lastZ, 0.6f, 1.8f);

        if (!player.clientWorld.containsLiquid(oldBox.expand(0.1, 0.1, 0.1))) return false;

        CuboidShape oldBB = player.boundingBox;
        player.boundingBox = player.boundingBox.copy().expand(-player.getMovementThreshold(), 0, -player.getMovementThreshold());

        double pointThreeToGround = Collisions.collide(player, 0, -player.getMovementThreshold(), 0).getY() + CuboidShape.COLLISION_EPSILON;
        player.boundingBox = oldBB;

        CuboidShape newBox = player.inVehicle() ? GetBoundingBox.getCollisionBoxForPlayer(player, player.x, player.y, player.z) :
                GetBoundingBox.getBoundingBoxFromPosAndSize(player, player.x, player.y, player.z, 0.6f, 1.8f);

        return player.uncertaintyWindow.lastHardCollidingLerpingEntity.hasOccurredSince(3) || !Collisions.isEmpty(player, newBox.expand(player.clientVelocity.getX(), -1 * pointThreeToGround, player.clientVelocity.getZ()).expand(0.5, 0.03, 0.5));
    }

    public Vec3d getMovementResultFromInput(PlayerSession player, Vec3d inputVector, float speed, float yaw) {
        float sinYaw = player.trig.sin(yaw * 0.017453292f);
        float cosYaw = player.trig.cos(yaw * 0.017453292f);

        double xResult = inputVector.getX() * cosYaw - inputVector.getZ() * sinYaw;
        double zResult = inputVector.getZ() * cosYaw + inputVector.getX() * sinYaw;

        return new Vec3d(xResult * speed, 0, zResult * speed);
    }

    public Vec3d handleOnClimbable(Vec3d vector, PlayerSession player) {
        return vector;
    }

    public void doJump(PlayerSession player, Vec3d vector) {
        if (!player.lastOnGround || player.onGround)
            return;

        JumpPower.jumpFromGround(player, vector);
    }
}
