package dev.playersessionlog;

import dev.playersessionlog.commands.PSLCommand;
import dev.playersessionlog.history.SessionHistoryReader;
import dev.playersessionlog.listeners.PlayerJoinListener;
import dev.playersessionlog.listeners.PlayerQuitListener;
import dev.playersessionlog.logging.SessionLogger;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

public final class PlayerSessionLog extends JavaPlugin {

    private SessionLogger sessionLogger;
    private SessionHistoryReader historyReader;

    @Override
    public void onEnable() {
        if (!getDataFolder().exists()) {
            getDataFolder().mkdirs();
        }

        saveDefaultConfig();

        sessionLogger = new SessionLogger(this);
        if (!sessionLogger.initialize()) {
            getLogger().severe("Could not initialize SessionLogger. Disabling plugin.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        historyReader = new SessionHistoryReader(this);

        PlayerJoinListener joinListener = new PlayerJoinListener(this, sessionLogger, historyReader);
        PlayerQuitListener quitListener = new PlayerQuitListener(this, sessionLogger);
        quitListener.setJoinListener(joinListener);

        getServer().getPluginManager().registerEvents(joinListener, this);
        getServer().getPluginManager().registerEvents(quitListener, this);

        PluginCommand pslCmd = getCommand("psl");
        if (pslCmd != null) {
            PSLCommand executor = new PSLCommand(this, historyReader);
            pslCmd.setExecutor(executor);
            pslCmd.setTabCompleter(executor);
        }

        getLogger().info("PlayerSessionLog v" + getDescription().getVersion() + " enabled.");
        getLogger().info("Log file: " + sessionLogger.getLogFilePath());
    }

    @Override
    public void onDisable() {
        if (sessionLogger != null) {
            sessionLogger.close();
        }
        getLogger().info("PlayerSessionLog disabled. Log file closed.");
    }

    public SessionLogger getSessionLogger() {
        return sessionLogger;
    }

    public SessionHistoryReader getHistoryReader() {
        return historyReader;
    }
}
