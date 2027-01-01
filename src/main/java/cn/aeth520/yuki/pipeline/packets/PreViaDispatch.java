package cn.aeth520.yuki.pipeline.packets;

import cn.aeth520.yuki.PluginLoader;
import cn.aeth520.yuki.Yuki;
import cn.aeth520.yuki.state.movement.TeleportAcceptance;
import cn.aeth520.yuki.state.movement.VelocityUpdate;
import cn.aeth520.yuki.state.player.HeadAngle;
import cn.aeth520.yuki.state.player.AimSample;
import cn.aeth520.yuki.pipeline.packets.patch.WorldResync;
import cn.aeth520.yuki.math.VectorBounds;
import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.protocol.nms.BlockBreakSpeed;
import cn.aeth520.yuki.protocol.nms.Collisions;
import cn.aeth520.yuki.util.change.BlockModification;
import cn.aeth520.yuki.util.client.ClientWorld;
import cn.aeth520.yuki.util.materials.Materials;
import cn.aeth520.yuki.util.message.Logs;
import cn.aeth520.yuki.util.update.*;

import com.github.retrooper.packetevents.event.PacketListenerAbstract;
import com.github.retrooper.packetevents.event.PacketListenerPriority;
import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.event.PacketSendEvent;
import com.github.retrooper.packetevents.manager.server.ServerVersion;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.player.ClientVersion;
import com.github.retrooper.packetevents.protocol.player.DiggingAction;
import com.github.retrooper.packetevents.protocol.world.Location;
import com.github.retrooper.packetevents.protocol.world.states.WrappedBlockState;
import com.github.retrooper.packetevents.protocol.world.states.type.StateType;
import com.github.retrooper.packetevents.protocol.world.states.type.StateTypes;
import com.github.retrooper.packetevents.util.Vector3d;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientPlayerDigging;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientPlayerFlying;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientVehicleMove;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Function;

public class PreViaDispatch extends PacketListenerAbstract {
    private static final Function<StateType, Boolean> BREAKABLE = type -> !type.isAir() && type.getHardness() != -1.0f && type != StateTypes.WATER && type != StateTypes.LAVA;

