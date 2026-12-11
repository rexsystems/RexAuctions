package me.rexsystems.rexAuctions.auction;

import me.rexsystems.rexAuctions.RexAuctions;
import me.rexsystems.rexAuctions.config.CategorySpec;
import me.rexsystems.rexAuctions.config.Settings;
import me.rexsystems.rexAuctions.storage.AuctionStorage;
import me.rexsystems.rexAuctions.util.ItemCodec;
import me.rexsystems.rexAuctions.util.ItemNames;
import me.rexsystems.rexAuctions.util.MessageService;
import me.rexsystems.rexAuctions.util.SchedulerUtils;
import me.rexsystems.rexAuctions.util.Sounds;
import me.rexsystems.rexAuctions.util.Text;
import me.rexsystems.rexAuctions.util.VaultHook;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.permissions.PermissionAttachmentInfo;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Owns every listing, collection box and offline sale notice.
 *
 * <p>On Folia, clicks from different players run on different threads at the same time,
 * so listings live in a concurrent map and a listing is only sold, cancelled or expired by
 * whoever manages to remove it from that map first.</p>
 */
public final class AuctionManager {

    private static final String LIMIT_PERMISSION = "rexauctions.limit.";
    private static final BigDecimal HUNDRED = new BigDecimal("100");

    private final RexAuctions plugin;
    private final AuctionStorage storage;
    private final TransactionLog log;
    private final Map<UUID, Listing> listings = new ConcurrentHashMap<>();
    private final Map<UUID, List<StoredItem>> collection = new HashMap<>();
    private final Map<UUID, Notice> notices = new HashMap<>();
    private final Object boxLock = new Object();
    private final AtomicBoolean dirty = new AtomicBoolean(false);

    public AuctionManager(RexAuctions plugin) {
        this.plugin = plugin;
        this.storage = new AuctionStorage(plugin);
        this.log = new TransactionLog(plugin);
    }

    // ---------------------------------------------------------------- lifecycle

    public void load() {
        AuctionStorage.Loaded loaded = storage.load();
        for (Listing listing : loaded.listings()) {
            listings.put(listing.id(), listing);
        }
        synchronized (boxLock) {
            loaded.collection().forEach((owner, items) -> collection.put(owner, new ArrayList<>(items)));
            notices.putAll(loaded.notices());
        }
        plugin.getLogger().info("Loaded " + listings.size() + " listing(s).");
    }

    public void startTasks() {
        Settings settings = plugin.settings();
        SchedulerUtils.runAsyncTimer(plugin, this::expireListings, settings.expireCheckSeconds());
        SchedulerUtils.runAsyncTimer(plugin, () -> {
            if (dirty.getAndSet(false)) {
                writeNow();
            }
        }, settings.autosaveSeconds());
    }

    /** Saves on a background thread. */
    public void saveAsync() {
        dirty.set(false);
        String text = storage.serialize(snapshot());
        SchedulerUtils.runAsync(plugin, () -> storage.write(text));
    }

    /** Saves on the calling thread. Used when the plugin shuts down. */
    public void saveNow() {
        dirty.set(false);
        writeNow();
    }

    private void writeNow() {
        storage.write(storage.serialize(snapshot()));
    }

    private AuctionStorage.Snapshot snapshot() {
        List<Listing> copy = new ArrayList<>(listings.values());
        Map<UUID, List<StoredItem>> boxes = new HashMap<>();
        Map<UUID, Notice> noticeCopy;
        synchronized (boxLock) {
            collection.forEach((owner, items) -> boxes.put(owner, List.copyOf(items)));
            noticeCopy = Map.copyOf(notices);
        }
        return new AuctionStorage.Snapshot(copy, boxes, noticeCopy);
    }

    private void changed() {
        dirty.set(true);
    }

    // ---------------------------------------------------------------- queries

    public Listing get(UUID id) {
        return id == null ? null : listings.get(id);
    }

    public int totalActive() {
        long now = System.currentTimeMillis();
        int count = 0;
        for (Listing listing : listings.values()) {
            if (!listing.expired(now)) {
                count++;
            }
        }
        return count;
    }

    public List<Listing> browse(CategorySpec category, String search, SortMode sort) {
        long now = System.currentTimeMillis();
        List<Listing> result = new ArrayList<>();
        for (Listing listing : listings.values()) {
            if (listing.expired(now)) {
                continue;
            }
            if (category != null && !category.matches(listing.type())) {
                continue;
            }
            if (!listing.matchesSearch(search)) {
                continue;
            }
            result.add(listing);
        }
        result.sort(sort.comparator());
        return result;
    }

