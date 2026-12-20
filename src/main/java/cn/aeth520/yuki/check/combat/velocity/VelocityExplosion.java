package cn.aeth520.yuki.check.combat.velocity;

import cn.aeth520.yuki.Yuki;
import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.PostPredictionCheck;
import cn.aeth520.yuki.state.movement.MovementFrame;
import cn.aeth520.yuki.state.movement.VelocityUpdate;
import cn.aeth520.yuki.math.vector.Vec3d;
import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.util.update.PredictionComplete;

import com.github.retrooper.packetevents.event.PacketSendEvent;
import com.github.retrooper.packetevents.manager.server.ServerVersion;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.world.states.WrappedBlockState;
import com.github.retrooper.packetevents.protocol.world.states.defaulttags.BlockTags;
import com.github.retrooper.packetevents.protocol.world.states.type.StateType;
import com.github.retrooper.packetevents.protocol.world.states.type.StateTypes;
import com.github.retrooper.packetevents.protocol.world.states.type.StateValue;
import com.github.retrooper.packetevents.util.Vector3d;
import com.github.retrooper.packetevents.util.Vector3i;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerExplosion;
import lombok.Getter;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Explosion knockback larger than the server sent.
 */
@CheckData(
        name = "VelocityExplosion",
        type = CheckType.VELOCITY,
        configName = "VelocityExplosion",
        description = "Explosion knockback larger than the server sent",
        decay = 0.86,
        experimental = true
)
public final class VelocityExplosion extends Check implements PostPredictionCheck {
    private Deque<VelocityUpdate> firstBreadMap = new ArrayDeque<>();

    private VelocityUpdate lastExplosionsKnownTaken = null;
    private VelocityUpdate firstBreadAddedExplosion = null;

    @Getter
    boolean explosionPointThree = false;
    boolean isIgnoreInvalidExplosion;

    double offsetToFlag;
    double setbackThreshold;

    public VelocityExplosion(PlayerSession player) {
        super(player);
    }

    @Override
    public void onPacketSend(PacketSendEvent event) {
        if (event.getPacketType() == PacketType.Play.Server.EXPLOSION) {
            WrapperPlayServerExplosion explosion = new WrapperPlayServerExplosion(event);

            final boolean hasBlocks = Yuki.getInstance().getPacketEventsManager().getServerVersion().isOlderThan(ServerVersion.V_1_21_2);

            if (hasBlocks) {
                this.handleBlockExplosions(explosion);
            }

            Vector3d velocity = explosion.getKnockback();
            if (velocity != null && (velocity.x != 0 || velocity.y != 0 || velocity.z != 0)) {
                if (!hasBlocks || explosion.getRecords().isEmpty()) player.sendTransaction();
                addPlayerExplosion(player.lastTransactionSent.get(), velocity);
                event.getTasksAfterSend().add(player::sendTransaction);
            }
        }
    }

    private void handleBlockExplosions(WrapperPlayServerExplosion explosion) {
        final @Nullable WrapperPlayServerExplosion.BlockInteraction blockInteraction = explosion.getBlockInteraction();
        final boolean shouldDestroy = blockInteraction != WrapperPlayServerExplosion.BlockInteraction.KEEP_BLOCKS;
        if (explosion.getRecords().isEmpty() || !shouldDestroy) {
            return;
        }

        player.sendTransaction();

        player.latencyUtils.addRealTimeTask(player.lastTransactionSent.get(), () -> {
            for (Vector3i record : explosion.getRecords()) {
                if (blockInteraction != WrapperPlayServerExplosion.BlockInteraction.TRIGGER_BLOCKS) {
                    player.clientWorld.updateBlock(record.x, record.y, record.z, 0);
                } else {
                    WrappedBlockState state = player.clientWorld.getBlock(record);
                    StateType type = state.getType();
                    if (BlockTags.CANDLES.contains(type) || BlockTags.CANDLE_CAKES.contains(type)) {
                        state.setLit(false);
                        continue;
                    } else if (type == StateTypes.BELL) {
                        continue;
                    }

                    Object poweredValue = state.getInternalData().get(StateValue.POWERED);
                    boolean canFlip = (poweredValue != null && !(Boolean) poweredValue) || type == StateTypes.LEVER;
                    if (canFlip) {
                        player.clientWorld.tickOpenable(record.x, record.y, record.z);
                    }
                }
            }
        });
    }

    public VelocityUpdate getFutureExplosion() {
        if (!firstBreadMap.isEmpty()) {
            return firstBreadMap.peek();
        }

        if (lastExplosionsKnownTaken != null) {
            return lastExplosionsKnownTaken;
        }

        if (player.firstBreadExplosion != null && player.likelyExplosions == null) {
            return player.firstBreadExplosion;
        } else if (player.likelyExplosions != null) {
            return player.likelyExplosions;
        }
        return null;
    }

    public boolean shouldIgnoreForPrediction(MovementFrame data) {
        if (data.isExplosion() && data.isFirstBreadExplosion()) {
            return player.firstBreadExplosion.offset > offsetToFlag;
        }
        return false;
    }

    public boolean wouldFlag() {
        return (player.likelyExplosions != null && player.likelyExplosions.offset > offsetToFlag) || (player.firstBreadExplosion != null && player.firstBreadExplosion.offset > offsetToFlag);
    }