    public PreViaDispatch() {
        super(PacketListenerPriority.LOWEST);
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (!Yuki.isEnablePlugin()) return;
        PlayerSession player = PluginLoader.INSTANCE.getSessionRegistry().getPlayer(event.getUser());
        if (player == null) return;

        if (event.getPacketType() == PacketType.Play.Client.VEHICLE_MOVE) {
            WrapperPlayClientVehicleMove move = new WrapperPlayClientVehicleMove(event);
            Vector3d position = move.getPosition();
            player.packetState.lastPacketWasTeleport = player.getSetbackTeleports().checkVehicleTeleportQueue(position.getX(), position.getY(), position.getZ());
        }

        TeleportAcceptance teleportSnapshot = null;

        if (WrapperPlayClientPlayerFlying.isFlying(event.getPacketType())) {
            player.serverOpenedInventoryThisTick = false;

            WrapperPlayClientPlayerFlying flying = new WrapperPlayClientPlayerFlying(event);

            Vector3d position = VectorBounds.clampVector(flying.getLocation().getPosition());

            // A teleport confirmation is a position packet; it does not have to change yaw/pitch as well.
            // Requiring both here leaves requiredSetBack incomplete forever after a same-angle teleport (common on join),
            // which silently blocks every later setback via isPendingSetback().
            teleportSnapshot = flying.hasPositionChanged() ? player.getSetbackTeleports().checkTeleportQueue(position.getX(), position.getY(), position.getZ()) : new TeleportAcceptance();
            player.packetState.lastPacketWasTeleport = teleportSnapshot.isTeleport();

            if (flying.hasRotationChanged() && !flying.hasPositionChanged() && !flying.isOnGround() && !flying.isHorizontalCollision()) {
                List<AimSample> rotations = new ArrayList<>();

                for (AimSample data : player.pendingRotations) {
                    rotations.add(data);
                    if (!data.isAccepted()) {
                        break;
                    }
                }

                Collections.reverse(rotations);

                for (AimSample data : rotations) {
                    if (data.getYaw() == flying.getLocation().getYaw() && data.getPitch() == flying.getLocation().getPitch() && data.getTransaction() == player.getLastTransactionReceived()) {
                        player.packetState.lastPacketWasTeleport = true;
                        data.accept();
                        break;
                    }
                }
            }

            player.packetState.lastPacketWasOnePointSeventeenDuplicate = isMojangStupid(player, event, flying);
        }

        if (player.inVehicle() ? event.getPacketType() == PacketType.Play.Client.VEHICLE_MOVE : WrapperPlayClientPlayerFlying.isFlying(event.getPacketType()) && !player.packetState.lastPacketWasOnePointSeventeenDuplicate) {
            int kbEntityId = player.inVehicle() ? player.getRidingVehicleId() : player.entityID;

            VelocityUpdate calculatedFirstBreadKb = player.checkIndex.getKnockback().calculateFirstBreadKnockBack(kbEntityId, player.lastTransactionReceived.get());
            VelocityUpdate calculatedRequireKb = player.checkIndex.getKnockback().calculateRequiredKB(kbEntityId, player.lastTransactionReceived.get(), false);
            player.firstBreadKB = calculatedFirstBreadKb == null ? player.firstBreadKB : calculatedFirstBreadKb;
            player.likelyKB = calculatedRequireKb == null ? player.likelyKB : calculatedRequireKb;

            VelocityUpdate calculateFirstBreadExplosion = player.checkIndex.getExplosion().getFirstBreadAddedExplosion(player.lastTransactionReceived.get());
            VelocityUpdate calculateRequiredExplosion = player.checkIndex.getExplosion().getPossibleExplosions(player.lastTransactionReceived.get(), false);
            player.firstBreadExplosion = calculateFirstBreadExplosion == null ? player.firstBreadExplosion : calculateFirstBreadExplosion;
            player.likelyExplosions = calculateRequiredExplosion == null ? player.likelyExplosions : calculateRequiredExplosion;
        }

        player.checkIndex.onPrePredictionReceivePacket(event);

        if (event.isCancelled() && (WrapperPlayClientPlayerFlying.isFlying(event.getPacketType()) || event.getPacketType() == PacketType.Play.Client.VEHICLE_MOVE)) {
            player.packetState.cancelDuplicatePacket = false;
            return;
        }

        if (WrapperPlayClientPlayerFlying.isFlying(event.getPacketType())) {
            WrapperPlayClientPlayerFlying flying = new WrapperPlayClientPlayerFlying(event);
            Location pos = flying.getLocation();
            boolean ignoreRotation = player.packetState.lastPacketWasOnePointSeventeenDuplicate && PluginLoader.INSTANCE.getPluginSettings().isIgnoreDuplicatePacketRotation();
            handleFlying(player, pos.getX(), pos.getY(), pos.getZ(), ignoreRotation ? 0 : pos.getYaw(), ignoreRotation ? 0 : pos.getPitch(), flying.hasPositionChanged(), flying.hasRotationChanged() && !ignoreRotation, flying.isOnGround(), teleportSnapshot, event);
        }

        if (event.getPacketType() == PacketType.Play.Client.VEHICLE_MOVE && player.inVehicle()) {
            WrapperPlayClientVehicleMove move = new WrapperPlayClientVehicleMove(event);
            Vector3d position = move.getPosition();

            player.lastX = player.x;
            player.lastY = player.y;
            player.lastZ = player.z;

            Vector3d clamp = VectorBounds.clampVector(position);
            player.x = clamp.getX();
            player.y = clamp.getY();
            player.z = clamp.getZ();

            player.yaw = move.getYaw();
            player.pitch = move.getPitch();

            final VehiclePositionUpdate update = new VehiclePositionUpdate(clamp, position, move.getYaw(), move.getPitch(), player.packetState.lastPacketWasTeleport);
            player.checkIndex.onVehiclePositionUpdate(update);

            player.packetState.receivedSteerVehicle = false;
        }

        if (event.getPacketType() == PacketType.Play.Client.PLAYER_DIGGING) {
            handleDigging(player, event);
        }

        player.checkIndex.onPreViaPacketReceive(event);

        if (event.getPacketType() == PacketType.Play.Client.CLIENT_TICK_END) {
            player.lastTickYaw = player.yaw;
            player.lastTickPitch = player.pitch;
            player.serverOpenedInventoryThisTick = false;
            if (!player.packetState.didSendMovementBeforeTickEnd) {
                player.packetState.didLastLastMovementIncludePosition = player.packetState.didLastMovementIncludePosition;
                player.packetState.didLastMovementIncludePosition = false;
            }
            player.packetState.didSendMovementBeforeTickEnd = false;
        }

        if (event.isCancelled()) {
            player.packetState.lastPacketWasOnePointSeventeenDuplicate = false;
            player.packetState.lastPacketWasTeleport = false;
        }
    }

