package cn.aeth520.yuki.check.player.inventory;

import cn.aeth520.yuki.Yuki;
import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.InventoryCheck;
import cn.aeth520.yuki.check.util.exempts.types.ExemptType;
import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.util.lists.EvictingQueue;

import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.event.PacketSendEvent;
import com.github.retrooper.packetevents.manager.server.ServerVersion;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.util.Vector3d;
import com.github.retrooper.packetevents.util.Vector3f;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientPlayerFlying;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityVelocity;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerExplosion;
import lombok.Getter;
import lombok.Setter;
import org.jetbrains.annotations.Nullable;

@CheckData(
        name = "InventoryMoveClick",
        type = CheckType.INVENTORY,
        configName = "InventoryMoveClick",
        description = "Clicking inventory while moving",
        decay = 0.7,
        setback = 8
)
public final class InventoryMoveClick extends InventoryCheck {
    @Getter
    private final EvictingQueue<Velocity> velocityUpdate;
    private long lastFlag;

    public InventoryMoveClick(PlayerSession player) {
        super(player);
        velocityUpdate = new EvictingQueue<>(100);
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (event.getPacketType() == PacketType.Play.Client.CLICK_WINDOW) {
            if (player.packetState.lastPacketWasOnePointSeventeenDuplicate ||
                    getHorizontalVelocity() > 0 ||
                    getVerticalVelocity() > 0 ||
                    player.getPredictedVelocity().isExplosion() ||
                    player.isRiptidePose) {
                return;
            }

            if (Yuki.getInstance().getPacketEventsManager().getServerVersion().isNewerThanOrEquals(ServerVersion.V_1_13)
                    && (player.isHorizontalCollision() || player.isVerticalCollision())) {
                return;
            }

            if (isExempt(ExemptType.SWIMMING, ExemptType.LIQUID, ExemptType.VEHICLE,
                    ExemptType.FLYING, ExemptType.TELEPORT, ExemptType.ELYTRA_FLYING)) {
                return;
            }

            if (player.getUncertaintyWindow().isSteppingOnIce
                    || player.getUncertaintyWindow().isSteppingOnSlime) {
                return;
            }

            if (player.exemptOnGround()) {
                return;
            }

            if (player.getSetbackTeleportUtil().shouldBlockMovement()) {
                return;
            }

            double deltaXZ = player.getDeltaXZ();
            double lastDeltaXZ = player.getLastDeltaXZ();
            double accel = deltaXZ - lastDeltaXZ;

            if (deltaXZ > 0.21D && accel >= 0D) {
                if (time() - lastFlag < 1000L) {
                    return;
                }
                if (shouldModifyPackets() && reportViolation("dx= " + deltaXZ + "\naccel= " + accel)) {
                    event.setCancelled(true);
                    player.onPacketCancel();
                    lastFlag = time();
                    applySetbackIfOverThreshold();
                    closeInventory();
                    player.getInventory().requiresRefresh = true;
                }
            } else {
                decayViolations();
            }
        } else if (WrapperPlayClientPlayerFlying.isFlying(event.getPacketType())) {
            velocityUpdate.removeIf(Velocity::isCompleted);
        }
    }

    @Override
    public void onPacketSend(PacketSendEvent event) {
        if (event.getPacketType() == PacketType.Play.Server.ENTITY_VELOCITY) {
            handleEntityVelocity(event);
        } else if (event.getPacketType() == PacketType.Play.Server.EXPLOSION) {
            handleExplosion(event);
        }
    }

    private void handleEntityVelocity(PacketSendEvent event) {
        WrapperPlayServerEntityVelocity wrapper = new WrapperPlayServerEntityVelocity(event);
        if (wrapper.getEntityId() != player.entityID) {
            return;
        }
        double x = wrapper.getVelocity().getX() / 8000d;
        double y = wrapper.getVelocity().getY() / 8000d;
        double z = wrapper.getVelocity().getZ() / 8000d;
        short transaction = (short) (player.lastTransactionSent.get() + 1);
        player.sendTransaction();
        velocityUpdate.add(new Velocity(transaction, x, y, z));
    }

    private void handleExplosion(PacketSendEvent event) {
        WrapperPlayServerExplosion wrapper = new WrapperPlayServerExplosion(event);

        final @Nullable WrapperPlayServerExplosion.BlockInteraction blockInteraction = wrapper.getBlockInteraction();
        final boolean shouldDestroy = blockInteraction != WrapperPlayServerExplosion.BlockInteraction.KEEP_BLOCKS;
        if ((wrapper.getRecords() != null && wrapper.getRecords().isEmpty()) || !shouldDestroy) {
            return;
        }

        double x;
        double y;
        double z;

        if (Yuki.getInstance().getPacketEventsManager().getServerVersion().isNewerThanOrEquals(ServerVersion.V_1_21_2)) {
            final Vector3d explosion = wrapper.getKnockback();
            if (explosion == null) {
                return;
            }
            x = explosion.getX();
            y = explosion.getY();
            z = explosion.getZ();
        } else {
            final Vector3f explosion = wrapper.getPlayerMotion();
            if (explosion == null) {
                return;
            }
            x = explosion.getX();
            y = explosion.getY();
            z = explosion.getZ();
        }

        if (x == 0.0D && y == 0.0D && z == 0.0D) {
            return;
        }
        short transaction = (short) (player.lastTransactionSent.get() + 1);
        player.sendTransaction();
        velocityUpdate.add(new Velocity(transaction, x, y, z));
    }

    public double getHorizontalVelocity() {
        if (velocityUpdate.isEmpty()) {
            return 0;
        }
        double velocitySum = 0;
        for (Velocity velocity : velocityUpdate) {
            velocitySum += velocity.getHorizontalVelocity();
        }
        return velocitySum;
    }

    public double getVerticalVelocity() {
        if (velocityUpdate.isEmpty()) {
            return 0;
        }
        double velocitySum = 0;
        for (Velocity velocity : velocityUpdate) {
            velocitySum += velocity.getVerticalVelocity();
        }
        return velocitySum;
    }

    public double getVelocityX() {
        if (velocityUpdate.isEmpty()) {
            return 0;
        }
        for (Velocity velocity : velocityUpdate) {
            return velocity.getVelocityX();
        }
        return 0;
    }

    public double getVelocityZ() {
        if (velocityUpdate.isEmpty()) {
            return 0;
        }
        for (Velocity velocity : velocityUpdate) {
            return velocity.getVelocityZ();
        }
        return 0;
    }

    @Getter
    @Setter
    public final class Velocity {
        private final double horizontalVelocity;

        private final double verticalVelocity;

        @Getter
        private final double velocityX;

        @Getter
        private final double velocityZ;

        private final short transaction;

        private final int completedTick;

        public Velocity(short transaction, double velocityX, double verticalVelocity, double velocityZ) {
            this.velocityX = velocityX;
            this.velocityZ = velocityZ;
            this.horizontalVelocity = Math.hypot(velocityX, velocityZ);
            this.verticalVelocity = verticalVelocity;
            this.transaction = transaction;
            this.completedTick = calculateCompletedTick();
        }

        private int calculateCompletedTick() {
            int ticks = player.totalFlyingPacketsSent;
            return (int) (ticks + ((horizontalVelocity / 2 + 2) * 15));
        }

        public boolean isCompleted() {
            return player.totalFlyingPacketsSent > completedTick;
        }
    }
}
