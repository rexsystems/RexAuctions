package me.rexsystems.rexAuctions.gui;

import me.rexsystems.rexAuctions.RexAuctions;
import me.rexsystems.rexAuctions.auction.Listing;
import me.rexsystems.rexAuctions.auction.StoredItem;
import me.rexsystems.rexAuctions.config.ButtonSpec;
import me.rexsystems.rexAuctions.config.CategorySpec;
import me.rexsystems.rexAuctions.config.MenuSpec;
import me.rexsystems.rexAuctions.config.Settings;
import me.rexsystems.rexAuctions.util.Durations;
import me.rexsystems.rexAuctions.util.MessageService;
import me.rexsystems.rexAuctions.util.SchedulerUtils;
import me.rexsystems.rexAuctions.util.Sounds;
import me.rexsystems.rexAuctions.util.Text;
import me.rexsystems.rexAuctions.util.VaultHook;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Builds and opens the four menus. Every open is scheduled on the player's own thread,
 * which is what Folia needs and is harmless on Paper.
 */
public final class AuctionMenus {

    public static final String ADMIN_PERMISSION = "rexauctions.admin";

    private final RexAuctions plugin;
    private final Map<UUID, BrowseState> states = new ConcurrentHashMap<>();

    public AuctionMenus(RexAuctions plugin) {
        this.plugin = plugin;
    }

    public BrowseState state(Player player) {
        return states.computeIfAbsent(player.getUniqueId(), key -> new BrowseState());
    }

    public void forget(UUID player) {
        states.remove(player);
    }

