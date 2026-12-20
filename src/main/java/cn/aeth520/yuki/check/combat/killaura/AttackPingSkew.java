package cn.aeth520.yuki.check.combat.killaura;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.PacketCheck;
import cn.aeth520.yuki.check.util.exempts.types.ExemptType;
import cn.aeth520.yuki.state.util.KeyedPair;
import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.util.lists.EvictingList;

import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientPlayerFlying;

/**
 * Attack timing that scales with ping instead of the player reaction time.
 */
@CheckData(
        name = "AttackPingSkew",
        type = CheckType.KILLAURA,
        configName = "AttackPingSkew",
        description = "Attack timing that scales with ping instead of the player reaction time",
        decay = 0.86
)
public final class AttackPingSkew extends Check implements PacketCheck {
    private EvictingList<KeyedPair<Boolean, Boolean>> diffs;
    private int sampleSize = 1600;

    private double minDiff;
    private double minCombatRatio;
    private double minInvalidSamples;

    public AttackPingSkew(PlayerSession player) {
        super(player);
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (!WrapperPlayClientPlayerFlying.isFlying(event.getPacketType())) {
            return;
        }

        if (isExempt(ExemptType.TELEPORT, ExemptType.RESPAWN,
                ExemptType.INVALID_GAMEMODE, ExemptType.FLYING,
                ExemptType.VEHICLE, ExemptType.JOIN)) {
            return;
        }

        if (diffs == null) {
            diffs = new EvictingList<>(sampleSize);
            return;
        }

        long diff = Math.abs(player.getTransactionPing() - player.getKeepAlivePing());
        boolean isInvalid = diff >= minDiff;
        boolean inCombat = player.hasAttackedSince(1200L);
        diffs.add(new KeyedPair<>(isInvalid, inCombat));

        if (diffs.isFull()) {
            check();
            diffs.clear();
        }
    }

    private void check() {
        int totalInvalid = 0;
        int combatInvalid = 0;
        int nonCombatInvalid = 0;

        for (KeyedPair<Boolean, Boolean> sample : diffs) {
            if (!sample.getX()) continue;

            totalInvalid++;
            if (sample.getY()) combatInvalid++;
            else nonCombatInvalid++;
        }

        if (totalInvalid == 0) return;

        double combatRatio = (double) combatInvalid / totalInvalid;

        if (combatRatio > minCombatRatio && combatInvalid >= minInvalidSamples) {
            if (buffer++ > 1) {
                if (reportViolation(
                        "y= " + combatInvalid +
                                "\nx= " + nonCombatInvalid +
                                "\ns= " + totalInvalid
                )) {
                    player.mitigateDamage();
                    if (player.packetState.isSlowedByUsingItem()) {
                        resetPlayerUseItem(player.bukkitPlayer);
                    }
                    diffs = new EvictingList<>(sampleSize);
                }
            } else {
                decayBufferOrViolations();
            }
        }
    }

    @Override
    public void reload() {
        minDiff = getConfig().getDoubleElse(getConfigName() + ".min-diff", 80);
        sampleSize = getConfig().getIntElse(getConfigName() + ".max-sample", 1600);
        minInvalidSamples = getConfig().getDoubleElse(getConfigName() + ".min-invalid-samples", 16);
        minCombatRatio = getConfig().getDoubleElse(getConfigName() + ".min-combat-ratio", 0.9);

        this.diffs = new EvictingList<>(sampleSize);
    }
}
