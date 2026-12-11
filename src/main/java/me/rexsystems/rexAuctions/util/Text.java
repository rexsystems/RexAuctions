package me.rexsystems.rexAuctions.util;

import me.rexsystems.rexAuctions.config.Settings;

import java.math.BigDecimal;
import java.util.Map;

public final class Text {

    private Text() {
    }

    public static String price(Settings settings, BigDecimal amount) {
        return settings.priceFormat().replace("{amount}", CompactNumbers.format(amount, settings.numberFormat()));
    }

    public static String price(Settings settings, double amount) {
        return price(settings, BigDecimal.valueOf(amount));
    }

    /** Replaces {key} placeholders without escaping, for text that is already MiniMessage. */
    public static String apply(String input, Map<String, String> placeholders) {
        String value = input == null ? "" : input;
        for (Map.Entry<String, String> entry : placeholders.entrySet()) {
            value = value.replace("{" + entry.getKey() + "}", entry.getValue());
        }
        return value;
    }
}
