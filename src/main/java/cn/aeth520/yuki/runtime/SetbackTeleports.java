package cn.aeth520.yuki.runtime;

import cn.aeth520.yuki.PluginLoader;
import cn.aeth520.yuki.Yuki;
import cn.aeth520.yuki.block.chunk.Column;
import cn.aeth520.yuki.block.collision.shape.CuboidShape;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.player.packet.PacketInteractSpoof;
import cn.aeth520.yuki.check.type.PostPredictionCheck;
import cn.aeth520.yuki.check.util.exempts.types.ExemptType;
import cn.aeth520.yuki.core.plugin.init.HookInit;
import cn.aeth520.yuki.state.movement.SetbackRecord;
import cn.aeth520.yuki.state.movement.TeleportAcceptance;
import cn.aeth520.yuki.state.movement.TeleportSnapshot;
import cn.aeth520.yuki.state.movement.MovementFrame;
import cn.aeth520.yuki.state.movement.VelocityUpdate;
import cn.aeth520.yuki.state.util.Pair;
import cn.aeth520.yuki.pipeline.packets.patch.WorldResync;
import cn.aeth520.yuki.math.Maths;
import cn.aeth520.yuki.math.VectorBounds;
import cn.aeth520.yuki.math.vector.Vec3d;
import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.motion.engine.PredictionEngine;
import cn.aeth520.yuki.motion.engine.PredictionEngineElytra;
import cn.aeth520.yuki.motion.engine.PredictionEngineNormal;
import cn.aeth520.yuki.motion.engine.PredictionEngineWater;
import cn.aeth520.yuki.protocol.nms.Collisions;
import cn.aeth520.yuki.protocol.nms.GetBoundingBox;
import cn.aeth520.yuki.protocol.nms.ReachGeometry;
import cn.aeth520.yuki.util.location.PacketLocation;
import cn.aeth520.yuki.util.message.Logs;
import cn.aeth520.yuki.util.update.PredictionComplete;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.manager.server.ServerVersion;
import com.github.retrooper.packetevents.netty.channel.ChannelHelper;
import com.github.retrooper.packetevents.protocol.player.ClientVersion;
import com.github.retrooper.packetevents.protocol.teleport.RelativeFlag;
import com.github.retrooper.packetevents.util.Vector3d;
import com.github.retrooper.packetevents.wrapper.play.server.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Entity;

import java.util.Collections;
import java.util.HashSet;
import java.util.Random;
import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * Rewinds and re-applies movement when a setback fires.
 */
@CheckData(
        utilityClass = true,
        description = "Rewinds and re-applies movement when a setback fires"
)
public final class SetbackTeleports extends Check implements PostPredictionCheck {
    public final ConcurrentLinkedQueue<TeleportSnapshot> pendingTeleports = new ConcurrentLinkedQueue<>();
    private final Random random = new Random();

    // Clean-position tracking: updated only while the prediction offset stays under the threshold,
    // so a setback always rewinds to a position the prediction actually accepted. Updating it to the
    // current coordinates on every tick would make the rewind target meaningless.
    private double lastPredictionOffset = Double.MAX_VALUE;
    private double cleanPositionThreshold = 0.001;
    private double advantageDecayMultiplier = 0.999;
    private int ticksSinceCleanPosition = 0;
    private double advantageGained = 0;
    private double maxAdvantageGained = 1.0;
    private double immediateSetbackOffset = 0.1;

    public boolean hasAcceptedSpawnTeleport = false;

    public boolean blockOffsets = false;
    public SetbackPosWithVector lastKnownGoodPosition;

    public boolean isSendingSetback = false;
    public int cheatVehicleInterpolationDelay = 0;

    @Getter
    private SetbackRecord requiredSetBack = null;
    // Outcome of the latest setback attempt, exposed in validation alerts for diagnosis.
    @Getter
    private String lastSetbackResult = "not-requested";
    private long lastWorldResync = 0;

