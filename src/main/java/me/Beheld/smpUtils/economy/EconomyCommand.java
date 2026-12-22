package me.Beheld.smpUtils.economy;

import me.Beheld.smpUtils.ConfigManager;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Backs the player-facing money commands and the op-only admin command:
 * <ul>
 *   <li>{@code /balance [player]} - view your balance (or another player's).</li>
 *   <li>{@code /pay <player> <amount>} - send money to another player.</li>
 *   <li>{@code /eco give|take|set <player> <amount>} - op-only economy management.</li>
 * </ul>
 *
 * <p>One executor handles all three; it is registered against each command name and branches on
 * {@code command.getName()}.</p>
 */
public class EconomyCommand implements CommandExecutor, TabCompleter {

    private final ConfigManager configManager;
    private final EconomyManager economy;

    public EconomyCommand(ConfigManager configManager, EconomyManager economy) {
        this.configManager = configManager;
        this.economy = economy;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!configManager.isEconomyEnabled()) {
            sender.sendMessage(Component.text("The economy is currently disabled.", NamedTextColor.RED));
            return true;
        }
        return switch (command.getName().toLowerCase()) {
            case "balance" -> handleBalance(sender, args);
            case "pay" -> handlePay(sender, args);
            case "eco" -> handleEco(sender, args);
            default -> false;
        };
    }

    private boolean handleBalance(CommandSender sender, String[] args) {
        if (args.length >= 1) {
            OfflinePlayer target = resolveOffline(args[0]);
            if (target == null) {
                sender.sendMessage(Component.text("Player not found.", NamedTextColor.RED));
                return true;
            }
            sender.sendMessage(Component.text(nameOf(target) + "'s balance: ", NamedTextColor.GRAY)
                    .append(Component.text(economy.format(economy.getBalance(target.getUniqueId())), NamedTextColor.GOLD)));
            return true;
        }
        if (!(sender instanceof Player player)) {
            sender.sendMessage(Component.text("Usage: /balance <player>", NamedTextColor.RED));
            return true;
        }
        player.sendMessage(Component.text("Your balance: ", NamedTextColor.GRAY)
                .append(Component.text(economy.format(economy.getBalance(player.getUniqueId())), NamedTextColor.GOLD)));
        return true;
    }

    private boolean handlePay(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(Component.text("Only players can pay.", NamedTextColor.RED));
            return true;
        }
        if (args.length < 2) {
            player.sendMessage(Component.text("Usage: /pay <player> <amount>", NamedTextColor.RED));
            return true;
        }
        OfflinePlayer target = resolveOffline(args[0]);
        if (target == null || target.getUniqueId().equals(player.getUniqueId())) {
            player.sendMessage(Component.text("Pick a valid player other than yourself.", NamedTextColor.RED));
            return true;
        }
        Double amount = parseAmount(player, args[1]);
        if (amount == null) return true;
        if (!economy.withdraw(player.getUniqueId(), amount)) {
            player.sendMessage(Component.text("You don't have that much money.", NamedTextColor.RED));
            return true;
        }
        economy.deposit(target.getUniqueId(), amount);
        player.sendMessage(Component.text("Sent " + economy.format(amount) + " to " + nameOf(target) + ".", NamedTextColor.GREEN));
        if (target.isOnline() && target.getPlayer() != null) {
            target.getPlayer().sendMessage(Component.text("You received " + economy.format(amount)
                    + " from " + player.getName() + ".", NamedTextColor.GREEN));
        }
        return true;
    }

    private boolean handleEco(CommandSender sender, String[] args) {
        // Console always allowed; players need op or the explicit permission node.
        if (sender instanceof Player player && !player.isOp() && !player.hasPermission("smputils.eco")) {
            sender.sendMessage(Component.text("You don't have permission to use this command.", NamedTextColor.RED));
            return true;
        }
        if (args.length < 3) {
            sender.sendMessage(Component.text("Usage: /eco give|take|set <player> <amount>", NamedTextColor.RED));
            return true;
        }
        String action = args[0].toLowerCase();
        OfflinePlayer target = resolveOffline(args[1]);
        if (target == null) {
            sender.sendMessage(Component.text("Player not found.", NamedTextColor.RED));
            return true;
        }
        Double amount = parseAmount(sender, args[2]);
        if (amount == null) return true;

        UUID id = target.getUniqueId();
        switch (action) {
            case "give" -> {
                economy.deposit(id, amount);
                sender.sendMessage(Component.text("Gave " + economy.format(amount) + " to " + nameOf(target)
                        + " (now " + economy.format(economy.getBalance(id)) + ").", NamedTextColor.GREEN));
            }
            case "take" -> {
                double current = economy.getBalance(id);
                economy.set(id, current - amount);
                sender.sendMessage(Component.text("Took " + economy.format(amount) + " from " + nameOf(target)
                        + " (now " + economy.format(economy.getBalance(id)) + ").", NamedTextColor.GREEN));
            }
            case "set" -> {
                economy.set(id, amount);
                sender.sendMessage(Component.text("Set " + nameOf(target) + "'s balance to "
                        + economy.format(economy.getBalance(id)) + ".", NamedTextColor.GREEN));
            }
            default -> sender.sendMessage(Component.text("Unknown action. Use give, take or set.", NamedTextColor.RED));
        }
        return true;
    }

    private Double parseAmount(CommandSender sender, String raw) {
        double amount;
        try {
            amount = Double.parseDouble(raw);
        } catch (NumberFormatException e) {
            sender.sendMessage(Component.text("Invalid amount.", NamedTextColor.RED));
            return null;
        }
        if (amount <= 0 || Double.isNaN(amount) || Double.isInfinite(amount)) {
            sender.sendMessage(Component.text("Amount must be a positive number.", NamedTextColor.RED));
            return null;
        }
        return amount;
    }

    private OfflinePlayer resolveOffline(String name) {
        Player online = Bukkit.getPlayerExact(name);
        if (online != null) return online;
        OfflinePlayer offline = Bukkit.getOfflinePlayer(name);
        // Only accept players we've actually seen before, to avoid creating ghost accounts on typos.
        return offline.hasPlayedBefore() ? offline : null;
    }

    private String nameOf(OfflinePlayer player) {
        return player.getName() == null ? "Unknown" : player.getName();
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        String name = command.getName().toLowerCase();
        if (name.equals("eco") && args.length == 1) {
            return filter(List.of("give", "take", "set"), args[0]);
        }
        int playerArgIndex = name.equals("eco") ? 1 : 0;
        if (args.length == playerArgIndex + 1) {
            List<String> names = new ArrayList<>();
            for (Player p : Bukkit.getOnlinePlayers()) names.add(p.getName());
            return filter(names, args[args.length - 1]);
        }
        return List.of();
    }

    private List<String> filter(List<String> options, String input) {
        String lower = input.toLowerCase();
        return options.stream().filter(o -> o.toLowerCase().startsWith(lower)).toList();
    }
}
