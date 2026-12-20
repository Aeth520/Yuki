package cn.aeth520.yuki.runtime;

import cn.aeth520.yuki.PluginLoader;
import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.util.message.ColorUtils;

import com.github.retrooper.packetevents.util.Vector3f;
import com.github.retrooper.packetevents.util.Vector3i;
import org.bukkit.OfflinePlayer;

public final class Translations {
    public String format(String string) {
        return ColorUtils.color(string.replace("%prefix%",
                PluginLoader.INSTANCE.getPluginSettings().getConfig().getStringElse("anticheat-prefix", "&3Yuki &8» &f")));
    }

    public String i18n(String string) {
        String config = PluginLoader.INSTANCE.getPluginSettings().getConfig().getString(string);
        return config != null ? format("%prefix%" + config) : string;
    }

    public String i18nWithoutPrefix(String string) {
        String config = PluginLoader.INSTANCE.getPluginSettings().getConfig().getString(string);
        return config != null ? format(config) : string;
    }

    public String i18n(OfflinePlayer player, String string) {
        String playerName = (player != null && player.getName() != null) ? player.getName() : "Nulled";
        return i18n(string).replace("%player%", playerName);
    }

    public String i18n(PlayerSession data, String string) {
        PluginLoader.INSTANCE.getExternalAPI().replaceVariables(data, string, true);
        return i18n(string).replace("%data%", data.getName());
    }

    public String toUnlabeledString(Vector3i vec) {
        return vec == null ? "null" : vec.x + ", " + vec.y + ", " + vec.z;
    }

    public String toUnlabeledString(Vector3f vec) {
        return vec == null ? "null" : vec.x + ", " + vec.y + ", " + vec.z;
    }
}
