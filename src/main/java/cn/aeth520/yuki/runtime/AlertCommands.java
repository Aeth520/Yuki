package cn.aeth520.yuki.runtime;

import cn.aeth520.yuki.PluginLoader;
import cn.aeth520.yuki.api.AbstractCheck;
import cn.aeth520.yuki.check.Check;
import cn.aeth520.yuki.player.PlayerSession;
import cn.aeth520.yuki.util.encrypt.AesCipher;
import cn.aeth520.yuki.util.fake.FakeBrands;
import cn.aeth520.yuki.util.message.Logs;

import github.scarsz.configuralize.DynamicConfig;

import java.util.Arrays;
import java.util.stream.Collectors;

/**
 * Handles alert message rendering and command execution for punishment groups.
 */
public final class AlertCommands {
    private final PlayerSession player;
    private final ViolationTracker violationTracker;
    private String experimentalSymbol;
    private String hoverAction;
    private String hoverMessage;

    public AlertCommands(PlayerSession player, ViolationTracker violationTracker) {
        this.player = player;
        this.violationTracker = violationTracker;
    }

    public void reload() {
        DynamicConfig config = PluginLoader.INSTANCE.getPluginSettings().getConfig();
        experimentalSymbol = config.getStringElse("output.alerts.expsymbol", "*");
        hoverAction = config.getString("commands.action");
        hoverMessage = config.getString("output.hover");
    }

    public String replaceAlertPlaceholders(String original, int vl, Check check, String alertString, String verbose) {
        String result = PluginLoader.INSTANCE.getTranslations().format(splitAlertDetail(original, alertString)
                .replace("%check_name%", check.getCheckName())
                .replace("%max_vl%", Integer.toString(check.getMaxVL()))
                .replace("%vl%", Integer.toString(vl))
                .replace("%add%", String.format("%.1f", Math.abs(check.lastViolations - check.violations)))
                .replace("%verbose%", verbose)
                .replace("%description%", check.getDescription())
                .replace("%special_random_string%", AesCipher.encrypt(FakeBrands.generateRandomString() + "_" + check.getConfigName()))
                .replace("%exp%", check.getExperimental() ? experimentalSymbol : ""));
        return PluginLoader.INSTANCE.getExternalAPI().replaceVariables(player, result, true);
    }

    /**
     * Expands the alert marker and moves any trailing custom wording to a new line.
     *
     * <p>A template such as {@code "[alert] &f%player% &3Movement Incorrect"} used to render as
     * the standard "failed Check (VL: ...)" header followed by the reason on the same line:
     * {@code "Yuki » ⚠ Player failed Check (VL: 20/90) Player Movement Incorrect"}. Keeping the
     * header and the detail as separate chat/log lines makes both easier to scan.</p>
     */
    static String splitAlertDetail(String original, String alertString) {
        String result = original;
        for (String marker : new String[]{"[alert]", "[proxy]"}) {
            int markerIndex = result.indexOf(marker);
            if (markerIndex < 0) continue;

            int detailIndex = markerIndex + marker.length();
            while (detailIndex < result.length() && Character.isWhitespace(result.charAt(detailIndex))) {
                detailIndex++;
            }
            result = result.substring(0, markerIndex)
                    + alertString
                    + (detailIndex < result.length() ? "\n" : "")
                    + result.substring(detailIndex);
        }
        return result;
    }

    public String replaceHoverPlaceholders(Check check, String hoverString, String verbose, String... info) {
        String line = String.join("\n", hoverString);
        String details = String.join("\n", info);
        line = line.replace("%description%", check.getDescription())
                .replace("%check_name%", check.getCheckName())
                .replace("%special_random_string%", AesCipher.encrypt(FakeBrands.generateRandomString() + "_" + check.getConfigName()))
                .replace("%info%", details.isEmpty() ? "None provided" : details)
                .replace("%verbose%", formatVerbose(verbose));
        return PluginLoader.INSTANCE.getExternalAPI().replaceVariables(player, line, true);
    }

    /**
     * Formats raw verbose data into aligned, prefixed lines to match the hover style.
     */
    private String formatVerbose(String verbose) {
        if (verbose == null || verbose.isBlank()) return "&7N/A";
        return Arrays.stream(verbose.split("\n"))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .map(line -> "&7» &f" + line)
                .collect(Collectors.joining("\n"));
    }

    public String getExperimentalSymbol() {
        return experimentalSymbol;
    }

    public String getHoverAction() {
        return hoverAction;
    }

    public String getHoverMessage() {
        return hoverMessage;
    }

    public ViolationTracker getViolationTracker() {
        return violationTracker;
    }
}
