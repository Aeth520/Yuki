package cn.aetheris.yuki.functionality;

import cn.aetheris.yuki.PluginLoader;
import cn.aetheris.yuki.core.database.ViolationDatabaseManager;
import cn.aetheris.yuki.functionality.moderation.ModerationManager;
import cn.aetheris.yuki.util.AntiCheatUtil;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.Setter;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Typed container for the long-lived services of the plugin.
 *
 * <p>Wiring is owned exclusively by {@link RootService}: every setter is package-private so that
 * nothing outside the composition root can swap a service out from under a running server. Reads go
 * through {@link PluginLoader#INSTANCE} getters, which delegate here.</p>
 *
 * <p>The container also tracks whether the plugin is being torn down, because background tasks keep
 * running for a few ticks after {@link RootService#stop()} starts and must be able to bail out.</p>
 */
@Getter
public final class ServiceRegistry {

    // --- Configuration & i18n ---
    @Setter(AccessLevel.PACKAGE)
    private ConfigManager configManager;
    @Setter(AccessLevel.PACKAGE)
    private LangManager langManager;
    @Setter(AccessLevel.PACKAGE)
    private FeatureManager featureManager;
    @Setter(AccessLevel.PACKAGE)
    private DiscordWebhookManager discordWebhookManager;

    // --- Infrastructure & storage ---
    @Setter(AccessLevel.PACKAGE)
    private ViolationDatabaseManager databaseManager;
    @Setter(AccessLevel.PACKAGE)
    private AntiCheatUtil externalAPI;

    // --- Domain services ---
    @Setter(AccessLevel.PACKAGE)
    private AlertManagerImpl alertManager;
    @Setter(AccessLevel.PACKAGE)
    private SpectateManager spectateManager;
    @Setter(AccessLevel.PACKAGE)
    private LagManager lagManager;
    @Setter(AccessLevel.PACKAGE)
    private TickManager tickManager;
    @Setter(AccessLevel.PACKAGE)
    private ModerationManager moderationManager;

    // --- Player context ---
    @Setter(AccessLevel.PACKAGE)
    private PlayerDataManager playerDataManager;
    @Setter(AccessLevel.PACKAGE)
    private cn.aetheris.yuki.gui.GuiManager guiManager;

    // --- Lifecycle ---
    @Setter(AccessLevel.PACKAGE)
    private InitManager initManager;

    /**
     * Scratch slot used by {@code GeyserChannelListener} to run a one-shot {@link GeyserManager}
     * check. Not a long-lived service; kept here only because the listener needs a hand-off point.
     */
    private GeyserManager geyserManager;

    private boolean disable = false;

    /**
     * One-shot hand-off slot written by {@code GeyserChannelListener}; deliberately public because
     * the listener lives outside this package and owns the value for the duration of a single check.
     */
    public void setGeyserManager(GeyserManager geyserManager) {
        this.geyserManager = geyserManager;
    }

    /** Set while the plugin is tearing down so background tasks can bail out. */
    public void setDisable(boolean disable) {
        this.disable = disable;
    }

    /**
     * Services that were successfully created, in creation order. Used to report what is still
     * wired at shutdown and to avoid null-guarding every accessor.
     */
    private final Map<String, Object> created = new LinkedHashMap<>();

    void track(String name, Object service) {
        if (service != null) {
            created.put(name, service);
        }
    }

    /** Number of services that have been wired so far. */
    public int size() {
        return created.size();
    }

    /** Names of the wired services, in wiring order. */
    public java.util.Set<String> wiredNames() {
        return java.util.Collections.unmodifiableSet(created.keySet());
    }
}