    public SetbackTeleports(PlayerSession player) {
        super(player);
    }

    @Override
    public void onPredictionComplete(PredictionComplete predictionComplete) {
        Vec3d afterTickFriction = player.clientVelocity.clone();

        // The tick counts as clean when the last prediction offset stayed under the threshold.
        boolean thisTickClean = lastPredictionOffset < cleanPositionThreshold;

        if (predictionComplete.getData().getSetback() != null) {
            // A setback just fired; restart the tracking from the current position.
            if (cheatVehicleInterpolationDelay > 0) cheatVehicleInterpolationDelay = 10;
            lastKnownGoodPosition = new SetbackPosWithVector(new Vector3d(player.x, player.y, player.z), afterTickFriction);
            ticksSinceCleanPosition = 0;
            advantageGained = 0;
        } else if (requiredSetBack == null || requiredSetBack.isComplete()) {
            cheatVehicleInterpolationDelay--;

            if (thisTickClean) {
                // Clean prediction: adopt the current position as the new clean position.
                lastKnownGoodPosition = new SetbackPosWithVector(new Vector3d(player.x, player.y, player.z), afterTickFriction);
                ticksSinceCleanPosition = 0;
                advantageGained *= advantageDecayMultiplier;
            } else {
                // Offset prediction: keep the previous clean position and accumulate the advantage.
                ticksSinceCleanPosition++;
                advantageGained += lastPredictionOffset;
                if (advantageGained > maxAdvantageGained * 4) {
                    advantageGained = maxAdvantageGained * 4; // Cap the accumulator so it cannot grow without bound.
                }
            }
        }

        if (requiredSetBack != null) requiredSetBack.tick();
    }

    /**
     * Called by MovementValidation once the prediction offset is known, reporting the prediction
     * quality of the current tick.
     */
    public void notifyPredictionOffset(double offset) {
        this.lastPredictionOffset = offset;
    }

    /**
     * Decides whether accumulated advantage should trigger a setback.
     * Returns true once the accumulated advantage reaches its threshold, or when a single offset
     * exceeds the immediate-setback threshold.
     */
    public boolean shouldAdvantageSetback() {
        return advantageGained >= maxAdvantageGained || lastPredictionOffset >= immediateSetbackOffset;
    }

    public void executeForceResync() {
        if (isExempt()) {
            return;
        }
        if (lastKnownGoodPosition == null) {
            return;
        }
        if (blockMovementsUntilResync(true, true)) {
            Logs.setback("&b " + player.getName() + "&7 has been setback for player should resync &7(&b" + (getCheckName() != null ? getCheckName() : "Nulled" + "&7)"));
        }
    }

    public void executeNonSimulatingSetback() {
        if (isExempt()) {
            return;
        }

        if (lastKnownGoodPosition == null) {
            return;
        }
        if (blockMovementsUntilResync(false, false)) {
            Logs.setback("&b" + player.getName() + "&7 has been setback for normal setback &7(&b" + (getCheckName() != null ? getCheckName() : "Nulled" + "&7)"));
        }
    }

    public boolean executeViolationSetback() {
        lastSetbackResult = "requested";
        String exemptionReason = getExemptionReason();
        if (exemptionReason != null) {
            lastSetbackResult = "skipped:" + exemptionReason;
            Logs.setback("&b " + player.getName() + "&7 setback skipped &7(&b" + exemptionReason + "&7)");
            return false;
        }
        if (!blockMovementsUntilResync(true, false)) {
            return false;
        }
        Logs.setback("&b " + player.getName() + "&7 has been setback for violation setback &7(&b" + (getCheckName() != null ? getCheckName() : "Nulled" + "&7)"));
        return true;
    }

