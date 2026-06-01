package dev.playersessionlog.commands;

import dev.playersessionlog.PlayerSessionLog;
import dev.playersessionlog.history.SessionHistoryReader;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

public class PSLCommand implements CommandExecutor, TabCompleter {

    private static final Pattern VALID_USERNAME = Pattern.compile("^[a-zA-Z0-9_]{1,16}$");

    private final PlayerSessionLog plugin;
    private final SessionHistoryReader historyReader;

    public PSLCommand(PlayerSessionLog plugin, SessionHistoryReader historyReader) {
        this.plugin = plugin;
        this.historyReader = historyReader;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("playersessionlog.admin")) {
            sender.sendMessage(Component.text("No permission.", NamedTextColor.RED));
            return true;
        }

        if (args.length == 0) {
            sendHelp(sender);
            return true;
        }

        switch (args[0].toLowerCase()) {

            case "reload" -> {
                plugin.reloadConfig();
                sender.sendMessage(Component.text(
                        "[PSL] Configuration reloaded.", NamedTextColor.GREEN));
            }

            case "history" -> {
                if (args.length < 2) {
                    sender.sendMessage(Component.text(
                            "[PSL] Usage: /psl history <PlayerName>", NamedTextColor.YELLOW));
                    return true;
                }

                String targetName = args[1];

                if (!VALID_USERNAME.matcher(targetName).matches()) {
                    sender.sendMessage(Component.text(
                            "[PSL] Invalid player name.", NamedTextColor.RED));
                    return true;
                }

                int maxEntries = plugin.getConfig().getInt("max-history-entries", 10);
                List<String> entries = historyReader.getLastEntries(targetName, maxEntries);

                sender.sendMessage(Component.text(
                        "=== Last sessions for " + targetName + " ===", NamedTextColor.GOLD));

                if (entries.isEmpty()) {
                    sender.sendMessage(Component.text(
                            "No entries found.", NamedTextColor.GRAY));
                } else {
                    for (String entry : entries) {
                        NamedTextColor color = entry.contains("LOGIN")
                                ? NamedTextColor.GREEN : NamedTextColor.YELLOW;
                        sender.sendMessage(Component.text(entry, color));
                    }
                }
            }

            default -> sendHelp(sender);
        }
        return true;
    }

    private void sendHelp(CommandSender sender) {
        sender.sendMessage(Component.text("[PSL] PlayerSessionLog Commands:", NamedTextColor.GOLD));
        sender.sendMessage(Component.text(
                "  /psl reload           - Reload configuration", NamedTextColor.YELLOW));
        sender.sendMessage(Component.text(
                "  /psl history <Name>   - Show session history for a player",
                NamedTextColor.YELLOW));
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command,
                                      String alias, String[] args) {
        if (args.length == 1) {
            return Arrays.asList("reload", "history");
        }
        if (args.length == 2 && "history".equalsIgnoreCase(args[0])) {
            return Bukkit.getOnlinePlayers().stream()
                    .map(Player::getName)
                    .filter(name -> name.toLowerCase().startsWith(args[1].toLowerCase()))
                    .collect(Collectors.toList());
        }
        return Collections.emptyList();
    }
}
