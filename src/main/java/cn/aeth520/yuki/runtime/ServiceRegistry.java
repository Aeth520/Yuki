package cn.aeth520.yuki.runtime;

import cn.aeth520.yuki.PluginLoader;
import cn.aeth520.yuki.core.database.StorageBootstrap;
import cn.aeth520.yuki.runtime.moderation.ModerationActions;
import cn.aeth520.yuki.util.AntiCheatUtil;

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
    private PluginSettings pluginSettings;
    @Setter(AccessLevel.PACKAGE)
    private Translations translations;
    @Setter(AccessLevel.PACKAGE)
    private FeatureFlags featureFlags;
    @Setter(AccessLevel.PACKAGE)
    private DiscordWebhook discordWebhook;

    // --- Infrastructure & storage ---
    @Setter(AccessLevel.PACKAGE)
    private StorageBootstrap storageBootstrap;
    @Setter(AccessLevel.PACKAGE)
    private AntiCheatUtil externalAPI;

    // --- Domain services ---
    @Setter(AccessLevel.PACKAGE)
    private AlertPreferences alertPreferences;
    @Setter(AccessLevel.PACKAGE)
    private SpectateSessions spectateSessions;
    @Setter(AccessLevel.PACKAGE)
    private LagProbe lagProbe;
    @Setter(AccessLevel.PACKAGE)
    private TickLoop tickLoop;
    @Setter(AccessLevel.PACKAGE)
    private ModerationActions moderationActions;

    // --- Player context ---
    @Setter(AccessLevel.PACKAGE)
    private SessionRegistry sessionRegistry;
    @Setter(AccessLevel.PACKAGE)
    private cn.aeth520.yuki.gui.CheckMenu checkMenu;

    // --- Lifecycle ---
    @Setter(AccessLevel.PACKAGE)
    private StartupSequence startupSequence;

    private boolean disable = false;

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
