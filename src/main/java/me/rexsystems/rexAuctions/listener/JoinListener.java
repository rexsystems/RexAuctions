package me.rexsystems.rexAuctions.listener;

import me.rexsystems.rexAuctions.RexAuctions;
import me.rexsystems.rexAuctions.auction.Notice;
import me.rexsystems.rexAuctions.config.Settings;
import me.rexsystems.rexAuctions.util.MessageService;
import me.rexsystems.rexAuctions.util.SchedulerUtils;
import me.rexsystems.rexAuctions.util.Text;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;

import java.util.Map;

/**
 * Tells a player what sold while they were away and what waits in their collection box.
 */
public final class JoinListener implements Listener {

    private static final long DELAY_TICKS = 40L;

    private final RexAuctions plugin;

    public JoinListener(RexAuctions plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        SchedulerUtils.runForPlayerLater(plugin, player, () -> {
            if (!player.isOnline()) {
                return;
            }
            Settings settings = plugin.settings();
            Notice notice = plugin.auctions().takeNotice(player.getUniqueId());
            if (notice != null && notice.count() > 0) {
                MessageService.send(player, settings.message("sold-offline"), Map.of(
                        "count", String.valueOf(notice.count()),
                        "earned", Text.price(settings, notice.earned())
                ));
            }
            int waiting = plugin.auctions().collectionCount(player.getUniqueId());
            if (waiting > 0) {
                MessageService.send(player, settings.message("collection-waiting"), Map.of("count", String.valueOf(waiting)));
            }
        }, DELAY_TICKS);
    }
}
