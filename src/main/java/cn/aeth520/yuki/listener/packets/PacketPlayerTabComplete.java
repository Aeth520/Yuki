package cn.aeth520.yuki.listener.packets;

import cn.aeth520.yuki.PluginLoader;
import cn.aeth520.yuki.listener.packets.abstracts.AbstractPacketListener;

import com.github.retrooper.packetevents.event.PacketListenerPriority;
import com.github.retrooper.packetevents.event.PacketSendEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerTabComplete;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.LinkedList;
import java.util.List;

/**
 * Filters the TAB_COMPLETE results the server sends so a player cannot enumerate anti-cheat
 * commands from the completion list.
 *
 * <p>Note: this class handles only TAB_COMPLETE response packets. Command names in the client
 * command tree (DECLARE_COMMANDS) are hidden by {@code PacketServerDeclareCommands} — only removing
 * the node from that tree stops the client from auto-completing plugin commands as soon as "/" is
 * typed.</p>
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
     * Removes protected command names from a completion text. Matching covers the whole prefix
     * only, so unrelated commands such as "/pluginsomething" survive untouched.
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

    /** Commands hidden by default (without the leading slash). Configuration may extend the set. */
    private static final String[] HIDDEN_COMMANDS = {
            "/yuki", "/yk",
            "/plugins", "/pl", "/ver", "/version",
            "/bukkit:plugins", "/bukkit:pl", "/bukkit:version", "/bukkit:ver",
            "/logs", "/verbose"
    };
}
