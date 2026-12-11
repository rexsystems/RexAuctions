package me.rexsystems.rexAuctions.config;

import me.rexsystems.rexAuctions.RexAuctions;
import me.rexsystems.rexAuctions.util.Durations;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public final class ConfigManager {

    private static final String[] MENU_KEYS = {"browse", "my-listings", "collection", "confirm"};

    private final RexAuctions plugin;
    private Settings settings;

    public ConfigManager(RexAuctions plugin) {
        this.plugin = plugin;
    }

    public void load() {
        plugin.saveDefaultConfig();
        plugin.reloadConfig();
        new ConfigAutoUpdater(plugin).update();
        plugin.reloadConfig();
        this.settings = read(plugin.getConfig(), defaults());
    }

    public void reload() {
        load();
    }

    public Settings settings() {
        return settings;
    }

    private YamlConfiguration defaults() {
        InputStream resource = plugin.getResource("config.yml");
        if (resource == null) {
            return new YamlConfiguration();
        }
        return YamlConfiguration.loadConfiguration(new InputStreamReader(resource, StandardCharsets.UTF_8));
    }

    private Settings read(FileConfiguration config, YamlConfiguration defaults) {
        String format = config.getString("settings.number-format", "short");
        format = format != null && format.equalsIgnoreCase("full") ? "full" : "short";

        BigDecimal min = decimal(config, "settings.min-price", "1");
        BigDecimal max = decimal(config, "settings.max-price", "1000000000");
        if (min.signum() <= 0) {
            min = new BigDecimal("0.01");
        }
        if (max.compareTo(min) < 0) {
            max = min;
        }

        Set<String> blacklist = new HashSet<>();
        for (String material : config.getStringList("settings.blacklisted-materials")) {
            if (material != null && !material.isBlank()) {
                blacklist.add(material.trim().toUpperCase(Locale.ROOT));
            }
        }

        Map<String, MenuSpec> menus = new HashMap<>();
        for (String key : MENU_KEYS) {
            ConfigurationSection section = config.getConfigurationSection("menus." + key);
            ConfigurationSection fallback = defaults.getConfigurationSection("menus." + key);
            MenuSpec menu = readMenu(key, section, fallback);
            if (menu == null) {
                menu = readMenu(key, fallback, null);
            }
            if (menu == null) {
                plugin.getLogger().severe("Menu '" + key + "' is missing from config.yml and the bundled defaults.");
                continue;
            }
            menus.put(key, menu);
        }

        Map<String, String> messages = new HashMap<>();
        Map<String, List<String>> messageLists = new HashMap<>();
        readMessages(defaults.getConfigurationSection("messages"), messages);
        readMessages(config.getConfigurationSection("messages"), messages);
        messageLists.put("help", config.getStringList("help"));

        Map<String, String> sortNames = new HashMap<>();
        ConfigurationSection sortSection = config.getConfigurationSection("sort-names");
        if (sortSection != null) {
            for (String key : sortSection.getKeys(false)) {
                sortNames.put(key, sortSection.getString(key, key));
            }
        }

        return new Settings(
                config.getBoolean("settings.enabled", true),
                Durations.parseSeconds(config.getString("settings.listing-duration", "48h"), 172800L),
                Math.max(0, config.getInt("settings.default-listing-limit", 5)),
                min,
                max,
                percent(decimal(config, "settings.sale-tax-percent", "0")),
                percent(decimal(config, "settings.listing-fee-percent", "0")),
                decimal(config, "settings.listing-fee-flat", "0").max(BigDecimal.ZERO),
                format,
                config.getString("settings.price-format", "${amount}"),
                config.getBoolean("settings.broadcast-new-listings", false),
                config.getBoolean("settings.return-after-purchase", true),
                config.getBoolean("settings.log-transactions", true),
                Math.max(5, config.getInt("settings.expire-check-seconds", 30)),
                Math.max(10, config.getInt("settings.autosave-seconds", 120)),
                config.getStringList("settings.blocked-worlds"),
                config.getStringList("settings.blocked-gamemodes"),
                Set.copyOf(blacklist),
                readCategories(config),
                Map.copyOf(sortNames),
                Map.copyOf(menus),
                Map.copyOf(messages),
                Map.copyOf(messageLists),
                readSounds(config)
        );
    }

    private MenuSpec readMenu(String key, ConfigurationSection section, ConfigurationSection fallback) {
        if (section == null) {
            return null;
        }
        int rows = Math.max(1, Math.min(6, section.getInt("rows", fallback == null ? 6 : fallback.getInt("rows", 6))));
        int size = rows * 9;
        List<Integer> rawSlots = section.getIntegerList("item-slots");
        if (rawSlots.isEmpty() && fallback != null) {
            rawSlots = fallback.getIntegerList("item-slots");
        }
        boolean[] used = new boolean[size];
        List<Integer> slots = new ArrayList<>();
        for (Integer slot : rawSlots) {
            if (slot != null && slot >= 0 && slot < size && !used[slot]) {
                used[slot] = true;
                slots.add(slot);
            }
        }
        if (slots.isEmpty()) {
            plugin.getLogger().warning("Menu '" + key + "' has no valid item-slots. Using the default layout.");
            return fallback == null ? null : readMenu(key, fallback, null);
        }

        Map<String, ButtonSpec> buttons = new LinkedHashMap<>();
        ConfigurationSection buttonSection = section.getConfigurationSection("buttons");
        if (buttonSection != null) {
            for (String id : buttonSection.getKeys(false)) {
                ConfigurationSection child = buttonSection.getConfigurationSection(id);
                if (child == null) {
                    continue;
                }
                int slot = child.getInt("slot", -1);
                if (slot < 0 || slot >= size || used[slot]) {
                    plugin.getLogger().warning("Button '" + id + "' in menu '" + key + "' has a slot that is out of range or already used. It was skipped.");
                    continue;
                }
                used[slot] = true;
                buttons.put(id, new ButtonSpec(
                        id,
                        slot,
                        child.getString("material", "STONE"),
                        child.getString("name", ""),
                        List.copyOf(child.getStringList("lore"))
                ));
            }
        }

        Map<String, List<String>> lore = new HashMap<>();
        ConfigurationSection loreFallback = fallback == null ? null : fallback.getConfigurationSection("lore");
        if (loreFallback != null) {
            for (String id : loreFallback.getKeys(false)) {
                lore.put(id, List.copyOf(loreFallback.getStringList(id)));
            }
        }
        ConfigurationSection loreSection = section.getConfigurationSection("lore");
        if (loreSection != null) {
            for (String id : loreSection.getKeys(false)) {
                lore.put(id, List.copyOf(loreSection.getStringList(id)));
            }
        }

        int[] slotArray = slots.stream().mapToInt(Integer::intValue).toArray();
        String title = section.getString("title", fallback == null ? "" : fallback.getString("title", ""));
        String filler = section.getString("filler", "AIR");
        return new MenuSpec(title, size, slotArray, filler, Map.copyOf(buttons), Map.copyOf(lore));
    }

    private List<CategorySpec> readCategories(FileConfiguration config) {
        List<CategorySpec> categories = new ArrayList<>();
        ConfigurationSection section = config.getConfigurationSection("categories");
        if (section != null) {
            for (String id : section.getKeys(false)) {
                ConfigurationSection child = section.getConfigurationSection(id);
                if (child == null) {
                    continue;
                }
                categories.add(new CategorySpec(
                        id.toLowerCase(Locale.ROOT),
                        child.getString("name", id),
                        child.getString("material", "CHEST"),
                        child.getStringList("items")
                ));
            }
        }
        if (categories.isEmpty()) {
            categories.add(new CategorySpec("all", "<white>All items", "CHEST", List.of("@all")));
        }
        return List.copyOf(categories);
    }

    private Map<String, SoundSpec> readSounds(FileConfiguration config) {
        Map<String, SoundSpec> sounds = new HashMap<>();
        ConfigurationSection section = config.getConfigurationSection("sounds");
        if (section == null) {
            return Map.of();
        }
        for (String key : section.getKeys(false)) {
            ConfigurationSection child = section.getConfigurationSection(key);
            if (child == null) {
                continue;
            }
            sounds.put(key, new SoundSpec(
                    child.getBoolean("enabled", false),
                    child.getString("sound", "minecraft:ui.button.click"),
                    (float) child.getDouble("volume", 1.0),
                    (float) child.getDouble("pitch", 1.0)
            ));
        }
        return Map.copyOf(sounds);
    }

    private static void readMessages(ConfigurationSection section, Map<String, String> into) {
        if (section == null) {
            return;
        }
        for (String key : section.getKeys(false)) {
            if (section.isString(key)) {
                into.put(key, section.getString(key, ""));
            }
        }
    }

    private static BigDecimal percent(BigDecimal value) {
        if (value.signum() < 0) {
            return BigDecimal.ZERO;
        }
        return value.min(new BigDecimal("100"));
    }

    private static BigDecimal decimal(FileConfiguration config, String path, String fallback) {
        Object raw = config.get(path);
        if (raw == null) {
            return new BigDecimal(fallback);
        }
        try {
            return new BigDecimal(raw.toString());
        } catch (NumberFormatException ex) {
            return new BigDecimal(fallback);
        }
    }
}