    public List<Listing> listingsOf(UUID seller) {
        long now = System.currentTimeMillis();
        List<Listing> result = new ArrayList<>();
        for (Listing listing : listings.values()) {
            if (listing.seller().equals(seller) && !listing.expired(now)) {
                result.add(listing);
            }
        }
        result.sort(SortMode.NEWEST.comparator());
        return result;
    }

    public int countOf(UUID seller) {
        return listingsOf(seller).size();
    }

    public int limitFor(Player player) {
        int limit = plugin.settings().defaultLimit();
        for (PermissionAttachmentInfo info : player.getEffectivePermissions()) {
            String permission = info.getPermission();
            if (!info.getValue() || !permission.startsWith(LIMIT_PERMISSION)) {
                continue;
            }
            try {
                limit = Math.max(limit, Integer.parseInt(permission.substring(LIMIT_PERMISSION.length())));
            } catch (NumberFormatException ignored) {
                // Not a number, for example rexauctions.limit.*; skip it.
            }
        }
        return limit;
    }

    public List<StoredItem> collectionOf(UUID owner) {
        synchronized (boxLock) {
            List<StoredItem> items = collection.get(owner);
            return items == null ? List.of() : List.copyOf(items);
        }
    }

    public int collectionCount(UUID owner) {
        synchronized (boxLock) {
            List<StoredItem> items = collection.get(owner);
            return items == null ? 0 : items.size();
        }
    }

    public Notice takeNotice(UUID owner) {
        synchronized (boxLock) {
            Notice notice = notices.remove(owner);
            if (notice != null) {
                changed();
            }
            return notice;
        }
    }

    public BigDecimal feeFor(BigDecimal price) {
        Settings settings = plugin.settings();
        BigDecimal percent = price.multiply(settings.listingFeePercent()).divide(HUNDRED, 2, RoundingMode.DOWN);
        return percent.add(settings.listingFeeFlat()).stripTrailingZeros();
    }

    public BigDecimal taxFor(BigDecimal price) {
        return price.multiply(plugin.settings().saleTaxPercent()).divide(HUNDRED, 2, RoundingMode.DOWN).stripTrailingZeros();
    }

    // ---------------------------------------------------------------- selling

    public enum SellStatus { SUCCESS, NO_ITEM, BLACKLISTED, PRICE_LOW, PRICE_HIGH, LIMIT, NO_ECONOMY, FEE_FAILED }

    public record SellResult(SellStatus status, Listing listing, BigDecimal fee, int limit) {
    }

    /**
     * Lists the item in the player's main hand. Must run on the player's own thread.
     */
    public SellResult sell(Player player, BigDecimal price, int amount) {
        Settings settings = plugin.settings();
        ItemStack hand = player.getInventory().getItemInMainHand();
        if (hand.getType() == Material.AIR || hand.getAmount() <= 0) {
            return new SellResult(SellStatus.NO_ITEM, null, BigDecimal.ZERO, 0);
        }
        if (settings.blacklistedMaterials().contains(hand.getType().name())) {
            return new SellResult(SellStatus.BLACKLISTED, null, BigDecimal.ZERO, 0);
        }
        if (price.compareTo(settings.minPrice()) < 0) {
            return new SellResult(SellStatus.PRICE_LOW, null, BigDecimal.ZERO, 0);
        }
        if (price.compareTo(settings.maxPrice()) > 0) {
            return new SellResult(SellStatus.PRICE_HIGH, null, BigDecimal.ZERO, 0);
        }
        int limit = limitFor(player);
        if (countOf(player.getUniqueId()) >= limit) {
            return new SellResult(SellStatus.LIMIT, null, BigDecimal.ZERO, limit);
        }
        if (VaultHook.economy() == null) {
            return new SellResult(SellStatus.NO_ECONOMY, null, BigDecimal.ZERO, limit);
        }
        BigDecimal fee = feeFor(price);
        if (fee.signum() > 0 && !VaultHook.withdraw(player, fee.doubleValue())) {
            return new SellResult(SellStatus.FEE_FAILED, null, fee, limit);
        }

        int sellAmount = amount <= 0 || amount > hand.getAmount() ? hand.getAmount() : amount;
        ItemStack listed = hand.clone();
        listed.setAmount(sellAmount);
        if (sellAmount >= hand.getAmount()) {
            player.getInventory().setItemInMainHand(null);
        } else {
            ItemStack rest = hand.clone();
            rest.setAmount(hand.getAmount() - sellAmount);
            player.getInventory().setItemInMainHand(rest);
        }

        long now = System.currentTimeMillis();
        Listing listing = new Listing(
                UUID.randomUUID(),
                player.getUniqueId(),
                player.getName(),
                listed,
                ItemCodec.encode(listed),
                price,
                now,
                now + settings.durationSeconds() * 1000L
        );
        listings.put(listing.id(), listing);
        changed();
        log.append("LIST " + player.getName() + " " + ItemNames.withAmount(listed) + " for " + price.toPlainString()
                + (fee.signum() > 0 ? " (fee " + fee.toPlainString() + ")" : ""));

        if (settings.broadcastListings()) {
            Map<String, String> placeholders = Map.of(
                    "seller", player.getName(),
                    "item", ItemNames.withAmount(listed),
                    "price", Text.price(settings, price)
            );
            String message = settings.message("broadcast");
            for (Player online : Bukkit.getOnlinePlayers()) {
                MessageService.send(online, message, placeholders);
            }
        }
        return new SellResult(SellStatus.SUCCESS, listing, fee, limit);
    }

