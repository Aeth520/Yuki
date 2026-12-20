package cn.aeth520.yuki.check.misc.spam;

import cn.aeth520.yuki.api.enums.CheckType;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.type.PacketCheck;
import cn.aeth520.yuki.player.PlayerSession;

import java.util.LinkedList;
import java.util.Queue;

/**
 * Chat message repeated faster than a human can type it.
 */
@CheckData(
        name = "MessageRepetition",
        type = CheckType.SPAM,
        configName = "MessageRepetition",
        description = "Chat message repeated faster than a human can type it",
        experimental = true
)
public final class MessageRepetition extends Check implements PacketCheck {
    public final Queue<Long> messageTimestamps = new LinkedList<>();
    public final Queue<String> messageHistory = new LinkedList<>();
    public boolean cancelEnabled;
    public int cancelVL;
    public int messageHistorySize;
    public int fastThreshold;
    public double similarityThreshold;

    public MessageRepetition(PlayerSession player) {
        super(player);
    }

    @Override
    public void reload() {
        super.reload();
        this.cancelEnabled = getConfig().getBooleanElse(getConfigName() + ".should-cancel", true);
        this.cancelVL = getConfig().getIntElse(getConfigName() + ".threshold.cancel-vl", 5);
        this.similarityThreshold = getConfig().getDoubleElse(getConfigName() + ".threshold.similarity", 0.8);
        this.fastThreshold = getConfig().getIntElse(getConfigName() + ".frequency-detection.fast-threshold", 3);
        this.messageHistorySize = getConfig().getIntElse(getConfigName() + ".history-settings.message-history", 5);
    }
}
