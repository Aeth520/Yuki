package cn.aeth520.yuki.check.player.crash;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.PacketCheck;
import cn.aeth520.yuki.player.PlayerSession;

import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientTabComplete;

/**
 * Invalid TabComplete.
 */
@CheckData(
        name = "CrashTabComplete",
        type = CheckType.CRASH,
        configName = "CrashTabComplete",
        description = "Invalid TabComplete"
)
public final class CrashTabComplete extends Check implements PacketCheck {
    public CrashTabComplete(PlayerSession player) {
        super(player);
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (event.getPacketType() == PacketType.Play.Client.TAB_COMPLETE) {
            WrapperPlayClientTabComplete wrapper = new WrapperPlayClientTabComplete(event);

            String text = wrapper.getText();

            final int length = text.length();

            if (length > 256) {
                if (shouldModifyPackets()) {
                    alert("l= " + length);
                    event.setCancelled(true);
                    player.onPacketCancel();
                }
                if (buffer++ > 5) {
                    if (reportViolation("(text)\nl= " + length + "\nt= " + text) && shouldModifyPackets()) {
                        buffer = 0;
                        return;
                    }
                } else {
                    decayBufferOrViolations();
                }
            }

            int index;
            if (length > 64 && ((index = text.indexOf(' ')) == -1 || index >= 64)) {
                if (shouldModifyPackets()) {
                    event.setCancelled(true);
                    player.onPacketCancel();
                }
                if (buffer++ > 4)
                    if (reportViolation("(invalid)\nl= " + length)) {
                        buffer = 0;
                        return;
                    }
                decayViolations();
            } else {
                decayBufferOrViolations();
            }
        }
    }
}
