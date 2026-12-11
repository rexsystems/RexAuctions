package me.rexsystems.rexAuctions.config;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Set;

public record Settings(
        boolean enabled,
        long durationSeconds,
        int defaultLimit,
        BigDecimal minPrice,
        BigDecimal maxPrice,
        BigDecimal saleTaxPercent,
        BigDecimal listingFeePercent,
        BigDecimal listingFeeFlat,
        String numberFormat,
        String priceFormat,
        boolean broadcastListings,
        boolean returnAfterPurchase,
        boolean logTransactions,
        int expireCheckSeconds,
        int autosaveSeconds,
        List<String> blockedWorlds,
        List<String> blockedGamemodes,
        Set<String> blacklistedMaterials,
        List<CategorySpec> categories,
        Map<String, String> sortNames,
        Map<String, MenuSpec> menus,
        Map<String, String> messages,
        Map<String, List<String>> messageLists,
        Map<String, SoundSpec> sounds
) {

    public String message(String key) {
        String value = messages.get(key);
        if (value == null) {
            return "";
        }
        return value.replace("<prefix>", messages.getOrDefault("prefix", ""));
    }

    public List<String> lines(String key) {
        List<String> lines = messageLists.get(key);
        if (lines == null) {
            return List.of();
        }
        String prefix = messages.getOrDefault("prefix", "");
        return lines.stream().map(line -> line.replace("<prefix>", prefix)).toList();
    }

    public MenuSpec menu(String key) {
        return menus.get(key);
    }

    public String sortName(String key) {
        return sortNames.getOrDefault(key, key);
    }
}
