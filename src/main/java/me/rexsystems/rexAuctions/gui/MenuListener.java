package me.rexsystems.rexAuctions.gui;

import me.rexsystems.rexAuctions.RexAuctions;
import me.rexsystems.rexAuctions.auction.AuctionManager;
import me.rexsystems.rexAuctions.auction.Listing;
import me.rexsystems.rexAuctions.config.ButtonSpec;
import me.rexsystems.rexAuctions.config.MenuSpec;
import me.rexsystems.rexAuctions.config.Settings;
import me.rexsystems.rexAuctions.util.ItemNames;
import me.rexsystems.rexAuctions.util.MessageService;
import me.rexsystems.rexAuctions.util.Sounds;
import me.rexsystems.rexAuctions.util.Text;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class MenuListener implements Listener {

    private static final long CLICK_COOLDOWN_MS = 200L;

    private final RexAuctions plugin;
    private final Map<UUID, Long> lastClick = new ConcurrentHashMap<>();

    public MenuListener(RexAuctions plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onDrag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder(false) instanceof AuctionHolder) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onClick(InventoryClickEvent event) {
        if (!(event.getView().getTopInventory().getHolder(false) instanceof AuctionHolder holder)) {
            return;
        }
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        int slot = event.getRawSlot();
        if (slot < 0 || slot >= event.getView().getTopInventory().getSize()) {
            return;
        }
        if (!holder.viewer().equals(player.getUniqueId())) {
            return;
        }
        long now = System.currentTimeMillis();
        Long previous = lastClick.put(player.getUniqueId(), now);
        if (previous != null && now - previous < CLICK_COOLDOWN_MS) {
            return;
        }

        Settings settings = plugin.settings();
        MenuSpec menu = settings.menu(holder.type().configKey());
        ButtonSpec button = menu.buttonAt(slot);
        String action = button == null ? null : button.key();
        UUID entry = holder.entry(slot);

        switch (holder.type()) {
            case BROWSE -> browseClick(player, holder, action, entry, event.getClick());
            case MY_LISTINGS -> myListingsClick(player, holder, action, entry);
            case COLLECTION -> collectionClick(player, holder, action, entry);
            case CONFIRM -> confirmClick(player, holder, action);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        lastClick.remove(event.getPlayer().getUniqueId());
        plugin.menus().forget(event.getPlayer().getUniqueId());
    }

    // ---------------------------------------------------------------- browse

    private void browseClick(Player player, AuctionHolder holder, String action, UUID entry, ClickType click) {
        AuctionMenus menus = plugin.menus();
        BrowseState state = menus.state(player);
        Settings settings = plugin.settings();
        if (action != null) {
            switch (action) {
                case "previous" -> {
                    if (holder.page() <= 0) {
                        return;
                    }
                    state.page(holder.page() - 1);
                }
                case "next" -> state.page(holder.page() + 1);
                case "sort" -> state.sort(state.sort().next());
                case "category" -> state.category(state.category() + (click.isRightClick() ? -1 : 1));
                case "search" -> {
                    if (state.search().isEmpty()) {
                        return;
                    }
                    state.search("");
                }
                case "my-listings" -> {
                    click(player);
                    menus.openMyListings(player, 0);
                    return;
                }
                case "collection" -> {
                    click(player);
                    menus.openCollection(player, 0);
                    return;
                }
                default -> {
                    return;
                }
            }
            click(player);
            menus.openBrowse(player);
            return;
        }
        if (entry == null) {
            return;
        }
        Listing listing = plugin.auctions().get(entry);
        if (listing == null || listing.expired(System.currentTimeMillis())) {
            error(player, settings.message("buy-gone"), Map.of());
            menus.openBrowse(player);
            return;
        }
        boolean own = listing.seller().equals(player.getUniqueId());
        if (!own && click == ClickType.SHIFT_RIGHT && player.hasPermission(AuctionMenus.ADMIN_PERMISSION)) {
            Listing removed = plugin.auctions().adminRemove(player, entry);
            if (removed != null) {
                MessageService.send(player, settings.message("admin-removed"), Map.of("seller", removed.sellerName()));
            }
            menus.openBrowse(player);
            return;
        }
        if (own) {
            error(player, settings.message("buy-own"), Map.of());
            return;
        }
        menus.openConfirm(player, listing);
    }

    // ---------------------------------------------------------------- confirm

    private void confirmClick(Player player, AuctionHolder holder, String action) {
        AuctionMenus menus = plugin.menus();
        if ("cancel".equals(action)) {
            click(player);
            menus.openBrowse(player);
            return;
        }
        if (!"confirm".equals(action)) {
            return;
        }
        Settings settings = plugin.settings();
        AuctionManager.PurchaseResult result = plugin.auctions().purchase(player, holder.target());
        Listing listing = result.listing();
        Map<String, String> placeholders = listing == null ? Map.of() : Map.of(
                "item", ItemNames.withAmount(listing.item()),
                "price", Text.price(settings, listing.price())
        );
        switch (result.status()) {
            case SUCCESS, SUCCESS_OVERFLOW -> {
                MessageService.send(player, settings.message("buy-success"), placeholders);
                if (result.status() == AuctionManager.PurchaseStatus.SUCCESS_OVERFLOW) {
                    MessageService.send(player, settings.message("buy-overflow"));
                }
                Sounds.play(player, settings, "buy");
                if (settings.returnAfterPurchase()) {
                    menus.openBrowse(player);
                } else {
                    menus.close(player);
                }
            }
            case GONE -> {
                error(player, settings.message("buy-gone"), placeholders);
                menus.openBrowse(player);
            }
            case OWN -> error(player, settings.message("buy-own"), placeholders);
            case NO_ECONOMY -> error(player, settings.message("vault-missing"), placeholders);
            case NO_MONEY -> error(player, settings.message("buy-no-money"), placeholders);
        }
    }

    // ---------------------------------------------------------------- your listings

    private void myListingsClick(Player player, AuctionHolder holder, String action, UUID entry) {
        AuctionMenus menus = plugin.menus();
        if (action != null) {
            switch (action) {
                case "previous" -> {
                    if (holder.page() > 0) {
                        click(player);
                        menus.openMyListings(player, holder.page() - 1);
                    }
                }
                case "next" -> {
                    click(player);
                    menus.openMyListings(player, holder.page() + 1);
                }
                case "back" -> {
                    click(player);
                    menus.openBrowse(player);
                }
                default -> {
                }
            }
            return;
        }
        if (entry == null) {
            return;
        }
        Settings settings = plugin.settings();
        Listing listing = plugin.auctions().get(entry);
        AuctionManager.CancelStatus status = plugin.auctions().cancel(player, entry);
        Map<String, String> placeholders = listing == null ? Map.of() : Map.of("item", ItemNames.withAmount(listing.item()));
        switch (status) {
            case SUCCESS -> {
                MessageService.send(player, settings.message("cancelled"), placeholders);
                click(player);
            }
            case SUCCESS_OVERFLOW -> {
                MessageService.send(player, settings.message("cancelled-overflow"), placeholders);
                click(player);
            }
            case GONE, NOT_OWNER -> error(player, settings.message("buy-gone"), placeholders);
        }
        menus.openMyListings(player, holder.page());
    }

    // ---------------------------------------------------------------- collection box

    private void collectionClick(Player player, AuctionHolder holder, String action, UUID entry) {
        AuctionMenus menus = plugin.menus();
        Settings settings = plugin.settings();
        if (action != null) {
            switch (action) {
                case "previous" -> {
                    if (holder.page() > 0) {
                        click(player);
                        menus.openCollection(player, holder.page() - 1);
                    }
                }
                case "next" -> {
                    click(player);
                    menus.openCollection(player, holder.page() + 1);
                }
                case "back" -> {
                    click(player);
                    menus.openBrowse(player);
                }
                case "claim-all" -> {
                    if (plugin.auctions().collectionCount(player.getUniqueId()) == 0) {
                        error(player, settings.message("collection-empty"), Map.of());
                        return;
                    }
                    int claimed = plugin.auctions().claimAll(player);
                    if (claimed > 0) {
                        MessageService.send(player, settings.message("claimed-all"), Map.of("count", String.valueOf(claimed)));
                        click(player);
                    }
                    if (plugin.auctions().collectionCount(player.getUniqueId()) > 0) {
                        error(player, settings.message("claim-full"), Map.of());
                    }
                    menus.openCollection(player, holder.page());
                }
                default -> {
                }
            }
            return;
        }
        if (entry == null) {
            return;
        }
        AuctionManager.ClaimResult result = plugin.auctions().claim(player, entry);
        switch (result.status()) {
            case SUCCESS, PARTIAL -> {
                MessageService.send(player, settings.message("claimed"),
                        Map.of("item", ItemNames.withAmount(result.item().item())));
                if (result.status() == AuctionManager.ClaimStatus.PARTIAL) {
                    error(player, settings.message("claim-full"), Map.of());
                } else {
                    click(player);
                }
            }
            case FULL -> error(player, settings.message("claim-full"), Map.of());
            case GONE -> {
            }
        }
        menus.openCollection(player, holder.page());
    }

    private void click(Player player) {
        Sounds.play(player, plugin.settings(), "click");
    }

    private void error(Player player, String message, Map<String, String> placeholders) {
        MessageService.send(player, message, placeholders);
        Sounds.play(player, plugin.settings(), "error");
    }
}
