package cn.aetheris.yuki.functionality;

import cn.aetheris.yuki.PluginLoader;
import cn.aetheris.yuki.core.plugin.init.AntiCheatAPInit;
import cn.aetheris.yuki.core.plugin.init.CommandInit;
import cn.aetheris.yuki.core.plugin.init.DatabaseInit;
import cn.aetheris.yuki.core.plugin.init.ExemptInit;
import cn.aetheris.yuki.core.plugin.init.ExperimentalWarnInit;
import cn.aetheris.yuki.core.plugin.init.FastInventoryInit;
import cn.aetheris.yuki.core.plugin.init.HookInit;
import cn.aetheris.yuki.core.plugin.init.LagTrackInit;
import cn.aetheris.yuki.core.plugin.init.LimiterInit;
import cn.aetheris.yuki.core.plugin.init.ListenerInit;
import cn.aetheris.yuki.core.plugin.init.PacketListenerInit;
import cn.aetheris.yuki.core.plugin.init.PluginChannelInit;
import cn.aetheris.yuki.core.plugin.init.SyncInit;
import cn.aetheris.yuki.core.plugin.init.TickInit;
import cn.aetheris.yuki.core.plugin.interfaces.Hook;
import cn.aetheris.yuki.core.plugin.interfaces.Init;
import cn.aetheris.yuki.core.plugin.interfaces.Stop;
import cn.aetheris.yuki.core.plugin.stop.DatabaseTerminate;
import cn.aetheris.yuki.core.plugin.stop.FastInventoryTerminate;
import cn.aetheris.yuki.core.plugin.stop.LagTrackTerminate;
import cn.aetheris.yuki.core.plugin.stop.PluginChannelTerminate;
import cn.aetheris.yuki.util.AntiCheatUtil;
import cn.aetheris.yuki.util.message.LogUtils;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Runs the plugin's startup, hook and shutdown steps in a fixed order.
 *
 * <p>The order below is load bearing and must not be reshuffled casually: the database has to exist
 * before commands read it, listeners have to be registered before the sync tick loop starts, and the
 * external API has to be registered before anything can look it up through Bukkit's service manager.</p>
 *
 * <p>Previously this was four {@code ClassLoadingMap}s keyed by class, which made the order implicit
 * and instantiated {@link HookInit} twice — once for hooking and once for unhooking. Both are now a
 * plain ordered list plus a single shared {@link Hook}.</p>
 */
public final class InitManager {

    /** Steps that run once, in this order, during {@link #init()}. */
    private final List<Init> startupSteps = new ArrayList<>(16);

    /** Hook steps, run after every startup step completed. */
    private final List<Hook> hooks = new ArrayList<>(1);

    /** Steps that run once, in reverse registration order, during {@link #stop()}. */
    private final List<Stop> shutdownSteps = new ArrayList<>(4);

    public InitManager() {
        // --- Startup ---------------------------------------------------------
        // Player exemption cache must exist before any packet can be processed.
        startupSteps.add(new ExemptInit());
        // The packet limiter resets counters on a timer and touches PlayerData only.
        startupSteps.add(new LimiterInit());
        // Storage before anything that persists violations.
        startupSteps.add(new DatabaseInit());
        startupSteps.add(new CommandInit());
        startupSteps.add(new PacketListenerInit());
        startupSteps.add(new ListenerInit());
        startupSteps.add(new PluginChannelInit());
        // Tick loops come after the listeners that feed them.
        startupSteps.add(new SyncInit());
        startupSteps.add(new LagTrackInit());
        startupSteps.add(new FastInventoryInit());
        // Expose the public API, then start the timing-sensitive ticks.
        startupSteps.add(new AntiCheatAPInit());
        startupSteps.add(new TickInit());

        // Services that implement Init themselves.
        AntiCheatUtil externalAPI = PluginLoader.INSTANCE.getExternalAPI();
        if (externalAPI != null) {
            startupSteps.add(externalAPI);
        }
        SpectateManager spectateManager = PluginLoader.INSTANCE.getSpectateManager();
        if (spectateManager != null) {
            startupSteps.add(spectateManager);
        }

        // Always last: purely informational, must not delay the rest.
        startupSteps.add(new ExperimentalWarnInit());

        // --- Hooks -----------------------------------------------------------
        hooks.add(new HookInit());

        // --- Shutdown --------------------------------------------------------
        shutdownSteps.add(new PluginChannelTerminate());
        shutdownSteps.add(new DatabaseTerminate());
        shutdownSteps.add(new LagTrackTerminate());
        shutdownSteps.add(new FastInventoryTerminate());
    }

    /** Runs every startup step in registration order. */
    public void init() {
        for (Init step : startupSteps) {
            step.init();
        }
    }

    /** Hooks every plugin integration. */
    public void hook() {
        for (Hook hook : hooks) {
            hook.hook();
        }
    }

    /** Unhooks every plugin integration, in reverse hook order. */
    public void unHook() {
        for (int i = hooks.size() - 1; i >= 0; i--) {
            hooks.get(i).unhook();
        }
    }

    /** Runs every shutdown step in reverse registration order. */
    public void stop() {
        for (int i = shutdownSteps.size() - 1; i >= 0; i--) {
            try {
                shutdownSteps.get(i).stop();
            } catch (Throwable t) {
                // A failing teardown step must not strand the remaining ones.
                LogUtils.consolePrefixed("&cShutdown step &f" + shutdownSteps.get(i).getClass().getSimpleName() + " &cfailed: " + t.getMessage());
            }
        }
    }

    /** Human-readable names of the startup steps, in execution order. */
    public List<String> startupStepNames() {
        List<String> names = new ArrayList<>(startupSteps.size());
        for (Init step : startupSteps) {
            names.add(step.getClass().getSimpleName());
        }
        return Collections.unmodifiableList(names);
    }

    /** Number of startup steps, used by diagnostics. */
    public int startupStepCount() {
        return startupSteps.size();
    }
}
