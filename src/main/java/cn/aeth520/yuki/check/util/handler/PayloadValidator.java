package cn.aeth520.yuki.check.util.handler;

import cn.aeth520.yuki.PluginLoader;
import cn.aeth520.yuki.Yuki;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.check.CheckData;
import cn.aeth520.yuki.check.player.exploit.ExploitLog4j;
import cn.aeth520.yuki.check.type.PacketCheck;
import cn.aeth520.yuki.core.plugin.init.HookInit;
import cn.aeth520.yuki.player.PlayerSession;

import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.manager.server.ServerVersion;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.player.ClientVersion;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientPluginMessage;
import lombok.Getter;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * Validates custom payload packets against the declared channel.
 */
@CheckData(
        utilityClass = true,
        description = "Validates custom payload packets against the declared channel"
)
public final class PayloadValidator extends Check implements PacketCheck {
    public static final String clientChannel = Yuki.getInstance().getPacketEventsManager().getServerVersion().isNewerThanOrEquals(ServerVersion.V_1_13) ? "minecraft:brand" : "MC|Brand";
    @Getter
    private String brand = "Vanilla";
    @Getter
    private String channel = "Vanilla";
    private boolean hasBrand = false;

    public PayloadValidator(PlayerSession player) {
        super(player);
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (event.getPacketType() == PacketType.Play.Client.PLUGIN_MESSAGE) {
            WrapperPlayClientPluginMessage packet = new WrapperPlayClientPluginMessage(event);
            String channelName = packet.getChannelName();
            handle(channelName, packet.getData());
            channel = channelName;
        }
    }

    public void handle(String channel, byte[] data) {
        if (!channel.equals(clientChannel)) {
            return;
        }

        if (data.length > 64 || data.length == 0) {
            brand = "sent " + data.length + " bytes as brand";
            return;
        }

        // The brand has to be decoded before the kick checks below: they match on it, and while it
        // still held the "Vanilla" placeholder they could never fire on the first (usually only)
        // brand packet a client sends.
        if (!hasBrand) {
            brand = parseBrand(data);
        }

        final boolean enable = PluginLoader.INSTANCE.getConfigManager().getConfig().getBooleanElse("function.kick-invalid-forge-player", false);
        final boolean hasReachHacks = brand.contains("forge")
                && player.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_18_2)
                && player.getClientVersion().isOlderThan(ClientVersion.V_1_19_4);
        if (hasReachHacks && enable) {
            player.disconnect(Component.text(PluginLoader.INSTANCE.getLangManager().i18nWithoutPrefix(PluginLoader.INSTANCE.getLangManager().format("kick.invalid-forge"))));
            return;
        }

        final List<String> blackListClient = PluginLoader.INSTANCE.getConfigManager().getConfig().getStringList("output.client-brand.should-kick");
        for (String client : blackListClient) {
            if (brand.contains(client)) {
                player.disconnect(Component.text(PluginLoader.INSTANCE.getLangManager().i18nWithoutPrefix(PluginLoader.INSTANCE.getLangManager().format("kick.invalid-client"))));
                return;
            }
        }

        if (hasBrand) {
            return;
        }

        if (player.checkManager.getCheck(ExploitLog4j.class).checkString(brand)) {
            brand = "Log4j2 Exploit";
        }

        if (!PluginLoader.INSTANCE.getConfigManager().isIgnoredClient(brand)) {
            sendBrandMessage();
        }

        hasBrand = true;
    }

    /**
     * Strips the VarInt length prefix and the formatting markers clients like to append.
     */
    private String parseBrand(byte[] data) {
        byte[] minusLength = new byte[data.length - 1];
        System.arraycopy(data, 1, minusLength, 0, minusLength.length);

        return new String(minusLength, StandardCharsets.UTF_8)
                .replace(" (Velocity)", "")
                .replace("§", "")
                .replace("&", "");
    }

    private void sendBrandMessage() {
        String message = PluginLoader.INSTANCE.getLangManager().i18n("output.client-brand.format");
        message = PluginLoader.INSTANCE.getExternalAPI().replaceVariables(getPlayer(), message, true);
        message = HookInit.getPlaceholderAPIHook().setPlaceholders(getPlayer().bukkitPlayer, message);

        for (Player player : Bukkit.getOnlinePlayers()) {
            if (player.hasPermission("yuki.brand")) {
                player.sendMessage(message);
            }
        }
    }
}
