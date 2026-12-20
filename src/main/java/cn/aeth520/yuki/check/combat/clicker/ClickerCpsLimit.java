package cn.aeth520.yuki.check.combat.clicker;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.PacketCheck;
import cn.aeth520.yuki.check.util.exempts.types.ExemptType;
import cn.aeth520.yuki.player.PlayerSession;

import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;

/**
 * Check for high cps.
 */
@CheckData(
        name = "ClickerCpsLimit",
        type = CheckType.AUTOCLICKER,
        configName = "ClickerCpsLimit",
        description = "Check for high cps",
        decay = 0.54
)
public final class ClickerCpsLimit extends Check implements PacketCheck {
    private long lastFlag;
    private boolean shouldCancel;
    private int leftCpsMax;

    public ClickerCpsLimit(PlayerSession player) {
        super(player);
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (event.getPacketType() != PacketType.Play.Client.ANIMATION) {
            return;
        }

        if (isExempt(ExemptType.LAGGING)) {
            return;
        }

        int cps = player.getCps();
        if (cps <= leftCpsMax) {
            decayBufferOrViolations();
            return;
        }

        if (time() - lastFlag < 1000L) {
            return;
        }
        if (reportViolation("cps= " + cps)) {
            lastFlag = time();
            if (shouldCancel) {
                event.setCancelled(true);
                player.onPacketCancel();
                player.mitigateDamage();
            }
        } else {
            decayViolations();
        }
    }

    @Override
    public void reload() {
        super.reload();
        leftCpsMax = getConfig().getIntElse(getConfigName() + ".max-cps", 30);
        shouldCancel = getConfig().getBooleanElse(getConfigName() + ".should-cancel", false);
        if (leftCpsMax < 0) leftCpsMax = Integer.MAX_VALUE;
    }
}
