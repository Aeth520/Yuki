package cn.aeth520.yuki.util;

import cn.aeth520.yuki.PluginLoader;
import cn.aeth520.yuki.Yuki;
import cn.aeth520.yuki.api.AbstractAPI;
import cn.aeth520.yuki.api.AbstractCheck;
import cn.aeth520.yuki.api.AlertManager;
import cn.aeth520.yuki.api.PlayerAPI;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.config.ConfigurationSection;
import cn.aeth520.yuki.config.file.YamlConfiguration;
import cn.aeth520.yuki.core.plugin.init.HookInit;
import cn.aeth520.yuki.core.plugin.interfaces.Init;
import cn.aeth520.yuki.runtime.ProxyBridge;
import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.util.fake.FakeAntiCheatUtils;
import cn.aeth520.yuki.util.message.ColorUtils;

import com.github.retrooper.packetevents.netty.channel.ChannelHelper;
import lombok.Getter;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

import java.io.File;
import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

@Getter
public final class AntiCheatUtil implements AbstractAPI, Init {
    private final Map<String, Function<PlayerAPI, String>> variableReplacements;
    private final Map<String, String> staticReplacements;

    // Tracks the keys registered by registerCustomPlaceholders so a reload can clear them
    private final java.util.Set<String> customPlaceholderKeys = java.util.concurrent.ConcurrentHashMap.newKeySet();

    // Keeps %anticheat% and %anticheat_color% derived from the same random key on every call
    private volatile String cachedAntiCheatKey;
    private volatile long cachedAntiCheatKeyTime;

    public AntiCheatUtil() {
        variableReplacements = new ConcurrentHashMap<>();
        staticReplacements = new ConcurrentHashMap<>();
    }

    @Nullable
    @Override
    public PlayerAPI getUser(Player player) {
        return PluginLoader.INSTANCE.getSessionRegistry().getPlayer(player);
    }

    @Override
    public String getServerName() {
        return HookInit.getPlaceholderAPIHook().setPlaceholders(null, PluginLoader.INSTANCE.getLangManager().i18nWithoutPrefix("database-manager.server-name"));
    }

    @Override
    public void setServerName(String name) {
        variableReplacements.put("%server%", user -> name);
        final File dbFile = PluginLoader.INSTANCE.getConfigManager().getDatabaseFile();
        final YamlConfiguration database = YamlConfiguration.loadConfiguration(dbFile);
        database.set("database-manager.server-name", name);
        try {
            database.save(dbFile);
        } catch (IOException ignored) {
        }
    }

    public String replaceVariables(@Nullable PlayerAPI playerAPI, String content, boolean colors) {
        if (content == null) return null;
        String result = content;

        for (Map.Entry<String, String> entry : staticReplacements.entrySet()) {
            final String key = entry.getKey();
            final String replacement = entry.getValue() == null ? "" : entry.getValue();
            if (key != null && !key.isEmpty()) {
                result = result.replace(key, replacement);
            }
        }

        if (playerAPI != null) {
            for (Map.Entry<String, Function<PlayerAPI, String>> entry : variableReplacements.entrySet()) {
                final String key = entry.getKey();
                if (key == null || key.isEmpty()) continue;
                final Function<PlayerAPI, String> fn = entry.getValue();
                if (fn == null) continue;
                String replacement;
                try {
                    replacement = fn.apply(playerAPI);
                } catch (Exception ignored) {
                    replacement = "";
                }
                if (replacement == null) replacement = "";
                result = result.replace(key, replacement);
            }
        } else {
            for (String key : variableReplacements.keySet()) {
                if (key != null && !key.isEmpty()) result = result.replace(key, "");
            }
        }

        if (colors) {
            result = ColorUtils.color(result);
        }
        return ColorUtils.translateHexCodes(result);
    }

    @Override
    public AlertManager getAlertManager() {
        return PluginLoader.INSTANCE.getAlertManager();
    }

    @Override
    public void registerVariable(String variable, Function<PlayerAPI, String> replacement) {
        variableReplacements.put(variable, replacement);
    }

    @Override
    public void registerVariable(String variable, String replacement) {
        if (variable == null) return;
        staticReplacements.put(variable, replacement == null ? "" : replacement);
    }

    @Override
    public String getVersion() {
        return PluginLoader.INSTANCE.getVersion();
    }

    @Override
    public void registerFunction(String key, Function<Object, Object> function) {
    }

    @Override
    public Function<Object, Object> getFunction(String key) {
        return null;
    }

    @Override
    public void reload() {
        PluginLoader.INSTANCE.getConfigManager().reload();
        // Rescan function.placeholder after a config reload to sync the custom placeholders
        registerCustomPlaceholders();
        Check.clearMaxVLCache();
        for (PlayerSession playerSession : PluginLoader.INSTANCE.getSessionRegistry().getEntries()) {
            ChannelHelper.runInEventLoop(playerSession.user.getChannel(), () -> {
                playerSession.onReload();
                playerSession.updatePermissions();
                playerSession.punishmentManager.reload();
                for (AbstractCheck abstractCheck : playerSession.checkManager.allChecks.values()) {
                    abstractCheck.reload();
                }
            });
        }
        PluginLoader.INSTANCE.getSpectateManager().init();
        PluginLoader.INSTANCE.getExternalAPI().init();
        ProxyBridge.reload();
    }

