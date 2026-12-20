package cn.aeth520.yuki.check.combat.autoblock;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.PacketCheck;
import cn.aeth520.yuki.check.util.exempts.types.ExemptType;
import cn.aeth520.yuki.math.MathUtil;
import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.util.lists.EvictingList;

import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientPlayerFlying;

import java.util.ArrayList;
import java.util.List;

/**
 * Blocking state that toggles on a tick the client never sent a use-item for.
 */
@CheckData(
        name = "AutoblockTickChange",
        type = CheckType.AUTOBLOCK,
        configName = "AutoblockTickChange",
        description = "Blocking state that toggles on a tick the client never sent a use-item for",
        decay = 0.75,
        experimental = true
)
public final class AutoblockTickChange extends Check implements PacketCheck {
    private final EvictingList<Double> sample = new EvictingList<>(5);
    private final List<Long> attackIntervals = new ArrayList<>();
    private double uses;
    private long lastAttackTime = 0L;
    private long lastUseItemTime = 0L;

    public AutoblockTickChange(PlayerSession player) {
        super(player);
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (WrapperPlayClientPlayerFlying.isFlying(event.getPacketType())) {
            if (isExempt(ExemptType.CLIENT_ANTICHEAT, ExemptType.CLIENT_VERSION)
                    || player.canSkipTicksPreVia()) return;

            if (player.hasAttackedSince(50L)) {
                if (player.isAttacking()) {
                    if (lastAttackTime != 0 && lastUseItemTime != 0) {
                        long timeDifference = lastAttackTime - lastUseItemTime;
                        if (timeDifference <= 50L) {
                            if (reportViolation("(Change)\ndiff= " + timeDifference)) {
                                player.mitigateDamage();
                            }
                        }
                    }
                    lastAttackTime = time();
                }

                if (player.packetState.isSlowedByUsingItem()) {
                    sample.add(uses++);
                    if (sample.isFull()) {
                        double std = MathUtil.stdDev(sample);
                        if (std > 0.5) {
                            if (reportViolation("(Change#2)\nstd= " + std)) {
                                player.mitigateDamage();
                            }
                        }
                        lastUseItemTime = time();
                    }

                    if (lastAttackTime != 0L) {
                        long currentTime = time();
                        if (currentTime - lastAttackTime >= 50L) {
                            long interval = currentTime - lastAttackTime;
                            attackIntervals.add(interval);
                        }
                    }

                    if (attackIntervals.size() > 3) {
                        long diff = attackIntervals.get(attackIntervals.size() - 1) - attackIntervals.get(attackIntervals.size() - 2);
                        if (Math.abs(diff) > 50L) {
                            if (reportViolation("(Change#3)\ndif= " + Math.abs(diff))) {
                                player.mitigateDamage();
                            }
                        }

                    } else {
                        sample.clear();
                    }
                }
            }
        }
    }
}
