package cn.aetheris.yuki.functionality;

import cn.aetheris.yuki.Yuki;
import cn.aetheris.yuki.PluginLoader;
import cn.aetheris.yuki.player.PlayerData;
import cn.aetheris.yuki.util.message.LogUtils;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.messaging.Messenger;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * 把告警转发到 BungeeCord / Velocity 代理端，由代理端的桥接插件统一广播。
 *
 * <p>协议：通过 Bukkit 的标准 {@code BungeeCord} 插件消息通道发送
 * {@code Forward → ALL → yuki:alert|yuki:verbose → short 长度 → UTF-8 正文}。
 * 代理端桥接插件只需监听对应子通道并广播即可，无需与本插件共享类。</p>
 *
 * <p>未启用或当前没有在线玩家时静默跳过，不影响本地告警。</p>
 */
public final class ProxyBridge {

    /** 标准 BungeeCord 插件消息通道名。 */
    private static final String BUNGEE_CHANNEL = "BungeeCord";
    /** 代理端桥接插件应监听的子通道。 */
    private static final String ALERT_SUBCHANNEL = "yuki:alert";
    private static final String VERBOSE_SUBCHANNEL = "yuki:verbose";

    private static boolean registered;
    private static boolean alertsEnabled;
    private static boolean verboseEnabled;

    private ProxyBridge() {
    }

    /** 在 onEnable 阶段调用一次，注册出站通道。 */
    public static void init() {
        reload();
        if (!alertsEnabled && !verboseEnabled) {
            return;
        }
        if (registered) {
            return;
        }
        try {
            final Messenger messenger = Bukkit.getMessenger();
            messenger.registerOutgoingPluginChannel(Yuki.getInstance(), BUNGEE_CHANNEL);
            registered = true;
        } catch (Throwable throwable) {
            LogUtils.console("&e[proxy-bridge] 无法注册 BungeeCord 通道: " + throwable.getMessage());
        }
    }

    /** 重新读取配置。 */
    public static void reload() {
        alertsEnabled = PluginLoader.INSTANCE.getConfigManager().getConfig()
                .getBooleanElse("output.proxy-bridge.alerts", false);
        verboseEnabled = PluginLoader.INSTANCE.getConfigManager().getConfig()
                .getBooleanElse("output.proxy-bridge.verbose", false);
        if ((alertsEnabled || verboseEnabled) && !registered) {
            init();
        }
    }

    public static boolean isAlertsEnabled() {
        return alertsEnabled;
    }

    public static boolean isVerboseEnabled() {
        return verboseEnabled;
    }

    /**
     * 转发一条告警。
     *
     * @param player 触发告警的玩家
     * @param legacy 已经过颜色/占位符替换的旧式颜色文本
     */
    public static void forwardAlert(PlayerData player, String legacy) {
        forward(ALERT_SUBCHANNEL, player, legacy);
    }

    /**
     * 转发一条详细信息。
     */
    public static void forwardVerbose(PlayerData player, String legacy) {
        forward(VERBOSE_SUBCHANNEL, player, legacy);
    }

    private static void forward(String subChannel, PlayerData data, String legacy) {
        if (!registered || legacy == null || legacy.isEmpty()) {
            return;
        }
        final Player carrier = data == null ? null : data.getBukkitPlayer();
        if (carrier == null || !carrier.isOnline()) {
            return;
        }
        try {
            final byte[] payload = legacy.getBytes(StandardCharsets.UTF_8);
            if (payload.length > Short.MAX_VALUE) {
                return;
            }
            final ByteArrayOutputStream buffer = new ByteArrayOutputStream();
            try (DataOutputStream out = new DataOutputStream(buffer)) {
                out.writeUTF("Forward");
                out.writeUTF("ALL");
                out.writeUTF(subChannel);
                out.writeShort(payload.length);
                out.write(payload);
            }
            Bukkit.getScheduler().runTask(Yuki.getInstance(),
                    () -> carrier.sendPluginMessage(Yuki.getInstance(), BUNGEE_CHANNEL, buffer.toByteArray()));
        } catch (IOException | RuntimeException ignored) {
            // 代理桥是尽力而为的附加功能，失败不影响本地告警
        }
    }
}