    @Override
    public void onPacketSend(PacketSendEvent event) {
        if (!Yuki.isEnablePlugin()) return;
        PlayerSession player = PluginLoader.INSTANCE.getSessionRegistry().getPlayer(event.getUser());

        if (player == null) return;

        player.checkIndex.onPreViaPacketSend(event);
    }

    private boolean isMojangStupid(PlayerSession player, PacketReceiveEvent event, WrapperPlayClientPlayerFlying flying) {
        if (player.packetState.lastPacketWasTeleport) return false;

        if (player.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_21)) return false;

        final Location location = flying.getLocation();
        final double threshold = player.getMovementThreshold();

        if (!player.packetState.lastPacketWasTeleport && flying.hasPositionChanged() && flying.hasRotationChanged() &&

                ((flying.isOnGround() == player.packetState.packetPlayerOnGround

                        && (player.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_17) &&

                        player.filterMojangStupidityOnMojangStupidity.distanceSquared(location.getPosition()) < threshold * threshold))

                        || player.inVehicle())) {

            if (Yuki.getInstance().getPacketEngine().getServerVersion().isOlderThanOrEquals(ServerVersion.V_1_9)) {
                if (PluginLoader.INSTANCE.getPluginSettings().getConfig().getBooleanElse("mitigates.duplicate.cancel", true)) {
                    player.packetState.cancelDuplicatePacket = true;
                }
            } else {
                flying.setLocation(new Location(player.filterMojangStupidityOnMojangStupidity.getX(), player.filterMojangStupidityOnMojangStupidity.getY(), player.filterMojangStupidityOnMojangStupidity.getZ(), location.getYaw(), location.getPitch()));
                event.markForReEncode(true);
            }

            player.packetState.lastPacketWasOnePointSeventeenDuplicate = true;

            if (!PluginLoader.INSTANCE.getPluginSettings().isIgnoreDuplicatePacketRotation()) {
                if (player.yaw != location.getYaw() || player.pitch != location.getPitch()) {
                    player.lastYaw = player.lastTickYaw = player.yaw;
                    player.lastPitch = player.lastTickPitch = player.pitch;
                }

                player.yaw = location.getYaw();
                player.pitch = location.getPitch();
            }

            player.packetState.lastClaimedPosition = location.getPosition();
            return true;
        }
        return false;
    }

    private void handleFlying(PlayerSession player, double x, double y, double z, float yaw, float pitch, boolean hasPosition, boolean hasLook, boolean onGround, TeleportAcceptance teleportSnapshot, PacketReceiveEvent event) {
        long now = System.currentTimeMillis();

        if (!player.packetState.lastPacketWasOnePointSeventeenDuplicate) {
            player.lastTickYaw = player.yaw;
            player.lastTickPitch = player.pitch;
        }

        if (!hasPosition) {

            player.uncertaintyWindow.lastPointThree.reset();
        }

        if (hasLook && (!player.packetState.lastPacketWasOnePointSeventeenDuplicate ||
                player.yaw != yaw || player.pitch != pitch)) {
            player.lastYaw = player.yaw;
            player.lastPitch = player.pitch;
        }

        PacketDispatch.handleQueuedPlaces(player, hasLook, pitch, yaw, now);
        PacketDispatch.handleQueuedBreaks(player, hasLook, pitch, yaw, now);
        player.sneakOffset = player.packetState.lastPacketWasTeleport ? 0 : (player.isSneaking ? 0.2f : player.sneakOffset) * 0.4f;

        if (hasPosition) {
            player.packetState.lastClaimedPosition = new Vector3d(x, y, z);
        }

        if (!hasPosition && onGround != player.packetState.packetPlayerOnGround && !player.inVehicle()) {

            boolean canFeasiblyPointThree = Collisions.slowCouldPointThreeHitGround(player, player.x, player.y, player.z);
            if (!canFeasiblyPointThree && !player.clientWorld.isNearHardEntity(player.boundingBox.copy().expand(4))
                    || player.clientVelocity.getY() > 0.06 && !player.uncertaintyWindow.wasAffectedByStuckSpeed()) {
                player.getSetbackTeleports().executeForceResync();
                Logs.sync("&b" + player.getName() + "&7 ForceResync for ghost block &7(&b0.03&7)");
            } else {
                player.lastOnGround = onGround;
                player.clientClaimsLastOnGround = onGround;
                player.uncertaintyWindow.onGroundUncertain = true;
            }
        }

        if (!player.packetState.lastPacketWasTeleport) {
            player.packetState.packetPlayerOnGround = onGround;
        }

        if (hasLook) {
            player.yaw = yaw;
            player.pitch = pitch;

            float deltaYaw = player.yaw - player.lastYaw;
            float deltaPitch = player.pitch - player.lastPitch;

            final RotationUpdate rUpdate = new RotationUpdate(player, new HeadAngle(player.lastYaw, player.lastPitch), new HeadAngle(player.yaw, player.pitch), deltaYaw, deltaPitch);
            player.checkIndex.onRotationUpdate(rUpdate);
        }

        if (hasPosition) {
            Vector3d position = new Vector3d(x, y, z);
            Vector3d clampVector = VectorBounds.clampVector(position);
            final PositionUpdate update = new PositionUpdate(new Vector3d(player.x, player.y, player.z), position, onGround, teleportSnapshot.getSetback(), teleportSnapshot.getTeleportSnapshot(), teleportSnapshot.isTeleport());

            if (!player.packetState.lastPacketWasOnePointSeventeenDuplicate) {
                player.filterMojangStupidityOnMojangStupidity = clampVector;
            }

            if (!player.inVehicle() && !player.packetState.lastPacketWasOnePointSeventeenDuplicate) {
                player.lastX = player.x;
                player.lastY = player.y;
                player.lastZ = player.z;

                player.x = clampVector.getX();
                player.y = clampVector.getY();
                player.z = clampVector.getZ();

                player.checkIndex.onPositionUpdate(update);
            } else if (update.isTeleport()) {
                player.getSetbackTeleports().onPredictionComplete(new PredictionComplete(0, update, true));
            }
        }

        player.packetState.didLastLastMovementIncludePosition = player.packetState.didLastMovementIncludePosition;
        player.packetState.didLastMovementIncludePosition = hasPosition;

        if (!player.packetState.lastPacketWasTeleport) {
            player.packetState.didSendMovementBeforeTickEnd = true;
        }

        player.packetState.horseInteractCausedForcedRotation = false;
    }

    private void handleDigging(PlayerSession player, PacketReceiveEvent event) {
        player.lastBlockBreak = System.currentTimeMillis();

        final WrapperPlayClientPlayerDigging packet = new WrapperPlayClientPlayerDigging(event);
        final DiggingAction action = packet.getAction();

        if (action != DiggingAction.START_DIGGING
                && action != DiggingAction.FINISHED_DIGGING
                && action != DiggingAction.CANCELLED_DIGGING) {
            return;
        }

        final BlockBreak blockBreak = new BlockBreak(player, packet.getBlockPosition(), packet.getBlockFace(), packet.getBlockFaceId(), action, packet.getSequence(), player.clientWorld.getBlock(packet.getBlockPosition()));

        player.checkIndex.onBlockBreak(blockBreak);

        if (blockBreak.isCancelled()) {
            event.setCancelled(true);
            player.onPacketCancel();
            WorldResync.resyncPosition(player, blockBreak.position, packet.getSequence());
            return;
        }

        player.queuedBreaks.add(blockBreak);

        if (action == DiggingAction.FINISHED_DIGGING && BREAKABLE.apply(blockBreak.block.getType())) {
            player.clientWorld.startPredicting();
            player.clientWorld.updateBlock(blockBreak.position.x, blockBreak.position.y, blockBreak.position.z, 0);
            player.clientWorld.stopPredicting(packet);
        }

        if (action == DiggingAction.START_DIGGING) {
            double damage = BlockBreakSpeed.getBlockDamage(player, blockBreak.block);

            if (damage >= 1) {
                player.clientWorld.startPredicting();
                player.blockHistory.add(
                        new BlockModification(
                                player.clientWorld.getBlock(blockBreak.position),
                                WrappedBlockState.getByGlobalId(0),
                                blockBreak.position,
                                PluginLoader.INSTANCE.getTickLoop().currentTick,
                                BlockModification.Cause.START_DIGGING
                        )
                );
                if (player.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_13) && Materials.isWaterSource(player.getClientVersion(), blockBreak.block)) {

                    player.clientWorld.updateBlock(blockBreak.position, StateTypes.WATER.createBlockState(ClientWorld.blockVersion));
                } else {
                    player.clientWorld.updateBlock(blockBreak.position.x, blockBreak.position.y, blockBreak.position.z, 0);
                }
                player.clientWorld.stopPredicting(packet);
            }
        }

        player.clientWorld.handleBlockBreakPrediction(packet);
    }
}
