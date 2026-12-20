package cn.aeth520.yuki.check.combat.velocity;

import cn.aeth520.yuki.PluginLoader;
import cn.aeth520.yuki.Yuki;
import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.PostPredictionCheck;
import cn.aeth520.yuki.state.movement.MovementFrame;
import cn.aeth520.yuki.state.movement.VelocityUpdate;
import cn.aeth520.yuki.state.util.Pair;
import cn.aeth520.yuki.math.vector.Vec3d;
import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.util.update.PredictionComplete;

import com.github.retrooper.packetevents.event.PacketSendEvent;
import com.github.retrooper.packetevents.manager.server.ServerVersion;
import com.github.retrooper.packetevents.protocol.entity.type.EntityTypes;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.util.Vector3d;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityVelocity;
import lombok.Getter;
import org.jetbrains.annotations.NotNull;

import java.util.Deque;
import java.util.LinkedList;

/**
 * Ignoring horizontal/vertical knockback.
 */
@CheckData(
        name = "VelocityIgnore",
        type = CheckType.VELOCITY,
        configName = "VelocityIgnore",
        description = "Ignoring horizontal/vertical knockback",
        decay = 0.025,
        setback = 10
)
public final class VelocityIgnore extends Check implements PostPredictionCheck {
    private Deque<VelocityUpdate> firstBreadMap = new LinkedList<>();

    private Deque<VelocityUpdate> lastKnockbackKnownTaken = new LinkedList<>();
    private VelocityUpdate firstBreadOnlyKnockback = null;
    @Getter
    boolean knockbackPointThree = false;

    boolean tempFixedSync;

    double offsetToFlag;
    double maxAdv, immediate, ceiling, multiplier;

    double threshold;

    public VelocityIgnore(PlayerSession player) {
        super(player);
    }

    @Override
    public void onPacketSend(PacketSendEvent event) {
        if (event.getPacketType() == PacketType.Play.Server.ENTITY_VELOCITY) {
            WrapperPlayServerEntityVelocity velocity = new WrapperPlayServerEntityVelocity(event);
            int entityId = velocity.getEntityId();

            PlayerSession player = PluginLoader.INSTANCE.getSessionRegistry().getPlayer(event.getUser());
            if (player == null) return;

            if (player.clientEntities.serverPlayerVehicle != null && entityId != player.clientEntities.serverPlayerVehicle) {
                return;
            }
            if (player.clientEntities.serverPlayerVehicle == null && entityId != player.entityID) {
                return;
            }

            Vector3d playerVelocity = velocity.getVelocity();

            if (playerVelocity.getY() == -0.04) {
                velocity.setVelocity(playerVelocity.add(new Vector3d(0, 1 / 8000D, 0)));
                playerVelocity = velocity.getVelocity();
                event.markForReEncode(true);
            }

            player.sendTransaction();
            addPlayerKnockback(entityId, player.lastTransactionSent.get(), new Vec3d(playerVelocity.getX(), playerVelocity.getY(), playerVelocity.getZ()));
            event.getTasksAfterSend().add(player::sendTransaction);
        }
    }

    @NotNull
    public Pair<VelocityUpdate, Vec3d> getFutureKnockback() {
        if (!firstBreadMap.isEmpty()) {
            VelocityUpdate data = firstBreadMap.peek();
            return new Pair<>(data, data != null ? data.vector : null);
        }

        if (!lastKnockbackKnownTaken.isEmpty()) {
            VelocityUpdate data = lastKnockbackKnownTaken.peek();
            return new Pair<>(data, data != null ? data.vector : null);
        }

        if (player.firstBreadKB != null && player.likelyKB == null) {
            VelocityUpdate data = player.firstBreadKB;
            return new Pair<>(data, data.vector.clone());
        } else if (player.likelyKB != null) {
            VelocityUpdate data = player.likelyKB;
            return new Pair<>(data, data.vector.clone());
        }
        return new Pair<>(null, null);
    }

    private void addPlayerKnockback(int entityID, int breadOne, Vec3d knockback) {
        firstBreadMap.add(new VelocityUpdate(entityID, breadOne, player.getSetbackTeleportUtil().isSendingSetback, knockback));
    }

    public VelocityUpdate calculateRequiredKB(int entityID, int transaction, boolean isJustTesting) {
        tickKnockback(transaction);

        VelocityUpdate returnLastKB = null;
        for (VelocityUpdate data : lastKnockbackKnownTaken) {
            if (data.entityID == entityID)
                returnLastKB = data;
        }

        if (!isJustTesting) {
            lastKnockbackKnownTaken.clear();
        }
        return returnLastKB;
    }

    private void tickKnockback(int transactionID) {
        firstBreadOnlyKnockback = null;
        if (firstBreadMap.isEmpty()) return;
        VelocityUpdate data = firstBreadMap.peek();
        while (data != null) {
            if (data.transaction == transactionID) {
                firstBreadOnlyKnockback = new VelocityUpdate(data.entityID, data.transaction, data.isSetback, data.vector);

                break;
            } else if (data.transaction < transactionID) {
                if (firstBreadOnlyKnockback != null) {
                    lastKnockbackKnownTaken.add(new VelocityUpdate(data.entityID, data.transaction, data.vector, data.isSetback, data.offset));
                } else {
                    lastKnockbackKnownTaken.add(new VelocityUpdate(data.entityID, data.transaction, data.isSetback, data.vector));
                }
                firstBreadOnlyKnockback = null;
                firstBreadMap.poll();
                data = firstBreadMap.peek();
            } else {
                break;
            }
        }
    }

