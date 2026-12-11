package me.rexsystems.rexAuctions;

import me.rexsystems.rexAuctions.auction.AuctionManager;
import me.rexsystems.rexAuctions.command.AuctionCommand;
import me.rexsystems.rexAuctions.config.ConfigManager;
import me.rexsystems.rexAuctions.config.Settings;
import me.rexsystems.rexAuctions.gui.AuctionMenus;
import me.rexsystems.rexAuctions.gui.MenuListener;
import me.rexsystems.rexAuctions.hook.AuctionPlaceholders;
import me.rexsystems.rexAuctions.listener.JoinListener;
import me.rexsystems.rexAuctions.util.SchedulerUtils;
import me.rexsystems.rexAuctions.util.VaultHook;
import org.bukkit.command.PluginCommand;
import org.bstats.bukkit.Metrics;
import org.bukkit.plugin.java.JavaPlugin;

public final class RexAuctions extends JavaPlugin {

    private static final int BSTATS_PLUGIN_ID = 35998;

    private ConfigManager configManager;
    private AuctionManager auctions;
    private AuctionMenus menus;

    @Override
    public void onEnable() {
        this.configManager = new ConfigManager(this);
        this.configManager.load();

        this.auctions = new AuctionManager(this);
        this.auctions.load();
        this.auctions.startTasks();
        this.menus = new AuctionMenus(this);

        getServer().getPluginManager().registerEvents(new MenuListener(this), this);
        getServer().getPluginManager().registerEvents(new JoinListener(this), this);

        AuctionCommand command = new AuctionCommand(this);
        PluginCommand pluginCommand = getCommand("rexauctions");
        if (pluginCommand != null) {
            pluginCommand.setExecutor(command);
            pluginCommand.setTabCompleter(command);
        }

        if (getServer().getPluginManager().isPluginEnabled("PlaceholderAPI")) {
            new AuctionPlaceholders(this).register();
        }
        if (VaultHook.economy() == null) {
            getLogger().warning("No Vault economy found yet. Buying and selling stay off until one is available.");
        }
        new Metrics(this, BSTATS_PLUGIN_ID);
        getLogger().info("RexAuctions enabled.");
    }

    @Override
    public void onDisable() {
        SchedulerUtils.cancelAll(this);
        if (menus != null) {
            menus.closeAll();
        }
        if (auctions != null) {
            auctions.saveNow();
        }
        getLogger().info("RexAuctions disabled.");
    }

    public void reloadPlugin() {
        configManager.reload();
        SchedulerUtils.cancelAll(this);
        auctions.saveAsync();
        auctions.startTasks();
    }

    public Settings settings() {
        return configManager.settings();
    }

    public ConfigManager getConfigManager() {
        return configManager;
    }

    public AuctionManager auctions() {
        return auctions;
    }

    public AuctionMenus menus() {
        return menus;
    }
}
