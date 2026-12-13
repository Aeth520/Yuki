package cn.aetheris.yuki;

import cn.aetheris.yuki.core.database.ViolationDatabaseManager;
import cn.aetheris.yuki.functionality.AlertManagerImpl;
import cn.aetheris.yuki.functionality.ConfigManager;
import cn.aetheris.yuki.functionality.DiscordWebhookManager;
import cn.aetheris.yuki.functionality.FeatureManager;
import cn.aetheris.yuki.functionality.GeyserManager;
import cn.aetheris.yuki.functionality.InitManager;
import cn.aetheris.yuki.functionality.LagManager;
import cn.aetheris.yuki.functionality.LangManager;
import cn.aetheris.yuki.functionality.PlayerDataManager;
import cn.aetheris.yuki.functionality.RootService;
import cn.aetheris.yuki.functionality.ServiceRegistry;
import cn.aetheris.yuki.functionality.SpectateManager;
import cn.aetheris.yuki.functionality.TickManager;
import cn.aetheris.yuki.functionality.moderation.ModerationManager;
import cn.aetheris.yuki.util.AntiCheatUtil;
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

    public ConfigManager getConfigManager() {
        return services.getConfigManager();
    }

    public LangManager getLangManager() {
        return services.getLangManager();
    }

    public FeatureManager getFeatureManager() {
        return services.getFeatureManager();
    }

    public DiscordWebhookManager getDiscordWebhookManager() {
        return services.getDiscordWebhookManager();
    }

    public ViolationDatabaseManager getDatabaseManager() {
        return services.getDatabaseManager();
    }

    public AntiCheatUtil getExternalAPI() {
        return services.getExternalAPI();
    }

    public AlertManagerImpl getAlertManager() {
        return services.getAlertManager();
    }

    public SpectateManager getSpectateManager() {
        return services.getSpectateManager();
    }

    public LagManager getLagManager() {
        return services.getLagManager();
    }

    public TickManager getTickManager() {
        return services.getTickManager();
    }

    public ModerationManager getModerationManager() {
        return services.getModerationManager();
    }

    public PlayerDataManager getPlayerDataManager() {
        return services.getPlayerDataManager();
    }

    public cn.aetheris.yuki.gui.GuiManager getGuiManager() {
        return services.getGuiManager();
    }

    public InitManager getInitManager() {
        return services.getInitManager();
    }

    public GeyserManager getGeyserManager() {
        return services.getGeyserManager();
    }

    /**
     * One-shot hand-off slot used by {@code GeyserChannelListener}; the caller is responsible for
     * clearing it again. Retained for binary compatibility with the listener.
     */
    public void setGeyserManager(GeyserManager geyserManager) {
        services.setGeyserManager(geyserManager);
    }

    public boolean isDisable() {
        return services.isDisable();
    }

    public void setDisable(boolean disable) {
        services.setDisable(disable);
    }
}
