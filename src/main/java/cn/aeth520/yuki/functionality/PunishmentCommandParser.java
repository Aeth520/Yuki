package cn.aeth520.yuki.functionality;

import java.util.function.Consumer;

/**
 * Pure (platform-free) parsing helpers for {@code punishments/*.yml} command entries.
 *
 * <p>Kept deliberately free of Bukkit / plugin statics so it can be unit-tested on a plain JVM:
 * every runtime failure mode of this file (bad {@code threshold:interval}, missing payload,
 * action tags leaking into kick reasons) is silent at load time and only shows up in-game,
 * which is exactly what the test suite locks down.</p>
 */
public final class PunishmentCommandParser {
    /**
     * A successfully parsed {@code "threshold:interval command"} entry.
     *
     * @param threshold first VL at which the command fires
     * @param interval  re-fire interval in VL, {@code 0} means "only once"
     * @param command   the payload after the prefix (action tags still included)
     */
    public record ParsedCommand(int threshold, int interval, String command) {
    }

    private PunishmentCommandParser() {
    }

    /**
     * Strips the leading built-in action tag (e.g. {@code [kick]}) from a rendered command so the
     * tag does not leak into kick/ban reasons. Also drops any {@code [proxy]} marker.
     */
    public static String stripActionTag(String cmd, String tag) {
        String value = cmd == null ? "" : cmd.trim();
        if (tag != null && !tag.isEmpty() && value.regionMatches(true, 0, tag, 0, tag.length())) {
            value = value.substring(tag.length()).trim();
        }
        return value.replace("[proxy]", "").trim();
    }

    /**
     * First whitespace-delimited token of a command template, e.g. {@code "[alert]"} for
     * {@code "[alert] &f%player% &3Movement Incorrect"}.
     */
    public static String firstToken(String rawCmd) {
        if (rawCmd == null) return "";
        String trimmed = rawCmd.trim();
        int space = trimmed.indexOf(' ');
        return space < 0 ? trimmed : trimmed.substring(0, space);
    }

    /**
     * Parses a {@code "threshold:interval command"} entry. Returns {@code null} (and reports once) when the entry
     * is malformed instead of throwing, so one bad line cannot wipe out the whole punishment config.
     *
     * @param command entry as written in the yml
     * @param warn    sink for human-readable warnings; may be {@code null} to stay silent
     */
    public static ParsedCommand parse(String command, Consumer<String> warn) {
        if (command == null) return null;

        String trimmed = command.trim();
        int space = trimmed.indexOf(' ');
        if (space <= 0) {
            warn(warn, "command missing payload, ignored: " + command);
            return null;
        }

        String prefix = trimmed.substring(0, space);
        int colon = prefix.indexOf(':');
        if (colon <= 0 || colon == prefix.length() - 1) {
            warn(warn, "command missing 'threshold:interval', ignored: " + command);
            return null;
        }

        int threshold;
        int interval;
        try {
            threshold = Integer.parseInt(prefix.substring(0, colon).trim());
            interval = Integer.parseInt(prefix.substring(colon + 1).trim());
        } catch (NumberFormatException e) {
            warn(warn, "command has a non-numeric threshold/interval, ignored: " + command);
            return null;
        }

        if (threshold < 0 || interval < 0) {
            warn(warn, "command has a negative threshold/interval, ignored: " + command);
            return null;
        }

        String payload = trimmed.substring(space + 1).trim();
        if (payload.isEmpty()) {
            warn(warn, "command payload is empty, ignored: " + command);
            return null;
        }

        return new ParsedCommand(threshold, interval, payload);
    }

    private static void warn(Consumer<String> warn, String message) {
        if (warn != null) warn.accept(message);
    }
}
