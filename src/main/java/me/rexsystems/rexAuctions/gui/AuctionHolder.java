package me.rexsystems.rexAuctions.gui;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class AuctionHolder implements InventoryHolder {

    private final MenuType type;
    private final UUID viewer;
    private final int page;
    private final UUID target;
    private final Map<Integer, UUID> entries = new HashMap<>();
    private Inventory inventory;

    public AuctionHolder(MenuType type, UUID viewer, int page, UUID target) {
        this.type = type;
        this.viewer = viewer;
        this.page = page;
        this.target = target;
    }

    public MenuType type() {
        return type;
    }

    public UUID viewer() {
        return viewer;
    }

    public int page() {
        return page;
    }

    /** The listing shown on a confirm menu. */
    public UUID target() {
        return target;
    }

    public void entry(int slot, UUID id) {
        entries.put(slot, id);
    }

    public UUID entry(int slot) {
        return entries.get(slot);
    }

    void inventory(Inventory inventory) {
        this.inventory = inventory;
    }

    @Override
    public @NotNull Inventory getInventory() {
        return inventory;
    }
}
