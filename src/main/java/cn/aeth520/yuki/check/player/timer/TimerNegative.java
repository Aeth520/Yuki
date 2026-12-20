package cn.aeth520.yuki.check.player.timer;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.PacketCheck;
import cn.aeth520.yuki.check.type.PostPredictionCheck;
import cn.aeth520.yuki.check.util.exempts.types.ExemptType;
import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.util.update.PredictionComplete;

import com.github.retrooper.packetevents.event.PacketReceiveEvent;

/**
 * Negative timer check (clock regression).
 * <p>
 * A normal timer cheat makes the client "run faster"; this check targets the opposite direction:
 * the client deliberately sends movement packets slower than the 50ms client tick, so the server's
 * accumulated movement packet count falls behind real time.
 * A later burst of speed then leaves the accumulated balance looking safe and slips past regular
 * timer checks.
 * <p>
 * Implementation: real time anchors the balance and every tick packet credits 50ms to it.
 * A balance that lags behind "player clock minus allowed drift" means the client is stalling its
 * packet rate.
 * Whether the player is on a stable tick cannot be decided when the packet arrives, so the check
 * runs after prediction completes and resets the balance to the current time while inside the
 * uncertainty window (lastPointThree) or while prediction is incomplete.
 */
@CheckData(
        name = "TimerNegative",
        type = CheckType.TIMER,
        configName = "TimerNegative",
        description = "Sent movement packets slower than the expected client tick rate",
        setback = -1,
        experimental = true
)
public final class TimerNegative extends Check implements PacketCheck, PostPredictionCheck {
    /** Allowed clock drift (nanoseconds). Defaults to 1200ms, ten times the positive timer check, to avoid false positives from normal jitter. */
    private long clockDrift = (long) (1200.0 * 1e6);

    /** Accumulated balance (nanoseconds). */
    private long timerBalanceRealTime;

    /** Lower bound of the player-side clock (nanoseconds). */
    private long lastMovementPlayerClock = (long) (System.nanoTime() - 6e10);

    /** Whether a movement packet arrived after the transaction packet. */
    private boolean hasGottenMovementAfterTransaction;

    private long lastFlag;

    public TimerNegative(PlayerSession player) {
        super(player);
        this.timerBalanceRealTime = System.nanoTime() + clockDrift;
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (isExempt(ExemptType.CLIENT_ANTICHEAT)) return;

        // Calibrate the player-side clock with the transaction packet so network jitter is not
        // mistaken for a timer anomaly
        if (hasGottenMovementAfterTransaction && isTransaction(event.getPacketType())) {
            lastMovementPlayerClock = player.getPlayerClockAtLeast();
            hasGottenMovementAfterTransaction = false;
        }

        if (!isTickPacket(event.getPacketType())) return;

        hasGottenMovementAfterTransaction = true;
        timerBalanceRealTime += (long) 50e6;
    }

    @Override
    public void onPredictionComplete(PredictionComplete predictionComplete) {
        // Reset the balance when the player cannot be confirmed on a stable tick (inside the 0.03
        // uncertainty window) or when prediction is incomplete
        if (player.uncertaintyWindow.lastPointThree.hasOccurredSince(2) || !predictionComplete.isChecked()) {
            timerBalanceRealTime = System.nanoTime() + clockDrift;
            return;
        }

        if (timerBalanceRealTime < lastMovementPlayerClock - clockDrift) {
            final long lostMS = (System.nanoTime() - timerBalanceRealTime) / 1_000_000L;

            if (time() - lastFlag < 1000L) return;

            if (reportViolation("lost= " + lostMS + "ms")) {
                lastFlag = time();
                if (isOverSetbackThreshold()) {
                    player.getSetbackTeleportUtil().executeNonSimulatingSetback();
                }
            }

            // Credit a single tick only: a full correction would push the balance into the future
            // and chain into further false positives
            timerBalanceRealTime += (long) 50e6;
        }
    }

    @Override
    public void reload() {
        super.reload();
        clockDrift = (long) (getConfig().getDoubleElse(getConfigName() + ".drift", 1200.0) * 1e6);
    }
}
