package cn.aeth520.yuki.listener.packets;

import cn.aeth520.yuki.PluginLoader;
import cn.aeth520.yuki.listener.packets.abstracts.AbstractPacketListener;

import com.github.retrooper.packetevents.event.PacketListenerPriority;
import com.github.retrooper.packetevents.event.PacketSendEvent;
import com.github.retrooper.packetevents.protocol.chat.Node;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerDeclareCommands;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

/**
 * Removes the anti-cheat's own command nodes from the server-sent DECLARE_COMMANDS tree.
 *
 * <p>The client builds its "/" completion list from this tree, so filtering TAB_COMPLETE
 * responses alone cannot hide a command name; the nodes themselves must be taken out of the
 * tree. Only literal command nodes are removed, leaving other plugins and vanilla commands
 * untouched.</p>
 *
 * <p>Versions below 1.13 have no DECLARE_COMMANDS packet, so this listener never fires there.</p>
 */
public final class PacketServerDeclareCommands extends AbstractPacketListener {
    public PacketServerDeclareCommands() {
        super(PacketListenerPriority.LOWEST);
    }

    @Override
    public void onPacketSend(PacketSendEvent event) {
        if (event.getPacketType() != PacketType.Play.Server.DECLARE_COMMANDS) {
            return;
        }

        final boolean enabled = PluginLoader.INSTANCE.getConfigManager().getConfig()
                .getBooleanElse("function.command-blocker.hide-declare-commands", true);
        if (!enabled) {
            return;
        }

        if (event.getUser().getUUID() != null && BukkitPermissionCheck.hasBypass(event)) {
            return;
        }

        final WrapperPlayServerDeclareCommands wrapper = new WrapperPlayServerDeclareCommands(event);
        final List<Node> nodes = wrapper.getNodes();
        if (nodes == null || nodes.isEmpty()) {
            return;
        }

        final Set<String> hidden = hiddenNames();
        if (hidden.isEmpty()) {
            return;
        }

        // Mark the literal nodes to drop. Only top-level literals are considered; argument
        // nodes are left alone.
        final boolean[] removed = new boolean[nodes.size()];
        boolean anyRemoved = false;
        for (int i = 0; i < nodes.size(); i++) {
            final Node node = nodes.get(i);
            if ((node.getFlags() & Node.TYPE_MASK) != Node.TYPE_LITERAL) {
                continue;
            }
            final Optional<String> name = node.getName();
            if (name.isEmpty()) {
                continue;
            }
            if (hidden.contains(name.get().toLowerCase(Locale.ROOT))) {
                removed[i] = true;
                anyRemoved = true;
            }
        }

        if (!anyRemoved) {
            return;
        }

        // Old node index -> new node index
        final int[] remap = new int[nodes.size()];
        int cursor = 0;
        for (int i = 0; i < nodes.size(); i++) {
            remap[i] = removed[i] ? -1 : cursor++;
        }

        final List<Node> rebuilt = new ArrayList<>(cursor);
        for (int i = 0; i < nodes.size(); i++) {
            if (removed[i]) {
                continue;
            }
            final Node node = nodes.get(i);

            final List<Integer> children = node.getChildren();
            if (children != null && !children.isEmpty()) {
                final List<Integer> newChildren = new ArrayList<>(children.size());
                for (Integer child : children) {
                    if (child == null || child < 0 || child >= remap.length) {
                        continue;
                    }
                    final int mapped = remap[child];
                    if (mapped >= 0) {
                        newChildren.add(mapped);
                    }
                }
                node.setChildren(newChildren);
            }

            if ((node.getFlags() & Node.FLAG_REDIRECT) != 0) {
                final int target = node.getRedirectNodeIndex();
                if (target < 0 || target >= remap.length || remap[target] < 0) {
                    // The redirect target is gone: clear the redirect flag and fall back to
                    // root-node semantics.
                    node.setFlags((byte) (node.getFlags() & ~Node.FLAG_REDIRECT));
                    node.setRedirectNodeIndex(0);
                } else {
                    node.setRedirectNodeIndex(remap[target]);
                }
            }

            rebuilt.add(node);
        }

        final int oldRoot = wrapper.getRootIndex();
        final int newRoot = (oldRoot >= 0 && oldRoot < remap.length) ? remap[oldRoot] : 0;

        wrapper.setNodes(rebuilt);
        wrapper.setRootIndex(newRoot < 0 ? 0 : newRoot);
        event.setLastUsedWrapper(wrapper);
        event.markForReEncode(true);
    }

    private static Set<String> hiddenNames() {
        final Set<String> hidden = new HashSet<>(4);
        // The plugin's own command and aliases
        hidden.add("yuki");
        hidden.add("yk");
        // Disguise name. An alias may still expose the real name, but the node carrying the
        // disguise must be hidden all the same.
        final String disguise = PluginLoader.INSTANCE.getConfigManager().getConfig()
                .getStringElse("function.command-blocker.plugin-name", "");
        if (disguise != null && !disguise.isBlank()) {
            hidden.add(disguise.toLowerCase(Locale.ROOT));
        }
        // Additional hidden commands from the configuration
        final List<String> extra = PluginLoader.INSTANCE.getConfigManager().getConfig()
                .getStringListElse("function.command-blocker.hide-declare-commands-list", List.of());
        for (String name : extra) {
            if (name != null && !name.isBlank()) {
                hidden.add(name.toLowerCase(Locale.ROOT));
            }
        }
        return hidden;
    }

    /** Helper that spells Bukkit types out in full to avoid a compile-time coupling here. */
    private static final class BukkitPermissionCheck {
        private static boolean hasBypass(PacketSendEvent event) {
            final java.util.UUID uuid = event.getUser().getUUID();
            if (uuid == null) {
                return false;
            }
            final org.bukkit.entity.Player player = org.bukkit.Bukkit.getPlayer(uuid);
            if (player == null) {
                return false;
            }
            // Players holding anti-cheat management permissions (administrators, console
            // proxies) keep the full tree; otherwise they would lose /yuki tab completion.
            return player.hasPermission("yuki.antiplugin")
                    || player.hasPermission("yuki.commands");
        }
    }
}
