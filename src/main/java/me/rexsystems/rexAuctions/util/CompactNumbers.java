package me.rexsystems.rexAuctions.util;

import java.math.BigDecimal;
import java.math.RoundingMode;

public final class CompactNumbers {

    private static final BigDecimal THOUSAND = new BigDecimal("1000");
    private static final BigDecimal MILLION = new BigDecimal("1000000");
    private static final BigDecimal BILLION = new BigDecimal("1000000000");

    private CompactNumbers() {
    }

    public static String format(long amount, String mode) {
        return format(BigDecimal.valueOf(amount), mode);
    }

    public static String format(BigDecimal amount, String mode) {
        if (amount == null) {
            return "0";
        }
        if (mode != null && mode.equalsIgnoreCase("full")) {
            return plain(amount);
        }
        BigDecimal abs = amount.abs();
        String suffix;
        BigDecimal divisor;
        if (abs.compareTo(BILLION) >= 0) {
            suffix = "B";
            divisor = BILLION;
        } else if (abs.compareTo(MILLION) >= 0) {
            suffix = "M";
            divisor = MILLION;
        } else if (abs.compareTo(THOUSAND) >= 0) {
            suffix = "K";
            divisor = THOUSAND;
        } else {
            return plain(amount);
        }
        BigDecimal scaled = abs.divide(divisor, 1, RoundingMode.DOWN).stripTrailingZeros();
        String sign = amount.signum() < 0 ? "-" : "";
        return sign + scaled.toPlainString() + suffix;
    }

    /**
     * Parses a price typed by a player. Accepts plain numbers and the K, M and B suffixes,
     * for example {@code 2500}, {@code 2.5k} or {@code 1m}. Returns null when the text is not a number.
     */
    public static BigDecimal parse(String input) {
        if (input == null) {
            return null;
        }
        String value = input.trim().replace(",", "").replace("_", "");
        if (value.isEmpty()) {
            return null;
        }
        BigDecimal multiplier = BigDecimal.ONE;
        char last = Character.toLowerCase(value.charAt(value.length() - 1));
        if (last == 'k' || last == 'm' || last == 'b') {
            multiplier = switch (last) {
                case 'k' -> THOUSAND;
                case 'm' -> MILLION;
                default -> BILLION;
            };
            value = value.substring(0, value.length() - 1);
        }
        try {
            BigDecimal parsed = new BigDecimal(value).multiply(multiplier);
            return parsed.setScale(2, RoundingMode.DOWN).stripTrailingZeros();
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    public static String plain(BigDecimal amount) {
        if (amount == null) {
            return "0";
        }
        return amount.stripTrailingZeros().toPlainString();
    }
}
