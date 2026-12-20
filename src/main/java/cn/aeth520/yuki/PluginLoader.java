package cn.aeth520.yuki;

import cn.aeth520.yuki.core.database.StorageBootstrap;
import cn.aeth520.yuki.runtime.AlertPreferences;
import cn.aeth520.yuki.runtime.PluginSettings;
import cn.aeth520.yuki.runtime.DiscordWebhook;
import cn.aeth520.yuki.runtime.FeatureFlags;
import cn.aeth520.yuki.runtime.StartupSequence;
import cn.aeth520.yuki.runtime.LagProbe;
import cn.aeth520.yuki.runtime.Translations;
import cn.aeth520.yuki.runtime.SessionRegistry;
import cn.aeth520.yuki.runtime.RootService;
import cn.aeth520.yuki.runtime.ServiceRegistry;
import cn.aeth520.yuki.runtime.SpectateSessions;
import cn.aeth520.yuki.runtime.TickLoop;
import cn.aeth520.yuki.runtime.moderation.ModerationActions;
import cn.aeth520.yuki.util.AntiCheatUtil;

import org.jetbrains.annotations.NotNull;

/**
 * Process-wide access point for the plugin's long-lived services.
 *
 * <p>This class is deliberately a <em>facade</em>: it owns no state besides the immutable build
 * version and delegates every read to {@link ServiceRegistry}. The registry is written only by
 * {@link RootService}, so a service can never be swapped out while the server is running.</p>
 *
 * <p>Kept as a static singleton because checks, listeners and commands are constructed by Bukkit /
 * PacketEvents and cannot receive constructor injection.</p>
 */
public final class PluginLoader {
    public static final PluginLoader INSTANCE = new PluginLoader();

    private final String version = Yuki.getInstance().getDescription().getVersion();
    private final ServiceRegistry services = new ServiceRegistry();

    private PluginLoader() {}

    /** The registry backing this facade. Read-only for everything outside the composition root. */
    @NotNull
    public ServiceRegistry services() {
        return services;
    }

    // --- Lifecycle entry points ------------------------------------------------

    public void start() {
        new RootService(Yuki.getInstance(), services).start();
    }

    public void stop() {
        new RootService(Yuki.getInstance(), services).stop();
    }

    // --- Delegating accessors --------------------------------------------------

    public String getVersion() {
        return version;
    }

    public PluginSettings getPluginSettings() {
        return services.getPluginSettings();
    }

    public Translations getTranslations() {
        return services.getTranslations();
    }

    public FeatureFlags getFeatureFlags() {
        return services.getFeatureFlags();
    }

    public DiscordWebhook getDiscordWebhook() {
        return services.getDiscordWebhook();
    }

    public StorageBootstrap getStorageBootstrap() {
        return services.getStorageBootstrap();
    }

    public AntiCheatUtil getExternalAPI() {
        return services.getExternalAPI();
    }

    public AlertPreferences getAlertManager() {
        return services.getAlertPreferences();
    }

    public SpectateSessions getSpectateSessions() {
        return services.getSpectateSessions();
    }

    public LagProbe getLagProbe() {
        return services.getLagProbe();
    }

    public TickLoop getTickLoop() {
        return services.getTickLoop();
    }

    public ModerationActions getModerationActions() {
        return services.getModerationActions();
    }

    public SessionRegistry getSessionRegistry() {
        return services.getSessionRegistry();
    }

    public cn.aeth520.yuki.gui.CheckMenu getCheckMenu() {
        return services.getCheckMenu();
    }

    public StartupSequence getStartupSequence() {
        return services.getStartupSequence();
    }

    public boolean isDisable() {
        return services.isDisable();
    }

    public void setDisable(boolean disable) {
        services.setDisable(disable);
    }
}
