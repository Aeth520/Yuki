package cn.aeth520.yuki.check.movement.sprint;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.PostPredictionCheck;
import cn.aeth520.yuki.check.util.exempts.types.ExemptType;
import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.util.update.PredictionComplete;

import com.github.retrooper.packetevents.protocol.player.ClientVersion;

import static com.github.retrooper.packetevents.protocol.potion.PotionTypes.BLINDNESS;

/**
 * Sprinting while blinded.
 * <p>
 * A vanilla client clears the sprinting flag inside {@code LivingEntity#aiStep} on every tick
 * while the blindness effect is active, so a legitimate player cannot stay sprinting for the
 * whole duration. Several consecutive ticks of {@code isSprinting == true} mean the client
 * skipped that state constraint, a common way to keep sprint speed while blinded.
 * <p>
 * Complements {@link cn.aeth520.yuki.check.movement.noslow.NoSlowBlindness}: NoSlowBlindness
 * covers versions before 1.17 only, this check takes over from 1.17, so together they cover
 * every version without counting the same behaviour twice.
 * <p>
 * False-positive resistance: for the first tick or two after blindness starts the client has
 * not yet cleared sprinting and movement packets may still be in flight, so a violation needs
 * several consecutive ticks and any non-matching tick resets the counter.
 */
@CheckData(
        name = "SprintBlindness",
        type = CheckType.SPRINT,
        configName = "SprintBlindness",
        description = "Started sprinting while having blindness",
        setback = 5,
        experimental = true
)
public final class SprintBlindness extends Check implements PostPredictionCheck {
    /** Consecutive matching ticks required before the state change counts as real. */
    private int minTicks = 3;

    /** Minimum interval between flags in milliseconds, so one ongoing behaviour cannot flood VL. */
    private long flagIntervalMs = 500L;

    /** Current number of consecutive matching ticks. */
    private int sprintTicks;

    private long lastFlag;

    public SprintBlindness(PlayerSession player) {
        super(player);
    }

    @Override
    public void onPredictionComplete(PredictionComplete predictionComplete) {
        // NoSlowBlindness owns versions before 1.17; deferring avoids double-counting the same behaviour.
        if (player.getClientVersion().isOlderThan(ClientVersion.V_1_17)) return;
        if (!predictionComplete.isChecked()) return;
        if (predictionComplete.getData().isTeleport()) return;
        if (player.getSetbackTeleportUtil().shouldBlockMovement()) return;
        // State is not yet synchronised during the short window after a respawn or teleport.
        if (player.getRespawnTick() < 60L) return;
        if (isExempt(ExemptType.TELEPORT, ExemptType.SERVER_SENT_PULLBACK,
                ExemptType.SERVER_SENT_ROTATE, ExemptType.CLIENT_ANTICHEAT)) return;

        final boolean blind = player.clientEntities.getSelf().hasPotionEffect(BLINDNESS);

        if (!blind || !player.isSprinting) {
            sprintTicks = 0;
            decayBufferOrViolations();
            return;
        }

        if (++sprintTicks <= minTicks) return;

        // Sprinting while blinded lasts many ticks; throttling by interval keeps one ongoing behaviour from flooding VL.
        if (time() - lastFlag < flagIntervalMs) return;

        if (reportAndSetback("ticks= " + sprintTicks)) {
            lastFlag = time();
            sprintTicks = 0;
        }
    }

    @Override
    public void reload() {
        super.reload();
        minTicks = Math.max(0, getConfig().getIntElse(getConfigName() + ".min-ticks", 3));
        flagIntervalMs = Math.max(0L, getConfig().getLongElse(getConfigName() + ".flag-interval-ms", 500L));
    }
}
