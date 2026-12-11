package me.rexsystems.rexAuctions.auction;

import me.rexsystems.rexAuctions.util.ItemNames;
import org.bukkit.inventory.ItemStack;

import java.math.BigDecimal;
import java.util.Locale;
import java.util.UUID;

/**
 * An item for sale. The item is kept as a private copy and handed out as clones,
 * and its serialized form is computed once so saving never touches the item.
 */
public final class Listing {

    private final UUID id;
    private final UUID seller;
    private final String sellerName;
    private final ItemStack item;
    private final String data;
    private final BigDecimal price;
    private final long createdAt;
    private final long expiresAt;
    private final String searchText;

    public Listing(UUID id, UUID seller, String sellerName, ItemStack item, String data, BigDecimal price,
                   long createdAt, long expiresAt) {
        this.id = id;
        this.seller = seller;
        this.sellerName = sellerName == null ? "?" : sellerName;
        this.item = item.clone();
        this.data = data;
        this.price = price;
        this.createdAt = createdAt;
        this.expiresAt = expiresAt;
        this.searchText = (ItemNames.plain(item) + " " + item.getType().name().replace('_', ' ') + " " + this.sellerName)
                .toLowerCase(Locale.ROOT);
    }

    public UUID id() {
        return id;
    }

    public UUID seller() {
        return seller;
    }

    public String sellerName() {
        return sellerName;
    }

    public ItemStack item() {
        return item.clone();
    }

    public org.bukkit.Material type() {
        return item.getType();
    }

    public String data() {
        return data;
    }

    public BigDecimal price() {
        return price;
    }

    public long createdAt() {
        return createdAt;
    }

    public long expiresAt() {
        return expiresAt;
    }

    public boolean expired(long now) {
        return expiresAt <= now;
    }

    public long secondsLeft(long now) {
        return Math.max(0L, (expiresAt - now) / 1000L);
    }

    public boolean matchesSearch(String query) {
        return query == null || query.isBlank() || searchText.contains(query.toLowerCase(Locale.ROOT));
    }
}
