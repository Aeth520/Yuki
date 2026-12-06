package cn.aetheris.yuki.check.impl.player.timer;

import cn.aetheris.yuki.api.enums.CheckType;
import cn.aetheris.yuki.check.Check;
import cn.aetheris.yuki.check.CheckData;
import cn.aetheris.yuki.check.type.PacketCheck;
import cn.aetheris.yuki.check.type.PostPredictionCheck;
import cn.aetheris.yuki.check.util.exempts.types.ExemptType;
import cn.aetheris.yuki.player.PlayerData;
import cn.aetheris.yuki.util.update.PredictionComplete;
import com.github.retrooper.packetevents.event.PacketReceiveEvent;

/**
 * 负计时器检测（计时倒退）。
 * <p>
 * 正常的计时作弊是让客户端"跑得更快"，本检查针对的是相反方向：
 * 客户端故意把移动包发得比 50ms 的客户端 tick 更慢，使服务端累计的移动包数量落后于真实时间。
 * 这样一来后续再突然加速时，累计的余额（balance）仍然安全，从而绕过常规的计时检测。
 * <p>
 * 实现要点：以真实时间作为余额的锚点，每个 tick 包给余额 +50ms；
 * 若余额比"玩家已知时钟 - 允许漂移"还落后，说明客户端在拖慢发包。
 * 由于无法在收到包时判断玩家是否处于稳定 tick，检测放到预测完成之后执行，
 * 并在不确定窗口（lastPointThree）或预测未完成时把余额重置回当前时间。
 */
@CheckData(name = "NegativeTimer",
        configName = "NegativeTimer",
        description = "Sent movement packets slower than the expected client tick rate",
        type = CheckType.TIMER,
        setback = -1,
        experimental = true)
public final class NegativeTimer extends Check implements PacketCheck, PostPredictionCheck {

    /** 允许的时钟漂移（纳秒）。默认 1200ms，是正向计时检查的 10 倍，避免正常抖动误判。 */
    private long clockDrift = (long) (1200.0 * 1e6);

    /** 累计余额（纳秒）。 */
    private long timerBalanceRealTime;

    /** 玩家侧已知的时钟下限（纳秒）。 */
    private long lastMovementPlayerClock = (long) (System.nanoTime() - 6e10);

    /** 是否在事务包之后收到了移动包。 */
    private boolean hasGottenMovementAfterTransaction;

    private long lastFlag;

    public NegativeTimer(PlayerData player) {
        super(player);
        this.timerBalanceRealTime = System.nanoTime() + clockDrift;
    }

    @Override
    public void onPacketReceive(final PacketReceiveEvent event) {
        if (isExempt(ExemptType.CLIENT_ANTICHEAT)) return;

        // 用事务包校准玩家侧时钟，避免把网络抖动当成计时异常
        if (hasGottenMovementAfterTransaction && isTransaction(event.getPacketType())) {
            lastMovementPlayerClock = player.getPlayerClockAtLeast();
            hasGottenMovementAfterTransaction = false;
        }

        if (!isTickPacket(event.getPacketType())) return;

        hasGottenMovementAfterTransaction = true;
        timerBalanceRealTime += (long) 50e6;
    }

    @Override
    public void onPredictionComplete(final PredictionComplete predictionComplete) {
        // 无法确定玩家是否在稳定 tick（0.03 不确定窗口内）或预测未完成时，重置余额
        if (player.uncertaintyHandler.lastPointThree.hasOccurredSince(2) || !predictionComplete.isChecked()) {
            timerBalanceRealTime = System.nanoTime() + clockDrift;
            return;
        }

        if (timerBalanceRealTime < lastMovementPlayerClock - clockDrift) {
            final long lostMS = (System.nanoTime() - timerBalanceRealTime) / 1_000_000L;

            if (time() - lastFlag < 1000L) return;

            if (flagAndAlert("lost= " + lostMS + "ms")) {
                lastFlag = time();
                if (isAboveSetbackVl()) {
                    player.getSetbackTeleportUtil().executeNonSimulatingSetback();
                }
            }

            // 只补偿一个 tick，避免一次异常把余额推到未来导致连锁误判
            timerBalanceRealTime += (long) 50e6;
        }
    }

    @Override
    public void reload() {
        super.reload();
        clockDrift = (long) (getConfig().getDoubleElse(getConfigName() + ".drift", 1200.0) * 1e6);
    }
}
