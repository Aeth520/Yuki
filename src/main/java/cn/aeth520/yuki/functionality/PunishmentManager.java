package cn.aeth520.yuki.functionality;

import cn.aeth520.yuki.PluginLoader;
import cn.aeth520.yuki.Yuki;
import cn.aeth520.yuki.api.AbstractCheck;
import cn.aeth520.yuki.api.events.CheckToggleEvent;
import cn.aeth520.yuki.api.events.CommandExecuteEvent;
import cn.aeth520.yuki.api.events.PunishEvent;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.functionality.code.ExpressCommandInstance;
import cn.aeth520.yuki.functionality.moderation.ModerationManager;
import cn.aeth520.yuki.player.PlayerData;
import cn.aeth520.yuki.util.encrypt.AESUtil;
import cn.aeth520.yuki.util.fake.FakeAntiCheatUtils;
import cn.aeth520.yuki.util.message.LogUtils;

import com.github.retrooper.packetevents.manager.server.ServerVersion;
import github.scarsz.configuralize.DynamicConfig;
import net.md_5.bungee.api.chat.ClickEvent;
import net.md_5.bungee.api.chat.ComponentBuilder;
import net.md_5.bungee.api.chat.HoverEvent;
import net.md_5.bungee.api.chat.TextComponent;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

import java.util.*;
import java.util.logging.Level;

/**
 * Coordinates punishment config loading, violation tracking, and alert command execution.
 */
public final class PunishmentManager {
    private final PlayerData player;
    private final ViolationTracker violationTracker;
    private final AlertCommandProcessor alertProcessor;

    /**
     * Timestamp (milliseconds) of the last alert actually broadcast, used by the
     * {@code output.alerts.throttle} window.
     * It gates alert broadcasts only and never delays verbose / debug output or punishment commands.
     */
    private long lastAlertAt;
    /** Minimum interval (milliseconds) between two alerts for the same player; 0 disables throttling. */
    private long alertThrottleMs = 500L;

    public PunishmentManager(PlayerData player) {
        this.player = player;
        this.violationTracker = new ViolationTracker();
        this.alertProcessor = new AlertCommandProcessor(player, violationTracker);
        reload();
    }

    // --- Reload ---

    public void reload() {
        DynamicConfig config = PluginLoader.INSTANCE.getConfigManager().getConfig();
        List<String> punish = config.getStringListElse("Punishments", new ArrayList<>());
        alertProcessor.reload();
        // Alert throttle window: repeated alerts for the same player inside the window are dropped
        // so high-frequency checks cannot flood chat.
        alertThrottleMs = Math.max(0L, config.getLongElse("output.alerts.throttle", 500L));

        try {
            disableAllChecks();
            List<ViolationTracker.PunishGroup> newGroups = new ArrayList<>();

            for (Object s : punish) {
                // A malformed group skips only itself: one bad entry must never silently disable
                // the entire punishment configuration.
                try {
                    @SuppressWarnings("unchecked")
                    LinkedHashMap<String, Object> map = (LinkedHashMap<String, Object>) s;

                    @SuppressWarnings("unchecked")
                    List<String> checks = (List<String>) map.getOrDefault("checks", new ArrayList<>());
                    @SuppressWarnings("unchecked")
                    List<String> commands = (List<String>) map.getOrDefault("commands", new ArrayList<>());
                    int removeViolationsAfter = toInt(map.getOrDefault("remove-violations-after", 300), 300);

                    List<ViolationTracker.ParsedCommand> parsed = new ArrayList<>();
                    List<AbstractCheck> checksList = new ArrayList<>();

                    for (AbstractCheck check : player.checkManager.allChecks.values()) {
                        if (!CheckNameMatcher.isIncluded(checks, check)) continue;

                        checksList.add(check);
                        if (!check.isEnabled()) {
                            check.setEnabled(true);
                            Bukkit.getPluginManager().callEvent(new CheckToggleEvent(player, check, true));
                        }
                    }

                    for (String command : commands) {
                        ViolationTracker.ParsedCommand parsedCommand = parseCommand(command);
                        if (parsedCommand != null) {
                            parsed.add(parsedCommand);
                        }
                    }

                    newGroups.add(new ViolationTracker.PunishGroup(checksList, parsed, removeViolationsAfter));
                } catch (Exception e) {
                    LogUtils.consolePrefixed("&cPunishment.yml Error in a punishment group, skipped"
                            + "\n&c" + e.getClass().getSimpleName() + ": " + e.getMessage());
                }
            }
            violationTracker.setGroups(newGroups);
        } catch (Exception e) {
            LogUtils.consolePrefixed("&cPunishment.yml Error" + "\n&c" + e.getMessage());
        }
    }