    public void forceExempt() {
        if (player.firstBreadKB != null) {
            player.firstBreadKB.offset = 0;
        }

        if (player.likelyKB != null) {
            player.likelyKB.offset = 0;
        }
    }

    public void setPointThree(boolean isPointThree) {
        knockbackPointThree = knockbackPointThree || isPointThree;
    }

    public void handlePredictionAnalysis(double offset) {
        if (player.firstBreadKB != null) {
            player.firstBreadKB.offset = Math.min(player.firstBreadKB.offset, offset);
        }

        if (player.likelyKB != null) {
            player.likelyKB.offset = Math.min(player.likelyKB.offset, offset);
        }
    }

    @Override
    public void onPredictionComplete(PredictionComplete predictionComplete) {
        double offset = predictionComplete.getOffset();
        if (!predictionComplete.isChecked() || predictionComplete.getData().isTeleport()) {
            forceExempt();
            return;
        }

        boolean wasZero = knockbackPointThree;
        knockbackPointThree = false;

        if (player.likelyKB == null && player.firstBreadKB == null) {
            return;
        }

        if (player.predictedVelocity.isFirstBreadKb()) {
            firstBreadOnlyKnockback = null;
            firstBreadMap.poll();
        }

        if (wasZero || player.predictedVelocity.isKnockback()) {
            if (player.firstBreadKB != null) {
                player.firstBreadKB.offset = Math.min(player.firstBreadKB.offset, offset);
            }

            if (player.likelyKB != null) {
                player.likelyKB.offset = Math.min(player.likelyKB.offset, offset);
            }
        }

        if (EntityTypes.isTypeInstanceOf(player.clientEntities.getSelf().getType(), EntityTypes.CAMEL)) return;

        if (player.likelyKB != null) {
            final double offsetKnockBack = player.likelyKB.offset;
            if (offsetKnockBack > offsetToFlag) {
                if (tempFixedSync && Yuki.getInstance().getPacketEventsManager().getServerVersion().isNewerThan(ServerVersion.V_1_17) && offsetKnockBack > 0.28 && offsetKnockBack < 0.3 && player.getDeltaXZ() < 8) {
                    return;
                }

                threshold = Math.min(threshold + offsetKnockBack, ceiling);
                if (player.likelyKB.isSetback) {
                    player.getSetbackTeleportUtil().executeViolationSetback();
                } else if (reportViolation(offsetKnockBack == Integer.MAX_VALUE ? "ignored knockback"
                        : "o= " + formatOffset(offsetKnockBack)
                        + "\ns= " + (offsetKnockBack >= immediate || threshold >= maxAdv)
                        + "\nv= " + player.likelyKB.isSetback
                        + "\nk= " + player.predictedVelocity.isKnockback())) {
                    if (offsetKnockBack >= immediate || threshold >= maxAdv) {
                        applySetbackIfOverThreshold();
                    }
                } else {
                    decayViolations();
                }
            } else if (threshold > 0.05) {
                threshold *= multiplier;
            }
        }
    }

    public boolean shouldIgnoreForPrediction(MovementFrame data) {
        if (data.isKnockback() && data.isFirstBreadKb()) {
            return player.firstBreadKB.offset > offsetToFlag;
        }
        return false;
    }

    public boolean wouldFlag() {
        return (player.likelyKB != null && player.likelyKB.offset > offsetToFlag) || (player.firstBreadKB != null && player.firstBreadKB.offset > offsetToFlag);
    }

    public VelocityUpdate calculateFirstBreadKnockBack(int entityID, int transaction) {
        tickKnockback(transaction);
        if (firstBreadOnlyKnockback != null && firstBreadOnlyKnockback.entityID == entityID)
            return firstBreadOnlyKnockback;
        return null;
    }

    @Override
    public void reload() {
        super.reload();
        final String strictness = getConfig().getStringElse("VelocityIgnore.strictness", "balanced");
        // offsetToFlag: maximum tolerated knockback reduction, as a linear offset.
        // Horizontal knockback magnitude is ~0.4 for a normal hit and ~0.87 for a sprint hit:
        //   balanced 0.01  -> detects reductions of 2.5% or more on normal knockback (i.e. 97.5% velocity)
        //   lenient  0.02  -> detects reductions of 5% or more on normal knockback (90% velocity, reliably)
        //   strict   0.0001 -> highest sensitivity; requires a complete uncertainty model, false positives
        //                      are the operator's own risk
        offsetToFlag = switch (strictness) {
            case "strict" -> 0.0001;
            case "lenient" -> 0.02;
            case "chaos" -> 0.70;
            default -> 0.01;
        };
        maxAdv = switch (strictness) {
            case "strict" -> 1;
            case "lenient" -> 3;
            case "chaos" -> 8;
            default -> 2;
        };
        immediate = switch (strictness) {
            case "strict" -> 0.02;
            case "lenient" -> 0.05;
            case "chaos" -> 0.95;
            default -> 0.03;
        };
        multiplier = switch (strictness) {
            case "strict" -> 0.9985;
            case "lenient" -> 0.9995;
            case "chaos" -> 0.99995;
            default -> 0.999;
        };
        ceiling = switch (strictness) {
            case "strict" -> 1;
            case "lenient" -> 3.5;
            case "chaos" -> 8;
            default -> 2.5;
        };
        tempFixedSync = getConfig().getBooleanElse(getConfigName() + ".temp-fixed-sync", false);
    }
}
