package cn.aeth520.yuki.check.player.scaffold;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.BlockPlaceCheck;
import cn.aeth520.yuki.check.util.exempts.types.ExemptType;
import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.util.update.BlockPlace;

import com.github.retrooper.packetevents.protocol.player.GameMode;
import com.github.retrooper.packetevents.protocol.world.states.type.StateTypes;

/**
 * Detects instant charging of a respawn anchor.
 * <p>
 * A legitimate player must right-click the placed anchor with glowstone, which always costs a
 * human reaction and input sequence (hotbar switch, aim, click). A cheat client can run the
 * whole place, charge and detonate combo inside a single tick, so a place-to-charge interval
 * below the human reaction floor is a clear machine signature.
 * <p>
 * Pairing happens in {@link #onBlockPlace} because the main block-place path fires on packet
 * receipt, giving the timestamp closest to the client's real action;
 * {@link #onPostFlyingBlockPlace} fires only on the consuming-use path (charging an anchor with
 * glowstone is classified as a consumption by {@code ConsumesBlockPlace}) and runs after the
 * transaction is confirmed, so it serves only as a fallback for placements that take that path
 * exclusively.
 * <p>
 * Both hooks fire for the same placement, so state is cleared immediately after the first
 * successful pairing to avoid double counting.
 */
@CheckData(
        name = "AnchorCharge",
        type = CheckType.SCAFFOLD,
        configName = "AnchorCharge",
        description = "Charging a respawn anchor instantly after placing it",
        setback = 10,
        experimental = true
)
public final class AnchorCharge extends BlockPlaceCheck {
    /** Minimum human reaction time from anchor placement to charge, in milliseconds. */
    private long instantChargeMs = 25L;

    /** Timestamp of the most recent respawn anchor placement; 0 means no anchor awaits pairing. */
    private long lastAnchorPlace = 0L;

    /** Pairing timeout: a charge arriving later than this is not part of the same action. */
    private long pairingWindowMs = 3000L;

    private long lastFlag;

    public AnchorCharge(PlayerSession player) {
        super(player);
    }

    @Override
    public void onBlockPlace(BlockPlace place) {
        if (place.getMaterial() == StateTypes.RESPAWN_ANCHOR) {
            lastAnchorPlace = time();
            return;
        }

        // Main block-place path fires on packet receipt, so its timestamp is the most accurate
        if (place.getMaterial() == StateTypes.GLOWSTONE
                && place.getPlacedAgainstMaterial() == StateTypes.RESPAWN_ANCHOR) {
            checkCharge();
        }
    }

    @Override
    public void onPostFlyingBlockPlace(BlockPlace place) {
        // Fallback: some paths (consuming use, for example) only reach this hook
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
        // Consume the pairing whether or not it flags, so both hooks never score the same action
        lastAnchorPlace = 0L;

        if (delta > pairingWindowMs) return;

        if (delta > instantChargeMs) {
            decayBufferOrViolations();
            return;
        }

        // Throttle sustained combos to one flag per second
        if (time() - lastFlag < 1000L) return;

        if (reportViolation("delta= " + delta + "ms")) {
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
