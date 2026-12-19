package cn.aeth520.yuki.functionality;

import cn.aeth520.yuki.api.AbstractCheck;

import java.util.List;
import java.util.Locale;

/**
 * Single source of truth for the {@code checks:} matching syntax used by
 * {@code punishments.yml} and by {@link cn.aeth520.yuki.check.Check#getMaxVLFromConfig(String)}.
 *
 * <p>Documented syntax (see the header of {@code punishments/*.yml}):</p>
 * <ul>
 *     <li>{@code Rotation} &mdash; prefix match (default, equivalent to {@code Rotation*})</li>
 *     <li>{@code $AttackPacketLoss} &mdash; exact match only</li>
 *     <li>{@code Rotation*} &mdash; explicit prefix match</li>
 *     <li>{@code !MultiTargetAttack} &mdash; remove everything added so far that matches</li>
 *     <li>{@code !$RotationGcdCollapse} &mdash; remove exactly {@code RotationGcdCollapse}</li>
 * </ul>
 *
 * <p>A token matches when it matches either the check's config name ({@code TimerBalance}) or its
 * display name ({@code TimerBalance (Balance)}), case-insensitively.</p>
 */
public final class CheckNameMatcher {
    private CheckNameMatcher() {
    }

    /**
     * A parsed {@code checks:} entry.
     */
    public record Token(boolean negated, boolean exact, String pattern) {
        public static Token parse(String raw) {
            String value = raw == null ? "" : raw.trim();
            boolean negated = false;
            boolean exact = false;

            if (value.startsWith("!")) {
                negated = true;
                value = value.substring(1).trim();
            }
            if (value.startsWith("$")) {
                exact = true;
                value = value.substring(1).trim();
            }
            if (!exact && value.endsWith("*")) {
                value = value.substring(0, value.length() - 1).trim();
            }
            return new Token(negated, exact, value.toLowerCase(Locale.ROOT));
        }

        public boolean isBlank() {
            return pattern.isEmpty();
        }

        public boolean matches(AbstractCheck check) {
            if (isBlank() || check == null) return false;
            if (check.isUtilityClass()) return false;
            return matchesName(check.getConfigName(), check.getCheckName());
        }

        public boolean matchesName(String configName, String displayName) {
            if (isBlank()) return false;
            if (exact) {
                return equalsIgnoreCase(configName, pattern) || equalsIgnoreCase(displayName, pattern);
            }
            return startsWithIgnoreCase(configName, pattern) || startsWithIgnoreCase(displayName, pattern);
        }

        private static boolean equalsIgnoreCase(String value, String lowerPattern) {
            return value != null && value.toLowerCase(Locale.ROOT).equals(lowerPattern);
        }

        private static boolean startsWithIgnoreCase(String value, String lowerPattern) {
            return value != null && value.toLowerCase(Locale.ROOT).startsWith(lowerPattern);
        }
    }

    /**
     * Applies the full token list to a single check, honouring {@code !} removal order.
     */
    public static boolean isIncluded(List<String> tokens, AbstractCheck check) {
        boolean included = false;
        for (String raw : tokens) {
            Token token = Token.parse(raw);
            if (token.matches(check)) {
                included = !token.negated();
            }
        }
        return included;
    }

    /**
     * Name-only variant used when the check instance is not available (e.g. max-VL lookup).
     * {@code null} names never match; callers are expected to skip utility classes themselves.
     */
    public static boolean isIncludedName(List<String> tokens, String configName, String displayName) {
        if (configName == null && displayName == null) return false;
        boolean included = false;
        for (String raw : tokens) {
            Token token = Token.parse(raw);
            if (token.matchesName(configName, displayName)) {
                included = !token.negated();
            }
        }
        return included;
    }
}
