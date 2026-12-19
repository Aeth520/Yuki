package cn.aeth520.yuki.functionality;

import cn.aeth520.yuki.Yuki;
import cn.aeth520.yuki.core.plugin.hooks.ViaPipelineEnforcer;
import cn.aeth520.yuki.util.message.LogUtils;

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
    private PacketEventsAPI api;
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
     * Verify that the server version PacketEvents resolved matches the version Bukkit reports.
     *
     * <p>PacketEvents silently falls back to {@code V_1_8_8} when it cannot identify the server,
     * and every version gate in Yuki depends on that value: after a fallback a 1.18+ server is
     * treated as 1.8, which misaligns the world resolver, metadata indices and menu IDs and
     * surfaces as widespread false positives rather than as an error. Hence the explicit
     * comparison here, which can emit an actionable warning.</p>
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
        for (ServerVersion version : ServerVersion.values()) {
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
     * Extracts {@code major.minor} (such as {@code 1.21} or {@code 26.3}) from a string shaped
     * like {@code 1.21.11-R0.1-SNAPSHOT} or {@code 26.3-R0.1-SNAPSHOT}; returns {@code null}
     * when the string cannot be parsed.
     */
    private static String parseMajorMinor(String bukkitVersion) {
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