    // ---------------------------------------------------------------- buying

    public enum PurchaseStatus { SUCCESS, SUCCESS_OVERFLOW, GONE, OWN, NO_ECONOMY, NO_MONEY }

    public record PurchaseResult(PurchaseStatus status, Listing listing) {
    }

    /**
     * Buys a listing for the player. Must run on the buyer's own thread.
     */
    public PurchaseResult purchase(Player buyer, UUID listingId) {
        Listing listing = listings.get(listingId);
        long now = System.currentTimeMillis();
        if (listing == null) {
            return new PurchaseResult(PurchaseStatus.GONE, null);
        }
        if (listing.expired(now)) {
            expire(listing);
            return new PurchaseResult(PurchaseStatus.GONE, listing);
        }
        if (listing.seller().equals(buyer.getUniqueId())) {
            return new PurchaseResult(PurchaseStatus.OWN, listing);
        }
        if (VaultHook.economy() == null) {
            return new PurchaseResult(PurchaseStatus.NO_ECONOMY, listing);
        }
        if (!listings.remove(listingId, listing)) {
            return new PurchaseResult(PurchaseStatus.GONE, listing);
        }
        if (!VaultHook.withdraw(buyer, listing.price().doubleValue())) {
            listings.putIfAbsent(listingId, listing);
            return new PurchaseResult(PurchaseStatus.NO_MONEY, listing);
        }

        Settings settings = plugin.settings();
        BigDecimal tax = taxFor(listing.price());
        BigDecimal earned = listing.price().subtract(tax).max(BigDecimal.ZERO);
        OfflinePlayer seller = Bukkit.getOfflinePlayer(listing.seller());
        VaultHook.deposit(seller, earned.doubleValue());

        boolean overflow = false;
        Map<Integer, ItemStack> leftover = buyer.getInventory().addItem(listing.item());
        for (ItemStack rest : leftover.values()) {
            addToCollection(buyer.getUniqueId(), rest);
            overflow = true;
        }
        changed();

        String itemName = ItemNames.withAmount(listing.item());
        log.append("SALE " + buyer.getName() + " bought " + itemName + " from " + listing.sellerName()
                + " for " + listing.price().toPlainString() + " (tax " + tax.toPlainString() + ")");

        Player online = Bukkit.getPlayer(listing.seller());
        if (online != null) {
            Map<String, String> placeholders = new HashMap<>();
            placeholders.put("buyer", buyer.getName());
            placeholders.put("item", itemName);
            placeholders.put("earned", Text.price(settings, earned));
            placeholders.put("tax", Text.price(settings, tax));
            String taxNote = tax.signum() > 0
                    ? Text.apply(settings.message("sold-tax-note"), Map.of("tax", Text.price(settings, tax)))
                    : "";
            String message = settings.message("sold").replace("{tax_note}", taxNote);
            SchedulerUtils.runForPlayer(plugin, online, () -> {
                MessageService.send(online, message, placeholders);
                Sounds.play(online, plugin.settings(), "sold");
            });
        } else {
            synchronized (boxLock) {
                notices.merge(listing.seller(), new Notice(1, earned),
                        (old, added) -> new Notice(old.count() + added.count(), old.earned().add(added.earned())));
            }
            changed();
        }
        return new PurchaseResult(overflow ? PurchaseStatus.SUCCESS_OVERFLOW : PurchaseStatus.SUCCESS, listing);
    }

    // ---------------------------------------------------------------- cancel and expire

    public enum CancelStatus { SUCCESS, SUCCESS_OVERFLOW, GONE, NOT_OWNER }