    public boolean executeTeleport(PacketLocation needLoc, byte mark, boolean dismountVehicle) {
        if (requiredSetBack == null) return false;
        if (isExempt()) {
            return false;
        }

        ChannelHelper.runInEventLoop(player.getUser().getChannel(), () -> {
            int teleportId = random.nextInt() | Integer.MIN_VALUE;
            PacketEvents.getAPI().getProtocolManager().sendPacketSilently(
                    player.user.getChannel(),
                    new WrapperPlayServerPlayerPositionAndLook(
                            needLoc.getX(),
                            needLoc.getY(),
                            needLoc.getZ(),
                            needLoc.getYaw(),
                            Math.abs(needLoc.getPitch()) > 90 ? 90 : needLoc.getPitch(),
                            mark,
                            teleportId,
                            dismountVehicle));
        });
        Logs.setback("&b " + player.getName() + "&7 has been setback for teleport back &7(&b" + (getCheckName() != null ? getCheckName() : "Nulled" + "&7)"));
        return true;
    }

    public boolean executeTeleport(PacketLocation needLoc) {
        if (requiredSetBack == null) return false;
        return executeTeleport(needLoc, requiredSetBack.getTeleportSnapshot().getFlags().getMask(), false);
    }

    private String getExemptionReason() {
        if (player.isFlying && !PluginLoader.INSTANCE.getPluginSettings().getConfig().getBooleanElse("function.flying-check.packet", false)) {
            return "flying-check.packet=false";
        }
        if (player.getTPS() < PluginLoader.INSTANCE.getPluginSettings().getConfig().getDoubleElse("function.limit.max-tps", 19)) {
            return String.format("TPS %.2f < max-tps", player.getTPS());
        }
        if (PluginLoader.INSTANCE.getLagProbe().isLagging(time()) && PluginLoader.INSTANCE.getPluginSettings().getConfig().getBooleanElse("function.lag-track.setback", false)) {
            return "lag-track.setback";
        }
        if (player.getExemptions().isExempt(ExemptType.INVALID_GAMEMODE)) {
            return "INVALID_GAMEMODE";
        }
        if (isExempt(ExemptType.GSIT_ACTION, ExemptType.BREWERRY_PUSH)) {
            return "GSIT_ACTION/BREWERRY_PUSH";
        }

        if (lastKnownGoodPosition == null) {
            return "no lastKnownGoodPosition";
        }

        if (player.bypass) {
            return "bypass";
        }

        // Query LuckPerms live instead of using the cached permission snapshot: permission
        // edits while online are not pushed to PlayerSession#updatePermissions().
        if (player.bukkitPlayer != null && player.bukkitPlayer.hasPermission("yuki.exempt.setback")) {
            return "yuki.exempt.setback";
        }
        return null;
    }

    private boolean isExempt() {
        return getExemptionReason() != null;
    }

    private void simulateFriction(Vec3d vector) {

        if (player.wasTouchingWater) {
            PredictionEngineWater.staticVectorEndOfTick(player, vector, 0.8F, player.gravity, true);
        } else if (player.wasTouchingLava) {
            vector.multiply(0.5D);
            if (player.hasGravity)
                vector.add(new Vec3d(0.0D, -player.gravity / 4.0D, 0.0D));
        } else if (player.isGliding) {
            PredictionEngineElytra.getElytraMovement(player, vector, ReachGeometry.getLook(player, player.yaw, player.pitch)).multiply(player.stuckSpeedMultiplier).multiply(new Vec3d(0.99F, 0.98F, 0.99F));
            vector.setY(vector.getY() - 0.05);
        } else {
            PredictionEngineNormal.staticVectorEndOfTick(player, vector);
            vector.multiply(player.stuckSpeedMultiplier);
        }

        new PredictionEngine().applyMovementThreshold(player, new HashSet<>(Collections.singletonList(new MovementFrame(vector, MovementFrame.FrameKind.BestVelPicked))));
    }

