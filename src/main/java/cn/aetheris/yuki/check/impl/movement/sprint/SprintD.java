package cn.aetheris.yuki.check.impl.movement.sprint;

import cn.aetheris.yuki.api.enums.CheckType;
import cn.aetheris.yuki.check.Check;
import cn.aetheris.yuki.check.CheckData;
import cn.aetheris.yuki.check.type.PostPredictionCheck;
import cn.aetheris.yuki.check.util.exempts.types.ExemptType;
import cn.aetheris.yuki.player.PlayerData;
import cn.aetheris.yuki.util.update.PredictionComplete;
import com.github.retrooper.packetevents.protocol.player.ClientVersion;

import static com.github.retrooper.packetevents.protocol.potion.PotionTypes.BLINDNESS;

/**
 * 失明状态下保持冲刺。
 * <p>
 * 原版客户端在获得失明效果时会在每个 tick 的 {@code LivingEntity#aiStep} 里清除冲刺状态，
 * 因此正常玩家在失明期间不可能持续处于冲刺。若服务端连续多个 tick 收到
 * {@code isSprinting == true}，说明客户端跳过了这条状态限制——常见的"把失明当减速绕过"手法。
 * <p>
 * 与 {@link cn.aetheris.yuki.check.impl.movement.noslow.NoSlowE} 互补：NoSlowE 只覆盖 1.17 以前的版本，
 * 本检查从 1.17 起接管，两者合起来覆盖全部版本且不会重复计数。
 * <p>
 * 抗误判：失明效果刚生效的那一两个 tick，客户端尚未来得及清除冲刺，且移动包可能仍在途中，
 * 因此要求连续多个 tick 成立才计入违规，任何一次不成立即清零。
 */
@CheckData(name = "SprintD (Blindness)", type = CheckType.SPRINT, configName = "SprintD", setback = 5,
        description = "Started sprinting while having blindness", experimental = true)
public final class SprintD extends Check implements PostPredictionCheck {

    /** 连续成立多少个 tick 才认为不是状态切换的残留。 */
    private int minTicks = 3;

    /** 两次标记之间的最小间隔（毫秒），避免持续行为刷出巨量 VL。 */
    private long flagIntervalMs = 500L;

    /** 当前连续成立的 tick 数。 */
    private int sprintTicks;

    private long lastFlag;

    public SprintD(PlayerData player) {
        super(player);
    }

    @Override
    public void onPredictionComplete(final PredictionComplete predictionComplete) {
        // 1.17 以前由 NoSlowE 负责，避免同一行为被两组检查重复计数
        if (player.getClientVersion().isOlderThan(ClientVersion.V_1_17)) return;
        if (!predictionComplete.isChecked()) return;
        if (predictionComplete.getData().isTeleport()) return;
        if (player.getSetbackTeleportUtil().shouldBlockMovement()) return;
        // 重生/传送后的短暂窗口内状态尚未同步
        if (player.getRespawnTick() < 60L) return;
        if (isExempt(ExemptType.TELEPORT, ExemptType.SERVER_SENT_PULLBACK,
                ExemptType.SERVER_SENT_ROTATE, ExemptType.CLIENT_ANTICHEAT)) return;

        final boolean blind = player.compensatedEntities.getSelf().hasPotionEffect(BLINDNESS);

        if (!blind || !player.isSprinting) {
            sprintTicks = 0;
            rewardBufferAndVL();
            return;
        }

        if (++sprintTicks <= minTicks) return;

        // 失明期间冲刺会持续很多 tick，按间隔节流，避免一个持续行为刷出巨量 VL
        if (time() - lastFlag < flagIntervalMs) return;

        if (flagAndAlertWithSetback("ticks= " + sprintTicks)) {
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