    /**
     * The seller takes a listing back. Must run on the seller's own thread.
     */
    public CancelStatus cancel(Player seller, UUID listingId) {
        Listing listing = listings.get(listingId);
        if (listing == null) {
            return CancelStatus.GONE;
        }
        if (!listing.seller().equals(seller.getUniqueId())) {
            return CancelStatus.NOT_OWNER;
        }
        if (!listings.remove(listingId, listing)) {
            return CancelStatus.GONE;
        }
        boolean overflow = false;
        for (ItemStack rest : seller.getInventory().addItem(listing.item()).values()) {
            addToCollection(seller.getUniqueId(), rest);
            overflow = true;
        }
        changed();
        log.append("CANCEL " + seller.getName() + " " + ItemNames.withAmount(listing.item()));
        return overflow ? CancelStatus.SUCCESS_OVERFLOW : CancelStatus.SUCCESS;
    }

    /**
     * Staff removes someone's listing. The item goes to the seller's collection box.
     */
    public Listing adminRemove(Player staff, UUID listingId) {
        Listing listing = listings.remove(listingId);
        if (listing == null) {
            return null;
        }
        addToCollection(listing.seller(), listing.item());
        changed();
        String itemName = ItemNames.withAmount(listing.item());
        log.append("REMOVE " + staff.getName() + " removed " + listing.sellerName() + "'s " + itemName);
        notifySeller(listing.seller(), "admin-removed-seller", Map.of("item", itemName));
        return listing;
    }

    private void expireListings() {
        long now = System.currentTimeMillis();
        for (Listing listing : listings.values()) {
            if (listing.expired(now)) {
                expire(listing);
            }
        }
    }

    private void expire(Listing listing) {
        if (!listings.remove(listing.id(), listing)) {
            return;
        }
        addToCollection(listing.seller(), listing.item());
        changed();
        String itemName = ItemNames.withAmount(listing.item());
        log.append("EXPIRE " + listing.sellerName() + " " + itemName);
        notifySeller(listing.seller(), "expired", Map.of("item", itemName));
    }

    private void notifySeller(UUID seller, String messageKey, Map<String, String> placeholders) {
        Player online = Bukkit.getPlayer(seller);
        if (online == null) {
            return;
        }
        String message = plugin.settings().message(messageKey);
        SchedulerUtils.runForPlayer(plugin, online, () -> MessageService.send(online, message, placeholders));
    }

    // ---------------------------------------------------------------- collection box

    public void addToCollection(UUID owner, ItemStack item) {
        if (item == null || item.getType() == Material.AIR || item.getAmount() <= 0) {
            return;
        }
        StoredItem stored = new StoredItem(UUID.randomUUID(), item, ItemCodec.encode(item), System.currentTimeMillis());
        synchronized (boxLock) {
            collection.computeIfAbsent(owner, key -> new ArrayList<>()).add(stored);
        }
        changed();
    }

    private StoredItem removeStored(UUID owner, UUID storedId) {
        synchronized (boxLock) {
            List<StoredItem> items = collection.get(owner);
            if (items == null) {
                return null;
            }
            StoredItem found = null;
            for (StoredItem item : items) {
                if (item.id().equals(storedId)) {
                    found = item;
                    break;
                }
            }
            if (found != null) {
                items.remove(found);
                if (items.isEmpty()) {
                    collection.remove(owner);
                }
            }
            return found;
        }
    }

    public enum ClaimStatus { SUCCESS, PARTIAL, FULL, GONE }

    public record ClaimResult(ClaimStatus status, StoredItem item) {
    }

    /**
     * Moves one stored item into the player's inventory. Must run on the player's own thread.
     */
    public ClaimResult claim(Player player, UUID storedId) {
        StoredItem stored = removeStored(player.getUniqueId(), storedId);
        if (stored == null) {
            return new ClaimResult(ClaimStatus.GONE, null);
        }
        Map<Integer, ItemStack> leftover = player.getInventory().addItem(stored.item());
        changed();
        if (leftover.isEmpty()) {
            return new ClaimResult(ClaimStatus.SUCCESS, stored);
        }
        int returned = 0;
        for (ItemStack rest : leftover.values()) {
            returned += rest.getAmount();
            addToCollection(player.getUniqueId(), rest);
        }
        return new ClaimResult(returned >= stored.item().getAmount() ? ClaimStatus.FULL : ClaimStatus.PARTIAL, stored);
    }

    /**
     * Claims everything that fits. Returns how many entries were fully claimed.
     */
    public int claimAll(Player player) {
        int claimed = 0;
        Collection<StoredItem> items = collectionOf(player.getUniqueId());
        for (StoredItem stored : items) {
            ClaimResult result = claim(player, stored.id());
            if (result.status() == ClaimStatus.SUCCESS) {
                claimed++;
            } else if (result.status() == ClaimStatus.FULL || result.status() == ClaimStatus.PARTIAL) {
                break;
            }
        }
        return claimed;
    }
}