    private boolean blockMovementsUntilResync(boolean simulateNextTickPosition, boolean isResync) {
        if (requiredSetBack == null) {
            lastSetbackResult = "skipped:no-requiredSetBack";
            Logs.setback("&b " + player.getName() + "&7 setback skipped &7(&bno requiredSetBack&7)");
            return false;
        }
        if (player.bukkitPlayer != null && player.bukkitPlayer.hasPermission("yuki.exempt.setback")) {
            lastSetbackResult = "skipped:yuki.exempt.setback";
            Logs.setback("&b " + player.getName() + "&7 setback skipped &7(&byuki.exempt.setback&7)");
            return false;
        }
        if (isPendingSetback()) {
            lastSetbackResult = "skipped:previous-unconfirmed";
            Logs.setback("&b " + player.getName() + "&7 setback skipped &7(&bprevious teleport not confirmed&7)");
            return false;
        }
        requiredSetBack.setPlugin(false);

        if (System.currentTimeMillis() - lastWorldResync > 5 * 1000) {
            WorldResync.resyncPositions(player, player.boundingBox.copy().expand(1));
            lastWorldResync = System.currentTimeMillis();
        }

        Vec3d clientVel = lastKnownGoodPosition.vector.clone();

        Pair<VelocityUpdate, Vec3d> futureKb = player.checkIndex.getKnockback().getFutureKnockback();
        VelocityUpdate futureExplosion = player.checkIndex.getExplosion().getFutureExplosion();

        if (futureKb.first() != null) {
            clientVel = futureKb.second();
        }

        if (futureExplosion != null && (futureKb.first() == null || futureKb.first().transaction < futureExplosion.transaction)) {
            clientVel.add(futureExplosion.vector);
        }

        Vector3d position = lastKnownGoodPosition.pos;

        CuboidShape oldBB = player.boundingBox;
        player.boundingBox = GetBoundingBox.getPlayerBoundingBox(player, position.getX(), position.getY(), position.getZ());

        if (simulateNextTickPosition) {
            Vec3d collide = Collisions.collide(player, clientVel.getX(), clientVel.getY(), clientVel.getZ());

            position = position.withX(position.getX() + collide.getX());
            position = position.withY(position.getY() + collide.getY());

            if (player.getClientVersion().isOlderThan(ClientVersion.V_1_9)) {

                position = position.withY(position.getY() + CuboidShape.COLLISION_EPSILON);
            }
            position = position.withZ(position.getZ() + collide.getZ());

            if (clientVel.getX() != collide.getX()) clientVel.setX(0);
            if (clientVel.getY() != collide.getY()) clientVel.setY(0);
            if (clientVel.getZ() != collide.getZ()) clientVel.setZ(0);

            simulateFriction(clientVel);
        }

        player.boundingBox = oldBB;

        if (!hasAcceptedSpawnTeleport || player.isFlying)
            clientVel = null;

        if (isResync) {
            blockOffsets = true;
        }

        SetbackRecord data = new SetbackRecord(new TeleportSnapshot(position, new Vector3d(), new RelativeFlag(0b11000), player.lastTransactionSent.get(), 0), player.yaw, player.pitch, clientVel, player.inVehicle(), false);
        sendSetback(data);
        return true;
    }

