package dev.playersessionlog.listeners;

import dev.playersessionlog.PlayerSessionLog;
import dev.playersessionlog.logging.SessionLogger;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

public class PlayerQuitListener implements Listener {

    private final PlayerSessionLog plugin;
    private final SessionLogger sessionLogger;

    private PlayerJoinListener joinListener;

    public PlayerQuitListener(PlayerSessionLog plugin, SessionLogger sessionLogger) {
        this.plugin = plugin;
        this.sessionLogger = sessionLogger;
    }

    public void setJoinListener(PlayerJoinListener joinListener) {
        this.joinListener = joinListener;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        UUID playerId = player.getUniqueId();
        Instant logoutTime = Instant.now();

        Duration sessionDuration = Duration.ZERO;
        if (joinListener != null) {
            Instant loginTime = joinListener.getLoginTime(playerId);
            if (loginTime != null) {
                sessionDuration = Duration.between(loginTime, logoutTime);
                if (sessionDuration.isNegative()) {
                    sessionDuration = Duration.ZERO;
                }
                joinListener.removeLoginTime(playerId);
            }
        }

        sessionLogger.logLogout(player.getName(), logoutTime, sessionDuration);
    }
}
