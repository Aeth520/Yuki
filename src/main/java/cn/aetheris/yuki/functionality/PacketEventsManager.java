package cn.aetheris.yuki.functionality;

import cn.aetheris.yuki.Yuki;
import cn.aetheris.yuki.core.plugin.hooks.ViaPipelineEnforcer;
import cn.aetheris.yuki.util.message.LogUtils;
import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.PacketEventsAPI;
import com.github.retrooper.packetevents.manager.server.ServerVersion;
import com.github.retrooper.packetevents.protocol.ConnectionState;
import com.github.retrooper.packetevents.protocol.player.User;
import com.github.retrooper.packetevents.protocol.player.UserProfile;
import io.github.retrooper.packetevents.factory.spigot.SpigotPacketEventsBuilder;
import lombok.Getter;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

@Getter
public final class PacketEventsManager {
    PacketEventsAPI api;
    private ServerVersion serverVersion;

    public void load() {
        PacketEvents.setAPI(SpigotPacketEventsBuilder.build(Yuki.getInstance()));
        PacketEvents.getAPI().getSettings()
                .fullStackTrace(true)
                .kickOnPacketException(true)
                .bStats(false)
                .checkForUpdates(false)
                .reEncodeByDefault(false)
                .debug(false);
        api = PacketEvents.getAPI();
        api.load();
        serverVersion = PacketEvents.getAPI().getServerManager().getVersion();
        if (!Bukkit.getOnlinePlayers().isEmpty()) {
            for (Player player : Bukkit.getOnlinePlayers()) {
                Object channel = PacketEvents.getAPI().getPlayerManager().getChannel(player);
                User user = new User(
                        channel,
                        ConnectionState.PLAY,
                        getServerVersion().toClientVersion(),
                        new UserProfile(player.getUniqueId(), player.getName())
                );
                PacketEvents.getAPI().getProtocolManager().setUser(channel, user);
            }
        }

        ViaPipelineEnforcer.enforceAll();

        validateServerVersion();
    }

    /**
     * 校验 PacketEvents 解析出的服务端版本与 Bukkit 自报的版本是否一致。
     *
     * <p>PacketEvents 在无法识别服务端版本时会静默回退到 {@code V_1_8_8}，而 Yuki 全仓的版本门控
     * 都依赖这个值：一旦回退，1.18+ 服务端会被当成 1.8 处理（世界解析器、元数据索引、菜单 ID
     * 等全部错位），表现为大面积误判而不是报错。因此这里做一次显式比对并给出可操作的提示。</p>
     */
    private void validateServerVersion() {
        final ServerVersion resolved = serverVersion;
        if (resolved == null) {
            return;
        }
        final String bukkitVersion = Bukkit.getBukkitVersion();
        if (bukkitVersion == null || bukkitVersion.contains("Unknown")) {
            return;
        }
        final String expected = parseMajorMinor(bukkitVersion);
        if (expected == null) {
            return;
        }
        boolean known = false;
        for (final ServerVersion version : ServerVersion.values()) {
            if (version.getReleaseName().startsWith(expected)) {
                known = true;
                break;
            }
        }
        if (!known) {
            LogUtils.consolePrefixed("&c您的服务端版本为 &e" + bukkitVersion
                    + "&c，但内置的 PacketEvents 尚不支持该版本（最高识别到 &e"
                    + ServerVersion.getLatest().getReleaseName() + "&c）。");
            LogUtils.consolePrefixed("&c插件将按 &e" + resolved.getReleaseName()
                    + "&c 处理，可能出现误判；请等待 Yuki 更新内置 PacketEvents。");
            return;
        }
        if (!resolved.getReleaseName().startsWith(expected)) {
            LogUtils.consolePrefixed("&c服务端版本 &e" + bukkitVersion
                    + "&c 与 PacketEvents 识别出的 &e" + resolved.getReleaseName()
                    + "&c 不一致，版本相关功能可能异常；请尝试更新 Yuki，或检查是否有其他插件改写了服务端版本字符串。");
        }
    }

    /**
     * 从形如 {@code 1.21.11-R0.1-SNAPSHOT} / {@code 26.3-R0.1-SNAPSHOT} 的字符串中取出
     * {@code 主版本.次版本}（如 {@code 1.21} / {@code 26.3}），无法解析时返回 {@code null}。
     */
    private static String parseMajorMinor(final String bukkitVersion) {
        final int dash = bukkitVersion.indexOf('-');
        final String numeric = dash < 0 ? bukkitVersion : bukkitVersion.substring(0, dash);
        final int firstDot = numeric.indexOf('.');
        if (firstDot < 0) {
            return null;
        }
        final int secondDot = numeric.indexOf('.', firstDot + 1);
        final String major = secondDot < 0 ? numeric : numeric.substring(0, secondDot);
        for (int i = 0; i < major.length(); i++) {
            final char c = major.charAt(i);
            if (c != '.' && !Character.isDigit(c)) {
                return null;
            }
        }
        return major;
    }

    public void disable() {
        api.terminate();
        api = null;
    }

    public void init() {
        PacketEvents.getAPI().init();
    }
}