    private void sendSetback(SetbackRecord data) {
        isSendingSetback = true;
        Vector3d position = data.getTeleportSnapshot().getLocation();

        try {
            if (player.inVehicle()) {
                int vehicleId = player.getRidingVehicleId();
                if (player.clientEntities.serverPlayerVehicle != null) {
                    if (Yuki.getInstance().getPacketEngine().getServerVersion().isNewerThanOrEquals(ServerVersion.V_1_9)) {
                        HookInit.getPacketEventsHook().sendPacket(player.getUser(), new WrapperPlayServerSetPassengers(vehicleId, new int[2]));
                    } else {
                        HookInit.getPacketEventsHook().sendPacket(player.getUser(), new WrapperPlayServerAttachEntity(vehicleId, -1, false));
                    }

                    HookInit.getPacketEventsHook().sendPacket(player.getUser(), new WrapperPlayServerEntityTeleport(vehicleId, new Vector3d(position.getX(), position.getY(), position.getZ()), player.yaw % 360, 0, false));
                    player.getSetbackTeleports().cheatVehicleInterpolationDelay = Integer.MAX_VALUE;

                    if (player.bukkitPlayer != null) {
                        Bukkit.getScheduler().runTask(Yuki.getInstance(), () -> {
                            Entity vehicle = player.bukkitPlayer.getVehicle();
                            if (vehicle != null) {
                                vehicle.eject();
                            }
                        });
                    }
                }
            }

            double y = position.getY();
            if (Yuki.getInstance().getPacketEngine().getServerVersion().isOlderThanOrEquals(ServerVersion.V_1_7_10)) {
                y += 1.62;
            }

            player.sendTransaction();

            int teleportId = random.nextInt() | Integer.MIN_VALUE;
            data.setPlugin(false);
            data.getTeleportSnapshot().setTeleportId(teleportId);
            data.getTeleportSnapshot().setTransaction(player.lastTransactionSent.get());

            addSentTeleport(new Location(null, position.getX(), y, position.getZ(), player.yaw % 360, player.pitch % 360), new Vector3d(), data.getTeleportSnapshot().getTransaction(), new RelativeFlag(0b11000), false, teleportId);

            requiredSetBack = data;

            PacketEvents.getAPI().getProtocolManager().sendPacketSilently(player.user.getChannel(), new WrapperPlayServerPlayerPositionAndLook(position.getX(), position.getY(), position.getZ(), 0, 0, data.getTeleportSnapshot().getFlags().getMask(), teleportId, false));
            player.sendTransaction();

            if (data.getVelocity() != null && data.getVelocity().lengthSquared() > 0) {
                HookInit.getPacketEventsHook().sendPacket(player.getUser(), new WrapperPlayServerEntityVelocity(player.entityID, new Vector3d(data.getVelocity().getX(), data.getVelocity().getY(), data.getVelocity().getZ())));
            }
            lastSetbackResult = "sent";
        } finally {
            isSendingSetback = false;
        }
    }

    public TeleportAcceptance checkTeleportQueue(double x, double y, double z) {

        TeleportAcceptance teleportSnapshot = new TeleportAcceptance();

        TeleportSnapshot teleportPos;
        while ((teleportPos = pendingTeleports.peek()) != null) {
            double trueTeleportX = (teleportPos.isRelativeX() ? player.x : 0) + teleportPos.getLocation().getX();
            double trueTeleportY = (teleportPos.isRelativeY() ? player.y : 0) + teleportPos.getLocation().getY();
            double trueTeleportZ = (teleportPos.isRelativeZ() ? player.z : 0) + teleportPos.getLocation().getZ();

            Vector3d clamped = VectorBounds.clampVector(new Vector3d(trueTeleportX, trueTeleportY, trueTeleportZ));
            double threshold = teleportPos.isRelativePos() ? player.getMovementThreshold() : 0;
            boolean closeEnoughY = Math.abs(clamped.getY() - y) <= 1e-7 + threshold;

            // 传送之后还会补发一个 transaction，客户端回包时 lastTransactionReceived 往往已经大于
            // 该传送快照的 transaction；这里必须用 >= 判断“回执已到”，用 == 会导致传送永远无法确认。
            if (player.lastTransactionReceived.get() >= teleportPos.getTransaction() && Math.abs(clamped.getX() - x) <= threshold && closeEnoughY && Math.abs(clamped.getZ() - z) <= threshold) {
                pendingTeleports.poll();
                hasAcceptedSpawnTeleport = true;
                blockOffsets = false;
                lastSetbackResult = "confirmed";

                if (requiredSetBack != null && requiredSetBack.getTeleportSnapshot().getTransaction() == teleportPos.getTransaction()) {
                    teleportSnapshot.setSetback(requiredSetBack);
                    requiredSetBack.setComplete(true);
                }

                teleportSnapshot.setTeleportSnapshot(teleportPos);
                teleportSnapshot.setTeleport(true);
                break;
            } else if (player.lastTransactionReceived.get() > teleportPos.getTransaction()) {
                lastSetbackResult = "unconfirmed-resend";
                if (!player.uncertaintyWindow.lastVehicleSwitch.hasOccurredSince(3)) {
                    player.checkIndex.getCheck(PacketInteractSpoof.class).reportViolation("threshold= " + threshold);
                }
                pendingTeleports.poll();
                requiredSetBack.setPlugin(false);
                if (pendingTeleports.isEmpty()) {
                    sendSetback(requiredSetBack);
                }
                continue;
            }

            break;
        }

        return teleportSnapshot;
    }

