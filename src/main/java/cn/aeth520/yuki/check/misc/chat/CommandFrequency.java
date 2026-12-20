package cn.aeth520.yuki.check.misc.chat;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.PacketCheck;
import cn.aeth520.yuki.check.util.exempts.types.ExemptType;
import cn.aeth520.yuki.player.PlayerSession;

import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientChatCommand;

/**
 * Chat Command Frequency.
 */
@CheckData(
        name = "CommandFrequency",
        type = CheckType.CHAT,
        configName = "CommandFrequency",
        description = "Chat Command Frequency"
)
public final class CommandFrequency extends Check implements PacketCheck {
    private long minInterval;
    private long lastCommandTime = -1L;

    public CommandFrequency(PlayerSession player) {
        super(player);
    }

    @Override
    public void reload() {
        super.reload();
        this.minInterval = getConfig().getIntElse(getConfigName() + ".min-interval", 100);
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (event.getPacketType() != PacketType.Play.Client.CHAT_COMMAND) return;

        if (isExempt(ExemptType.TELEPORT)) return;

        final long now = System.currentTimeMillis();

        if (lastCommandTime != -1L) {
            final long diff = now - lastCommandTime;

            if (diff < minInterval) {
                if (reportViolation("interval= " + diff + "ms")) {
                    event.setCancelled(true);
                    player.onPacketCancel();
                }
            } else {
                decayBufferOrViolations();
            }
        }

        lastCommandTime = now;
    }
}