    public void addPlayerExplosion(int breadOne, Vector3d explosion) {
        firstBreadMap.add(new VelocityUpdate(-1, breadOne, player.getSetbackTeleportUtil().isSendingSetback, new Vec3d(explosion.getX(), explosion.getY(), explosion.getZ())));
    }

    public void setPointThree(boolean isPointThree) {
        explosionPointThree = explosionPointThree || isPointThree;
    }

    public void handlePredictionAnalysis(double offset) {
        if (player.firstBreadExplosion != null) {
            player.firstBreadExplosion.offset = Math.min(player.firstBreadExplosion.offset, offset);
        }

        if (player.likelyExplosions != null) {
            player.likelyExplosions.offset = Math.min(player.likelyExplosions.offset, offset);
        }
    }

    public void forceExempt() {
        if (player.firstBreadExplosion != null) {
            player.firstBreadExplosion.offset = 0;
        }

        if (player.likelyExplosions != null) {
            player.likelyExplosions.offset = 0;
        }
    }

    @Override
    public void onPredictionComplete(PredictionComplete predictionComplete) {
        double offset = predictionComplete.getOffset();

        boolean wasZero = explosionPointThree;
        explosionPointThree = false;

        if (player.likelyExplosions == null && player.firstBreadExplosion == null) {
            firstBreadAddedExplosion = null;
            return;
        }

        int minTrans = Math.min(player.likelyExplosions != null ? player.likelyExplosions.transaction : Integer.MAX_VALUE,
                player.firstBreadExplosion != null ? player.firstBreadExplosion.transaction : Integer.MAX_VALUE);
        int kbTrans = Math.max(player.likelyKB != null ? player.likelyKB.transaction : Integer.MIN_VALUE,
                player.firstBreadKB != null ? player.firstBreadKB.transaction : Integer.MIN_VALUE);

        if (player.predictedVelocity.isFirstBreadExplosion()) {
            firstBreadAddedExplosion = null;
            firstBreadMap.poll();
        }

        if (wasZero || player.predictedVelocity.isExplosion() ||
                (minTrans < kbTrans)) {
            if (player.firstBreadExplosion != null) {
                player.firstBreadExplosion.offset = Math.min(player.firstBreadExplosion.offset, offset);
            }

            if (player.likelyExplosions != null) {
                player.likelyExplosions.offset = Math.min(player.likelyExplosions.offset, offset);
            }
        }

        if (player.likelyExplosions != null && !player.clientEntities.getSelf().isDead) {
            if (player.likelyExplosions.offset > offsetToFlag) {
                if (buffer++ > 2) {
                    if (reportWithSetback()) {
                        decayBufferOrViolations();
                    }
                }

                if (offset == 0) {
                    return;
                }

                String formatOffset = "o= " + formatOffset(offset);

                if (player.likelyExplosions.offset == Integer.MAX_VALUE && !player.predictedVelocity.isExplosion() && !player.predictedVelocity.isKnockback() && !player.predictedVelocity.isTrident() && !isIgnoreInvalidExplosion) {
                    formatOffset = "Invalid Explosion";
                }

                alert(formatOffset);
            } else {
                decayBufferOrViolations();
            }
        }
    }

    public VelocityUpdate getPossibleExplosions(int lastTransaction, boolean isJustTesting) {
        handleTransactionPacket(lastTransaction);
        if (lastExplosionsKnownTaken == null)
            return null;

        VelocityUpdate returnLastExplosion = lastExplosionsKnownTaken;
        if (!isJustTesting) {
            lastExplosionsKnownTaken = null;
        }
        return returnLastExplosion;
    }

    private void handleTransactionPacket(int transactionID) {
        VelocityUpdate data = firstBreadMap.peek();
        while (data != null) {
            if (data.transaction == transactionID) {
                if (lastExplosionsKnownTaken != null)
                    firstBreadAddedExplosion = new VelocityUpdate(-1, data.transaction, data.isSetback, lastExplosionsKnownTaken.vector.clone().add(data.vector));
                else
                    firstBreadAddedExplosion = new VelocityUpdate(-1, data.transaction, data.isSetback, data.vector);
                break;
            } else if (data.transaction < transactionID) {
                if (lastExplosionsKnownTaken != null) {
                    lastExplosionsKnownTaken.vector.add(data.vector);
                } else {
                    lastExplosionsKnownTaken = new VelocityUpdate(-1, data.transaction, data.isSetback, data.vector);
                }

                firstBreadAddedExplosion = null;
                firstBreadMap.poll();
                data = firstBreadMap.peek();
            } else {
                break;
            }
        }
    }

    public VelocityUpdate getFirstBreadAddedExplosion(int lastTransaction) {
        handleTransactionPacket(lastTransaction);
        return firstBreadAddedExplosion;
    }

    @Override
    public void reload() {
        super.reload();

        offsetToFlag = getConfig().getDoubleElse("VelocityExplosion.threshold", 0.35);
        setbackThreshold = getConfig().getDoubleElse("VelocityExplosion.setback-vl", 10);

        isIgnoreInvalidExplosion = getConfig().getBooleanElse("VelocityExplosion.ignore-invalid", false);

        if (setbackThreshold == -1) setbackThreshold = Double.MAX_VALUE;
    }
}