    @Override
    public void reloadAsync() {
        Bukkit.getScheduler().runTaskAsynchronously(Yuki.getInstance(), this::reload);
    }

    @Override
    public boolean hasStarted() {
        return Yuki.isEnablePlugin();
    }

    @Override
    public void init() {
        variableReplacements.put("%player%", PlayerAPI::getName);
        variableReplacements.put("%uuid%", user -> user.getUniqueId().toString());
        variableReplacements.put("%mix_ping%", user -> user.getTransactionPing() + "/" + user.getKeepAlivePing());
        variableReplacements.put("%transaction_ping%", user -> user.getTransactionPing() + "");
        variableReplacements.put("%keepalive_ping%", user -> user.getKeepAlivePing() + "");
        variableReplacements.put("%brand%", PlayerAPI::getBrand);
        variableReplacements.put("%channel%", PlayerAPI::getChannel);
        variableReplacements.put("%h_sensitivity%", user -> (int) Math.round(user.getHorizontalSensitivity() * 200) + "");
        variableReplacements.put("%v_sensitivity%", user -> (int) Math.round(user.getVerticalSensitivity() * 200) + "");
        variableReplacements.put("%wrapper_sensitivity%", user -> user.calculateSensitivity() + "%");
        variableReplacements.put("%fast_math%", user -> String.valueOf(!user.isVanillaMath()));
        variableReplacements.put("%tps%", user -> String.format("%.2f", user.getTPS()));
        variableReplacements.put("%version%", PlayerAPI::getVersionName);
        variableReplacements.put("%cps%", user -> String.valueOf(user.getCps()));
        variableReplacements.put("%last_cps%", user -> String.valueOf(user.getLastCps()));
        variableReplacements.put("%teleporting%", user -> String.valueOf(user.isTeleporting()));
        variableReplacements.put("%riding%", user -> String.valueOf(user.inVehicle()));
        variableReplacements.put("%world%", PlayerAPI::getBukkitWorldName);
        variableReplacements.put("%lagging%", user -> String.valueOf(user.isFlyingLagging()));
        variableReplacements.put("%move_lagging%", user -> String.valueOf(user.isMoveLagging()));
        variableReplacements.put("%prefix%", user -> ColorUtils.color(PluginLoader.INSTANCE.getConfigManager().getConfig().getStringElse("anticheat-prefix", "&3Yuki &8» &f")));
        variableReplacements.put("%server%", user -> getServerName());
        variableReplacements.put("%random_string%", user -> FakeAntiCheatUtils.generateRandomString());
        variableReplacements.put("%random_int%", user -> FakeAntiCheatUtils.generateRandomInt() + "");

        // %anticheat% / %anticheat_color%: keep the name and its color paired within one message
        variableReplacements.put("%anticheat%", user -> getAntiCheatName());
        variableReplacements.put("%anticheat_color%", user -> getAntiCheatColor());

        // %yuki_placeholder_<key>%: scan the function.placeholder section, any key auto-registers
        registerCustomPlaceholders();
    }

    /**
     * Scans the function.placeholder section of settings.yml and registers every key as a
     * %yuki_placeholder_<key>% static variable.
     * A value may be a single string or a command list (the list is joined with newlines and
     * executed entry by entry by the command dispatcher).
     * Old registrations are cleared on reload so removed config entries also drop their placeholders.
     */
    private void registerCustomPlaceholders() {
        for (String key : customPlaceholderKeys) {
            staticReplacements.remove(key);
        }
        customPlaceholderKeys.clear();

        try {
            final YamlConfiguration yaml = YamlConfiguration.loadConfiguration(
                    PluginLoader.INSTANCE.getConfigManager().getSettingsFile());
            final ConfigurationSection section = yaml.getConfigurationSection("function.placeholder");
            if (section == null) return;

            for (String key : section.getKeys(false)) {
                final String path = "function.placeholder." + key;
                final String value;
                if (yaml.isList(path)) {
                    value = String.join("\n", yaml.getStringList(path));
                } else {
                    value = yaml.getString(path, "");
                }
                final String variable = "%yuki_placeholder_" + key + "%";
                staticReplacements.put(variable, value == null ? "" : value);
                customPlaceholderKeys.add(variable);
            }
        } catch (Exception ignored) {
        }
    }

    private String getAntiCheatName() {
        refreshAntiCheatKey();
        return FakeAntiCheatUtils.getName(cachedAntiCheatKey);
    }

    private String getAntiCheatColor() {
        if (cachedAntiCheatKey == null) refreshAntiCheatKey();
        return FakeAntiCheatUtils.getColorCode(cachedAntiCheatKey);
    }

    private void refreshAntiCheatKey() {
        long now = System.currentTimeMillis();
        if (cachedAntiCheatKey == null || now - cachedAntiCheatKeyTime > 100) {
            cachedAntiCheatKey = FakeAntiCheatUtils.getRandomName();
            cachedAntiCheatKeyTime = now;
        }
    }
}