    public boolean checkVehicleTeleportQueue(double x, double y, double z) {
        int lastTransaction = player.lastTransactionReceived.get();

        while (true) {
            Pair<Integer, Vector3d> teleportPos = player.vehicleFrame.vehicleTeleports.peek();
            if (teleportPos == null) break;
            if (lastTransaction < teleportPos.first()) {
                break;
            }

            Vector3d position = teleportPos.second();
            if (position.getX() == x && position.getY() == y && position.getZ() == z) {
                player.vehicleFrame.vehicleTeleports.poll();

                return true;
            } else if (lastTransaction > teleportPos.first() + 1) {
                player.vehicleFrame.vehicleTeleports.poll();

                continue;
            }

            break;
        }

        return false;
    }

    public boolean shouldBlockMovement() {

        return insideUnloadedChunk() || blockOffsets || (requiredSetBack != null && !requiredSetBack.isComplete());
    }

    private boolean isPendingSetback() {
        if (requiredSetBack.getTeleportSnapshot().isRelativeX() || requiredSetBack.getTeleportSnapshot().isRelativeY() || requiredSetBack.getTeleportSnapshot().isRelativeZ()) {
            return false;
        }

        return requiredSetBack != null && !requiredSetBack.isComplete();
    }

    public boolean insideUnloadedChunk() {
        Column column = player.clientWorld.getChunk(Maths.floor(player.x) >> 4, Maths.floor(player.z) >> 4);
        if (player.bypass) {
            return false;
        }

        return (column == null || column.transaction() >= player.lastTransactionReceived.get() ||

                !player.getSetbackTeleports().hasAcceptedSpawnTeleport);
    }

    public void addSentTeleport(Location position, Vector3d velocity, int transaction, RelativeFlag flags, boolean plugin, int teleportId) {
        TeleportSnapshot data = new TeleportSnapshot(new Vector3d(position.getX(), position.getY(), position.getZ()), velocity, flags, transaction, teleportId);
        pendingTeleports.add(data);

        Vector3d safePosition = new Vector3d(position.getX(), position.getY(), position.getZ());

        if (flags.has(RelativeFlag.X)) {
            safePosition = safePosition.withX(safePosition.getX() + lastKnownGoodPosition.pos.getX());
        }

        if (flags.has(RelativeFlag.Y)) {
            safePosition = safePosition.withY(safePosition.getY() + lastKnownGoodPosition.pos.getY());
        }

        if (flags.has(RelativeFlag.Z)) {
            safePosition = safePosition.withZ(safePosition.getZ() + lastKnownGoodPosition.pos.getZ());
        }

        data = new TeleportSnapshot(safePosition, velocity, new RelativeFlag(0b11000), transaction, teleportId);
        requiredSetBack = new SetbackRecord(data, player.yaw, player.pitch, null, false, plugin);

        this.lastKnownGoodPosition = new SetbackPosWithVector(safePosition, new Vec3d());
    }

    @AllArgsConstructor
    @Getter
    @Setter
    public static class SetbackPosWithVector {
        private Vector3d pos;
        private Vec3d vector;
    }
}
