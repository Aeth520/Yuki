package cn.aeth520.yuki.check.combat.rotation;

import cn.aeth520.yuki.Yuki;
import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.RotationCheck;
import cn.aeth520.yuki.check.util.exempts.types.ExemptType;
import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.protocol.nms.vec.Vec2f;
import cn.aeth520.yuki.util.update.RotationUpdate;

import com.github.retrooper.packetevents.protocol.entity.type.EntityTypes;
import org.bukkit.Bukkit;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Deviated from the predicted rotation route.
 */
@CheckData(
        name = "RotationPathDeviation",
        type = CheckType.AIM,
        configName = "RotationPathDeviation",
        description = "Deviated from the predicted rotation route",
        decay = 0.75,
        setback = 6
)
public final class RotationPathDeviation extends Check implements RotationCheck {
    private static final int SAMPLE_SIZE = 100;
    private static final int PATTERN_LENGTH = 3;
    private final List<Vec2f> sample = new ArrayList<>(SAMPLE_SIZE);
    private double pathOffsetBuffer;

    public RotationPathDeviation(PlayerSession player) {
        super(player);
    }

    @Override
    public void process(@NotNull RotationUpdate update) {
        if (!player.hasAttackedSince(600L) || isExempt(
                ExemptType.TELEPORT,
                ExemptType.SERVER_SENT_PULLBACK,
                ExemptType.SERVER_SENT_ROTATE,
                ExemptType.ELYTRA_FLYING,
                ExemptType.VEHICLE)) {
            sample.clear();
            return;
        }

        // Compare the target entity instance against the tracked instance, never against a type
        // constant: an entity is always unequal to EntityTypes.PLAYER, so any target would clear
        // the sample and the 100-sample buffer could never fill.
        if (player.getTarget() != null && (player.getTarget().getType() != EntityTypes.PLAYER || player.getTarget() != player.getLastTarget())) {
            sample.clear();
            return;
        }

        sample.add(new Vec2f(update.getProcessor().getDeltaYaw(), update.getProcessor().getDeltaPitch()));
        if (sample.size() < SAMPLE_SIZE) {
            return;
        }

        boolean flagged = false;
        int filterCount = 0;
        List<Vec2f> patterns = new ArrayList<>();
        for (int i = 1; i < SAMPLE_SIZE; i++) {
            Vec2f prev = sample.get(i - 1);
            Vec2f curr = sample.get(i);
            float absX = Math.abs(curr.getX());
            float diff = Math.abs(Math.abs(curr.getX()) - Math.abs(prev.getY()));
            if (absX > 1.0 && diff < 1e-4) {
                if (++filterCount > 3 && buffer++ >= 3) {
                    flagged = reportViolation("(Filter)\np= " + diff);
                    if (flagged) {
                        player.mitigateDamage();
                        decayBufferOrViolations();
                        Bukkit.getScheduler().runTaskLaterAsynchronously(Yuki.getInstance(), (Runnable) player::mitigateDamage, 40L);
                    }
                }
            }
            if (!flagged) {
                if (i <= SAMPLE_SIZE - PATTERN_LENGTH) {
                    for (int j = i + PATTERN_LENGTH; j <= SAMPLE_SIZE - PATTERN_LENGTH; j++) {
                        for (int k = 0; k < PATTERN_LENGTH; k++) {
                            Vec2f a = sample.get(i + k);
                            Vec2f b = sample.get(j + k);
                            if (Objects.equals(a, b) && !patterns.contains(a)) {
                                patterns.add(a);
                            }
                        }
                    }
                }
            }
        }

        if (!flagged) {
            for (Vec2f vec : patterns) {
                float x = Math.abs(vec.getX());
                float y = Math.abs(vec.getY());
                if ((x > 1.0 || y > 1.0) && x > 0.26 && y > 0.26) {
                    if (pathOffsetBuffer++ > 6) {
                        if (reportViolation("(Offset)\np= " + vec)) {
                            player.mitigateDamage();
                            decayBufferOrViolations();

                            Bukkit.getScheduler().runTaskLaterAsynchronously(Yuki.getInstance(), (Runnable) player::mitigateDamage, 40L);
                        }
                        break;
                    }
                }
            }
        }

        if (!flagged) {
            pathOffsetBuffer = Math.max(0, pathOffsetBuffer - getDecay());
            if (pathOffsetBuffer == 0) decayViolations();
        }
        sample.clear();
    }
}
