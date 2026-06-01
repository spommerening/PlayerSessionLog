package dev.playersessionlog.listeners;

import dev.playersessionlog.PlayerSessionLog;
import dev.playersessionlog.history.SessionHistoryReader;
import dev.playersessionlog.logging.SessionLogger;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class PlayerJoinListener implements Listener {

    private final PlayerSessionLog plugin;
    private final SessionLogger sessionLogger;
    private final SessionHistoryReader historyReader;

    private final Map<UUID, Instant> loginTimes;

    public PlayerJoinListener(PlayerSessionLog plugin, SessionLogger sessionLogger,
                              SessionHistoryReader historyReader) {
        this.plugin = plugin;
        this.sessionLogger = sessionLogger;
        this.historyReader = historyReader;
        this.loginTimes = new ConcurrentHashMap<>();
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        Instant loginTime = Instant.now();

        loginTimes.put(player.getUniqueId(), loginTime);
        sessionLogger.logLogin(player.getName(), loginTime);

        if (player.hasPermission("playersessionlog.history.self")) {
            long delayTicks = plugin.getConfig().getLong("login-message-delay-ticks", 20L);
            if (delayTicks < 1) delayTicks = 1;
            final long finalDelay = delayTicks;

            plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
                if (!player.isOnline()) return;
                sendHistoryMessage(player);
            }, finalDelay);
        }
    }

    private void sendHistoryMessage(Player player) {
        int maxEntries = plugin.getConfig().getInt("max-history-entries", 10);

        List<String> entries = historyReader.getLastEntries(player.getName(), maxEntries + 1);

        if (!entries.isEmpty()) {
            entries.remove(0);
        }

        String headerCfg = plugin.getConfig().getString("history-header",
                "&8&m----&r &6Your last sessions &8&m----");
        player.sendMessage(LegacyComponentSerializer.legacyAmpersand().deserialize(headerCfg));

        if (entries.isEmpty()) {
            String noHistoryMsg = plugin.getConfig().getString("no-history-message",
                    "&7No previous sessions found.");
            player.sendMessage(LegacyComponentSerializer.legacyAmpersand().deserialize(noHistoryMsg));
        } else {
            for (String entry : entries) {
                Component line;
                if (entry.contains("] LOGIN ")) {
                    line = LegacyComponentSerializer.legacyAmpersand()
                            .deserialize("&a" + entry);
                } else {
                    line = LegacyComponentSerializer.legacyAmpersand()
                            .deserialize("&e" + entry);
                }
                player.sendMessage(line);
            }
        }

        String footerCfg = plugin.getConfig().getString("history-footer",
                "&8&m-----------------------------");
        player.sendMessage(LegacyComponentSerializer.legacyAmpersand().deserialize(footerCfg));
    }

    public Instant getLoginTime(UUID playerId) {
        return loginTimes.get(playerId);
    }

    public void removeLoginTime(UUID playerId) {
        loginTimes.remove(playerId);
    }

    public Map<UUID, Instant> getLoginTimes() {
        return loginTimes;
    }
}
