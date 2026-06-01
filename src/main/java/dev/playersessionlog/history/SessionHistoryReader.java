package dev.playersessionlog.history;

import dev.playersessionlog.PlayerSessionLog;

import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Reads the last N entries for a specific player from the log file.
 * Scans the file backwards via RandomAccessFile to stay efficient with large files.
 * Player name is validated before use to prevent injection.
 */
public class SessionHistoryReader {

    private static final Pattern VALID_USERNAME = Pattern.compile("^[a-zA-Z0-9_]{1,16}$");
    private static final long MAX_SCAN_BYTES = 5 * 1024 * 1024L;

    private final PlayerSessionLog plugin;

    public SessionHistoryReader(PlayerSessionLog plugin) {
        this.plugin = plugin;
    }

    public List<String> getLastEntries(String playerName, int maxEntries) {
        List<String> result = new ArrayList<>();

        if (playerName == null || !VALID_USERNAME.matcher(playerName).matches()) {
            return result;
        }

        if (maxEntries < 1) maxEntries = 1;
        if (maxEntries > 20) maxEntries = 20;

        File logFile = plugin.getSessionLogger().getLogFile();
        if (logFile == null || !logFile.exists() || logFile.length() == 0) {
            return result;
        }

        String searchToken  = "] LOGIN  " + playerName;
        String searchToken2 = "] LOGOUT " + playerName;

        Deque<String> buffer = new ArrayDeque<>();

        try (RandomAccessFile raf = new RandomAccessFile(logFile, "r")) {
            long fileLength = raf.length();
            long startPos = Math.max(0, fileLength - MAX_SCAN_BYTES);
            raf.seek(startPos);

            if (startPos > 0) {
                raf.readLine();
            }

            String line;
            while ((line = raf.readLine()) != null) {
                line = new String(line.getBytes(StandardCharsets.ISO_8859_1), StandardCharsets.UTF_8);

                if (line.contains(searchToken) || line.contains(searchToken2)) {
                    buffer.addFirst(line);
                    if (buffer.size() > maxEntries) {
                        buffer.removeLast();
                    }
                }
            }
        } catch (IOException e) {
            plugin.getLogger().warning("Error reading log file for history: " + e.getMessage());
        }

        result.addAll(buffer);
        return result;
    }
}
