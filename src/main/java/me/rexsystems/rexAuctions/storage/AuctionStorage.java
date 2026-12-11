package me.rexsystems.rexAuctions.storage;

import me.rexsystems.rexAuctions.RexAuctions;
import me.rexsystems.rexAuctions.auction.Listing;
import me.rexsystems.rexAuctions.auction.Notice;
import me.rexsystems.rexAuctions.auction.StoredItem;
import me.rexsystems.rexAuctions.util.ItemCodec;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;

import java.io.File;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Reads and writes plugins/RexAuctions/data.yml. Items are stored as Base64 of Paper's
 * item bytes, so enchantments, names and components survive restarts and version updates.
 */
public final class AuctionStorage {

    private final RexAuctions plugin;
    private final Object writeLock = new Object();

    public AuctionStorage(RexAuctions plugin) {
        this.plugin = plugin;
    }

    public record Snapshot(Collection<Listing> listings, Map<UUID, List<StoredItem>> collection,
                           Map<UUID, Notice> notices) {
    }

    public record Loaded(List<Listing> listings, Map<UUID, List<StoredItem>> collection,
                         Map<UUID, Notice> notices) {
    }

    private File file() {
        return new File(plugin.getDataFolder(), "data.yml");
    }

    public Loaded load() {
        List<Listing> listings = new ArrayList<>();
        Map<UUID, List<StoredItem>> collection = new java.util.HashMap<>();
        Map<UUID, Notice> notices = new java.util.HashMap<>();
        File file = file();
        if (!file.exists()) {
            return new Loaded(listings, collection, notices);
        }
        YamlConfiguration yaml = new YamlConfiguration();
        try {
            yaml.load(file);
        } catch (IOException | InvalidConfigurationException ex) {
            plugin.getLogger().severe("Could not read data.yml: " + ex.getMessage());
            backupBroken(file);
            return new Loaded(listings, collection, notices);
        }

        int broken = 0;
        ConfigurationSection listingSection = yaml.getConfigurationSection("listings");
        if (listingSection != null) {
            for (String key : listingSection.getKeys(false)) {
                ConfigurationSection child = listingSection.getConfigurationSection(key);
                try {
                    String data = child.getString("item");
                    ItemStack item = ItemCodec.decode(data);
                    if (item == null) {
                        broken++;
                        continue;
                    }
                    listings.add(new Listing(
                            UUID.fromString(key),
                            UUID.fromString(child.getString("seller", "")),
                            child.getString("seller-name", "?"),
                            item,
                            data,
                            new BigDecimal(child.getString("price", "0")),
                            child.getLong("created"),
                            child.getLong("expires")
                    ));
                } catch (Exception ex) {
                    broken++;
                }
            }
        }

        ConfigurationSection collectionSection = yaml.getConfigurationSection("collection");
        if (collectionSection != null) {
            for (String owner : collectionSection.getKeys(false)) {
                ConfigurationSection items = collectionSection.getConfigurationSection(owner);
                if (items == null) {
                    continue;
                }
                List<StoredItem> stored = new ArrayList<>();
                for (String key : items.getKeys(false)) {
                    try {
                        String data = items.getString(key + ".item");
                        ItemStack item = ItemCodec.decode(data);
                        if (item == null) {
                            broken++;
                            continue;
                        }
                        stored.add(new StoredItem(UUID.fromString(key), item, data, items.getLong(key + ".added")));
                    } catch (Exception ex) {
                        broken++;
                    }
                }
                if (!stored.isEmpty()) {
                    try {
                        collection.put(UUID.fromString(owner), stored);
                    } catch (IllegalArgumentException ignored) {
                        broken += stored.size();
                    }
                }
            }
        }

        ConfigurationSection noticeSection = yaml.getConfigurationSection("notices");
        if (noticeSection != null) {
            for (String owner : noticeSection.getKeys(false)) {
                try {
                    notices.put(UUID.fromString(owner), new Notice(
                            noticeSection.getInt(owner + ".count"),
                            new BigDecimal(noticeSection.getString(owner + ".earned", "0"))
                    ));
                } catch (Exception ignored) {
                    // A broken notice only loses a chat message.
                }
            }
        }

        if (broken > 0) {
            plugin.getLogger().warning(broken + " entry(s) in data.yml could not be read and were skipped. "
                    + "A copy of the file was kept as data.yml.broken.");
            backupBroken(file);
        }
        return new Loaded(listings, collection, notices);
    }

    /**
     * Builds the file text from a snapshot. Only strings and numbers are touched, so this is
     * safe on any thread.
     */
    public String serialize(Snapshot snapshot) {
        YamlConfiguration yaml = new YamlConfiguration();
        for (Listing listing : snapshot.listings()) {
            String base = "listings." + listing.id();
            yaml.set(base + ".seller", listing.seller().toString());
            yaml.set(base + ".seller-name", listing.sellerName());
            yaml.set(base + ".price", listing.price().toPlainString());
            yaml.set(base + ".created", listing.createdAt());
            yaml.set(base + ".expires", listing.expiresAt());
            yaml.set(base + ".item", listing.data());
        }
        for (Map.Entry<UUID, List<StoredItem>> entry : snapshot.collection().entrySet()) {
            for (StoredItem stored : entry.getValue()) {
                String base = "collection." + entry.getKey() + "." + stored.id();
                yaml.set(base + ".added", stored.addedAt());
                yaml.set(base + ".item", stored.data());
            }
        }
        for (Map.Entry<UUID, Notice> entry : snapshot.notices().entrySet()) {
            String base = "notices." + entry.getKey();
            yaml.set(base + ".count", entry.getValue().count());
            yaml.set(base + ".earned", entry.getValue().earned().toPlainString());
        }
        return yaml.saveToString();
    }

    public void write(String text) {
        synchronized (writeLock) {
            try {
                File folder = plugin.getDataFolder();
                if (!folder.exists() && !folder.mkdirs()) {
                    plugin.getLogger().severe("Could not create the RexAuctions folder.");
                    return;
                }
                Path target = file().toPath();
                Path temp = folder.toPath().resolve("data.yml.tmp");
                Files.writeString(temp, text, StandardCharsets.UTF_8);
                try {
                    Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
                } catch (AtomicMoveNotSupportedException ex) {
                    Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
                }
            } catch (IOException ex) {
                plugin.getLogger().severe("Could not save data.yml: " + ex.getMessage());
            }
        }
    }

    private void backupBroken(File file) {
        try {
            Files.copy(file.toPath(), new File(plugin.getDataFolder(), "data.yml.broken").toPath(),
                    StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException ignored) {
            // Nothing else to do; the warning above already tells the owner.
        }
    }
}
