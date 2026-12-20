package cn.aeth520.yuki.check.player.impossible;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.PacketCheck;
import cn.aeth520.yuki.player.PlayerSession;

import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.player.GameMode;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientPlayerAbilities;

import java.util.StringJoiner;

/**
 * Spoofed Abilities.
 */
@CheckData(
        name = "ImpossibleAbilities",
        type = CheckType.IMPOSSIBLE,
        configName = "ImpossibleAbilities",
        description = "Spoofed Abilities"
)
public final class ImpossibleAbilities extends Check implements PacketCheck {
    public ImpossibleAbilities(PlayerSession player) {
        super(player);
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (event.getPacketType() == PacketType.Play.Client.PLAYER_ABILITIES) {
            WrapperPlayClientPlayerAbilities abilities = new WrapperPlayClientPlayerAbilities(event);

            boolean fly = abilities.isFlying() && !player.isFlying;

            boolean creative = abilities.isInCreativeMode().isPresent()
                    && abilities.isInCreativeMode().get()
                    && !player.gamemode.equals(GameMode.CREATIVE);
            boolean groundSpeed = player.bukkitPlayer != null && abilities.getWalkSpeed().isPresent()
                    && abilities.getWalkSpeed().get() > (player.bukkitPlayer.getWalkSpeed() / 2.F);

            flag:
            {
                boolean flag = fly || creative || groundSpeed;

                if (!flag) break flag;

                StringJoiner joiner = new StringJoiner(" ");

                if (fly) joiner.add("Spoofed Flying");
                if (creative) joiner.add("Spoofed Creative");
                if (groundSpeed) joiner.add("Spoofed GroundSpeed");

                if (buffer++ > 1) {
                    if (reportViolation("t= " + joiner) && shouldModifyPackets())
                        player.onPacketCancel();
                    event.setCancelled(true);
                }
            }
        } else {
            decayBufferOrViolations();
        }
    }
}
