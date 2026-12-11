package me.rexsystems.rexAuctions.auction;

import me.rexsystems.rexAuctions.RexAuctions;
import me.rexsystems.rexAuctions.util.SchedulerUtils;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public final class TransactionLog {

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final RexAuctions plugin;
    private final Object lock = new Object();

    public TransactionLog(RexAuctions plugin) {
        this.plugin = plugin;
    }

    public void append(String line) {
        if (line == null || line.isBlank() || !plugin.settings().logTransactions()) {
            return;
        }
        String stamped = "[" + LocalDateTime.now().format(TIME) + "] " + line + System.lineSeparator();
        SchedulerUtils.runAsync(plugin, () -> write(stamped));
    }

    private void write(String text) {
        try {
            if (!plugin.getDataFolder().exists() && !plugin.getDataFolder().mkdirs()) {
                plugin.getLogger().warning("Could not create the RexAuctions folder for transactions.log.");
                return;
            }
            Path path = plugin.getDataFolder().toPath().resolve("transactions.log");
            synchronized (lock) {
                Files.writeString(path, text, StandardCharsets.UTF_8,
                        StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            }
        } catch (IOException ex) {
            plugin.getLogger().warning("Could not write transactions.log: " + ex.getMessage());
        }
    }
}
