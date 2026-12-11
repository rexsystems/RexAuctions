package me.rexsystems.rexAuctions.util;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class Durations {

    private static final Pattern PART = Pattern.compile("(\\d+)\\s*([dhms])");

    private Durations() {
    }

    /**
     * Parses text such as {@code 48h}, {@code 2d 12h} or {@code 90m} into seconds.
     * A bare number is read as seconds. Returns the fallback when nothing matches.
     */
    public static long parseSeconds(String input, long fallback) {
        if (input == null || input.isBlank()) {
            return fallback;
        }
        String value = input.trim().toLowerCase(Locale.ROOT);
        if (value.chars().allMatch(Character::isDigit)) {
            try {
                return Long.parseLong(value);
            } catch (NumberFormatException ex) {
                return fallback;
            }
        }
        Matcher matcher = PART.matcher(value);
        long total = 0;
        boolean found = false;
        while (matcher.find()) {
            found = true;
            long amount = Long.parseLong(matcher.group(1));
            total += switch (matcher.group(2)) {
                case "d" -> amount * 86400L;
                case "h" -> amount * 3600L;
                case "m" -> amount * 60L;
                default -> amount;
            };
        }
        return found && total > 0 ? total : fallback;
    }

    /**
     * Formats seconds as the two largest units, for example {@code 1d 4h} or {@code 12m 5s}.
     */
    public static String format(long seconds) {
        if (seconds <= 0) {
            return "0s";
        }
        long days = seconds / 86400L;
        long hours = (seconds % 86400L) / 3600L;
        long minutes = (seconds % 3600L) / 60L;
        long secs = seconds % 60L;
        if (days > 0) {
            return hours > 0 ? days + "d " + hours + "h" : days + "d";
        }
        if (hours > 0) {
            return minutes > 0 ? hours + "h " + minutes + "m" : hours + "h";
        }
        if (minutes > 0) {
            return secs > 0 ? minutes + "m " + secs + "s" : minutes + "m";
        }
        return secs + "s";
    }
}