    /**
     * Closes open auction menus when the plugin shuts down, so nobody can take display items
     * out of a menu whose click listener is gone. The plugin can no longer schedule tasks at
     * that point, so only players this thread owns are touched. On Paper that is everyone.
     */
    public void closeAll() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (!Bukkit.isOwnedByCurrentRegion(player)) {
                continue;
            }
            if (player.getOpenInventory().getTopInventory().getHolder(false) instanceof AuctionHolder) {
                player.closeInventory();
            }
        }
    }

    public void close(Player player) {
        SchedulerUtils.runForPlayer(plugin, player, player::closeInventory);
    }

    // ---------------------------------------------------------------- browse

    public void openBrowse(Player player) {
        SchedulerUtils.runForPlayer(plugin, player, () -> {
            Settings settings = plugin.settings();
            MenuSpec menu = settings.menu(MenuType.BROWSE.configKey());
            BrowseState state = state(player);
            List<CategorySpec> categories = settings.categories();
            int categoryIndex = Math.floorMod(state.category(), categories.size());
            CategorySpec category = categories.get(categoryIndex);
            List<Listing> listings = plugin.auctions().browse(category, state.search(), state.sort());

            int perPage = menu.itemSlots().length;
            int pages = Math.max(1, (listings.size() + perPage - 1) / perPage);
            int page = Math.min(state.page(), pages - 1);
            state.page(page);

            Map<String, String> placeholders = new HashMap<>();
            placeholders.put("page", String.valueOf(page + 1));
            placeholders.put("pages", String.valueOf(pages));
            placeholders.put("balance", Text.price(settings, VaultHook.balance(player)));
            placeholders.put("total", String.valueOf(listings.size()));
            placeholders.put("sort", settings.sortName(state.sort().key()));
            placeholders.put("search", state.search().isEmpty() ? settings.message("search-none") : state.search());
            placeholders.put("count", String.valueOf(plugin.auctions().countOf(player.getUniqueId())));
            placeholders.put("limit", String.valueOf(plugin.auctions().limitFor(player)));
            placeholders.put("collection", String.valueOf(plugin.auctions().collectionCount(player.getUniqueId())));

            AuctionHolder holder = new AuctionHolder(MenuType.BROWSE, player.getUniqueId(), page, null);
            Inventory inventory = create(holder, menu, placeholders);
            boolean admin = player.hasPermission(ADMIN_PERMISSION);
            long now = System.currentTimeMillis();
            int start = page * perPage;
            for (int i = 0; i < perPage && start + i < listings.size(); i++) {
                Listing listing = listings.get(start + i);
                boolean own = listing.seller().equals(player.getUniqueId());
                List<String> lore = new ArrayList<>(menu.lore(own ? "own" : "listing"));
                if (admin && !own) {
                    lore.addAll(menu.lore("admin"));
                }
                int slot = menu.itemSlots()[i];
                inventory.setItem(slot, decorate(listing.item(), lore, listingPlaceholders(settings, listing, now)));
                holder.entry(slot, listing.id());
            }
            placeButtons(inventory, menu, placeholders, Map.of("category", category.name()),
                    Map.of("category", category.material()));
            player.openInventory(inventory);
            Sounds.play(player, settings, "open");
        });
    }

    // ---------------------------------------------------------------- your listings

    public void openMyListings(Player player, int requestedPage) {
        SchedulerUtils.runForPlayer(plugin, player, () -> {
            Settings settings = plugin.settings();
            MenuSpec menu = settings.menu(MenuType.MY_LISTINGS.configKey());
            List<Listing> listings = plugin.auctions().listingsOf(player.getUniqueId());
            int perPage = menu.itemSlots().length;
            int pages = Math.max(1, (listings.size() + perPage - 1) / perPage);
            int page = Math.max(0, Math.min(requestedPage, pages - 1));

            Map<String, String> placeholders = new HashMap<>();
            placeholders.put("page", String.valueOf(page + 1));
            placeholders.put("pages", String.valueOf(pages));
            placeholders.put("count", String.valueOf(listings.size()));
            placeholders.put("limit", String.valueOf(plugin.auctions().limitFor(player)));

            AuctionHolder holder = new AuctionHolder(MenuType.MY_LISTINGS, player.getUniqueId(), page, null);
            Inventory inventory = create(holder, menu, placeholders);
            long now = System.currentTimeMillis();
            int start = page * perPage;
            for (int i = 0; i < perPage && start + i < listings.size(); i++) {
                Listing listing = listings.get(start + i);
                int slot = menu.itemSlots()[i];
                inventory.setItem(slot, decorate(listing.item(), menu.lore("listing"), listingPlaceholders(settings, listing, now)));
                holder.entry(slot, listing.id());
            }
            placeButtons(inventory, menu, placeholders, Map.of(), Map.of());
            player.openInventory(inventory);
        });
    }

    // ---------------------------------------------------------------- collection box

    public void openCollection(Player player, int requestedPage) {
        SchedulerUtils.runForPlayer(plugin, player, () -> {
            Settings settings = plugin.settings();
            MenuSpec menu = settings.menu(MenuType.COLLECTION.configKey());
            List<StoredItem> items = plugin.auctions().collectionOf(player.getUniqueId());
            int perPage = menu.itemSlots().length;
            int pages = Math.max(1, (items.size() + perPage - 1) / perPage);
            int page = Math.max(0, Math.min(requestedPage, pages - 1));

            Map<String, String> placeholders = new HashMap<>();
            placeholders.put("page", String.valueOf(page + 1));
            placeholders.put("pages", String.valueOf(pages));
            placeholders.put("count", String.valueOf(items.size()));

            AuctionHolder holder = new AuctionHolder(MenuType.COLLECTION, player.getUniqueId(), page, null);
            Inventory inventory = create(holder, menu, placeholders);
            long now = System.currentTimeMillis();
            int start = page * perPage;
            for (int i = 0; i < perPage && start + i < items.size(); i++) {
                StoredItem stored = items.get(start + i);
                int slot = menu.itemSlots()[i];
                Map<String, String> itemPlaceholders = Map.of("time", Durations.format((now - stored.addedAt()) / 1000L));
                inventory.setItem(slot, decorate(stored.item(), menu.lore("item"), itemPlaceholders));
                holder.entry(slot, stored.id());
            }
            placeButtons(inventory, menu, placeholders, Map.of(), Map.of());
            player.openInventory(inventory);
        });
    }

    // ---------------------------------------------------------------- confirm

    public void openConfirm(Player player, Listing listing) {
        SchedulerUtils.runForPlayer(plugin, player, () -> {
            Settings settings = plugin.settings();
            MenuSpec menu = settings.menu(MenuType.CONFIRM.configKey());
            Map<String, String> placeholders = listingPlaceholders(settings, listing, System.currentTimeMillis());
            placeholders.put("balance", Text.price(settings, VaultHook.balance(player)));

            AuctionHolder holder = new AuctionHolder(MenuType.CONFIRM, player.getUniqueId(), 0, listing.id());
            Inventory inventory = create(holder, menu, placeholders);
            for (int slot : menu.itemSlots()) {
                inventory.setItem(slot, decorate(listing.item(), menu.lore("item"), placeholders));
            }
            placeButtons(inventory, menu, placeholders, Map.of(), Map.of());
            player.openInventory(inventory);
            Sounds.play(player, settings, "click");
        });
    }

    // ---------------------------------------------------------------- helpers

    private Map<String, String> listingPlaceholders(Settings settings, Listing listing, long now) {
        Map<String, String> placeholders = new HashMap<>();
        placeholders.put("price", Text.price(settings, listing.price()));
        placeholders.put("seller", listing.sellerName());
        placeholders.put("time", Durations.format(listing.secondsLeft(now)));
        placeholders.put("tax", Text.price(settings, plugin.auctions().taxFor(listing.price())));
        return placeholders;
    }

    private Inventory create(AuctionHolder holder, MenuSpec menu, Map<String, String> placeholders) {
        Inventory inventory = Bukkit.createInventory(holder, menu.size(), MessageService.parse(menu.title(), placeholders));
        holder.inventory(inventory);
        Material filler = material(menu.filler(), Material.AIR);
        if (filler != Material.AIR) {
            ItemStack pane = named(new ItemStack(filler), Component.empty(), List.of());
            boolean[] reserved = new boolean[menu.size()];
            for (int slot : menu.itemSlots()) {
                reserved[slot] = true;
            }
            for (int slot = 0; slot < menu.size(); slot++) {
                if (!reserved[slot]) {
                    inventory.setItem(slot, pane);
                }
            }
        }
        return inventory;
    }

    /**
     * Places the buttons. Raw placeholders hold MiniMessage from the config, such as a
     * category name, and are applied before the escaped ones. The category button takes the
     * selected category's icon through the overrides map.
     */
    private void placeButtons(Inventory inventory, MenuSpec menu, Map<String, String> placeholders,
                              Map<String, String> rawPlaceholders, Map<String, String> materialOverrides) {
        for (ButtonSpec button : menu.buttons().values()) {
            String materialName = materialOverrides.getOrDefault(button.key(), button.material());
            ItemStack item = new ItemStack(material(materialName, Material.STONE));
            List<Component> lore = new ArrayList<>();
            for (String line : button.lore()) {
                lore.add(plain(MessageService.parse(Text.apply(line, rawPlaceholders), placeholders)));
            }
            Component name = plain(MessageService.parse(Text.apply(button.name(), rawPlaceholders), placeholders));
            inventory.setItem(button.slot(), named(item, name, lore));
        }
    }

    private static ItemStack decorate(ItemStack item, List<String> extraLore, Map<String, String> placeholders) {
        ItemMeta meta = item.getItemMeta();
        if (meta == null || extraLore.isEmpty()) {
            return item;
        }
        List<Component> lore = new ArrayList<>();
        List<Component> existing = meta.lore();
        if (existing != null) {
            lore.addAll(existing);
        }
        for (String line : extraLore) {
            lore.add(plain(MessageService.parse(line, placeholders)));
        }
        meta.lore(lore);
        item.setItemMeta(meta);
        return item;
    }

    private static ItemStack named(ItemStack item, Component name, List<Component> lore) {
        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return item;
        }
        meta.displayName(name);
        meta.lore(lore.isEmpty() ? null : lore);
        meta.addItemFlags(ItemFlag.values());
        item.setItemMeta(meta);
        return item;
    }

    private static Component plain(Component component) {
        return component.decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE);
    }

    private static Material material(String name, Material fallback) {
        if (name == null || name.isBlank()) {
            return fallback;
        }
        Material material = Material.matchMaterial(name.trim().toUpperCase(Locale.ROOT));
        return material == null || !material.isItem() ? fallback : material;
    }
}
