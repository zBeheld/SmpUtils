package me.Beheld.smpUtils;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Locale;

/** {@code /combat [seconds] | off}: puts yourself in or out of combat, for testing. */
public final class CombatCommand implements CommandExecutor, TabCompleter {

    private static final int MAX_SECONDS = 3600;

    private final CombatManager combat;
    private final ConfigManager config;

    public CombatCommand(CombatManager combat, ConfigManager config) {
        this.combat = combat;
        this.config = config;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(Component.text("Only players can use this command.", NamedTextColor.RED));
            return true;
        }

        if (args.length > 0 && args[0].equalsIgnoreCase("off")) {
            if (!combat.isInCombat(player)) {
                player.sendMessage(Component.text("You are not in combat.", NamedTextColor.RED));
                return true;
            }
            combat.removeFromCombat(player);
            player.sendMessage(Component.text("You are out of combat.", NamedTextColor.GREEN));
            return true;
        }

        int seconds = config.getCombatDurationSeconds();
        if (args.length > 0) {
            try {
                seconds = Integer.parseInt(args[0]);
            } catch (NumberFormatException e) {
                seconds = 0;
            }
            if (seconds < 1 || seconds > MAX_SECONDS) {
                player.sendMessage(Component.text("Usage: /" + label + " [1-" + MAX_SECONDS + " seconds] | off",
                        NamedTextColor.RED));
                return true;
            }
        }

        if (!config.isCombatTimersEnabled()) {
            player.sendMessage(Component.text("Combat timers are turned off in /smputils.", NamedTextColor.RED));
            return true;
        }
        if (!combat.tagSelf(player, seconds)) {
            player.sendMessage(Component.text("You have a PvP exemption, so you can't be put in combat.",
                    NamedTextColor.RED));
            return true;
        }
        player.sendMessage(Component.text("You are in combat for " + seconds + "s. Use /" + label + " off to stop.",
                NamedTextColor.YELLOW));
        String punishment = config.getCombatLogPunishment();
        if (!punishment.equals("NOTHING")) {
            player.sendMessage(Component.text("Logging out now counts as combat logging (punishment: "
                    + punishment.toLowerCase(Locale.ROOT).replace('_', ' ') + ").", NamedTextColor.RED));
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String label, String[] args) {
        if (args.length != 1) return List.of();
        String typed = args[0].toLowerCase(Locale.ROOT);
        return List.of("off", "30", "60", "300").stream().filter(s -> s.startsWith(typed)).toList();
    }
}
