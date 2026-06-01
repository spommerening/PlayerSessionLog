package dev.playersessionlog.logging;

import dev.playersessionlog.PlayerSessionLog;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.regex.Pattern;

/**
 * Thread-safe session logger.
 *
 * Security notes:
 * - Player names are validated against a whitelist regex (only [a-zA-Z0-9_]{1,16})
 * - Line breaks and control characters are stripped (log injection protection)
 * - No sensitive data is logged (no IPs, no passwords)
 * - All file access is protected by synchronized blocks
 */
public class SessionLogger {

    private static final Pattern VALID_USERNAME = Pattern.compile("^[a-zA-Z0-9_]{1,16}$");
    private static final Pattern CONTROL_CHARS = Pattern.compile("[\\r\\n\\t\\x00-\\x1F\\x7F]");

    private final PlayerSessionLog plugin;
    private final Object fileLock = new Object();

    private BufferedWriter writer;
    private File logFile;
    private DateTimeFormatter formatter;
    private ZoneId zoneId;

    public SessionLogger(PlayerSessionLog plugin) {
        this.plugin = plugin;
    }

    public boolean initialize() {
        String tzStr = plugin.getConfig().getString("timezone", "Europe/Berlin");
        String fmtStr = plugin.getConfig().getString("timestamp-format", "yyyy-MM-dd HH:mm:ss");
        String filename = plugin.getConfig().getString("log-filename", "session.log");

        try {
            zoneId = ZoneId.of(tzStr);
        } catch (Exception e) {
            plugin.getLogger().warning("Invalid timezone '" + tzStr + "', falling back to UTC.");
            zoneId = ZoneId.of("UTC");
        }

        try {
            formatter = DateTimeFormatter.ofPattern(fmtStr).withZone(zoneId);
        } catch (Exception e) {
            plugin.getLogger().warning("Invalid timestamp format '" + fmtStr + "', using default.");
            formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss").withZone(zoneId);
        }

        filename = new File(filename).getName();
        if (filename.isEmpty()) filename = "session.log";

        logFile = new File(plugin.getDataFolder(), filename);

        try {
            synchronized (fileLock) {
                writer = new BufferedWriter(new FileWriter(logFile, true));
            }
            return true;
        } catch (IOException e) {
            plugin.getLogger().severe("Error opening log file: " + e.getMessage());
            return false;
        }
    }

    public void logLogin(String playerName, Instant loginTime) {
        String safeName = sanitize(playerName);
        if (safeName == null) {
            plugin.getLogger().warning("Invalid player name on login log: '" + playerName + "'");
            return;
        }

        String timestamp = formatter.format(loginTime);
        String line = "[" + timestamp + "] LOGIN  " + safeName;
        writeLine(line);

        if (plugin.getConfig().getBoolean("debug", false)) {
            plugin.getLogger().info("Logged: " + line);
        }
    }

    public void logLogout(String playerName, Instant logoutTime, Duration sessionDuration) {
        String safeName = sanitize(playerName);
        if (safeName == null) {
            plugin.getLogger().warning("Invalid player name on logout log: '" + playerName + "'");
            return;
        }

        String timestamp = formatter.format(logoutTime);
        String duration = formatDuration(sessionDuration);
        String line = "[" + timestamp + "] LOGOUT " + safeName + " (Duration: " + duration + ")";
        writeLine(line);

        if (plugin.getConfig().getBoolean("debug", false)) {
            plugin.getLogger().info("Logged: " + line);
        }
    }

    private void writeLine(String line) {
        synchronized (fileLock) {
            try {
                if (writer != null) {
                    writer.write(line);
                    writer.newLine();
                    writer.flush();
                }
            } catch (IOException e) {
                plugin.getLogger().severe("Error writing to log file: " + e.getMessage());
            }
        }
    }

    private String sanitize(String name) {
        if (name == null || name.isEmpty()) return null;
        String cleaned = CONTROL_CHARS.matcher(name).replaceAll("");
        if (!VALID_USERNAME.matcher(cleaned).matches()) {
            return null;
        }
        return cleaned;
    }

    public static String formatDuration(Duration d) {
        long seconds = d.getSeconds();
        long hours   = seconds / 3600;
        long minutes = (seconds % 3600) / 60;
        long secs    = seconds % 60;
        return String.format("%02d:%02d:%02d", hours, minutes, secs);
    }

    public String formatInstant(Instant instant) {
        return formatter.format(instant);
    }

    public void close() {
        synchronized (fileLock) {
            try {
                if (writer != null) {
                    writer.flush();
                    writer.close();
                    writer = null;
                }
            } catch (IOException e) {
                plugin.getLogger().warning("Error closing log file: " + e.getMessage());
            }
        }
    }

    public String getLogFilePath() {
        return logFile != null ? logFile.getAbsolutePath() : "not initialized";
    }

    public File getLogFile() {
        return logFile;
    }

    public ZoneId getZoneId() {
        return zoneId;
    }
}
