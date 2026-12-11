package me.rexsystems.rexAuctions.config;

import java.util.List;

/**
 * One clickable or decorative item in a menu. The key decides what a click does:
 * previous, next, sort, category, search, my-listings, collection, info, back,
 * claim-all, confirm and cancel have actions. Any other key is decoration.
 */
public record ButtonSpec(String key, int slot, String material, String name, List<String> lore) {
}
