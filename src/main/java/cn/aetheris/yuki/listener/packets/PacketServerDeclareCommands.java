package cn.aetheris.yuki.listener.packets;

import cn.aetheris.yuki.PluginLoader;
import cn.aetheris.yuki.listener.packets.abstracts.AbstractPacketListener;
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
 * 从服务端下发的 DECLARE_COMMANDS（命令树）中移除反作弊自身的命令节点。
 *
 * <p>客户端在输入 "/" 时是根据这份命令树做补全的，因此仅仅过滤 TAB_COMPLETE 响应
 * 并不足以隐藏命令名——必须把节点从树里摘掉。本类只移除字面量命令节点，
 * 不会影响其它插件或原版命令。</p>
 *
 * <p>1.13 以下没有 DECLARE_COMMANDS 包，本监听器在这些版本上不会触发。</p>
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

        // 标记需要移除的字面量节点（只处理顶层 literal，参数节点不动）。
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

        // 旧索引 -> 新索引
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
                    // 重定向目标被移除：清掉重定向标志，回落到根节点语义。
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
        // 插件自身命令与别名
        hidden.add("yuki");
        hidden.add("yk");
        // 伪装名（若玩家仍能通过别名摸到真实名，至少藏掉伪装名对应的节点）
        final String disguise = PluginLoader.INSTANCE.getConfigManager().getConfig()
                .getStringElse("function.command-blocker.plugin-name", "");
        if (disguise != null && !disguise.isBlank()) {
            hidden.add(disguise.toLowerCase(Locale.ROOT));
        }
        // 配置里追加的隐藏命令
        final List<String> extra = PluginLoader.INSTANCE.getConfigManager().getConfig()
                .getStringListElse("function.command-blocker.hide-declare-commands-list", List.of());
        for (String name : extra) {
            if (name != null && !name.isBlank()) {
                hidden.add(name.toLowerCase(Locale.ROOT));
            }
        }
        return hidden;
    }

    /** 避免与 Bukkit 产生编译期耦合的小工具。 */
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
            // 拥有反作弊管理权限的玩家（管理员/控制台代理）保留完整命令树，
            // 否则他们会失去 /yuki 的自动补全。
            return player.hasPermission("yuki.antiplugin")
                    || player.hasPermission("yuki.commands");
        }
    }
}
