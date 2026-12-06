package cn.aetheris.yuki.util;

import org.bukkit.Bukkit;

import cn.aetheris.yuki.Yuki;
import cn.aetheris.yuki.PluginLoader;
import cn.aetheris.yuki.api.AbstractAPI;
import cn.aetheris.yuki.api.AbstractCheck;
import cn.aetheris.yuki.api.AlertManager;
import cn.aetheris.yuki.api.PlayerAPI;
import cn.aetheris.yuki.check.Check;
import cn.aetheris.yuki.core.plugin.init.HookInit;
import cn.aetheris.yuki.functionality.ProxyBridge;
import cn.aetheris.yuki.core.plugin.interfaces.Init;
import cn.aetheris.yuki.player.PlayerData;
import cn.aetheris.yuki.config.file.YamlConfiguration;
import cn.aetheris.yuki.config.ConfigurationSection;
import cn.aetheris.yuki.util.fake.FakeAntiCheatUtils;
import cn.aetheris.yuki.util.message.ColorUtils;
import com.github.retrooper.packetevents.netty.channel.ChannelHelper;
import lombok.Getter;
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

    // 跟踪 registerCustomPlaceholders 注册的键, 重载时清理
    private final java.util.Set<String> customPlaceholderKeys = java.util.concurrent.ConcurrentHashMap.newKeySet();

    // 确保 %anticheat% 和 %anticheat_color% 每次都从同一个随机 key 派生
    private volatile String cachedAntiCheatKey;
    private volatile long cachedAntiCheatKeyTime;

    public AntiCheatUtil() {
        variableReplacements = new ConcurrentHashMap<>();
        staticReplacements = new ConcurrentHashMap<>();
    }

    
    @Nullable
    @Override
    public PlayerAPI getUser(Player player) {
        return PluginLoader.INSTANCE.getPlayerDataManager().getPlayer(player);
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
        // 配置重载后重新扫描 function.placeholder, 同步自定义占位符
        registerCustomPlaceholders();
        Check.clearMaxVLCache();
        for (PlayerData playerData : PluginLoader.INSTANCE.getPlayerDataManager().getEntries()) {
            ChannelHelper.runInEventLoop(playerData.user.getChannel(), () -> {
                playerData.onReload();
                playerData.updatePermissions();
                playerData.punishmentManager.reload();
                for (AbstractCheck abstractCheck : playerData.checkManager.allChecks.values()) {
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

        // %anticheat% / %anticheat_color%: 保证同一条消息中名称和颜色配对一致
        variableReplacements.put("%anticheat%", user -> getAntiCheatName());
        variableReplacements.put("%anticheat_color%", user -> getAntiCheatColor());

        // %yuki_placeholder_<key>%: 扫描 function.placeholder 段, 任意 key 自动注册
        registerCustomPlaceholders();
    }

    /**
     * 扫描 settings.yml 的 function.placeholder 段, 把每个 key 注册为
     * %yuki_placeholder_<key>% 静态变量。
     * value 支持单条字符串或命令列表（列表用换行连接, 由命令分发层逐条执行）。
     * 重载时先清除旧注册, 保证删除配置项后占位符同步消失。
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
