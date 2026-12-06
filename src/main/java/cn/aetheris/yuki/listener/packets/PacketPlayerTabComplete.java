package cn.aetheris.yuki.listener.packets;

import cn.aetheris.yuki.PluginLoader;
import cn.aetheris.yuki.listener.packets.abstracts.AbstractPacketListener;
import com.github.retrooper.packetevents.event.PacketListenerPriority;
import com.github.retrooper.packetevents.event.PacketSendEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerTabComplete;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.LinkedList;
import java.util.List;

/**
 * 过滤服务端下发的 TAB_COMPLETE 补全结果，避免玩家通过补全列表枚举出反作弊命令。
 *
 * <p>注意：本类只处理 TAB_COMPLETE 响应包。客户端命令树（DECLARE_COMMANDS）中的命令名
 * 由 {@code PacketServerDeclareCommands} 负责隐藏——只有从命令树里删掉节点，
 * 客户端才不会在输入 "/" 时自动补出插件命令。</p>
 */
public final class PacketPlayerTabComplete extends AbstractPacketListener {

    public PacketPlayerTabComplete() {
        super(PacketListenerPriority.LOWEST);
    }

    @Override
    public void onPacketSend(PacketSendEvent event) {
        if (event.getPacketType() != PacketType.Play.Server.TAB_COMPLETE) {
            return;
        }

        final Player player = Bukkit.getPlayer(event.getUser().getUUID());
        if (player == null) {
            return;
        }

        boolean enabled = PluginLoader.INSTANCE.getConfigManager().getConfig()
                .getBooleanElse("function.command-blocker.tab-complete", true);
        if (!enabled || player.hasPermission("yuki.antiplugin")) {
            return;
        }

        final String anticheatName = PluginLoader.INSTANCE.getConfigManager().getConfig()
                .getStringElse("function.command-blocker.plugin-name", "KarhuAC");

        final WrapperPlayServerTabComplete wrapper = new WrapperPlayServerTabComplete(event);
        final List<WrapperPlayServerTabComplete.CommandMatch> matches = wrapper.getCommandMatches();
        if (matches == null || matches.isEmpty()) {
            return;
        }

        final List<WrapperPlayServerTabComplete.CommandMatch> updatedMatches = new LinkedList<>();
        boolean changed = false;

        for (WrapperPlayServerTabComplete.CommandMatch match : matches) {
            String text = match.getText();
            if (text == null || text.isEmpty()) {
                updatedMatches.add(match);
                continue;
            }

            String replaced = text;
            if (text.equalsIgnoreCase("Yuki")) {
                replaced = anticheatName;
            } else if (text.startsWith("/")) {
                replaced = stripHiddenCommands(text);
            }

            if (!replaced.equals(text)) {
                changed = true;
            }
            if (replaced.isEmpty()) {
                continue;
            }
            updatedMatches.add(replaced.equals(text)
                    ? match
                    : new WrapperPlayServerTabComplete.CommandMatch(replaced));
        }

        if (!changed) {
            return;
        }

        wrapper.setCommandMatches(updatedMatches);
        event.setLastUsedWrapper(wrapper);
        event.markForReEncode(true);
    }

    /**
     * 从补全文本里剔除受保护的命令名。只做整段前缀匹配，避免把 "/pluginsomething" 之类的
     * 无关命令一起吃掉。
     */
    private static String stripHiddenCommands(String text) {
        for (String hidden : HIDDEN_COMMANDS) {
            if (text.equalsIgnoreCase(hidden)) {
                return "";
            }
            if (text.toLowerCase().startsWith(hidden.toLowerCase() + " ")) {
                return "";
            }
        }
        return text;
    }

    /** 默认隐藏的命令（不带斜杠）。可由配置追加。 */
    private static final String[] HIDDEN_COMMANDS = {
            "/yuki", "/yk",
            "/plugins", "/pl", "/ver", "/version",
            "/bukkit:plugins", "/bukkit:pl", "/bukkit:version", "/bukkit:ver",
            "/logs", "/verbose"
    };
}
