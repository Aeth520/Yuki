package cn.aetheris.yuki.check.impl.player.scaffold;

import cn.aetheris.yuki.api.enums.CheckType;
import cn.aetheris.yuki.check.CheckData;
import cn.aetheris.yuki.check.type.BlockPlaceCheck;
import cn.aetheris.yuki.check.util.exempts.types.ExemptType;
import cn.aetheris.yuki.player.PlayerData;
import cn.aetheris.yuki.util.update.BlockPlace;
import com.github.retrooper.packetevents.protocol.player.GameMode;
import com.github.retrooper.packetevents.protocol.world.states.type.StateTypes;

/**
 * 重生锚即时充能检测。
 * <p>
 * 正常玩家放置重生锚后，需要用萤石右键充能——中间必然存在一段人为的反应与操作时间
 * （切换物品栏、瞄准、点击）。作弊客户端可以在同一 tick 内完成「放锚 → 充能 → 引爆」的连招，
 * 因此「放锚到充能的间隔短于人类反应下限」是明确的机器特征。
 * <p>
 * 配对逻辑在 {@link #onBlockPlace} 里完成，因为方块放置主路径在收到数据包时就会回调，
 * 时间戳最接近客户端真实操作时刻；{@link #onPostFlyingBlockPlace} 只在「消耗型使用」路径
 * 才会被回调（放萤石给锚充能会被 {@code ConsumesBlockPlace} 判定为消耗），且回调时机晚于
 * 事务确认，所以仅作为兜底，避免漏掉只走该路径的情况。
 * <p>
 * 两个钩子对同一次放置都会触发，因此第一次配对成功后立即清空状态，避免重复计数。
 */
@CheckData(name = "AutoAnchorA (Instant)",
        configName = "AutoAnchorA",
        description = "Charging a respawn anchor instantly after placing it",
        type = CheckType.SCAFFOLD,
        setback = 10,
        experimental = true)
public final class AutoAnchorA extends BlockPlaceCheck {

    /** 放锚到充能的最短人类反应时间（毫秒）。 */
    private long instantChargeMs = 25L;

    /** 最近一次放置重生锚的时间戳，0 表示没有待配对的锚。 */
    private long lastAnchorPlace = 0L;

    /** 配对超时：超过这个时间仍未充能就认为不是同一组操作。 */
    private long pairingWindowMs = 3000L;

    private long lastFlag;

    public AutoAnchorA(PlayerData player) {
        super(player);
    }

    @Override
    public void onBlockPlace(final BlockPlace place) {
        if (place.getMaterial() == StateTypes.RESPAWN_ANCHOR) {
            lastAnchorPlace = time();
            return;
        }

        // 方块放置主路径在收包时回调，时间戳最准
        if (place.getMaterial() == StateTypes.GLOWSTONE
                && place.getPlacedAgainstMaterial() == StateTypes.RESPAWN_ANCHOR) {
            checkCharge();
        }
    }

    @Override
    public void onPostFlyingBlockPlace(final BlockPlace place) {
        // 兜底：某些路径（例如消耗型使用）只会走到这里
        if (place.getMaterial() != StateTypes.GLOWSTONE) return;
        if (place.getPlacedAgainstMaterial() != StateTypes.RESPAWN_ANCHOR) return;
        checkCharge();
    }

    private void checkCharge() {
        if (lastAnchorPlace == 0L) return;

        if (isExempt(ExemptType.TELEPORT, ExemptType.CLIENT_ANTICHEAT, ExemptType.JOIN)) return;
        if (player.gamemode == GameMode.CREATIVE || player.gamemode == GameMode.SPECTATOR) return;
        if (player.getSetbackTeleportUtil().shouldBlockMovement()) return;

        final long delta = time() - lastAnchorPlace;
        // 无论是否命中都要消费掉这次配对，避免同一组操作被两个钩子各算一次
        lastAnchorPlace = 0L;

        if (delta > pairingWindowMs) return;

        if (delta > instantChargeMs) {
            rewardBufferAndVL();
            return;
        }

        // 持续连招时按 1s 节流
        if (time() - lastFlag < 1000L) return;

        if (flagAndAlert("delta= " + delta + "ms")) {
            lastFlag = time();
            if (shouldCancel()) {
                player.mitigateDamage();
            }
        }
    }

    @Override
    public void reload() {
        super.reload();
        instantChargeMs = Math.max(0L, getConfig().getLongElse(getConfigName() + ".instant-charge-ms", 25L));
        pairingWindowMs = Math.max(1L, getConfig().getLongElse(getConfigName() + ".pairing-window-ms", 3000L));
    }
}
