package cn.aeth520.yuki.check.player.timer;

import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.player.PlayerData;

import com.github.retrooper.packetevents.event.PacketReceiveEvent;

@CheckData(
        name = "TimerMitigation",
        configName = "TimerMitigation",
        description = "Check for timer",
        decay = 0.75
)
public class TimerMitigation extends TimerBalance {
    long lastFlag;

    private long limitAbuseOverPing;

    public TimerMitigation(PlayerData player) {
        super(player);
    }

    @Override
    public void doCheck(PacketReceiveEvent event) {
        if (player.getSetbackTeleportUtil().shouldBlockMovement() || player.isTeleporting()) {
            timerBalanceRealTime -= (long) 50e6;
            return;
        }
        if (timerBalanceRealTime > System.nanoTime()) {
            if (time() - lastFlag < 500L) {
                return;
            }

            if (!event.isCancelled()) {
                if (reportViolation()) {
                    if (isOverSetbackThreshold()) {
                        player.getSetbackTeleportUtil().executeNonSimulatingSetback();
                    }
                }
            }
            lastFlag = time();

            timerBalanceRealTime -= (long) 50e6;
        }

        limitFallBehind();
    }

    protected void limitFallBehind() {
        long playerClock = lastMovementPlayerClock;
        if (limitAbuseOverPing != -1 && System.nanoTime() - playerClock > limitAbuseOverPing) {
            playerClock = System.nanoTime() - limitAbuseOverPing;
        }
        timerBalanceRealTime = Math.max(timerBalanceRealTime, playerClock - clockDrift);
    }

    @Override
    public void reload() {
        // TimerBalance.reload() owns clockDrift and the per-check ping threshold; skipping it leaves
        // clockDrift at 0, which silently disables every comparison that subtracts it.
        super.reload();
        limitAbuseOverPing = getConfig().getLongElse("mitigates.timer.ping-abuse-limit-threshold", 1000L);
        if (limitAbuseOverPing != -1) {
            limitAbuseOverPing *= (long) 1e6;
        }
    }
}
