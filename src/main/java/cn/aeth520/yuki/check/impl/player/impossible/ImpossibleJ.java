package cn.aeth520.yuki.check.impl.player.impossible;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.PacketCheck;
import cn.aeth520.yuki.check.util.exempts.types.ExemptType;
import cn.aeth520.yuki.player.PlayerData;
import cn.aeth520.yuki.math.MathUtil;
import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientPlayerFlying;

@CheckData(name = "ImpossibleJ (GCD)", configName = "ImpossibleJ", description = "Checks for small GCD in y coordinates.", type = CheckType.IMPOSSIBLE, experimental = true)
public final class ImpossibleJ extends Check implements PacketCheck {
    public ImpossibleJ(PlayerData player) {
        super(player);
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (WrapperPlayClientPlayerFlying.isFlying(event.getPacketType())) {
            if (isExempt(ExemptType.TELEPORT, ExemptType.RESPAWN, ExemptType.SERVER_VERSION)) {
                return;
            }

            final double gcd = MathUtil.gcd_eac(player.y, player.lastY);

            if (String.valueOf(gcd).contains("E")) {
                if (flagAndAlert("gcd= " + gcd)) {
                    event.setCancelled(true);
                    player.onPacketCancel();
                    player.getSetbackTeleportUtil().executeViolationSetback();
                }
            }
        }
    }
}