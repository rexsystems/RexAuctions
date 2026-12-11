package me.rexsystems.rexAuctions.hook;

import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import me.rexsystems.rexAuctions.RexAuctions;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;

/**
 * %rexauctions_total%, %rexauctions_listings%, %rexauctions_limit% and %rexauctions_collection%.
 */
public final class AuctionPlaceholders extends PlaceholderExpansion {

    private final RexAuctions plugin;

    public AuctionPlaceholders(RexAuctions plugin) {
        this.plugin = plugin;
    }

    @Override
    public @NotNull String getIdentifier() {
        return "rexauctions";
    }

    @Override
    public @NotNull String getAuthor() {
        return "RexSystems";
    }

    @Override
    public @NotNull String getVersion() {
        return plugin.getPluginMeta().getVersion();
    }

    @Override
    public boolean persist() {
        return true;
    }

    @Override
    public @Nullable String onRequest(OfflinePlayer player, @NotNull String params) {
        String key = params.toLowerCase(Locale.ROOT);
        if (key.equals("total")) {
            return String.valueOf(plugin.auctions().totalActive());
        }
        if (player == null) {
            return "";
        }
        return switch (key) {
            case "listings" -> String.valueOf(plugin.auctions().countOf(player.getUniqueId()));
            case "collection" -> String.valueOf(plugin.auctions().collectionCount(player.getUniqueId()));
            case "limit" -> player instanceof Player online
                    ? String.valueOf(plugin.auctions().limitFor(online))
                    : String.valueOf(plugin.settings().defaultLimit());
            default -> null;
        };
    }
}
