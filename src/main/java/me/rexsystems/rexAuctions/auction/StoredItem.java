package me.rexsystems.rexAuctions.auction;

import org.bukkit.inventory.ItemStack;

import java.util.UUID;

/**
 * An item waiting in a player's collection box: an expired or cancelled listing,
 * or a purchase that did not fit in the buyer's inventory.
 */
public final class StoredItem {

    private final UUID id;
    private final ItemStack item;
    private final String data;
    private final long addedAt;

    public StoredItem(UUID id, ItemStack item, String data, long addedAt) {
        this.id = id;
        this.item = item.clone();
        this.data = data;
        this.addedAt = addedAt;
    }

    public UUID id() {
        return id;
    }

    public ItemStack item() {
        return item.clone();
    }

    public String data() {
        return data;
    }

    public long addedAt() {
        return addedAt;
    }
}