    /**
     * Parses a {@code "threshold:interval command"} entry. Returns {@code null} (and logs once) when
     * the entry is malformed instead of throwing, so one bad line cannot wipe out the whole
     * punishment config.
     *
     * <p>The actual parsing lives in {@link PunishmentCommandParser} so it stays testable without a
     * running server; this method only wires in the console logger and the runtime command type.</p>
     */
    private ViolationTracker.ParsedCommand parseCommand(String command) {
        PunishmentCommandParser.ParsedCommand parsed = PunishmentCommandParser.parse(
                command, message -> LogUtils.consolePrefixed("&cPunishment.yml: " + message));
        if (parsed == null) return null;
        return new ViolationTracker.ParsedCommand(parsed.threshold(), parsed.interval(), parsed.command());
    }

    private static int toInt(Object value, int fallback) {
        if (value instanceof Number number) return number.intValue();
        if (value instanceof String string) {
            try {
                return Integer.parseInt(string.trim());
            } catch (NumberFormatException ignored) {
                return fallback;
            }
        }
        return fallback;
    }

    private void disableAllChecks() {
        for (AbstractCheck check : player.checkManager.allChecks.values()) {
            if (check.isEnabled()) {
                check.setEnabled(false);
                Bukkit.getPluginManager().callEvent(new CheckToggleEvent(player, check, false));
            }
        }
    }

    // --- Delegation ---

    public void handleViolation(Check check) {
        violationTracker.handleViolation(check);
    }

    public int getViolations(ViolationTracker.PunishGroup group, Check check) {
        return violationTracker.getViolations(group, check);
    }

    public String replaceAlertPlaceholders(String original, int vl, Check check, String alertString, String verbose) {
        return alertProcessor.replaceAlertPlaceholders(original, vl, check, alertString, verbose);
    }

    public String replaceHoverPlaceholders(Check check, String hoverString, String verbose, String... info) {
        return alertProcessor.replaceHoverPlaceholders(check, hoverString, verbose, info);
    }

    // --- Alert & Command Execution ---

