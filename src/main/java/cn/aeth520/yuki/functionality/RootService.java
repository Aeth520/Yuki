package cn.aeth520.yuki.functionality;

import cn.aeth520.yuki.PluginLoader;
import cn.aeth520.yuki.Yuki;
import cn.aeth520.yuki.core.database.ViolationDatabaseManager;
import cn.aeth520.yuki.functionality.crash.CrashManager;
import cn.aeth520.yuki.functionality.moderation.ModerationManager;
import cn.aeth520.yuki.util.AntiCheatUtil;
import cn.aeth520.yuki.util.encrypt.AESUtil;
import cn.aeth520.yuki.util.message.LogUtils;

import org.bukkit.Bukkit;

import java.util.ArrayList;
import java.util.List;

/**
 * Composition root and lifecycle owner.
 *
 * <p>Every long-lived service is created exactly once here and published into {@link ServiceRegistry}.
 * Nothing else in the plugin is allowed to construct or replace one of these services; consumers read
 * them through {@link PluginLoader}. The startup sequence is an explicit ordered list of phases rather
 * than a chain of method calls, so a phase can report what it wired and shutdown can walk the same
 * list backwards.</p>
 *
 * <p>Startup: config -> i18n -> infrastructure -> storage -> domain -> player context -> runtime.
 * Shutdown: reverse of startup.</p>
 */
public final class RootService {
    private final Yuki plugin;
    private final ServiceRegistry services;
    private final long startTime;
    private final List<Phase> started = new ArrayList<>(8);

    public RootService(Yuki plugin, ServiceRegistry services) {
        this.plugin = plugin;
        this.services = services;
        this.startTime = System.currentTimeMillis();
    }

    /** A named startup step that knows how to undo itself. */
    private interface Phase {
        String name();

        void start();

        default void stop() {
            // Nothing to undo by default.
        }
    }

    private void run(Phase phase) {
        phase.start();
        started.add(phase);
    }

    // --- Phase 1: Configuration & i18n ---

    private final Phase configPhase = new Phase() {
        @Override
        public String name() {
            return "config";
        }

        @Override
        public void start() {
            services.setConfigManager(new ConfigManager());
            services.setLangManager(new LangManager());
            FeatureManager features = FeatureManager.getInstance();
            features.loadFromConfig();
            services.setFeatureManager(features);
            services.setDiscordWebhookManager(new DiscordWebhookManager());
            AESUtil.init();
        }
    };

    // --- Phase 2: Infrastructure & storage ---

    private final Phase infrastructurePhase = new Phase() {
        @Override
        public String name() {
            return "infrastructure";
        }

        @Override
        public void start() {
            services.setDatabaseManager(new ViolationDatabaseManager());
            services.setExternalAPI(new AntiCheatUtil());
        }
    };

    // --- Phase 3: Domain services ---

    private final Phase domainPhase = new Phase() {
        @Override
        public String name() {
            return "domain";
        }

        @Override
        public void start() {
            services.setAlertManager(new AlertManagerImpl());
            services.setSpectateManager(new SpectateManager());
            services.setLagManager(new LagManager());
            services.setTickManager(new TickManager());
            services.setModerationManager(new ModerationManager());
            // The proxy bridge registers its outbound channel once the configuration is ready;
            // when it is disabled the call returns immediately.
            ProxyBridge.init();
        }
    };

    // --- Phase 4: Player context ---

    private final Phase playerContextPhase = new Phase() {
        @Override
        public String name() {
            return "player-context";
        }

        @Override
        public void start() {
            services.setPlayerDataManager(new PlayerDataManager());
            services.setGuiManager(new cn.aeth520.yuki.gui.GuiManager());
        }
    };

    // --- Phase 5: Commands, listeners, hooks, ticks ---

    private final Phase runtimePhase = new Phase() {
        @Override
        public String name() {
            return "runtime";
        }

        @Override
        public void start() {
            InitManager init = new InitManager();
            services.setInitManager(init);
            init.init();
            init.hook();
        }

        @Override
        public void stop() {
            InitManager init = services.getInitManager();
            if (init != null) {
                init.unHook();
                init.stop();
            }
        }
    };

    // --- Startup ---

    public void start() {
        run(configPhase);
        run(infrastructurePhase);
        run(domainPhase);
        run(playerContextPhase);
        LogUtils.console(generateLogo());
        run(runtimePhase);
        openRuntime();
    }

    // --- Phase 6: Runtime open ---

    private void openRuntime() {
        Bukkit.getScheduler().runTaskLaterAsynchronously(plugin, () -> {
            LogUtils.consolePrefixed("&aAntiCheat enabled &7(&3" + (System.currentTimeMillis() - startTime) + "&7ms&a)");
        }, 10L);
    }

    // --- Shutdown (reverse order) ---

    public void stop() {
        services.setDisable(true);

        // Crash handling first: it owns a watchdog that must not fire during teardown.
        CrashManager.shutdown();

        for (int i = started.size() - 1; i >= 0; i--) {
            started.get(i).stop();
        }
        started.clear();

        if (plugin != null) {
            Bukkit.getScheduler().runTaskLaterAsynchronously(plugin, () -> {
                Bukkit.getScheduler().cancelTasks(plugin);
                plugin.disablePlugin();
            }, 20L);
            LogUtils.consolePrefixed("&cGoodbye!");
        }
    }

    private String generateLogo() {
        String version = plugin.getDescription().getVersion();
        return "\n" +
                "&3━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n" +
                "&f  Yuki &7AntiCheat\n" +
                "&7  Version &f" + version + "\n" +
                "&7  Detection &fMovement / Combat / World / Player\n" +
                "&7  Runtime &fPacketEvents + Prediction Engine\n" +
                "&3━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━";
    }
}
