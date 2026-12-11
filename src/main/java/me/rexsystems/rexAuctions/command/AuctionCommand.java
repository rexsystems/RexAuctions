package me.rexsystems.rexAuctions.command;

import me.rexsystems.rexAuctions.RexAuctions;
import me.rexsystems.rexAuctions.auction.AuctionManager;
import me.rexsystems.rexAuctions.config.Settings;
import me.rexsystems.rexAuctions.util.CompactNumbers;
import me.rexsystems.rexAuctions.util.Durations;
import me.rexsystems.rexAuctions.util.ItemNames;
import me.rexsystems.rexAuctions.util.MessageService;
import me.rexsystems.rexAuctions.util.Sounds;
import me.rexsystems.rexAuctions.util.Text;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class AuctionCommand implements CommandExecutor, TabCompleter {

    private static final int MAX_SEARCH_LENGTH = 48;

    private final RexAuctions plugin;

    public AuctionCommand(RexAuctions plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label,
                             @NotNull String[] args) {
        if (args.length == 0) {
            return withPlayer(sender, player -> plugin.menus().openBrowse(player));
        }
        return switch (args[0].toLowerCase(Locale.ROOT)) {
            case "help" -> help(sender);
            case "reload" -> reload(sender);
            case "sell" -> withPlayer(sender, player -> sell(player, args));
            case "search" -> withPlayer(sender, player -> search(player, args));
            case "listings", "mine", "my" -> withPlayer(sender, player -> plugin.menus().openMyListings(player, 0));
            case "collect", "collection", "expired", "claim" ->
                    withPlayer(sender, player -> plugin.menus().openCollection(player, 0));
            default -> help(sender);
        };
    }

    private boolean help(CommandSender sender) {
        Settings settings = plugin.settings();
        MessageService.send(sender, settings.message("help-header"));
        for (String line : settings.lines("help")) {
            MessageService.send(sender, line);
        }
        return true;
    }

    private boolean reload(CommandSender sender) {
        if (!sender.hasPermission("rexauctions.reload")) {
            MessageService.send(sender, plugin.settings().message("no-permission"));
            return true;
        }
        plugin.reloadPlugin();
        MessageService.send(sender, plugin.settings().message("reload"));
        return true;
    }

    private boolean withPlayer(CommandSender sender, java.util.function.Consumer<Player> action) {
        Settings settings = plugin.settings();
        if (!(sender instanceof Player player)) {
            MessageService.send(sender, settings.message("players-only"));
            return true;
        }
        if (!player.hasPermission("rexauctions.use")) {
            MessageService.send(player, settings.message("no-permission"));
            return true;
        }
        if (!settings.enabled()) {
            MessageService.send(player, settings.message("disabled"));
            return true;
        }
        if (containsIgnoreCase(settings.blockedWorlds(), player.getWorld().getName())) {
            MessageService.send(player, settings.message("blocked-world"));
            return true;
        }
        if (containsIgnoreCase(settings.blockedGamemodes(), player.getGameMode().name())) {
            MessageService.send(player, settings.message("blocked-gamemode"));
            return true;
        }
        action.accept(player);
        return true;
    }

    private void sell(Player player, String[] args) {
        Settings settings = plugin.settings();
        if (!player.hasPermission("rexauctions.sell")) {
            MessageService.send(player, settings.message("no-permission"));
            return;
        }
        if (args.length < 2) {
            MessageService.send(player, settings.message("sell-usage"));
            return;
        }
        BigDecimal price = CompactNumbers.parse(args[1]);
        if (price == null || price.signum() <= 0) {
            fail(player, settings.message("sell-invalid-price"), Map.of("input", args[1]));
            return;
        }
        int amount = 0;
        if (args.length >= 3) {
            try {
                amount = Integer.parseInt(args[2]);
            } catch (NumberFormatException ex) {
                MessageService.send(player, settings.message("sell-usage"));
                return;
            }
            if (amount <= 0) {
                MessageService.send(player, settings.message("sell-usage"));
                return;
            }
        }
        String itemName = ItemNames.withAmount(player.getInventory().getItemInMainHand());
        AuctionManager.SellResult result = plugin.auctions().sell(player, price, amount);
        Map<String, String> placeholders = new HashMap<>();
        placeholders.put("price", Text.price(settings, price));
        placeholders.put("min", Text.price(settings, settings.minPrice()));
        placeholders.put("max", Text.price(settings, settings.maxPrice()));
        placeholders.put("limit", String.valueOf(result.limit()));
        placeholders.put("fee", Text.price(settings, result.fee()));
        placeholders.put("time", Durations.format(settings.durationSeconds()));
        placeholders.put("item", result.listing() == null ? itemName : ItemNames.withAmount(result.listing().item()));
        switch (result.status()) {
            case SUCCESS -> {
                MessageService.send(player, settings.message("sell-success"), placeholders);
                if (result.fee().signum() > 0) {
                    MessageService.send(player, settings.message("sell-success-fee"), placeholders);
                }
                Sounds.play(player, settings, "sell");
            }
            case NO_ITEM -> fail(player, settings.message("sell-no-item"), placeholders);
            case BLACKLISTED -> fail(player, settings.message("sell-blacklisted"), placeholders);
            case PRICE_LOW -> fail(player, settings.message("sell-price-low"), placeholders);
            case PRICE_HIGH -> fail(player, settings.message("sell-price-high"), placeholders);
            case LIMIT -> fail(player, settings.message("sell-limit"), placeholders);
            case NO_ECONOMY -> fail(player, settings.message("vault-missing"), placeholders);
            case FEE_FAILED -> fail(player, settings.message("sell-fee-failed"), placeholders);
        }
    }

    private void search(Player player, String[] args) {
        Settings settings = plugin.settings();
        if (args.length < 2) {
            MessageService.send(player, settings.message("search-usage"));
            return;
        }
        String query = String.join(" ", Arrays.copyOfRange(args, 1, args.length)).trim();
        if (query.length() > MAX_SEARCH_LENGTH) {
            query = query.substring(0, MAX_SEARCH_LENGTH);
        }
        plugin.menus().state(player).search(query);
        MessageService.send(player, settings.message("search-set"), Map.of("search", query));
        plugin.menus().openBrowse(player);
    }

    private void fail(Player player, String message, Map<String, String> placeholders) {
        MessageService.send(player, message, placeholders);
        Sounds.play(player, plugin.settings(), "error");
    }

    private static boolean containsIgnoreCase(List<String> values, String value) {
        for (String entry : values) {
            if (entry != null && entry.equalsIgnoreCase(value)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                                @NotNull String alias, @NotNull String[] args) {
        if (args.length == 1) {
            List<String> options = new ArrayList<>(List.of("help", "sell", "search", "listings", "collect"));
            if (sender.hasPermission("rexauctions.reload")) {
                options.add("reload");
            }
            return filter(options, args[0]);
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("sell")) {
            return filter(List.of("100", "1k", "10k", "100k", "1m"), args[1]);
        }
        if (args.length == 3 && args[0].equalsIgnoreCase("sell") && sender instanceof Player player) {
            int held = player.getInventory().getItemInMainHand().getAmount();
            return held > 0 ? filter(List.of(String.valueOf(held), "1"), args[2]) : List.of();
        }
        return List.of();
    }

    private static List<String> filter(List<String> options, String typed) {
        String lower = typed.toLowerCase(Locale.ROOT);
        List<String> result = new ArrayList<>();
        for (String option : options) {
            if (option.startsWith(lower)) {
                result.add(option);
            }
        }
        return result;
    }
}