    public boolean handleAlert(PlayerData player, String verbose, Check check, String... info) {
        String alertString = PluginLoader.INSTANCE.getLangManager().i18n("output.alerts.format.normal");
        String hoverCMD = alertProcessor.getHoverAction().replace("%player%", player.getName());
        String hoverString = alertProcessor.getHoverMessage();

        boolean testMode = PluginLoader.INSTANCE.getConfigManager().getConfig().getBooleanElse("function.testmode", false);
        boolean sentDebug = false;

        if (!hoverCMD.startsWith("/")) {
            hoverCMD = "/" + hoverCMD;
        }

        for (ViolationTracker.PunishGroup group : violationTracker.getGroups()) {
            if (!group.getChecks().contains(check)) continue;

            final int vl = violationTracker.getViolations(group, check);

            for (ViolationTracker.ParsedCommand command : group.getCommands()) {
                String cmd = alertProcessor.replaceAlertPlaceholders(command.getCommand(), vl, check, alertString, verbose);
                String hover = alertProcessor.replaceHoverPlaceholders(check, hoverString, verbose, info);

                TextComponent message = new TextComponent(TextComponent.fromLegacyText(cmd));
                message.setHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, new ComponentBuilder(hover).create()));
                message.setClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, hoverCMD));

                if (!PluginLoader.INSTANCE.getAlertManager().getEnabledVerbose().isEmpty() && firstToken(command.getCommand()).equals("[alert]")) {
                    sentDebug = true;
                    for (Player onlinePlayer : Bukkit.getOnlinePlayers()) {
                        if (PluginLoader.INSTANCE.getAlertManager().getEnabledVerbose().contains(onlinePlayer.getUniqueId())) {
                            onlinePlayer.spigot().sendMessage(message);
                        }
                    }
                    if (PluginLoader.INSTANCE.getConfigManager().getConfig().getBooleanElse("output.verbose.console", false)) {
                        LogUtils.console(cmd);
                    }
                    ProxyBridge.forwardVerbose(player, cmd);
                }

                if (vl >= command.getThreshold()) {
                    boolean inInterval = command.getInterval() == 0 ? (command.getExecuteCount() == 0) : (vl % command.getInterval() == 0);
                    if (!inInterval) continue;

                    CommandExecuteEvent executeEvent = new CommandExecuteEvent(player, check, cmd);
                    Bukkit.getPluginManager().callEvent(executeEvent);
                    if (executeEvent.isCancelled()) continue;

                    if (command.getCommand().startsWith("[code] ")) {
                        executeCodeCommand(command, cmd, vl, check, alertString, verbose);
                    } else {
                        sentDebug |= executeStandardCommand(command, check, cmd, vl, verbose, message, testMode, sentDebug);
                    }

                    // interval == 0 means "run once": increment after execution so that
                    // executeCount == 0 no longer matches on the next violation.
                    if (command.getInterval() == 0) {
                        command.incrementExecuteCount();
                    }
                }
            }
        }
        return sentDebug;
    }

    /**
     * Attempts to claim one alert slot.
     *
     * <p>A repeated alert inside the {@code output.alerts.throttle} window returns {@code false};
     * the caller drops the broadcast silently but must still process the remaining punishment
     * commands.</p>
     *
     * @return {@code true} when this alert may be broadcast
     */
    private boolean acquireAlertSlot() {
        if (alertThrottleMs <= 0L) {
            lastAlertAt = System.currentTimeMillis();
            return true;
        }
        final long now = System.currentTimeMillis();
        if (now - lastAlertAt < alertThrottleMs) {
            return false;
        }
        lastAlertAt = now;
        return true;
    }

    /**
     * Strips the leading built-in action tag (e.g. {@code [kick]}) from a rendered command so the
     * tag does not leak into kick/ban reasons. Also drops any {@code [proxy]} marker.
     */
    private static String stripActionTag(String cmd, String tag) {
        return PunishmentCommandParser.stripActionTag(cmd, tag);
    }

    /**
     * First whitespace-delimited token of a command template, e.g. {@code "[alert]"} for
     * {@code "[alert] &f%player% &3Movement Incorrect"}.
     */
    private static String firstToken(String rawCmd) {
        return PunishmentCommandParser.firstToken(rawCmd);
    }

    private void executeCodeCommand(ViolationTracker.ParsedCommand command, String cmd, int vl, Check check, String alertString, String verbose) {
        String code = command.getCommand().substring("[code] ".length());
        if (code.isEmpty()) return;
        ExpressCommandInstance commandInstance = new ExpressCommandInstance();
        try {
            commandInstance.initContext(player, command.getCommand(), vl, check, alertString, verbose);
            if (commandInstance.initScript(code)) {
                commandInstance.run();
            } else {
                LogUtils.console("你的punishment.yml存在不合理的[code]! 内容: " + command.getCommand());
            }
        } catch (Exception e) {
            LogUtils.console("[code]运行错误：" + command.getCommand());
            Yuki.getInstance().getLogger().log(Level.SEVERE, "[code] script error", e);
        }
    }

    private boolean executeStandardCommand(ViolationTracker.ParsedCommand command, Check check, String cmd, int vl, String verbose, TextComponent message, boolean testMode, boolean sentDebug) {
        String rawCmd = command.getCommand();
        // Built-in actions are keyed on the first token: yml entries usually read
        // "[alert] &f%player% ...", so switching on the whole string sends every [alert] to the
        // default branch and dispatches it as a console command.
        switch (firstToken(rawCmd)) {
            case "[alert]" -> {
                if (testMode) {
                    player.user.sendMessage(cmd);
                    return sentDebug;
                }
                // Throttling covers the broadcast alone: repeated alerts inside the window are
                // dropped, while verbose/debug output and the punishment commands of this batch
                // still run.
                if (!acquireAlertSlot()) {
                    return sentDebug;
                }
                Bukkit.getScheduler().runTaskAsynchronously(Yuki.getInstance(), () -> {
                    Bukkit.getOnlinePlayers().stream().filter(onlinePlayer ->
                            PluginLoader.INSTANCE.getAlertManager().getEnabledAlerts().contains(onlinePlayer.getUniqueId())
                    ).forEach(onlinePlayer -> onlinePlayer.spigot().sendMessage(message));
                    if (PluginLoader.INSTANCE.getConfigManager().getConfig().getBooleanElse("output.alerts.console", true)) {
                        LogUtils.console(cmd);
                    }
                });
                ProxyBridge.forwardAlert(player, cmd);
                return true;
            }
            case "[save]" -> {
                OfflinePlayer offlinePlayer = Yuki.getInstance().getServer().getOfflinePlayer(player.getUniqueId());
                PluginLoader.INSTANCE.getDatabaseManager().getCheckInfoManager().logAlertSync(
                        offlinePlayer, check.getExperimental(), verbose, check.getCheckName(), vl,
                        check.getDescription(), player.getTransactionPing() + "/" + player.getKeepAlivePing(),
                        player.isLagging(), player.isMoveLagging(),
                        String.format("%.2f", player.getTPS()), player.getBrand(), player.getVersionName());
            }
            case "[setback]" -> {
                if (!player.isNoSetbackPermission()) {
                    player.getSetbackTeleportUtil().executeNonSimulatingSetback();
                    LogUtils.setback("&b " + player.getName() + "&7 has been setback for [setback] (&bPunishment&7)");
                }
            }
            case "[shuffle]" -> {
                check.shuffleHotbar();
                LogUtils.setback("&b " + player.getName() + "&7 has been shuffled for [shuffle] (&bPunishment&7)");
            }
            case "[reset-use]" -> {
                if (player.getBukkitPlayer() != null) {
                    check.resetPlayerUseItem(player.getBukkitPlayer());
                    LogUtils.setback("&b " + player.getName() + "&7 has been reset-use for [reset-use] (&bPunishment&7)");
                }
            }
            case "[close-inventory]" -> {
                if (player.getBukkitPlayer() != null) {
                    player.getUser().closeInventory();
                    LogUtils.setback("&b " + player.getName() + "&7 has been close-inventory for [close-inventory] (&bPunishment&7)");
                }
            }
            default -> {
                sentDebug = executeExtendedCommand(command, firstToken(rawCmd), cmd, check, testMode, sentDebug);
            }
        }
        return sentDebug;
    }

    private boolean executeExtendedCommand(ViolationTracker.ParsedCommand command, String rawCmd, String cmd, Check check, boolean testMode, boolean sentDebug) {
        if (rawCmd.startsWith("[kick]")) {
            ModerationManager mod = PluginLoader.INSTANCE.getModerationManager();
            String reason = stripActionTag(cmd, "[kick]");
            if (player.getBukkitPlayer() != null) {
                mod.kick(player.getBukkitPlayer(), reason);
            }
        } else if (rawCmd.startsWith("[ban]") && !rawCmd.startsWith("[banip]")) {
            ModerationManager mod = PluginLoader.INSTANCE.getModerationManager();
            String[] parts = stripActionTag(cmd, "[ban]").split("\\s+", 2);
            String duration = parts.length > 0 ? parts[0] : "permanent";
            String reason = parts.length > 1 ? parts[1] : "Banned by Yuki";
            mod.ban(player.getName(), reason, duration);
        } else if (rawCmd.startsWith("[banip]")) {
            ModerationManager mod = PluginLoader.INSTANCE.getModerationManager();
            if (player.getBukkitPlayer() != null && player.getBukkitPlayer().getAddress() != null) {
                String ip = player.getBukkitPlayer().getAddress().getAddress().getHostAddress();
                String[] parts = stripActionTag(cmd, "[banip]").split("\\s+", 2);
                String duration = parts.length > 0 ? parts[0] : "permanent";
                String reason = parts.length > 1 ? parts[1] : "Banned by Yuki";
                mod.banIp(ip, reason, duration);
            }
        } else if (rawCmd.startsWith("[warn]")) {
            ModerationManager mod = PluginLoader.INSTANCE.getModerationManager();
            String warnMsg = stripActionTag(cmd, "[warn]");
            if (player.getBukkitPlayer() != null) {
                mod.warn(player.getBukkitPlayer(), warnMsg);
            }
        } else {
            final boolean fixDuplicateCommand = PluginLoader.INSTANCE.getConfigManager().getConfig().getBooleanElse("function.fix-duplicate-command-punish", false);
            if (player.isPunish() && fixDuplicateCommand) {
                return sentDebug;
            }
            String randomKey = FakeAntiCheatUtils.getRandomName();
            String colorCode = FakeAntiCheatUtils.getColorCode(randomKey);
            String antiCheatName = FakeAntiCheatUtils.getName(randomKey);
            // A list value of %yuki_placeholder_<key>% expands to several lines; run them in order
            Bukkit.getScheduler().runTask(Yuki.getInstance(), () -> {
                String expanded = cmd
                        .replace("%anticheat_color%", colorCode)
                        .replace("%anticheat%", antiCheatName);
                for (String line : expanded.split("\n")) {
                    String finalCmd = line
                            .trim()
                            .replace("%special_random_string%", AESUtil.encrypt(FakeAntiCheatUtils.generateRandomString() + "_" + check.getConfigName()));
                    if (!finalCmd.isEmpty()) {
                        Bukkit.dispatchCommand(Bukkit.getConsoleSender(), finalCmd);
                    }
                }
            });

            String broadcast = PluginLoader.INSTANCE.getLangManager()
                    .i18nWithoutPrefix(PluginLoader.INSTANCE.getLangManager().format("broadcast"))
                    .replace("%player%", player.getName());
            String broadcastCmd = cmd;
            if (broadcastCmd.contains(player.getName())) {
                broadcastCmd = broadcastCmd.replace(player.getName(), "");
            }
            if (broadcastCmd.contains("ban") || broadcastCmd.contains("banip") || broadcastCmd.contains("kick")) {
                player.setPunish(fixDuplicateCommand);
                if (player.getBukkitPlayer() == null) return sentDebug;
                PunishEvent event = new PunishEvent(player, check);
                Bukkit.getPluginManager().callEvent(event);
                if (event.isCancelled()) {
                    player.setCancelCommand(true);
                    return sentDebug;
                }
                if (PluginLoader.INSTANCE.getConfigManager().getConfig().getBooleanElse("function.kick-broadcast", false)) {
                    Bukkit.getScheduler().runTask(Yuki.getInstance(), () -> {
                        if (Yuki.getInstance().getPacketEventsManager().getServerVersion().isNewerThan(ServerVersion.V_1_8_8)) {
                            Bukkit.getOnlinePlayers().forEach(p -> p.sendMessage(broadcast));
                        } else {
                            Bukkit.broadcastMessage(broadcast);
                        }
                        if (PluginLoader.INSTANCE.getConfigManager().getConfig().getBooleanElse("function.kick-strike-lightning-effect", false)) {
                            player.getBukkitPlayer().getWorld().strikeLightningEffect(player.getBukkitPlayer().getLocation().clone());
                        }
                        LogUtils.console(broadcast);
                    });
                }
            }
        }
        return sentDebug;
    }
}
