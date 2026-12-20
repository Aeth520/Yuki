package cn.aeth520.yuki.runtime;

import cn.aeth520.yuki.PluginLoader;
import cn.aeth520.yuki.Yuki;
import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.util.message.LogUtils;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.messaging.Messenger;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * Forwards alerts to a BungeeCord / Velocity proxy, where a bridge plugin broadcasts them centrally.
 *
 * <p>Protocol: a Bukkit standard {@code BungeeCord} plugin message carrying
 * {@code Forward → ALL → yuki:alert|yuki:verbose → short length → UTF-8 body}.
 * The proxy-side bridge plugin only needs to listen on the matching sub-channel and broadcast;
 * it shares no classes with this plugin.</p>
 *
 * <p>Skips silently when disabled or when no player is online, so local alerts are unaffected.</p>
 */
public final class ProxyBridge {
    /** Name of the standard BungeeCord plugin message channel. */
    private static final String BUNGEE_CHANNEL = "BungeeCord";
    /** Sub-channel the proxy-side bridge plugin listens on. */
    private static final String ALERT_SUBCHANNEL = "yuki:alert";
    private static final String VERBOSE_SUBCHANNEL = "yuki:verbose";

    private static boolean registered;
    private static boolean alertsEnabled;
    private static boolean verboseEnabled;

    private ProxyBridge() {
    }

    /** Called once during onEnable to register the outgoing channel. */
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

    /** Re-reads the configuration. */
    public static void reload() {
        alertsEnabled = PluginLoader.INSTANCE.getPluginSettings().getConfig()
                .getBooleanElse("output.proxy-bridge.alerts", false);
        verboseEnabled = PluginLoader.INSTANCE.getPluginSettings().getConfig()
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
     * Forwards one alert.
     *
     * @param player the player that triggered the alert
     * @param legacy legacy colour text with colour codes and placeholders already applied
     */
    public static void forwardAlert(PlayerSession player, String legacy) {
        forward(ALERT_SUBCHANNEL, player, legacy);
    }

    /**
     * Forwards one verbose message.
     */
    public static void forwardVerbose(PlayerSession player, String legacy) {
        forward(VERBOSE_SUBCHANNEL, player, legacy);
    }

    private static void forward(String subChannel, PlayerSession data, String legacy) {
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
            // The proxy bridge is a best-effort extra; a failure never affects local alerts
        }
    }
}
